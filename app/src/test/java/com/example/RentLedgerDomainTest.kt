package com.example

import com.example.data.LedgerSnapshot
import com.example.data.LegalLinks
import com.example.data.PropertyEntity
import com.example.data.RentLedgerRepository
import com.example.data.RentPaymentEntity
import com.example.data.TenantLeaseEntity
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
import androidx.compose.ui.unit.dp
import com.example.ui.adaptive.AdaptiveLayoutInfo
import com.example.ui.adaptive.AdaptiveNavType
import com.example.ui.adaptive.HeightSizeClass
import com.example.ui.adaptive.WidthSizeClass
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        // Archived lease that occupied unitA2 from Jul–Sep 2026, then vacated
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

        // July 2026: unitA1 + archived unitA2 occupied (2 of 3 units)
        val july = summary.monthlyPoints.first()
        assertEquals(2, july.occupiedUnits)
        assertEquals(3, july.totalUnits)
        assertEquals(350000L, july.expectedCents)

        // Dec 2026: unitA1 + unitB1 occupied (2 of 3 units), fully collected ($3,000)
        val dec = summary.monthlyPoints.last()
        assertEquals(2, dec.occupiedUnits)
        assertEquals(300000L, dec.expectedCents)
        assertEquals(300000L, dec.collectedCents)
        assertEquals(0L, dec.outstandingCents)

        // MoM collected delta: Nov $2,000 -> Dec $3,000 = +50%
        assertEquals(50, summary.collectionDeltaPercent)
        assertEquals(2, summary.paymentMethodBreakdowns.size)
        assertEquals(PaymentMethod.BANK_TRANSFER, summary.paymentMethodBreakdowns.first().method)

        // Property filter scopes strictly to prop_a
        val propAOnly = RentLedgerRepository.computeFinancialAnalytics(
            snapshot = snapshot,
            anchorPeriod = anchor,
            range = AnalyticsRange.SIX_MONTHS,
            propertyIdFilter = "prop_a",
        )
        assertEquals(2, propAOnly.totalUnits)
        assertEquals(1, propAOnly.currentOccupiedUnits)
        assertEquals(400000L, propAOnly.totalCollectedCents)
        assertEquals(1, propAOnly.propertyBreakdowns.size)
    }

    @Test
    fun compactCurrencyFormat_formatsThousandsAndMillionsCleanly() {
        assertEquals("$0", CurrencyFormat.formatCentsCompact(0L, Locale.US))
        assertEquals("$850", CurrencyFormat.formatCentsCompact(85000L, Locale.US))
        assertEquals("$2.5k", CurrencyFormat.formatCentsCompact(250000L, Locale.US))
        assertEquals("$12k", CurrencyFormat.formatCentsCompact(1200000L, Locale.US))
        assertEquals("$1.5M", CurrencyFormat.formatCentsCompact(150000000L, Locale.US))
        assertEquals(YearMonthKey(2025, 12), YearMonthKey(2026, 12).minusMonths(12))
    }

    @Test
    fun ledgerReportFormatter_generatesFormattedSummariesAndEscapedCsv() {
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
    }

    @Test
    fun adaptiveLayoutInfo_resolvesBreakpointsNavAndListDetailAcrossFormFactors() {
        // Portrait phone (Compact width, Medium height) -> Bottom bar, single pane
        val compactPhone = AdaptiveLayoutInfo.fromDimensions(widthDp = 412.dp, heightDp = 892.dp)
        assertEquals(WidthSizeClass.COMPACT, compactPhone.widthClass)
        assertEquals(HeightSizeClass.MEDIUM, compactPhone.heightClass)
        assertEquals(AdaptiveNavType.BOTTOM_BAR, compactPhone.navType)
        assertFalse(compactPhone.supportsListDetail)
        assertFalse(compactPhone.supportsTwoColumnBento)

        // Landscape phone (Expanded width, Compact height) -> Rail, NO list-detail due to compact height
        val landscapePhone = AdaptiveLayoutInfo.fromDimensions(widthDp = 892.dp, heightDp = 412.dp)
        assertEquals(WidthSizeClass.EXPANDED, landscapePhone.widthClass)
        assertEquals(HeightSizeClass.COMPACT, landscapePhone.heightClass)
        assertEquals(AdaptiveNavType.RAIL, landscapePhone.navType)
        assertFalse(landscapePhone.supportsListDetail)
        assertTrue(landscapePhone.supportsTwoColumnBento)

        // Unfolded foldable / portrait tablet (Medium width, Expanded height) -> Rail
        val mediumTablet = AdaptiveLayoutInfo.fromDimensions(widthDp = 700.dp, heightDp = 960.dp)
        assertEquals(WidthSizeClass.MEDIUM, mediumTablet.widthClass)
        assertEquals(HeightSizeClass.EXPANDED, mediumTablet.heightClass)
        assertEquals(AdaptiveNavType.RAIL, mediumTablet.navType)
        assertFalse(mediumTablet.supportsListDetail)

        // Landscape tablet (Expanded width, Medium height) -> Rail + List-Detail + Bento
        val expandedTablet = AdaptiveLayoutInfo.fromDimensions(widthDp = 1024.dp, heightDp = 768.dp)
        assertEquals(WidthSizeClass.EXPANDED, expandedTablet.widthClass)
        assertEquals(HeightSizeClass.MEDIUM, expandedTablet.heightClass)
        assertEquals(AdaptiveNavType.RAIL, expandedTablet.navType)
        assertTrue(expandedTablet.supportsListDetail)
        assertTrue(expandedTablet.supportsTwoColumnBento)

        // Large desktop / ChromeOS window -> Permanent drawer + List-Detail + Bento
        val desktopWindow = AdaptiveLayoutInfo.fromDimensions(widthDp = 1360.dp, heightDp = 900.dp)
        assertEquals(WidthSizeClass.LARGE, desktopWindow.widthClass)
        assertEquals(HeightSizeClass.EXPANDED, desktopWindow.heightClass)
        assertEquals(AdaptiveNavType.PERMANENT_DRAWER, desktopWindow.navType)
        assertTrue(desktopWindow.supportsListDetail)
        assertTrue(desktopWindow.supportsTwoColumnBento)
    }

    @Test
    fun currencyConfig_supportsBuiltInLkrAndCustomCurrencies() {
        assertEquals("Rs. 75,000", CurrencyFormat.formatCents(7500000L, Locale.US, CurrencyConfig.LKR))
        assertEquals("Rs. 75,000.00", CurrencyFormat.formatCentsExact(7500000L, Locale.US, CurrencyConfig.LKR))
        assertEquals("Rs. 75k", CurrencyFormat.formatCentsCompact(7500000L, Locale.US, CurrencyConfig.LKR))
        assertEquals(7500050L, CurrencyFormat.parseToCents("Rs. 75,000.50", CurrencyConfig.LKR))

        val myr = CurrencyConfig.custom(code = "myr", symbol = "RM", spaceAfterSymbol = true)
        assertEquals("MYR", myr.code)
        assertEquals("RM", myr.symbol)
        assertTrue(myr.isCustom)
        assertEquals("RM 1,500.50", CurrencyFormat.formatCentsExact(150050L, Locale.US, myr))
        assertEquals("RM 2.5k", CurrencyFormat.formatCentsCompact(250000L, Locale.US, myr))
        assertEquals(150050L, CurrencyFormat.parseToCents("RM 1,500.50", myr))

        val restoredLkr = CurrencyConfig.fromStored("LKR", "Rs.", true, isCustom = false)
        assertEquals(CurrencyConfig.LKR, restoredLkr)
        val restoredCustom = CurrencyConfig.fromStored("CHF", "Fr.", true, isCustom = true)
        assertTrue(restoredCustom.isCustom)
        assertEquals("CHF", restoredCustom.code)
        assertEquals("Fr. ", restoredCustom.prefix)
    }

    @Test
    fun legalLinksAndAlertWindows_validateUrlsAndCustomWindows() {
        assertFalse(LegalLinks.isConfiguredHttpUrl(""))
        assertFalse(LegalLinks.isConfiguredHttpUrl("   "))
        assertFalse(LegalLinks.isConfiguredHttpUrl("rentledger.app/privacy"))
        assertTrue(LegalLinks.isConfiguredHttpUrl("https://rentledger.app/privacy"))
        assertTrue(LegalLinks.isConfiguredHttpUrl("http://example.com/terms"))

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

        // With 3-day window, due day 16 (6 days away) is UPCOMING; with 7-day window it is DUE_SOON
        val roll3 = RentLedgerRepository.computeRentRoll(snapshot, period, today, dueSoonWindowDays = 3)
        val roll7 = RentLedgerRepository.computeRentRoll(snapshot, period, today, dueSoonWindowDays = 7)
        assertEquals(RentStatus.UPCOMING, roll3.first().status)
        assertEquals(RentStatus.DUE_SOON, roll7.first().status)

        // With 60-day lease warning window, 72 days away is NOT alerted; with 90-day window it IS alerted
        assertTrue(RentLedgerRepository.computeExpiringLeaseAlerts(snapshot, today, leaseExpiryWindowDays = 60).isEmpty())
        val alerts90 = RentLedgerRepository.computeExpiringLeaseAlerts(snapshot, today, leaseExpiryWindowDays = 90)
        assertEquals(1, alerts90.size)
        assertEquals(72, alerts90.first().daysRemaining)
    }
}
