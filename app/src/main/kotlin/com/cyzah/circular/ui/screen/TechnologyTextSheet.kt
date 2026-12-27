package com.cyzah.circular.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cyzah.circular.data.settings.ConfigProvider
import com.cyzah.circular.domain.settings.TechnologyEditLayout
import com.cyzah.circular.domain.settings.TechnologyTextMapping
import com.cyzah.circular.ui.components.LocalCircularPageBackdrop
import com.cyzah.circular.ui.state.SettingsState
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun TechnologyTextSheet(
    state: SettingsState,
    labels: List<String>,
    show: Boolean,
    onDismissRequest: () -> Unit,
) {
    val fields = remember(labels) { labels.associateWith { TextFieldState("") } }
    LaunchedEffect(show, labels) {
        if (show && labels.isNotEmpty()) {
            val restored = TechnologyTextMapping.restore(ConfigProvider.technologyText(state.prefs), labels)
            for (label in labels) {
                fields.getValue(label).setTextAndPlaceCursorAtEnd(restored[label].orEmpty())
            }
        }
    }
    GlassDialog(
        onDismissRequest = onDismissRequest,
        show = show,
        backdrop = LocalCircularPageBackdrop.current,
        title = "网络制式文本",
        largeScreen = false,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "以下制式读取自本机 SystemUI。留空保持原生显示，输入自定义文本后点“保存”生效。",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            if (labels.isEmpty()) {
                Text(
                    text = "正在读取本机网络制式…",
                    style = MiuixTheme.textStyles.body1,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            } else {
                TechnologyEditGrid(labels, fields)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(text = "取消", onClick = onDismissRequest, modifier = Modifier.weight(1f))
                TextButton(
                    text = "保存",
                    enabled = labels.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        val edits = LinkedHashMap<String, String>()
                        for (label in labels) {
                            edits[label] = fields.getValue(label).text.toString()
                        }
                        state.setTechnologyText(TechnologyTextMapping.serialize(labels, edits))
                        onDismissRequest()
                    },
                )
            }
        }
    }
}

@Composable
private fun TechnologyEditGrid(labels: List<String>, fields: Map<String, TextFieldState>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = TechnologyEditLayout.columns(maxWidth.value).coerceAtMost(labels.size)
        val spacing = TechnologyEditLayout.SPACING_DP.dp
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            labels.chunked(columns).forEach { rowLabels ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    for (label in rowLabels) {
                        TechnologyEditCell(
                            label = label,
                            field = fields.getValue(label),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - rowLabels.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun TechnologyEditCell(label: String, field: TextFieldState, modifier: Modifier = Modifier) {
    val colors = MiuixTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier.height(48.dp).clip(shape).background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outline.copy(alpha = 0.25f), shape),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.body1,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
            )
        }
        Box(Modifier.width(1.dp).height(24.dp).background(colors.dividerLine))
        BasicTextField(
            state = field,
            modifier = Modifier.weight(1f).fillMaxHeight().padding(horizontal = 8.dp),
            textStyle = MiuixTheme.textStyles.body1.copy(
                color = colors.onSurface,
                textAlign = TextAlign.Center,
            ),
            cursorBrush = SolidColor(colors.primary),
            lineLimits = TextFieldLineLimits.SingleLine,
            decorator = TextFieldDecorator { inner ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (field.text.isEmpty()) {
                        Text(
                            text = "自定义",
                            style = MiuixTheme.textStyles.body2,
                            color = colors.onSurfaceVariantSummary.copy(alpha = 0.70f),
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                        )
                    }
                    inner()
                }
            },
        )
    }
}