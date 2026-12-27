package com.example.domain

import com.example.data.PropertyEntity

enum class AnalyticsRange(val shortLabel: String, val months: Int) {
    SIX_MONTHS("6M", 6),
    TWELVE_MONTHS("12M", 12),
}

data class MonthlyAnalyticsPoint(
    val period: YearMonthKey,
    val expectedCents: Long,
    val collectedCents: Long,
    val totalUnits: Int,
    val occupiedUnits: Int,
) {
    val outstandingCents: Long get() = (expectedCents - collectedCents).coerceAtLeast(0L)

    val collectionRate: Float
        get() = when {
            expectedCents > 0L -> (collectedCents.toFloat() / expectedCents.toFloat()).coerceIn(0f, 1.5f)
            collectedCents > 0L -> 1f
            else -> 0f
        }

    val collectionProgress: Float get() = collectionRate.coerceIn(0f, 1f)

    val occupancyRate: Float
        get() = if (totalUnits <= 0) 0f else (occupiedUnits.toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)
}

data class PropertyAnalyticsBreakdown(
    val property: PropertyEntity,
    val totalUnits: Int,
    val occupiedUnits: Int,
    val expectedCents: Long,
    val collectedCents: Long,
) {
    val occupancyRate: Float
        get() = if (totalUnits <= 0) 0f else (occupiedUnits.toFloat() / totalUnits.toFloat()).coerceIn(0f, 1f)

    val collectionRate: Float
        get() = if (expectedCents <= 0L) 0f else (collectedCents.toFloat() / expectedCents.toFloat()).coerceIn(0f, 1f)
}

data class PaymentMethodBreakdown(
    val method: PaymentMethod,
    val totalCents: Long,
    val paymentCount: Int,
    val share: Float,
)

data class FinancialAnalyticsSummary(
    val range: AnalyticsRange = AnalyticsRange.SIX_MONTHS,
    val anchorPeriod: YearMonthKey = YearMonthKey.current(),
    val selectedPropertyId: String? = null,
    val monthlyPoints: List<MonthlyAnalyticsPoint> = emptyList(),
    val totalExpectedCents: Long = 0L,
    val totalCollectedCents: Long = 0L,
    val averageCollectionRate: Float = 0f,
    val averageOccupancyRate: Float = 0f,
    val currentOccupancyRate: Float = 0f,
    val currentOccupiedUnits: Int = 0,
    val totalUnits: Int = 0,
    val collectionDeltaPercent: Int? = null,
    val propertyBreakdowns: List<PropertyAnalyticsBreakdown> = emptyList(),
    val paymentMethodBreakdowns: List<PaymentMethodBreakdown> = emptyList(),
) {
    val totalOutstandingCents: Long get() = (totalExpectedCents - totalCollectedCents).coerceAtLeast(0L)
    val hasPortfolioData: Boolean get() = totalUnits > 0
    val hasPaymentData: Boolean get() = totalCollectedCents > 0L
}
