package com.invoicepro.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PaymentStatus(val label: String) {
    PAID("Paid"),
    PENDING("Pending"),
    OVERDUE("Overdue");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class InvoiceItem(
    val name: String = "",
    val description: String = "",
    val quantity: Double = 1.0,
    val unitPrice: Double = 0.0,
    val lineTotal: Double = 0.0,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "name" to name.trim(),
        "description" to description.trim(),
        "quantity" to quantity,
        "unitPrice" to unitPrice,
        "lineTotal" to lineTotal,
    )

    companion object {
        fun fromMap(map: Map<*, *>): InvoiceItem = InvoiceItem(
            name = map["name"] as? String ?: "",
            description = map["description"] as? String ?: "",
            quantity = (map["quantity"] as? Number)?.toDouble() ?: 0.0,
            unitPrice = (map["unitPrice"] as? Number)?.toDouble() ?: 0.0,
            lineTotal = (map["lineTotal"] as? Number)?.toDouble() ?: 0.0,
        )
    }
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNumber: String = "",
    val invoiceSeq: Long = 1L,
    val customerName: String = "",
    val customerPhone: String = "",
    val customerEmail: String = "",
    val customerAddress: String = "",
    val invoiceDate: Timestamp? = null,
    val dueDate: Timestamp? = null,
    val items: List<InvoiceItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val gstPercent: Double = 18.0,
    val tax: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paymentStatus: String = PaymentStatus.PENDING.name,
    val notes: String = "",
    val currencySymbol: String = "₹",
    val businessName: String = "",
    val businessAddress: String = "",
    val businessPhone: String = "",
    val businessEmail: String = "",
    val businessGstin: String = "",
    val searchTokens: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: PaymentStatus
        get() = PaymentStatus.fromRaw(paymentStatus)
}

data class InvoiceTotals(
    val subtotal: Double,
    val taxableAmount: Double,
    val tax: Double,
    val grandTotal: Double,
)

data class DashboardStats(
    val totalInvoices: Int = 0,
    val totalAmount: Double = 0.0,
    val paidCount: Int = 0,
    val paidAmount: Double = 0.0,
    val pendingCount: Int = 0,
    val pendingAmount: Double = 0.0,
    val overdueCount: Int = 0,
    val overdueAmount: Double = 0.0,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
