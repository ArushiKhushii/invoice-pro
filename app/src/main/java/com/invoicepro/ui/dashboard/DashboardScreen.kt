package com.invoicepro.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import com.example.R
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.OverdueRose
import com.example.ui.theme.PaidGreen
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.RoyalPurple
import com.example.ui.theme.VividViolet
import com.invoicepro.ads.AdaptiveBannerAd
import com.invoicepro.data.model.DashboardStats
import com.invoicepro.data.model.Invoice
import com.invoicepro.data.model.UiState
import com.invoicepro.data.model.UserProfile
import com.invoicepro.ui.components.ErrorBanner
import com.invoicepro.ui.components.InvoiceListCard
import com.invoicepro.ui.components.SectionHeader
import com.invoicepro.utils.ImageUtils
import com.invoicepro.utils.FormatUtils

@Composable
fun DashboardScreen(
    userDisplayName: String,
    profileState: UiState<UserProfile?>,
    invoicesState: UiState<List<Invoice>>,
    stats: DashboardStats,
    bootstrapError: String? = null,
    personalizedAds: Boolean,
    onCreateInvoice: () -> Unit,
    onViewAllInvoices: () -> Unit,
    onOpenBusinessProfile: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInvoiceDetail: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val profile = (profileState as? UiState.Success)?.data
    val currency = profile?.currencySymbol?.ifBlank { "₹" } ?: "₹"
    val greetingName = (profile?.ownerName?.ifBlank { null }
        ?: profile?.name?.ifBlank { null }
        ?: userDisplayName.ifBlank { "Business Owner" })
        .split(" ").firstOrNull().orEmpty().ifBlank { "Owner" }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top greeting bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dashboard_welcome_prefix),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = greetingName,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onOpenBusinessProfile,
                            modifier = Modifier.testTag("dashboard_business_profile_icon"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Business,
                                contentDescription = stringResource(R.string.dashboard_business_profile),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("dashboard_settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.settings_title),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Initial profile sync error banner (if offline/error on first login)
            if (bootstrapError != null) {
                item {
                    ErrorBanner(message = bootstrapError, onRetry = onRetry)
                }
            }

            // Hero revenue summary card
            item {
                HeroRevenueCard(
                    totalAmount = stats.totalAmount,
                    totalInvoices = stats.totalInvoices,
                    paidAmount = stats.paidAmount,
                    currency = currency,
                    businessName = profile?.businessName.orEmpty(),
                    onCreateInvoice = onCreateInvoice,
                )
            }

            // KPI Metrics grid (2x2 clean cards)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KpiMetricCard(
                            label = stringResource(R.string.dashboard_total_invoices),
                            value = stats.totalInvoices.toString(),
                            subtitle = "Total issued",
                            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                            iconTint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        KpiMetricCard(
                            label = stringResource(R.string.dashboard_paid),
                            value = stats.paidCount.toString(),
                            subtitle = FormatUtils.formatCompactCurrency(stats.paidAmount, currency),
                            icon = Icons.Rounded.CheckCircle,
                            iconTint = AccentTeal,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KpiMetricCard(
                            label = stringResource(R.string.dashboard_pending),
                            value = stats.pendingCount.toString(),
                            subtitle = FormatUtils.formatCompactCurrency(stats.pendingAmount, currency),
                            icon = Icons.Rounded.Schedule,
                            iconTint = Color(0xFFD97706),
                            modifier = Modifier.weight(1f),
                        )
                        KpiMetricCard(
                            label = stringResource(R.string.dashboard_overdue),
                            value = stats.overdueCount.toString(),
                            subtitle = FormatUtils.formatCompactCurrency(stats.overdueAmount, currency),
                            icon = Icons.Rounded.Warning,
                            iconTint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Collection breakdown visual bar (when invoices exist)
            if (stats.totalAmount > 0.0) {
                item {
                    CollectionBreakdownCard(
                        stats = stats,
                        currency = currency,
                    )
                }
            }

            // Business profile banner (prompt if incomplete, active identity strip if complete)
            if (profile != null && !profile.isBusinessComplete) {
                item {
                    Card(
                        onClick = onOpenBusinessProfile,
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("complete_business_profile_banner"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Business,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.dashboard_profile_banner_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = stringResource(R.string.dashboard_profile_banner_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            } else if (profile != null) {
                item {
                    BusinessIdentityStrip(
                        profile = profile,
                        onClick = onOpenBusinessProfile,
                    )
                }
            }

            // Quick Actions row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onCreateInvoice,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_create_invoice_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.dashboard_create_invoice))
                    }
                    OutlinedButton(
                        onClick = onOpenBusinessProfile,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("dashboard_profile_shortcut_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.Business, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.dashboard_business_profile), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Recent Invoices
            item {
                SectionHeader(
                    title = stringResource(R.string.dashboard_recent_invoices),
                    actionLabel = stringResource(R.string.dashboard_view_all),
                    onAction = onViewAllInvoices,
                )
            }

            when (invoicesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        ErrorBanner(message = invoicesState.message, onRetry = onRetry)
                    }
                }
                is UiState.Success -> {
                    val recent = invoicesState.data.take(5)
                    if (recent.isEmpty()) {
                        item {
                            EmptyDashboardInvoicesCard(onCreateInvoice = onCreateInvoice)
                        }
                    } else {
                        items(recent, key = { it.id }) { invoice ->
                            InvoiceListCard(
                                invoice = invoice,
                                onClick = { onOpenInvoiceDetail(invoice.id) },
                            )
                        }
                    }
                }
            }

            // Adaptive AdMob Banner (bottom of Dashboard, away from creation & sharing flows)
            item {
                Spacer(Modifier.height(4.dp))
                AdaptiveBannerAd(
                    adUnitResId = R.string.admob_banner_dashboard,
                    personalizedAds = personalizedAds,
                    testTag = "dashboard_banner_ad",
                )
            }
        }
    }
}

@Composable
private fun HeroRevenueCard(
    totalAmount: Double,
    totalInvoices: Int,
    paidAmount: Double,
    currency: String,
    businessName: String,
    onCreateInvoice: () -> Unit,
) {
    val collectionRatio = if (totalAmount > 0.0) ((paidAmount / totalAmount) * 100).toInt().coerceIn(0, 100) else 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(RoyalIndigo, RoyalPurple, VividViolet)
                )
            )
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (businessName.isNotBlank()) businessName else stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f),
                    )
                    Text(
                        text = stringResource(R.string.dashboard_total_billed),
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.16f),
                ) {
                    Text(
                        text = "$collectionRatio% collected",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Text(
                text = FormatUtils.formatCurrency(totalAmount, currency),
                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // Subtle progress bar showing collected ratio
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = (collectionRatio / 100f).coerceAtLeast(if (totalInvoices > 0) 0.04f else 0f))
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(AccentTeal),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Collected: ${FormatUtils.formatCurrency(paidAmount, currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
                Button(
                    onClick = onCreateInvoice,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = RoyalIndigo,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hero_new_invoice_button"),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun KpiMetricCard(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(iconTint.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp),
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EmptyDashboardInvoicesCard(onCreateInvoice: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.img_empty_invoices),
                contentDescription = "No invoices illustration",
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop,
            )
            Text(
                text = stringResource(R.string.dashboard_empty_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.dashboard_empty_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onCreateInvoice,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("empty_state_create_button"),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.dashboard_create_invoice))
            }
        }
    }
}

@Composable
private fun CollectionBreakdownCard(
    stats: DashboardStats,
    currency: String,
) {
    val total = stats.totalAmount.coerceAtLeast(0.01)
    val paidFrac = (stats.paidAmount / total).toFloat().coerceIn(0f, 1f)
    val pendingFrac = (stats.pendingAmount / total).toFloat().coerceIn(0f, 1f)
    val overdueFrac = (stats.overdueAmount / total).toFloat().coerceIn(0f, 1f)

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_collection_breakdown_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Collection Breakdown",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (paidFrac > 0.001f) {
                    Box(
                        modifier = Modifier
                            .weight(paidFrac)
                            .height(10.dp)
                            .background(PaidGreen),
                    )
                }
                if (pendingFrac > 0.001f) {
                    Box(
                        modifier = Modifier
                            .weight(pendingFrac)
                            .height(10.dp)
                            .background(PendingAmber),
                    )
                }
                if (overdueFrac > 0.001f) {
                    Box(
                        modifier = Modifier
                            .weight(overdueFrac)
                            .height(10.dp)
                            .background(OverdueRose),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BreakdownLegendItem("Paid", FormatUtils.formatCompactCurrency(stats.paidAmount, currency), PaidGreen)
                BreakdownLegendItem("Pending", FormatUtils.formatCompactCurrency(stats.pendingAmount, currency), PendingAmber)
                BreakdownLegendItem("Overdue", FormatUtils.formatCompactCurrency(stats.overdueAmount, currency), OverdueRose)
            }
        }
    }
}

@Composable
private fun BreakdownLegendItem(
    label: String,
    amount: String,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = amount,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun BusinessIdentityStrip(
    profile: UserProfile,
    onClick: () -> Unit,
) {
    val logoBitmap = remember(profile.logoBase64) {
        ImageUtils.decodeBase64Bitmap(profile.logoBase64)
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard_business_identity_strip"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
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
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.businessName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    profile.businessPhone.takeIf { it.isNotBlank() },
                    profile.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
                ).joinToString(" • ")
                Text(
                    text = meta.ifBlank { "Active billing profile" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Edit business profile",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
