package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CurrencyFormat
import com.example.domain.ExpiringLeaseAlert
import com.example.domain.OverdueRentAlert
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
import com.example.ui.components.StatusPill
import com.example.ui.components.launchDialer
import com.example.ui.components.launchSmsComposer
import com.example.ui.theme.LedgerNumberMediumStyle
import kotlin.math.abs

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AlertsScreen(
    uiState: RentLedgerUiState,
    onRecordPayment: (RentRollEntry, Long?) -> Unit,
    onRenewLease: (ExpiringLeaseAlert) -> Unit,
    onContactUnavailable: () -> Unit,
    onOpenNotificationSettings: (() -> Unit)? = null,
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
    val bottomExtraPadding = if (adaptive.navType == AdaptiveNavType.BOTTOM_BAR) 112.dp else 32.dp

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 340.dp),
        modifier = modifier
            .fillMaxSize()
            .consumeWindowInsets(contentPadding),
        contentPadding = contentPadding.addContentPadding(
            horizontal = adaptive.horizontalPadding,
            top = 16.dp,
            bottom = bottomExtraPadding,
        ),
        horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
        verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
    ) {
        item(key = "title", span = { GridItemSpan(maxLineSpan) }, contentType = "screen_title") {
            Text(
                text = stringResource(R.string.alerts_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        if (!uiState.preferences.notificationsEnabled && onOpenNotificationSettings != null) {
            item(key = "reminders_banner", span = { GridItemSpan(maxLineSpan) }, contentType = "reminders_banner") {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("alerts_enable_reminders_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Outlined.NotificationsActive,
                            badgeShape = ExpressiveBadgeShape.SUNNY,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.primary,
                            size = 44.dp,
                            iconSize = 21.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.alerts_reminders_banner_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.alerts_reminders_banner_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        FilledTonalButton(
                            onClick = onOpenNotificationSettings,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("alerts_enable_reminders_button"),
                        ) {
                            Text(stringResource(R.string.alerts_reminders_banner_cta))
                        }
                    }
                }
            }
        }

        if (uiState.totalAlertCount == 0) {
            item(key = "empty_alerts", span = { GridItemSpan(maxLineSpan) }, contentType = "empty_state") {
                IllustratedEmptyState(
                    title = stringResource(R.string.alerts_empty_title),
                    body = stringResource(R.string.alerts_empty_body),
                )
            }
        } else {
            if (uiState.overdueAlerts.isNotEmpty()) {
                item(key = "overdue_header", span = { GridItemSpan(maxLineSpan) }, contentType = "section_header") {
                    Text(
                        text = "${stringResource(R.string.alerts_overdue_section)} (${uiState.overdueAlerts.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                items(
                    items = uiState.overdueAlerts,
                    key = { "alert_ov_${it.entry.lease.id}_${it.entry.billingPeriod}" },
                    contentType = { "rent_alert_card" },
                ) { alert ->
                    RentAlertCard(
                        alert = alert,
                        onRecordPayment = { amount -> onRecordPayment(alert.entry, amount) },
                        onContactUnavailable = onContactUnavailable,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (uiState.expiringLeaseAlerts.isNotEmpty()) {
                item(key = "lease_header", span = { GridItemSpan(maxLineSpan) }, contentType = "section_header") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = if (uiState.overdueAlerts.isNotEmpty()) 6.dp else 0.dp),
                    ) {
                        Text(
                            text = "${stringResource(R.string.alerts_lease_section)} (${uiState.expiringLeaseAlerts.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                items(
                    items = uiState.expiringLeaseAlerts,
                    key = { "alert_le_${it.lease.id}" },
                    contentType = { "lease_alert_card" },
                ) { alert ->
                    LeaseExpiryAlertCard(
                        alert = alert,
                        onRenewLease = { onRenewLease(alert) },
                        onContactUnavailable = onContactUnavailable,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RentAlertCard(
    alert: OverdueRentAlert,
    onRecordPayment: (Long?) -> Unit,
    onContactUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val entry = alert.entry
    var menuExpanded by remember { mutableStateOf(false) }

    val badgeBg = if (alert.isOverdue) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val badgeFg = if (alert.isOverdue) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val borderColor = if (alert.isOverdue) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    }
    val timingText = when {
        alert.isOverdue -> stringResource(R.string.alerts_days_overdue_fmt, entry.daysOverdue)
        entry.daysUntilDue == 0 -> stringResource(R.string.alerts_due_today)
        else -> stringResource(R.string.alerts_due_in_days_fmt, entry.daysUntilDue)
    }

    LedgerCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier.testTag("alert_rent_card_${entry.lease.id}"),
        borderColor = borderColor,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.WarningAmber,
                    badgeShape = if (alert.isOverdue) ExpressiveBadgeShape.SOFT_BURST else ExpressiveBadgeShape.COOKIE_7,
                    containerColor = badgeBg,
                    contentColor = if (alert.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    size = 44.dp,
                    iconSize = 21.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "${entry.property.name} • ${entry.unit.unitLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${entry.lease.tenantName} • ${entry.billingPeriod.formatShort()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(text = timingText, containerColor = badgeBg, contentColor = badgeFg)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Due ${entry.dueDate.formatShort()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = CurrencyFormat.formatCents(entry.remainingCents),
                    style = LedgerNumberMediumStyle,
                    color = if (alert.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            }

            if (entry.lease.phone.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilledTonalIconButton(
                        onClick = {
                            if (!launchDialer(context, entry.lease.phone)) {
                                onContactUnavailable()
                            }
                        },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.testTag("alert_call_rent_${entry.lease.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Call,
                            contentDescription = stringResource(R.string.alerts_call_tenant),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    FilledTonalIconButton(
                        onClick = {
                            val reminder = "Hi ${entry.lease.tenantName}, friendly reminder that rent of ${CurrencyFormat.formatCents(entry.remainingCents)} for ${entry.unit.unitLabel} (${entry.billingPeriod.formatFull()}) was due ${entry.dueDate.formatShort()}."
                            if (!launchSmsComposer(context, entry.lease.phone, reminder)) {
                                onContactUnavailable()
                            }
                        },
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.testTag("alert_sms_rent_${entry.lease.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = stringResource(R.string.alerts_message_tenant),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(modifier = Modifier.fillMaxWidth()) {
            SplitButtonLayout(
                leadingButton = {
                    SplitButtonDefaults.LeadingButton(
                        onClick = { onRecordPayment(null) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("alert_record_payment_${entry.lease.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Payments,
                            contentDescription = null,
                            modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
                        )
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.rent_roll_record_payment))
                    }
                },
                trailingButton = {
                    SplitButtonDefaults.TrailingButton(
                        checked = menuExpanded,
                        onCheckedChange = { menuExpanded = it },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                stateDescription = if (menuExpanded) "Expanded" else "Collapsed"
                                contentDescription = "More payment options"
                            }
                            .testTag("alert_split_menu_${entry.lease.id}"),
                    ) {
                        val rotationState = animateFloatAsState(
                            targetValue = if (menuExpanded) 180f else 0f,
                            label = "alert_split_chevron",
                        )
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier
                                .size(SplitButtonDefaults.TrailingIconSize)
                                .graphicsLayer { rotationZ = rotationState.value },
                        )
                    }
                },
            )
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Record 50% partial") },
                    leadingIcon = { Icon(Icons.Outlined.PieChart, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onRecordPayment((entry.remainingCents / 2L).coerceAtLeast(100L))
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LeaseExpiryAlertCard(
    alert: ExpiringLeaseAlert,
    onRenewLease: () -> Unit,
    onContactUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val badgeBg = if (alert.isUrgent) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val badgeFg = if (alert.isUrgent) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val borderColor = if (alert.isUrgent) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
    }
    val statusText = when {
        alert.daysRemaining < 0 -> stringResource(R.string.alerts_lease_expired_fmt, abs(alert.daysRemaining))
        alert.daysRemaining == 0 -> stringResource(R.string.alerts_lease_expires_today)
        else -> stringResource(R.string.alerts_lease_expires_in_fmt, alert.daysRemaining)
    }

    LedgerCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier.testTag("alert_lease_card_${alert.lease.id}"),
        borderColor = borderColor,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                ExpressiveIconBadge(
                    icon = Icons.Outlined.EventBusy,
                    badgeShape = if (alert.isUrgent) ExpressiveBadgeShape.SOFT_BURST else ExpressiveBadgeShape.COOKIE_9,
                    containerColor = badgeBg,
                    contentColor = if (alert.isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                    size = 44.dp,
                    iconSize = 21.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "${alert.property.name} • ${alert.unit.unitLabel}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${alert.lease.tenantName} • Ends ${alert.leaseEndDate.formatShort()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(text = statusText, containerColor = badgeBg, contentColor = badgeFg)
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onRenewLease,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 50.dp)
                    .testTag("alert_renew_lease_${alert.lease.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Update,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.alerts_renew_lease))
            }

            if (alert.lease.phone.isNotBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalIconButton(
                    onClick = {
                        if (!launchDialer(context, alert.lease.phone)) {
                            onContactUnavailable()
                        }
                    },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.testTag("alert_call_lease_${alert.lease.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Call,
                        contentDescription = stringResource(R.string.alerts_call_tenant),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                FilledTonalIconButton(
                    onClick = {
                        val msg = "Hi ${alert.lease.tenantName}, your lease for ${alert.unit.unitLabel} at ${alert.property.name} ends on ${alert.leaseEndDate.formatShort()}. Let's discuss renewal options."
                        if (!launchSmsComposer(context, alert.lease.phone, msg)) {
                            onContactUnavailable()
                        }
                    },
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.testTag("alert_sms_lease_${alert.lease.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Sms,
                        contentDescription = stringResource(R.string.alerts_message_tenant),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
