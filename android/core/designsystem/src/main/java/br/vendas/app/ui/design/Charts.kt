package br.vendas.app.ui.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import br.vendas.app.core.designsystem.R
import br.vendas.app.ui.theme.AppTheme

/**
 * One bar: its label under the axis, its value and the short text shown above it.
 * [spokenLabel] is what TalkBack reads instead of a shortened label ("Março" for "M").
 */
data class Bar(
    val label: String,
    val value: Long,
    val valueLabel: String,
    val highlighted: Boolean = false,
    val spokenLabel: String = label,
    val clickable: Boolean = true,
)

/**
 * Vertical bars with rounded tops: the highlighted bar in green, the others in a
 * warm light tone. Tapping a bar calls [onBarClick]. The colors can be swapped to
 * draw it on the green hero card.
 */
@Composable
fun BarChart(
    bars: List<Bar>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 110.dp,
    onBarClick: ((Int) -> Unit)? = null,
    highlightColor: Color = AppTheme.colors.inverseCard,
    barColor: Color = AppTheme.colors.cardBorder,
    highlightTextColor: Color = AppTheme.colors.inverseCard,
    textColor: Color = AppTheme.colors.muted,
    showValues: Boolean = true,
    spacing: Dp = 8.dp,
) {
    val max = (bars.maxOfOrNull { it.value } ?: 0L).coerceAtLeast(1L)
    val openLabels = bars.map { stringResource(R.string.chart_open_bar, it.spokenLabel) }
    Row(
        modifier
            .fillMaxWidth()
            // Twelve bars are too narrow to tap one by one (under 48dp each), so the whole chart
            // is one touch target that opens the bar under the finger, and TalkBack offers one
            // "Abrir <mês>" action per bar instead of twelve tiny buttons.
            .then(if (onBarClick != null) Modifier.pointerInput(bars, onBarClick) { tapToBar(bars, onBarClick) } else Modifier)
            .semantics {
                contentDescription = bars.joinToString { "${it.spokenLabel}: ${it.valueLabel}" }
                if (onBarClick != null) {
                    customActions = bars.mapIndexedNotNull { index, bar ->
                        if (bar.clickable) CustomAccessibilityAction(openLabels[index]) {
                            onBarClick(index)
                            true
                        } else null
                    }
                }
            },
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.Bottom,
    ) {
        bars.forEach { bar ->
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (showValues) {
                    Text(
                        bar.valueLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bar.highlighted) highlightTextColor else textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        textAlign = TextAlign.Center,
                    )
                }
                Box(Modifier.height(chartHeight).fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.BottomCenter) {
                    val fraction = bar.value.toFloat() / max
                    Box(
                        Modifier
                            .widthIn(max = 34.dp)
                            .fillMaxWidth()
                            .fillMaxHeight(fraction.coerceAtLeast(if (bar.value > 0) 0.04f else 0.03f))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(if (bar.highlighted) highlightColor else barColor),
                    )
                }
                Text(
                    bar.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (bar.highlighted) highlightTextColor else textColor,
                    modifier = Modifier.padding(top = 6.dp),
                    maxLines = 1,
                )
            }
        }
    }
}

data class Slice(val label: String, val value: Long, val color: Color)

/** Ring chart with the total in the middle, like the reference "Sales" donut. */
@Composable
fun DonutChart(
    slices: List<Slice>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 150.dp,
) {
    val total = slices.sumOf { it.value }.coerceAtLeast(1L)
    val track = AppTheme.colors.track
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = 18.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            var start = -90f
            slices.filter { it.value > 0 }.forEach { slice ->
                val sweep = 360f * slice.value / total
                drawArc(slice.color, start, sweep - 1.5f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(centerValue, style = MaterialTheme.typography.titleLarge, color = AppTheme.colors.ink)
            Text(centerLabel, style = MaterialTheme.typography.labelSmall, color = AppTheme.colors.muted)
        }
    }
}

@Composable
fun Legend(color: Color, label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted)
            Text(value, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
        }
    }
}

/** A ranked line with a horizontal bar, like the reference "Outcome statistics". */
@Composable
fun RankedBar(
    rank: Int,
    title: String,
    detail: String,
    value: String,
    fraction: Float,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$rank", style = AppTheme.type.sectionTitle, color = AppTheme.colors.muted, modifier = Modifier.width(22.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = AppTheme.colors.muted)
            }
            Text(value, style = MaterialTheme.typography.titleSmall, color = AppTheme.colors.ink)
        }
        ProgressLine(fraction, Modifier.padding(start = 22.dp, top = 8.dp), color = AppTheme.colors.tomato, height = 6.dp)
    }
}

/** Calls [onBarClick] with the bar under a tap, when that bar can be opened. */
private suspend fun PointerInputScope.tapToBar(bars: List<Bar>, onBarClick: (Int) -> Unit) {
    detectTapGestures { offset ->
        val index = (offset.x / size.width * bars.size).toInt().coerceIn(0, bars.lastIndex)
        if (bars[index].clickable) onBarClick(index)
    }
}
