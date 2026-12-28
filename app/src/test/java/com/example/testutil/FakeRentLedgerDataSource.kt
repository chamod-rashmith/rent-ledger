package com.example.testutil

import com.example.data.LedgerSnapshot
import com.example.data.PropertyEntity
import com.example.data.RentLedgerDataSource
import com.example.data.RentPaymentEntity
import com.example.data.TenantLeaseEntity
import com.example.data.UnitEntity
import com.example.domain.PaymentMethod
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.UnitWithLease
import com.example.domain.YearMonthKey
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/**
 * Deterministic in-memory [RentLedgerDataSource] double used by ViewModel integration tests
 * and end-to-end Compose UI CUJ tests.
 *
 * Mirrors [com.example.data.RentLedgerRepository] semantics — including cascading deletes,
 * archiving superseded active leases, sequential receipt numbering (`RL-YYYYMM-NNNN`),
 * reactive snapshot emissions, and optional fault injection for error/retry testing.
 */
class FakeRentLedgerDataSource(
    private val defaultUserId: String = "test_landlord_uid",
    initialProperties: List<PropertyEntity> = emptyList(),
    initialUnits: List<UnitEntity> = emptyList(),
    initialLeases: List<TenantLeaseEntity> = emptyList(),
    initialPayments: List<RentPaymentEntity> = emptyList(),
) : RentLedgerDataSource {

    private data class StoreState(
        val properties: List<PropertyEntity>,
        val units: List<UnitEntity>,
        val leases: List<TenantLeaseEntity>,
        val payments: List<RentPaymentEntity>,
    )

    private val state = MutableStateFlow(
        StoreState(
            properties = initialProperties,
            units = initialUnits,
            leases = initialLeases,
            payments = initialPayments,
        )
    )

    private var nextIdCounter = 1000

    /** When non-null, [observeLedgerSnapshot] immediately fails with this throwable. */
    var streamFailure: Throwable? = null

    /** When non-null, the next write method fails with this throwable (and clears it). */
    var nextWriteFailure: Throwable? = null

    /** Tracks how many times [observeLedgerSnapshot] was subscribed to (useful for retry tests). */
    var observeSubscriptionCount: Int = 0
        private set

    private fun nextId(prefix: String): String {
        nextIdCounter += 1
        return "${prefix}_$nextIdCounter"
    }

    private fun consumeWriteFailure(): Throwable? {
        val failure = nextWriteFailure
        nextWriteFailure = null
        return failure
    }

    override fun observeLedgerSnapshot(userId: String): Flow<LedgerSnapshot> = flow {
        observeSubscriptionCount += 1
        require(userId.isNotBlank()) { "Authenticated userId is required." }
        streamFailure?.let { throw it }
        emitAll(
            state.map { current ->
                val activeLeaseByUnit = current.leases
                    .filter { it.active }
                    .associateBy { it.unitId }
                val unitsByProp = current.units
                    .sortedBy { it.unitLabel.lowercase(Locale.US) }
                    .groupBy { it.propertyId }
                val summaries = current.properties
                    .sortedBy { it.name.lowercase(Locale.US) }
                    .map { prop ->
                        val propUnits = unitsByProp[prop.id].orEmpty().map { unit ->
                            UnitWithLease(unit = unit, activeLease = activeLeaseByUnit[unit.id])
                        }
                        PropertySummary(property = prop, units = propUnits)
                    }
                LedgerSnapshot(
                    properties = summaries,
                    allPayments = current.payments.sortedByDescending { it.paidDateEpochDay },
                    allLeases = current.leases,
                )
            }
        )
    }

    override suspend fun saveProperty(
        id: String?,
        name: String,
        address: String,
        propertyType: PropertyType,
        notes: String,
    ): Result<String> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Property name is required."))
        }
        val current = state.value
        val resolvedId = id?.takeIf { it.isNotBlank() } ?: nextId("prop")
        val updated = PropertyEntity(
            id = resolvedId,
            userId = defaultUserId,
            name = trimmedName,
            address = address.trim(),
            propertyType = propertyType.name,
            notes = notes.trim(),
        )
        val nextProps = current.properties.filterNot { it.id == resolvedId } + updated
        state.value = current.copy(properties = nextProps)
        return Result.success(resolvedId)
    }

    override suspend fun deleteProperty(propertyId: String): Result<Unit> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        val current = state.value
        state.value = current.copy(
            properties = current.properties.filterNot { it.id == propertyId },
            units = current.units.filterNot { it.propertyId == propertyId },
            leases = current.leases.filterNot { it.propertyId == propertyId },
            payments = current.payments.filterNot { it.propertyId == propertyId },
        )
        return Result.success(Unit)
    }

    override suspend fun saveUnit(
        id: String?,
        propertyId: String,
        unitLabel: String,
        monthlyRentCents: Long,
        dueDayOfMonth: Int,
        securityDepositCents: Long,
        notes: String,
    ): Result<String> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        val trimmedLabel = unitLabel.trim()
        if (trimmedLabel.isEmpty()) {
            return Result.failure(IllegalArgumentException("Unit label is required."))
        }
        val current = state.value
        val resolvedId = id?.takeIf { it.isNotBlank() } ?: nextId("unit")
        val updated = UnitEntity(
            id = resolvedId,
            userId = defaultUserId,
            propertyId = propertyId,
            unitLabel = trimmedLabel,
            monthlyRentCents = monthlyRentCents.coerceAtLeast(1L),
            dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31),
            securityDepositCents = securityDepositCents.coerceAtLeast(0L),
            notes = notes.trim(),
        )
        state.value = current.copy(
            units = current.units.filterNot { it.id == resolvedId } + updated,
        )
        return Result.success(resolvedId)
    }

    override suspend fun deleteUnit(unitId: String): Result<Unit> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        val current = state.value
        state.value = current.copy(
            units = current.units.filterNot { it.id == unitId },
            leases = current.leases.filterNot { it.unitId == unitId },
            payments = current.payments.filterNot { it.unitId == unitId },
        )
        return Result.success(Unit)
    }

    override suspend fun saveActiveLease(
        existingLeaseId: String?,
        propertyId: String,
        unitId: String,
        tenantName: String,
        phone: String,
        email: String,
        leaseStartEpochDay: Long,
        leaseEndEpochDay: Long,
        notes: String,
    ): Result<String> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        val trimmedName = tenantName.trim()
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Tenant name is required."))
        }
        if (leaseEndEpochDay <= leaseStartEpochDay) {
            return Result.failure(IllegalArgumentException("Lease end date must be after start date."))
        }
        val current = state.value
        val isCreate = existingLeaseId.isNullOrBlank()
        val resolvedId = if (isCreate) nextId("lease") else existingLeaseId
        val nextLeases = if (isCreate) {
            val archivedPrior = current.leases.map { lease ->
                if (lease.unitId == unitId && lease.active) lease.copy(active = false) else lease
            }
            archivedPrior + TenantLeaseEntity(
                id = resolvedId,
                userId = defaultUserId,
                propertyId = propertyId,
                unitId = unitId,
                tenantName = trimmedName,
                phone = phone.trim(),
                email = email.trim(),
                leaseStartEpochDay = leaseStartEpochDay,
                leaseEndEpochDay = leaseEndEpochDay,
                active = true,
                notes = notes.trim(),
            )
        } else {
            current.leases.map { lease ->
                if (lease.id == resolvedId) {
                    lease.copy(
                        tenantName = trimmedName,
                        phone = phone.trim(),
                        email = email.trim(),
                        leaseStartEpochDay = leaseStartEpochDay,
                        leaseEndEpochDay = leaseEndEpochDay,
                        notes = notes.trim(),
                    )
                } else {
                    lease
                }
            }
        }
        state.value = current.copy(leases = nextLeases)
        return Result.success(resolvedId)
    }

    override suspend fun vacateUnit(unitId: String): Result<Unit> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        val current = state.value
        state.value = current.copy(
            leases = current.leases.map { lease ->
                if (lease.unitId == unitId && lease.active) lease.copy(active = false) else lease
            },
        )
        return Result.success(Unit)
    }

    override suspend fun renewLease(
        leaseId: String,
        unitId: String,
        leaseStartEpochDay: Long,
        newEndEpochDay: Long,
        newMonthlyRentCents: Long?,
    ): Result<Unit> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        if (newEndEpochDay <= leaseStartEpochDay) {
            return Result.failure(IllegalArgumentException("New lease end date must be after start date."))
        }
        val current = state.value
        val nextLeases = current.leases.map { lease ->
            if (lease.id == leaseId) lease.copy(leaseEndEpochDay = newEndEpochDay) else lease
        }
        val nextUnits = if (newMonthlyRentCents != null && newMonthlyRentCents > 0L) {
            current.units.map { unit ->
                if (unit.id == unitId) unit.copy(monthlyRentCents = newMonthlyRentCents) else unit
            }
        } else {
            current.units
        }
        state.value = current.copy(leases = nextLeases, units = nextUnits)
        return Result.success(Unit)
    }

    override suspend fun recordPayment(
        leaseId: String,
        unitId: String,
        propertyId: String,
        period: YearMonthKey,
        amountPaidCents: Long,
        paidDateEpochDay: Long,
        paymentMethod: PaymentMethod,
        note: String,
    ): Result<RentPaymentEntity> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        val current = state.value
        val monthCount = current.payments.count {
            it.billingYear == period.year && it.billingMonth == period.month
        }
        val receipt = String.format(
            Locale.US,
            "RL-%04d%02d-%04d",
            period.year,
            period.month,
            monthCount + 1,
        )
        val saved = RentPaymentEntity(
            id = nextId("pay"),
            userId = defaultUserId,
            propertyId = propertyId,
            unitId = unitId,
            leaseId = leaseId,
            billingYear = period.year,
            billingMonth = period.month,
            amountPaidCents = amountPaidCents.coerceAtLeast(1L),
            paidDateEpochDay = paidDateEpochDay,
            paymentMethod = paymentMethod.name,
            receiptNumber = receipt,
            note = note.trim(),
        )
        state.value = current.copy(payments = current.payments + saved)
        return Result.success(saved)
    }

    override suspend fun deletePayment(paymentId: String): Result<Unit> {
        consumeWriteFailure()?.let { return Result.failure(it) }
        val current = state.value
        state.value = current.copy(
            payments = current.payments.filterNot { it.id == paymentId },
        )
        return Result.success(Unit)
    }
}
