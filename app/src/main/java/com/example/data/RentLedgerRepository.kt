package com.example.data

import androidx.room.withTransaction
import com.example.domain.ExpiringLeaseAlert
import com.example.domain.LedgerDate
import com.example.domain.MonthlyCollectionSummary
import com.example.domain.OverdueRentAlert
import com.example.domain.PaymentMethod
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.RentRollEntry
import com.example.domain.RentStatus
import com.example.domain.UnitWithLease
import com.example.domain.YearMonthKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Locale

data class LedgerSnapshot(
    val properties: List<PropertySummary>,
    val allPayments: List<RentPaymentEntity>,
)

class RentLedgerRepository(
    private val database: RentLedgerDatabase,
    private val dao: RentLedgerDao = database.rentLedgerDao(),
) {
    val ledgerSnapshot: Flow<LedgerSnapshot> = combine(
        dao.observeProperties(),
        dao.observeAllUnits(),
        dao.observeActiveLeases(),
        dao.observeAllPayments(),
    ) { properties, units, activeLeases, payments ->
        val leaseByUnitId = activeLeases.associateBy { it.unitId }
        val unitsByPropertyId = units.groupBy { it.propertyId }
        val summaries = properties.map { property ->
            val propUnits = unitsByPropertyId[property.id].orEmpty().map { unit ->
                UnitWithLease(unit = unit, activeLease = leaseByUnitId[unit.id])
            }
            PropertySummary(property = property, units = propUnits)
        }
        LedgerSnapshot(properties = summaries, allPayments = payments)
    }

    suspend fun saveProperty(
        id: Long?,
        name: String,
        address: String,
        propertyType: PropertyType,
        notes: String,
    ): Long {
        val trimmedName = name.trim()
        val trimmedAddress = address.trim()
        val trimmedNotes = notes.trim()
        return if (id == null || id == 0L) {
            dao.insertProperty(
                PropertyEntity(
                    name = trimmedName,
                    address = trimmedAddress,
                    propertyType = propertyType.name,
                    notes = trimmedNotes,
                )
            )
        } else {
            dao.updateProperty(
                PropertyEntity(
                    id = id,
                    name = trimmedName,
                    address = trimmedAddress,
                    propertyType = propertyType.name,
                    notes = trimmedNotes,
                )
            )
            id
        }
    }

    suspend fun deleteProperty(propertyId: Long) {
        dao.deletePropertyById(propertyId)
    }

    suspend fun saveUnit(
        id: Long?,
        propertyId: Long,
        unitLabel: String,
        monthlyRentCents: Long,
        dueDayOfMonth: Int,
        securityDepositCents: Long,
        notes: String,
    ): Long {
        val safeDueDay = dueDayOfMonth.coerceIn(1, 31)
        val trimmedLabel = unitLabel.trim()
        val trimmedNotes = notes.trim()
        return if (id == null || id == 0L) {
            dao.insertUnit(
                UnitEntity(
                    propertyId = propertyId,
                    unitLabel = trimmedLabel,
                    monthlyRentCents = monthlyRentCents,
                    dueDayOfMonth = safeDueDay,
                    securityDepositCents = securityDepositCents,
                    notes = trimmedNotes,
                )
            )
        } else {
            dao.updateUnit(
                UnitEntity(
                    id = id,
                    propertyId = propertyId,
                    unitLabel = trimmedLabel,
                    monthlyRentCents = monthlyRentCents,
                    dueDayOfMonth = safeDueDay,
                    securityDepositCents = securityDepositCents,
                    notes = trimmedNotes,
                )
            )
            id
        }
    }

    suspend fun deleteUnit(unitId: Long) {
        dao.deleteUnitById(unitId)
    }

    suspend fun saveActiveLease(
        existingLeaseId: Long?,
        unitId: Long,
        tenantName: String,
        phone: String,
        email: String,
        leaseStartEpochDay: Long,
        leaseEndEpochDay: Long,
        notes: String,
    ): Long = database.withTransaction {
        if (existingLeaseId == null || existingLeaseId == 0L) {
            dao.deactivateLeasesForUnit(unitId)
            dao.insertLease(
                TenantLeaseEntity(
                    unitId = unitId,
                    tenantName = tenantName.trim(),
                    phone = phone.trim(),
                    email = email.trim(),
                    leaseStartEpochDay = leaseStartEpochDay,
                    leaseEndEpochDay = leaseEndEpochDay,
                    isActive = true,
                    notes = notes.trim(),
                )
            )
        } else {
            dao.updateLease(
                TenantLeaseEntity(
                    id = existingLeaseId,
                    unitId = unitId,
                    tenantName = tenantName.trim(),
                    phone = phone.trim(),
                    email = email.trim(),
                    leaseStartEpochDay = leaseStartEpochDay,
                    leaseEndEpochDay = leaseEndEpochDay,
                    isActive = true,
                    notes = notes.trim(),
                )
            )
            existingLeaseId
        }
    }

    suspend fun vacateUnit(unitId: Long) {
        dao.deactivateLeasesForUnit(unitId)
    }

    suspend fun renewLease(
        leaseId: Long,
        unitId: Long,
        newEndEpochDay: Long,
        newMonthlyRentCents: Long?,
    ) = database.withTransaction {
        dao.updateLeaseEndDate(leaseId, newEndEpochDay)
        if (newMonthlyRentCents != null && newMonthlyRentCents > 0L) {
            dao.updateUnitRent(unitId, newMonthlyRentCents)
        }
    }

    suspend fun recordPayment(
        leaseId: Long,
        unitId: Long,
        propertyId: Long,
        period: YearMonthKey,
        amountPaidCents: Long,
        paidDateEpochDay: Long,
        paymentMethod: PaymentMethod,
        note: String,
    ): RentPaymentEntity = database.withTransaction {
        val count = dao.countPaymentsForPeriod(period.year, period.month)
        val seq = count + 1
        val receiptNumber = String.format(
            Locale.US,
            "RL-%04d%02d-%04d",
            period.year,
            period.month,
            seq,
        )
        val entity = RentPaymentEntity(
            leaseId = leaseId,
            unitId = unitId,
            propertyId = propertyId,
            billingYear = period.year,
            billingMonth = period.month,
            amountPaidCents = amountPaidCents,
            paidDateEpochDay = paidDateEpochDay,
            paymentMethod = paymentMethod.name,
            receiptNumber = receiptNumber,
            note = note.trim(),
        )
        val insertedId = dao.insertPayment(entity)
        entity.copy(id = insertedId)
    }

    suspend fun deletePayment(paymentId: Long) {
        dao.deletePaymentById(paymentId)
    }

    companion object {
        const val DUE_SOON_WINDOW_DAYS = 5
        const val LEASE_EXPIRY_WINDOW_DAYS = 60

        fun computeRentRoll(
            snapshot: LedgerSnapshot,
            period: YearMonthKey,
            today: LedgerDate = LedgerDate.today(),
        ): List<RentRollEntry> {
            val periodPaymentsByLease = snapshot.allPayments
                .filter { it.billingYear == period.year && it.billingMonth == period.month }
                .groupBy { it.leaseId }

            val entries = mutableListOf<RentRollEntry>()
            for (propSummary in snapshot.properties) {
                for (unitWithLease in propSummary.units) {
                    val lease = unitWithLease.activeLease ?: continue
                    val leaseStart = LedgerDate.fromEpochDay(lease.leaseStartEpochDay)
                    // Include active leases that have started on or before the end of the selected month
                    if (leaseStart > period.lastDay()) continue

                    val unit = unitWithLease.unit
                    val dueDate = LedgerDate.clampedDate(period.year, period.month, unit.dueDayOfMonth)
                    val payments = periodPaymentsByLease[lease.id].orEmpty()
                        .sortedByDescending { it.createdAt }
                    val paidCents = payments.sumOf { it.amountPaidCents }
                    val expectedCents = unit.monthlyRentCents
                    val daysDiff = LedgerDate.daysBetween(today, dueDate).toInt()
                    val daysOverdue = if (daysDiff < 0) -daysDiff else 0
                    val daysUntilDue = if (daysDiff >= 0) daysDiff else 0

                    val status = when {
                        paidCents >= expectedCents && expectedCents > 0L -> RentStatus.PAID
                        paidCents > 0L && daysDiff < 0 -> RentStatus.OVERDUE
                        paidCents > 0L -> RentStatus.PARTIAL
                        daysDiff < 0 -> RentStatus.OVERDUE
                        daysDiff <= DUE_SOON_WINDOW_DAYS -> RentStatus.DUE_SOON
                        else -> RentStatus.UPCOMING
                    }

                    entries.add(
                        RentRollEntry(
                            property = propSummary.property,
                            unit = unit,
                            lease = lease,
                            billingPeriod = period,
                            dueDate = dueDate,
                            expectedCents = expectedCents,
                            paidCents = paidCents,
                            payments = payments,
                            status = status,
                            daysOverdue = daysOverdue,
                            daysUntilDue = daysUntilDue,
                        )
                    )
                }
            }

            return entries.sortedWith(
                compareBy<RentRollEntry> {
                    when (it.status) {
                        RentStatus.OVERDUE -> 0
                        RentStatus.DUE_SOON -> 1
                        RentStatus.PARTIAL -> 2
                        RentStatus.UPCOMING -> 3
                        RentStatus.PAID -> 4
                    }
                }.thenBy { it.dueDate.toEpochDay() }
                    .thenBy { it.property.name.lowercase() }
                    .thenBy { it.unit.unitLabel.lowercase() }
            )
        }

        fun computeSummary(
            snapshot: LedgerSnapshot,
            rentRoll: List<RentRollEntry>,
            period: YearMonthKey,
        ): MonthlyCollectionSummary {
            val totalUnits = snapshot.properties.sumOf { it.totalUnits }
            val occupiedUnits = snapshot.properties.sumOf { it.occupiedUnits }
            val expectedCents = rentRoll.sumOf { it.expectedCents }
            val collectedCents = rentRoll.sumOf { it.paidCents }
            val paidUnits = rentRoll.count { it.status == RentStatus.PAID }
            val partialUnits = rentRoll.count { it.status == RentStatus.PARTIAL }
            val overdueUnits = rentRoll.count { it.status == RentStatus.OVERDUE }
            val unpaidUnits = rentRoll.count { it.status != RentStatus.PAID }
            return MonthlyCollectionSummary(
                period = period,
                expectedCents = expectedCents,
                collectedCents = collectedCents,
                totalProperties = snapshot.properties.size,
                totalUnits = totalUnits,
                occupiedUnits = occupiedUnits,
                paidUnits = paidUnits,
                partialUnits = partialUnits,
                unpaidUnits = unpaidUnits,
                overdueUnits = overdueUnits,
            )
        }

        fun computeOverdueAndDueSoonAlerts(
            snapshot: LedgerSnapshot,
            today: LedgerDate = LedgerDate.today(),
        ): List<OverdueRentAlert> {
            val currentPeriod = today.yearMonth()
            val prevPeriod = currentPeriod.previous()

            val currentAlerts = computeRentRoll(snapshot, currentPeriod, today)
                .filter { it.remainingCents > 0L && (it.status == RentStatus.OVERDUE || it.status == RentStatus.DUE_SOON) }
                .map { OverdueRentAlert(entry = it, isOverdue = it.status == RentStatus.OVERDUE) }

            val prevOverdueAlerts = computeRentRoll(snapshot, prevPeriod, today)
                .filter { it.remainingCents > 0L && it.status == RentStatus.OVERDUE }
                .map { OverdueRentAlert(entry = it, isOverdue = true) }

            return (prevOverdueAlerts + currentAlerts).sortedWith(
                compareByDescending<OverdueRentAlert> { it.isOverdue }
                    .thenByDescending { it.entry.daysOverdue }
                    .thenBy { it.entry.daysUntilDue }
            )
        }

        fun computeExpiringLeaseAlerts(
            snapshot: LedgerSnapshot,
            today: LedgerDate = LedgerDate.today(),
        ): List<ExpiringLeaseAlert> {
            val alerts = mutableListOf<ExpiringLeaseAlert>()
            for (propSummary in snapshot.properties) {
                for (unitWithLease in propSummary.units) {
                    val lease = unitWithLease.activeLease ?: continue
                    val endDate = LedgerDate.fromEpochDay(lease.leaseEndEpochDay)
                    val daysRemaining = LedgerDate.daysBetween(today, endDate).toInt()
                    if (daysRemaining <= LEASE_EXPIRY_WINDOW_DAYS) {
                        alerts.add(
                            ExpiringLeaseAlert(
                                property = propSummary.property,
                                unit = unitWithLease.unit,
                                lease = lease,
                                leaseEndDate = endDate,
                                daysRemaining = daysRemaining,
                            )
                        )
                    }
                }
            }
            return alerts.sortedBy { it.daysRemaining }
        }
    }
}
