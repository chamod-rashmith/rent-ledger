package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "properties")
data class PropertyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val address: String,
    val propertyType: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "units",
    foreignKeys = [
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["propertyId"])],
)
data class UnitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val propertyId: Long,
    val unitLabel: String,
    val monthlyRentCents: Long,
    val dueDayOfMonth: Int,
    val securityDepositCents: Long = 0L,
    val notes: String = "",
)

@Entity(
    tableName = "tenant_leases",
    foreignKeys = [
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index(value = ["unitId"]), Index(value = ["isActive"])],
)
data class TenantLeaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val unitId: Long,
    val tenantName: String,
    val phone: String = "",
    val email: String = "",
    val leaseStartEpochDay: Long,
    val leaseEndEpochDay: Long,
    val isActive: Boolean = true,
    val notes: String = "",
)

@Entity(
    tableName = "rent_payments",
    foreignKeys = [
        ForeignKey(
            entity = TenantLeaseEntity::class,
            parentColumns = ["id"],
            childColumns = ["leaseId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UnitEntity::class,
            parentColumns = ["id"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = PropertyEntity::class,
            parentColumns = ["id"],
            childColumns = ["propertyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["leaseId"]),
        Index(value = ["unitId"]),
        Index(value = ["propertyId"]),
        Index(value = ["billingYear", "billingMonth"]),
    ],
)
data class RentPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val leaseId: Long,
    val unitId: Long,
    val propertyId: Long,
    val billingYear: Int,
    val billingMonth: Int,
    val amountPaidCents: Long,
    val paidDateEpochDay: Long,
    val paymentMethod: String,
    val receiptNumber: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)
