package com.invoicepro.ui.invoice

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import android.util.Patterns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMono
import com.invoicepro.data.firebase.friendlyFirestoreMessage
import com.invoicepro.data.model.Invoice
import com.invoicepro.data.model.InvoiceItem
import com.invoicepro.data.model.PaymentStatus
import com.invoicepro.data.model.UserProfile
import com.invoicepro.ui.components.ErrorBanner
import com.invoicepro.utils.FormatUtils
import com.invoicepro.utils.InvoiceMath
import java.util.Calendar
import java.util.Date

private data class DraftLineItem(
    val id: Int,
    var name: String = "",
    var description: String = "",
    var quantity: String = "1",
    var unitPrice: String = "",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateEditInvoiceScreen(
    existingInvoice: Invoice?,
    userProfile: UserProfile?,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onSaveNew: (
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
    ) -> Unit,
    onUpdateExisting: (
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
    ) -> Unit,
    onSavedNavigateToDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isEditMode = existingInvoice != null
    val currency = existingInvoice?.currencySymbol?.ifBlank { null }
        ?: userProfile?.currencySymbol?.ifBlank { "₹" }
        ?: "₹"
    val previewInvoiceNumber = existingInvoice?.invoiceNumber
        ?: InvoiceMath.formatInvoiceNumber(
            userProfile?.invoicePrefix ?: "INV",
            userProfile?.nextInvoiceSeq ?: 1L,
        )

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerEmail by remember { mutableStateOf("") }
    var customerAddress by remember { mutableStateOf("") }
    var invoiceDate by remember { mutableStateOf(Date()) }
    var dueDate by remember {
        mutableStateOf(
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 14) }.time
        )
    }
    var discountInput by remember { mutableStateOf("0") }
    var gstInput by remember { mutableStateOf("18") }
    var paymentStatus by remember { mutableStateOf(PaymentStatus.PENDING) }
    var notes by remember { mutableStateOf("Payment due within 14 days. Thank you for your business!") }

    var nextItemKey by remember { mutableStateOf(2) }
    val draftItems = remember {
        mutableStateListOf(DraftLineItem(id = 1))
    }

    var initializedForId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(existingInvoice?.id) {
        if (existingInvoice != null && initializedForId != existingInvoice.id) {
            customerName = existingInvoice.customerName
            customerPhone = existingInvoice.customerPhone
            customerEmail = existingInvoice.customerEmail
            customerAddress = existingInvoice.customerAddress
            existingInvoice.invoiceDate?.toDate()?.let { invoiceDate = it }
            existingInvoice.dueDate?.toDate()?.let { dueDate = it }
            discountInput = if (existingInvoice.discount == 0.0) "0" else FormatUtils.formatQuantity(existingInvoice.discount)
            gstInput = FormatUtils.formatQuantity(existingInvoice.gstPercent)
            paymentStatus = existingInvoice.statusEnum
            notes = existingInvoice.notes
            draftItems.clear()
            existingInvoice.items.forEachIndexed { idx, item ->
                draftItems.add(
                    DraftLineItem(
                        id = idx + 1,
                        name = item.name,
                        description = item.description,
                        quantity = FormatUtils.formatQuantity(item.quantity),
                        unitPrice = if (item.unitPrice == 0.0) "" else FormatUtils.formatQuantity(item.unitPrice),
                    )
                )
            }
            if (draftItems.isEmpty()) draftItems.add(DraftLineItem(id = 1))
            nextItemKey = draftItems.size + 1
            initializedForId = existingInvoice.id
        }
    }

    var showInvoiceDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Live calculation
    val computedTotals by remember {
        derivedStateOf {
            val parsedItems = draftItems.map {
                InvoiceItem(
                    name = it.name,
                    description = it.description,
                    quantity = it.quantity.toDoubleOrNull() ?: 0.0,
                    unitPrice = it.unitPrice.toDoubleOrNull() ?: 0.0,
                )
            }
            InvoiceMath.computeTotals(
                items = parsedItems,
                discount = discountInput.toDoubleOrNull() ?: 0.0,
                gstPercent = gstInput.toDoubleOrNull() ?: 0.0,
            )
        }
    }

    if (showInvoiceDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = invoiceDate.time)
        DatePickerDialog(
            onDismissRequest = { showInvoiceDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val newDate = Date(millis)
                            invoiceDate = newDate
                            if (isDueDateBeforeInvoiceDate(newDate, dueDate)) {
                                dueDate = addDaysFrom(newDate, 0)
                            }
                        }
                        showInvoiceDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showInvoiceDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDueDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dueDate.time)
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { dueDate = Date(it) }
                        showDueDatePicker = false
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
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
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("invoice_form_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEditMode) stringResource(R.string.invoice_edit_title)
                        else stringResource(R.string.invoice_create_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (isEditMode) "Editing #$previewInvoiceNumber"
                        else "Auto ID: #$previewInvoiceNumber (never reused)",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (errorMsg != null) {
                ErrorBanner(message = errorMsg!!)
            }

            // Auto-linked Business Profile preview strip
            BillingFromStrip(userProfile = userProfile)

            // Dates & Invoice Status Card
            FormSectionCard(title = "Invoice Info") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DateFieldBox(
                        label = "Invoice Date",
                        date = invoiceDate,
                        onClick = { showInvoiceDatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("invoice_date_picker"),
                    )
                    DateFieldBox(
                        label = "Due Date",
                        date = dueDate,
                        onClick = { showDueDatePicker = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("due_date_picker"),
                    )
                }
                PaymentTermsChipsRow(
                    invoiceDate = invoiceDate,
                    dueDate = dueDate,
                    onSelectDays = { days -> dueDate = addDaysFrom(invoiceDate, days) },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Payment Status",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentStatus.entries.forEach { st ->
                        FilterChip(
                            selected = paymentStatus == st,
                            onClick = { paymentStatus = st },
                            label = { Text(st.label) },
                            modifier = Modifier.testTag("status_chip_${st.name.lowercase()}"),
                        )
                    }
                }
            }

            // Customer Details
            FormSectionCard(title = "Customer Details") {
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Customer Name *") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_name_input"),
                )
                OutlinedTextField(
                    value = customerPhone,
                    onValueChange = { customerPhone = it },
                    label = { Text("Phone Number") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_phone_input"),
                )
                val isCustomerEmailInvalid = customerEmail.isNotBlank() &&
                    !Patterns.EMAIL_ADDRESS.matcher(customerEmail.trim()).matches()
                OutlinedTextField(
                    value = customerEmail,
                    onValueChange = { customerEmail = it },
                    label = { Text("Email Address") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    isError = isCustomerEmailInvalid,
                    supportingText = if (isCustomerEmailInvalid) {
                        { Text("Enter a valid email address") }
                    } else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_email_input"),
                )
                OutlinedTextField(
                    value = customerAddress,
                    onValueChange = { customerAddress = it },
                    label = { Text("Billing Address") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customer_address_input"),
                )
            }

            // Line Items
            FormSectionCard(title = "Products & Services (${draftItems.size})") {
                Column(
                    modifier = Modifier.animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    draftItems.forEachIndexed { index, item ->
                        key(item.id) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "Item #${index + 1}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        val lineVal = InvoiceMath.roundCurrency(
                                            (item.quantity.toDoubleOrNull() ?: 0.0) * (item.unitPrice.toDoubleOrNull() ?: 0.0)
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = FormatUtils.formatCurrency(lineVal, currency),
                                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (draftItems.size > 1) {
                                                IconButton(
                                                    onClick = { draftItems.removeAt(index) },
                                                    modifier = Modifier.testTag("remove_item_$index"),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Remove item",
                                                        tint = MaterialTheme.colorScheme.error,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    OutlinedTextField(
                                        value = item.name,
                                        onValueChange = { draftItems[index] = item.copy(name = it) },
                                        label = { Text("Product / Service Name *") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("item_name_input_$index"),
                                    )
                                    OutlinedTextField(
                                        value = item.description,
                                        onValueChange = { draftItems[index] = item.copy(description = it) },
                                        label = { Text("Description (Optional)") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("item_desc_input_$index"),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        OutlinedTextField(
                                            value = item.quantity,
                                            onValueChange = {
                                                draftItems[index] = item.copy(quantity = sanitizeDecimalInput(it, maxWholeDigits = 6))
                                            },
                                            label = { Text("Qty") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(0.4f)
                                                .testTag("item_qty_input_$index"),
                                        )
                                        OutlinedTextField(
                                            value = item.unitPrice,
                                            onValueChange = {
                                                draftItems[index] = item.copy(unitPrice = sanitizeDecimalInput(it, maxWholeDigits = 9))
                                            },
                                            label = { Text("Unit Price ($currency)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier
                                                .weight(0.6f)
                                                .testTag("item_price_input_$index"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (draftItems.size < 50) {
                                draftItems.add(DraftLineItem(id = nextItemKey++))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_item_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.invoice_add_item))
                    }
                }
            }

            // Discount, GST & Notes
            FormSectionCard(title = "Discount & GST") {
                val rawDiscountVal = discountInput.toDoubleOrNull() ?: 0.0
                val isDiscountOverSubtotal = rawDiscountVal > computedTotals.subtotal && computedTotals.subtotal > 0.0
                val rawGstVal = gstInput.toDoubleOrNull() ?: 0.0
                val isGstOutOfRange = rawGstVal > 100.0
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = discountInput,
                        onValueChange = { discountInput = sanitizeDecimalInput(it, maxWholeDigits = 9) },
                        label = { Text("Discount ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = isDiscountOverSubtotal,
                        supportingText = if (isDiscountOverSubtotal) {
                            { Text("Exceeds subtotal") }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("discount_input"),
                    )
                    OutlinedTextField(
                        value = gstInput,
                        onValueChange = { gstInput = sanitizeDecimalInput(it, maxWholeDigits = 3) },
                        label = { Text("GST %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = isGstOutOfRange,
                        supportingText = if (isGstOutOfRange) {
                            { Text("Max 100%") }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("gst_input"),
                    )
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(listOf("0", "5", "12", "18", "28")) { pct ->
                        FilterChip(
                            selected = gstInput == pct,
                            onClick = { gstInput = pct },
                            label = { Text("$pct% GST") },
                            modifier = Modifier.testTag("gst_preset_$pct"),
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Terms (Optional)") },
                    leadingIcon = { Icon(Icons.Rounded.Notes, contentDescription = null) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invoice_notes_input"),
                )
            }

            // Live Calculation Summary Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SummaryRow("Subtotal", FormatUtils.formatCurrency(computedTotals.subtotal, currency))
                    SummaryRow(
                        "Discount",
                        "- ${FormatUtils.formatCurrency((discountInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, computedTotals.subtotal), currency)}",
                    )
                    SummaryRow("Taxable Amount", FormatUtils.formatCurrency(computedTotals.taxableAmount, currency))
                    SummaryRow("GST (${gstInput.ifBlank { "0" }}%)", FormatUtils.formatCurrency(computedTotals.tax, currency))
                    HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Grand Total",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = FormatUtils.formatCurrency(computedTotals.grandTotal, currency),
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Save button (strictly no ads on this screen!)
            Button(
                onClick = {
                    val trimmedCustomer = customerName.trim()
                    if (trimmedCustomer.isBlank()) {
                        errorMsg = "Please enter the customer's name."
                        return@Button
                    }
                    val trimmedEmail = customerEmail.trim()
                    if (trimmedEmail.isNotBlank() && !Patterns.EMAIL_ADDRESS.matcher(trimmedEmail).matches()) {
                        errorMsg = "Please enter a valid customer email address."
                        return@Button
                    }
                    val parsedItems = draftItems.map {
                        val qty = it.quantity.toDoubleOrNull() ?: 0.0
                        val price = it.unitPrice.toDoubleOrNull() ?: 0.0
                        InvoiceItem(
                            name = it.name.trim(),
                            description = it.description.trim(),
                            quantity = qty,
                            unitPrice = price,
                            lineTotal = InvoiceMath.roundCurrency(qty * price),
                        )
                    }
                    if (parsedItems.any { it.name.isBlank() }) {
                        errorMsg = "Every line item must have a product or service name."
                        return@Button
                    }
                    if (parsedItems.any { it.quantity <= 0.0 }) {
                        errorMsg = "Quantity must be greater than zero for every item."
                        return@Button
                    }
                    if (parsedItems.any { it.unitPrice < 0.0 }) {
                        errorMsg = "Unit price cannot be negative."
                        return@Button
                    }
                    if (isDueDateBeforeInvoiceDate(invoiceDate, dueDate)) {
                        errorMsg = "Due date cannot be before the invoice date."
                        return@Button
                    }
                    val gstRaw = gstInput.toDoubleOrNull() ?: 0.0
                    if (gstRaw < 0.0 || gstRaw > 100.0) {
                        errorMsg = "GST percentage must be between 0% and 100%."
                        return@Button
                    }
                    val discountRaw = discountInput.toDoubleOrNull() ?: 0.0
                    if (discountRaw < 0.0) {
                        errorMsg = "Discount cannot be negative."
                        return@Button
                    }
                    if (discountRaw > computedTotals.subtotal) {
                        errorMsg = "Discount cannot exceed the subtotal."
                        return@Button
                    }
                    val gstVal = gstRaw
                    val discountVal = discountRaw

                    errorMsg = null
                    isSaving = true
                    if (isEditMode && existingInvoice != null) {
                        onUpdateExisting(
                            existingInvoice.id,
                            existingInvoice.invoiceNumber,
                            trimmedCustomer,
                            customerPhone,
                            customerEmail,
                            customerAddress,
                            invoiceDate,
                            dueDate,
                            parsedItems,
                            discountVal,
                            gstVal,
                            paymentStatus,
                            notes,
                        ) { res ->
                            isSaving = false
                            res.onSuccess {
                                onSavedNavigateToDetail(existingInvoice.id)
                            }.onFailure { err ->
                                errorMsg = friendlyFirestoreMessage(err)
                            }
                        }
                    } else {
                        onSaveNew(
                            trimmedCustomer,
                            customerPhone,
                            customerEmail,
                            customerAddress,
                            invoiceDate,
                            dueDate,
                            parsedItems,
                            discountVal,
                            gstVal,
                            paymentStatus,
                            notes,
                        ) { res ->
                            isSaving = false
                            res.onSuccess { created ->
                                onSavedNavigateToDetail(created.id)
                            }.onFailure { err ->
                                errorMsg = friendlyFirestoreMessage(err)
                            }
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_invoice_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isEditMode) stringResource(R.string.invoice_update)
                        else stringResource(R.string.invoice_save),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun DateFieldBox(
    label: String,
    date: Date,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(56.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = FormatUtils.formatDate(date),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
