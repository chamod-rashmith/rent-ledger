package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.PropertyEntity
import com.example.data.RentPaymentEntity
import com.example.data.UnitEntity
import com.example.domain.ExpiringLeaseAlert
import com.example.domain.ExportReportType
import com.example.domain.RentRollEntry
import com.example.domain.UnitWithLease
import com.example.domain.YearMonthKey
import com.example.ui.components.AccountSheet
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ExportReportSheet
import com.example.ui.components.PaymentReceiptDialog
import com.example.ui.components.PropertyFormSheet
import com.example.ui.components.RecordPaymentSheet
import com.example.ui.components.RenewLeaseSheet
import com.example.ui.components.TenantLeaseFormSheet
import com.example.ui.components.UnitFormSheet
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.PropertiesScreen
import com.example.ui.screens.PropertyDetailScreen
import com.example.ui.screens.RentRollScreen
import kotlinx.coroutines.launch

const val ROUTE_OVERVIEW = "overview"
const val ROUTE_PROPERTIES = "properties"
const val ROUTE_RENT_ROLL = "rent_roll"
const val ROUTE_ANALYTICS = "analytics"
const val ROUTE_ALERTS = "alerts"
const val ROUTE_PROPERTY_DETAIL = "property_detail/{propertyId}"

private data class TopLevelDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopLevelDestinations = listOf(
    TopLevelDestination(
        route = ROUTE_OVERVIEW,
        labelRes = R.string.nav_overview,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_tab_overview",
    ),
    TopLevelDestination(
        route = ROUTE_PROPERTIES,
        labelRes = R.string.nav_properties,
        selectedIcon = Icons.Filled.Apartment,
        unselectedIcon = Icons.Outlined.Apartment,
        testTag = "nav_tab_properties",
    ),
    TopLevelDestination(
        route = ROUTE_RENT_ROLL,
        labelRes = R.string.nav_rent_roll,
        selectedIcon = Icons.Filled.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_tab_rent_roll",
    ),
    TopLevelDestination(
        route = ROUTE_ANALYTICS,
        labelRes = R.string.nav_analytics,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_analytics",
    ),
    TopLevelDestination(
        route = ROUTE_ALERTS,
        labelRes = R.string.nav_alerts,
        selectedIcon = Icons.Filled.Notifications,
        unselectedIcon = Icons.Outlined.Notifications,
        testTag = "nav_tab_alerts",
    ),
)

private data class ReceiptDialogTarget(
    val leaseId: String,
    val billingPeriod: YearMonthKey,
)

private data class PaymentSheetRequest(
    val entry: RentRollEntry,
    val initialAmountCents: Long? = null,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RentLedgerApp(
    viewModel: RentLedgerViewModel,
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_OVERVIEW
    val isTopLevelRoute = TopLevelDestinations.any { it.route == currentRoute }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val noContactAppMsg = stringResource(R.string.msg_no_contact_app)

    var fabMenuExpanded by rememberSaveable { mutableStateOf(false) }

    // Modal state holders
    var showAccountSheet by remember { mutableStateOf(false) }
    var showPropertySheet by remember { mutableStateOf(false) }
    var editingProperty by remember { mutableStateOf<PropertyEntity?>(null) }

    var unitSheetPropertyId by remember { mutableStateOf<String?>(null) }
    var editingUnit by remember { mutableStateOf<UnitEntity?>(null) }

    var leaseSheetTarget by remember { mutableStateOf<UnitWithLease?>(null) }
    var paymentSheetRequest by remember { mutableStateOf<PaymentSheetRequest?>(null) }
    var renewLeaseTarget by remember { mutableStateOf<ExpiringLeaseAlert?>(null) }
    var receiptDialogTarget by remember { mutableStateOf<ReceiptDialogTarget?>(null) }
    var exportSheetType by remember { mutableStateOf<ExportReportType?>(null) }

    // Confirm dialogs
    var deletingProperty by remember { mutableStateOf<PropertyEntity?>(null) }
    var deletingUnit by remember { mutableStateOf<UnitEntity?>(null) }
    var vacatingUnit by remember { mutableStateOf<UnitWithLease?>(null) }
    var deletingPayment by remember { mutableStateOf<RentPaymentEntity?>(null) }

    LaunchedEffect(currentRoute) {
        fabMenuExpanded = false
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is LedgerUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(
                        message = event.message,
                        duration = SnackbarDuration.Short,
                    )
                }
                is LedgerUiEvent.PaymentRecorded -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Payment recorded • ${event.receiptNumber}",
                        actionLabel = "Receipt",
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.selectPeriod(event.billingPeriod)
                        receiptDialogTarget = ReceiptDialogTarget(
                            leaseId = event.leaseId,
                            billingPeriod = event.billingPeriod,
                        )
                    }
                }
            }
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        fabMenuExpanded = false
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            NavHost(
                navController = navController,
                startDestination = ROUTE_OVERVIEW,
                modifier = contentModifier,
            ) {
                composable(ROUTE_OVERVIEW) {
                    OverviewScreen(
                        uiState = uiState,
                        userDisplayName = userDisplayName,
                        userPhotoUrl = userPhotoUrl,
                        onOpenAccount = { showAccountSheet = true },
                        onRetrySync = viewModel::retrySync,
                        onPreviousMonth = viewModel::selectPreviousMonth,
                        onNextMonth = viewModel::selectNextMonth,
                        onAddProperty = {
                            editingProperty = null
                            showPropertySheet = true
                        },
                        onOpenProperty = { propertyId ->
                            navController.navigate("property_detail/$propertyId")
                        },
                        onOpenAllProperties = { navigateToTab(ROUTE_PROPERTIES) },
                        onOpenAllAlerts = { navigateToTab(ROUTE_ALERTS) },
                        onOpenAnalytics = { navigateToTab(ROUTE_ANALYTICS) },
                        onRecordPayment = { entry ->
                            paymentSheetRequest = PaymentSheetRequest(entry)
                        },
                        onRenewLease = { alert -> renewLeaseTarget = alert },
                    )
                }

                composable(ROUTE_PROPERTIES) {
                    PropertiesScreen(
                        uiState = uiState,
                        onSearchQueryChange = viewModel::updateSearchQuery,
                        onAddProperty = {
                            editingProperty = null
                            showPropertySheet = true
                        },
                        onOpenProperty = { propertyId ->
                            navController.navigate("property_detail/$propertyId")
                        },
                    )
                }

                composable(ROUTE_RENT_ROLL) {
                    RentRollScreen(
                        uiState = uiState,
                        onPreviousMonth = viewModel::selectPreviousMonth,
                        onNextMonth = viewModel::selectNextMonth,
                        onSelectFilter = viewModel::selectFilter,
                        onRecordPayment = { entry, amount ->
                            paymentSheetRequest = PaymentSheetRequest(entry, amount)
                        },
                        onOpenReceipt = { entry ->
                            receiptDialogTarget = ReceiptDialogTarget(
                                leaseId = entry.lease.id,
                                billingPeriod = entry.billingPeriod,
                            )
                        },
                        onOpenProperties = { navigateToTab(ROUTE_PROPERTIES) },
                        onExportLedger = { exportSheetType = ExportReportType.MONTHLY_LEDGER },
                        onContactUnavailable = {
                            scope.launch {
                                snackbarHostState.showSnackbar(noContactAppMsg)
                            }
                        },
                    )
                }

                composable(ROUTE_ANALYTICS) {
                    AnalyticsScreen(
                        uiState = uiState,
                        onPreviousMonth = viewModel::selectPreviousMonth,
                        onNextMonth = viewModel::selectNextMonth,
                        onSelectRange = viewModel::selectAnalyticsRange,
                        onSelectPropertyFilter = viewModel::selectAnalyticsProperty,
                        onAddProperty = {
                            editingProperty = null
                            showPropertySheet = true
                        },
                        onOpenProperty = { propertyId ->
                            navController.navigate("property_detail/$propertyId")
                        },
                        onExportReport = { exportSheetType = ExportReportType.FINANCIAL_ANALYTICS },
                    )
                }

                composable(ROUTE_ALERTS) {
                    AlertsScreen(
                        uiState = uiState,
                        onRecordPayment = { entry, amount ->
                            paymentSheetRequest = PaymentSheetRequest(entry, amount)
                        },
                        onRenewLease = { alert -> renewLeaseTarget = alert },
                        onContactUnavailable = {
                            scope.launch {
                                snackbarHostState.showSnackbar(noContactAppMsg)
                            }
                        },
                    )
                }

                composable(
                    route = ROUTE_PROPERTY_DETAIL,
                    arguments = listOf(navArgument("propertyId") { type = NavType.StringType }),
                ) { backStackEntry ->
                    val propertyId = backStackEntry.arguments?.getString("propertyId").orEmpty()
                    val summary = uiState.propertyById(propertyId)
                    PropertyDetailScreen(
                        summary = summary,
                        onBack = { navController.popBackStack() },
                        onEditProperty = { prop ->
                            editingProperty = prop
                            showPropertySheet = true
                        },
                        onDeleteProperty = { prop -> deletingProperty = prop },
                        onAddUnit = { pid ->
                            editingUnit = null
                            unitSheetPropertyId = pid
                        },
                        onEditUnit = { unit ->
                            editingUnit = unit
                            unitSheetPropertyId = unit.propertyId
                        },
                        onDeleteUnit = { unit -> deletingUnit = unit },
                        onAssignOrEditLease = { unitWithLease -> leaseSheetTarget = unitWithLease },
                        onVacateUnit = { unitWithLease -> vacatingUnit = unitWithLease },
                        onContactUnavailable = {
                            scope.launch {
                                snackbarHostState.showSnackbar(noContactAppMsg)
                            }
                        },
                    )
                }
            }
        }

        if (useNavigationRail) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isTopLevelRoute) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            header = {
                                if (currentRoute == ROUTE_OVERVIEW || currentRoute == ROUTE_PROPERTIES) {
                                    FloatingActionButton(
                                        onClick = {
                                            editingProperty = null
                                            showPropertySheet = true
                                        },
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .padding(top = 8.dp)
                                            .testTag("rail_add_property_fab"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = stringResource(R.string.properties_add),
                                        )
                                    }
                                    Spacer(modifier = Modifier.padding(top = 8.dp))
                                }
                            },
                        ) {
                            TopLevelDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        NavTabIcon(
                                            dest = dest,
                                            selected = selected,
                                            alertCount = uiState.totalAlertCount,
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        mainContent(Modifier.fillMaxSize())
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                floatingActionButton = {
                    when {
                        currentRoute == ROUTE_OVERVIEW && uiState.properties.isNotEmpty() -> {
                            FloatingActionButtonMenu(
                                expanded = fabMenuExpanded,
                                button = {
                                    ToggleFloatingActionButton(
                                        checked = fabMenuExpanded,
                                        onCheckedChange = { fabMenuExpanded = !fabMenuExpanded },
                                        modifier = Modifier
                                            .semantics {
                                                stateDescription = if (fabMenuExpanded) "Expanded" else "Collapsed"
                                                contentDescription = "Quick actions menu"
                                            }
                                            .testTag("overview_fab_menu_toggle"),
                                    ) {
                                        val iconVector by remember {
                                            derivedStateOf {
                                                if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Add
                                            }
                                        }
                                        Icon(
                                            imageVector = iconVector,
                                            contentDescription = null,
                                            modifier = Modifier.animateIcon({ checkedProgress }),
                                        )
                                    }
                                },
                            ) {
                                FloatingActionButtonMenuItem(
                                    onClick = {
                                        fabMenuExpanded = false
                                        editingProperty = null
                                        showPropertySheet = true
                                    },
                                    icon = { Icon(Icons.Filled.Apartment, contentDescription = null) },
                                    text = { Text(stringResource(R.string.properties_add)) },
                                    modifier = Modifier.testTag("fab_menu_add_property"),
                                )
                                FloatingActionButtonMenuItem(
                                    onClick = { navigateToTab(ROUTE_RENT_ROLL) },
                                    icon = { Icon(Icons.Filled.ReceiptLong, contentDescription = null) },
                                    text = { Text(stringResource(R.string.nav_rent_roll)) },
                                    modifier = Modifier.testTag("fab_menu_rent_roll"),
                                )
                                FloatingActionButtonMenuItem(
                                    onClick = { navigateToTab(ROUTE_ANALYTICS) },
                                    icon = { Icon(Icons.Filled.BarChart, contentDescription = null) },
                                    text = { Text(stringResource(R.string.nav_analytics)) },
                                    modifier = Modifier.testTag("fab_menu_analytics"),
                                )
                                FloatingActionButtonMenuItem(
                                    onClick = {
                                        fabMenuExpanded = false
                                        exportSheetType = ExportReportType.MONTHLY_LEDGER
                                    },
                                    icon = { Icon(Icons.Filled.Description, contentDescription = null) },
                                    text = { Text(stringResource(R.string.export_sheet_title)) },
                                    modifier = Modifier.testTag("fab_menu_export_report"),
                                )
                                FloatingActionButtonMenuItem(
                                    onClick = { navigateToTab(ROUTE_ALERTS) },
                                    icon = { Icon(Icons.Filled.Notifications, contentDescription = null) },
                                    text = { Text(stringResource(R.string.nav_alerts)) },
                                    modifier = Modifier.testTag("fab_menu_alerts"),
                                )
                            }
                        }
                        currentRoute == ROUTE_PROPERTIES -> {
                            ExtendedFloatingActionButton(
                                onClick = {
                                    editingProperty = null
                                    showPropertySheet = true
                                },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                    )
                                },
                                text = { Text(stringResource(R.string.properties_add)) },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("add_property_fab"),
                            )
                        }
                    }
                },
                bottomBar = {
                    if (isTopLevelRoute) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp,
                        ) {
                            TopLevelDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        NavTabIcon(
                                            dest = dest,
                                            selected = selected,
                                            alertCount = uiState.totalAlertCount,
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                mainContent(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }

    // --- Modal Bottom Sheets & Dialogs ---

    if (showPropertySheet) {
        PropertyFormSheet(
            existing = editingProperty,
            onDismiss = {
                showPropertySheet = false
                editingProperty = null
            },
            onSave = { name, address, type, notes ->
                viewModel.saveProperty(editingProperty, name, address, type, notes)
                showPropertySheet = false
                editingProperty = null
            },
        )
    }

    val activeUnitPropId = unitSheetPropertyId
    if (activeUnitPropId != null) {
        UnitFormSheet(
            existing = editingUnit,
            onDismiss = {
                unitSheetPropertyId = null
                editingUnit = null
            },
            onSave = { label, rentCents, dueDay, depositCents, notes ->
                viewModel.saveUnit(
                    existing = editingUnit,
                    propertyId = activeUnitPropId,
                    unitLabel = label,
                    monthlyRentCents = rentCents,
                    dueDayOfMonth = dueDay,
                    securityDepositCents = depositCents,
                    notes = notes,
                )
                unitSheetPropertyId = null
                editingUnit = null
            },
        )
    }

    if (showAccountSheet) {
        AccountSheet(
            displayName = userDisplayName,
            email = userEmail,
            photoUrl = userPhotoUrl,
            propertyCount = uiState.monthlySummary.totalProperties,
            unitCount = uiState.monthlySummary.totalUnits,
            onDismiss = { showAccountSheet = false },
        )
    }

    val activeExportType = exportSheetType
    if (activeExportType != null) {
        ExportReportSheet(
            uiState = uiState,
            initialReportType = activeExportType,
            landlordName = userDisplayName,
            onDismiss = { exportSheetType = null },
            onExportMessage = { msg ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        message = msg,
                        duration = SnackbarDuration.Short,
                    )
                }
            },
        )
    }

    val activeLeaseTarget = leaseSheetTarget
    if (activeLeaseTarget != null) {
        TenantLeaseFormSheet(
            unitLabel = activeLeaseTarget.unit.unitLabel,
            existing = activeLeaseTarget.activeLease,
            onDismiss = { leaseSheetTarget = null },
            onSave = { tenantName, phone, email, startDay, endDay, notes ->
                viewModel.saveTenantLease(
                    existing = activeLeaseTarget.activeLease,
                    propertyId = activeLeaseTarget.unit.propertyId,
                    unitId = activeLeaseTarget.unit.id,
                    tenantName = tenantName,
                    phone = phone,
                    email = email,
                    leaseStartEpochDay = startDay,
                    leaseEndEpochDay = endDay,
                    notes = notes,
                )
                leaseSheetTarget = null
            },
        )
    }

    val activePaymentRequest = paymentSheetRequest
    if (activePaymentRequest != null) {
        RecordPaymentSheet(
            entry = activePaymentRequest.entry,
            initialAmountCents = activePaymentRequest.initialAmountCents,
            onDismiss = { paymentSheetRequest = null },
            onSave = { amountCents, paidDateDay, method, note ->
                viewModel.recordPayment(
                    entry = activePaymentRequest.entry,
                    amountPaidCents = amountCents,
                    paidDateEpochDay = paidDateDay,
                    paymentMethod = method,
                    note = note,
                )
                paymentSheetRequest = null
            },
        )
    }

    val activeRenewTarget = renewLeaseTarget
    if (activeRenewTarget != null) {
        RenewLeaseSheet(
            alert = activeRenewTarget,
            onDismiss = { renewLeaseTarget = null },
            onConfirmRenewal = { newEndDay, newRentCents ->
                viewModel.renewLease(
                    leaseId = activeRenewTarget.lease.id,
                    unitId = activeRenewTarget.unit.id,
                    leaseStartEpochDay = activeRenewTarget.lease.leaseStartEpochDay,
                    newEndEpochDay = newEndDay,
                    newMonthlyRentCents = newRentCents,
                )
                renewLeaseTarget = null
            },
        )
    }

    val activeReceiptTarget = receiptDialogTarget
    if (activeReceiptTarget != null) {
        val liveEntry = uiState.findRentRollEntry(
            leaseId = activeReceiptTarget.leaseId,
            period = activeReceiptTarget.billingPeriod,
        )
        if (liveEntry == null || liveEntry.payments.isEmpty()) {
            receiptDialogTarget = null
        } else {
            PaymentReceiptDialog(
                entry = liveEntry,
                onDismiss = { receiptDialogTarget = null },
                onRequestDeletePayment = { payment -> deletingPayment = payment },
            )
        }
    }

    deletingProperty?.let { prop ->
        ConfirmActionDialog(
            title = stringResource(R.string.confirm_delete_property_title),
            body = stringResource(R.string.confirm_delete_property_body),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.deleteProperty(prop.id)
                deletingProperty = null
                navController.popBackStack()
            },
            onDismiss = { deletingProperty = null },
        )
    }

    deletingUnit?.let { unit ->
        ConfirmActionDialog(
            title = stringResource(R.string.confirm_delete_unit_title),
            body = stringResource(R.string.confirm_delete_unit_body),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.deleteUnit(unit.id)
                deletingUnit = null
            },
            onDismiss = { deletingUnit = null },
        )
    }

    vacatingUnit?.let { unitWithLease ->
        ConfirmActionDialog(
            title = stringResource(R.string.confirm_vacate_unit_title),
            body = stringResource(R.string.confirm_vacate_unit_body),
            confirmLabel = stringResource(R.string.unit_vacate),
            isDestructive = false,
            onConfirm = {
                viewModel.vacateUnit(unitWithLease.unit.id)
                vacatingUnit = null
            },
            onDismiss = { vacatingUnit = null },
        )
    }

    deletingPayment?.let { payment ->
        ConfirmActionDialog(
            title = stringResource(R.string.confirm_delete_payment_title),
            body = stringResource(R.string.confirm_delete_payment_body),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = {
                viewModel.deletePayment(payment)
                deletingPayment = null
            },
            onDismiss = { deletingPayment = null },
        )
    }
}

@Composable
private fun NavTabIcon(
    dest: TopLevelDestination,
    selected: Boolean,
    alertCount: Int,
) {
    val icon = if (selected) dest.selectedIcon else dest.unselectedIcon
    if (dest.route == ROUTE_ALERTS && alertCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ) {
                    Text(if (alertCount > 99) "99+" else alertCount.toString())
                }
            },
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}
