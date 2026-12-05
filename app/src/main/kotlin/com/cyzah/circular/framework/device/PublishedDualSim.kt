package com.cyzah.circular.framework.device

/** Wire representation for SystemUI's published active-subscription topology. */
object PublishedDualSim {
    const val UNKNOWN = -1

    @JvmStatic
    fun encode(dualSim: Boolean): Int = if (dualSim) 1 else 0

    @JvmStatic
    fun decode(value: Int): Boolean? = when (value) {
        0 -> false
        1 -> true
        else -> null
    }
}
