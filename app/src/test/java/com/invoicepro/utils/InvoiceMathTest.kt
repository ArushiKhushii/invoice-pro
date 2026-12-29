package com.invoicepro.utils

import com.invoicepro.data.model.InvoiceItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoiceMathTest {
    @Test
    fun computeTotals_calculatesSubtotalDiscountGstAndGrandTotal() {
        val items = listOf(
            InvoiceItem(name = "Design", quantity = 2.0, unitPrice = 1500.0),
            InvoiceItem(name = "Hosting", quantity = 1.0, unitPrice = 2000.0),
        )
        // Subtotal = 5000, Discount = 500 -> Taxable = 4500, GST 18% = 810, Total = 5310
        val totals = InvoiceMath.computeTotals(items, discount = 500.0, gstPercent = 18.0)
        assertEquals(5000.0, totals.subtotal, 0.001)
        assertEquals(4500.0, totals.taxableAmount, 0.001)
        assertEquals(810.0, totals.tax, 0.001)
        assertEquals(5310.0, totals.grandTotal, 0.001)
    }

    @Test
    fun computeTotals_clampsDiscountToSubtotal() {
        val items = listOf(InvoiceItem(name = "Item", quantity = 1.0, unitPrice = 100.0))
        val totals = InvoiceMath.computeTotals(items, discount = 250.0, gstPercent = 18.0)
        assertEquals(0.0, totals.taxableAmount, 0.001)
        assertEquals(0.0, totals.tax, 0.001)
        assertEquals(0.0, totals.grandTotal, 0.001)
    }

    @Test
    fun formatInvoiceNumber_padsSequenceAndNormalizesPrefix() {
        val num = InvoiceMath.formatInvoiceNumber("pro-1", 42L)
        assertTrue(num.startsWith("PRO1-"))
        assertTrue(num.endsWith("-0042"))
    }
}
