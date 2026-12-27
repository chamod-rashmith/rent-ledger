package com.example.domain

import com.example.data.PropertyEntity
import com.example.data.RentPaymentEntity
import com.example.data.TenantLeaseEntity
import com.example.data.UnitEntity

enum class PropertyType(val label: String) {
    APARTMENT("Apartment"),
    HOUSE("House"),
    DUPLEX("Duplex"),
    STUDIO("Studio"),
    COMMERCIAL("Commercial");

    companion object {
        fun fromStored(value: String): PropertyType =
            entries.firstOrNull { it.name == value } ?: APARTMENT
    }
}

enum class PaymentMethod(val label: String) {
    BANK_TRANSFER("Bank Transfer"),
    CASH("Cash"),
    CHECK("Check"),
    CARD("Card"),
    MOBILE_PAY("Mobile Pay");

    companion object {
        fun fromStored(value: String): PaymentMethod =
            entries.firstOrNull { it.name == value } ?: BANK_TRANSFER
    }
}

enum class RentStatus {
    PAID,
    PARTIAL,
    OVERDUE,
    DUE_SOON,
    UPCOMING,
}

enum class RentRollFilter {
    ALL,
    OVERDUE,
    UNPAID,
    PARTIAL,
    PAID,
}

data class UnitWithLease(
    val unit: UnitEntity,
    val activeLease: TenantLeaseEntity?,
) {
    val isOccupied: Boolean get() = activeLease != null
}

data class PropertySummary(
    val property: PropertyEntity,
    val units: List<UnitWithLease>,
) {
    val totalUnits: Int get() = units.size
    val occupiedUnits: Int get() = units.count { it.isOccupied }
    val vacantUnits: Int get() = totalUnits - occupiedUnits
    val expectedMonthlyRentCents: Long
        get() = units.filter { it.isOccupied }.sumOf { it.unit.monthlyRentCents }
    val potentialMonthlyRentCents: Long
        get() = units.sumOf { it.unit.monthlyRentCents }
}

data class RentRollEntry(
    val property: PropertyEntity,
    val unit: UnitEntity,
    val lease: TenantLeaseEntity,
    val billingPeriod: YearMonthKey,
    val dueDate: LedgerDate,
    val expectedCents: Long,
    val paidCents: Long,
    val payments: List<RentPaymentEntity>,
    val status: RentStatus,
    val daysOverdue: Int,
    val daysUntilDue: Int,
) {
    val remainingCents: Long get() = (expectedCents - paidCents).coerceAtLeast(0L)
    val latestPayment: RentPaymentEntity?
        get() = payments.maxWithOrNull(
            compareBy<RentPaymentEntity> { it.paidDateEpochDay }
                .thenBy { it.createdAt?.seconds ?: 0L }
                .thenBy { it.createdAt?.nanoseconds ?: 0 }
        )
}

data class OverdueRentAlert(
    val entry: RentRollEntry,
    val isOverdue: Boolean,
)

data class ExpiringLeaseAlert(
    val property: PropertyEntity,
    val unit: UnitEntity,
    val lease: TenantLeaseEntity,
    val leaseEndDate: LedgerDate,
    val daysRemaining: Int, // negative means already expired
) {
    val isUrgent: Boolean get() = daysRemaining <= 30
    val isExpired: Boolean get() = daysRemaining < 0
}

data class MonthlyCollectionSummary(
    val period: YearMonthKey,
    val expectedCents: Long,
    val collectedCents: Long,
    val totalProperties: Int,
    val totalUnits: Int,
    val occupiedUnits: Int,
    val paidUnits: Int,
    val partialUnits: Int,
    val unpaidUnits: Int,
    val overdueUnits: Int,
) {
    val remainingCents: Long get() = (expectedCents - collectedCents).coerceAtLeast(0L)
    val collectionProgress: Float
        get() = if (expectedCents <= 0L) 0f else (collectedCents.toFloat() / expectedCents.toFloat()).coerceIn(0f, 1f)
}

object ReceiptTextFormatter {
    fun buildShareText(entry: RentRollEntry, selectedPayment: RentPaymentEntity): String {
        val statusText = if (entry.remainingCents == 0L) "PAID IN FULL" else "PARTIAL PAYMENT"
        val paidDate = LedgerDate.fromEpochDay(selectedPayment.paidDateEpochDay).formatShort()
        val method = PaymentMethod.fromStored(selectedPayment.paymentMethod).label
        val noteLine = if (selectedPayment.note.isNotBlank()) {
            "\nReference: ${selectedPayment.note}"
        } else {
            ""
        }
        return buildString {
            appendLine("RENT PAYMENT RECEIPT")
            appendLine("────────────────────────")
            appendLine("Receipt No: ${selectedPayment.receiptNumber}")
            appendLine("Status: $statusText")
            appendLine("Billing Period: ${entry.billingPeriod.formatFull()}")
            appendLine("Payment Date: $paidDate")
            appendLine()
            appendLine("Property: ${entry.property.name}")
            if (entry.property.address.isNotBlank()) {
                appendLine("Address: ${entry.property.address}")
            }
            appendLine("Unit: ${entry.unit.unitLabel}")
            appendLine("Tenant: ${entry.lease.tenantName}")
            appendLine()
            appendLine("Monthly Rent: ${CurrencyFormat.formatCentsExact(entry.expectedCents)}")
            appendLine("This Payment: ${CurrencyFormat.formatCentsExact(selectedPayment.amountPaidCents)}")
            appendLine("Total Paid (${entry.billingPeriod.formatShort()}): ${CurrencyFormat.formatCentsExact(entry.paidCents)}")
            appendLine("Balance Remaining: ${CurrencyFormat.formatCentsExact(entry.remainingCents)}")
            append("Payment Method: $method")
            append(noteLine)
            appendLine()
            appendLine("────────────────────────")
            append("Issued via RentLedger")
        }
    }
}
