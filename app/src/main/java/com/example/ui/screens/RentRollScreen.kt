package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CurrencyFormat
import com.example.domain.RentRollEntry
import com.example.domain.RentRollFilter
import com.example.domain.RentStatus
import com.example.ui.RentLedgerUiState
import com.example.ui.adaptive.AdaptiveNavType
import com.example.ui.adaptive.LocalAdaptiveLayoutInfo
import com.example.ui.adaptive.addContentPadding
import com.example.ui.components.ExpressiveLoadingState
import com.example.ui.components.IllustratedEmptyState
import com.example.ui.components.LedgerCard
import com.example.ui.components.MonthSelectorBar
import com.example.ui.components.RentStatusBadge
import com.example.ui.components.launchDialer
import com.example.ui.components.launchSmsComposer
import com.example.ui.theme.LedgerNumberMediumStyle
import com.example.ui.theme.LedgerNumberSmallStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RentRollScreen(
    uiState: RentLedgerUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectFilter: (RentRollFilter) -> Unit,
    onRecordPayment: (RentRollEntry, Long?) -> Unit,
    onOpenReceipt: (RentRollEntry) -> Unit,
    onOpenProperties: () -> Unit,
    onExportLedger: () -> Unit,
    onContactUnavailable: () -> Unit,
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
        item(key = "header", span = { GridItemSpan(maxLineSpan) }, contentType = "rent_roll_header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.rent_roll_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    MonthSelectorBar(
                        period = uiState.selectedPeriod,
                        onPrevious = onPreviousMonth,
                        onNext = onNextMonth,
                    )
                }

                if (uiState.rentRollAll.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LedgerCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.overview_collected_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = CurrencyFormat.formatCents(summary.collectedCents),
                                    style = LedgerNumberMediumStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stringResource(R.string.overview_remaining_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = CurrencyFormat.formatCents(summary.remainingCents),
                                    style = LedgerNumberMediumStyle,
                                    color = if (summary.remainingCents > 0L) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = stringResource(R.string.rent_status_paid),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "${summary.paidUnits}/${uiState.rentRollAll.size}",
                                    style = LedgerNumberMediumStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = onExportLedger,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("rent_roll_export_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.rent_roll_export_ledger))
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val filterCounts = remember(uiState.rentRollAll) {
                        var overdue = 0
                        var unpaid = 0
                        var partial = 0
                        var paid = 0
                        for (entry in uiState.rentRollAll) {
                            when (entry.status) {
                                RentStatus.OVERDUE -> {
                                    overdue++
                                    unpaid++
                                }
                                RentStatus.DUE_SOON, RentStatus.UPCOMING -> unpaid++
                                RentStatus.PARTIAL -> partial++
                                RentStatus.PAID -> paid++
                            }
                        }
                        intArrayOf(uiState.rentRollAll.size, overdue, unpaid, partial, paid)
                    }

                    val filterItems = listOf(
                        Triple(
                            RentRollFilter.ALL,
                            "${stringResource(R.string.rent_roll_filter_all)} (${filterCounts[0]})",
                            "rent_filter_all",
                        ),
                        Triple(
                            RentRollFilter.OVERDUE,
                            "${stringResource(R.string.rent_roll_filter_overdue)} (${filterCounts[1]})",
                            "rent_filter_overdue",
                        ),
                        Triple(
                            RentRollFilter.UNPAID,
                            "${stringResource(R.string.rent_roll_filter_unpaid)} (${filterCounts[2]})",
                            "rent_filter_unpaid",
                        ),
                        Triple(
                            RentRollFilter.PARTIAL,
                            "${stringResource(R.string.rent_roll_filter_partial)} (${filterCounts[3]})",
                            "rent_filter_partial",
                        ),
                        Triple(
                            RentRollFilter.PAID,
                            "${stringResource(R.string.rent_roll_filter_paid)} (${filterCounts[4]})",
                            "rent_filter_paid",
                        ),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    ) {
                        filterItems.forEachIndexed { index, (filter, label, tag) ->
                            val selected = uiState.selectedFilter == filter
                            ToggleButton(
                                checked = selected,
                                onCheckedChange = { onSelectFilter(filter) },
                                shapes = when (index) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    filterItems.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics { role = Role.RadioButton }
                                    .testTag(tag),
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }
        }

        if (uiState.rentRollAll.isEmpty()) {
            item(key = "empty_rent_roll", span = { GridItemSpan(maxLineSpan) }, contentType = "empty_state") {
                IllustratedEmptyState(
                    title = stringResource(R.string.rent_roll_empty_title),
                    body = stringResource(R.string.rent_roll_empty_body),
                    actionLabel = stringResource(R.string.properties_title),
                    onAction = onOpenProperties,
                    actionTestTag = "rent_roll_go_properties_button",
                )
            }
        } else if (uiState.rentRollFiltered.isEmpty()) {
            item(key = "empty_filter", span = { GridItemSpan(maxLineSpan) }, contentType = "empty_state") {
                IllustratedEmptyState(
                    title = stringResource(R.string.rent_roll_filter_empty),
                    body = uiState.selectedPeriod.formatFull(),
                    showIllustration = false,
                )
            }
        } else {
            items(
                items = uiState.rentRollFiltered,
                key = { "${it.lease.id}_${it.billingPeriod}" },
                contentType = { "rent_roll_card" },
            ) { entry ->
                RentRollRowCard(
                    entry = entry,
                    onRecordPayment = { amount -> onRecordPayment(entry, amount) },
                    onOpenReceipt = { onOpenReceipt(entry) },
                    onContactUnavailable = onContactUnavailable,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RentRollRowCard(
    entry: RentRollEntry,
    onRecordPayment: (Long?) -> Unit,
    onOpenReceipt: () -> Unit,
    onContactUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }

    LedgerCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier.testTag("rent_roll_card_${entry.lease.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${entry.property.name} • ${entry.unit.unitLabel}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${entry.lease.tenantName} • Due ${entry.dueDate.formatShort()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            RentStatusBadge(status = entry.status)
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "Rent ${CurrencyFormat.formatCents(entry.expectedCents)}",
                    style = LedgerNumberSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (entry.paidCents > 0L) {
                    Text(
                        text = "Paid ${CurrencyFormat.formatCents(entry.paidCents)}",
                        style = LedgerNumberSmallStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (entry.remainingCents == 0L) {
                        stringResource(R.string.rent_status_paid)
                    } else {
                        "Due ${CurrencyFormat.formatCents(entry.remainingCents)}"
                    },
                    style = LedgerNumberMediumStyle,
                    color = if (entry.remainingCents == 0L) {
                        MaterialTheme.colorScheme.primary
                    } else if (entry.status == RentStatus.OVERDUE) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                entry.latestPayment?.let { latest ->
                    Text(
                        text = latest.receiptNumber,
                        style = LedgerNumberSmallStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (entry.remainingCents > 0L) {
                Box(modifier = Modifier.weight(1f)) {
                    SplitButtonLayout(
                        leadingButton = {
                            SplitButtonDefaults.LeadingButton(
                                onClick = { onRecordPayment(null) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("rent_record_payment_${entry.lease.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Payments,
                                    contentDescription = null,
                                    modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
                                )
                                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                                Text(
                                    text = stringResource(
                                        if (entry.paidCents > 0L) R.string.rent_roll_add_payment
                                        else R.string.rent_roll_record_payment
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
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
                                    .testTag("rent_split_menu_${entry.lease.id}"),
                            ) {
                                val rotationState = animateFloatAsState(
                                    targetValue = if (menuExpanded) 180f else 0f,
                                    label = "split_chevron_rotation",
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
                            leadingIcon = {
                                Icon(Icons.Outlined.PieChart, contentDescription = null)
                            },
                            onClick = {
                                menuExpanded = false
                                onRecordPayment((entry.remainingCents / 2L).coerceAtLeast(100L))
                            },
                        )
                        if (entry.lease.phone.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.alerts_call_tenant)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Call, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    if (!launchDialer(context, entry.lease.phone)) {
                                        onContactUnavailable()
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.alerts_message_tenant)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Sms, contentDescription = null)
                                },
                                onClick = {
                                    menuExpanded = false
                                    val reminder = "Hi ${entry.lease.tenantName}, friendly reminder that rent of ${CurrencyFormat.formatCents(entry.remainingCents)} for ${entry.unit.unitLabel} (${entry.billingPeriod.formatFull()}) is due ${entry.dueDate.formatShort()}."
                                    if (!launchSmsComposer(context, entry.lease.phone, reminder)) {
                                        onContactUnavailable()
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (entry.payments.isNotEmpty()) {
                FilledTonalButton(
                    onClick = onOpenReceipt,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(if (entry.remainingCents > 0L) 0.62f else 1f)
                        .heightIn(min = 48.dp)
                        .testTag("rent_view_receipt_${entry.lease.id}"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.rent_roll_view_receipt))
                }
            }
        }
    }
}
