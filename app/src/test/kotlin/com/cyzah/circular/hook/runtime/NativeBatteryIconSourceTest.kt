package com.cyzah.circular.hook.runtime

import com.cyzah.circular.core.graphics.animation.NativeBatteryShapeMotion
import com.cyzah.circular.core.graphics.animation.NativeClosingMotion
import com.cyzah.circular.core.graphics.geometry.BatteryShapeGeometry
import org.junit.Assert
import org.junit.Test

class NativeBatteryIconSourceTest {
    private class Node(
        val icon: Boolean = false,
        val ink: NativeClosingMotion.Bounds = NativeClosingMotion.Bounds(14f, 8f, 42f, 24f),
        var visible: Boolean = true,
        val children: MutableList<Node> = mutableListOf()
    )

    private val nodes = object : NativeBatteryIconSource.Nodes<Node> {
        override fun visible(node: Node) = node.visible
        override fun icon(node: Node) = node.icon
        override fun children(node: Node): Iterable<Node> = node.children
    }

    @Test
    fun rightChargingIndicatorDoesNotExtendTheAnimationBattery() {
        val icon = Node(icon = true)
        val lightning = Node(ink = NativeClosingMotion.Bounds(47f, 9f, 55f, 23f))
        val root = Node(ink = NativeClosingMotion.Bounds(14f, 8f, 55f, 24f),
            children = mutableListOf(icon, lightning))

        val selected = requireNotNull(NativeBatteryIconSource.find(root, null, nodes))

        Assert.assertSame(icon, selected)
        assertCompleteBattery(selected.ink)
    }

    @Test
    fun outsideReadoutWidthDoesNotChangeTheAnimationBattery() {
        val icon = Node(icon = true)
        for (readoutWidth in listOf(8f, 16f, 24f)) {
            val number = Node(ink = NativeClosingMotion.Bounds(47f, 8f, 47f + readoutWidth, 24f))
            val root = Node(ink = NativeClosingMotion.Bounds(14f, 8f, 47f + readoutWidth, 24f),
                children = mutableListOf(number, icon))

            val selected = requireNotNull(NativeBatteryIconSource.find(root, null, nodes))

            Assert.assertSame(icon, selected)
            assertCompleteBattery(selected.ink)
        }
    }

    @Test
    fun iconReferenceWinsOverOtherNamedCandidatesInsideTheBattery() {
        val icon = Node()
        val other = Node(icon = true)
        val wrapper = Node(children = mutableListOf(icon))
        val root = Node(children = mutableListOf(other, wrapper))

        Assert.assertSame(icon, NativeBatteryIconSource.find(root, icon, nodes))
    }

    @Test
    fun nestedIconCanBeFoundWithoutAnOemFieldReference() {
        val icon = Node(icon = true)
        val wrapper = Node(children = mutableListOf(icon))
        val root = Node(children = mutableListOf(wrapper, Node()))

        Assert.assertSame(icon, NativeBatteryIconSource.find(root, null, nodes))
    }

    @Test
    fun missingOrAmbiguousIconsNeverFallBackToTheEntireBatteryContainer() {
        Assert.assertNull(NativeBatteryIconSource.find(Node(), null, nodes))
        Assert.assertNull(NativeBatteryIconSource.find(
            Node(children = mutableListOf(Node(icon = true), Node(icon = true))), null, nodes))
        val root = Node(icon = true)
        Assert.assertNull(NativeBatteryIconSource.find(root, root, nodes))
    }

    @Test
    fun hiddenAndDetachedIconReferencesPreserveNativeFallback() {
        val hiddenIcon = Node(icon = true, visible = false)
        val root = Node(children = mutableListOf(hiddenIcon))
        Assert.assertNull(NativeBatteryIconSource.find(root, hiddenIcon, nodes))
        Assert.assertNull(NativeBatteryIconSource.find(root, Node(icon = true), nodes))
        val icon = Node(icon = true)
        val hiddenWrapper = Node(visible = false, children = mutableListOf(icon))
        Assert.assertNull(NativeBatteryIconSource.find(
            Node(children = mutableListOf(hiddenWrapper)), icon, nodes))
    }

    @Test
    fun insideReadoutUsesVisibleHollowIconWhenTheRegularReferenceIsGone() {
        val regular = Node(icon = true, visible = false)
        val hollow = Node(icon = true)
        val root = Node(children = mutableListOf(
            Node(children = mutableListOf(regular, hollow)), Node()))

        Assert.assertSame(hollow, NativeBatteryIconSource.find(root, regular, nodes))
    }

    @Test
    fun switchingReadoutModesFollowsTheVisibleBatteryIcon() {
        val regular = Node(icon = true)
        val hollow = Node(icon = true, visible = false)
        val root = Node(children = mutableListOf(regular, hollow))

        Assert.assertSame(regular, NativeBatteryIconSource.find(root, regular, nodes))
        regular.visible = false
        hollow.visible = true
        Assert.assertSame(hollow, NativeBatteryIconSource.find(root, regular, nodes))
        regular.visible = true
        hollow.visible = false
        Assert.assertSame(regular, NativeBatteryIconSource.find(root, regular, nodes))
    }

    @Test
    fun malformedViewTreesDoNotHangOrSelectTheContainer() {
        val root = Node()
        root.children.add(root)
        Assert.assertNull(NativeBatteryIconSource.find(root, null, nodes))
    }

    @Test
    fun outsideReadoutSpaceIsRemovedFromTheWholeExpandedRowWithoutStretchingTheShell() {
        // Device: 91px icon + 83px external readout, shell ink is 74px wide.
        val shift = NativeBatteryIconSource.compactOffset(0f, 174f, 0f, 91f, false)
        val source = NativeBatteryIconSource.translated(
            NativeClosingMotion.Bounds(303f, 54f, 377f, 95f), shift, 0f)
        val target = NativeClosingMotion.Bounds(452f, 75f, 459f, 82f)
        val shape = BatteryShapeGeometry()

        Assert.assertTrue(NativeBatteryShapeMotion.updateOpening(shape, source, target, 1f, 7f, 7f))
        Assert.assertEquals(386f, shape.centreX - shape.width / 2f, .001f)
        Assert.assertEquals(460f, shape.centreX + shape.width / 2f, .001f)
        Assert.assertEquals(74f, shape.width, .001f)
        // Both SIMs retain their original gap to the battery after compaction.
        Assert.assertEquals(242f, 159f + shift, .001f)
        Assert.assertEquals(320f, 237f + shift, .001f)
        Assert.assertTrue(NativeBatteryShapeMotion.update(shape, source, target, 1f, 7f, 7f))
        Assert.assertEquals(455.5f, shape.centreX, .001f)
    }

    @Test
    fun hiddenAccessorySpaceUsesLayoutBoundsRatherThanTheShellsOpticalInset() {
        Assert.assertEquals(0f, NativeBatteryIconSource.compactOffset(0f, 91f, 0f, 91f, false), 0f)
        Assert.assertEquals(26f, NativeBatteryIconSource.compactOffset(0f, 117f, 0f, 91f, false), 0f)
        Assert.assertEquals(80f, NativeBatteryIconSource.compactOffset(7f, 178f, 7f, 98f, false), 0f)
        Assert.assertEquals(-83f, NativeBatteryIconSource.compactOffset(0f, 174f, 83f, 174f, true), 0f)
        Assert.assertEquals(0f, NativeBatteryIconSource.compactOffset(
            0f, 174f, 0f, 91f, false, keepOutsideSpace = true), 0f)
    }

    @Test
    fun iconNamesExcludeTheMeterContainerChargingIndicatorAndReadout() {
        Assert.assertTrue(NativeBatteryIconSource.isIcon(
            "battery_icon", "android.widget.ImageView"))
        Assert.assertTrue(NativeBatteryIconSource.isIcon(
            null, "com.android.systemui.statusbar.views.MiuiBatteryMeterIconView"))
        Assert.assertTrue(NativeBatteryIconSource.isIcon(
            "battery_image", "android.widget.ImageView"))
        Assert.assertTrue(NativeBatteryIconSource.isIcon(
            "hollow_battery_image", "android.widget.ImageView"))
        Assert.assertTrue(NativeBatteryIconSource.isIcon(
            null, "com.android.systemui.statusbar.views.MiuiHollowBatteryMeterIconView"))
        Assert.assertFalse(NativeBatteryIconSource.isIcon(
            "battery", "com.android.systemui.statusbar.views.MiuiBatteryMeterView"))
        Assert.assertFalse(NativeBatteryIconSource.isIcon("battery_charging", "android.widget.ImageView"))
        Assert.assertFalse(NativeBatteryIconSource.isIcon("battery_percent", "android.widget.TextView"))
    }

    private fun assertCompleteBattery(source: NativeClosingMotion.Bounds) {
        val target = NativeClosingMotion.Bounds(96f, 76f, 104f, 84f)
        val shape = BatteryShapeGeometry()
        Assert.assertTrue(NativeBatteryShapeMotion.update(shape, source, target, 0f, 8f, 8f))
        Assert.assertEquals(28f, shape.width, .001f)
        Assert.assertEquals(16f, shape.height, .001f)
        Assert.assertEquals(28f, shape.centreX, .001f)
        Assert.assertEquals(16f, shape.centreY, .001f)
    }
}
