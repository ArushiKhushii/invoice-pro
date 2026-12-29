package com.invoicepro.pdf

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.invoicepro.data.model.Invoice
import com.invoicepro.utils.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

object PdfShareHelper {
    private const val WHATSAPP_PACKAGE = "com.whatsapp"
    private const val WHATSAPP_BUSINESS_PACKAGE = "com.whatsapp.w4b"

    fun getPdfContentUri(context: Context, pdfFile: File): Uri {
        val authority = "${context.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, pdfFile)
    }

    /**
     * Renders PDF pages into bitmaps for crisp in-app Invoice Preview.
     */
    suspend fun renderPdfPages(pdfFile: File, targetWidthPx: Int = 1080): List<Bitmap> =
        withContext(Dispatchers.IO) {
            val bitmaps = mutableListOf<Bitmap>()
            var pfd: ParcelFileDescriptor? = null
            var renderer: PdfRenderer? = null
            try {
                pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
                renderer = PdfRenderer(pfd)
                for (i in 0 until renderer.pageCount) {
                    val page = renderer.openPage(i)
                    val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(
                        targetWidthPx,
                        (page.height * scale).toInt().coerceAtLeast(1),
                        Bitmap.Config.ARGB_8888,
                    )
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    page.close()
                    bitmaps.add(bmp)
                }
            } finally {
                runCatching { renderer?.close() }
                runCatching { pfd?.close() }
            }
            bitmaps
        }

    /**
     * Saves PDF to user-accessible Downloads/InvoicePro via Scoped Storage (zero storage permission needed on API 29+).
     */
    suspend fun savePdfToDownloads(context: Context, pdfFile: File, invoiceNumber: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val safeName = "Invoice_${invoiceNumber.replace(Regex("[^A-Za-z0-9_\\-]"), "_")}.pdf"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/InvoicePro")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("Could not create file in Downloads.")
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(pdfFile).use { input -> input.copyTo(out) }
                    } ?: error("Failed to write PDF bytes.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Downloads/InvoicePro/$safeName"
                } else {
                    val dir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),
                        "InvoicePro"
                    ).apply { mkdirs() }
                    val dest = File(dir, safeName)
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(dest).use { out -> input.copyTo(out) }
                    }
                    dest.absolutePath
                }
            }
        }

    /**
     * Opens the Android Sharesheet with application/pdf MIME type and FileProvider content URI.
     */
    fun sharePdfViaSharesheet(context: Context, pdfFile: File, invoice: Invoice) {
        val uri = getPdfContentUri(context, pdfFile)
        val message = "Invoice #${invoice.invoiceNumber} from ${invoice.businessName.ifBlank { "InvoicePro" }} — " +
            "Total: ${FormatUtils.formatCurrency(invoice.grandTotal, invoice.currencySymbol)}"

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Invoice #${invoice.invoiceNumber}")
            putExtra(Intent.EXTRA_TEXT, message)
            clipData = ClipData.newRawUri("Invoice PDF", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Share Invoice PDF").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    /**
     * Sends the actual PDF file (application/pdf MIME type) directly to WhatsApp or WhatsApp Business.
     * Falls back to Android Sharesheet if neither WhatsApp app is installed.
     */
    fun sharePdfViaWhatsApp(context: Context, pdfFile: File, invoice: Invoice): Boolean {
        val pm = context.packageManager
        val targetPkg = listOf(WHATSAPP_PACKAGE, WHATSAPP_BUSINESS_PACKAGE)
            .firstOrNull { isPackageInstalled(pm, it) }

        if (targetPkg == null) {
            sharePdfViaSharesheet(context, pdfFile, invoice)
            return false
        }

        val uri = getPdfContentUri(context, pdfFile)
        val message = "Hello ${invoice.customerName},\nPlease find attached Invoice #${invoice.invoiceNumber} " +
            "for ${FormatUtils.formatCurrency(invoice.grandTotal, invoice.currencySymbol)}.\nThank you!"

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            setPackage(targetPkg)
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, message)
            clipData = ClipData.newRawUri("Invoice PDF", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        // Format phone number digits for direct WhatsApp jid targeting if available
        val cleanPhone = invoice.customerPhone.filter { it.isDigit() }
        if (cleanPhone.length >= 10) {
            val jidPhone = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
            intent.putExtra("jid", "$jidPhone@s.whatsapp.net")
        }

        context.grantUriPermission(targetPkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            sharePdfViaSharesheet(context, pdfFile, invoice)
            false
        }
    }

    private fun isPackageInstalled(pm: PackageManager, pkg: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
            true
        }.getOrDefault(false)
    }
}
