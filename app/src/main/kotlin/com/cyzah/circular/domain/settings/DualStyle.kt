package com.cyzah.circular.domain.settings

enum class DualStyle {
    LAYERED,
    GROUPED,
    CAPSULE,
    DUO,
    EQUAL_RING,
    STACKED_RING;

    fun allowsSwapContents(): Boolean {
        return this != DualStyle.DUO && this != DualStyle.CAPSULE
                && this != DualStyle.EQUAL_RING && this != DualStyle.STACKED_RING
    }

    fun allowsShowPercent(): Boolean {
        return true
    }

    companion object {
        @JvmStatic fun from(grouped: Boolean, capsule: Boolean, duo: Boolean): DualStyle {
            return from(grouped, capsule, duo, false)
        }

        @JvmStatic fun from(grouped: Boolean, capsule: Boolean, duo: Boolean, equalRing: Boolean): DualStyle {
            return from(grouped, capsule, duo, equalRing, false)
        }

        @JvmStatic fun from(
            grouped: Boolean,
            capsule: Boolean,
            duo: Boolean,
            equalRing: Boolean,
            stackedRing: Boolean
        ): DualStyle {
            if (stackedRing) {
                return DualStyle.STACKED_RING
            }
            if (equalRing) {
                return DualStyle.EQUAL_RING
            }
            if (duo) {
                return DualStyle.DUO
            }
            if (capsule) {
                return DualStyle.CAPSULE
            }
            if (grouped) {
                return DualStyle.GROUPED
            }
            return DualStyle.LAYERED
        }
    }
}
