package com.example

import androidx.compose.ui.unit.dp
import com.example.data.LedgerSnapshot
import com.example.data.LegalLinks
import com.example.data.PropertyEntity
import com.example.data.RentLedgerRepository
import com.example.data.RentPaymentEntity
import com.example.data.TenantLeaseEntity
import com.example.data.ThemeMode
import com.example.data.UnitEntity
import com.example.domain.AnalyticsRange
import com.example.domain.CurrencyConfig
import com.example.domain.CurrencyFormat
import com.example.domain.ExportFormat
import com.example.domain.ExportReportType
import com.example.domain.LedgerDate
import com.example.domain.LedgerReportFormatter
import com.example.domain.PaymentMethod
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.RentStatus
import com.example.domain.UnitWithLease
import com.example.domain.YearMonthKey
import com.example.ui.adaptive.AdaptiveLayoutInfo
import com.example.ui.adaptive.AdaptiveNavType
import com.example.ui.adaptive.HeightSizeClass
import com.example.ui.adaptive.WidthSizeClass
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM Unit Test Suite for RentLedger's domain logic, date/currency math,
 * billing classification, analytics calculations, export formatting, and adaptive breakpoints.
 *
 * Runs directly on the host JVM without Robolectric or an emulator for instant feedback.
 */
class RentLedgerDomainTest {

    @After
    fun restoreDefaultCurrency() {
        CurrencyFormat.activeCurrency = CurrencyConfig.USD
    }

    /**
     * **What is tested:** [LedgerDate] epoch-day/UTC-millis round-trips, leap-year handling,
     * day-clamping on shorter months, and day-delta calculations.
     *
     * **How it is tested:** Converts leap-year and boundary dates (Feb 29, Jan 1, Dec 26)
     * through `toEpochDay()`/`fromEpochDay()` and `toUtcMillis()`/`fromUtcMillis()`, advances
     * Feb 29, 2024 by 12 months, clamps day 31 into February (leap & non-leap) and April,
     * and computes `daysBetween`.
     *
     * **Expected result:** All round-trips return identical dates; Feb 29 + 12 months clamps
     * cleanly to Feb 28, 2025; `clampedDate` never produces invalid calendar dates; and
     * `daysBetween(2026-12-01, 2027-01-01)` equals exactly 31 days.
     */
    @Test
    fun ledgerDate_epochDayUtcMillisAndClampingBehavior() {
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
        assertEquals(LedgerDate(2024, 2, 29), LedgerDate.clampedDate(2024, 2, 31))
        assertEquals(LedgerDate(2025, 2, 28), LedgerDate.clampedDate(2025, 2, 31))
        assertEquals(LedgerDate(2026, 4, 30), LedgerDate.clampedDate(2026, 4, 31))
        assertEquals(31L, LedgerDate.daysBetween(LedgerDate(2026, 12, 1), LedgerDate(2027, 1, 1)))
        assertEquals(YearMonthKey(2025, 12), YearMonthKey(2026, 1).previous())
        assertEquals(YearMonthKey(2027, 1), YearMonthKey(2026, 12).next())
        assertEquals(YearMonthKey(2025, 12), YearMonthKey(2026, 12).minusMonths(12))
    }

    /**
     * **What is tested:** [CurrencyFormat.parseToCents] and [CurrencyFormat.centsToInputString]
     * input sanitization and edge-case rejection.
     *
     * **How it is tested:** Supplies whole amounts, comma-grouped decimals, zero, blank strings,
     * negative numbers, and non-numeric text into `parseToCents`, plus zero, whole, and fractional
     * cents into `centsToInputString`.
     *
     * **Expected result:** Valid non-negative amounts convert accurately to integer cents;
     * invalid/negative/empty strings return `null`; and `centsToInputString` formats whole
     * amounts without trailing `.00` while preserving fractional cents.
     */
    @Test
    fun currencyFormat_parseValidAndInvalidInputs() {
        assertEquals(150000L, CurrencyFormat.parseToCents("1500"))
        assertEquals(150050L, CurrencyFormat.parseToCents("1,500.50"))
        assertEquals(0L, CurrencyFormat.parseToCents("0"))
        assertNull(CurrencyFormat.parseToCents(""))
        assertNull(CurrencyFormat.parseToCents("   "))
        assertNull(CurrencyFormat.parseToCents("-50"))
        assertNull(CurrencyFormat.parseToCents("abc"))

        assertEquals("", CurrencyFormat.centsToInputString(0L))
        assertEquals("1500", CurrencyFormat.centsToInputString(150000L))
        assertEquals("1500.50", CurrencyFormat.centsToInputString(150050L))
    }

    /**
     * **What is tested:** Built-in (`USD`, `LKR`) and custom user-defined [CurrencyConfig]
     * formatting (`formatCents`, `formatCentsExact`, `formatCentsCompact`), negative sign placement,
     * storage restoration (`fromStored`), and currency-prefixed parsing.
     *
     * **How it is tested:** Formats exact, whole, negative, and compact values under `LKR`, `USD`,
     * and a custom `MYR` ("RM ") config, parses prefixed user strings back to cents, and tests
     * `CurrencyConfig.fromStored` for both built-in lookup and custom reconstruction.
     *
     * **Expected result:** Prefixes honor `spaceAfterSymbol` (`Rs. 75,000`, `RM 1,500.50`, `-$500`),
     * `parseToCents` strips currency codes/symbols cleanly, and `fromStored` falls back to `USD`
     * when stored metadata is blank.
     */
    @Test
    fun currencyConfig_supportsBuiltInLkrCustomAndFallbacks() {
        assertEquals("Rs. 75,000", CurrencyFormat.formatCents(7500000L, Locale.US, CurrencyConfig.LKR))
        assertEquals("Rs. 75,000.00", CurrencyFormat.formatCentsExact(7500000L, Locale.US, CurrencyConfig.LKR))
        assertEquals("Rs. 75k", CurrencyFormat.formatCentsCompact(7500000L, Locale.US, CurrencyConfig.LKR))
        assertEquals("-$500", CurrencyFormat.formatCents(-50000L, Locale.US, CurrencyConfig.USD))
        assertEquals(7500050L, CurrencyFormat.parseToCents("Rs. 75,000.50", CurrencyConfig.LKR))

        val myr = CurrencyConfig.custom(code = "myr", symbol = "RM", spaceAfterSymbol = true)
        assertEquals("MYR", myr.code)
        assertEquals("RM", myr.symbol)
        assertTrue(myr.isCustom)
        assertEquals("RM 1,500.50", CurrencyFormat.formatCentsExact(150050L, Locale.US, myr))
        assertEquals("RM 2.5k", CurrencyFormat.formatCentsCompact(250000L, Locale.US, myr))
        assertEquals(150050L, CurrencyFormat.parseToCents("RM 1,500.50", myr))

        assertEquals(CurrencyConfig.LKR, CurrencyConfig.fromStored("LKR", "Rs.", true, isCustom = false))
        val restoredCustom = CurrencyConfig.fromStored("CHF", "Fr.", true, isCustom = true)
        assertTrue(restoredCustom.isCustom)
        assertEquals("CHF", restoredCustom.code)
        assertEquals("Fr. ", restoredCustom.prefix)
        assertEquals(CurrencyConfig.USD, CurrencyConfig.fromStored(null, null, null, isCustom = false))
    }

    /**
     * **What is tested:** Compact currency notation ([CurrencyFormat.formatCentsCompact]) across
     * sub-thousand, thousand (`k`), and million (`M`) magnitudes.
     *
     * **How it is tested:** Passes 0, $850, $2,500, $12,000, and $1,500,000 (in cents) using
     * `Locale.US` and `CurrencyConfig.USD`.
     *
     * **Expected result:** Produces `"$0"`, `"$850"`, `"$2.5k"`, `"$12k"`, and `"$1.5M"` without
     * unnecessary trailing `.0` decimals.
     */
    @Test
    fun compactCurrencyFormat_formatsThousandsAndMillionsCleanly() {
        assertEquals("$0", CurrencyFormat.formatCentsCompact(0L, Locale.US, CurrencyConfig.USD))
        assertEquals("$850", CurrencyFormat.formatCentsCompact(85000L, Locale.US, CurrencyConfig.USD))
        assertEquals("$2.5k", CurrencyFormat.formatCentsCompact(250000L, Locale.US, CurrencyConfig.USD))
        assertEquals("$12k", CurrencyFormat.formatCentsCompact(1200000L, Locale.US, CurrencyConfig.USD))
        assertEquals("$1.5M", CurrencyFormat.formatCentsCompact(150000000L, Locale.US, CurrencyConfig.USD))
    }

    /**
     * **What is tested:** [RentLedgerRepository.computeRentRoll], [RentLedgerRepository.computeSummary],
     * and [RentLedgerRepository.computeExpiringLeaseAlerts] status classification and priority sorting.
     *
     * **How it is tested:** Creates a 4-unit property on Dec 15, 2026 containing an overdue unpaid unit
     * (due day 5), a partially paid future-due unit (due day 20, paid $750/$1,500), a paid unit
     * (due day 1), and a lease starting next month (Jan 1, 2027, which must be excluded from Dec 2026).
     *
     * **Expected result:**
     * - Overdue unit is classified `OVERDUE` with `daysOverdue == 10` and sorts first.
     * - Partially paid unit is classified `PARTIAL` with `remainingCents == 75000L`.
     * - Paid unit is classified `PAID` with `remainingCents == 0L` and sorts last.
     * - Future-starting lease is excluded from December's rent roll.
     * - Summary totals match expected/collected/paid/partial/overdue counts.
     * - Only the lease ending in 26 days triggers an urgent expiring lease alert.
     */
    @Test
    fun rentRollAndAlerts_classifyOverduePartialPaidFutureExclusionAndExpiringLease() {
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
        val unitFuture = UnitEntity(
            id = "unit_13",
            userId = "user_1",
            propertyId = "prop_1",
            unitLabel = "Apt 4D",
            monthlyRentCents = 140000L,
            dueDayOfMonth = 1,
        )

        val leaseOverdue = TenantLeaseEntity(
            id = "lease_100",
            userId = "user_1",
            propertyId = "prop_1",
            unitId = "unit_10",
            tenantName = "Alex Rivera",
            leaseStartEpochDay = LedgerDate(2026, 1, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 1, 10).toEpochDay(),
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
        val leaseFuture = TenantLeaseEntity(
            id = "lease_103",
            userId = "user_1",
            propertyId = "prop_1",
            unitId = "unit_13",
            tenantName = "Future Tenant",
            leaseStartEpochDay = LedgerDate(2027, 1, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 12, 31).toEpochDay(),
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
                        UnitWithLease(unitFuture, leaseFuture),
                    ),
                )
            ),
            allPayments = payments,
        )

        val roll = RentLedgerRepository.computeRentRoll(snapshot, period, today)
        assertEquals(3, roll.size)
        assertEquals("lease_100", roll.first().lease.id) // OVERDUE sorted first
        assertEquals("lease_102", roll.last().lease.id) // PAID sorted last

        val byLease = roll.associateBy { it.lease.id }
        assertEquals(RentStatus.OVERDUE, byLease["lease_100"]?.status)
        assertEquals(10, byLease["lease_100"]?.daysOverdue)
        assertEquals(RentStatus.PARTIAL, byLease["lease_101"]?.status)
        assertEquals(75000L, byLease["lease_101"]?.remainingCents)
        assertEquals(RentStatus.PAID, byLease["lease_102"]?.status)
        assertEquals(0L, byLease["lease_102"]?.remainingCents)
        assertNull(byLease["lease_103"])

        val summary = RentLedgerRepository.computeSummary(snapshot, roll, period)
        assertEquals(370000L, summary.expectedCents)
        assertEquals(175000L, summary.collectedCents)
        assertEquals(1, summary.paidUnits)
        assertEquals(1, summary.partialUnits)
        assertEquals(1, summary.overdueUnits)
        assertEquals(2, summary.unpaidUnits)

        val expiringAlerts = RentLedgerRepository.computeExpiringLeaseAlerts(snapshot, today)
        assertEquals(1, expiringAlerts.size)
        assertEquals("lease_100", expiringAlerts.first().lease.id)
        assertTrue(expiringAlerts.first().isUrgent)
        assertEquals(26, expiringAlerts.first().daysRemaining)
    }

    /**
     * **What is tested:** [RentLedgerRepository.computeOverdueAndDueSoonAlerts] spanning both
     * the previous billing month (carry-over arrears) and current month (overdue + due-soon).
     *
     * **How it is tested:** Sets up one unpaid unit whose lease began 2 months prior, anchored
     * on Dec 10, 2026 with due day 12 (due in 2 days -> `DUE_SOON` for Dec, `OVERDUE` for Nov).
     *
     * **Expected result:** Returns 2 alerts with November's overdue balance sorted strictly ahead
     * of December's due-soon notice (`alerts[0].isOverdue == true`, `alerts[1].isOverdue == false`).
     */
    @Test
    fun overdueAlerts_includesPreviousMonthArrearsSortedBeforeCurrentDueSoon() {
        val today = LedgerDate(2026, 12, 10)
        val property = PropertyEntity(id = "p1", userId = "u1", name = "Palm Villa")
        val unit = UnitEntity(
            id = "un1",
            userId = "u1",
            propertyId = "p1",
            unitLabel = "1A",
            monthlyRentCents = 100000L,
            dueDayOfMonth = 12,
        )
        val lease = TenantLeaseEntity(
            id = "l1",
            userId = "u1",
            propertyId = "p1",
            unitId = "un1",
            tenantName = "Kamal Silva",
            leaseStartEpochDay = LedgerDate(2026, 10, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 9, 30).toEpochDay(),
            active = true,
        )
        val snapshot = LedgerSnapshot(
            properties = listOf(PropertySummary(property, listOf(UnitWithLease(unit, lease)))),
            allPayments = emptyList(),
        )

        val alerts = RentLedgerRepository.computeOverdueAndDueSoonAlerts(snapshot, today, dueSoonWindowDays = 5)
        assertEquals(2, alerts.size)
        assertTrue(alerts[0].isOverdue)
        assertEquals(YearMonthKey(2026, 11), alerts[0].entry.billingPeriod)
        assertFalse(alerts[1].isOverdue)
        assertEquals(YearMonthKey(2026, 12), alerts[1].entry.billingPeriod)
    }

    /**
     * **What is tested:** [RentLedgerRepository.computeFinancialAnalytics] across a 6-month window,
     * including historical occupancy from archived leases, month-over-month collection delta,
     * payment-method breakdown, property scoping, and unknown-property filter fallback.
     *
     * **How it is tested:** Constructs two properties with active and archived leases plus
     * Nov/Dec payments, computes portfolio-wide analytics, property-scoped analytics, and
     * analytics with a non-existent `propertyIdFilter`.
     *
     * **Expected result:**
     * - Produces 6 chronological monthly points from Jul 2026 to Dec 2026.
     * - July reflects historical occupancy (2 of 3 units) from the archived lease.
     * - December shows 100% collection ($3,000/$3,000) and +50% MoM delta over November ($2,000).
     * - Filtering by `prop_a` isolates strictly `prop_a`'s units and $4,000 collected.
     * - Filtering by an unknown ID gracefully falls back to portfolio-wide (`selectedPropertyId == null`).
     */
    @Test
    fun financialAnalytics_computesCollectionTrendsOccupancyAndPropertyFilter() {
        val anchor = YearMonthKey(2026, 12)
        val propA = PropertyEntity(
            id = "prop_a",
            userId = "user_1",
            name = "Cedar Lofts",
            propertyType = PropertyType.APARTMENT.name,
        )
        val propB = PropertyEntity(
            id = "prop_b",
            userId = "user_1",
            name = "Oak Duplex",
            propertyType = PropertyType.DUPLEX.name,
        )
        val unitA1 = UnitEntity(
            id = "unit_a1",
            userId = "user_1",
            propertyId = "prop_a",
            unitLabel = "101",
            monthlyRentCents = 200000L,
            dueDayOfMonth = 1,
        )
        val unitA2 = UnitEntity(
            id = "unit_a2",
            userId = "user_1",
            propertyId = "prop_a",
            unitLabel = "102",
            monthlyRentCents = 150000L,
            dueDayOfMonth = 1,
        )
        val unitB1 = UnitEntity(
            id = "unit_b1",
            userId = "user_1",
            propertyId = "prop_b",
            unitLabel = "North",
            monthlyRentCents = 100000L,
            dueDayOfMonth = 5,
        )

        val activeLeaseA1 = TenantLeaseEntity(
            id = "lease_a1",
            userId = "user_1",
            propertyId = "prop_a",
            unitId = "unit_a1",
            tenantName = "Maya Lin",
            leaseStartEpochDay = LedgerDate(2026, 7, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 6, 30).toEpochDay(),
            active = true,
        )
        val archivedLeaseA2 = TenantLeaseEntity(
            id = "lease_a2_old",
            userId = "user_1",
            propertyId = "prop_a",
            unitId = "unit_a2",
            tenantName = "Liam Ortiz",
            leaseStartEpochDay = LedgerDate(2026, 7, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2026, 9, 30).toEpochDay(),
            active = false,
        )
        val activeLeaseB1 = TenantLeaseEntity(
            id = "lease_b1",
            userId = "user_1",
            propertyId = "prop_b",
            unitId = "unit_b1",
            tenantName = "Nora Cho",
            leaseStartEpochDay = LedgerDate(2026, 10, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 9, 30).toEpochDay(),
            active = true,
        )

        val payments = listOf(
            RentPaymentEntity(
                id = "p_nov_a1",
                userId = "user_1",
                propertyId = "prop_a",
                unitId = "unit_a1",
                leaseId = "lease_a1",
                billingYear = 2026,
                billingMonth = 11,
                amountPaidCents = 200000L,
                paidDateEpochDay = LedgerDate(2026, 11, 2).toEpochDay(),
                paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                receiptNumber = "RL-202611-0001",
            ),
            RentPaymentEntity(
                id = "p_dec_a1",
                userId = "user_1",
                propertyId = "prop_a",
                unitId = "unit_a1",
                leaseId = "lease_a1",
                billingYear = 2026,
                billingMonth = 12,
                amountPaidCents = 200000L,
                paidDateEpochDay = LedgerDate(2026, 12, 1).toEpochDay(),
                paymentMethod = PaymentMethod.BANK_TRANSFER.name,
                receiptNumber = "RL-202612-0001",
            ),
            RentPaymentEntity(
                id = "p_dec_b1",
                userId = "user_1",
                propertyId = "prop_b",
                unitId = "unit_b1",
                leaseId = "lease_b1",
                billingYear = 2026,
                billingMonth = 12,
                amountPaidCents = 100000L,
                paidDateEpochDay = LedgerDate(2026, 12, 4).toEpochDay(),
                paymentMethod = PaymentMethod.CASH.name,
                receiptNumber = "RL-202612-0002",
            ),
        )

        val snapshot = LedgerSnapshot(
            properties = listOf(
                PropertySummary(
                    property = propA,
                    units = listOf(
                        UnitWithLease(unitA1, activeLeaseA1),
                        UnitWithLease(unitA2, null),
                    ),
                ),
                PropertySummary(
                    property = propB,
                    units = listOf(
                        UnitWithLease(unitB1, activeLeaseB1),
                    ),
                ),
            ),
            allPayments = payments,
            allLeases = listOf(activeLeaseA1, archivedLeaseA2, activeLeaseB1),
        )

        val summary = RentLedgerRepository.computeFinancialAnalytics(
            snapshot = snapshot,
            anchorPeriod = anchor,
            range = AnalyticsRange.SIX_MONTHS,
        )

        assertEquals(6, summary.monthlyPoints.size)
        assertEquals(YearMonthKey(2026, 7), summary.monthlyPoints.first().period)
        assertEquals(YearMonthKey(2026, 12), summary.monthlyPoints.last().period)

        val july = summary.monthlyPoints.first()
        assertEquals(2, july.occupiedUnits)
        assertEquals(3, july.totalUnits)
        assertEquals(350000L, july.expectedCents)

        val dec = summary.monthlyPoints.last()
        assertEquals(2, dec.occupiedUnits)
        assertEquals(300000L, dec.expectedCents)
        assertEquals(300000L, dec.collectedCents)
        assertEquals(0L, dec.outstandingCents)

        assertEquals(50, summary.collectionDeltaPercent)
        assertEquals(2, summary.paymentMethodBreakdowns.size)
        assertEquals(PaymentMethod.BANK_TRANSFER, summary.paymentMethodBreakdowns.first().method)

        val propAOnly = RentLedgerRepository.computeFinancialAnalytics(
            snapshot = snapshot,
            anchorPeriod = anchor,
            range = AnalyticsRange.SIX_MONTHS,
            propertyIdFilter = "prop_a",
        )
        assertEquals("prop_a", propAOnly.selectedPropertyId)
        assertEquals(2, propAOnly.totalUnits)
        assertEquals(1, propAOnly.currentOccupiedUnits)
        assertEquals(400000L, propAOnly.totalCollectedCents)
        assertEquals(1, propAOnly.propertyBreakdowns.size)

        val unknownFilterFallback = RentLedgerRepository.computeFinancialAnalytics(
            snapshot = snapshot,
            anchorPeriod = anchor,
            range = AnalyticsRange.TWELVE_MONTHS,
            propertyIdFilter = "non_existent_prop",
        )
        assertNull(unknownFilterFallback.selectedPropertyId)
        assertEquals(12, unknownFilterFallback.monthlyPoints.size)
        assertEquals(3, unknownFilterFallback.totalUnits)
    }

    /**
     * **What is tested:** [LedgerReportFormatter.generate] for Monthly Ledger (`.txt` & `.csv`)
     * and Financial Analytics (`.txt` & `.csv`), including RFC-4180 CSV escaping of commas and
     * embedded quotes, plus reactive currency formatting when `CurrencyFormat.activeCurrency` changes.
     *
     * **How it is tested:** Generates all four report combinations for a property named
     * `Harbor View, "North"`, first under `USD` and then under `LKR`.
     *
     * **Expected result:**
     * - File names follow `RentLedger_Monthly_YYYY-MM.{txt|csv}` and `RentLedger_Analytics_6M_YYYY-MM.{txt|csv}`.
     * - Summaries include period, tenant, receipt number, and active currency formatting (`$1,800.00` / `Rs. 1,800.00`).
     * - CSV rows wrap fields containing commas/quotes properly as `"Harbor View, ""North"""`.
     */
    @Test
    fun ledgerReportFormatter_generatesFormattedSummariesEscapedCsvAndActiveCurrency() {
        val period = YearMonthKey(2026, 12)
        val today = LedgerDate(2026, 12, 26)
        val property = PropertyEntity(
            id = "prop_export",
            userId = "user_1",
            name = "Harbor View, \"North\"",
            address = "55 Bay St",
            propertyType = PropertyType.APARTMENT.name,
        )
        val unit = UnitEntity(
            id = "unit_export",
            userId = "user_1",
            propertyId = "prop_export",
            unitLabel = "Suite 4A",
            monthlyRentCents = 180000L,
            dueDayOfMonth = 1,
        )
        val lease = TenantLeaseEntity(
            id = "lease_export",
            userId = "user_1",
            propertyId = "prop_export",
            unitId = "unit_export",
            tenantName = "Elena Vance",
            leaseStartEpochDay = LedgerDate(2026, 7, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 6, 30).toEpochDay(),
            active = true,
        )
        val payment = RentPaymentEntity(
            id = "pay_export",
            userId = "user_1",
            propertyId = "prop_export",
            unitId = "unit_export",
            leaseId = "lease_export",
            billingYear = 2026,
            billingMonth = 12,
            amountPaidCents = 180000L,
            paidDateEpochDay = LedgerDate(2026, 12, 2).toEpochDay(),
            paymentMethod = PaymentMethod.BANK_TRANSFER.name,
            receiptNumber = "RL-202612-0001",
        )
        val snapshot = LedgerSnapshot(
            properties = listOf(PropertySummary(property, listOf(UnitWithLease(unit, lease)))),
            allPayments = listOf(payment),
            allLeases = listOf(lease),
        )
        val roll = RentLedgerRepository.computeRentRoll(snapshot, period, today)
        val monthlySummary = RentLedgerRepository.computeSummary(snapshot, roll, period)
        val analytics = RentLedgerRepository.computeFinancialAnalytics(
            snapshot = snapshot,
            anchorPeriod = period,
            range = AnalyticsRange.SIX_MONTHS,
        )

        CurrencyFormat.activeCurrency = CurrencyConfig.USD
        val monthlyTxt = LedgerReportFormatter.generate(
            reportType = ExportReportType.MONTHLY_LEDGER,
            format = ExportFormat.FORMATTED_SUMMARY,
            period = period,
            monthlySummary = monthlySummary,
            rentRoll = roll,
            analytics = analytics,
            landlordName = "Alex Morgan",
            generatedOn = today,
            locale = Locale.US,
        )
        assertEquals("RentLedger_Monthly_2026-12.txt", monthlyTxt.fileName)
        assertTrue(monthlyTxt.content.contains("RENTLEDGER — MONTHLY COLLECTION LEDGER"))
        assertTrue(monthlyTxt.content.contains("December 2026"))
        assertTrue(monthlyTxt.content.contains("Elena Vance"))
        assertTrue(monthlyTxt.content.contains("RL-202612-0001"))
        assertTrue(monthlyTxt.content.contains("$1,800.00"))

        val monthlyCsv = LedgerReportFormatter.generate(
            reportType = ExportReportType.MONTHLY_LEDGER,
            format = ExportFormat.CSV_SPREADSHEET,
            period = period,
            monthlySummary = monthlySummary,
            rentRoll = roll,
            analytics = analytics,
            generatedOn = today,
            locale = Locale.US,
        )
        assertEquals("RentLedger_Monthly_2026-12.csv", monthlyCsv.fileName)
        assertTrue(monthlyCsv.content.contains("\"Harbor View, \"\"North\"\"\""))
        assertTrue(monthlyCsv.content.contains("1800.00"))

        val analyticsTxt = LedgerReportFormatter.generate(
            reportType = ExportReportType.FINANCIAL_ANALYTICS,
            format = ExportFormat.FORMATTED_SUMMARY,
            period = period,
            monthlySummary = monthlySummary,
            rentRoll = roll,
            analytics = analytics,
            generatedOn = today,
            locale = Locale.US,
        )
        assertEquals("RentLedger_Analytics_6M_2026-12.txt", analyticsTxt.fileName)
        assertTrue(analyticsTxt.content.contains("FINANCIAL ANALYTICS REPORT"))
        assertTrue(analyticsTxt.content.contains("MONTHLY COLLECTION & OCCUPANCY TRENDS"))
        assertTrue(analyticsTxt.content.contains("Bank Transfer"))

        // Switch active currency to LKR and confirm report picks it up automatically
        CurrencyFormat.activeCurrency = CurrencyConfig.LKR
        val lkrMonthlyTxt = LedgerReportFormatter.generate(
            reportType = ExportReportType.MONTHLY_LEDGER,
            format = ExportFormat.FORMATTED_SUMMARY,
            period = period,
            monthlySummary = monthlySummary,
            rentRoll = roll,
            analytics = analytics,
            generatedOn = today,
            locale = Locale.US,
        )
        assertTrue(lkrMonthlyTxt.content.contains("Rs. 1,800.00"))
    }

    /**
     * **What is tested:** [AdaptiveLayoutInfo.fromDimensions] Material 3 window-size breakpoints
     * and navigation/canonical-layout selection across all Android form factors.
     *
     * **How it is tested:** Evaluates 5 canonical viewport sizes: portrait phone (`412x892`),
     * landscape phone (`892x412`), portrait tablet/unfolded foldable (`700x960`), landscape tablet
     * (`1024x768`), and desktop/ChromeOS window (`1360x900`).
     *
     * **Expected result:**
     * - Portrait phone uses `BOTTOM_BAR` with single-pane layouts.
     * - Landscape phone uses `RAIL` and suppresses two-pane List-Detail due to `COMPACT` height.
     * - Medium tablet uses `RAIL` without List-Detail.
     * - Expanded tablet uses `RAIL` + List-Detail + Two-Column Bento.
     * - Large desktop uses `PERMANENT_DRAWER` + List-Detail + Two-Column Bento.
     */
    @Test
    fun adaptiveLayoutInfo_resolvesBreakpointsNavAndListDetailAcrossFormFactors() {
        val compactPhone = AdaptiveLayoutInfo.fromDimensions(widthDp = 412.dp, heightDp = 892.dp)
        assertEquals(WidthSizeClass.COMPACT, compactPhone.widthClass)
        assertEquals(HeightSizeClass.MEDIUM, compactPhone.heightClass)
        assertEquals(AdaptiveNavType.BOTTOM_BAR, compactPhone.navType)
        assertFalse(compactPhone.supportsListDetail)
        assertFalse(compactPhone.supportsTwoColumnBento)

        val landscapePhone = AdaptiveLayoutInfo.fromDimensions(widthDp = 892.dp, heightDp = 412.dp)
        assertEquals(WidthSizeClass.EXPANDED, landscapePhone.widthClass)
        assertEquals(HeightSizeClass.COMPACT, landscapePhone.heightClass)
        assertEquals(AdaptiveNavType.RAIL, landscapePhone.navType)
        assertFalse(landscapePhone.supportsListDetail)
        assertTrue(landscapePhone.supportsTwoColumnBento)

        val mediumTablet = AdaptiveLayoutInfo.fromDimensions(widthDp = 700.dp, heightDp = 960.dp)
        assertEquals(WidthSizeClass.MEDIUM, mediumTablet.widthClass)
        assertEquals(HeightSizeClass.EXPANDED, mediumTablet.heightClass)
        assertEquals(AdaptiveNavType.RAIL, mediumTablet.navType)
        assertFalse(mediumTablet.supportsListDetail)

        val expandedTablet = AdaptiveLayoutInfo.fromDimensions(widthDp = 1024.dp, heightDp = 768.dp)
        assertEquals(WidthSizeClass.EXPANDED, expandedTablet.widthClass)
        assertEquals(HeightSizeClass.MEDIUM, expandedTablet.heightClass)
        assertEquals(AdaptiveNavType.RAIL, expandedTablet.navType)
        assertTrue(expandedTablet.supportsListDetail)
        assertTrue(expandedTablet.supportsTwoColumnBento)

        val desktopWindow = AdaptiveLayoutInfo.fromDimensions(widthDp = 1360.dp, heightDp = 900.dp)
        assertEquals(WidthSizeClass.LARGE, desktopWindow.widthClass)
        assertEquals(HeightSizeClass.EXPANDED, desktopWindow.heightClass)
        assertEquals(AdaptiveNavType.PERMANENT_DRAWER, desktopWindow.navType)
        assertTrue(desktopWindow.supportsListDetail)
        assertTrue(desktopWindow.supportsTwoColumnBento)
    }

    /**
     * **What is tested:** [LegalLinks.isConfiguredHttpUrl], enum `fromStored` safe fallbacks
     * ([ThemeMode], [PaymentMethod], [PropertyType]), and customizable `dueSoonWindowDays` /
     * `leaseExpiryWindowDays` thresholds in [RentLedgerRepository].
     *
     * **How it is tested:** Validates blank, scheme-less, `http://`, and `https://` URLs;
     * calls `fromStored` with unknown values; and evaluates a single lease due in 6 days and
     * expiring in 72 days under tight (`3d` / `60d`) vs wide (`7d` / `90d`) settings.
     *
     * **Expected result:** Only valid `http://`/`https://` URLs return `true`; unknown enum
     * strings safely fall back to defaults; and alert classifications flip accurately at the
     * configured day-window thresholds.
     */
    @Test
    fun legalLinksEnumsAndCustomAlertWindows_behaveAccurately() {
        assertFalse(LegalLinks.isConfiguredHttpUrl(""))
        assertFalse(LegalLinks.isConfiguredHttpUrl("   "))
        assertFalse(LegalLinks.isConfiguredHttpUrl("rentledger.app/privacy"))
        assertTrue(LegalLinks.isConfiguredHttpUrl("https://rentledger.app/privacy"))
        assertTrue(LegalLinks.isConfiguredHttpUrl("http://example.com/terms"))

        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStored("UNKNOWN"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStored("DARK"))
        assertEquals(PaymentMethod.BANK_TRANSFER, PaymentMethod.fromStored("UNKNOWN"))
        assertEquals(PropertyType.APARTMENT, PropertyType.fromStored("UNKNOWN"))

        val today = LedgerDate(2026, 12, 10)
        val period = YearMonthKey(2026, 12)
        val property = PropertyEntity(id = "p1", userId = "u1", name = "Palm Villa")
        val unit = UnitEntity(
            id = "un1",
            userId = "u1",
            propertyId = "p1",
            unitLabel = "1A",
            monthlyRentCents = 8500000L,
            dueDayOfMonth = 16, // 6 days from Dec 10
        )
        val lease = TenantLeaseEntity(
            id = "l1",
            userId = "u1",
            propertyId = "p1",
            unitId = "un1",
            tenantName = "Nimal Perera",
            leaseStartEpochDay = LedgerDate(2026, 1, 1).toEpochDay(),
            leaseEndEpochDay = LedgerDate(2027, 2, 20).toEpochDay(), // 72 days from Dec 10
            active = true,
        )
        val snapshot = LedgerSnapshot(
            properties = listOf(PropertySummary(property, listOf(UnitWithLease(unit, lease)))),
            allPayments = emptyList(),
        )

        val roll3 = RentLedgerRepository.computeRentRoll(snapshot, period, today, dueSoonWindowDays = 3)
        val roll7 = RentLedgerRepository.computeRentRoll(snapshot, period, today, dueSoonWindowDays = 7)
        assertEquals(RentStatus.UPCOMING, roll3.first().status)
        assertEquals(RentStatus.DUE_SOON, roll7.first().status)

        assertTrue(RentLedgerRepository.computeExpiringLeaseAlerts(snapshot, today, leaseExpiryWindowDays = 60).isEmpty())
        val alerts90 = RentLedgerRepository.computeExpiringLeaseAlerts(snapshot, today, leaseExpiryWindowDays = 90)
        assertEquals(1, alerts90.size)
        assertEquals(72, alerts90.first().daysRemaining)
    }
}
