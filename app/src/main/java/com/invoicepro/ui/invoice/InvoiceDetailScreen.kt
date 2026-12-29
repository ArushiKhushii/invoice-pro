package com.invoicepro.ui.invoice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.PaidGreen
import com.invoicepro.data.firebase.friendlyFirestoreMessage
import com.invoicepro.data.model.Invoice
import com.invoicepro.data.model.PaymentStatus
import com.invoicepro.data.model.UiState
import com.invoicepro.pdf.InvoicePdfGenerator
import com.invoicepro.pdf.PdfShareHelper
import com.invoicepro.ui.components.ErrorBanner
import com.invoicepro.ui.components.StatusPill
import com.invoicepro.utils.FormatUtils
import com.invoicepro.utils.InvoiceMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun InvoiceDetailScreen(
    invoiceState: UiState<Invoice?>,
    logoBase64: String?,
    onBack: () -> Unit,
    onEdit: (Invoice) -> Unit,
    onPreviewPdf: (Invoice) -> Unit,
    onUpdateStatus: (String, PaymentStatus, (Result<Unit>) -> Unit) -> Unit,
    onDelete: (String, (Result<Unit>) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isBusy by remember { mutableStateOf(false) }

    val invoice = (invoiceState as? UiState.Success)?.data

    if (showDeleteDialog && invoice != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.invoice_delete_title)) },
            text = { Text(stringResource(R.string.invoice_delete_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        isBusy = true
                        onDelete(invoice.id) { res ->
                            isBusy = false
                            res.onSuccess {
                                onShowMessage("Invoice deleted.")
                                onBack()
                            }.onFailure { err ->
                                onShowMessage(friendlyFirestoreMessage(err))
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_delete_invoice_button"),
                ) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 700.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("detail_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = invoice?.invoiceNumber ?: "Invoice Details",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    invoice?.let {
                        Text(
                            text = "Issued ${FormatUtils.formatDate(it.invoiceDate?.toDate())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (invoice != null) {
                    IconButton(
                        onClick = { onEdit(invoice) },
                        modifier = Modifier.testTag("detail_edit_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit invoice")
                    }
                    IconButton(
                        onClick = { showDeleteDialog = true },
                        modifier = Modifier.testTag("detail_delete_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = "Delete invoice",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            when (invoiceState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }
                }
                is UiState.Error -> {
                    ErrorBanner(message = invoiceState.message)
                }
                is UiState.Success -> {
                    if (invoice == null) {
                        ErrorBanner(message = "Invoice not found or was deleted.")
                        return@Column
                    }
                    val sym = invoice.currencySymbol

                    // Total & Status Hero Card
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Grand Total",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                StatusPill(status = invoice.statusEnum)
                            }
                            Text(
                                text = FormatUtils.formatCurrency(invoice.grandTotal, sym),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "Due ${FormatUtils.formatDate(invoice.dueDate?.toDate())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(
                                text = "Update Payment Status",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PaymentStatus.entries.forEach { st ->
                                    FilterChip(
                                        selected = invoice.statusEnum == st,
                                        enabled = !isBusy,
                                        onClick = {
                                            if (invoice.statusEnum != st) {
                                                isBusy = true
                                                onUpdateStatus(invoice.id, st) { res ->
                                                    isBusy = false
                                                    res.onSuccess { onShowMessage("Marked as ${st.label}") }
                                                        .onFailure { err -> onShowMessage(friendlyFirestoreMessage(err)) }
                                                }
                                            }
                                        },
                                        label = { Text(st.label) },
                                        modifier = Modifier.testTag("detail_status_chip_${st.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                    }

                    // Primary PDF Actions (NO ads near sharing!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onPreviewPdf(invoice) },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("detail_preview_pdf_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Preview PDF")
                        }
                        Button(
                            onClick = {
                                isBusy = true
                                scope.launch {
                                    val result = runCatching {
                                        withContext(Dispatchers.IO) {
                                            InvoicePdfGenerator.generateInvoicePdf(context, invoice, logoBase64)
                                        }
                                    }
                                    isBusy = false
                                    result.onSuccess { file ->
                                        val openedWa = PdfShareHelper.sharePdfViaWhatsApp(context, file, invoice)
                                        if (!openedWa) {
                                            onShowMessage("WhatsApp not found — opened Sharesheet with PDF.")
                                        }
                                    }.onFailure {
                                        onShowMessage("Failed to generate PDF: ${it.localizedMessage}")
                                    }
                                }
                            },
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = PaidGreen),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("detail_whatsapp_pdf_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("WhatsApp")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                isBusy = true
                                scope.launch {
                                    val saveRes = runCatching {
                                        val file = withContext(Dispatchers.IO) {
                                            InvoicePdfGenerator.generateInvoicePdf(context, invoice, logoBase64)
                                        }
                                        PdfShareHelper.savePdfToDownloads(context, file, invoice.invoiceNumber).getOrThrow()
                                    }
                                    isBusy = false
                                    saveRes.onSuccess { location ->
                                        onShowMessage("Saved to $location")
                                    }.onFailure {
                                        onShowMessage("Save failed: ${it.localizedMessage}")
                                    }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_download_pdf_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download")
                        }
                        OutlinedButton(
                            onClick = {
                                isBusy = true
                                scope.launch {
                                    val genRes = runCatching {
                                        withContext(Dispatchers.IO) {
                                            InvoicePdfGenerator.generateInvoicePdf(context, invoice, logoBase64)
                                        }
                                    }
                                    isBusy = false
                                    genRes.onSuccess { file ->
                                        PdfShareHelper.sharePdfViaSharesheet(context, file, invoice)
                                    }.onFailure {
                                        onShowMessage("Share failed: ${it.localizedMessage}")
                                    }
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_share_pdf_button"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share PDF")
                        }
                    }

                    // Customer Details
                    DetailCard(title = "Billed To") {
                        Text(
                            text = invoice.customerName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (invoice.customerPhone.isNotBlank()) {
                            Text(invoice.customerPhone, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (invoice.customerEmail.isNotBlank()) {
                            Text(invoice.customerEmail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (invoice.customerAddress.isNotBlank()) {
                            Text(invoice.customerAddress, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    // Line Items Table
                    DetailCard(title = "Items (${invoice.items.size})") {
                        invoice.items.forEachIndexed { idx, item ->
                            val lineTotal = if (item.lineTotal > 0.0) item.lineTotal
                            else InvoiceMath.roundCurrency(item.quantity * item.unitPrice)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (item.description.isNotBlank()) {
                                        Text(
                                            text = item.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = "${FormatUtils.formatQuantity(item.quantity)} × ${FormatUtils.formatCurrency(item.unitPrice, sym)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = FormatUtils.formatCurrency(lineTotal, sym),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            if (idx < invoice.items.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 6.dp),
                            color = MaterialTheme.colorScheme.outline,
                        )
                        DetailAmountLine("Subtotal", FormatUtils.formatCurrency(invoice.subtotal, sym))
                        if (invoice.discount > 0.0) {
                            DetailAmountLine("Discount", "- ${FormatUtils.formatCurrency(invoice.discount, sym)}")
                        }
                        DetailAmountLine("GST (${FormatUtils.formatQuantity(invoice.gstPercent)}%)", FormatUtils.formatCurrency(invoice.tax, sym))
                        DetailAmountLine(
                            "Grand Total",
                            FormatUtils.formatCurrency(invoice.grandTotal, sym),
                            bold = true,
                        )
                    }

                    if (invoice.notes.isNotBlank()) {
                        DetailCard(title = "Notes & Terms") {
                            Text(
                                text = invoice.notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun DetailAmountLine(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium)
                .copy(fontFamily = JetBrainsMono, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium),
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
