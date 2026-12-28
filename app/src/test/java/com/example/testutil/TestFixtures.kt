package com.example.testutil

import com.example.data.AppPreferences
import com.example.data.LedgerSnapshot
import com.example.data.PropertyEntity
import com.example.data.RentLedgerRepository
import com.example.data.RentPaymentEntity
import com.example.data.TenantLeaseEntity
import com.example.data.UnitEntity
import com.example.domain.AnalyticsRange
import com.example.domain.LedgerDate
import com.example.domain.PaymentMethod
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.RentRollFilter
import com.example.domain.UnitWithLease
import com.example.domain.YearMonthKey
import com.example.ui.RentLedgerUiState

/**
 * Shared deterministic test data fixtures used across Unit, Integration, and Compose UI tests.
 *
 * Anchors dates relative to a supplied [today] so that tests remain date-independent and
 * reproducible regardless of when the test suite is executed.
 */
object TestFixtures {

    const val USER_ID = "landlord_test_001"

    data class SeedData(
        val properties: List<PropertyEntity>,
        val units: List<UnitEntity>,
        val leases: List<TenantLeaseEntity>,
        val payments: List<RentPaymentEntity>,
        val snapshot: LedgerSnapshot,
        val today: LedgerDate,
        val period: YearMonthKey,
    )

    /**
     * Builds a rich multi-property portfolio with:
     * - Property 1 ("Maple Court"):
     *   - Unit 1A (`unit_1a`, due day 1, unpaid -> OVERDUE or PAID depending on day; uses previous month
     *     overdue + current month unpaid so alert behavior is deterministic on any day of the month)
     *   - Unit 2B (`unit_2b`, partially paid in [period])
     *   - Unit 3C (`unit_3c`, fully paid in [period])
     * - Property 2 ("Harbor Duplex"):
     *   - Unit North (`unit_north`, vacant)
     *   - Unit South (`unit_south`, lease expiring in 20 days -> urgent ExpiringLeaseAlert)
     */
    fun buildSeedData(today: LedgerDate = LedgerDate.today()): SeedData {
        val period = today.yearMonth()
        val prevPeriod = period.previous()

        val propMaple = PropertyEntity(
            id = "prop_maple",
            userId = USER_ID,
            name = "Maple Court",
            address = "120 Maple Avenue",
            propertyType = PropertyType.APARTMENT.name,
            notes = "Corner brick building",
        )
        val propHarbor = PropertyEntity(
            id = "prop_harbor",
            userId = USER_ID,
            name = "Harbor Duplex",
            address = "44 Harbor Lane",
            propertyType = PropertyType.DUPLEX.name,
        )

        val dueDayInPast = (today.day - 2).coerceAtLeast(1)
        val dueDaySoon = (today.day + 4).coerceAtMost(period.lastDay().day)

        val unit1A = UnitEntity(
            id = "unit_1a",
            userId = USER_ID,
            propertyId = propMaple.id,
            unitLabel = "Apt 1A",
            monthlyRentCents = 120000L, // $1,200
            dueDayOfMonth = dueDayInPast,
            securityDepositCents = 120000L,
        )
        val unit2B = UnitEntity(
            id = "unit_2b",
            userId = USER_ID,
            propertyId = propMaple.id,
            unitLabel = "Apt 2B",
            monthlyRentCents = 150000L, // $1,500
            dueDayOfMonth = dueDaySoon,
            securityDepositCents = 150000L,
        )
        val unit3C = UnitEntity(
            id = "unit_3c",
            userId = USER_ID,
            propertyId = propMaple.id,
            unitLabel = "Apt 3C",
            monthlyRentCents = 100000L, // $1,000
            dueDayOfMonth = 1,
            securityDepositCents = 100000L,
        )
        val unitNorth = UnitEntity(
            id = "unit_north",
            userId = USER_ID,
            propertyId = propHarbor.id,
            unitLabel = "North Suite",
            monthlyRentCents = 180000L,
            dueDayOfMonth = 5,
        )
        val unitSouth = UnitEntity(
            id = "unit_south",
            userId = USER_ID,
            propertyId = propHarbor.id,
            unitLabel = "South Suite",
            monthlyRentCents = 160000L, // $1,600
            dueDayOfMonth = 1,
        )

        val leaseStart = today.plusMonths(-6).toEpochDay()
        val lease1A = TenantLeaseEntity(
            id = "lease_1a",
            userId = USER_ID,
            propertyId = propMaple.id,
            unitId = unit1A.id,
            tenantName = "Alex Rivera",
            phone = "+15551001001",
            email = "alex@example.com",
            leaseStartEpochDay = leaseStart,
            leaseEndEpochDay = today.toEpochDay() + 180L,
            active = true,
        )
        val lease2B = TenantLeaseEntity(
            id = "lease_2b",
            userId = USER_ID,
            propertyId = propMaple.id,
            unitId = unit2B.id,
            tenantName = "Sam Patel",
            phone = "+15551001002",
            email = "sam@example.com",
            leaseStartEpochDay = leaseStart,
            leaseEndEpochDay = today.toEpochDay() + 75L, // within 90d window, outside 60d window
            active = true,
        )
        val lease3C = TenantLeaseEntity(
            id = "lease_3c",
            userId = USER_ID,
            propertyId = propMaple.id,
            unitId = unit3C.id,
            tenantName = "Jordan Kim",
            phone = "+15551001003",
            email = "jordan@example.com",
            leaseStartEpochDay = leaseStart,
            leaseEndEpochDay = today.toEpochDay() + 240L,
            active = true,
        )
        val leaseSouth = TenantLeaseEntity(
            id = "lease_south",
            userId = USER_ID,
            propertyId = propHarbor.id,
            unitId = unitSouth.id,
            tenantName = "Nimal Perera",
            phone = "+94771234567",
            email = "nimal@example.com",
            leaseStartEpochDay = leaseStart,
            leaseEndEpochDay = today.toEpochDay() + 20L, // urgent expiring lease (<= 30d)
            active = true,
        )

        val pay2B = RentPaymentEntity(
            id = "pay_2b",
            userId = USER_ID,
            propertyId = propMaple.id,
            unitId = unit2B.id,
            leaseId = lease2B.id,
            billingYear = period.year,
            billingMonth = period.month,
            amountPaidCents = 75000L, // partial: $750 of $1,500
            paidDateEpochDay = period.firstDay().toEpochDay(),
            paymentMethod = PaymentMethod.BANK_TRANSFER.name,
            receiptNumber = "RL-${period.year}${String.format("%02d", period.month)}-0001",
            note = "First half",
        )
        val pay3C = RentPaymentEntity(
            id = "pay_3c",
            userId = USER_ID,
            propertyId = propMaple.id,
            unitId = unit3C.id,
            leaseId = lease3C.id,
            billingYear = period.year,
            billingMonth = period.month,
            amountPaidCents = 100000L, // full $1,000
            paidDateEpochDay = period.firstDay().toEpochDay(),
            paymentMethod = PaymentMethod.CASH.name,
            receiptNumber = "RL-${period.year}${String.format("%02d", period.month)}-0002",
        )
        val paySouthPrev = RentPaymentEntity(
            id = "pay_south_prev",
            userId = USER_ID,
            propertyId = propHarbor.id,
            unitId = unitSouth.id,
            leaseId = leaseSouth.id,
            billingYear = prevPeriod.year,
            billingMonth = prevPeriod.month,
            amountPaidCents = 160000L,
            paidDateEpochDay = prevPeriod.firstDay().toEpochDay(),
            paymentMethod = PaymentMethod.CARD.name,
            receiptNumber = "RL-${prevPeriod.year}${String.format("%02d", prevPeriod.month)}-0001",
        )

        val properties = listOf(propMaple, propHarbor)
        val units = listOf(unit1A, unit2B, unit3C, unitNorth, unitSouth)
        val leases = listOf(lease1A, lease2B, lease3C, leaseSouth)
        val payments = listOf(pay2B, pay3C, paySouthPrev)

        val snapshot = LedgerSnapshot(
            properties = listOf(
                PropertySummary(
                    property = propMaple,
                    units = listOf(
                        UnitWithLease(unit1A, lease1A),
                        UnitWithLease(unit2B, lease2B),
                        UnitWithLease(unit3C, lease3C),
                    ),
                ),
                PropertySummary(
                    property = propHarbor,
                    units = listOf(
                        UnitWithLease(unitNorth, null),
                        UnitWithLease(unitSouth, leaseSouth),
                    ),
                ),
            ),
            allPayments = payments,
            allLeases = leases,
        )

        return SeedData(
            properties = properties,
            units = units,
            leases = leases,
            payments = payments,
            snapshot = snapshot,
            today = today,
            period = period,
        )
    }

    fun buildFakeDataSource(today: LedgerDate = LedgerDate.today()): FakeRentLedgerDataSource {
        val seed = buildSeedData(today)
        return FakeRentLedgerDataSource(
            defaultUserId = USER_ID,
            initialProperties = seed.properties,
            initialUnits = seed.units,
            initialLeases = seed.leases,
            initialPayments = seed.payments,
        )
    }

    fun buildUiState(
        today: LedgerDate = LedgerDate(2026, 12, 15),
        preferences: AppPreferences = AppPreferences(),
        filter: RentRollFilter = RentRollFilter.ALL,
        searchQuery: String = "",
        analyticsRange: AnalyticsRange = AnalyticsRange.SIX_MONTHS,
        analyticsPropertyId: String? = null,
    ): RentLedgerUiState {
        val seed = buildSeedData(today)
        val roll = RentLedgerRepository.computeRentRoll(
            snapshot = seed.snapshot,
            period = seed.period,
            today = today,
            dueSoonWindowDays = preferences.dueSoonWindowDays,
        )
        val filteredProps = if (searchQuery.isBlank()) {
            seed.snapshot.properties
        } else {
            val q = searchQuery.trim().lowercase()
            seed.snapshot.properties.filter {
                it.property.name.lowercase().contains(q) ||
                    it.property.address.lowercase().contains(q)
            }
        }
        return RentLedgerUiState(
            isLoading = false,
            errorMessage = null,
            selectedPeriod = seed.period,
            selectedFilter = filter,
            propertySearchQuery = searchQuery,
            properties = seed.snapshot.properties,
            filteredProperties = filteredProps,
            rentRollAll = roll,
            rentRollFiltered = roll,
            monthlySummary = RentLedgerRepository.computeSummary(seed.snapshot, roll, seed.period),
            overdueAlerts = RentLedgerRepository.computeOverdueAndDueSoonAlerts(
                snapshot = seed.snapshot,
                today = today,
                dueSoonWindowDays = preferences.dueSoonWindowDays,
            ),
            expiringLeaseAlerts = RentLedgerRepository.computeExpiringLeaseAlerts(
                snapshot = seed.snapshot,
                today = today,
                leaseExpiryWindowDays = preferences.leaseExpiryWindowDays,
            ),
            analytics = RentLedgerRepository.computeFinancialAnalytics(
                snapshot = seed.snapshot,
                anchorPeriod = seed.period,
                range = analyticsRange,
                propertyIdFilter = analyticsPropertyId,
            ),
            preferences = preferences,
        )
    }
}
