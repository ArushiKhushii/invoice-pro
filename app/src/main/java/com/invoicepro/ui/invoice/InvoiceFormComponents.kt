package com.invoicepro.ui.invoice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMono
import com.invoicepro.data.model.UserProfile
import java.util.Calendar
import java.util.Date
import java.util.concurrent.TimeUnit

internal data class PaymentTermOption(
    val id: String,
    val label: String,
    val days: Int,
)

internal val PAYMENT_TERMS = listOf(
    PaymentTermOption(id = "receipt", label = "Due on receipt", days = 0),
    PaymentTermOption(id = "net_7", label = "Net 7", days = 7),
    PaymentTermOption(id = "net_14", label = "Net 14", days = 14),
    PaymentTermOption(id = "net_30", label = "Net 30", days = 30),
)

/**
 * Allows only digits and a single decimal point, capped at two fractional digits.
 */
internal fun sanitizeDecimalInput(raw: String, maxWholeDigits: Int = 9): String {
    val sb = StringBuilder()
    var seenDot = false
    var wholeCount = 0
    var fractionCount = 0
    for (ch in raw) {
        when {
            ch.isDigit() -> {
                if (!seenDot && wholeCount < maxWholeDigits) {
                    sb.append(ch)
                    wholeCount++
                } else if (seenDot && fractionCount < 2) {
                    sb.append(ch)
                    fractionCount++
                }
            }
            ch == '.' && !seenDot -> {
                if (sb.isEmpty()) {
                    sb.append('0')
                    wholeCount = 1
                }
                sb.append('.')
                seenDot = true
            }
        }
    }
    return sb.toString()
}

private fun normalizeToStartOfDay(date: Date): Long {
    val cal = Calendar.getInstance().apply {
        time = date
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

internal fun isDueDateBeforeInvoiceDate(invoiceDate: Date, dueDate: Date): Boolean {
    return normalizeToStartOfDay(dueDate) < normalizeToStartOfDay(invoiceDate)
}

internal fun addDaysFrom(baseDate: Date, days: Int): Date {
    return Calendar.getInstance().apply {
        timeInMillis = normalizeToStartOfDay(baseDate)
        add(Calendar.DAY_OF_YEAR, days)
    }.time
}

internal fun daysBetweenDates(invoiceDate: Date, dueDate: Date): Long {
    val diffMillis = normalizeToStartOfDay(dueDate) - normalizeToStartOfDay(invoiceDate)
    return TimeUnit.MILLISECONDS.toDays(diffMillis)
}

@Composable
internal fun BillingFromStrip(
    userProfile: UserProfile?,
    modifier: Modifier = Modifier,
) {
    val hasBusiness = userProfile?.isBusinessComplete == true
    val businessTitle = userProfile?.businessName?.ifBlank { null }
        ?: userProfile?.ownerName?.ifBlank { null }
        ?: "Your Business"
    val contactMeta = listOfNotNull(
        userProfile?.businessPhone?.takeIf { it.isNotBlank() },
        userProfile?.gstin?.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" },
    ).joinToString(" · ")

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (hasBusiness) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (hasBusiness) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("invoice_billing_from_strip"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                modifier = Modifier.size(38.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (hasBusiness) Icons.Rounded.Verified else Icons.Rounded.Business,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasBusiness) "FROM · AUTO-ATTACHED TO PDF" else "FROM · BUSINESS PROFILE INCOMPLETE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = businessTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        contactMeta.isNotBlank() -> contactMeta
                        hasBusiness -> userProfile?.businessAddress?.ifBlank { "Ready to stamp on PDF letterhead" } ?: ""
                        else -> "Add business details in Profile tab to brand PDFs."
                    },
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = if (contactMeta.contains("GSTIN")) JetBrainsMono else MaterialTheme.typography.bodySmall.fontFamily,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun PaymentTermsChipsRow(
    invoiceDate: Date,
    dueDate: Date,
    onSelectDays: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeDays = daysBetweenDates(invoiceDate, dueDate)
    LazyRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        items(PAYMENT_TERMS, key = { it.id }) { term ->
            FilterChip(
                selected = activeDays == term.days.toLong(),
                onClick = { onSelectDays(term.days) },
                label = { Text(term.label) },
                modifier = Modifier.testTag("due_term_${term.id}"),
            )
        }
    }
}
