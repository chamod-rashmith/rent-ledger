package com.example.domain

import java.util.Locale
import kotlin.math.roundToInt

enum class ExportReportType {
    MONTHLY_LEDGER,
    FINANCIAL_ANALYTICS,
}

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
) {
    FORMATTED_SUMMARY(extension = "txt", mimeType = "text/plain"),
    CSV_SPREADSHEET(extension = "csv", mimeType = "text/csv"),
}

data class GeneratedExportReport(
    val title: String,
    val subject: String,
    val fileName: String,
    val mimeType: String,
    val content: String,
)

object LedgerReportFormatter {

    fun generate(
        reportType: ExportReportType,
        format: ExportFormat,
        period: YearMonthKey,
        monthlySummary: MonthlyCollectionSummary,
        rentRoll: List<RentRollEntry>,
        analytics: FinancialAnalyticsSummary,
        landlordName: String? = null,
        selectedPropertyName: String? = null,
        generatedOn: LedgerDate = LedgerDate.today(),
        locale: Locale = Locale.getDefault(),
    ): GeneratedExportReport {
        val fileName = buildFileName(reportType, format, period, analytics.range.months)
        val subject = buildShareSubject(reportType, period, analytics.range.months)
        val title = when (reportType) {
            ExportReportType.MONTHLY_LEDGER -> "Monthly Rent Ledger • ${period.formatFull()}"
            ExportReportType.FINANCIAL_ANALYTICS -> "${analytics.range.months}-Month Financial Report • ${analytics.anchorPeriod.formatShort()}"
        }
        val content = when (reportType to format) {
            ExportReportType.MONTHLY_LEDGER to ExportFormat.FORMATTED_SUMMARY ->
                buildMonthlyLedgerSummary(
                    period = period,
                    summary = monthlySummary,
                    rentRoll = rentRoll,
                    landlordName = landlordName,
                    generatedOn = generatedOn,
                    locale = locale,
                )
            ExportReportType.MONTHLY_LEDGER to ExportFormat.CSV_SPREADSHEET ->
                buildMonthlyLedgerCsv(
                    period = period,
                    rentRoll = rentRoll,
                    locale = locale,
                )
            ExportReportType.FINANCIAL_ANALYTICS to ExportFormat.FORMATTED_SUMMARY ->
                buildAnalyticsSummary(
                    analytics = analytics,
                    landlordName = landlordName,
                    selectedPropertyName = selectedPropertyName,
                    generatedOn = generatedOn,
                    locale = locale,
                )
            ExportReportType.FINANCIAL_ANALYTICS to ExportFormat.CSV_SPREADSHEET ->
                buildAnalyticsCsv(
                    analytics = analytics,
                    locale = locale,
                )
            else -> ""
        }
        return GeneratedExportReport(
            title = title,
            subject = subject,
            fileName = fileName,
            mimeType = format.mimeType,
            content = content,
        )
    }

    fun buildFileName(
        reportType: ExportReportType,
        format: ExportFormat,
        period: YearMonthKey,
        rangeMonths: Int,
    ): String {
        val ym = String.format(Locale.US, "%04d-%02d", period.year, period.month)
        val prefix = when (reportType) {
            ExportReportType.MONTHLY_LEDGER -> "RentLedger_Monthly_$ym"
            ExportReportType.FINANCIAL_ANALYTICS -> "RentLedger_Analytics_${rangeMonths}M_$ym"
        }
        return "$prefix.${format.extension}"
    }

    fun buildShareSubject(
        reportType: ExportReportType,
        period: YearMonthKey,
        rangeMonths: Int,
    ): String = when (reportType) {
        ExportReportType.MONTHLY_LEDGER -> "RentLedger Monthly Ledger — ${period.formatFull()}"
        ExportReportType.FINANCIAL_ANALYTICS -> "RentLedger $rangeMonths-Month Financial Report — ${period.formatShort()}"
    }

    private fun buildMonthlyLedgerSummary(
        period: YearMonthKey,
        summary: MonthlyCollectionSummary,
        rentRoll: List<RentRollEntry>,
        landlordName: String?,
        generatedOn: LedgerDate,
        locale: Locale,
    ): String {
        val collectionPct = (summary.collectionProgress * 100f).roundToInt()
        val occupancyPct = if (summary.totalUnits > 0) {
            ((summary.occupiedUnits.toFloat() / summary.totalUnits.toFloat()) * 100f).roundToInt()
        } else {
            0
        }

        return buildString {
            appendLine("RENTLEDGER — MONTHLY COLLECTION LEDGER")
            appendLine("══════════════════════════════════════")
            appendLine("Billing Period : ${period.formatFull()}")
            appendLine("Generated On   : ${generatedOn.formatShort()}")
            if (!landlordName.isNullOrBlank()) {
                appendLine("Landlord       : ${landlordName.trim()}")
            }
            appendLine()
            appendLine("COLLECTION SUMMARY")
            appendLine("──────────────────────────────────────")
            appendLine("Expected Rent  : ${CurrencyFormat.formatCentsExact(summary.expectedCents, locale)}")
            appendLine("Collected      : ${CurrencyFormat.formatCentsExact(summary.collectedCents, locale)} ($collectionPct%)")
            appendLine("Outstanding    : ${CurrencyFormat.formatCentsExact(summary.remainingCents, locale)}")
            appendLine("Occupancy      : ${summary.occupiedUnits}/${summary.totalUnits} units ($occupancyPct%)")
            appendLine(
                "Status Counts  : ${summary.paidUnits} Paid • ${summary.partialUnits} Partial • " +
                    "${summary.overdueUnits} Overdue • ${summary.unpaidUnits} Unpaid"
            )
            appendLine()
            appendLine("UNIT-BY-UNIT RENT ROLL (${rentRoll.size})")
            appendLine("──────────────────────────────────────")
            if (rentRoll.isEmpty()) {
                appendLine("No occupied units billed for ${period.formatFull()}.")
            } else {
                rentRoll.forEachIndexed { index, entry ->
                    val statusLabel = statusDisplayName(entry.status)
                    appendLine("${index + 1}. ${entry.property.name} — ${entry.unit.unitLabel}")
                    appendLine("   Tenant   : ${entry.lease.tenantName}")
                    appendLine("   Due Date : ${entry.dueDate.formatShort()}  |  Status: $statusLabel")
                    appendLine(
                        "   Rent     : ${CurrencyFormat.formatCentsExact(entry.expectedCents, locale)}  |  " +
                            "Paid: ${CurrencyFormat.formatCentsExact(entry.paidCents, locale)}  |  " +
                            "Balance: ${CurrencyFormat.formatCentsExact(entry.remainingCents, locale)}"
                    )
                    if (entry.payments.isNotEmpty()) {
                        val receipts = entry.payments.joinToString(", ") { payment ->
                            val method = PaymentMethod.fromStored(payment.paymentMethod).label
                            val date = LedgerDate.fromEpochDay(payment.paidDateEpochDay).formatCompact()
                            "${payment.receiptNumber} (${CurrencyFormat.formatCentsExact(payment.amountPaidCents, locale)} • $method • $date)"
                        }
                        appendLine("   Receipts : $receipts")
                    }
                    if (index < rentRoll.lastIndex) {
                        appendLine()
                    }
                }
            }
            appendLine("══════════════════════════════════════")
            append("Generated by RentLedger")
        }
    }

    private fun buildMonthlyLedgerCsv(
        period: YearMonthKey,
        rentRoll: List<RentRollEntry>,
        locale: Locale,
    ): String {
        return buildString {
            appendLine(
                listOf(
                    "Billing Period",
                    "Property",
                    "Unit",
                    "Tenant",
                    "Due Date",
                    "Status",
                    "Expected Amount",
                    "Amount Paid",
                    "Balance Remaining",
                    "Latest Payment Date",
                    "Payment Method",
                    "Receipt Numbers",
                ).joinToString(",") { escapeCsv(it) }
            )
            for (entry in rentRoll) {
                val latest = entry.latestPayment
                val latestDate = latest?.let { LedgerDate.fromEpochDay(it.paidDateEpochDay).formatShort() }.orEmpty()
                val method = latest?.let { PaymentMethod.fromStored(it.paymentMethod).label }.orEmpty()
                val receipts = entry.payments.joinToString(" | ") { it.receiptNumber }
                appendLine(
                    listOf(
                        period.formatFull(),
                        entry.property.name,
                        entry.unit.unitLabel,
                        entry.lease.tenantName,
                        entry.dueDate.formatShort(),
                        statusDisplayName(entry.status),
                        formatDecimalAmount(entry.expectedCents, locale),
                        formatDecimalAmount(entry.paidCents, locale),
                        formatDecimalAmount(entry.remainingCents, locale),
                        latestDate,
                        method,
                        receipts,
                    ).joinToString(",") { escapeCsv(it) }
                )
            }
        }.trimEnd()
    }

    private fun buildAnalyticsSummary(
        analytics: FinancialAnalyticsSummary,
        landlordName: String?,
        selectedPropertyName: String?,
        generatedOn: LedgerDate,
        locale: Locale,
    ): String {
        val avgCollectionPct = (analytics.averageCollectionRate * 100f).roundToInt()
        val avgOccupancyPct = (analytics.averageOccupancyRate * 100f).roundToInt()
        val currentOccupancyPct = (analytics.currentOccupancyRate * 100f).roundToInt()
        val scopeLabel = selectedPropertyName ?: "All Properties"

        return buildString {
            appendLine("RENTLEDGER — FINANCIAL ANALYTICS REPORT")
            appendLine("══════════════════════════════════════")
            appendLine("Window         : Last ${analytics.range.months} Months (ending ${analytics.anchorPeriod.formatFull()})")
            appendLine("Scope          : $scopeLabel")
            appendLine("Generated On   : ${generatedOn.formatShort()}")
            if (!landlordName.isNullOrBlank()) {
                appendLine("Landlord       : ${landlordName.trim()}")
            }
            appendLine()
            appendLine("EXECUTIVE SUMMARY")
            appendLine("──────────────────────────────────────")
            appendLine("Total Collected: ${CurrencyFormat.formatCentsExact(analytics.totalCollectedCents, locale)}")
            appendLine("Total Expected : ${CurrencyFormat.formatCentsExact(analytics.totalExpectedCents, locale)}")
            appendLine("Outstanding Gap: ${CurrencyFormat.formatCentsExact(analytics.totalOutstandingCents, locale)}")
            appendLine("Collection Rate: $avgCollectionPct%")
            appendLine("Occupancy Rate : $currentOccupancyPct% current (${analytics.currentOccupiedUnits}/${analytics.totalUnits} units) • $avgOccupancyPct% avg")
            analytics.collectionDeltaPercent?.let { delta ->
                val sign = if (delta >= 0) "+" else ""
                appendLine("MoM Trend      : $sign$delta% vs previous month")
            }
            appendLine()
            appendLine("MONTHLY COLLECTION & OCCUPANCY TRENDS")
            appendLine("──────────────────────────────────────")
            for (point in analytics.monthlyPoints) {
                val collPct = (point.collectionProgress * 100f).roundToInt()
                val occPct = (point.occupancyRate * 100f).roundToInt()
                appendLine(
                    "${point.period.formatShort().padEnd(9)} | " +
                        "Collected: ${CurrencyFormat.formatCentsExact(point.collectedCents, locale)} / " +
                        "${CurrencyFormat.formatCentsExact(point.expectedCents, locale)} ($collPct%) | " +
                        "Occupancy: $occPct% (${point.occupiedUnits}/${point.totalUnits})"
                )
            }
            if (analytics.propertyBreakdowns.isNotEmpty()) {
                appendLine()
                appendLine("PROPERTY PERFORMANCE")
                appendLine("──────────────────────────────────────")
                for (prop in analytics.propertyBreakdowns) {
                    val propOccPct = (prop.occupancyRate * 100f).roundToInt()
                    val propCollPct = (prop.collectionRate * 100f).roundToInt()
                    appendLine(
                        "• ${prop.property.name}: ${CurrencyFormat.formatCentsExact(prop.collectedCents, locale)} / " +
                            "${CurrencyFormat.formatCentsExact(prop.expectedCents, locale)} ($propCollPct%) • " +
                            "Occupancy ${prop.occupiedUnits}/${prop.totalUnits} ($propOccPct%)"
                    )
                }
            }
            if (analytics.paymentMethodBreakdowns.isNotEmpty()) {
                appendLine()
                appendLine("PAYMENT METHODS MIX")
                appendLine("──────────────────────────────────────")
                for (mix in analytics.paymentMethodBreakdowns) {
                    val pct = (mix.share * 100f).roundToInt()
                    appendLine(
                        "• ${mix.method.label}: ${CurrencyFormat.formatCentsExact(mix.totalCents, locale)} " +
                            "($pct% • ${mix.paymentCount} payment${if (mix.paymentCount == 1) "" else "s"})"
                    )
                }
            }
            appendLine("══════════════════════════════════════")
            append("Generated by RentLedger")
        }
    }

    private fun buildAnalyticsCsv(
        analytics: FinancialAnalyticsSummary,
        locale: Locale,
    ): String {
        return buildString {
            appendLine(
                listOf(
                    "Month",
                    "Expected Rent",
                    "Collected Rent",
                    "Outstanding",
                    "Collection Rate (%)",
                    "Occupied Units",
                    "Total Units",
                    "Occupancy Rate (%)",
                ).joinToString(",") { escapeCsv(it) }
            )
            for (point in analytics.monthlyPoints) {
                appendLine(
                    listOf(
                        point.period.formatShort(),
                        formatDecimalAmount(point.expectedCents, locale),
                        formatDecimalAmount(point.collectedCents, locale),
                        formatDecimalAmount(point.outstandingCents, locale),
                        (point.collectionProgress * 100f).roundToInt().toString(),
                        point.occupiedUnits.toString(),
                        point.totalUnits.toString(),
                        (point.occupancyRate * 100f).roundToInt().toString(),
                    ).joinToString(",") { escapeCsv(it) }
                )
            }
        }.trimEnd()
    }

    private fun statusDisplayName(status: RentStatus): String = when (status) {
        RentStatus.PAID -> "Paid"
        RentStatus.PARTIAL -> "Partial"
        RentStatus.OVERDUE -> "Overdue"
        RentStatus.DUE_SOON -> "Due Soon"
        RentStatus.UPCOMING -> "Upcoming"
    }

    private fun formatDecimalAmount(cents: Long, locale: Locale): String =
        String.format(locale, "%.2f", cents / 100.0)

    internal fun escapeCsv(value: String): String {
        val needsQuoting = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        return if (needsQuoting) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }
}
