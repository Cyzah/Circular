package com.cyzah.circular.data.settings

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.BlockingQueue
import java.util.concurrent.ExecutionException
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/** Keeps provider work and its cancellation away from the UI thread. */
internal object FontImportTask {
    private val workers = pool("circular-font-provider")
    private val cleanup = pool("circular-font-cleanup", ArrayBlockingQueue(2))
    private val providerCancellation = pool("circular-font-cancel", ArrayBlockingQueue(2))

    fun run(timeoutMillis: Long, cancelProvider: () -> Unit, action: (FontImportCancellation) -> Unit) {
        val cancellation = FontImportCancellation(cancelProvider)
        val future = try {
            workers.submit {
                try { action(cancellation) } finally { cancellation.finish() }
            }
        } catch (error: RejectedExecutionException) {
            throw IOException("Previous status font providers have not stopped", error)
        }
        try {
            future.get(timeoutMillis, TimeUnit.MILLISECONDS)
        } catch (error: TimeoutException) {
            if (cancellation.cancel()) {
                future.cancel(true)
                throw IOException("Status font import timed out", error)
            }
        } catch (error: InterruptedException) {
            cancellation.cancel()
            future.cancel(true)
            Thread.currentThread().interrupt()
            throw InterruptedIOException("Status font import interrupted").apply { initCause(error) }
        } catch (error: ExecutionException) {
            val cause = error.cause
            if (cause is Error) throw cause
            if (cause is IOException) throw cause
            throw IOException("Cannot import status font", cause)
        }
    }

    fun clean(action: () -> Unit) {
        execute(cleanup, action)
    }

    fun cancelProvider(action: () -> Unit) {
        execute(providerCancellation, action)
    }

    private fun execute(executor: ThreadPoolExecutor, action: () -> Unit) {
        try {
            executor.execute {
                try { action() } catch (_: Exception) { }
            }
        } catch (_: RejectedExecutionException) {
            // A provider may ignore cancellation or block close; never queue unbounded cleanup.
        }
    }

    private fun pool(name: String, queue: BlockingQueue<Runnable> = SynchronousQueue()) = ThreadPoolExecutor(
        2, 2, 1L, TimeUnit.SECONDS, queue,
        { work -> Thread(work, name).apply { isDaemon = true } }
    ).apply { allowCoreThreadTimeOut(true) }
}

internal class FontImportCancellation(private val cancelProvider: () -> Unit) {
    private var cancelled = false
    private var published = false
    private var resource: Closeable? = null
    private var temporary: File? = null

    @Synchronized
    fun trackTemporary(file: File) {
        if (cancelled) {
            file.delete()
            throw InterruptedIOException("Status font import cancelled")
        }
        temporary = file
    }

    fun attach(value: Closeable): Boolean {
        synchronized(this) {
            if (!cancelled) {
                resource = value
                return true
            }
        }
        FontImportTask.clean { value.close() }
        return false
    }

    @Synchronized
    fun checkActive() {
        if (cancelled || Thread.currentThread().isInterrupted) {
            throw InterruptedIOException("Status font import cancelled")
        }
    }

    @Synchronized
    fun publish(action: () -> Unit) {
        checkActive()
        action()
        published = true
        temporary = null
    }

    fun cancel(): Boolean {
        val close: Closeable?
        val discard: File?
        synchronized(this) {
            if (published) return false
            if (cancelled) return true
            cancelled = true
            close = resource
            resource = null
            discard = temporary
            temporary = null
        }
        discard?.delete()
        if (close != null) FontImportTask.clean { close.close() }
        FontImportTask.cancelProvider(cancelProvider)
        return true
    }

    @Synchronized
    fun detach(value: Closeable) {
        if (resource === value) resource = null
    }

    fun finish() {
        val discard = synchronized(this) {
            resource = null
            temporary.also { temporary = null }
        }
        discard?.delete()
    }
}
