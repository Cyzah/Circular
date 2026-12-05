package com.cyzah.circular.hook.runtime

import org.junit.Assert
import org.junit.Test

class NativeIconOwnershipTest {
    private class NativeLeaf(var visibility: Int = 0, val slot: String = "other", val wanted: Boolean = true)

    private fun lease() = NativeIconVisibilityLease(4, object : NativeIconVisibilityLease.Nodes<NativeLeaf> {
        override fun visibility(node: NativeLeaf) = node.visibility
        override fun setVisibility(node: NativeLeaf, visibility: Int) { node.visibility = visibility }
    })

    @Test
    fun nativeVisibilityOwnershipHidesBothCardsWifiAndBatteryWithoutChangingOtherViews() {
        val cards = listOf(NativeLeaf(), NativeLeaf(), NativeLeaf(), NativeLeaf())
        val technology = NativeLeaf()
        val final = NativeLeaf()
        val lease = lease()
        Assert.assertTrue(lease.acquire(cards))
        Assert.assertTrue(cards.all { it.visibility == 4 && lease.visibility(it) == 0 })
        Assert.assertEquals(0, technology.visibility)
        Assert.assertEquals(0, final.visibility)
        lease.release()
        Assert.assertTrue(cards.all { it.visibility == 0 })
        lease.release()
    }

    @Test
    fun leasingFakeSlotRootsHidesDescendantBadgesAndRestoresTheRoots() {
        val mobileOneRoot = NativeLeaf()
        val mobileTwoRoot = NativeLeaf()
        val wifiRoot = NativeLeaf()
        val finalMobileRoot = NativeLeaf()
        val lease = lease()

        Assert.assertTrue(lease.acquire(listOf(mobileOneRoot, mobileTwoRoot, wifiRoot)))
        Assert.assertTrue(listOf(mobileOneRoot, mobileTwoRoot, wifiRoot).all { it.visibility == 4 })
        Assert.assertEquals(0, finalMobileRoot.visibility)
        lease.release()
        Assert.assertTrue(listOf(mobileOneRoot, mobileTwoRoot, wifiRoot, finalMobileRoot).all { it.visibility == 0 })
    }

    @Test
    fun nativeTransitionSelectsWantedFakeMobileAndWifiRootsOnly() {
        val mobile = NativeLeaf(slot = "mobile")
        val wifi = NativeLeaf(slot = "wifi")
        val hiddenWifi = NativeLeaf(slot = "wifi", wanted = false)
        val finalMobile = NativeLeaf(slot = "mobile")
        val unrelated = NativeLeaf(slot = "battery")
        val selected = NativeIconVisibilityPolicy.fakeNativeSlots(
            listOf(mobile, wifi, hiddenWifi, unrelated), true,
            slot = { it.slot }, wanted = { it.wanted }
        )
        Assert.assertEquals(listOf(mobile, wifi), selected)
        Assert.assertTrue(
            NativeIconVisibilityPolicy.fakeNativeSlots(
                listOf(mobile, wifi, finalMobile), false,
                slot = { it.slot }, wanted = { it.wanted }
            ).isEmpty()
        )
    }

    @Test
    fun nativeVisibilityRequestsStayHiddenAndRestoreTheLatestSystemDecision() {
        val leaf = NativeLeaf()
        val lease = lease()
        Assert.assertTrue(lease.acquire(listOf(leaf)))
        leaf.visibility = lease.requestedVisibility(leaf, 0)
        Assert.assertEquals(4, leaf.visibility)
        Assert.assertEquals(0, lease.visibility(leaf))
        leaf.visibility = lease.requestedVisibility(leaf, 8)
        Assert.assertEquals(8, leaf.visibility)
        Assert.assertEquals(8, lease.visibility(leaf))
        lease.release()
        Assert.assertEquals(8, leaf.visibility)
        Assert.assertEquals(0, lease.requestedVisibility(leaf, 0))
    }

    @Test
    fun nativeVisibilityLeaseDoesNotReserveSpaceForGoneAccessories() {
        val signal = NativeLeaf()
        val technology = NativeLeaf(8)
        val wifiBadge = NativeLeaf(8)
        val lease = lease()
        Assert.assertTrue(lease.acquire(listOf(signal, technology, wifiBadge)))
        Assert.assertEquals(4, signal.visibility)
        Assert.assertEquals(8, technology.visibility)
        Assert.assertEquals(8, wifiBadge.visibility)
        lease.release()
        Assert.assertEquals(0, signal.visibility)
        Assert.assertEquals(8, technology.visibility)
        Assert.assertEquals(8, wifiBadge.visibility)
    }

    @Test
    fun nativeVisibilityReacquisitionDoesNotDeferSystemLayoutUntilRelease() {
        val slot = NativeLeaf()
        val lease = lease()
        Assert.assertTrue(lease.acquire(listOf(slot)))
        slot.visibility = lease.requestedVisibility(slot, 8)
        Assert.assertEquals(8, slot.visibility)
        Assert.assertTrue(lease.acquire(listOf(slot)))
        Assert.assertEquals(8, slot.visibility)
        lease.release()
        Assert.assertEquals(8, slot.visibility)
    }

    @Test
    fun nativeVisibilityReleaseDoesNotOverwriteAnUninterceptedSystemChange() {
        val leaf = NativeLeaf()
        val lease = lease()
        Assert.assertTrue(lease.acquire(listOf(leaf)))
        leaf.visibility = 8
        lease.release()
        Assert.assertEquals(8, leaf.visibility)
    }

    @Test
    fun nativeVisibilityAcquisitionRollsBackWhenAViewRejectsHiding() {
        val first = NativeLeaf()
        val broken = NativeLeaf()
        val lease = NativeIconVisibilityLease(4, object : NativeIconVisibilityLease.Nodes<NativeLeaf> {
            override fun visibility(node: NativeLeaf) = node.visibility
            override fun setVisibility(node: NativeLeaf, visibility: Int) {
                if (node === broken && visibility == 4) throw IllegalStateException("detached")
                node.visibility = visibility
            }
        })
        Assert.assertFalse(lease.acquire(listOf(first, broken)))
        Assert.assertEquals(0, first.visibility)
        Assert.assertEquals(0, broken.visibility)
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
            Assert.assertEquals(if (owns) 0.75f else 0f, SessionPaintPolicy.statusHostControlProgress(
                0, 0.75f, replacement, keepMerged
            ), 0f)
            for (host in intArrayOf(5, 6)) {
                Assert.assertEquals(0.75f, SessionPaintPolicy.statusHostControlProgress(
                    host, 0.75f, replacement, keepMerged
                ), 0f)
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
