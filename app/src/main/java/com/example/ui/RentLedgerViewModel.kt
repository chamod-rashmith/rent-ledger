package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LedgerSnapshot
import com.example.data.PropertyEntity
import com.example.data.RentLedgerRepository
import com.example.data.RentPaymentEntity
import com.example.data.TenantLeaseEntity
import com.example.data.UnitEntity
import com.example.domain.ExpiringLeaseAlert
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
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LedgerUiEvent {
    data class ShowMessage(val message: String) : LedgerUiEvent
    data class PaymentRecorded(
        val receiptNumber: String,
        val leaseId: Long,
        val billingPeriod: YearMonthKey,
    ) : LedgerUiEvent
}

data class RentLedgerUiState(
    val isLoading: Boolean = true,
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
) {
    val totalAlertCount: Int get() = overdueAlerts.size + expiringLeaseAlerts.size

    fun propertyById(propertyId: Long): PropertySummary? =
        properties.firstOrNull { it.property.id == propertyId }

    fun findRentRollEntry(leaseId: Long, period: YearMonthKey): RentRollEntry? {
        if (period == selectedPeriod) {
            rentRollAll.firstOrNull { it.lease.id == leaseId }?.let { return it }
        }
        return overdueAlerts.firstOrNull {
            it.entry.lease.id == leaseId && it.entry.billingPeriod == period
        }?.entry
    }
}

class RentLedgerViewModel(
    private val repository: RentLedgerRepository,
) : ViewModel() {

    private val selectedPeriod = MutableStateFlow(YearMonthKey.current())
    private val selectedFilter = MutableStateFlow(RentRollFilter.ALL)
    private val searchQuery = MutableStateFlow("")

    private val _events = MutableSharedFlow<LedgerUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<LedgerUiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<RentLedgerUiState> = combine(
        repository.ledgerSnapshot,
        selectedPeriod,
        selectedFilter,
        searchQuery,
    ) { snapshot: LedgerSnapshot, period: YearMonthKey, filter: RentRollFilter, query: String ->
        val today = LedgerDate.today()
        val rentRollAll = RentLedgerRepository.computeRentRoll(snapshot, period, today)
        val filteredRoll = when (filter) {
            RentRollFilter.ALL -> rentRollAll
            RentRollFilter.OVERDUE -> rentRollAll.filter { it.status == RentStatus.OVERDUE }
            RentRollFilter.UNPAID -> rentRollAll.filter {
                it.status == RentStatus.OVERDUE || it.status == RentStatus.DUE_SOON || it.status == RentStatus.UPCOMING
            }
            RentRollFilter.PARTIAL -> rentRollAll.filter { it.status == RentStatus.PARTIAL }
            RentRollFilter.PAID -> rentRollAll.filter { it.status == RentStatus.PAID }
        }
        val trimmedQuery = query.trim().lowercase()
        val filteredProps = if (trimmedQuery.isEmpty()) {
            snapshot.properties
        } else {
            snapshot.properties.filter { summary ->
                summary.property.name.lowercase().contains(trimmedQuery) ||
                    summary.property.address.lowercase().contains(trimmedQuery) ||
                    summary.units.any {
                        it.unit.unitLabel.lowercase().contains(trimmedQuery) ||
                            (it.activeLease?.tenantName?.lowercase()?.contains(trimmedQuery) == true)
                    }
            }
        }
        val summary = RentLedgerRepository.computeSummary(snapshot, rentRollAll, period)
        val overdueAlerts = RentLedgerRepository.computeOverdueAndDueSoonAlerts(snapshot, today)
        val expiringLeases = RentLedgerRepository.computeExpiringLeaseAlerts(snapshot, today)

        RentLedgerUiState(
            isLoading = false,
            selectedPeriod = period,
            selectedFilter = filter,
            propertySearchQuery = query,
            properties = snapshot.properties,
            filteredProperties = filteredProps,
            rentRollAll = rentRollAll,
            rentRollFiltered = filteredRoll,
            monthlySummary = summary,
            overdueAlerts = overdueAlerts,
            expiringLeaseAlerts = expiringLeases,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RentLedgerUiState(isLoading = true),
    )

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
            )
            _events.emit(LedgerUiEvent.ShowMessage("Property saved"))
        }
    }

    fun deleteProperty(propertyId: Long) {
        viewModelScope.launch {
            repository.deleteProperty(propertyId)
            _events.emit(LedgerUiEvent.ShowMessage("Property deleted"))
        }
    }

    fun saveUnit(
        existing: UnitEntity?,
        propertyId: Long,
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
            )
            _events.emit(LedgerUiEvent.ShowMessage("Unit saved"))
        }
    }

    fun deleteUnit(unitId: Long) {
        viewModelScope.launch {
            repository.deleteUnit(unitId)
            _events.emit(LedgerUiEvent.ShowMessage("Unit deleted"))
        }
    }

    fun saveTenantLease(
        existing: TenantLeaseEntity?,
        unitId: Long,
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
                unitId = unitId,
                tenantName = tenantName,
                phone = phone,
                email = email,
                leaseStartEpochDay = leaseStartEpochDay,
                leaseEndEpochDay = leaseEndEpochDay,
                notes = notes,
            )
            _events.emit(LedgerUiEvent.ShowMessage("Tenant lease saved"))
        }
    }

    fun vacateUnit(unitId: Long) {
        viewModelScope.launch {
            repository.vacateUnit(unitId)
            _events.emit(LedgerUiEvent.ShowMessage("Unit marked vacant"))
        }
    }

    fun renewLease(
        leaseId: Long,
        unitId: Long,
        newEndEpochDay: Long,
        newMonthlyRentCents: Long?,
    ) {
        viewModelScope.launch {
            repository.renewLease(
                leaseId = leaseId,
                unitId = unitId,
                newEndEpochDay = newEndEpochDay,
                newMonthlyRentCents = newMonthlyRentCents,
            )
            _events.emit(LedgerUiEvent.ShowMessage("Lease renewed"))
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
            val saved = repository.recordPayment(
                leaseId = entry.lease.id,
                unitId = entry.unit.id,
                propertyId = entry.property.id,
                period = entry.billingPeriod,
                amountPaidCents = amountPaidCents,
                paidDateEpochDay = paidDateEpochDay,
                paymentMethod = paymentMethod,
                note = note,
            )
            _events.emit(
                LedgerUiEvent.PaymentRecorded(
                    receiptNumber = saved.receiptNumber,
                    leaseId = entry.lease.id,
                    billingPeriod = entry.billingPeriod,
                )
            )
        }
    }

    fun deletePayment(payment: RentPaymentEntity) {
        viewModelScope.launch {
            repository.deletePayment(payment.id)
            _events.emit(LedgerUiEvent.ShowMessage("Payment entry removed"))
        }
    }

    companion object {
        fun factory(repository: RentLedgerRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return RentLedgerViewModel(repository) as T
                }
            }
    }
}
