package com.example.data

import com.example.domain.PaymentMethod
import com.example.domain.PropertyType
import com.example.domain.YearMonthKey
import kotlinx.coroutines.flow.Flow

/**
 * Abstraction over RentLedger data operations so production code uses Firebase Firestore
 * ([RentLedgerRepository]) while integration and Compose UI tests can inject a deterministic
 * in-memory fake without requiring live network or emulator state.
 */
interface RentLedgerDataSource {
    fun observeLedgerSnapshot(userId: String): Flow<LedgerSnapshot>

    suspend fun saveProperty(
        id: String?,
        name: String,
        address: String,
        propertyType: PropertyType,
        notes: String,
    ): Result<String>

    suspend fun deleteProperty(propertyId: String): Result<Unit>

    suspend fun saveUnit(
        id: String?,
        propertyId: String,
        unitLabel: String,
        monthlyRentCents: Long,
        dueDayOfMonth: Int,
        securityDepositCents: Long,
        notes: String,
    ): Result<String>

    suspend fun deleteUnit(unitId: String): Result<Unit>

    suspend fun saveActiveLease(
        existingLeaseId: String?,
        propertyId: String,
        unitId: String,
        tenantName: String,
        phone: String,
        email: String,
        leaseStartEpochDay: Long,
        leaseEndEpochDay: Long,
        notes: String,
    ): Result<String>

    suspend fun vacateUnit(unitId: String): Result<Unit>

    suspend fun renewLease(
        leaseId: String,
        unitId: String,
        leaseStartEpochDay: Long,
        newEndEpochDay: Long,
        newMonthlyRentCents: Long?,
    ): Result<Unit>

    suspend fun recordPayment(
        leaseId: String,
        unitId: String,
        propertyId: String,
        period: YearMonthKey,
        amountPaidCents: Long,
        paidDateEpochDay: Long,
        paymentMethod: PaymentMethod,
        note: String,
    ): Result<RentPaymentEntity>

    suspend fun deletePayment(paymentId: String): Result<Unit>
}
