package com.invoicepro.data.repository

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.invoicepro.data.firebase.OperationType
import com.invoicepro.data.firebase.handleFirestoreError
import com.invoicepro.data.model.Invoice
import com.invoicepro.data.model.InvoiceItem
import com.invoicepro.data.model.PaymentStatus
import com.invoicepro.data.model.UserProfile
import com.invoicepro.utils.InvoiceMath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

data class InvoicePage(
    val items: List<Invoice>,
    val lastSnapshot: DocumentSnapshot?,
    val hasMore: Boolean,
)

class InvoiceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val PAGE_SIZE = 20L
    }

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in account changed. Please retry." }
        }
        return uid
    }

    private fun userDocRef(userId: String) = db.collection("users").document(userId)
    private fun invoicesCollection(userId: String) = userDocRef(userId).collection("invoices")

    // --- User & Business Profile ---

    suspend fun ensureUserProfile(userId: String): Result<UserProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val user = auth.currentUser ?: error("Missing current user")
            val docRef = userDocRef(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val profile = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: UserProfile(userId = uid, name = user.displayName ?: "Business Owner", email = user.email ?: "")
                Result.success(profile)
            } else {
                val displayName = user.displayName?.trim().orEmpty().ifBlank { "Business Owner" }.take(100)
                val email = user.email?.trim().orEmpty().ifBlank { "$uid@users.invoicepro" }.take(160)
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("name", displayName)
                    put("email", email)
                    user.photoUrl?.toString()?.take(500)?.takeIf { it.isNotBlank() }?.let {
                        put("photoUrl", it)
                    }
                    put("ownerName", displayName)
                    put("businessEmail", email)
                    put("invoicePrefix", "INV")
                    put("nextInvoiceSeq", 1L)
                    put("currencySymbol", "₹")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
                Result.success(
                    UserProfile(
                        userId = uid,
                        name = displayName,
                        email = email,
                        photoUrl = user.photoUrl?.toString(),
                        ownerName = displayName,
                        businessEmail = email,
                        invoicePrefix = "INV",
                        nextInvoiceSeq = 1L,
                        currencySymbol = "₹",
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDocRef(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateBusinessProfile(
        userId: String,
        businessName: String,
        ownerName: String,
        businessAddress: String,
        businessPhone: String,
        businessEmail: String,
        gstin: String,
        invoicePrefix: String,
        currencySymbol: String,
        logoBase64: String?,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val updates = buildMap<String, Any> {
                put("businessName", businessName.trim().take(120))
                put("ownerName", ownerName.trim().take(100))
                put("name", ownerName.trim().ifBlank { auth.currentUser?.displayName ?: "Business Owner" }.take(100))
                put("businessAddress", businessAddress.trim().take(300))
                put("businessPhone", businessPhone.trim().take(30))
                put("businessEmail", businessEmail.trim().take(160))
                put("gstin", gstin.trim().uppercase().take(30))
                put("invoicePrefix", invoicePrefix.trim().uppercase().ifBlank { "INV" }.take(12))
                put("currencySymbol", currencySymbol.trim().ifBlank { "₹" }.take(8))
                put("logoBase64", logoBase64 ?: "")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDocRef(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Real-time Dashboard stream ---

    fun observeAllInvoicesForStats(userId: String): Flow<List<Invoice>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/invoices"
        emitAll(
            invoicesCollection(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Invoice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- Paginated Invoice History (STRICT limit(20) + startAfter) ---

    suspend fun fetchInvoicesPage(
        userId: String,
        sortNewestFirst: Boolean,
        statusFilter: PaymentStatus?,
        startAfter: DocumentSnapshot? = null,
    ): Result<InvoicePage> {
        val path = "users/$userId/invoices"
        return try {
            val uid = requireUserId(userId)
            val direction = if (sortNewestFirst) Query.Direction.DESCENDING else Query.Direction.ASCENDING
            var query: Query = invoicesCollection(uid)
            if (statusFilter != null) {
                query = query.whereEqualTo("paymentStatus", statusFilter.name)
            }
            query = query
                .orderBy("invoiceDate", direction)
                .limit(PAGE_SIZE)
            if (startAfter != null) {
                query = query.startAfter(startAfter)
            }

            val snapshot = query.get().await()
            val invoices = snapshot.toObjects(
                Invoice::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val lastDoc = snapshot.documents.lastOrNull()
            val hasMore = snapshot.documents.size >= PAGE_SIZE.toInt()
            Result.success(InvoicePage(invoices, lastDoc, hasMore))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Fallback if composite index on (paymentStatus, invoiceDate) isn't built yet
            if (statusFilter != null && e.message?.contains("index", ignoreCase = true) == true) {
                return fetchInvoicesPageClientFiltered(userId, sortNewestFirst, statusFilter, startAfter)
            }
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    private suspend fun fetchInvoicesPageClientFiltered(
        userId: String,
        sortNewestFirst: Boolean,
        statusFilter: PaymentStatus,
        startAfter: DocumentSnapshot?,
    ): Result<InvoicePage> {
        val path = "users/$userId/invoices"
        return try {
            val uid = requireUserId(userId)
            val direction = if (sortNewestFirst) Query.Direction.DESCENDING else Query.Direction.ASCENDING
            var query: Query = invoicesCollection(uid)
                .orderBy("invoiceDate", direction)
                .limit(PAGE_SIZE)
            if (startAfter != null) {
                query = query.startAfter(startAfter)
            }
            val snapshot = query.get().await()
            val all = snapshot.toObjects(Invoice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val filtered = all.filter { it.statusEnum == statusFilter }
            Result.success(
                InvoicePage(
                    items = filtered,
                    lastSnapshot = snapshot.documents.lastOrNull(),
                    hasMore = snapshot.documents.size >= PAGE_SIZE.toInt(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    // --- Single Invoice Read ---

    suspend fun getInvoice(userId: String, invoiceId: String): Result<Invoice?> {
        val path = "users/$userId/invoices/$invoiceId"
        return try {
            val uid = requireUserId(userId)
            require(invoiceId.isNotBlank()) { "Invoice ID cannot be blank" }
            val snap = invoicesCollection(uid).document(invoiceId).get().await()
            val invoice = snap.toObject(
                Invoice::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(invoice)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeInvoice(userId: String, invoiceId: String): Flow<Invoice?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/invoices/$invoiceId"
        emitAll(
            invoicesCollection(uid).document(invoiceId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(Invoice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // --- Atomic CREATE with Monotonic Non-Reusable Invoice Number ---

    suspend fun createInvoice(
        userId: String,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        customerAddress: String,
        invoiceDate: Date,
        dueDate: Date,
        items: List<InvoiceItem>,
        discount: Double,
        gstPercent: Double,
        paymentStatus: PaymentStatus,
        notes: String,
        profile: UserProfile,
    ): Result<Invoice> {
        val basePath = "users/$userId/invoices"
        return try {
            val uid = requireUserId(userId)
            require(customerName.isNotBlank()) { "Customer name is required." }
            require(items.isNotEmpty()) { "Add at least one product or service." }
            require(items.size <= 50) { "Maximum 50 line items per invoice." }

            val sanitizedItems = items.map { item ->
                val lineTotal = InvoiceMath.roundCurrency(item.quantity.coerceAtLeast(0.0) * item.unitPrice.coerceAtLeast(0.0))
                item.copy(
                    name = item.name.trim(),
                    description = item.description.trim(),
                    lineTotal = lineTotal,
                )
            }
            val totals = InvoiceMath.computeTotals(sanitizedItems, discount, gstPercent)
            val newDocRef = invoicesCollection(uid).document()
            val userRef = userDocRef(uid)

            val createdInvoice = db.runTransaction { txn ->
                val userSnap = txn.get(userRef)
                val currentSeq = (userSnap.getLong("nextInvoiceSeq") ?: 1L).coerceAtLeast(1L)
                val prefix = userSnap.getString("invoicePrefix")?.ifBlank { null } ?: profile.invoicePrefix.ifBlank { "INV" }
                val currency = userSnap.getString("currencySymbol")?.ifBlank { null } ?: profile.currencySymbol.ifBlank { "₹" }
                val invoiceNumber = InvoiceMath.formatInvoiceNumber(prefix, currentSeq)

                val payload = mapOf(
                    "userId" to uid,
                    "invoiceNumber" to invoiceNumber,
                    "invoiceSeq" to currentSeq,
                    "customerName" to customerName.trim().take(120),
                    "customerPhone" to customerPhone.trim().take(30),
                    "customerEmail" to customerEmail.trim().take(160),
                    "customerAddress" to customerAddress.trim().take(300),
                    "invoiceDate" to com.google.firebase.Timestamp(invoiceDate),
                    "dueDate" to com.google.firebase.Timestamp(dueDate),
                    "items" to sanitizedItems.map { it.toMap() },
                    "subtotal" to totals.subtotal,
                    "discount" to InvoiceMath.roundCurrency(discount.coerceIn(0.0, totals.subtotal)),
                    "gstPercent" to gstPercent.coerceIn(0.0, 100.0),
                    "tax" to totals.tax,
                    "grandTotal" to totals.grandTotal,
                    "paymentStatus" to paymentStatus.name,
                    "notes" to notes.trim().take(500),
                    "currencySymbol" to currency.take(8),
                    "businessName" to profile.businessName.trim().take(120),
                    "businessAddress" to profile.businessAddress.trim().take(300),
                    "businessPhone" to profile.businessPhone.trim().take(30),
                    "businessEmail" to profile.businessEmail.trim().take(160),
                    "businessGstin" to profile.gstin.trim().uppercase().take(30),
                    "searchTokens" to InvoiceMath.buildSearchTokens(invoiceNumber, customerName, customerPhone),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )

                txn.update(
                    userRef,
                    mapOf(
                        "nextInvoiceSeq" to (currentSeq + 1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                txn.set(newDocRef, payload)

                Invoice(
                    id = newDocRef.id,
                    userId = uid,
                    invoiceNumber = invoiceNumber,
                    invoiceSeq = currentSeq,
                    customerName = customerName.trim(),
                    customerPhone = customerPhone.trim(),
                    customerEmail = customerEmail.trim(),
                    customerAddress = customerAddress.trim(),
                    invoiceDate = com.google.firebase.Timestamp(invoiceDate),
                    dueDate = com.google.firebase.Timestamp(dueDate),
                    items = sanitizedItems,
                    subtotal = totals.subtotal,
                    discount = InvoiceMath.roundCurrency(discount.coerceIn(0.0, totals.subtotal)),
                    gstPercent = gstPercent.coerceIn(0.0, 100.0),
                    tax = totals.tax,
                    grandTotal = totals.grandTotal,
                    paymentStatus = paymentStatus.name,
                    notes = notes.trim(),
                    currencySymbol = currency,
                    businessName = profile.businessName.trim(),
                    businessAddress = profile.businessAddress.trim(),
                    businessPhone = profile.businessPhone.trim(),
                    businessEmail = profile.businessEmail.trim(),
                    businessGstin = profile.gstin.trim().uppercase(),
                )
            }.await()

            Result.success(createdInvoice)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, basePath)
            Result.failure(e)
        }
    }

    // --- UPDATE Existing Invoice (never creates duplicate, preserves invoiceNumber & createdAt) ---

    suspend fun updateInvoice(
        userId: String,
        invoiceId: String,
        invoiceNumber: String,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        customerAddress: String,
        invoiceDate: Date,
        dueDate: Date,
        items: List<InvoiceItem>,
        discount: Double,
        gstPercent: Double,
        paymentStatus: PaymentStatus,
        notes: String,
        profile: UserProfile,
    ): Result<Unit> {
        val path = "users/$userId/invoices/$invoiceId"
        return try {
            val uid = requireUserId(userId)
            require(invoiceId.isNotBlank()) { "Invoice ID cannot be blank." }
            require(customerName.isNotBlank()) { "Customer name is required." }
            require(items.isNotEmpty()) { "Add at least one product or service." }

            val sanitizedItems = items.map { item ->
                val lineTotal = InvoiceMath.roundCurrency(item.quantity.coerceAtLeast(0.0) * item.unitPrice.coerceAtLeast(0.0))
                item.copy(
                    name = item.name.trim(),
                    description = item.description.trim(),
                    lineTotal = lineTotal,
                )
            }
            val totals = InvoiceMath.computeTotals(sanitizedItems, discount, gstPercent)

            val updates = mapOf(
                "customerName" to customerName.trim().take(120),
                "customerPhone" to customerPhone.trim().take(30),
                "customerEmail" to customerEmail.trim().take(160),
                "customerAddress" to customerAddress.trim().take(300),
                "invoiceDate" to com.google.firebase.Timestamp(invoiceDate),
                "dueDate" to com.google.firebase.Timestamp(dueDate),
                "items" to sanitizedItems.map { it.toMap() },
                "subtotal" to totals.subtotal,
                "discount" to InvoiceMath.roundCurrency(discount.coerceIn(0.0, totals.subtotal)),
                "gstPercent" to gstPercent.coerceIn(0.0, 100.0),
                "tax" to totals.tax,
                "grandTotal" to totals.grandTotal,
                "paymentStatus" to paymentStatus.name,
                "notes" to notes.trim().take(500),
                "currencySymbol" to profile.currencySymbol.ifBlank { "₹" }.take(8),
                "businessName" to profile.businessName.trim().take(120),
                "businessAddress" to profile.businessAddress.trim().take(300),
                "businessPhone" to profile.businessPhone.trim().take(30),
                "businessEmail" to profile.businessEmail.trim().take(160),
                "businessGstin" to profile.gstin.trim().uppercase().take(30),
                "searchTokens" to InvoiceMath.buildSearchTokens(invoiceNumber, customerName, customerPhone),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            invoicesCollection(uid).document(invoiceId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePaymentStatus(
        userId: String,
        invoiceId: String,
        status: PaymentStatus,
    ): Result<Unit> {
        val path = "users/$userId/invoices/$invoiceId"
        return try {
            val uid = requireUserId(userId)
            invoicesCollection(uid).document(invoiceId)
                .update(
                    mapOf(
                        "paymentStatus" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DELETE Invoice (nextInvoiceSeq stays incremented so number is never reused) ---

    suspend fun deleteInvoice(userId: String, invoiceId: String): Result<Unit> {
        val path = "users/$userId/invoices/$invoiceId"
        return try {
            val uid = requireUserId(userId)
            invoicesCollection(uid).document(invoiceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Delete All User Data (for secure account deletion) ---

    suspend fun deleteAllUserData(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            while (true) {
                val batchSnap = invoicesCollection(uid).limit(100).get().await()
                if (batchSnap.isEmpty) break
                val batch = db.batch()
                batchSnap.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            userDocRef(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
