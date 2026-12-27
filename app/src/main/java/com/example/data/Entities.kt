package com.example.data

import androidx.annotation.Keep
import com.example.domain.PaymentMethod
import com.example.domain.PropertyType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class PropertyEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val address: String = "",
    val propertyType: String = PropertyType.APARTMENT.name,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UnitEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val unitLabel: String = "",
    val monthlyRentCents: Long = 0L,
    val dueDayOfMonth: Int = 1,
    val securityDepositCents: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TenantLeaseEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val unitId: String = "",
    val tenantName: String = "",
    val phone: String = "",
    val email: String = "",
    val leaseStartEpochDay: Long = 0L,
    val leaseEndEpochDay: Long = 0L,
    val active: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RentPaymentEntity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val unitId: String = "",
    val leaseId: String = "",
    val billingYear: Int = 2026,
    val billingMonth: Int = 1,
    val amountPaidCents: Long = 0L,
    val paidDateEpochDay: Long = 0L,
    val paymentMethod: String = PaymentMethod.BANK_TRANSFER.name,
    val receiptNumber: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)
