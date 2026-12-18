package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DailyPulseBucket
import com.example.core.ReportAccentKind
import com.example.core.ReportBarItem
import com.example.core.ReportChartSlice
import com.example.ui.components.AppDesignTokens
import com.example.ui.components.PremiumSurfaceCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.appColors

@Composable
fun accentForegroundColor(accent: ReportAccentKind): Color {
    val semantic = MaterialTheme.appColors
    return when (accent) {
        ReportAccentKind.PRIMARY -> MaterialTheme.colorScheme.primary
        ReportAccentKind.ESCROW -> semantic.escrow
        ReportAccentKind.SUCCESS -> semantic.success
        ReportAccentKind.WARNING -> semantic.warning
        ReportAccentKind.ERROR -> semantic.error
        ReportAccentKind.INFO -> semantic.info
        ReportAccentKind.GOLD -> semantic.gold
    }
}

@Composable
fun accentBackgroundColor(accent: ReportAccentKind): Color {
    val semantic = MaterialTheme.appColors
    return when (accent) {
        ReportAccentKind.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
        ReportAccentKind.ESCROW -> semantic.escrowBg
        ReportAccentKind.SUCCESS -> semantic.successBg
        ReportAccentKind.WARNING -> semantic.warningBg
        ReportAccentKind.ERROR -> semantic.errorBg
        ReportAccentKind.INFO -> semantic.infoBg
        ReportAccentKind.GOLD -> semantic.goldBg
    }
}

fun accentPdfHex(accent: ReportAccentKind): String = when (accent) {
    ReportAccentKind.PRIMARY -> "#1B365D"
    ReportAccentKind.ESCROW -> "#0F6A4A"
    ReportAccentKind.SUCCESS -> "#146C43"
    ReportAccentKind.WARNING -> "#B26A00"
    ReportAccentKind.ERROR -> "#B3261E"
    ReportAccentKind.INFO -> "#0F5C70"
    ReportAccentKind.GOLD -> "#C9973B"
}

/**
 * Custom Compose Canvas Donut Chart with animated arc sweep and semantic legend.
 */
@Composable
fun AdminReportDonutCard(
    title: String,
    centerLabel: String,
    centerValue: String,
    slices: List<ReportChartSlice>,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    val totalValue = remember(slices) { slices.sumOf { it.value }.coerceAtLeast(1.0) }
    val sliceColors = slices.map { accentForegroundColor(it.accent) }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    var revealed by remember(slices) { mutableStateOf(false) }
    LaunchedEffect(slices) { revealed = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    PremiumSurfaceCard(
        modifier = modifier.semantics { contentDescription = "$title: $centerLabel $centerValue" },
        elevated = true,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.DonutLarge,
                    contentDescription = null,
                    tint = semantic.gold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val wideLayout = maxWidth >= 340.dp
                if (wideLayout) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        DonutRingCanvas(
                            slices = slices,
                            sliceColors = sliceColors,
                            trackColor = trackColor,
                            totalValue = totalValue,
                            sweepProgress = sweepProgress,
                            centerLabel = centerLabel,
                            centerValue = centerValue,
                            modifier = Modifier.size(132.dp)
                        )
                        DonutLegendColumn(
                            slices = slices,
                            sliceColors = sliceColors,
                            totalValue = totalValue,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DonutRingCanvas(
                            slices = slices,
                            sliceColors = sliceColors,
                            trackColor = trackColor,
                            totalValue = totalValue,
                            sweepProgress = sweepProgress,
                            centerLabel = centerLabel,
                            centerValue = centerValue,
                            modifier = Modifier.size(132.dp)
                        )
                        DonutLegendColumn(
                            slices = slices,
                            sliceColors = sliceColors,
                            totalValue = totalValue,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutRingCanvas(
    slices: List<ReportChartSlice>,
    sliceColors: List<Color>,
    trackColor: Color,
    totalValue: Double,
    sweepProgress: Float,
    centerLabel: String,
    centerValue: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val strokePx = 18.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )

            val gapDeg = if (slices.size > 1) 3.5f else 0f
            var currentStart = -90f
            slices.forEachIndexed { idx, slice ->
                val rawSweep = ((slice.value / totalValue) * 360.0).toFloat()
                val drawnSweep = ((rawSweep - gapDeg).coerceAtLeast(2f)) * sweepProgress
                drawArc(
                    color = sliceColors[idx],
                    startAngle = currentStart,
                    sweepAngle = drawnSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
                currentStart += rawSweep
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            Text(
                text = centerLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = centerValue,
                fontFamily = MonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun DonutLegendColumn(
    slices: List<ReportChartSlice>,
    sliceColors: List<Color>,
    totalValue: Double,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        slices.forEachIndexed { idx, slice ->
            val pct = ((slice.value / totalValue) * 100.0).toInt().coerceIn(0, 100)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(sliceColors[idx])
                    )
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${slice.formattedValue} ($pct%)",
                    fontFamily = MonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = sliceColors[idx]
                )
            }
        }
    }
}

/**
 * Horizontal comparative progress bar chart rendered cleanly on Compose Canvas.
 */
@Composable
fun AdminReportHorizontalBarsCard(
    title: String,
    subtitle: String,
    bars: List<ReportBarItem>,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    var revealed by remember(bars) { mutableStateOf(false) }
    LaunchedEffect(bars) { revealed = true }
    val fillProgress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "bar_fill"
    )

    PremiumSurfaceCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (bars.isEmpty()) {
                Text(
                    text = "No breakdown records available for the selected filter window.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                bars.forEach { item ->
                    val barColor = accentForegroundColor(item.accent)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = item.displayValue,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = barColor
                            )
                        }
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                        ) {
                            val r = size.height / 2f
                            drawRoundRect(
                                color = trackColor,
                                cornerRadius = CornerRadius(r, r),
                                size = size
                            )
                            val w = (size.width * item.fraction * fillProgress).coerceAtLeast(
                                if (item.count > 0L) size.height else 0f
                            )
                            if (w > 0f) {
                                drawRoundRect(
                                    color = barColor,
                                    cornerRadius = CornerRadius(r, r),
                                    size = Size(w, size.height)
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = semantic.cardElevated,
                border = BorderStroke(0.6.dp, semantic.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = semantic.escrow,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "BSA s.132 Compliant • Live Firestore telemetry excluding privileged client chats",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/**
 * 7-Day Platform Activity Pulse grouped Canvas bar chart (Matters, Payments, Audits).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminReportPulseChartCard(
    buckets: List<DailyPulseBucket>,
    modifier: Modifier = Modifier
) {
    if (buckets.isEmpty()) return
    val semantic = MaterialTheme.appColors
    val mattersColor = MaterialTheme.colorScheme.primary
    val paymentsColor = semantic.escrow
    val auditsColor = semantic.gold
    val gridColor = semantic.cardBorder

    val maxCount = remember(buckets) {
        buckets.maxOfOrNull { maxOf(it.mattersCount, it.paymentsCount, it.auditsCount) }?.coerceAtLeast(1) ?: 1
    }

    var revealed by remember(buckets) { mutableStateOf(false) }
    LaunchedEffect(buckets) { revealed = true }
    val heightScale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "pulse_bars"
    )

    PremiumSurfaceCard(modifier = modifier, contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Insights, contentDescription = null, tint = semantic.escrow, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = "7-Day Platform Activity Pulse",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Daily volume across legal matters, invoices & security events",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PulseLegendItem("Matters (${buckets.sumOf { it.mattersCount }})", mattersColor)
                PulseLegendItem("Invoices (${buckets.sumOf { it.paymentsCount }})", paymentsColor)
                PulseLegendItem("Audits (${buckets.sumOf { it.auditsCount }})", auditsColor)
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(116.dp)
            ) {
                val h = size.height
                val w = size.width
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { lineFraction ->
                    val y = h * lineFraction
                    drawLine(
                        color = gridColor.copy(alpha = 0.6f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val groupWidth = w / buckets.size.coerceAtLeast(1)
                val barWidth = (groupWidth * 0.2f).coerceIn(5.dp.toPx(), 12.dp.toPx())
                val gap = barWidth * 0.35f
                val clusterWidth = (barWidth * 3f) + (gap * 2f)

                buckets.forEachIndexed { idx, bucket ->
                    val groupStart = (idx * groupWidth) + ((groupWidth - clusterWidth) / 2f)
                    val values = listOf(
                        bucket.mattersCount to mattersColor,
                        bucket.paymentsCount to paymentsColor,
                        bucket.auditsCount to auditsColor
                    )
                    values.forEachIndexed { bIdx, (count, color) ->
                        val frac = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                        val barH = if (count > 0) (h * 0.9f * frac * heightScale).coerceAtLeast(4.dp.toPx()) else 2.dp.toPx()
                        val x = groupStart + bIdx * (barWidth + gap)
                        val y = h - barH
                        drawRoundRect(
                            color = if (count > 0) color else color.copy(alpha = 0.2f),
                            topLeft = Offset(x, y),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                buckets.forEach { bucket ->
                    Text(
                        text = bucket.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun PulseLegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Compact 2-column Governance & Integrity Scorecard Strip for Executive Reports.
 */
@Composable
fun AdminExecutiveScorecardGrid(
    highlights: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    val semantic = MaterialTheme.appColors
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        highlights.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { (title, metric) ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = AppDesignTokens.InputShape,
                        color = semantic.cardElevated,
                        border = BorderStroke(0.8.dp, semantic.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = metric,
                                fontFamily = MonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
