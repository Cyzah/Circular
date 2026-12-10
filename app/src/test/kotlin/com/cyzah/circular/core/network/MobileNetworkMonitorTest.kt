package com.cyzah.circular.core.network

import android.telephony.ServiceState
import java.lang.reflect.Proxy
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Test

class MobileNetworkMonitorTest {
    @Test
    fun secondaryServiceStateChangeRequestsFreshSignalSample() {
        val refreshes = AtomicInteger()
        val host = Proxy.newProxyInstance(
            MobileNetworkMonitor.Host::class.java.classLoader,
            arrayOf(MobileNetworkMonitor.Host::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "isCurrentSecondary" -> true
                "refreshSecondarySignal" -> {
                    refreshes.incrementAndGet()
                    null
                }
                else -> defaultValue(method.returnType)
            }
        } as MobileNetworkMonitor.Host
        val monitor = MobileNetworkMonitor(host)
        val secondary = monitor.newSecondary(11)
        val serviceState = unsafeAllocate(ServiceState::class.java)

        secondary.onServiceStateChanged(serviceState)

        assertEquals(1, refreshes.get())
    }

    private fun defaultValue(type: Class<*>): Any? = when (type) {
        Boolean::class.javaPrimitiveType -> false
        Int::class.javaPrimitiveType -> 0
        Long::class.javaPrimitiveType -> 0L
        Float::class.javaPrimitiveType -> 0f
        Double::class.javaPrimitiveType -> 0.0
        Short::class.javaPrimitiveType -> 0.toShort()
        Byte::class.javaPrimitiveType -> 0.toByte()
        Char::class.javaPrimitiveType -> '\u0000'
        else -> null
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> unsafeAllocate(type: Class<T>): T {
        val field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe")
        field.isAccessible = true
        val unsafe = field.get(null)
        val allocate = unsafe.javaClass.getMethod("allocateInstance", Class::class.java)
        return allocate.invoke(unsafe, type) as T
    }
}
