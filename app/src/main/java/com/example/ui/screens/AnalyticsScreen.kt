package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.AnalyticsRange
import com.example.domain.CurrencyFormat
import com.example.domain.FinancialAnalyticsSummary
import com.example.domain.MonthlyAnalyticsPoint
import com.example.domain.PropertyAnalyticsBreakdown
import com.example.ui.RentLedgerUiState
import com.example.ui.adaptive.AdaptiveNavType
import com.example.ui.adaptive.LocalAdaptiveLayoutInfo
import com.example.ui.adaptive.addContentPadding
import com.example.ui.components.ExpressiveBadgeShape
import com.example.ui.components.ExpressiveIconBadge
import com.example.ui.components.ExpressiveLoadingState
import com.example.ui.components.IllustratedEmptyState
import com.example.ui.components.LedgerCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.MonthlyOccupancyRateChart
import com.example.ui.components.MonthlyRentCollectionBarChart
import com.example.ui.components.PaymentMethodMixBar
import com.example.ui.theme.LedgerNumberMediumStyle
import com.example.ui.theme.LedgerNumberSmallStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnalyticsScreen(
    uiState: RentLedgerUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectRange: (AnalyticsRange) -> Unit,
    onSelectPropertyFilter: (String?) -> Unit,
    onAddProperty: () -> Unit,
    onOpenProperty: (String) -> Unit,
    onExportReport: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        ExpressiveLoadingState(
            modifier = modifier
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding),
        )
        return
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    val analytics = uiState.analytics
    val points = analytics.monthlyPoints
    val maxWidth = if (adaptive.supportsTwoColumnBento) adaptive.contentMaxWidth else 760.dp
    val bottomExtraPadding = if (adaptive.navType == AdaptiveNavType.BOTTOM_BAR) 112.dp else 32.dp

    var selectedMonthIndex by rememberSaveable(
        points.size,
        analytics.anchorPeriod.year,
        analytics.anchorPeriod.month,
    ) {
        mutableIntStateOf((points.lastIndex).coerceAtLeast(0))
    }
    val safeSelectedIndex = selectedMonthIndex.coerceIn(0, (points.lastIndex).coerceAtLeast(0))

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding),
        contentPadding = contentPadding.addContentPadding(
            horizontal = adaptive.horizontalPadding,
            top = 16.dp,
            bottom = bottomExtraPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "analytics_header", contentType = "analytics_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = maxWidth),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.analytics_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.analytics_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    MonthSelectorBar(
                        period = uiState.selectedPeriod,
                        onPrevious = onPreviousMonth,
                        onNext = onNextMonth,
                    )
                }

                if (uiState.properties.isNotEmpty()) {
                    val propertyOptions = remember(uiState.properties) {
                        uiState.properties.map { it.property.id to it.property.name }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    AnalyticsFilterControls(
                        selectedRange = analytics.range,
                        selectedPropertyId = analytics.selectedPropertyId,
                        properties = propertyOptions,
                        onSelectRange = onSelectRange,
                        onSelectPropertyFilter = onSelectPropertyFilter,
                    )
                    if (analytics.hasPortfolioData) {
                        Spacer(modifier = Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = onExportReport,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("analytics_export_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.analytics_export_report))
                        }
                    }
                }
            }
        }

        if (uiState.properties.isEmpty() || !analytics.hasPortfolioData) {
            item(key = "analytics_empty", contentType = "empty_state") {
                IllustratedEmptyState(
                    title = stringResource(R.string.analytics_empty_title),
                    body = stringResource(R.string.analytics_empty_body),
                    actionLabel = stringResource(R.string.overview_add_first_property),
                    onAction = onAddProperty,
                    actionTestTag = "analytics_add_property_button",
                )
            }
        } else {
            item(key = "analytics_kpis", contentType = "kpi_grid") {
                AnalyticsKpiGrid(
                    analytics = analytics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                )
            }

            if (adaptive.supportsTwoColumnBento) {
                item(key = "analytics_charts_bento_row", contentType = "charts_bento") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = maxWidth),
                        horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                        verticalAlignment = Alignment.Top,
                    ) {
                        RentCollectionChartCard(
                            analytics = analytics,
                            points = points,
                            selectedMonthIndex = safeSelectedIndex,
                            onSelectMonth = { selectedMonthIndex = it },
                            modifier = Modifier.weight(1f),
                        )
                        OccupancyTrendChartCard(
                            analytics = analytics,
                            points = points,
                            selectedMonthIndex = safeSelectedIndex,
                            onSelectMonth = { selectedMonthIndex = it },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                val hasProps = analytics.propertyBreakdowns.isNotEmpty()
                val hasMethods = analytics.paymentMethodBreakdowns.isNotEmpty()
                if (hasProps || hasMethods) {
                    item(key = "analytics_breakdowns_bento_row", contentType = "breakdowns_bento") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = maxWidth),
                            horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                            verticalAlignment = Alignment.Top,
                        ) {
                            if (hasProps) {
                                PropertyPerformanceCard(
                                    breakdowns = analytics.propertyBreakdowns,
                                    rangeMonths = analytics.range.months,
                                    onOpenProperty = onOpenProperty,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (hasMethods) {
                                PaymentMethodsAnalyticsCard(
                                    analytics = analytics,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "analytics_rent_bar_chart_card", contentType = "collection_chart") {
                    RentCollectionChartCard(
                        analytics = analytics,
                        points = points,
                        selectedMonthIndex = safeSelectedIndex,
                        onSelectMonth = { selectedMonthIndex = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = maxWidth),
                    )
                }

                item(key = "analytics_occupancy_chart_card", contentType = "occupancy_chart") {
                    OccupancyTrendChartCard(
                        analytics = analytics,
                        points = points,
                        selectedMonthIndex = safeSelectedIndex,
                        onSelectMonth = { selectedMonthIndex = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = maxWidth),
                    )
                }

                if (analytics.propertyBreakdowns.isNotEmpty()) {
                    item(key = "analytics_property_breakdown", contentType = "property_breakdown") {
                        PropertyPerformanceCard(
                            breakdowns = analytics.propertyBreakdowns,
                            rangeMonths = analytics.range.months,
                            onOpenProperty = onOpenProperty,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = maxWidth),
                        )
                    }
                }

                if (analytics.paymentMethodBreakdowns.isNotEmpty()) {
                    item(key = "analytics_payment_methods", contentType = "payment_methods") {
                        PaymentMethodsAnalyticsCard(
                            analytics = analytics,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = maxWidth),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RentCollectionChartCard(
    analytics: FinancialAnalyticsSummary,
    points: List<MonthlyAnalyticsPoint>,
    selectedMonthIndex: Int,
    onSelectMonth: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LedgerCard(
        modifier = modifier.testTag("analytics_collection_chart_card"),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.BarChart,
                    badgeShape = ExpressiveBadgeShape.COOKIE_6,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    size = 44.dp,
                    iconSize = 21.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.analytics_collection_trend_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.analytics_range_window_fmt,
                            analytics.range.months,
                            analytics.anchorPeriod.formatShort(),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        MonthlyRentCollectionBarChart(
            points = points,
            selectedIndex = selectedMonthIndex,
            onSelectIndex = onSelectMonth,
        )
    }
}

@Composable
private fun OccupancyTrendChartCard(
    analytics: FinancialAnalyticsSummary,
    points: List<MonthlyAnalyticsPoint>,
    selectedMonthIndex: Int,
    onSelectMonth: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LedgerCard(
        modifier = modifier.testTag("analytics_occupancy_chart_card"),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExpressiveIconBadge(
                icon = Icons.Outlined.HomeWork,
                badgeShape = ExpressiveBadgeShape.ARCH,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.tertiary,
                size = 44.dp,
                iconSize = 21.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.analytics_occupancy_trend_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.analytics_avg_occupancy_fmt,
                        (analytics.averageOccupancyRate * 100f).roundToInt(),
                        analytics.range.months,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        MonthlyOccupancyRateChart(
            points = points,
            selectedIndex = selectedMonthIndex,
            onSelectIndex = onSelectMonth,
        )
    }
}

@Composable
private fun PaymentMethodsAnalyticsCard(
    analytics: FinancialAnalyticsSummary,
    modifier: Modifier = Modifier,
) {
    LedgerCard(
        modifier = modifier.testTag("analytics_payment_methods_card"),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ExpressiveIconBadge(
                icon = Icons.Outlined.PieChart,
                badgeShape = ExpressiveBadgeShape.FLOWER,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.secondary,
                size = 44.dp,
                iconSize = 21.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.analytics_payment_mix_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(
                        R.string.analytics_payment_mix_subtitle_fmt,
                        CurrencyFormat.formatCents(analytics.totalCollectedCents),
                        analytics.range.months,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        PaymentMethodMixBar(breakdowns = analytics.paymentMethodBreakdowns)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnalyticsFilterControls(
    selectedRange: AnalyticsRange,
    selectedPropertyId: String?,
    properties: List<Pair<String, String>>,
    onSelectRange: (AnalyticsRange) -> Unit,
    onSelectPropertyFilter: (String?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 6M / 12M connected range toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            val ranges = AnalyticsRange.entries
            ranges.forEachIndexed { index, range ->
                val selected = selectedRange == range
                ToggleButton(
                    checked = selected,
                    onCheckedChange = { onSelectRange(range) },
                    shapes = when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        else -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { role = Role.RadioButton }
                        .testTag("analytics_range_${range.shortLabel.lowercase()}"),
                ) {
                    Text(
                        text = if (range == AnalyticsRange.SIX_MONTHS) {
                            stringResource(R.string.analytics_range_6m)
                        } else {
                            stringResource(R.string.analytics_range_12m)
                        },
                        maxLines = 1,
                    )
                }
            }
        }

        // Optional per-property scope toggle strip when portfolio has > 1 property
        if (properties.size > 1) {
            val scopeOptions = buildList<Pair<String?, String>> {
                add(null to stringResource(R.string.analytics_all_properties))
                properties.forEach { (id, name) -> add(id to name) }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                scopeOptions.forEachIndexed { index, (propId, label) ->
                    val selected = selectedPropertyId == propId
                    ToggleButton(
                        checked = selected,
                        onCheckedChange = { onSelectPropertyFilter(propId) },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            scopeOptions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics { role = Role.RadioButton }
                            .testTag(if (propId == null) "analytics_scope_all" else "analytics_scope_$propId"),
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AnalyticsKpiGrid(
    analytics: FinancialAnalyticsSummary,
    modifier: Modifier = Modifier,
) {
    val collectionPct = (analytics.averageCollectionRate * 100f).roundToInt()
    val currentOccPct = (analytics.currentOccupancyRate * 100f).roundToInt()
    val avgOccPct = (analytics.averageOccupancyRate * 100f).roundToInt()
    val animatedCollection = animateFloatAsState(
        targetValue = analytics.averageCollectionRate,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
        label = "analytics_collection_rate",
    )

    BoxWithConstraints(modifier = modifier) {
        val isWide = maxWidth >= 560.dp

        val collectedCard: @Composable (Modifier) -> Unit = { cardModifier ->
            KpiStatCard(
                title = stringResource(R.string.analytics_kpi_collected_fmt, analytics.range.months),
                value = CurrencyFormat.formatCents(analytics.totalCollectedCents),
                icon = Icons.Outlined.Payments,
                badgeShape = ExpressiveBadgeShape.COOKIE_7,
                badgeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                accentColor = MaterialTheme.colorScheme.primary,
                badge = analytics.collectionDeltaPercent?.let { delta ->
                    val prefix = if (delta >= 0) "+" else ""
                    "$prefix$delta% MoM"
                },
                badgeIcon = analytics.collectionDeltaPercent?.let { delta ->
                    if (delta >= 0) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown
                },
                badgeIsPositive = (analytics.collectionDeltaPercent ?: 0) >= 0,
                subtitle = stringResource(
                    R.string.analytics_kpi_expected_sub_fmt,
                    CurrencyFormat.formatCents(analytics.totalExpectedCents),
                ),
                modifier = cardModifier.testTag("analytics_kpi_collected"),
            )
        }

        val collectionRateCard: @Composable (Modifier) -> Unit = { cardModifier ->
            LedgerCard(
                modifier = cardModifier.testTag("analytics_kpi_collection_rate"),
                shape = MaterialTheme.shapes.large,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.analytics_kpi_collection_rate),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    ExpressiveIconBadge(
                        icon = Icons.Outlined.CheckCircle,
                        badgeShape = ExpressiveBadgeShape.SUNNY,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                        size = 34.dp,
                        iconSize = 18.dp,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "$collectionPct%",
                    style = LedgerNumberMediumStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize),
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(10.dp))
                LinearWavyProgressIndicator(
                    progress = { animatedCollection.value },
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer,
                )
            }
        }

        val occupancyCard: @Composable (Modifier) -> Unit = { cardModifier ->
            KpiStatCard(
                title = stringResource(R.string.analytics_kpi_occupancy),
                value = "$currentOccPct%",
                icon = Icons.Outlined.HomeWork,
                badgeShape = ExpressiveBadgeShape.ARCH,
                badgeContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                accentColor = MaterialTheme.colorScheme.tertiary,
                subtitle = "${analytics.currentOccupiedUnits}/${analytics.totalUnits} units • Avg $avgOccPct%",
                modifier = cardModifier.testTag("analytics_kpi_occupancy"),
            )
        }

        val outstandingCard: @Composable (Modifier) -> Unit = { cardModifier ->
            val hasGap = analytics.totalOutstandingCents > 0L
            KpiStatCard(
                title = stringResource(R.string.analytics_kpi_outstanding),
                value = CurrencyFormat.formatCents(analytics.totalOutstandingCents),
                icon = Icons.Outlined.AccountBalanceWallet,
                badgeShape = if (hasGap) ExpressiveBadgeShape.SOFT_BURST else ExpressiveBadgeShape.GEM,
                badgeContainerColor = if (hasGap) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                accentColor = if (hasGap) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                subtitle = if (hasGap) {
                    stringResource(R.string.analytics_kpi_outstanding_sub)
                } else {
                    stringResource(R.string.analytics_kpi_fully_collected)
                },
                modifier = cardModifier.testTag("analytics_kpi_outstanding"),
            )
        }

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                collectedCard(Modifier.weight(1f))
                collectionRateCard(Modifier.weight(1f))
                occupancyCard(Modifier.weight(1f))
                outstandingCard(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    collectedCard(Modifier.weight(1f))
                    collectionRateCard(Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    occupancyCard(Modifier.weight(1f))
                    outstandingCard(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun KpiStatCard(
    title: String,
    value: String,
    icon: ImageVector,
    badgeShape: ExpressiveBadgeShape,
    badgeContainerColor: Color,
    accentColor: Color,
    subtitle: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    badgeIcon: ImageVector? = null,
    badgeIsPositive: Boolean = true,
) {
    LedgerCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(6.dp))
            ExpressiveIconBadge(
                icon = icon,
                badgeShape = badgeShape,
                containerColor = badgeContainerColor,
                contentColor = accentColor,
                size = 34.dp,
                iconSize = 18.dp,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = value,
            style = LedgerNumberMediumStyle.copy(fontSize = MaterialTheme.typography.headlineSmall.fontSize),
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (badge != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (badgeIsPositive) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (badgeIcon != null) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = if (badgeIsPositive) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                    }
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badgeIsPositive) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onErrorContainer
                        },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PropertyPerformanceCard(
    breakdowns: List<PropertyAnalyticsBreakdown>,
    rangeMonths: Int,
    onOpenProperty: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LedgerCard(
        modifier = modifier.testTag("analytics_property_breakdown_card"),
        shape = MaterialTheme.shapes.extraLarge,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            ExpressiveIconBadge(
                icon = Icons.Outlined.Apartment,
                badgeShape = ExpressiveBadgeShape.COOKIE_4,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
                size = 44.dp,
                iconSize = 21.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.analytics_property_performance_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.analytics_property_performance_sub_fmt, rangeMonths),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        breakdowns.forEachIndexed { index, item ->
            if (index > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = 10.dp),
                )
            }
            PropertyBreakdownRow(
                item = item,
                onClick = { onOpenProperty(item.property.id) },
            )
        }
    }
}

@Composable
private fun PropertyBreakdownRow(
    item: PropertyAnalyticsBreakdown,
    onClick: () -> Unit,
) {
    val occPct = (item.occupancyRate * 100f).roundToInt()
    val collPct = (item.collectionRate * 100f).roundToInt()

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = Color.Transparent,
        border = BorderStroke(0.dp, Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("analytics_property_row_${item.property.id}"),
    ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.property.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.occupiedUnits}/${item.totalUnits} occupied ($occPct%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = CurrencyFormat.formatCents(item.collectedCents),
                        style = LedgerNumberSmallStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "of ${CurrencyFormat.formatCents(item.expectedCents)} ($collPct%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            // Dual-bar compact visual: collection fill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(item.collectionRate.coerceIn(0f, 1f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }
    }
}
