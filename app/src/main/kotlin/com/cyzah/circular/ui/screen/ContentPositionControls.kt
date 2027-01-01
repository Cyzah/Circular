package com.cyzah.circular.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.cyzah.circular.domain.settings.ContentOffsets
import com.cyzah.circular.domain.settings.DualStyle
import com.cyzah.circular.domain.settings.SettingsSchema
import com.cyzah.circular.domain.settings.SettingsRowSerializer
import com.cyzah.circular.domain.settings.StatusBarIconOffset
import com.cyzah.circular.core.graphics.geometry.RingGapPolicy
import com.cyzah.circular.data.settings.SharedPreferencesSettingsStore
import com.cyzah.circular.ui.state.SettingsState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun ContentPositionControls(state: SettingsState) {
    var statusBarOpen by rememberSaveable { mutableStateOf(false) }
    var topOpen by rememberSaveable { mutableStateOf(false) }
    var centerOpen by rememberSaveable { mutableStateOf(false) }
    var bottomOpen by rememberSaveable { mutableStateOf(false) }
    ExpandableSection("状态栏整图标位置", statusBarOpen, state.darkTheme, { statusBarOpen = !statusBarOpen }) {
        StatusBarIconPositionControls(state)
    }
    val stackedRing = state.style() == DualStyle.STACKED_RING
    ExpandableSection("上部开口内容", topOpen, state.darkTheme, { topOpen = !topOpen }) {
        ContentPositionSlot(
            state, "上部开口内容", "top_content_offset_x_half_px", "top_content_offset_y_half_px",
            if (stackedRing) "调整左上角电量数字的位置；未开启“显示电量数字”时此功能不生效。" else null
        )
    }
    ExpandableSection("环内内容", centerOpen, state.darkTheme, { centerOpen = !centerOpen }) {
        ContentPositionSlot(
            state, "环内内容", "center_content_offset_x_half_px", "center_content_offset_y_half_px",
            if (stackedRing) "调整环心 Wi-Fi / 网络制式的位置。" else null
        )
    }
    ExpandableSection("下部开口内容", bottomOpen, state.darkTheme, { bottomOpen = !bottomOpen }) {
        ContentPositionSlot(
            state, "下部开口内容", "bottom_content_offset_x_half_px", "bottom_content_offset_y_half_px",
            if (stackedRing) "调整右下角信号栏的位置，圆环会自动重新让位。" else null
        )
    }
    FixedBottomOpeningControls(state)
}

@Composable
private fun StatusBarIconPositionControls(state: SettingsState) {
    val revision = state.revision
    val values = remember(state) { SharedPreferencesSettingsStore(state.prefs) }
    val offset = remember(revision) { SettingsRowSerializer.statusBarIconOffset(values) }
    val xKey = SettingsSchema.STATUS_BAR_ICON_OFFSET_X_HALF_PX
    val yKey = SettingsSchema.STATUS_BAR_ICON_OFFSET_Y_HALF_PX
    Column(modifier = Modifier.fillMaxWidth().padding(
        start = SettingsContentPadding, end = SettingsContentPadding, top = SettingsContentPadding
    )) {
        Text(
            "仅作用于状态栏折叠态。向左移动时左侧图标会自动让出空间，保持原间距且不会重叠；展开和收起动画从实际位置衔接到控制中心位置，防烧屏漂移继续生效。",
            style = MiuixTheme.textStyles.body2,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(SettingsContentPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("X ${pixelValue(offset.xHalfPx)} · Y ${pixelValue(offset.yHalfPx)}", style = MiuixTheme.textStyles.body1,
            modifier = Modifier.weight(1f).semantics { heading() })
        TextButton(
            text = "复位",
            enabled = offset.xHalfPx != 0 || offset.yHalfPx != 0,
            modifier = Modifier.semantics { contentDescription = "复位状态栏整图标位置" },
            onClick = {
                state.setInt(xKey, 0)
                state.setInt(yKey, 0)
                state.flushSettings()
            },
        )
    }
    ContentPositionAxis(
        state, "状态栏整图标", "X 横向", xKey, offset.xHalfPx,
        minimum = StatusBarIconOffset.MIN_HALF_STEPS,
        maximum = StatusBarIconOffset.MAX_HALF_STEPS
    ) { SettingsRowSerializer.statusBarIconOffset(values).xHalfPx }
    ContentPositionAxis(
        state, "状态栏整图标", "Y 纵向", yKey, offset.yHalfPx,
        minimum = StatusBarIconOffset.MIN_HALF_STEPS,
        maximum = StatusBarIconOffset.MAX_HALF_STEPS
    ) { SettingsRowSerializer.statusBarIconOffset(values).yHalfPx }
}

@Composable
private fun FixedBottomOpeningControls(state: SettingsState) {
    val revision = state.revision
    val style = state.style()
    val defaultAngle = 0
    val angle = remember(revision, defaultAngle) { RingGapPolicy.clampFixedBottomOpeningTenths(
        state.int(SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS, defaultAngle)
    ) }
    val enabled = remember(revision) { state.bool(SettingsSchema.FIXED_BOTTOM_OPENING, false) }
    val angleText = key(style) { rememberTextFieldState(formatAngleTenths(angle)) }
    var angleFocused by remember { mutableStateOf(false) }
    val parsedAngle = openingAngleTenths(angleText.text.toString())
    val invalid = angleText.text.isNotEmpty() && parsedAngle == null

    fun saveEditedAngle(value: String = angleText.text.toString()) {
        if (!angleFocused || state.style() != style) return
        openingAngleTenths(value)?.let { tenths ->
            if (tenths != state.int(SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS, defaultAngle)) {
                state.setInt(SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS, tenths)
            }
        }
    }
    LaunchedEffect(state, angleText, angle, enabled, angleFocused) {
        if (state.style() == style && (!enabled || !angleFocused)) {
            val current = RingGapPolicy.clampFixedBottomOpeningTenths(
                state.int(SettingsSchema.FIXED_BOTTOM_OPENING_ANGLE_TENTHS, defaultAngle))
            val formatted = formatAngleTenths(current)
            if (angleText.text.toString() != formatted) angleText.setTextAndPlaceCursorAtEnd(formatted)
        }
    }
    LaunchedEffect(state, angleText) {
        snapshotFlow { angleText.text.toString() }.collect { saveEditedAngle(it) }
    }
    // Flush before focus, visibility or composition changes can cancel the text observer.
    DisposableEffect(state, angleText) {
        onDispose { saveEditedAngle() }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            Toggle(
                title = "下部开口大小固定",
                checked = enabled,
                summary = if (style == DualStyle.STACKED_RING)
                    "固定右下角信号栏的环开口大小"
                else
                    "只应用于普通圆环样式",
                onChange = {
                    saveEditedAngle()
                    state.setBoolean(SettingsSchema.FIXED_BOTTOM_OPENING, it)
                }
            )
            AnimatedVisibility(visible = enabled) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                        .padding(start = SettingsContentPadding, end = SettingsContentPadding,
                            bottom = SettingsContentPadding)
                ) {
                    TextField(
                        state = angleText,
                        label = "自定义开口大小（°）",
                        lineLimits = TextFieldLineLimits.SingleLine,
                        trailingIcon = {
                            Text(
                                "推荐60°  ",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.55f),
                                maxLines = 1,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth().onFocusChanged { focus ->
                            if (angleFocused && !focus.isFocused) saveEditedAngle()
                            angleFocused = focus.isFocused
                        }
                    )
                    if (invalid) {
                        Text(
                            "请输入 0 至 80.0 之间的角度",
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun openingAngleTenths(value: String): Int? {
    if (!value.matches(Regex("[0-9]{0,2}(\\.[0-9]?)?"))) return null
    val degrees = value.toFloatOrNull() ?: return null
    if (!degrees.isFinite() || degrees < 0.0f || degrees > 80.0f) return null
    return Math.round(degrees * 10.0f)
        .coerceIn(0, RingGapPolicy.MAX_FIXED_BOTTOM_OPENING_TENTHS)
}

private fun formatAngleTenths(tenths: Int): String = "${tenths / 10}.${tenths % 10}"

@Composable
private fun ContentPositionSlot(
    state: SettingsState,
    title: String,
    xKey: String,
    yKey: String,
    description: String? = null
) {
    val revision = state.revision
    val values = remember(state) { SharedPreferencesSettingsStore(state.prefs) }
    fun read(key: String) = SettingsRowSerializer.contentOffset(
        values, key, key.removeSuffix("_half_px") + "_px")
    val x = remember(revision, xKey) { read(xKey) }
    val y = remember(revision, yKey) { read(yKey) }
    if (description != null) {
        Column(modifier = Modifier.fillMaxWidth().padding(
            start = SettingsContentPadding, end = SettingsContentPadding, top = SettingsContentPadding
        )) {
            Text(
                description,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(SettingsContentPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("X ${pixelValue(x)} · Y ${pixelValue(y)}", style = MiuixTheme.textStyles.body1,
            modifier = Modifier.weight(1f).semantics { heading() })
        TextButton(
            text = "复位",
            enabled = x != 0 || y != 0,
            modifier = Modifier.semantics { contentDescription = "复位$title" },
            onClick = {
                state.setInt(xKey, 0)
                state.setInt(yKey, 0)
                state.flushSettings()
            },
        )
    }
    ContentPositionAxis(state, title, "X 横向", xKey, x) { read(xKey) }
    ContentPositionAxis(state, title, "Y 纵向", yKey, y) { read(yKey) }
}

@Composable
private fun ContentPositionAxis(state: SettingsState, slot: String, axis: String, key: String, value: Int,
                                minimum: Int = ContentOffsets.MIN_HALF_STEPS,
                                maximum: Int = ContentOffsets.MAX_HALF_STEPS,
                                readCurrent: () -> Int) {
    IntSlider(
        title = axis,
        value = value,
        minimum = minimum,
        maximum = maximum,
        step = 1,
        suffix = " px",
        formatValue = ::pixelValue,
        onChangeFinished = state::flushSettings,
        onDiscreteChange = { state.setInt(key, it) },
        onChange = { state.setIntContinuously(key, it) },
    )
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(start = SettingsContentPadding, end = SettingsContentPadding, bottom = SettingsContentPadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(
            text = "− 0.5 px",
            enabled = value > minimum,
            modifier = Modifier.weight(1f).semantics { contentDescription = "$slot $axis 减少 0.5 物理像素" },
            onClick = {
                val current = readCurrent()
                state.setInt(key, (current - 1).coerceAtLeast(minimum))
            },
        )
        TextButton(
            text = "+ 0.5 px",
            enabled = value < maximum,
            modifier = Modifier.weight(1f).semantics { contentDescription = "$slot $axis 增加 0.5 物理像素" },
            onClick = {
                val current = readCurrent()
                state.setInt(key, (current + 1).coerceAtMost(maximum))
            },
        )
    }
}

private fun pixelValue(halfSteps: Int): String =
    if (halfSteps % 2 == 0) "${halfSteps / 2} px" else "${halfSteps / 2f} px"
