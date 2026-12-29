package com.invoicepro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.invoicepro.data.firebase.friendlyFirestoreMessage
import com.invoicepro.data.model.DashboardStats
import com.invoicepro.data.model.Invoice
import com.invoicepro.data.model.InvoiceItem
import com.invoicepro.data.model.PaymentStatus
import com.invoicepro.data.model.UiState
import com.invoicepro.data.model.UserProfile
import com.invoicepro.data.repository.InvoiceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date

class InvoiceProViewModel(
    private val repository: InvoiceRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _bootstrapError = MutableStateFlow<String?>(null)
    val bootstrapError: StateFlow<String?> = _bootstrapError.asStateFlow()

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(friendlyFirestoreMessage(fsError ?: error)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading,
        )

    val allInvoicesState: StateFlow<UiState<List<Invoice>>> =
        repository.observeAllInvoicesForStats(currentUserId)
            .map<List<Invoice>, UiState<List<Invoice>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyFirestoreMessage(fsError ?: error)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )

    val dashboardStats: StateFlow<DashboardStats> = allInvoicesState
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: return@map DashboardStats()
            var paidCount = 0
            var paidAmount = 0.0
            var pendingCount = 0
            var pendingAmount = 0.0
            var overdueCount = 0
            var overdueAmount = 0.0
            list.forEach { inv ->
                when (inv.statusEnum) {
                    PaymentStatus.PAID -> {
                        paidCount++
                        paidAmount += inv.grandTotal
                    }
                    PaymentStatus.PENDING -> {
                        pendingCount++
                        pendingAmount += inv.grandTotal
                    }
                    PaymentStatus.OVERDUE -> {
                        overdueCount++
                        overdueAmount += inv.grandTotal
                    }
                }
            }
            DashboardStats(
                totalInvoices = list.size,
                totalAmount = list.sumOf { it.grandTotal },
                paidCount = paidCount,
                paidAmount = paidAmount,
                pendingCount = pendingCount,
                pendingAmount = pendingAmount,
                overdueCount = overdueCount,
                overdueAmount = overdueAmount,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = DashboardStats(),
        )

    init {
        ensureProfileInitialized()
    }

    fun ensureProfileInitialized() {
        viewModelScope.launch {
            _bootstrapError.value = null
            repository.ensureUserProfile(currentUserId)
                .onFailure { _bootstrapError.value = friendlyFirestoreMessage(it) }
        }
    }

    fun saveBusinessProfile(
        businessName: String,
        ownerName: String,
        businessAddress: String,
        businessPhone: String,
        businessEmail: String,
        gstin: String,
        invoicePrefix: String,
        currencySymbol: String,
        logoBase64: String?,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = repository.updateBusinessProfile(
                userId = currentUserId,
                businessName = businessName,
                ownerName = ownerName,
                businessAddress = businessAddress,
                businessPhone = businessPhone,
                businessEmail = businessEmail,
                gstin = gstin,
                invoicePrefix = invoicePrefix,
                currencySymbol = currencySymbol,
                logoBase64 = logoBase64,
            )
            onResult(result)
        }
    }

    fun createInvoice(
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
        onResult: (Result<Invoice>) -> Unit,
    ) {
        viewModelScope.launch {
            val profile = (userProfile.value as? UiState.Success)?.data
                ?: UserProfile(userId = currentUserId)
            val result = repository.createInvoice(
                userId = currentUserId,
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = customerEmail,
                customerAddress = customerAddress,
                invoiceDate = invoiceDate,
                dueDate = dueDate,
                items = items,
                discount = discount,
                gstPercent = gstPercent,
                paymentStatus = paymentStatus,
                notes = notes,
                profile = profile,
            )
            onResult(result)
        }
    }

    fun updateInvoice(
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
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            val profile = (userProfile.value as? UiState.Success)?.data
                ?: UserProfile(userId = currentUserId)
            val result = repository.updateInvoice(
                userId = currentUserId,
                invoiceId = invoiceId,
                invoiceNumber = invoiceNumber,
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = customerEmail,
                customerAddress = customerAddress,
                invoiceDate = invoiceDate,
                dueDate = dueDate,
                items = items,
                discount = discount,
                gstPercent = gstPercent,
                paymentStatus = paymentStatus,
                notes = notes,
                profile = profile,
            )
            onResult(result)
        }
    }

    fun updatePaymentStatus(
        invoiceId: String,
        status: PaymentStatus,
        onResult: (Result<Unit>) -> Unit,
    ) {
        viewModelScope.launch {
            onResult(repository.updatePaymentStatus(currentUserId, invoiceId, status))
        }
    }

    fun deleteInvoice(invoiceId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.deleteInvoice(currentUserId, invoiceId))
        }
    }

    fun observeSingleInvoice(invoiceId: String) = repository.observeInvoice(currentUserId, invoiceId)
        .map<Invoice?, UiState<Invoice?>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(friendlyFirestoreMessage(fsError ?: error)))
        }

    fun deleteAllUserData(onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(repository.deleteAllUserData(currentUserId))
        }
    }
}
