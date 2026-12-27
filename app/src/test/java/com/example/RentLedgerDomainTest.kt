package com.example

import com.example.data.LedgerSnapshot
import com.example.data.PropertyEntity
import com.example.data.RentLedgerRepository
import com.example.data.RentPaymentEntity
import com.example.data.TenantLeaseEntity
import com.example.data.UnitEntity
import com.example.domain.CurrencyFormat
import com.example.domain.LedgerDate
import com.example.domain.PaymentMethod
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.RentStatus
import com.example.domain.UnitWithLease
import com.example.domain.YearMonthKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RentLedgerDomainTest {

    @Test
    fun ledgerDate_epochDayAndUtcMillisRoundTrip() {
        val dates = listOf(
            LedgerDate(2024, 2, 29),
            LedgerDate(2026, 12, 26),
            LedgerDate(2027, 1, 1),
            LedgerDate(2025, 3, 1),
        )
        for (date in dates) {
            assertEquals(date, LedgerDate.fromEpochDay(date.toEpochDay()))
            assertEquals(date, LedgerDate.fromUtcMillis(date.toUtcMillis()))
        }
        assertEquals(LedgerDate(2025, 2, 28), LedgerDate(2024, 2, 29).plusMonths(12))
        assertEquals(31L, LedgerDate.daysBetween(LedgerDate(2026, 12, 1), LedgerDate(2027, 1, 1)))
    }

    @Test
    fun currencyFormat_parseValidAndInvalidInputs() {
        assertEquals(150000L, CurrencyFormat.parseToCents("1500"))
        assertEquals(150050L, CurrencyFormat.parseToCents("1,500.50"))
        assertEquals(0L, CurrencyFormat.parseToCents("0"))
        assertNull(CurrencyFormat.parseToCents(""))
        assertNull(CurrencyFormat.parseToCents("-50"))
        assertNull(CurrencyFormat.parseToCents("abc"))
    }

    @Test
    fun rentRollAndAlerts_classifyOverduePartialPaidAndExpiringLease() {
        val today = LedgerDate(2026, 12, 15)
        val period = YearMonthKey(2026, 12)
        val property = PropertyEntity(
            id = "prop_1",
            userId = "user_1",
            name = "Maple Court",
            address = "120 Maple Ave",
            propertyType = PropertyType.APARTMENT.name,
        )
        val unitOverdue = UnitEntity(
            id = "unit_10",
            userId = "user_1",
            propertyId = "prop_1",
            unitLabel = "Apt 1A",
            monthlyRentCents = 120000L,
            dueDayOfMonth = 5,
        )
        val unitPartial = UnitEntity(
            id = "unit_11",
            userId = "user_1",
            propertyId = "prop_1",
            unitLabel = "Apt 2B",
            monthlyRentCents = 150000L,
            dueDayOfMonth = 20,
        )
        val unitPaid = UnitEntity(
            id = "unit_12",
            userId = "user_1",
            propertyId = "prop_1",
            unitLabel = "Apt 3C",
            monthlyRentCents = 100000L,
            dueDayOfMonth = 1,
        )

        val leaseOverdue = TenantLeaseEntity(
            id = "lease_100",
            userId = "user_1",
            propertyId = "prop_1",
            unitId = "unit_10",
            tenantName = "Alex Rivera",
            leaseStartEpochDay = LedgerDate(2026, 1, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 1, 10).toEpochDay(), // 26 days remaining -> urgent alert
            active = true,
        )
        val leasePartial = TenantLeaseEntity(
            id = "lease_101",
            userId = "user_1",
            propertyId = "prop_1",
            unitId = "unit_11",
            tenantName = "Sam Patel",
            leaseStartEpochDay = LedgerDate(2026, 6, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 5, 31).toEpochDay(),
            active = true,
        )
        val leasePaid = TenantLeaseEntity(
            id = "lease_102",
            userId = "user_1",
            propertyId = "prop_1",
            unitId = "unit_12",
            tenantName = "Jordan Kim",
            leaseStartEpochDay = LedgerDate(2026, 3, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 2, 28).toEpochDay(),
            active = true,
        )

        val payments = listOf(
            RentPaymentEntity(
                id = "pay_1",
                userId = "user_1",
                propertyId = "prop_1",
                unitId = "unit_11",
                leaseId = "lease_101",
                billingYear = 2026,
                billingMonth = 12,
                amountPaidCents = 75000L,
                paidDateEpochDay = LedgerDate(2026, 12, 10).toEpochDay(),
                paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                receiptNumber = "RL-202612-0001",
            ),
            RentPaymentEntity(
                id = "pay_2",
                userId = "user_1",
                propertyId = "prop_1",
                unitId = "unit_12",
                leaseId = "lease_102",
                billingYear = 2026,
                billingMonth = 12,
                amountPaidCents = 100000L,
                paidDateEpochDay = LedgerDate(2026, 12, 1).toEpochDay(),
                paymentMethod = PaymentMethod.CASH.name,
                receiptNumber = "RL-202612-0002",
            ),
        )

        val snapshot = LedgerSnapshot(
            properties = listOf(
                PropertySummary(
                    property = property,
                    units = listOf(
                        UnitWithLease(unitOverdue, leaseOverdue),
                        UnitWithLease(unitPartial, leasePartial),
                        UnitWithLease(unitPaid, leasePaid),
                    ),
                )
            ),
            allPayments = payments,
        )

        val roll = RentLedgerRepository.computeRentRoll(snapshot, period, today)
        val byLease = roll.associateBy { it.lease.id }

        assertEquals(RentStatus.OVERDUE, byLease["lease_100"]?.status)
        assertEquals(10, byLease["lease_100"]?.daysOverdue)
        assertEquals(RentStatus.PARTIAL, byLease["lease_101"]?.status)
        assertEquals(75000L, byLease["lease_101"]?.remainingCents)
        assertEquals(RentStatus.PAID, byLease["lease_102"]?.status)
        assertEquals(0L, byLease["lease_102"]?.remainingCents)

        val expiringAlerts = RentLedgerRepository.computeExpiringLeaseAlerts(snapshot, today)
        assertEquals(1, expiringAlerts.size)
        assertEquals("lease_100", expiringAlerts.first().lease.id)
        assertTrue(expiringAlerts.first().isUrgent)
        assertEquals(26, expiringAlerts.first().daysRemaining)
    }
}
