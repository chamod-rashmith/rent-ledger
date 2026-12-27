package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RentLedgerDao {
    // Properties
    @Query("SELECT * FROM properties ORDER BY name COLLATE NOCASE ASC")
    fun observeProperties(): Flow<List<PropertyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProperty(property: PropertyEntity): Long

    @Update
    suspend fun updateProperty(property: PropertyEntity)

    @Query("DELETE FROM properties WHERE id = :propertyId")
    suspend fun deletePropertyById(propertyId: Long)

    // Units
    @Query("SELECT * FROM units ORDER BY unitLabel COLLATE NOCASE ASC")
    fun observeAllUnits(): Flow<List<UnitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUnit(unit: UnitEntity): Long

    @Update
    suspend fun updateUnit(unit: UnitEntity)

    @Query("DELETE FROM units WHERE id = :unitId")
    suspend fun deleteUnitById(unitId: Long)

    // Tenant Leases
    @Query("SELECT * FROM tenant_leases WHERE isActive = 1")
    fun observeActiveLeases(): Flow<List<TenantLeaseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLease(lease: TenantLeaseEntity): Long

    @Update
    suspend fun updateLease(lease: TenantLeaseEntity)

    @Query("UPDATE tenant_leases SET isActive = 0 WHERE unitId = :unitId AND isActive = 1")
    suspend fun deactivateLeasesForUnit(unitId: Long)

    @Query("UPDATE tenant_leases SET leaseEndEpochDay = :newEndEpochDay WHERE id = :leaseId")
    suspend fun updateLeaseEndDate(leaseId: Long, newEndEpochDay: Long)

    @Query("UPDATE units SET monthlyRentCents = :newRentCents WHERE id = :unitId")
    suspend fun updateUnitRent(unitId: Long, newRentCents: Long)

    // Rent Payments
    @Query("SELECT * FROM rent_payments ORDER BY paidDateEpochDay DESC, createdAt DESC")
    fun observeAllPayments(): Flow<List<RentPaymentEntity>>

    @Query("SELECT COUNT(*) FROM rent_payments WHERE billingYear = :year AND billingMonth = :month")
    suspend fun countPaymentsForPeriod(year: Int, month: Int): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: RentPaymentEntity): Long

    @Query("DELETE FROM rent_payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: Long)
}
