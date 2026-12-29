package com.invoicepro.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.withTranslation
import com.invoicepro.data.model.Invoice
import com.invoicepro.data.model.PaymentStatus
import com.invoicepro.utils.FormatUtils
import com.invoicepro.utils.ImageUtils
import com.invoicepro.utils.InvoiceMath
import java.io.File
import java.io.FileOutputStream

/**
 * Generates a clean, print-friendly A4 (595 x 842 pt) PDF invoice locally using Android PdfDocument.
 */
object InvoicePdfGenerator {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN * 2

    private val BRAND_INDIGO = Color.parseColor("#271E7B")
    private val BRAND_PURPLE = Color.parseColor("#4F2DC9")
    private val SOFT_BG = Color.parseColor("#F5F3FF")
    private val TABLE_HEADER_BG = Color.parseColor("#271E7B")
    private val ZEBRA_BG = Color.parseColor("#FAF9FE")
    private val BORDER_COLOR = Color.parseColor("#E2DFEF")
    private val TEXT_DARK = Color.parseColor("#14112E")
    private val TEXT_MUTED = Color.parseColor("#646082")
    private val PAID_BG = Color.parseColor("#D1FAE5")
    private val PAID_FG = Color.parseColor("#047857")
    private val PENDING_BG = Color.parseColor("#FEF3C7")
    private val PENDING_FG = Color.parseColor("#B45309")
    private val OVERDUE_BG = Color.parseColor("#FFE4E6")
    private val OVERDUE_FG = Color.parseColor("#BE123C")

    fun generateInvoicePdf(
        context: Context,
        invoice: Invoice,
        logoBase64: String? = null,
    ): File {
        val cacheDir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val safeName = invoice.invoiceNumber.replace(Regex("[^A-Za-z0-9_\\-]"), "_")
        val outputFile = File(cacheDir, "Invoice_${safeName}.pdf")

        val pdf = PdfDocument()
        val logoBitmap = ImageUtils.decodeBase64Bitmap(logoBase64)

        var pageNumber = 1
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        var page = pdf.startPage(pageInfo)
        var canvas = page.canvas

        var y = drawHeader(canvas, invoice, logoBitmap)
        y = drawPartiesAndMeta(canvas, invoice, y)
        y = drawTableHeader(canvas, y)

        val items = invoice.items
        items.forEachIndexed { index, item ->
            val descLinesHeight = measureTextHeight(
                text = if (item.description.isBlank()) item.name else "${item.name}\n${item.description}",
                width = 235f,
                textSize = 9.5f,
            )
            val rowHeight = maxOf(28f, descLinesHeight + 14f)

            if (y + rowHeight > PAGE_HEIGHT - 170f) {
                drawFooter(canvas, invoice, pageNumber)
                pdf.finishPage(page)
                pageNumber++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                page = pdf.startPage(pageInfo)
                canvas = page.canvas
                y = MARGIN
                drawBrandAccentBar(canvas)
                y += 16f
                y = drawTableHeader(canvas, y)
            }

            // Zebra row fill
            if (index % 2 == 1) {
                val rowBg = Paint().apply { color = ZEBRA_BG }
                canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + rowHeight, rowBg)
            }

            val rowLine = Paint().apply {
                color = BORDER_COLOR
                strokeWidth = 0.6f
            }
            canvas.drawLine(MARGIN, y + rowHeight, PAGE_WIDTH - MARGIN, y + rowHeight, rowLine)

            // Index
            val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_DARK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            canvas.drawText((index + 1).toString(), MARGIN + 8f, y + 17f, cellPaint)

            // Name + description
            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_DARK
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            drawWrappedText(canvas, item.name, MARGIN + 34f, y + 7f, 235f, namePaint, maxLines = 2)
            if (item.description.isNotBlank()) {
                val descPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = TEXT_MUTED
                    textSize = 8.2f
                }
                val nameH = measureTextHeight(item.name, 235f, 9.5f)
                drawWrappedText(canvas, item.description, MARGIN + 34f, y + 7f + nameH + 1f, 235f, descPaint, maxLines = 3)
            }

            // Qty (right-aligned)
            cellPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                FormatUtils.formatQuantity(item.quantity),
                MARGIN + 335f,
                y + 17f,
                cellPaint,
            )

            // Unit price
            canvas.drawText(
                FormatUtils.formatCurrency(item.unitPrice, invoice.currencySymbol),
                MARGIN + 420f,
                y + 17f,
                cellPaint,
            )

            // Total
            val totalPaint = Paint(cellPaint).apply {
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val lineTotal = if (item.lineTotal > 0.0) item.lineTotal
            else InvoiceMath.roundCurrency(item.quantity * item.unitPrice)
            canvas.drawText(
                FormatUtils.formatCurrency(lineTotal, invoice.currencySymbol),
                PAGE_WIDTH - MARGIN - 10f,
                y + 17f,
                totalPaint,
            )

            y += rowHeight
        }

        // Totals section — start new page if cramped
        if (y + 175f > PAGE_HEIGHT - 60f) {
            drawFooter(canvas, invoice, pageNumber)
            pdf.finishPage(page)
            pageNumber++
            pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            page = pdf.startPage(pageInfo)
            canvas = page.canvas
            drawBrandAccentBar(canvas)
            y = MARGIN + 24f
        }

        drawTotalsAndNotes(canvas, invoice, y + 18f)
        drawFooter(canvas, invoice, pageNumber)
        pdf.finishPage(page)

        logoBitmap?.recycle()
        FileOutputStream(outputFile).use { fos ->
            pdf.writeTo(fos)
        }
        pdf.close()
        return outputFile
    }

    private fun drawBrandAccentBar(canvas: Canvas) {
        val barPaint = Paint().apply { color = BRAND_INDIGO }
        canvas.drawRect(0f, 0f, PAGE_WIDTH * 0.65f, 8f, barPaint)
        barPaint.color = BRAND_PURPLE
        canvas.drawRect(PAGE_WIDTH * 0.65f, 0f, PAGE_WIDTH.toFloat(), 8f, barPaint)
    }

    private fun drawHeader(canvas: Canvas, invoice: Invoice, logoBitmap: Bitmap?): Float {
        drawBrandAccentBar(canvas)
        val topY = 30f
        var textStartX = MARGIN

        if (logoBitmap != null) {
            val dest = RectF(MARGIN, topY, MARGIN + 52f, topY + 52f)
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER_COLOR
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
            val src = Rect(0, 0, logoBitmap.width, logoBitmap.height)
            canvas.drawBitmap(logoBitmap, src, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawRoundRect(dest, 4f, 4f, border)
            textStartX = MARGIN + 64f
        }

        val businessTitle = invoice.businessName.ifBlank { "InvoicePro Business" }
        val bizPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(businessTitle.take(36), textStartX, topY + 18f, bizPaint)

        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 9f
        }
        var bizY = topY + 32f
        if (invoice.businessAddress.isNotBlank()) {
            canvas.drawText(invoice.businessAddress.replace("\n", ", ").take(65), textStartX, bizY, detailPaint)
            bizY += 12f
        }
        val contactLine = listOf(invoice.businessPhone, invoice.businessEmail)
            .filter { it.isNotBlank() }
            .joinToString("  •  ")
        if (contactLine.isNotBlank()) {
            canvas.drawText(contactLine.take(65), textStartX, bizY, detailPaint)
            bizY += 12f
        }
        if (invoice.businessGstin.isNotBlank()) {
            val gstPaint = Paint(detailPaint).apply {
                color = BRAND_INDIGO
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("GSTIN: ${invoice.businessGstin}", textStartX, bizY, gstPaint)
            bizY += 12f
        }

        // Right-aligned INVOICE title + status badge
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND_INDIGO
            textSize = 26f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        canvas.drawText("TAX INVOICE", PAGE_WIDTH - MARGIN, topY + 22f, titlePaint)

        val invNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 10.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("#${invoice.invoiceNumber}", PAGE_WIDTH - MARGIN, topY + 38f, invNumPaint)

        // Status pill
        val status = invoice.statusEnum
        val (badgeBg, badgeFg) = when (status) {
            PaymentStatus.PAID -> PAID_BG to PAID_FG
            PaymentStatus.PENDING -> PENDING_BG to PENDING_FG
            PaymentStatus.OVERDUE -> OVERDUE_BG to OVERDUE_FG
        }
        val badgeText = status.name
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgeFg
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val badgeW = badgePaint.measureText(badgeText) + 22f
        val badgeRect = RectF(PAGE_WIDTH - MARGIN - badgeW, topY + 46f, PAGE_WIDTH - MARGIN, topY + 64f)
        canvas.drawRoundRect(badgeRect, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = badgeBg })
        canvas.drawText(badgeText, badgeRect.centerX(), badgeRect.centerY() + 3f, badgePaint)

        val dividerY = maxOf(bizY, topY + 72f) + 12f
        val divPaint = Paint().apply {
            color = BORDER_COLOR
            strokeWidth = 1f
        }
        canvas.drawLine(MARGIN, dividerY, PAGE_WIDTH - MARGIN, dividerY, divPaint)
        return dividerY + 18f
    }

    private fun drawPartiesAndMeta(canvas: Canvas, invoice: Invoice, startY: Float): Float {
        // Left: BILL TO
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND_PURPLE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("BILL TO", MARGIN, startY, labelPaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(invoice.customerName.take(40), MARGIN, startY + 18f, namePaint)

        val detailPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 9.2f
        }
        var leftY = startY + 28f
        if (invoice.customerAddress.isNotBlank()) {
            val h = drawWrappedText(canvas, invoice.customerAddress, MARGIN, leftY, 265f, detailPaint, maxLines = 3)
            leftY += h + 3f
        }
        if (invoice.customerPhone.isNotBlank()) {
            canvas.drawText("Phone: ${invoice.customerPhone}", MARGIN, leftY + 9f, detailPaint)
            leftY += 13f
        }
        if (invoice.customerEmail.isNotBlank()) {
            canvas.drawText("Email: ${invoice.customerEmail}", MARGIN, leftY + 9f, detailPaint)
            leftY += 13f
        }

        // Right: Invoice Meta card
        val cardLeft = PAGE_WIDTH - MARGIN - 205f
        val cardRect = RectF(cardLeft, startY - 8f, PAGE_WIDTH - MARGIN, startY + 66f)
        canvas.drawRoundRect(cardRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })

        val metaLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 8.8f
        }
        val metaVal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rows = listOf(
            "Invoice No." to invoice.invoiceNumber,
            "Invoice Date" to FormatUtils.formatDate(invoice.invoiceDate?.toDate()),
            "Due Date" to FormatUtils.formatDate(invoice.dueDate?.toDate()),
        )
        var my = startY + 10f
        rows.forEach { (k, v) ->
            canvas.drawText(k, cardLeft + 12f, my, metaLabel)
            canvas.drawText(v, PAGE_WIDTH - MARGIN - 12f, my, metaVal)
            my += 19f
        }

        return maxOf(leftY, cardRect.bottom) + 20f
    }

    private fun drawTableHeader(canvas: Canvas, startY: Float): Float {
        val h = 28f
        val headerRect = RectF(MARGIN, startY, PAGE_WIDTH - MARGIN, startY + h)
        canvas.drawRoundRect(headerRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TABLE_HEADER_BG })

        val thPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
        }
        canvas.drawText("#", MARGIN + 8f, startY + 18f, thPaint)
        canvas.drawText("ITEM & DESCRIPTION", MARGIN + 34f, startY + 18f, thPaint)
        thPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("QTY", MARGIN + 335f, startY + 18f, thPaint)
        canvas.drawText("RATE", MARGIN + 420f, startY + 18f, thPaint)
        canvas.drawText("AMOUNT", PAGE_WIDTH - MARGIN - 10f, startY + 18f, thPaint)

        return startY + h
    }

    private fun drawTotalsAndNotes(canvas: Canvas, invoice: Invoice, startY: Float) {
        // Notes on the left
        if (invoice.notes.isNotBlank()) {
            val notesTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BRAND_PURPLE
                textSize = 8.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.06f
            }
            canvas.drawText("NOTES & TERMS", MARGIN, startY + 8f, notesTitle)
            val notesPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_MUTED
                textSize = 8.8f
            }
            drawWrappedText(canvas, invoice.notes, MARGIN, startY + 16f, 250f, notesPaint, maxLines = 6)
        }

        // Totals card on the right
        val boxLeft = PAGE_WIDTH - MARGIN - 220f
        var ty = startY + 4f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 9.5f
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK
            textSize = 9.5f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val sym = invoice.currencySymbol
        canvas.drawText("Subtotal", boxLeft + 8f, ty + 10f, labelPaint)
        canvas.drawText(FormatUtils.formatCurrency(invoice.subtotal, sym), PAGE_WIDTH - MARGIN - 8f, ty + 10f, valPaint)
        ty += 20f

        if (invoice.discount > 0.0) {
            canvas.drawText("Discount", boxLeft + 8f, ty + 10f, labelPaint)
            canvas.drawText(
                "- ${FormatUtils.formatCurrency(invoice.discount, sym)}",
                PAGE_WIDTH - MARGIN - 8f,
                ty + 10f,
                Paint(valPaint).apply { color = PAID_FG },
            )
            ty += 20f
        }

        val taxable = InvoiceMath.roundCurrency((invoice.subtotal - invoice.discount).coerceAtLeast(0.0))
        canvas.drawText("Taxable Amount", boxLeft + 8f, ty + 10f, labelPaint)
        canvas.drawText(FormatUtils.formatCurrency(taxable, sym), PAGE_WIDTH - MARGIN - 8f, ty + 10f, valPaint)
        ty += 20f

        canvas.drawText("GST (${FormatUtils.formatQuantity(invoice.gstPercent)}%)", boxLeft + 8f, ty + 10f, labelPaint)
        canvas.drawText(FormatUtils.formatCurrency(invoice.tax, sym), PAGE_WIDTH - MARGIN - 8f, ty + 10f, valPaint)
        ty += 26f

        // Grand Total Banner
        val grandRect = RectF(boxLeft, ty, PAGE_WIDTH - MARGIN, ty + 36f)
        canvas.drawRoundRect(grandRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BRAND_INDIGO })

        val gtLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val gtVal = Paint(gtLabel).apply {
            textSize = 13.5f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("GRAND TOTAL", boxLeft + 12f, grandRect.centerY() + 4f, gtLabel)
        canvas.drawText(FormatUtils.formatCurrency(invoice.grandTotal, sym), PAGE_WIDTH - MARGIN - 12f, grandRect.centerY() + 5f, gtVal)

        // Signature / Authorized line
        val sigY = ty + 72f
        val linePaint = Paint().apply { color = BORDER_COLOR; strokeWidth = 0.8f }
        canvas.drawLine(PAGE_WIDTH - MARGIN - 160f, sigY, PAGE_WIDTH - MARGIN, sigY, linePaint)
        val sigText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 8.2f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Authorized Signatory", PAGE_WIDTH - MARGIN - 80f, sigY + 12f, sigText)
    }

    private fun drawFooter(canvas: Canvas, invoice: Invoice, pageNumber: Int) {
        val footerLineY = PAGE_HEIGHT - 44f
        canvas.drawLine(MARGIN, footerLineY, PAGE_WIDTH - MARGIN, footerLineY, Paint().apply {
            color = BORDER_COLOR
            strokeWidth = 0.6f
        })
        val thankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BRAND_INDIGO
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Thank you for your business!", MARGIN, footerLineY + 16f, thankPaint)

        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_MUTED
            textSize = 8f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("Generated with InvoicePro  •  Page $pageNumber  •  #${invoice.invoiceNumber}", PAGE_WIDTH - MARGIN, footerLineY + 16f, metaPaint)
    }

    private fun measureTextHeight(text: String, width: Float, textSize: Float): Float {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.textSize = textSize }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, width.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .build()
        return layout.height.toFloat()
    }

    private fun drawWrappedText(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        width: Float,
        paint: TextPaint,
        maxLines: Int,
    ): Float {
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .build()
        canvas.withTranslation(x, y) {
            layout.draw(this)
        }
        return layout.height.toFloat()
    }
}
