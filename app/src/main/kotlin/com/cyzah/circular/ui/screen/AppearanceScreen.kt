package com.cyzah.circular.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cyzah.circular.core.network.SystemUiTechnologyLabels
import com.cyzah.circular.domain.settings.DualStyle
import com.cyzah.circular.domain.settings.DualStyleAvailability
import com.cyzah.circular.domain.settings.SettingsSchema
import com.cyzah.circular.ui.components.CircularIcons
import com.cyzah.circular.ui.state.SettingsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val dualStyleLabels = listOf("双层信号", "四点分组", "双卡胶囊", "DUO", "等分环", "堆叠环")
private val singleStyleLabels = listOf("简约圆环", "", "单卡胶囊", "DUO", "等分环", "堆叠环")

@Composable
internal fun AppearanceScreen(state: SettingsState, onSubpage: (SettingsSubpage) -> Unit) {
    val revision = state.revision
    val style = remember(revision) { state.style() }
    var showTechnologySheet by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val technologyLabels by produceState(initialValue = emptyList<String>(), context) {
        value = withContext(Dispatchers.IO) {
            SystemUiTechnologyLabels.read(context.applicationContext)
        }
    }
    if (!state.dualSimKnown) {
        Section("正在读取活动 SIM 状态") {}
    } else {
        val availableStyles = remember(state.dualSimAvailable) {
            DualStyle.values().filter { DualStyleAvailability.allows(it, state.dualSimAvailable) }
        }
        val availableStyleLabels = availableStyles.map {
            if (state.dualSimAvailable) dualStyleLabels[it.ordinal] else singleStyleLabels[it.ordinal]
        }
        Section(if (state.dualSimAvailable) "双卡样式" else "单卡样式") {
            ChoicePreference(
                title = "排列方式",
                options = availableStyleLabels,
                selected = availableStyles.indexOf(style).coerceAtLeast(0),
                darkTheme = state.darkTheme,
                onSelect = { state.selectStyle(availableStyles[it]) },
            )
            val showSignalDisplay = state.dualSimAvailable && (style == DualStyle.GROUPED
                    || style == DualStyle.CAPSULE || style == DualStyle.DUO || style == DualStyle.EQUAL_RING
                    || style == DualStyle.STACKED_RING)
            val dataOnly = state.dataOnly(style)
            AnimatedVisibility(
                visible = showSignalDisplay,
                enter = fadeIn(tween(220)) + expandVertically(tween(260)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(220)),
            ) {
                ChoicePreference(
                    title = "信号显示",
                    options = listOf("仅数据卡", "双卡"),
                    selected = if (dataOnly) 0 else 1,
                    darkTheme = state.darkTheme,
                ) { index -> state.setSignalDataOnly(style, index == 0) }
            }
            val showEqualRingLayout = showSignalDisplay && style == DualStyle.EQUAL_RING && !dataOnly
            val equalRingVertical = state.bool(SettingsSchema.EQUAL_RING_VERTICAL, false)
            val equalRingDataCardEnd = state.bool(SettingsSchema.EQUAL_RING_DATA_CARD_END, false)
            AnimatedVisibility(
                visible = showEqualRingLayout,
                enter = fadeIn(tween(220)) + expandVertically(tween(260)),
                exit = fadeOut(tween(180)) + shrinkVertically(tween(220)),
            ) {
                ChoicePreference(
                    title = "信号环排布",
                    options = listOf(
                        "左右排布（数据卡在左）",
                        "左右排布（数据卡在右）",
                        "上下排布（数据卡在上）",
                        "上下排布（数据卡在下）",
                    ),
                    selected = (if (equalRingVertical) 2 else 0) + (if (equalRingDataCardEnd) 1 else 0),
                    darkTheme = state.darkTheme,
                ) { index ->
                    state.setBoolean(SettingsSchema.EQUAL_RING_VERTICAL, index >= 2)
                    state.setBoolean(SettingsSchema.EQUAL_RING_DATA_CARD_END, index % 2 == 1)
                }
            }
        }
    }
    Section("外观调整") {
        AppearanceSubpagePreference("图标比例", "图标尺寸、粗细与网络制式文字") {
            onSubpage(SettingsSubpage.ICON_SCALE)
        }
        AppearanceSubpagePreference("电量与布局", "电量数字与内容排列") {
            onSubpage(SettingsSubpage.BATTERY_LAYOUT)
        }
        AppearanceSubpagePreference("状态颜色", "充电、低电量、省电与性能模式") {
            onSubpage(SettingsSubpage.STATUS_COLORS)
        }
        if (style != DualStyle.EQUAL_RING) AppearanceSubpagePreference("内容位置微调", "上下开口和电量环中的内容位置细调", onClick = {
            onSubpage(SettingsSubpage.CONTENT_POSITIONS)
        })
        AppearanceSubpagePreference("网络制式文本", "读取本机支持的网络制式，分别自定义显示文本") {
            showTechnologySheet = true
        }
    }
    TechnologyTextSheet(
        state = state,
        labels = technologyLabels,
        show = showTechnologySheet,
        onDismissRequest = { showTechnologySheet = false },
    )
}

@Composable
private fun AppearanceSubpagePreference(title: String, summary: String? = null, onClick: () -> Unit) {
    BasicComponent(title = title, summary = summary, insideMargin = SettingsRowInsets,
        onClick = onClick, endActions = {
            Icon(CircularIcons.ChevronDown, contentDescription = null,
                modifier = Modifier.size(20.dp).rotate(-90f), tint = MiuixTheme.colorScheme.onSurface)
        })
}