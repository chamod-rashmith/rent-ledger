package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CurrencyFormat
import com.example.domain.MonthlyAnalyticsPoint
import com.example.domain.PaymentMethodBreakdown
import com.example.ui.theme.LedgerNumberMediumStyle
import com.example.ui.theme.LedgerNumberSmallStyle
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

private val ChartDashPathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
private val OccupancyYTicks = listOf("100%", "50%", "0%")
private val OccupancyGridFractions = floatArrayOf(0f, 0.5f, 1f)

/**
 * Recharts-style interactive grouped bar chart comparing monthly Expected vs Collected rent,
 * with dashed CartesianGrid lines, rounded top bar corners, spring entry animation,
 * and tap-to-inspect active column highlight + tooltip card.
 */
@Composable
fun MonthlyRentCollectionBarChart(
    points: List<MonthlyAnalyticsPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, points.lastIndex)
    val selectedPoint = points[safeIndex]

    val maxCents = remember(points) {
        val rawMax = points.maxOfOrNull { max(it.expectedCents, it.collectedCents) } ?: 0L
        niceCeilingCents(rawMax)
    }

    val animationProgress = remember { Animatable(0f) }
    LaunchedEffect(points) {
        animationProgress.snapTo(0f)
        animationProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val collectedColor = MaterialTheme.colorScheme.primary
    val collectedLightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
    val expectedColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.34f)
    val expectedBorderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
    val cursorHighlightColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val yAxisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        // Legend + Interactive Tooltip Summary Strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChartLegendItem(
                    color = collectedColor,
                    label = stringResource(R.string.analytics_legend_collected),
                )
                ChartLegendItem(
                    color = expectedBorderColor,
                    label = stringResource(R.string.analytics_legend_expected),
                )
            }
            Text(
                text = stringResource(R.string.analytics_tap_bar_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Recharts-inspired interactive tooltip readout for the selected bar column
        SelectedMonthTooltipBanner(
            point = selectedPoint,
            modifier = Modifier.testTag("analytics_collection_tooltip"),
        )

        Spacer(modifier = Modifier.height(16.dp))

        val yTicks = remember(maxCents) {
            listOf(maxCents, (maxCents * 2L) / 3L, maxCents / 3L, 0L)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            // Fixed Y-axis currency labels
            Column(
                modifier = Modifier
                    .width(54.dp)
                    .fillMaxHeight()
                    .padding(bottom = 28.dp, top = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                yTicks.forEach { tick ->
                    Text(
                        text = CurrencyFormat.formatCentsCompact(tick),
                        style = LedgerNumberSmallStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = yAxisLabelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }

            // Scrollable / responsive chart area
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val minSlotWidth = if (points.size > 6) 52.dp else 44.dp
                val requiredWidth = minSlotWidth * points.size
                val chartWidth = if (requiredWidth > maxWidth) requiredWidth else maxWidth
                val scrollState = rememberScrollState()

                LaunchedEffect(points.size) {
                    if (requiredWidth > maxWidth) {
                        scrollState.animateScrollTo(scrollState.maxValue)
                    }
                }

                Column(
                    modifier = Modifier
                        .horizontalScroll(scrollState)
                        .width(chartWidth)
                        .fillMaxHeight(),
                ) {
                    val chartDescription = stringResource(
                        R.string.cd_rent_collection_chart,
                        selectedPoint.period.formatFull(),
                        CurrencyFormat.formatCents(selectedPoint.collectedCents),
                        CurrencyFormat.formatCents(selectedPoint.expectedCents),
                    )

                    val currentOnSelectIndex by rememberUpdatedState(onSelectIndex)
                    val pointCount = points.size
                    val reusableBarPath = remember { Path() }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .semantics { contentDescription = chartDescription }
                            .testTag("analytics_rent_bar_chart")
                            .pointerInput(pointCount) {
                                detectTapGestures { offset ->
                                    if (pointCount > 0 && size.width > 0) {
                                        val slotPx = size.width.toFloat() / pointCount
                                        val tapped = (offset.x / slotPx).toInt().coerceIn(0, pointCount - 1)
                                        currentOnSelectIndex(tapped)
                                    }
                                }
                            }
                            .drawWithCache {
                                val topPadding = 8.dp.toPx()
                                val bottomPadding = 4.dp.toPx()
                                val plotHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
                                val baselineY = topPadding + plotHeight
                                val slotWidth = size.width / pointCount
                                val gridStrokePx = 1.dp.toPx()
                                val baselineStrokePx = 1.5.dp.toPx()
                                val gridMutedColor = gridColor.copy(alpha = 0.7f)
                                val highlightInsetX = 3.dp.toPx()
                                val highlightInsetTop = 4.dp.toPx()
                                val highlightExtraH = 6.dp.toPx()
                                val highlightCorner = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                                val groupWidth = (slotWidth * 0.64f).coerceAtMost(42.dp.toPx())
                                val barGap = 3.dp.toPx()
                                val singleBarWidth = ((groupWidth - barGap) / 2f).coerceAtLeast(6.dp.toPx())
                                val barCorner = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                                val expectedStroke = Stroke(width = 1.dp.toPx())
                                val expectedSelectedColor = expectedColor.copy(alpha = 0.55f)
                                val collectedGradientBrush = Brush.verticalGradient(
                                    colors = listOf(collectedColor, collectedLightColor),
                                    startY = topPadding,
                                    endY = baselineY,
                                )

                                onDrawBehind {
                                    // CartesianGrid dashed horizontal lines
                                    val gridSteps = 3
                                    for (step in 0..gridSteps) {
                                        val fraction = step.toFloat() / gridSteps.toFloat()
                                        val y = topPadding + plotHeight * fraction
                                        drawLine(
                                            color = if (step == gridSteps) gridColor else gridMutedColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = if (step == gridSteps) baselineStrokePx else gridStrokePx,
                                            pathEffect = if (step == gridSteps) null else ChartDashPathEffect,
                                        )
                                    }

                                    // Selected column cursor highlight band
                                    val selectedLeft = safeIndex * slotWidth
                                    drawRoundRect(
                                        color = cursorHighlightColor,
                                        topLeft = Offset(selectedLeft + highlightInsetX, topPadding - highlightInsetTop),
                                        size = Size(
                                            width = (slotWidth - highlightInsetX * 2f).coerceAtLeast(4f),
                                            height = plotHeight + highlightExtraH,
                                        ),
                                        cornerRadius = highlightCorner,
                                    )

                                    // Grouped bars (Expected + Collected) with zero per-frame Path/Brush allocations
                                    val progress = animationProgress.value
                                    val maxCentsFloat = maxCents.toFloat()

                                    for (index in points.indices) {
                                        val point = points[index]
                                        val centerX = index * slotWidth + slotWidth / 2f
                                        val expectedLeft = centerX - barGap / 2f - singleBarWidth
                                        val collectedLeft = centerX + barGap / 2f
                                        val isSelected = index == safeIndex

                                        val expectedRatio = if (maxCents > 0L) {
                                            (point.expectedCents.toFloat() / maxCentsFloat).coerceIn(0f, 1f)
                                        } else {
                                            0f
                                        }
                                        val collectedRatio = if (maxCents > 0L) {
                                            (point.collectedCents.toFloat() / maxCentsFloat).coerceIn(0f, 1f)
                                        } else {
                                            0f
                                        }

                                        val expectedHeight = plotHeight * expectedRatio * progress
                                        val collectedHeight = plotHeight * collectedRatio * progress

                                        if (expectedHeight > 0.5f) {
                                            reusableBarPath.rewind()
                                            reusableBarPath.addRoundRect(
                                                RoundRect(
                                                    rect = Rect(
                                                        left = expectedLeft,
                                                        top = baselineY - expectedHeight,
                                                        right = expectedLeft + singleBarWidth,
                                                        bottom = baselineY,
                                                    ),
                                                    topLeft = barCorner,
                                                    topRight = barCorner,
                                                    bottomLeft = CornerRadius.Zero,
                                                    bottomRight = CornerRadius.Zero,
                                                ),
                                            )
                                            drawPath(
                                                path = reusableBarPath,
                                                color = if (isSelected) expectedSelectedColor else expectedColor,
                                            )
                                            drawPath(
                                                path = reusableBarPath,
                                                color = expectedBorderColor,
                                                style = expectedStroke,
                                            )
                                        }

                                        if (collectedHeight > 0.5f) {
                                            reusableBarPath.rewind()
                                            reusableBarPath.addRoundRect(
                                                RoundRect(
                                                    rect = Rect(
                                                        left = collectedLeft,
                                                        top = baselineY - collectedHeight,
                                                        right = collectedLeft + singleBarWidth,
                                                        bottom = baselineY,
                                                    ),
                                                    topLeft = barCorner,
                                                    topRight = barCorner,
                                                    bottomLeft = CornerRadius.Zero,
                                                    bottomRight = CornerRadius.Zero,
                                                ),
                                            )
                                            if (isSelected) {
                                                drawPath(path = reusableBarPath, color = collectedColor)
                                            } else {
                                                drawPath(path = reusableBarPath, brush = collectedGradientBrush)
                                            }
                                        }
                                    }
                                }
                            },
                    )

                    // X-axis Month Labels
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        points.forEachIndexed { index, point ->
                            val isSelected = index == safeIndex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pointerInput(index) {
                                        detectTapGestures { onSelectIndex(index) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = point.period.monthShortLabel(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Recharts-style Composed Bar + Trend Line Chart visualizing monthly portfolio occupancy rates (0%–100%).
 * Shares selection index with the rent collection bar chart for side-by-side correlation.
 */
@Composable
fun MonthlyOccupancyRateChart(
    points: List<MonthlyAnalyticsPoint>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, points.lastIndex)
    val selectedPoint = points[safeIndex]

    val animationProgress = remember { Animatable(0f) }
    LaunchedEffect(points) {
        animationProgress.snapTo(0f)
        animationProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    val barColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.28f)
    val barSelectedColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.48f)
    val lineColor = MaterialTheme.colorScheme.tertiary
    val dotFillColor = MaterialTheme.colorScheme.surfaceContainerLow
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val highlightColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
    val yAxisLabelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChartLegendItem(
                    color = lineColor,
                    label = stringResource(R.string.analytics_legend_occupancy),
                )
            }
            StatusPill(
                text = "${selectedPoint.period.formatShort()} • ${(selectedPoint.occupancyRate * 100f).roundToInt()}% (${selectedPoint.occupiedUnits}/${selectedPoint.totalUnits})",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.testTag("analytics_occupancy_selected_pill"),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .padding(bottom = 28.dp, top = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                OccupancyYTicks.forEach { label ->
                    Text(
                        text = label,
                        style = LedgerNumberSmallStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                        color = yAxisLabelColor,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                val minSlotWidth = if (points.size > 6) 48.dp else 44.dp
                val requiredWidth = minSlotWidth * points.size
                val chartWidth = if (requiredWidth > maxWidth) requiredWidth else maxWidth
                val scrollState = rememberScrollState()

                LaunchedEffect(points.size) {
                    if (requiredWidth > maxWidth) {
                        scrollState.animateScrollTo(scrollState.maxValue)
                    }
                }

                Column(
                    modifier = Modifier
                        .horizontalScroll(scrollState)
                        .width(chartWidth)
                        .fillMaxHeight(),
                ) {
                    val occDescription = stringResource(
                        R.string.cd_occupancy_chart,
                        selectedPoint.period.formatFull(),
                        (selectedPoint.occupancyRate * 100f).roundToInt(),
                        selectedPoint.occupiedUnits,
                        selectedPoint.totalUnits,
                    )

                    val currentOnSelectIndex by rememberUpdatedState(onSelectIndex)
                    val pointCount = points.size
                    val reusableBarPath = remember { Path() }
                    val reusableLinePath = remember { Path() }
                    val pointXs = remember(pointCount) { FloatArray(pointCount) }
                    val pointYs = remember(pointCount) { FloatArray(pointCount) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .semantics { contentDescription = occDescription }
                            .testTag("analytics_occupancy_chart")
                            .pointerInput(pointCount) {
                                detectTapGestures { offset ->
                                    if (pointCount > 0 && size.width > 0) {
                                        val slotPx = size.width.toFloat() / pointCount
                                        val tapped = (offset.x / slotPx).toInt().coerceIn(0, pointCount - 1)
                                        currentOnSelectIndex(tapped)
                                    }
                                }
                            }
                            .drawWithCache {
                                val topPadding = 10.dp.toPx()
                                val bottomPadding = 4.dp.toPx()
                                val plotHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
                                val baselineY = topPadding + plotHeight
                                val slotWidth = size.width / pointCount
                                val gridStrokePx = 1.dp.toPx()
                                val baselineStrokePx = 1.5.dp.toPx()
                                val gridMutedColor = gridColor.copy(alpha = 0.7f)
                                val highlightInsetX = 3.dp.toPx()
                                val highlightInsetTop = 4.dp.toPx()
                                val highlightExtraH = 6.dp.toPx()
                                val highlightCorner = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                                val barWidth = (slotWidth * 0.44f).coerceIn(10.dp.toPx(), 26.dp.toPx())
                                val barCorner = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                                val trendLineStroke = Stroke(
                                    width = 2.5.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                )
                                val selectedOuterRadius = 5.5.dp.toPx()
                                val unselectedOuterRadius = 3.8.dp.toPx()
                                val selectedInnerRadius = 2.5.dp.toPx()
                                val unselectedInnerRadius = 1.8.dp.toPx()

                                onDrawBehind {
                                    // 0%, 50%, 100% dashed gridlines
                                    for (i in OccupancyGridFractions.indices) {
                                        val fraction = OccupancyGridFractions[i]
                                        val y = topPadding + plotHeight * fraction
                                        drawLine(
                                            color = if (fraction == 1f) gridColor else gridMutedColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = if (fraction == 1f) baselineStrokePx else gridStrokePx,
                                            pathEffect = if (fraction == 1f) null else ChartDashPathEffect,
                                        )
                                    }

                                    // Selected column cursor band
                                    drawRoundRect(
                                        color = highlightColor,
                                        topLeft = Offset(safeIndex * slotWidth + highlightInsetX, topPadding - highlightInsetTop),
                                        size = Size(
                                            width = (slotWidth - highlightInsetX * 2f).coerceAtLeast(4f),
                                            height = plotHeight + highlightExtraH,
                                        ),
                                        cornerRadius = highlightCorner,
                                    )

                                    val progress = animationProgress.value

                                    for (index in points.indices) {
                                        val point = points[index]
                                        val centerX = index * slotWidth + slotWidth / 2f
                                        val barHeight = plotHeight * point.occupancyRate * progress
                                        val topY = baselineY - barHeight
                                        pointXs[index] = centerX
                                        pointYs[index] = topY

                                        if (barHeight > 0.5f) {
                                            reusableBarPath.rewind()
                                            reusableBarPath.addRoundRect(
                                                RoundRect(
                                                    rect = Rect(
                                                        left = centerX - barWidth / 2f,
                                                        top = topY,
                                                        right = centerX + barWidth / 2f,
                                                        bottom = baselineY,
                                                    ),
                                                    topLeft = barCorner,
                                                    topRight = barCorner,
                                                    bottomLeft = CornerRadius.Zero,
                                                    bottomRight = CornerRadius.Zero,
                                                ),
                                            )
                                            drawPath(
                                                path = reusableBarPath,
                                                color = if (index == safeIndex) barSelectedColor else barColor,
                                            )
                                        }
                                    }

                                    // Smooth occupancy trend line overlay
                                    if (pointCount >= 2) {
                                        reusableLinePath.rewind()
                                        reusableLinePath.moveTo(pointXs[0], pointYs[0])
                                        for (i in 1 until pointCount) {
                                            val prevX = pointXs[i - 1]
                                            val prevY = pointYs[i - 1]
                                            val currX = pointXs[i]
                                            val currY = pointYs[i]
                                            val midX = (prevX + currX) / 2f
                                            reusableLinePath.cubicTo(midX, prevY, midX, currY, currX, currY)
                                        }
                                        drawPath(
                                            path = reusableLinePath,
                                            color = lineColor,
                                            style = trendLineStroke,
                                        )
                                    }

                                    // Data point nodes
                                    for (index in 0 until pointCount) {
                                        val isSelected = index == safeIndex
                                        val center = Offset(pointXs[index], pointYs[index])
                                        drawCircle(
                                            color = lineColor,
                                            radius = if (isSelected) selectedOuterRadius else unselectedOuterRadius,
                                            center = center,
                                        )
                                        drawCircle(
                                            color = dotFillColor,
                                            radius = if (isSelected) selectedInnerRadius else unselectedInnerRadius,
                                            center = center,
                                        )
                                    }
                                }
                            },
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        points.forEachIndexed { index, point ->
                            val isSelected = index == safeIndex
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .pointerInput(index) {
                                        detectTapGestures { onSelectIndex(index) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = point.period.monthShortLabel(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedMonthTooltipBanner(
    point: MonthlyAnalyticsPoint,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        AnimatedContent(
            targetState = point,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "analytics_tooltip_transition",
        ) { active ->
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = active.period.formatFull(),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val ratePct = (active.collectionProgress * 100f).roundToInt()
                    val occPct = (active.occupancyRate * 100f).roundToInt()
                    Text(
                        text = "$ratePct% collected • $occPct% occupied",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.analytics_legend_collected),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormat.formatCents(active.collectedCents),
                            style = LedgerNumberMediumStyle,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.analytics_legend_expected),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormat.formatCents(active.expectedCents),
                            style = LedgerNumberMediumStyle,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = stringResource(R.string.overview_remaining_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormat.formatCents(active.outstandingCents),
                            style = LedgerNumberMediumStyle,
                            color = if (active.outstandingCents > 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PaymentMethodMixBar(
    breakdowns: List<PaymentMethodBreakdown>,
    modifier: Modifier = Modifier,
) {
    if (breakdowns.isEmpty()) return
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val outlineColor = MaterialTheme.colorScheme.outline
    val palette = remember(primaryColor, tertiaryColor, secondaryColor, outlineColor) {
        listOf(
            primaryColor,
            tertiaryColor,
            secondaryColor,
            primaryColor.copy(alpha = 0.55f),
            outlineColor,
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            breakdowns.forEachIndexed { index, item ->
                val weight = item.share.coerceAtLeast(0.02f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxHeight()
                        .background(palette[index % palette.size]),
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            breakdowns.forEachIndexed { index, item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(palette[index % palette.size]),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = item.method.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "(${item.paymentCount})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "${(item.share * 100f).roundToInt()}%",
                            style = LedgerNumberSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = CurrencyFormat.formatCents(item.totalCents),
                            style = LedgerNumberSmallStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(
    color: Color,
    label: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun niceCeilingCents(rawMaxCents: Long): Long {
    if (rawMaxCents <= 0L) return 100_000L // $1,000 default clean scale when empty
    val dollars = rawMaxCents / 100.0
    val magnitude = 10.0.pow(kotlin.math.floor(log10(dollars)))
    val normalized = dollars / magnitude
    val niceNormalized = when {
        normalized <= 1.2 -> 1.2
        normalized <= 1.5 -> 1.5
        normalized <= 2.0 -> 2.0
        normalized <= 3.0 -> 3.0
        normalized <= 4.0 -> 4.0
        normalized <= 5.0 -> 5.0
        normalized <= 6.0 -> 6.0
        normalized <= 8.0 -> 8.0
        else -> 10.0
    }
    return (ceil(niceNormalized * magnitude) * 100.0).toLong().coerceAtLeast(rawMaxCents)
}
