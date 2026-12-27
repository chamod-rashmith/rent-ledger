package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.ExpiringLeaseAlert
import com.example.domain.LedgerDate
import com.example.domain.MonthlyCollectionSummary
import com.example.domain.OverdueRentAlert
import com.example.domain.PaymentMethod
import com.example.domain.PropertySummary
import com.example.domain.PropertyType
import com.example.domain.RentRollEntry
import com.example.domain.RentStatus
import com.example.domain.UnitWithLease
import com.example.domain.YearMonthKey
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Locale

data class LedgerSnapshot(
    val properties: List<PropertySummary>,
    val allPayments: List<RentPaymentEntity>,
)

class RentLedgerRepository(
    private val db: FirebaseFirestore,
) {
    // CRITICAL: Always initialize with the named database from R.string.firestore_database_id
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun propertiesCollection(uid: String) =
        db.collection("users").document(uid).collection("properties")

    private fun unitsCollection(uid: String) =
        db.collection("users").document(uid).collection("units")

    private fun leasesCollection(uid: String) =
        db.collection("users").document(uid).collection("leases")

    private fun paymentsCollection(uid: String) =
        db.collection("users").document(uid).collection("payments")

    fun observeLedgerSnapshot(userId: String): Flow<LedgerSnapshot> = flow {
        require(userId.isNotBlank()) { "Authenticated userId is required to observe RentLedger." }
        emitAll(
            combine(
                observeProperties(userId),
                observeUnits(userId),
                observeActiveLeases(userId),
                observePayments(userId),
            ) { properties, units, activeLeases, payments ->
                val leaseByUnitId = activeLeases.associateBy { it.unitId }
                val unitsByPropertyId = units.groupBy { it.propertyId }
                val summaries = properties.map { property ->
                    val propUnits = unitsByPropertyId[property.id].orEmpty().map { unit ->
                        UnitWithLease(unit = unit, activeLease = leaseByUnitId[unit.id])
                    }
                    PropertySummary(property = property, units = propUnits)
                }
                LedgerSnapshot(properties = summaries, allPayments = payments)
            }
        )
    }

    private fun observeProperties(uid: String): Flow<List<PropertyEntity>> {
        val path = "users/$uid/properties"
        return propertiesCollection(uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    PropertyEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ).sortedBy { it.name.lowercase(Locale.US) }
            }
            .catch { error -> logAndRethrowFlowError(error, uid, path) }
    }

    private fun observeUnits(uid: String): Flow<List<UnitEntity>> {
        val path = "users/$uid/units"
        return unitsCollection(uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    UnitEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ).sortedBy { it.unitLabel.lowercase(Locale.US) }
            }
            .catch { error -> logAndRethrowFlowError(error, uid, path) }
    }

    private fun observeActiveLeases(uid: String): Flow<List<TenantLeaseEntity>> {
        val path = "users/$uid/leases"
        return leasesCollection(uid)
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    TenantLeaseEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
            }
            .catch { error -> logAndRethrowFlowError(error, uid, path) }
    }

    private fun observePayments(uid: String): Flow<List<RentPaymentEntity>> {
        val path = "users/$uid/payments"
        return paymentsCollection(uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    RentPaymentEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ).sortedWith(
                    compareByDescending<RentPaymentEntity> { it.paidDateEpochDay }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                        .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                )
            }
            .catch { error -> logAndRethrowFlowError(error, uid, path) }
    }

    private fun logAndRethrowFlowError(error: Throwable, uid: String, path: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
        throw error
    }

    suspend fun saveProperty(
        id: String?,
        name: String,
        address: String,
        propertyType: PropertyType,
        notes: String,
    ): Result<String> {
        val isCreate = id.isNullOrBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/properties${if (isCreate) "" else "/$id"}"
        return try {
            val uid = requireUserId()
            val trimmedName = name.trim().take(MAX_NAME_LENGTH)
            val trimmedAddress = address.trim().take(MAX_ADDRESS_LENGTH)
            val trimmedNotes = notes.trim().take(MAX_NOTES_LENGTH)
            require(trimmedName.isNotEmpty()) { "Property name is required." }

            if (isCreate) {
                val docRef = propertiesCollection(uid).document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to trimmedName,
                    "address" to trimmedAddress,
                    "propertyType" to propertyType.name,
                    "notes" to trimmedNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = propertiesCollection(uid).document(id)
                docPath = docRef.path
                val payload = mapOf(
                    "name" to trimmedName,
                    "address" to trimmedAddress,
                    "propertyType" to propertyType.name,
                    "notes" to trimmedNotes,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(payload).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProperty(propertyId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/properties/$propertyId"
        return try {
            val uid = requireUserId()
            require(propertyId.isNotBlank()) { "Property ID is required." }
            val propRef = propertiesCollection(uid).document(propertyId)
            docPath = propRef.path

            val unitsSnap = unitsCollection(uid).whereEqualTo("propertyId", propertyId).get().await()
            val leasesSnap = leasesCollection(uid).whereEqualTo("propertyId", propertyId).get().await()
            val paymentsSnap = paymentsCollection(uid).whereEqualTo("propertyId", propertyId).get().await()

            val refsToDelete = buildList<DocumentReference> {
                paymentsSnap.documents.forEach { add(it.reference) }
                leasesSnap.documents.forEach { add(it.reference) }
                unitsSnap.documents.forEach { add(it.reference) }
                add(propRef)
            }
            commitBatchedDeletes(refsToDelete)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveUnit(
        id: String?,
        propertyId: String,
        unitLabel: String,
        monthlyRentCents: Long,
        dueDayOfMonth: Int,
        securityDepositCents: Long,
        notes: String,
    ): Result<String> {
        val isCreate = id.isNullOrBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/units${if (isCreate) "" else "/$id"}"
        return try {
            val uid = requireUserId()
            require(propertyId.isNotBlank()) { "Property ID is required." }
            val trimmedLabel = unitLabel.trim().take(MAX_UNIT_LABEL_LENGTH)
            val trimmedNotes = notes.trim().take(MAX_NOTES_LENGTH)
            val safeRent = monthlyRentCents.coerceIn(1L, MAX_AMOUNT_CENTS)
            val safeDueDay = dueDayOfMonth.coerceIn(1, 31)
            val safeDeposit = securityDepositCents.coerceIn(0L, MAX_AMOUNT_CENTS)
            require(trimmedLabel.isNotEmpty()) { "Unit label is required." }

            if (isCreate) {
                val docRef = unitsCollection(uid).document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "propertyId" to propertyId,
                    "unitLabel" to trimmedLabel,
                    "monthlyRentCents" to safeRent,
                    "dueDayOfMonth" to safeDueDay,
                    "securityDepositCents" to safeDeposit,
                    "notes" to trimmedNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = unitsCollection(uid).document(id)
                docPath = docRef.path
                val payload = mapOf(
                    "unitLabel" to trimmedLabel,
                    "monthlyRentCents" to safeRent,
                    "dueDayOfMonth" to safeDueDay,
                    "securityDepositCents" to safeDeposit,
                    "notes" to trimmedNotes,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(payload).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUnit(unitId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/units/$unitId"
        return try {
            val uid = requireUserId()
            require(unitId.isNotBlank()) { "Unit ID is required." }
            val unitRef = unitsCollection(uid).document(unitId)
            docPath = unitRef.path

            val leasesSnap = leasesCollection(uid).whereEqualTo("unitId", unitId).get().await()
            val paymentsSnap = paymentsCollection(uid).whereEqualTo("unitId", unitId).get().await()

            val refsToDelete = buildList<DocumentReference> {
                paymentsSnap.documents.forEach { add(it.reference) }
                leasesSnap.documents.forEach { add(it.reference) }
                add(unitRef)
            }
            commitBatchedDeletes(refsToDelete)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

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
    ): Result<String> {
        val isCreate = existingLeaseId.isNullOrBlank()
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leases${if (isCreate) "" else "/$existingLeaseId"}"
        return try {
            val uid = requireUserId()
            require(propertyId.isNotBlank() && unitId.isNotBlank()) { "Property and unit IDs are required." }
            val trimmedName = tenantName.trim().take(MAX_NAME_LENGTH)
            val trimmedPhone = phone.trim().take(MAX_PHONE_LENGTH)
            val trimmedEmail = email.trim().take(MAX_EMAIL_LENGTH)
            val trimmedNotes = notes.trim().take(MAX_NOTES_LENGTH)
            require(trimmedName.isNotEmpty()) { "Tenant name is required." }
            require(leaseStartEpochDay in 0L..MAX_EPOCH_DAY) { "Lease start date is out of range." }
            require(leaseEndEpochDay > leaseStartEpochDay && leaseEndEpochDay <= MAX_EPOCH_DAY) {
                "Lease end date must be after start date."
            }

            if (isCreate) {
                val existingLeasesSnap = leasesCollection(uid)
                    .whereEqualTo("unitId", unitId)
                    .get()
                    .await()
                val newLeaseRef = leasesCollection(uid).document()
                docPath = newLeaseRef.path
                val batch = db.batch()
                existingLeasesSnap.documents.forEach { doc ->
                    if (doc.getBoolean("active") == true) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "active" to false,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }
                val payload = mapOf(
                    "userId" to uid,
                    "propertyId" to propertyId,
                    "unitId" to unitId,
                    "tenantName" to trimmedName,
                    "phone" to trimmedPhone,
                    "email" to trimmedEmail,
                    "leaseStartEpochDay" to leaseStartEpochDay,
                    "leaseEndEpochDay" to leaseEndEpochDay,
                    "active" to true,
                    "notes" to trimmedNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(newLeaseRef, payload)
                batch.commit().await()
                Result.success(newLeaseRef.id)
            } else {
                val leaseRef = leasesCollection(uid).document(existingLeaseId)
                docPath = leaseRef.path
                val payload = mapOf(
                    "tenantName" to trimmedName,
                    "phone" to trimmedPhone,
                    "email" to trimmedEmail,
                    "leaseStartEpochDay" to leaseStartEpochDay,
                    "leaseEndEpochDay" to leaseEndEpochDay,
                    "notes" to trimmedNotes,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                leaseRef.update(payload).await()
                Result.success(leaseRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun vacateUnit(unitId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leases"
        return try {
            val uid = requireUserId()
            require(unitId.isNotBlank()) { "Unit ID is required." }
            docPath = "users/$uid/leases"
            val existingLeasesSnap = leasesCollection(uid)
                .whereEqualTo("unitId", unitId)
                .get()
                .await()
            val activeDocs = existingLeasesSnap.documents.filter { it.getBoolean("active") == true }
            if (activeDocs.isNotEmpty()) {
                val batch = db.batch()
                activeDocs.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "active" to false,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renewLease(
        leaseId: String,
        unitId: String,
        leaseStartEpochDay: Long,
        newEndEpochDay: Long,
        newMonthlyRentCents: Long?,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leases/$leaseId"
        return try {
            val uid = requireUserId()
            require(leaseId.isNotBlank() && unitId.isNotBlank()) { "Lease and unit IDs are required." }
            require(newEndEpochDay > leaseStartEpochDay && newEndEpochDay <= MAX_EPOCH_DAY) {
                "New lease end date must be after the lease start date."
            }
            val leaseRef = leasesCollection(uid).document(leaseId)
            val unitRef = unitsCollection(uid).document(unitId)
            docPath = leaseRef.path

            val batch = db.batch()
            batch.update(
                leaseRef,
                mapOf(
                    "leaseEndEpochDay" to newEndEpochDay,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (newMonthlyRentCents != null && newMonthlyRentCents > 0L) {
                batch.update(
                    unitRef,
                    mapOf(
                        "monthlyRentCents" to newMonthlyRentCents.coerceIn(1L, MAX_AMOUNT_CENTS),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordPayment(
        leaseId: String,
        unitId: String,
        propertyId: String,
        period: YearMonthKey,
        amountPaidCents: Long,
        paidDateEpochDay: Long,
        paymentMethod: PaymentMethod,
        note: String,
    ): Result<RentPaymentEntity> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payments"
        return try {
            val uid = requireUserId()
            require(leaseId.isNotBlank() && unitId.isNotBlank() && propertyId.isNotBlank()) {
                "Lease, unit, and property IDs are required."
            }
            require(period.year in 2000..2100 && period.month in 1..12) { "Billing period is out of range." }
            val safeAmount = amountPaidCents.coerceIn(1L, MAX_AMOUNT_CENTS)
            require(paidDateEpochDay in 0L..MAX_EPOCH_DAY) { "Payment date is out of range." }
            val trimmedNote = note.trim().take(MAX_PAYMENT_NOTE_LENGTH)

            val yearPaymentsSnap = paymentsCollection(uid)
                .whereEqualTo("billingYear", period.year)
                .get()
                .await()
            val monthCount = yearPaymentsSnap.documents.count { doc ->
                (doc.get("billingMonth") as? Number)?.toInt() == period.month
            }
            val seq = monthCount + 1
            val receiptNumber = String.format(
                Locale.US,
                "RL-%04d%02d-%04d",
                period.year,
                period.month,
                seq,
            )

            val docRef = paymentsCollection(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "propertyId" to propertyId,
                "unitId" to unitId,
                "leaseId" to leaseId,
                "billingYear" to period.year,
                "billingMonth" to period.month,
                "amountPaidCents" to safeAmount,
                "paidDateEpochDay" to paidDateEpochDay,
                "paymentMethod" to paymentMethod.name,
                "receiptNumber" to receiptNumber,
                "note" to trimmedNote,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            val createdEntity = RentPaymentEntity(
                id = docRef.id,
                userId = uid,
                propertyId = propertyId,
                unitId = unitId,
                leaseId = leaseId,
                billingYear = period.year,
                billingMonth = period.month,
                amountPaidCents = safeAmount,
                paidDateEpochDay = paidDateEpochDay,
                paymentMethod = paymentMethod.name,
                receiptNumber = receiptNumber,
                note = trimmedNote,
            )
            Result.success(createdEntity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePayment(paymentId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/payments/$paymentId"
        return try {
            val uid = requireUserId()
            require(paymentId.isNotBlank()) { "Payment ID is required." }
            val docRef = paymentsCollection(uid).document(paymentId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun commitBatchedDeletes(references: List<DocumentReference>) {
        references.chunked(BATCH_DELETE_CHUNK_SIZE).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref -> batch.delete(ref) }
            batch.commit().await()
        }
    }

    companion object {
        const val DUE_SOON_WINDOW_DAYS = 5
        const val LEASE_EXPIRY_WINDOW_DAYS = 60

        private const val BATCH_DELETE_CHUNK_SIZE = 450
        private const val MAX_NAME_LENGTH = 120
        private const val MAX_ADDRESS_LENGTH = 240
        private const val MAX_UNIT_LABEL_LENGTH = 80
        private const val MAX_PHONE_LENGTH = 40
        private const val MAX_EMAIL_LENGTH = 160
        private const val MAX_NOTES_LENGTH = 1000
        private const val MAX_PAYMENT_NOTE_LENGTH = 500
        private const val MAX_AMOUNT_CENTS = 1_000_000_000L
        private const val MAX_EPOCH_DAY = 100_000L

        fun computeRentRoll(
            snapshot: LedgerSnapshot,
            period: YearMonthKey,
            today: LedgerDate = LedgerDate.today(),
        ): List<RentRollEntry> {
            val periodPaymentsByLease = snapshot.allPayments
                .filter { it.billingYear == period.year && it.billingMonth == period.month }
                .groupBy { it.leaseId }

            val entries = mutableListOf<RentRollEntry>()
            for (propSummary in snapshot.properties) {
                for (unitWithLease in propSummary.units) {
                    val lease = unitWithLease.activeLease ?: continue
                    val leaseStart = LedgerDate.fromEpochDay(lease.leaseStartEpochDay)
                    if (leaseStart > period.lastDay()) continue

                    val unit = unitWithLease.unit
                    val dueDate = LedgerDate.clampedDate(period.year, period.month, unit.dueDayOfMonth)
                    val payments = periodPaymentsByLease[lease.id].orEmpty()
                        .sortedWith(
                            compareByDescending<RentPaymentEntity> { it.paidDateEpochDay }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                                .thenByDescending { it.createdAt?.nanoseconds ?: 0 }
                        )
                    val paidCents = payments.sumOf { it.amountPaidCents }
                    val expectedCents = unit.monthlyRentCents
                    val daysDiff = LedgerDate.daysBetween(today, dueDate).toInt()
                    val daysOverdue = if (daysDiff < 0) -daysDiff else 0
                    val daysUntilDue = if (daysDiff >= 0) daysDiff else 0

                    val status = when {
                        paidCents >= expectedCents && expectedCents > 0L -> RentStatus.PAID
                        paidCents > 0L && daysDiff < 0 -> RentStatus.OVERDUE
                        paidCents > 0L -> RentStatus.PARTIAL
                        daysDiff < 0 -> RentStatus.OVERDUE
                        daysDiff <= DUE_SOON_WINDOW_DAYS -> RentStatus.DUE_SOON
                        else -> RentStatus.UPCOMING
                    }

                    entries.add(
                        RentRollEntry(
                            property = propSummary.property,
                            unit = unit,
                            lease = lease,
                            billingPeriod = period,
                            dueDate = dueDate,
                            expectedCents = expectedCents,
                            paidCents = paidCents,
                            payments = payments,
                            status = status,
                            daysOverdue = daysOverdue,
                            daysUntilDue = daysUntilDue,
                        )
                    )
                }
            }

            return entries.sortedWith(
                compareBy<RentRollEntry> {
                    when (it.status) {
                        RentStatus.OVERDUE -> 0
                        RentStatus.DUE_SOON -> 1
                        RentStatus.PARTIAL -> 2
                        RentStatus.UPCOMING -> 3
                        RentStatus.PAID -> 4
                    }
                }.thenBy { it.dueDate.toEpochDay() }
                    .thenBy { it.property.name.lowercase(Locale.US) }
                    .thenBy { it.unit.unitLabel.lowercase(Locale.US) }
            )
        }

        fun computeSummary(
            snapshot: LedgerSnapshot,
            rentRoll: List<RentRollEntry>,
            period: YearMonthKey,
        ): MonthlyCollectionSummary {
            val totalUnits = snapshot.properties.sumOf { it.totalUnits }
            val occupiedUnits = snapshot.properties.sumOf { it.occupiedUnits }
            val expectedCents = rentRoll.sumOf { it.expectedCents }
            val collectedCents = rentRoll.sumOf { it.paidCents }
            val paidUnits = rentRoll.count { it.status == RentStatus.PAID }
            val partialUnits = rentRoll.count { it.status == RentStatus.PARTIAL }
            val overdueUnits = rentRoll.count { it.status == RentStatus.OVERDUE }
            val unpaidUnits = rentRoll.count { it.status != RentStatus.PAID }
            return MonthlyCollectionSummary(
                period = period,
                expectedCents = expectedCents,
                collectedCents = collectedCents,
                totalProperties = snapshot.properties.size,
                totalUnits = totalUnits,
                occupiedUnits = occupiedUnits,
                paidUnits = paidUnits,
                partialUnits = partialUnits,
                unpaidUnits = unpaidUnits,
                overdueUnits = overdueUnits,
            )
        }

        fun computeOverdueAndDueSoonAlerts(
            snapshot: LedgerSnapshot,
            today: LedgerDate = LedgerDate.today(),
        ): List<OverdueRentAlert> {
            val currentPeriod = today.yearMonth()
            val prevPeriod = currentPeriod.previous()

            val currentAlerts = computeRentRoll(snapshot, currentPeriod, today)
                .filter { it.remainingCents > 0L && (it.status == RentStatus.OVERDUE || it.status == RentStatus.DUE_SOON) }
                .map { OverdueRentAlert(entry = it, isOverdue = it.status == RentStatus.OVERDUE) }

            val prevOverdueAlerts = computeRentRoll(snapshot, prevPeriod, today)
                .filter { it.remainingCents > 0L && it.status == RentStatus.OVERDUE }
                .map { OverdueRentAlert(entry = it, isOverdue = true) }

            return (prevOverdueAlerts + currentAlerts).sortedWith(
                compareByDescending<OverdueRentAlert> { it.isOverdue }
                    .thenByDescending { it.entry.daysOverdue }
                    .thenBy { it.entry.daysUntilDue }
            )
        }

        fun computeExpiringLeaseAlerts(
            snapshot: LedgerSnapshot,
            today: LedgerDate = LedgerDate.today(),
        ): List<ExpiringLeaseAlert> {
            val alerts = mutableListOf<ExpiringLeaseAlert>()
            for (propSummary in snapshot.properties) {
                for (unitWithLease in propSummary.units) {
                    val lease = unitWithLease.activeLease ?: continue
                    val endDate = LedgerDate.fromEpochDay(lease.leaseEndEpochDay)
                    val daysRemaining = LedgerDate.daysBetween(today, endDate).toInt()
                    if (daysRemaining <= LEASE_EXPIRY_WINDOW_DAYS) {
                        alerts.add(
                            ExpiringLeaseAlert(
                                property = propSummary.property,
                                unit = unitWithLease.unit,
                                lease = lease,
                                leaseEndDate = endDate,
                                daysRemaining = daysRemaining,
                            )
                        )
                    }
                }
            }
            return alerts.sortedBy { it.daysRemaining }
        }
    }
}
