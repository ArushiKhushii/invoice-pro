package com.invoicepro.ui.history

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.invoicepro.ads.AdaptiveBannerAd
import com.invoicepro.data.model.PaymentStatus
import com.invoicepro.ui.components.ErrorBanner
import com.invoicepro.ui.components.InvoiceListCard
import com.invoicepro.viewmodel.DateRangeFilter
import com.invoicepro.viewmodel.HistoryUiState

@Composable
fun InvoiceHistoryScreen(
    state: HistoryUiState,
    personalizedAds: Boolean,
    onSearchChanged: (String) -> Unit,
    onStatusFilterChanged: (PaymentStatus?) -> Unit,
    onDateFilterChanged: (DateRangeFilter) -> Unit,
    onToggleSort: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenInvoiceDetail: (String) -> Unit,
    onCreateInvoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = state.visibleInvoices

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.history_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "${state.loadedInvoices.size} loaded • ${if (state.sortNewestFirst) "Newest first" else "Oldest first"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onToggleSort,
                            modifier = Modifier.testTag("history_sort_button"),
                        ) {
                            Icon(Icons.Rounded.SwapVert, contentDescription = "Toggle sort order")
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("history_refresh_button"),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh invoices")
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchChanged,
                    placeholder = { Text(stringResource(R.string.history_search_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChanged("") },
                                modifier = Modifier.testTag("history_clear_search"),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input"),
                )
            }

            // Status Filters
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.statusFilter == null,
                            onClick = { onStatusFilterChanged(null) },
                            label = { Text("All Status") },
                            modifier = Modifier.testTag("history_filter_all"),
                        )
                    }
                    items(PaymentStatus.entries) { st ->
                        FilterChip(
                            selected = state.statusFilter == st,
                            onClick = { onStatusFilterChanged(st) },
                            label = { Text(st.label) },
                            modifier = Modifier.testTag("history_filter_${st.name.lowercase()}"),
                        )
                    }
                }
            }

            // Date Filters
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DateRangeFilter.entries) { df ->
                        FilterChip(
                            selected = state.dateFilter == df,
                            onClick = { onDateFilterChanged(df) },
                            label = { Text(df.label) },
                            modifier = Modifier.testTag("history_date_${df.name.lowercase()}"),
                        )
                    }
                }
            }

            // Error
            if (state.error != null) {
                item {
                    ErrorBanner(message = state.error, onRetry = onRefresh)
                }
            }

            // List / Loading / Empty
            when {
                state.isLoading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }
                visible.isEmpty() -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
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
                                    contentDescription = "No invoices",
                                    modifier = Modifier
                                        .size(110.dp)
                                        .clip(RoundedCornerShape(18.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Text(
                                    text = stringResource(R.string.history_empty_title),
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Text(
                                    text = stringResource(R.string.history_empty_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Button(
                                    onClick = onCreateInvoice,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("history_empty_create_button"),
                                    shape = RoundedCornerShape(14.dp),
                                ) {
                                    Text(stringResource(R.string.dashboard_create_invoice))
                                }
                            }
                        }
                    }
                }
                else -> {
                    items(visible, key = { it.id }) { invoice ->
                        InvoiceListCard(
                            invoice = invoice,
                            onClick = { onOpenInvoiceDetail(invoice.id) },
                        )
                    }
                }
            }

            // Pagination Load More (limit 20 + startAfter)
            if (state.hasMore && !state.isLoading) {
                item {
                    OutlinedButton(
                        onClick = onLoadMore,
                        enabled = !state.isLoadingMore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("history_load_more_button"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        if (state.isLoadingMore) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Loading more…")
                        } else {
                            Text(stringResource(R.string.history_load_more))
                        }
                    }
                }
            }

            // Adaptive AdMob banner at bottom of Invoice History
            item {
                Spacer(Modifier.height(4.dp))
                AdaptiveBannerAd(
                    adUnitResId = R.string.admob_banner_history,
                    personalizedAds = personalizedAds,
                    testTag = "history_banner_ad",
                )
            }
        }
    }
}
