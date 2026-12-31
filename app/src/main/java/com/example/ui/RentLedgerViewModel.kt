package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.AppPreferences
import com.example.data.AppPreferencesRepository
import com.example.data.LedgerSnapshot
import com.example.data.PropertyEntity
import com.example.data.RentLedgerDataSource
import com.example.data.RentLedgerRepository
import com.example.data.RentPaymentEntity
import com.example.data.TenantLeaseEntity
import com.example.data.ThemeMode
import com.example.data.UnitEntity
import com.example.domain.AnalyticsRange
import com.example.domain.CurrencyConfig
import com.example.domain.ExpiringLeaseAlert
import com.example.domain.ExportFormat
import com.example.domain.FinancialAnalyticsSummary
import com.example.domain.LedgerDate
import com.example.domain.MonthlyCollectionSummary
import com.example.domain.OverdueRentAlert
import com.example.domain.PaymentMethod
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.RentRollEntry
import com.example.domain.RentRollFilter
import com.example.domain.RentStatus
import com.example.domain.YearMonthKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LedgerUiEvent {
    data class ShowMessage(val message: String) : LedgerUiEvent
    data class PaymentRecorded(
        val receiptNumber: String,
        val leaseId: String,
        val billingPeriod: YearMonthKey,
    ) : LedgerUiEvent
}

private sealed interface LedgerStreamState {
    data object Loading : LedgerStreamState
    data class Ready(val snapshot: LedgerSnapshot) : LedgerStreamState
    data class Error(val message: String) : LedgerStreamState
}

data class RentLedgerUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val selectedPeriod: YearMonthKey = YearMonthKey.current(),
    val selectedFilter: RentRollFilter = RentRollFilter.ALL,
    val propertySearchQuery: String = "",
    val properties: List<PropertySummary> = emptyList(),
    val filteredProperties: List<PropertySummary> = emptyList(),
    val rentRollAll: List<RentRollEntry> = emptyList(),
    val rentRollFiltered: List<RentRollEntry> = emptyList(),
    val monthlySummary: MonthlyCollectionSummary = MonthlyCollectionSummary(
        period = YearMonthKey.current(),
        expectedCents = 0L,
        collectedCents = 0L,
        totalProperties = 0,
        totalUnits = 0,
        occupiedUnits = 0,
        paidUnits = 0,
        partialUnits = 0,
        unpaidUnits = 0,
        overdueUnits = 0,
    ),
    val overdueAlerts: List<OverdueRentAlert> = emptyList(),
    val expiringLeaseAlerts: List<ExpiringLeaseAlert> = emptyList(),
    val analytics: FinancialAnalyticsSummary = FinancialAnalyticsSummary(),
    val preferences: AppPreferences = AppPreferences(),
) {
    val totalAlertCount: Int get() = overdueAlerts.size + expiringLeaseAlerts.size

    fun propertyById(propertyId: String): PropertySummary? =
        properties.firstOrNull { it.property.id == propertyId }

    fun findRentRollEntry(leaseId: String, period: YearMonthKey): RentRollEntry? {
        if (period == selectedPeriod) {
            rentRollAll.firstOrNull { it.lease.id == leaseId }?.let { return it }
        }
        return overdueAlerts.firstOrNull {
            it.entry.lease.id == leaseId && it.entry.billingPeriod == period
        }?.entry
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RentLedgerViewModel(
    private val userId: String,
    private val repository: RentLedgerDataSource,
    private val preferencesRepository: AppPreferencesRepository,
) : ViewModel() {

    private val retryTrigger = MutableStateFlow(0)
    private val selectedPeriod = MutableStateFlow(YearMonthKey.current())
    private val selectedFilter = MutableStateFlow(RentRollFilter.ALL)
    private val searchQuery = MutableStateFlow("")
    private val analyticsRange = MutableStateFlow(AnalyticsRange.SIX_MONTHS)
    private val analyticsPropertyId = MutableStateFlow<String?>(null)

    private val _events = MutableSharedFlow<LedgerUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<LedgerUiEvent> = _events.asSharedFlow()

    // Share Firestore snapshot and preferences once so derived slices never create duplicate listeners.
    private val sharedStreamState: StateFlow<LedgerStreamState> = retryTrigger.flatMapLatest {
        repository.observeLedgerSnapshot(userId)
            .map<LedgerSnapshot, LedgerStreamState> { LedgerStreamState.Ready(it) }
            .onStart { emit(LedgerStreamState.Loading) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(LedgerStreamState.Error(rootError.message ?: "Unable to sync your rental ledger"))
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = LedgerStreamState.Loading,
    )

    private val sharedPreferences: StateFlow<AppPreferences> = preferencesRepository.preferencesFlow
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AppPreferences(),
        )

    private val dueSoonWindowDaysFlow = sharedPreferences
        .map { it.dueSoonWindowDays }
        .distinctUntilChanged()

    private val leaseExpiryWindowDaysFlow = sharedPreferences
        .map { it.leaseExpiryWindowDays }
        .distinctUntilChanged()

    private val rentRollAndSummaryFlow = combine(
        sharedStreamState,
        selectedPeriod,
        dueSoonWindowDaysFlow,
    ) { stream, period, dueSoonDays ->
        if (stream is LedgerStreamState.Ready) {
            val today = LedgerDate.today()
            val rentRollAll = RentLedgerRepository.computeRentRoll(
                snapshot = stream.snapshot,
                period = period,
                today = today,
                dueSoonWindowDays = dueSoonDays,
            )
            val summary = RentLedgerRepository.computeSummary(stream.snapshot, rentRollAll, period)
            rentRollAll to summary
        } else {
            emptyList<RentRollEntry>() to MonthlyCollectionSummary(
                period = period,
                expectedCents = 0L,
                collectedCents = 0L,
                totalProperties = 0,
                totalUnits = 0,
                occupiedUnits = 0,
                paidUnits = 0,
                partialUnits = 0,
                unpaidUnits = 0,
                overdueUnits = 0,
            )
        }
    }

    private val alertsFlow = combine(
        sharedStreamState,
        dueSoonWindowDaysFlow,
        leaseExpiryWindowDaysFlow,
    ) { stream, dueSoonDays, leaseExpiryDays ->
        if (stream is LedgerStreamState.Ready) {
            val today = LedgerDate.today()
            val overdue = RentLedgerRepository.computeOverdueAndDueSoonAlerts(
                snapshot = stream.snapshot,
                today = today,
                dueSoonWindowDays = dueSoonDays,
            )
            val expiring = RentLedgerRepository.computeExpiringLeaseAlerts(
                snapshot = stream.snapshot,
                today = today,
                leaseExpiryWindowDays = leaseExpiryDays,
            )
            overdue to expiring
        } else {
            emptyList<OverdueRentAlert>() to emptyList<ExpiringLeaseAlert>()
        }
    }

    private val analyticsFlow = combine(
        sharedStreamState,
        selectedPeriod,
        analyticsRange,
        analyticsPropertyId,
    ) { stream, period, range, propFilterId ->
        if (stream is LedgerStreamState.Ready) {
            RentLedgerRepository.computeFinancialAnalytics(
                snapshot = stream.snapshot,
                anchorPeriod = period,
                range = range,
                propertyIdFilter = propFilterId,
            )
        } else {
            FinancialAnalyticsSummary(
                range = range,
                anchorPeriod = period,
                selectedPropertyId = propFilterId,
            )
        }
    }

    private val viewControlsFlow = combine(
        selectedPeriod,
        selectedFilter,
        searchQuery,
        sharedPreferences,
    ) { period, filter, query, prefs ->
        ViewControls(period, filter, query, prefs)
    }

    val uiState: StateFlow<RentLedgerUiState> = combine(
        sharedStreamState,
        viewControlsFlow,
        rentRollAndSummaryFlow,
        alertsFlow,
        analyticsFlow,
    ) { stream, controls, rentRollPair, alertsPair, analytics ->
        val (period, filter, query, prefs) = controls
        when (stream) {
            is LedgerStreamState.Loading -> RentLedgerUiState(
                isLoading = true,
                selectedPeriod = period,
                selectedFilter = filter,
                propertySearchQuery = query,
                analytics = analytics,
                preferences = prefs,
            )
            is LedgerStreamState.Error -> RentLedgerUiState(
                isLoading = false,
                errorMessage = stream.message,
                selectedPeriod = period,
                selectedFilter = filter,
                propertySearchQuery = query,
                analytics = analytics,
                preferences = prefs,
            )
            is LedgerStreamState.Ready -> {
                val (rentRollAll, summary) = rentRollPair
                val (overdueAlerts, expiringLeases) = alertsPair
                val filteredRoll = when (filter) {
                    RentRollFilter.ALL -> rentRollAll
                    RentRollFilter.OVERDUE -> rentRollAll.filter { it.status == RentStatus.OVERDUE }
                    RentRollFilter.UNPAID -> rentRollAll.filter {
                        it.status == RentStatus.OVERDUE ||
                            it.status == RentStatus.DUE_SOON ||
                            it.status == RentStatus.UPCOMING
                    }
                    RentRollFilter.PARTIAL -> rentRollAll.filter { it.status == RentStatus.PARTIAL }
                    RentRollFilter.PAID -> rentRollAll.filter { it.status == RentStatus.PAID }
                }
                val trimmedQuery = query.trim().lowercase()
                val filteredProps = if (trimmedQuery.isEmpty()) {
                    stream.snapshot.properties
                } else {
                    stream.snapshot.properties.filter { summaryItem ->
                        summaryItem.property.name.lowercase().contains(trimmedQuery) ||
                            summaryItem.property.address.lowercase().contains(trimmedQuery) ||
                            summaryItem.units.any {
                                it.unit.unitLabel.lowercase().contains(trimmedQuery) ||
                                    (it.activeLease?.tenantName?.lowercase()?.contains(trimmedQuery) == true)
                            }
                    }
                }

                RentLedgerUiState(
                    isLoading = false,
                    errorMessage = null,
                    selectedPeriod = period,
                    selectedFilter = filter,
                    propertySearchQuery = query,
                    properties = stream.snapshot.properties,
                    filteredProperties = filteredProps,
                    rentRollAll = rentRollAll,
                    rentRollFiltered = filteredRoll,
                    monthlySummary = summary,
                    overdueAlerts = overdueAlerts,
                    expiringLeaseAlerts = expiringLeases,
                    analytics = analytics,
                    preferences = prefs,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = RentLedgerUiState(isLoading = true),
    )

    private data class ViewControls(
        val period: YearMonthKey,
        val filter: RentRollFilter,
        val query: String,
        val prefs: AppPreferences,
    )

    fun retrySync() {
        retryTrigger.value += 1
    }

    fun selectPreviousMonth() {
        selectedPeriod.value = selectedPeriod.value.previous()
    }

    fun selectNextMonth() {
        selectedPeriod.value = selectedPeriod.value.next()
    }

    fun selectPeriod(period: YearMonthKey) {
        selectedPeriod.value = period
    }

    fun selectFilter(filter: RentRollFilter) {
        selectedFilter.value = filter
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectAnalyticsRange(range: AnalyticsRange) {
        analyticsRange.value = range
    }

    fun selectAnalyticsProperty(propertyId: String?) {
        analyticsPropertyId.value = propertyId
    }

    fun saveProperty(
        existing: PropertyEntity?,
        name: String,
        address: String,
        propertyType: PropertyType,
        notes: String,
    ) {
        viewModelScope.launch {
            repository.saveProperty(
                id = existing?.id,
                name = name,
                address = address,
                propertyType = propertyType,
                notes = notes,
            ).onSuccess {
                _events.emit(LedgerUiEvent.ShowMessage("Property saved"))
            }.onFailure { err ->
                _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to save property"))
            }
        }
    }

    fun deleteProperty(propertyId: String) {
        viewModelScope.launch {
            repository.deleteProperty(propertyId)
                .onSuccess {
                    _events.emit(LedgerUiEvent.ShowMessage("Property deleted"))
                }
                .onFailure { err ->
                    _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to delete property"))
                }
        }
    }

    fun saveUnit(
        existing: UnitEntity?,
        propertyId: String,
        unitLabel: String,
        monthlyRentCents: Long,
        dueDayOfMonth: Int,
        securityDepositCents: Long,
        notes: String,
    ) {
        viewModelScope.launch {
            repository.saveUnit(
                id = existing?.id,
                propertyId = propertyId,
                unitLabel = unitLabel,
                monthlyRentCents = monthlyRentCents,
                dueDayOfMonth = dueDayOfMonth,
                securityDepositCents = securityDepositCents,
                notes = notes,
            ).onSuccess {
                _events.emit(LedgerUiEvent.ShowMessage("Unit saved"))
            }.onFailure { err ->
                _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to save unit"))
            }
        }
    }

    fun deleteUnit(unitId: String) {
        viewModelScope.launch {
            repository.deleteUnit(unitId)
                .onSuccess {
                    _events.emit(LedgerUiEvent.ShowMessage("Unit deleted"))
                }
                .onFailure { err ->
                    _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to delete unit"))
                }
        }
    }

    fun saveTenantLease(
        existing: TenantLeaseEntity?,
        propertyId: String,
        unitId: String,
        tenantName: String,
        phone: String,
        email: String,
        leaseStartEpochDay: Long,
        leaseEndEpochDay: Long,
        notes: String,
    ) {
        viewModelScope.launch {
            repository.saveActiveLease(
                existingLeaseId = existing?.id,
                propertyId = propertyId,
                unitId = unitId,
                tenantName = tenantName,
                phone = phone,
                email = email,
                leaseStartEpochDay = leaseStartEpochDay,
                leaseEndEpochDay = leaseEndEpochDay,
                notes = notes,
            ).onSuccess {
                _events.emit(LedgerUiEvent.ShowMessage("Tenant lease saved"))
            }.onFailure { err ->
                _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to save lease"))
            }
        }
    }

    fun vacateUnit(unitId: String) {
        viewModelScope.launch {
            repository.vacateUnit(unitId)
                .onSuccess {
                    _events.emit(LedgerUiEvent.ShowMessage("Unit marked vacant"))
                }
                .onFailure { err ->
                    _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to vacate unit"))
                }
        }
    }

    fun renewLease(
        leaseId: String,
        unitId: String,
        leaseStartEpochDay: Long,
        newEndEpochDay: Long,
        newMonthlyRentCents: Long?,
    ) {
        viewModelScope.launch {
            repository.renewLease(
                leaseId = leaseId,
                unitId = unitId,
                leaseStartEpochDay = leaseStartEpochDay,
                newEndEpochDay = newEndEpochDay,
                newMonthlyRentCents = newMonthlyRentCents,
            ).onSuccess {
                _events.emit(LedgerUiEvent.ShowMessage("Lease renewed"))
            }.onFailure { err ->
                _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to renew lease"))
            }
        }
    }

    fun recordPayment(
        entry: RentRollEntry,
        amountPaidCents: Long,
        paidDateEpochDay: Long,
        paymentMethod: PaymentMethod,
        note: String,
    ) {
        viewModelScope.launch {
            repository.recordPayment(
                leaseId = entry.lease.id,
                unitId = entry.unit.id,
                propertyId = entry.property.id,
                period = entry.billingPeriod,
                amountPaidCents = amountPaidCents,
                paidDateEpochDay = paidDateEpochDay,
                paymentMethod = paymentMethod,
                note = note,
            ).onSuccess { saved ->
                _events.emit(
                    LedgerUiEvent.PaymentRecorded(
                        receiptNumber = saved.receiptNumber,
                        leaseId = entry.lease.id,
                        billingPeriod = entry.billingPeriod,
                    )
                )
            }.onFailure { err ->
                _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to record payment"))
            }
        }
    }

    fun deletePayment(payment: RentPaymentEntity) {
        viewModelScope.launch {
            repository.deletePayment(payment.id)
                .onSuccess {
                    _events.emit(LedgerUiEvent.ShowMessage("Payment entry removed"))
                }
                .onFailure { err ->
                    _events.emit(LedgerUiEvent.ShowMessage(err.localizedMessage ?: "Failed to remove payment"))
                }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setUseDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setUseDynamicColor(enabled) }
    }

    fun setCurrency(currency: CurrencyConfig) {
        viewModelScope.launch {
            preferencesRepository.setCurrency(currency)
            _events.emit(LedgerUiEvent.ShowMessage("Currency set to ${currency.code} (${currency.symbol})"))
        }
    }

    fun setDefaultPaymentMethod(method: PaymentMethod) {
        viewModelScope.launch { preferencesRepository.setDefaultPaymentMethod(method) }
    }

    fun setDueSoonWindowDays(days: Int) {
        viewModelScope.launch { preferencesRepository.setDueSoonWindowDays(days) }
    }

    fun setLeaseExpiryWindowDays(days: Int) {
        viewModelScope.launch { preferencesRepository.setLeaseExpiryWindowDays(days) }
    }

    fun setDefaultExportFormat(format: ExportFormat) {
        viewModelScope.launch { preferencesRepository.setDefaultExportFormat(format) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotificationsEnabled(enabled) }
    }

    fun setNotifyOverdueRent(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotifyOverdueRent(enabled) }
    }

    fun setNotifyExpiringLeases(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setNotifyExpiringLeases(enabled) }
    }

    fun setReminderHour(hour: Int) {
        viewModelScope.launch { preferencesRepository.setReminderHour(hour) }
    }

    fun resetSettingsToDefaults() {
        viewModelScope.launch {
            preferencesRepository.resetDefaults()
            _events.emit(LedgerUiEvent.ShowMessage("Settings restored to defaults"))
        }
    }

    companion object {
        fun factory(
            userId: String,
            repository: RentLedgerDataSource,
            preferencesRepository: AppPreferencesRepository,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RentLedgerViewModel(userId, repository, preferencesRepository) as T
                }
            }
    }
}
