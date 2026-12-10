package com.cyzah.circular.data.settings

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusFontFilesTest {
    @Test
    fun importLimitAcceptsTheProvidedVariableFontSize() {
        assertTrue(StatusFontFiles.maxImportBytes() >= 35_237_292L)
    }

    @Test
    fun cancellingImportClosesProviderResourceAndDeletesUncommittedFile() {
        val providerCancelled = CountDownLatch(1)
        val resourceClosed = CountDownLatch(1)
        val cancellations = AtomicInteger()
        val closes = AtomicInteger()
        val cancellation = FontImportCancellation {
            cancellations.incrementAndGet()
            providerCancelled.countDown()
        }
        val temporary = File.createTempFile("circular-font-", ".font")
        try {
            cancellation.trackTemporary(temporary)
            assertTrue(cancellation.attach(Closeable {
                closes.incrementAndGet()
                resourceClosed.countDown()
            }))
            cancellation.cancel()
            cancellation.cancel()

            assertTrue(providerCancelled.await(2, TimeUnit.SECONDS))
            assertTrue(resourceClosed.await(2, TimeUnit.SECONDS))
            assertEquals(1, cancellations.get())
            assertEquals(1, closes.get())
            assertFalse("Cancelled font file must be removed", temporary.exists())
        } finally {
            temporary.delete()
            assertFalse(temporary.exists())
        }
    }

    @Test
    fun successfulImportKeepsPublishedFont() {
        val temporary = File.createTempFile("circular-font-", ".font")
        val selected = AtomicReference("original")
        try {
            FontImportTask.run(2000L, {}) { cancellation ->
                cancellation.trackTemporary(temporary)
                temporary.writeText("font")
                cancellation.publish { selected.set("new-font") }
            }
            assertEquals("new-font", selected.get())
            assertEquals("font", temporary.readText())
        } finally {
            temporary.delete()
            assertFalse(temporary.exists())
        }
    }

    @Test
    fun providerResourceAttachedAfterTimeoutIsClosedImmediately() {
        val resourceClosed = CountDownLatch(1)
        val cancellation = FontImportCancellation {}
        cancellation.cancel()

        val attached = cancellation.attach(Closeable { resourceClosed.countDown() })

        assertFalse(attached)
        assertTrue(resourceClosed.await(2, TimeUnit.SECONDS))
    }

    @Test
    fun stalledProviderTimesOutWithoutPublishingALateResult() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val completed = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val selected = AtomicReference("original")
        val failure = AtomicReference<Throwable>()
        val caller = Thread {
            try {
                FontImportTask.run(50L, {}) { cancellation ->
                    entered.countDown()
                    try {
                        awaitUninterruptibly(release)
                        cancellation.publish { selected.set("late-font") }
                    } finally {
                        finished.countDown()
                    }
                }
            } catch (error: Throwable) {
                failure.set(error)
            } finally {
                completed.countDown()
            }
        }
        caller.start()
        try {
            assertTrue("Provider worker did not start", entered.await(2, TimeUnit.SECONDS))
            assertTrue("A stalled provider must not hold the caller", completed.await(2, TimeUnit.SECONDS))
            assertTrue(failure.get() is IOException)
            FontImportTask.run(2000L, {}) { cancellation ->
                cancellation.publish { selected.set("replacement-font") }
            }
        } finally {
            release.countDown()
            caller.join(2000L)
            assertTrue("Provider worker did not finish", finished.await(2, TimeUnit.SECONDS))
        }
        assertEquals("replacement-font", selected.get())
    }

    @Test
    fun blockedProviderCancellationAndCloseDoNotHoldTheCaller() {
        val entered = CountDownLatch(1)
        val cancelStarted = CountDownLatch(1)
        val closeStarted = CountDownLatch(1)
        val release = CountDownLatch(1)
        val completed = CountDownLatch(1)
        val finished = CountDownLatch(3)
        val failure = AtomicReference<Throwable>()
        val caller = Thread {
            try {
                FontImportTask.run(50L, {
                    cancelStarted.countDown()
                    try { awaitUninterruptibly(release) } finally { finished.countDown() }
                }) { cancellation ->
                    cancellation.attach(Closeable {
                        closeStarted.countDown()
                        try { awaitUninterruptibly(release) } finally { finished.countDown() }
                    })
                    entered.countDown()
                    try { awaitUninterruptibly(release) } finally { finished.countDown() }
                }
            } catch (error: Throwable) {
                failure.set(error)
            } finally {
                completed.countDown()
            }
        }
        caller.start()
        try {
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            assertTrue("Cancellation must not block timeout delivery", completed.await(2, TimeUnit.SECONDS))
            assertTrue(failure.get() is IOException)
            assertTrue(cancelStarted.await(2, TimeUnit.SECONDS))
            assertTrue(closeStarted.await(2, TimeUnit.SECONDS))
        } finally {
            release.countDown()
            caller.join(2000L)
            assertTrue(finished.await(2, TimeUnit.SECONDS))
        }
    }

    @Test
    fun interruptedCallerCancelsImportAndKeepsInterruptFlag() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val completed = CountDownLatch(1)
        val finished = CountDownLatch(1)
        val interruptKept = AtomicReference(false)
        val failure = AtomicReference<Throwable>()
        val caller = Thread {
            try {
                FontImportTask.run(10_000L, {}) {
                    entered.countDown()
                    try { awaitUninterruptibly(release) } finally { finished.countDown() }
                }
            } catch (error: Throwable) {
                failure.set(error)
                interruptKept.set(Thread.currentThread().isInterrupted)
            } finally {
                completed.countDown()
            }
        }
        caller.start()
        try {
            assertTrue(entered.await(2, TimeUnit.SECONDS))
            caller.interrupt()
            assertTrue(completed.await(2, TimeUnit.SECONDS))
            assertTrue(failure.get() is java.io.InterruptedIOException)
            assertTrue(interruptKept.get())
        } finally {
            release.countDown()
            caller.join(2000L)
            assertTrue(finished.await(2, TimeUnit.SECONDS))
        }
    }

    @Test
    fun oneBlockedProviderDoesNotPreventAnotherProvidersCleanup() {
        val firstCancel = CountDownLatch(1)
        val firstClose = CountDownLatch(1)
        val nextCancel = CountDownLatch(1)
        val nextClose = CountDownLatch(1)
        val release = CountDownLatch(1)
        val finished = CountDownLatch(2)
        val first = FontImportCancellation {
            firstCancel.countDown()
            try { awaitUninterruptibly(release) } finally { finished.countDown() }
        }
        first.attach(Closeable {
            firstClose.countDown()
            try { awaitUninterruptibly(release) } finally { finished.countDown() }
        })
        try {
            first.cancel()
            assertTrue(firstCancel.await(2, TimeUnit.SECONDS))
            assertTrue(firstClose.await(2, TimeUnit.SECONDS))

            val next = FontImportCancellation { nextCancel.countDown() }
            next.attach(Closeable { nextClose.countDown() })
            next.cancel()

            assertTrue("Next provider cancellation is blocked by the previous provider",
                nextCancel.await(2, TimeUnit.SECONDS))
            assertTrue("Next provider stream close is blocked by the previous provider",
                nextClose.await(2, TimeUnit.SECONDS))
        } finally {
            release.countDown()
            assertTrue(finished.await(2, TimeUnit.SECONDS))
        }
    }

    @Test
    fun repeatedUncooperativeProvidersCannotCreateUnboundedWorkers() {
        val release = CountDownLatch(1)
        val finished = CountDownLatch(2)
        val started = AtomicInteger()
        try {
            repeat(2) {
                try {
                    FontImportTask.run(50L, {}) {
                        started.incrementAndGet()
                        try { awaitUninterruptibly(release) } finally { finished.countDown() }
                    }
                    throw AssertionError("Stalled provider must time out")
                } catch (error: IOException) {
                    assertTrue(error.cause is java.util.concurrent.TimeoutException)
                }
            }
            try {
                FontImportTask.run(2000L, {}) { started.incrementAndGet() }
                throw AssertionError("A third stalled provider must not be queued")
            } catch (error: IOException) {
                assertTrue(error.cause is RejectedExecutionException)
            }
            assertEquals(2, started.get())
        } finally {
            release.countDown()
            assertTrue(finished.await(2, TimeUnit.SECONDS))
        }
    }

    @Test
    fun failedImportRemovesUncommittedFontAndKeepsFailure() {
        val temporary = File.createTempFile("circular-font-", ".font")
        val failure = IOException("Cannot read provider data")
        try {
            try {
                FontImportTask.run(2000L, {}) { cancellation ->
                    cancellation.trackTemporary(temporary)
                    throw failure
                }
                throw AssertionError("Failed import must report failure")
            } catch (error: IOException) {
                assertTrue(error === failure)
            }
            assertFalse(temporary.exists())
        } finally {
            temporary.delete()
            assertFalse(temporary.exists())
        }
    }

    private fun awaitUninterruptibly(latch: CountDownLatch) {
        var interrupted = false
        while (true) {
            try {
                latch.await()
                break
            } catch (_: InterruptedException) {
                interrupted = true
            }
        }
        if (interrupted) Thread.currentThread().interrupt()
    }
}
