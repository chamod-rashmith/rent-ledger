package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.FloatingToolbarDefaults.floatingToolbarVerticalNestedScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.PropertyEntity
import com.example.data.UnitEntity
import com.example.domain.CurrencyFormat
import com.example.domain.LedgerDate
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.UnitWithLease
import com.example.ui.adaptive.LocalAdaptiveLayoutInfo
import com.example.ui.components.IllustratedEmptyState
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.components.launchDialer
import com.example.ui.components.launchSmsComposer
import com.example.ui.theme.LedgerNumberMediumStyle
import com.example.ui.theme.LedgerNumberSmallStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PropertyDetailScreen(
    summary: PropertySummary?,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onEditProperty: (PropertyEntity) -> Unit,
    onDeleteProperty: (PropertyEntity) -> Unit,
    onAddUnit: (String) -> Unit,
    onEditUnit: (UnitEntity) -> Unit,
    onDeleteUnit: (UnitEntity) -> Unit,
    onAssignOrEditLease: (UnitWithLease) -> Unit,
    onVacateUnit: (UnitWithLease) -> Unit,
    onContactUnavailable: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    modifier: Modifier = Modifier,
) {
    if (summary == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(contentPadding)
                .consumeWindowInsets(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.properties_no_results),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        return
    }

    val adaptive = LocalAdaptiveLayoutInfo.current
    val layoutDirection = LocalLayoutDirection.current
    val property = summary.property
    var toolbarExpanded by rememberSaveable { mutableStateOf(true) }
    val horizontalPad = if (showBackButton) adaptive.horizontalPadding else 20.dp

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                modifier = Modifier.padding(
                    top = contentPadding.calculateTopPadding(),
                    start = if (showBackButton) contentPadding.calculateStartPadding(layoutDirection) else 0.dp,
                    end = contentPadding.calculateEndPadding(layoutDirection),
                ),
                title = {
                    Text(
                        text = property.name,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (showBackButton) {
                        FilledTonalIconButton(
                            onClick = onBack,
                            shapes = IconButtonDefaults.shapes(),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            ),
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .testTag("property_detail_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.property_detail_back),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 320.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(contentPadding)
                    .floatingToolbarVerticalNestedScroll(
                        expanded = toolbarExpanded,
                        onExpand = { toolbarExpanded = true },
                        onCollapse = { toolbarExpanded = false },
                    ),
                contentPadding = PaddingValues(
                    start = (if (showBackButton) contentPadding.calculateStartPadding(layoutDirection) else 0.dp) + horizontalPad,
                    end = contentPadding.calculateEndPadding(layoutDirection) + horizontalPad,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = contentPadding.calculateBottomPadding() + 112.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
            ) {
                item(key = "property_meta", span = { GridItemSpan(maxLineSpan) }, contentType = "property_meta") {
                    LedgerCard(
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(
                                text = PropertyType.fromStored(property.propertyType).label,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(
                                    R.string.property_monthly_expected_fmt,
                                    CurrencyFormat.formatCents(summary.expectedMonthlyRentCents),
                                ),
                                style = LedgerNumberMediumStyle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (property.address.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = property.address,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        if (property.notes.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = property.notes,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (summary.totalUnits == 0) {
                                    stringResource(R.string.property_no_units)
                                } else {
                                    stringResource(
                                        R.string.property_units_count_fmt,
                                        summary.occupiedUnits,
                                        summary.totalUnits,
                                    )
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (summary.potentialMonthlyRentCents > summary.expectedMonthlyRentCents) {
                                Text(
                                    text = "Full potential ${CurrencyFormat.formatCents(summary.potentialMonthlyRentCents)}",
                                    style = LedgerNumberSmallStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item(key = "units_header", span = { GridItemSpan(maxLineSpan) }, contentType = "section_header") {
                    Text(
                        text = stringResource(R.string.property_detail_units_header),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (summary.units.isEmpty()) {
                    item(key = "empty_units", span = { GridItemSpan(maxLineSpan) }, contentType = "empty_state") {
                        IllustratedEmptyState(
                            title = stringResource(R.string.property_detail_empty_units_title),
                            body = stringResource(R.string.property_detail_empty_units_body),
                            actionLabel = stringResource(R.string.property_detail_add_unit),
                            onAction = { onAddUnit(property.id) },
                            actionTestTag = "property_detail_empty_add_unit_button",
                            showIllustration = false,
                        )
                    }
                } else {
                    items(
                        items = summary.units,
                        key = { it.unit.id },
                        contentType = { "unit_card" },
                    ) { unitWithLease ->
                        UnitDetailCard(
                            propertyName = property.name,
                            unitWithLease = unitWithLease,
                            onEditUnit = { onEditUnit(unitWithLease.unit) },
                            onDeleteUnit = { onDeleteUnit(unitWithLease.unit) },
                            onAssignOrEditLease = { onAssignOrEditLease(unitWithLease) },
                            onVacateUnit = { onVacateUnit(unitWithLease) },
                            onContactUnavailable = onContactUnavailable,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Expressive Floating Action Toolbar anchored above system navigation bar
            HorizontalFloatingToolbar(
                expanded = toolbarExpanded,
                colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(
                    toolbarContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    toolbarContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = contentPadding.calculateBottomPadding())
                    .offset(y = -FloatingToolbarDefaults.ScreenOffset)
                    .zIndex(1f)
                    .testTag("property_detail_floating_toolbar"),
                leadingContent = {
                    IconButton(
                        onClick = { onEditProperty(property) },
                        modifier = Modifier.testTag("property_detail_edit_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(R.string.property_detail_edit),
                        )
                    }
                },
                trailingContent = {
                    IconButton(
                        onClick = { onDeleteProperty(property) },
                        modifier = Modifier.testTag("property_detail_delete_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.property_detail_delete),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                },
                content = {
                    FilledIconButton(
                        onClick = { onAddUnit(property.id) },
                        shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .width(64.dp)
                            .testTag("property_detail_add_unit_fab"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.property_detail_add_unit),
                        )
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun UnitDetailCard(
    propertyName: String,
    unitWithLease: UnitWithLease,
    onEditUnit: () -> Unit,
    onDeleteUnit: () -> Unit,
    onAssignOrEditLease: () -> Unit,
    onVacateUnit: () -> Unit,
    onContactUnavailable: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val unit = unitWithLease.unit
    val lease = unitWithLease.activeLease

    LedgerCard(
        shape = MaterialTheme.shapes.large,
        modifier = modifier.testTag("unit_card_${unit.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = unit.unitLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = stringResource(
                            if (lease != null) R.string.unit_status_occupied
                            else R.string.unit_status_vacant
                        ),
                        containerColor = if (lease != null) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (lease != null) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(CurrencyFormat.formatCents(unit.monthlyRentCents))
                        append(" / mo  •  ")
                        append("Due day ${unit.dueDayOfMonth}")
                        if (unit.securityDepositCents > 0L) {
                            append("  •  Deposit ${CurrencyFormat.formatCents(unit.securityDepositCents)}")
                        }
                    },
                    style = LedgerNumberSmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row {
                IconButton(
                    onClick = onEditUnit,
                    modifier = Modifier.testTag("edit_unit_${unit.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.unit_edit),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDeleteUnit,
                    modifier = Modifier.testTag("delete_unit_${unit.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.unit_delete),
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(12.dp))

        if (lease == null) {
            Button(
                onClick = onAssignOrEditLease,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("assign_tenant_${unit.id}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PersonAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.unit_assign_tenant))
            }
        } else {
            val startStr = LedgerDate.fromEpochDay(lease.leaseStartEpochDay).formatShort()
            val endStr = LedgerDate.fromEpochDay(lease.leaseEndEpochDay).formatShort()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lease.tenantName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.unit_lease_range_fmt, startStr, endStr),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (lease.email.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = lease.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (lease.phone.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilledTonalIconButton(
                            onClick = {
                                if (!launchDialer(context, lease.phone)) {
                                    onContactUnavailable()
                                }
                            },
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.testTag("call_tenant_${lease.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Call,
                                contentDescription = stringResource(R.string.alerts_call_tenant),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        FilledTonalIconButton(
                            onClick = {
                                val msg = "Hi ${lease.tenantName}, checking in regarding ${unit.unitLabel} at $propertyName."
                                if (!launchSmsComposer(context, lease.phone, msg)) {
                                    onContactUnavailable()
                                }
                            },
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.testTag("sms_tenant_${lease.id}"),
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = onAssignOrEditLease,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("edit_lease_${unit.id}"),
                ) {
                    Text(stringResource(R.string.unit_edit_lease))
                }
                OutlinedButton(
                    onClick = onVacateUnit,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("vacate_unit_${unit.id}"),
                ) {
                    Text(stringResource(R.string.unit_vacate))
                }
            }
        }
    }
}
