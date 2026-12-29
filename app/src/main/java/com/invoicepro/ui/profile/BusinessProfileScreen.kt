package com.invoicepro.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import android.util.Patterns
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMono
import com.invoicepro.data.firebase.friendlyFirestoreMessage
import com.invoicepro.data.model.UiState
import com.invoicepro.data.model.UserProfile
import com.invoicepro.ui.components.ErrorBanner
import com.invoicepro.utils.ImageUtils
import com.invoicepro.utils.InvoiceMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BusinessProfileScreen(
    profileState: UiState<UserProfile?>,
    onSaveProfile: (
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
    ) -> Unit,
    onOpenSettings: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = (profileState as? UiState.Success)?.data

    var initialized by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(true) }
    var businessName by remember { mutableStateOf("") }
    var ownerName by remember { mutableStateOf("") }
    var businessAddress by remember { mutableStateOf("") }
    var businessPhone by remember { mutableStateOf("") }
    var businessEmail by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }
    var invoicePrefix by remember { mutableStateOf("INV") }
    var currencySymbol by remember { mutableStateOf("₹") }
    var logoBase64 by remember { mutableStateOf<String?>(null) }

    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(profile) {
        if (profile != null && !initialized) {
            businessName = profile.businessName
            ownerName = profile.ownerName.ifBlank { profile.name }
            businessAddress = profile.businessAddress
            businessPhone = profile.businessPhone
            businessEmail = profile.businessEmail.ifBlank { profile.email }
            gstin = profile.gstin
            invoicePrefix = profile.invoicePrefix.ifBlank { "INV" }
            currencySymbol = profile.currencySymbol.ifBlank { "₹" }
            logoBase64 = profile.logoBase64?.takeIf { it.isNotBlank() }
            isEditing = !profile.isBusinessComplete
            initialized = true
        }
    }

    val logoBitmap = remember(logoBase64) { ImageUtils.decodeBase64Bitmap(logoBase64) }

    // Zero-permission Android Photo Picker (Play Policy compliant!)
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    ImageUtils.uriToCompressedBase64(context, uri)
                }
                if (encoded != null) {
                    logoBase64 = encoded
                    isEditing = true
                } else {
                    errorMsg = "Could not process selected image. Please pick a smaller image."
                }
            }
        }
    }

    val currencies = listOf("₹", "$", "€", "£", "AED ")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.profile_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Shown automatically on all new invoices & PDFs",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    if (!isEditing) {
                        IconButton(
                            onClick = { isEditing = true },
                            modifier = Modifier.testTag("edit_profile_button"),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit business profile")
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("profile_settings_button"),
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                }
            }

            if (profileState is UiState.Loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
                return@Column
            }

            if (profileState is UiState.Error) {
                ErrorBanner(message = profileState.message)
            }

            if (errorMsg != null) {
                ErrorBanner(message = errorMsg!!)
            }

            // Business Logo Picker Card
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap.asImageBitmap(),
                                contentDescription = "Business logo",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Business,
                                contentDescription = "No business logo",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (businessName.isNotBlank()) businessName else "Business Logo",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Stored securely & embedded in every generated A4 PDF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("upload_logo_button"),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (logoBase64 == null) stringResource(R.string.profile_upload_logo)
                                    else stringResource(R.string.profile_change_logo),
                                )
                            }
                            if (logoBase64 != null && isEditing) {
                                IconButton(
                                    onClick = { logoBase64 = null },
                                    modifier = Modifier.testTag("remove_logo_button"),
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.profile_remove_logo),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Form Card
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
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Company Details",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = businessName,
                        onValueChange = { businessName = it },
                        label = { Text("Business Name *") },
                        leadingIcon = { Icon(Icons.Rounded.Business, contentDescription = null) },
                        enabled = isEditing,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_name_input"),
                    )
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("Owner Name") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        enabled = isEditing,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("owner_name_input"),
                    )
                    OutlinedTextField(
                        value = businessPhone,
                        onValueChange = { businessPhone = it },
                        label = { Text("Phone Number *") },
                        leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        enabled = isEditing,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_phone_input"),
                    )
                    OutlinedTextField(
                        value = businessEmail,
                        onValueChange = { businessEmail = it },
                        label = { Text("Business Email") },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        enabled = isEditing,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_email_input"),
                    )
                    OutlinedTextField(
                        value = businessAddress,
                        onValueChange = { businessAddress = it },
                        label = { Text("Business Address") },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                        enabled = isEditing,
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_address_input"),
                    )
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(15) },
                        label = { Text("GSTIN (Optional)") },
                        placeholder = { Text("15-character GSTIN") },
                        supportingText = {
                            if (gstin.isNotBlank() && gstin.length != 15) {
                                Text("Standard GSTIN is 15 alphanumeric characters (${gstin.length}/15)")
                            }
                        },
                        isError = gstin.isNotBlank() && gstin.length != 15,
                        leadingIcon = { Icon(Icons.Rounded.Receipt, contentDescription = null) },
                        enabled = isEditing,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("business_gstin_input"),
                    )

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Invoice Preferences",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = invoicePrefix,
                        onValueChange = { invoicePrefix = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(8) },
                        label = { Text("Invoice Number Prefix") },
                        placeholder = { Text("INV") },
                        supportingText = {
                            val seq = profile?.nextInvoiceSeq ?: 1L
                            Text("Next invoice: ${com.invoicepro.utils.InvoiceMath.formatInvoiceNumber(invoicePrefix, seq)}")
                        },
                        leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null) },
                        enabled = isEditing,
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("invoice_prefix_input"),
                    )
                    Text(
                        text = "Currency",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        currencies.forEach { sym ->
                            FilterChip(
                                selected = currencySymbol == sym,
                                onClick = { if (isEditing) currencySymbol = sym },
                                enabled = isEditing,
                                label = { Text(sym.trim()) },
                                modifier = Modifier.testTag("currency_chip_${sym.trim()}"),
                            )
                        }
                    }
                }
            }

            // Live Invoice Letterhead Preview
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("letterhead_preview_card"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "LIVE PDF LETTERHEAD PREVIEW",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (logoBitmap != null) {
                                    Image(
                                        bitmap = logoBitmap.asImageBitmap(),
                                        contentDescription = "Letterhead logo preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Business,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = businessName.ifBlank { "Your Business Name" },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (businessAddress.isNotBlank()) {
                                    Text(
                                        text = businessAddress.replace("\n", ", "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                val contact = listOf(businessPhone, businessEmail)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (contact.isNotBlank()) {
                                    Text(
                                        text = contact,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                                if (gstin.isNotBlank()) {
                                    Text(
                                        text = "GSTIN: $gstin",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "TAX INVOICE",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "#${InvoiceMath.formatInvoiceNumber(invoicePrefix, profile?.nextInvoiceSeq ?: 1L)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (isEditing) {
                Button(
                    onClick = {
                        if (businessName.isBlank()) {
                            errorMsg = "Please enter your business name."
                            return@Button
                        }
                        if (businessPhone.isBlank()) {
                            errorMsg = "Please enter your business phone number."
                            return@Button
                        }
                        if (businessEmail.isNotBlank() && !Patterns.EMAIL_ADDRESS.matcher(businessEmail.trim()).matches()) {
                            errorMsg = "Please enter a valid business email address."
                            return@Button
                        }
                        if (gstin.isNotBlank() && gstin.length != 15) {
                            errorMsg = "GSTIN must be 15 alphanumeric characters (or leave blank)."
                            return@Button
                        }
                        errorMsg = null
                        isSaving = true
                        onSaveProfile(
                            businessName,
                            ownerName,
                            businessAddress,
                            businessPhone,
                            businessEmail,
                            gstin,
                            invoicePrefix,
                            currencySymbol,
                            logoBase64,
                        ) { res ->
                            isSaving = false
                            res.onSuccess {
                                isEditing = false
                                onShowMessage("Business profile saved!")
                            }.onFailure {
                                errorMsg = friendlyFirestoreMessage(it)
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("save_business_profile_button"),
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
                        Text(stringResource(R.string.profile_save), style = MaterialTheme.typography.titleMedium)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = { isEditing = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("switch_edit_profile_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Edit Business Profile")
                }
            }

            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .height(48.dp)
                    .testTag("open_settings_link"),
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("App Settings, Theme & Account")
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
