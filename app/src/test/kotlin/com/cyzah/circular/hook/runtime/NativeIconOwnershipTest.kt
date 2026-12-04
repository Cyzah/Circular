package com.cyzah.circular.hook.runtime

import org.junit.Assert
import org.junit.Test

class NativeIconOwnershipTest {
    @Test
    fun fakeOverlayPreservesSystemVisibilityDecisionPerNativeSignal() {
        Assert.assertTrue(SessionPaintPolicy.preservesNativeSignalVisibilityForOverlay(true, true))
        Assert.assertFalse(SessionPaintPolicy.preservesNativeSignalVisibilityForOverlay(true, false))
        Assert.assertFalse(SessionPaintPolicy.preservesNativeSignalVisibilityForOverlay(false, true))
    }

    @Test
    fun keepMergedControlCenterKeepsModuleRenderingWhenReplacementIsOff() {
        for (host in intArrayOf(5, 6)) {
            Assert.assertFalse(SessionPaintPolicy.delegatesControlCenterStatusBar(host, false, true))
            Assert.assertTrue(SessionPaintPolicy.delegatesControlCenterStatusBar(host, false, false))
            Assert.assertFalse(SessionPaintPolicy.delegatesControlCenterStatusBar(host, true, false))
            Assert.assertFalse(SessionPaintPolicy.delegatesControlCenterStatusBar(host, true, true))
        }
    }

    @Test
    fun keepMergedControlCenterHidesNativeSignalsOnlyWithAnAvailableRenderer() {
        for (host in intArrayOf(5, 6)) {
            Assert.assertTrue(SessionPaintPolicy.hidesNativeSignalState(
                host, true, false, false, false, false, true, true
            ))
            Assert.assertFalse(SessionPaintPolicy.hidesNativeSignalState(
                host, true, false, false, false, false, false, true
            ))
            Assert.assertFalse(SessionPaintPolicy.hidesNativeSignalState(
                host, true, false, false, true, false, true, true
            ))
            Assert.assertFalse(SessionPaintPolicy.hidesNativeSignalState(
                host, true, false, false, false, false, true, false
            ))
        }
    }

    @Test
    fun nativeLeavesRemainVisibleOnlyForTheNativeGeometryTransitionRoute() {
        Assert.assertFalse(
            SessionPaintPolicy.hidesNativeSignalState(
                5, true, false, false, false, true, true, false
            )
        )
        Assert.assertTrue(
            SessionPaintPolicy.hidesNativeSignalState(
                5, true, false, true, false, true, true, false
            )
        )
        Assert.assertTrue(
            SessionPaintPolicy.hidesNativeSignalState(
                6, true, false, true, false, true, true, false
            )
        )
    }

    @Test
    fun bothDisplayFeaturesRetainControlCenterOwnershipWhileNativeRouteDelegates() {
        for (replacement in listOf(false, true)) for (keepMerged in listOf(false, true)) {
            val owns = replacement || keepMerged
            Assert.assertEquals(owns, SessionPaintPolicy.ownsControlCenterStatusBar(replacement, keepMerged))
            Assert.assertEquals(!owns, SessionPaintPolicy.delegatesNativeStatusHostDuringControlCenter(
                0, 0.75f, replacement, keepMerged
            ))
            for (host in intArrayOf(5, 6)) {
                Assert.assertEquals(!owns, SessionPaintPolicy.delegatesControlCenterStatusBar(
                    host, replacement, keepMerged
                ))
                Assert.assertEquals(owns, SessionPaintPolicy.hidesNativeSignalState(
                    host, true, false, replacement && !keepMerged, false, true, true, keepMerged
                ))
            }
        }
    }

    @Test
    fun disablingControlCenterReplacementKeepsMergedStatusBarSignalsHidden() {
        Assert.assertTrue(
            SessionPaintPolicy.hidesNativeSignalState(
                0, true, false, false, false, false, true, false
            )
        )
        Assert.assertFalse(
            SessionPaintPolicy.hidesNativeSignalState(
                0, false, false, false, false, false, true, false
            )
        )
    }

    @Test
    fun transitionHoldCannotHideIconsWithoutAnAvailableRenderer() {
        for (host in intArrayOf(0, 5, 6)) {
            Assert.assertFalse(
                SessionPaintPolicy.hidesNativeSignalState(
                    host, false, true, true, false, true, false
                )
            )
        }
    }

    @Test
    fun unavailableRendererReleasesEvenStaleMergeOwnership() {
        Assert.assertFalse(
            SessionPaintPolicy.hidesNativeSignalState(
                6, true, true, true, false, true, false
            )
        )
    }

    @Test
    fun activeMergedRendererKeepsRecreatedIconsHiddenDuringDisconnect() {
        for (host in intArrayOf(0, 5, 6)) {
            Assert.assertTrue(
                SessionPaintPolicy.hidesNativeSignalState(
                    host, true, false, true, false, true, true
                )
            )
        }
    }

    @Test
    fun ambientOrUnownedRowsKeepTheirNativeIcons() {
        Assert.assertFalse(
            SessionPaintPolicy.hidesNativeSignalState(
                1, true, true, true, true, true, true
            )
        )
        Assert.assertFalse(
            SessionPaintPolicy.hidesNativeSignalState(
                6, false, false, false, false, false, true
            )
        )
    }
}
