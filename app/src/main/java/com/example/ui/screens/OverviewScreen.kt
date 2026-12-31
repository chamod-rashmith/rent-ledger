package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.CurrencyFormat
import com.example.domain.ExpiringLeaseAlert
import com.example.domain.OverdueRentAlert
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.RentRollEntry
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
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusPill
import com.example.ui.components.expressiveBadgeShape
import com.example.ui.theme.LedgerNumberHeroStyle
import com.example.ui.theme.LedgerNumberMediumStyle
import com.example.ui.theme.LedgerNumberSmallStyle
import kotlin.math.abs

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OverviewScreen(
    uiState: RentLedgerUiState,
    userDisplayName: String?,
    userPhotoUrl: String?,
    onOpenAccount: () -> Unit,
    onRetrySync: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddProperty: () -> Unit,
    onOpenProperty: (String) -> Unit,
    onOpenAllProperties: () -> Unit,
    onOpenAllAlerts: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onRecordPayment: (RentRollEntry) -> Unit,
    onRenewLease: (ExpiringLeaseAlert) -> Unit,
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
    val summary = uiState.monthlySummary
    val bottomExtraPadding = if (adaptive.navType == AdaptiveNavType.BOTTOM_BAR) 112.dp else 32.dp
    val maxWidth = if (adaptive.supportsTwoColumnBento) adaptive.contentMaxWidth else 760.dp

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding),
        contentPadding = contentPadding.addContentPadding(
            horizontal = adaptive.horizontalPadding,
            top = 12.dp,
            bottom = bottomExtraPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (uiState.errorMessage != null || uiState.properties.isEmpty()) {
            item(key = "header", contentType = "header_banner") {
                OverviewHeaderBanner(
                    totalProperties = summary.totalProperties,
                    occupiedUnits = summary.occupiedUnits,
                    totalUnits = summary.totalUnits,
                    userDisplayName = userDisplayName,
                    userPhotoUrl = userPhotoUrl,
                    onOpenAccount = onOpenAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp),
                )
            }

            if (uiState.errorMessage != null) {
                item(key = "sync_error", contentType = "sync_error") {
                    LedgerCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .testTag("overview_sync_error_card"),
                        shape = MaterialTheme.shapes.large,
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ExpressiveIconBadge(
                                icon = Icons.Outlined.CloudOff,
                                badgeShape = ExpressiveBadgeShape.SOFT_BURST,
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.error,
                                size = 42.dp,
                                iconSize = 21.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.sync_error_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = uiState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onRetrySync,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("overview_retry_sync_button"),
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            } else {
                item(key = "empty_portfolio", contentType = "empty_state") {
                    IllustratedEmptyState(
                        title = stringResource(R.string.overview_empty_title),
                        body = stringResource(R.string.overview_empty_body),
                        actionLabel = stringResource(R.string.overview_add_first_property),
                        onAction = onAddProperty,
                        actionTestTag = "overview_add_first_property_button",
                    )
                }
            }
        } else if (adaptive.supportsTwoColumnBento) {
            // Expanded / Large two-column Bento dashboard
            item(key = "bento_hero_row", contentType = "bento_hero") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                    horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                    verticalAlignment = Alignment.Top,
                ) {
                    OverviewHeaderBanner(
                        totalProperties = summary.totalProperties,
                        occupiedUnits = summary.occupiedUnits,
                        totalUnits = summary.totalUnits,
                        userDisplayName = userDisplayName,
                        userPhotoUrl = userPhotoUrl,
                        onOpenAccount = onOpenAccount,
                        bannerHeight = 228.dp,
                        modifier = Modifier.weight(0.95f),
                    )
                    MonthlyCollectionHeroCard(
                        uiState = uiState,
                        onPreviousMonth = onPreviousMonth,
                        onNextMonth = onNextMonth,
                        modifier = Modifier.weight(1.15f),
                    )
                }
            }

            item(key = "bento_body_columns", contentType = "bento_body") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                    horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                    verticalAlignment = Alignment.Top,
                ) {
                    // Left column: Needs Attention & Actionable Alerts
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SectionHeaderRow(
                            title = stringResource(R.string.overview_attention_title),
                            actionLabel = if (uiState.totalAlertCount > 0) {
                                stringResource(R.string.overview_view_all_alerts)
                            } else {
                                null
                            },
                            onAction = onOpenAllAlerts,
                            actionTestTag = "overview_view_all_alerts_button",
                        )

                        if (uiState.totalAlertCount == 0) {
                            OverviewAllClearCard(modifier = Modifier.fillMaxWidth())
                        } else {
                            uiState.overdueAlerts.take(3).forEach { alert ->
                                OverviewOverdueAlertCard(
                                    alert = alert,
                                    onRecordPayment = { onRecordPayment(alert.entry) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            uiState.expiringLeaseAlerts.take(2).forEach { alert ->
                                OverviewExpiringLeaseCard(
                                    alert = alert,
                                    onRenewLease = { onRenewLease(alert) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // Right column: Analytics Shortcut + Portfolio Summary
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OverviewAnalyticsEntryCard(
                            uiState = uiState,
                            onOpenAnalytics = onOpenAnalytics,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(modifier = Modifier.height(2.dp))

                        SectionHeaderRow(
                            title = stringResource(R.string.overview_portfolio_title),
                            actionLabel = stringResource(R.string.overview_view_properties),
                            onAction = onOpenAllProperties,
                            actionTestTag = "overview_manage_properties_button",
                        )

                        uiState.properties.take(5).forEach { prop ->
                            OverviewPropertyRowCard(
                                summary = prop,
                                onClick = { onOpenProperty(prop.property.id) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        } else {
            // Compact & Medium vertical flow
            item(key = "header", contentType = "header_banner") {
                OverviewHeaderBanner(
                    totalProperties = summary.totalProperties,
                    occupiedUnits = summary.occupiedUnits,
                    totalUnits = summary.totalUnits,
                    userDisplayName = userDisplayName,
                    userPhotoUrl = userPhotoUrl,
                    onOpenAccount = onOpenAccount,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                )
            }

            item(key = "collection_hero", contentType = "collection_hero") {
                MonthlyCollectionHeroCard(
                    uiState = uiState,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                )
            }

            item(key = "analytics_entry_card", contentType = "analytics_entry") {
                OverviewAnalyticsEntryCard(
                    uiState = uiState,
                    onOpenAnalytics = onOpenAnalytics,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                )
            }

            item(key = "alerts_section_header", contentType = "section_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                ) {
                    SectionHeaderRow(
                        title = stringResource(R.string.overview_attention_title),
                        actionLabel = if (uiState.totalAlertCount > 0) {
                            stringResource(R.string.overview_view_all_alerts)
                        } else {
                            null
                        },
                        onAction = onOpenAllAlerts,
                        actionTestTag = "overview_view_all_alerts_button",
                    )
                }
            }

            if (uiState.totalAlertCount == 0) {
                item(key = "all_clear", contentType = "all_clear") {
                    OverviewAllClearCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = maxWidth),
                    )
                }
            } else {
                val topOverdue = uiState.overdueAlerts.take(2)
                items(
                    items = topOverdue,
                    key = { "ov_${it.entry.lease.id}_${it.entry.billingPeriod}" },
                    contentType = { "overdue_alert" },
                ) { alert ->
                    OverviewOverdueAlertCard(
                        alert = alert,
                        onRecordPayment = { onRecordPayment(alert.entry) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = maxWidth),
                    )
                }
                val topLeases = uiState.expiringLeaseAlerts.take(2)
                items(
                    items = topLeases,
                    key = { "le_${it.lease.id}" },
                    contentType = { "lease_alert" },
                ) { alert ->
                    OverviewExpiringLeaseCard(
                        alert = alert,
                        onRenewLease = { onRenewLease(alert) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = maxWidth),
                    )
                }
            }

            item(key = "portfolio_header", contentType = "section_header") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                ) {
                    SectionHeaderRow(
                        title = stringResource(R.string.overview_portfolio_title),
                        actionLabel = stringResource(R.string.overview_view_properties),
                        onAction = onOpenAllProperties,
                        actionTestTag = "overview_manage_properties_button",
                    )
                }
            }

            items(
                items = uiState.properties.take(4),
                key = { "prop_${it.property.id}" },
                contentType = { "property_row" },
            ) { prop ->
                OverviewPropertyRowCard(
                    summary = prop,
                    onClick = { onOpenProperty(prop.property.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxWidth),
                )
            }
        }
    }
}

@Composable
private fun OverviewAnalyticsEntryCard(
    uiState: RentLedgerUiState,
    onOpenAnalytics: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val avgCollectionPct = (uiState.analytics.averageCollectionRate * 100f).toInt()
    val avgOccupancyPct = (uiState.analytics.averageOccupancyRate * 100f).toInt()
    LedgerCard(
        onClick = onOpenAnalytics,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.testTag("overview_analytics_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.BarChart,
                    badgeShape = ExpressiveBadgeShape.CLOVER_4,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.tertiary,
                    size = 46.dp,
                    iconSize = 22.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = stringResource(R.string.overview_analytics_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            R.string.overview_analytics_sub_fmt,
                            uiState.analytics.range.months,
                            avgCollectionPct,
                            avgOccupancyPct,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.nav_analytics),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OverviewAllClearCard(modifier: Modifier = Modifier) {
    LedgerCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ExpressiveIconBadge(
                icon = Icons.Outlined.CheckCircle,
                badgeShape = ExpressiveBadgeShape.SUNNY,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
                size = 42.dp,
                iconSize = 21.dp,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.overview_all_clear_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.overview_all_clear_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OverviewHeaderBanner(
    totalProperties: Int,
    occupiedUnits: Int,
    totalUnits: Int,
    userDisplayName: String?,
    userPhotoUrl: String?,
    onOpenAccount: () -> Unit,
    bannerHeight: Dp = 152.dp,
    modifier: Modifier = Modifier,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_ledger_hero_1798332260740)
    } else {
        null
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(bannerHeight),
        ) {
            AsyncImage(
                model = R.drawable.img_ledger_hero_1798332260740,
                contentDescription = stringResource(R.string.cd_hero_banner),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            val surfaceScrimBase = MaterialTheme.colorScheme.surfaceContainerLow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithCache {
                        val scrimBrush = Brush.horizontalGradient(
                            0.0f to surfaceScrimBase.copy(alpha = 0.96f),
                            0.52f to surfaceScrimBase.copy(alpha = 0.84f),
                            1.0f to Color.Transparent,
                        )
                        onDrawBehind {
                            drawRect(brush = scrimBrush)
                        }
                    },
            )
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(horizontal = 22.dp, vertical = 18.dp)
                    .fillMaxWidth(0.75f),
            ) {
                Text(
                    text = stringResource(R.string.overview_subtitle).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (totalProperties > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    StatusPill(
                        text = "$totalProperties properties • $occupiedUnits/$totalUnits units",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
            FilledTonalIconButton(
                onClick = onOpenAccount,
                shapes = IconButtonDefaults.shapes(),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .testTag("overview_account_button"),
            ) {
                if (!userPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = userPhotoUrl,
                        contentDescription = stringResource(R.string.cd_open_account),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = userDisplayName ?: stringResource(R.string.cd_open_account),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MonthlyCollectionHeroCard(
    uiState: RentLedgerUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val summary = uiState.monthlySummary
    val animatedProgress = animateFloatAsState(
        targetValue = summary.collectionProgress,
        animationSpec = ProgressIndicatorDefaults.ProgressAnimationSpec,
        label = "collection_progress",
    )
    val percentText = "${(summary.collectionProgress * 100).toInt()}%"

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.overview_collected_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                    )
                    Text(
                        text = uiState.selectedPeriod.formatFull(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.68f),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                MonthSelectorBar(
                    period = uiState.selectedPeriod,
                    onPrevious = onPreviousMonth,
                    onNext = onNextMonth,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = CurrencyFormat.formatCents(summary.collectedCents),
                    style = LedgerNumberHeroStyle,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = percentText,
                        style = LedgerNumberMediumStyle,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LinearWavyProgressIndicator(
                progress = { animatedProgress.value },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onPrimary,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.24f),
            )

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f))
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HeroStatColumn(
                    label = stringResource(R.string.overview_expected_label),
                    value = CurrencyFormat.formatCents(summary.expectedCents),
                )
                HeroStatColumn(
                    label = stringResource(R.string.overview_remaining_label),
                    value = CurrencyFormat.formatCents(summary.remainingCents),
                )
                HeroStatColumn(
                    label = stringResource(R.string.overview_occupancy_label),
                    value = "${summary.occupiedUnits}/${summary.totalUnits}",
                    alignment = Alignment.End,
                )
            }
        }
    }
}

@Composable
private fun HeroStatColumn(
    label: String,
    value: String,
    alignment: Alignment.Horizontal = Alignment.Start,
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = LedgerNumberSmallStyle,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OverviewOverdueAlertCard(
    alert: OverdueRentAlert,
    onRecordPayment: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val container = if (alert.isOverdue) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
    }
    val border = if (alert.isOverdue) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
    } else {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
    }
    val accent = if (alert.isOverdue) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val timingText = when {
        alert.isOverdue -> stringResource(R.string.alerts_days_overdue_fmt, alert.entry.daysOverdue)
        alert.entry.daysUntilDue == 0 -> stringResource(R.string.alerts_due_today)
        else -> stringResource(R.string.alerts_due_in_days_fmt, alert.entry.daysUntilDue)
    }

    LedgerCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        containerColor = container,
        borderColor = border,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.WarningAmber,
                    badgeShape = if (alert.isOverdue) ExpressiveBadgeShape.SOFT_BURST else ExpressiveBadgeShape.COOKIE_7,
                    containerColor = if (alert.isOverdue) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = accent,
                    size = 42.dp,
                    iconSize = 20.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "${alert.entry.property.name} • ${alert.entry.unit.unitLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${alert.entry.lease.tenantName} • $timingText",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = CurrencyFormat.formatCents(alert.entry.remainingCents),
                style = LedgerNumberMediumStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onRecordPayment,
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("overview_record_payment_${alert.entry.lease.id}"),
        ) {
            Text(stringResource(R.string.rent_roll_record_payment))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OverviewExpiringLeaseCard(
    alert: ExpiringLeaseAlert,
    onRenewLease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (alert.isUrgent) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val statusLine = when {
        alert.daysRemaining < 0 -> stringResource(R.string.alerts_lease_expired_fmt, abs(alert.daysRemaining))
        alert.daysRemaining == 0 -> stringResource(R.string.alerts_lease_expires_today)
        else -> stringResource(R.string.alerts_lease_expires_in_fmt, alert.daysRemaining)
    }

    LedgerCard(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.EventBusy,
                    badgeShape = if (alert.isUrgent) ExpressiveBadgeShape.SOFT_BURST else ExpressiveBadgeShape.COOKIE_9,
                    containerColor = if (alert.isUrgent) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = accent,
                    size = 42.dp,
                    iconSize = 20.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "${alert.property.name} • ${alert.unit.unitLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${alert.lease.tenantName} • $statusLine",
                        style = MaterialTheme.typography.bodySmall,
                        color = accent,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onRenewLease,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("overview_renew_lease_${alert.lease.id}"),
            ) {
                Text(stringResource(R.string.alerts_renew_lease))
            }
        }
    }
}

@Composable
private fun OverviewPropertyRowCard(
    summary: PropertySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LedgerCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.testTag("overview_property_card_${summary.property.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                val propertyType = PropertyType.fromStored(summary.property.propertyType)
                ExpressiveIconBadge(
                    icon = Icons.Outlined.Apartment,
                    badgeShape = propertyType.expressiveBadgeShape(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    size = 48.dp,
                    iconSize = 24.dp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = summary.property.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = if (summary.totalUnits == 0) {
                        stringResource(R.string.property_no_units)
                    } else {
                        stringResource(
                            R.string.property_units_count_fmt,
                            summary.occupiedUnits,
                            summary.totalUnits,
                        )
                    }
                    Text(
                        text = "${PropertyType.fromStored(summary.property.propertyType).label} • $subtitle",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = CurrencyFormat.formatCents(summary.expectedMonthlyRentCents),
                style = LedgerNumberMediumStyle,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
