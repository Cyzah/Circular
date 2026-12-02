package com.cyzah.circular.core.graphics

object ChargeBoltPolicy {
    @JvmStatic fun showBolt(charging: Boolean, enabled: Boolean): Boolean {
        return charging && enabled
    }
}
