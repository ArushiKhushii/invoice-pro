package com.invoicepro.utils

import com.invoicepro.data.model.InvoiceItem
import com.invoicepro.data.model.InvoiceTotals
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.round

object InvoiceMath {
    fun roundCurrency(value: Double): Double = round(value * 100.0) / 100.0

    fun computeTotals(
        items: List<InvoiceItem>,
        discount: Double,
        gstPercent: Double,
    ): InvoiceTotals {
        val subtotal = roundCurrency(
            items.sumOf { max(0.0, it.quantity) * max(0.0, it.unitPrice) }
        )
        val clampedDiscount = roundCurrency(discount.coerceIn(0.0, subtotal))
        val taxableAmount = roundCurrency(max(0.0, subtotal - clampedDiscount))
        val clampedGst = gstPercent.coerceIn(0.0, 100.0)
        val tax = roundCurrency(taxableAmount * clampedGst / 100.0)
        val grandTotal = roundCurrency(taxableAmount + tax)
        return InvoiceTotals(
            subtotal = subtotal,
            taxableAmount = taxableAmount,
            tax = tax,
            grandTotal = grandTotal,
        )
    }

    fun formatInvoiceNumber(prefix: String, seq: Long): String {
        val cleanPrefix = prefix.trim().uppercase(Locale.US).filter { it.isLetterOrDigit() }.ifBlank { "INV" }
        val year = Calendar.getInstance().get(Calendar.YEAR)
        return "$cleanPrefix-$year-${seq.toString().padStart(4, '0')}"
    }

    fun buildSearchTokens(invoiceNumber: String, customerName: String, customerPhone: String): List<String> {
        val tokens = linkedSetOf<String>()
        val rawSources = listOf(invoiceNumber, customerName, customerPhone)
        rawSources.forEach { src ->
            val cleaned = src.trim().lowercase(Locale.US)
            if (cleaned.isNotEmpty()) {
                cleaned.split(Regex("[\\s,\\-/]+"))
                    .filter { it.isNotBlank() }
                    .forEach { word ->
                        var current = ""
                        word.take(12).forEach { ch ->
                            current += ch
                            if (current.length >= 2) tokens.add(current)
                        }
                    }
            }
        }
        return tokens.take(55)
    }
}

object FormatUtils {
    private val dateFormatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    private val shortDateFormatter = SimpleDateFormat("dd/MM/yy", Locale.getDefault())

    fun formatCurrency(amount: Double, symbol: String = "₹"): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "$symbol${nf.format(InvoiceMath.roundCurrency(amount))}"
    }

    fun formatCompactCurrency(amount: Double, symbol: String = "₹"): String {
        return when {
            amount >= 1_000_000 -> "$symbol${String.format(Locale.US, "%.1fM", amount / 1_000_000)}"
            amount >= 10_000 -> "$symbol${String.format(Locale.US, "%.1fK", amount / 1_000)}"
            else -> formatCurrency(amount, symbol)
        }
    }

    fun formatQuantity(qty: Double): String {
        return if (qty % 1.0 == 0.0) qty.toInt().toString()
        else String.format(Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')
    }

    fun formatDate(date: Date?): String {
        if (date == null) return "—"
        return synchronized(dateFormatter) { dateFormatter.format(date) }
    }

    fun formatShortDate(date: Date?): String {
        if (date == null) return "—"
        return synchronized(shortDateFormatter) { shortDateFormatter.format(date) }
    }
}
