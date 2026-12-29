package com.invoicepro.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.DocumentSnapshot
import com.invoicepro.data.firebase.friendlyFirestoreMessage
import com.invoicepro.data.model.Invoice
import com.invoicepro.data.model.PaymentStatus
import com.invoicepro.data.repository.InvoiceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Date

enum class DateRangeFilter(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    THIS_WEEK("7 Days"),
    THIS_MONTH("This Month"),
}

data class HistoryUiState(
    val loadedInvoices: List<Invoice> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val error: String? = null,
    val searchQuery: String = "",
    val statusFilter: PaymentStatus? = null,
    val dateFilter: DateRangeFilter = DateRangeFilter.ALL,
    val sortNewestFirst: Boolean = true,
) {
    val visibleInvoices: List<Invoice>
        get() {
            val q = searchQuery.trim().lowercase()
            val startOfRange = dateFilterStart(dateFilter)
            return loadedInvoices.filter { inv ->
                val matchesStatus = statusFilter == null || inv.statusEnum == statusFilter
                val matchesQuery = q.isEmpty() ||
                    inv.invoiceNumber.lowercase().contains(q) ||
                    inv.customerName.lowercase().contains(q) ||
                    inv.customerPhone.lowercase().contains(q)
                val invDate = inv.invoiceDate?.toDate()
                val matchesDate = startOfRange == null || (invDate != null && !invDate.before(startOfRange))
                matchesStatus && matchesQuery && matchesDate
            }
        }

    private fun dateFilterStart(filter: DateRangeFilter): Date? {
        if (filter == DateRangeFilter.ALL) return null
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return when (filter) {
            DateRangeFilter.TODAY -> cal.time
            DateRangeFilter.THIS_WEEK -> {
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.time
            }
            DateRangeFilter.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.time
            }
            DateRangeFilter.ALL -> null
        }
    }
}

class HistoryViewModel(
    private val repository: InvoiceRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _state = MutableStateFlow(HistoryUiState(isLoading = true))
    val state: StateFlow<HistoryUiState> = _state.asStateFlow()

    private var lastSnapshot: DocumentSnapshot? = null

    init {
        refresh()
    }

    fun refresh() {
        lastSnapshot = null
        val current = _state.value
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, loadedInvoices = emptyList(), hasMore = false) }
            repository.fetchInvoicesPage(
                userId = currentUserId,
                sortNewestFirst = current.sortNewestFirst,
                statusFilter = current.statusFilter,
                startAfter = null,
            ).onSuccess { page ->
                lastSnapshot = page.lastSnapshot
                _state.update {
                    it.copy(
                        loadedInvoices = page.items,
                        hasMore = page.hasMore,
                        isLoading = false,
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(isLoading = false, error = friendlyFirestoreMessage(err))
                }
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.isLoading || current.isLoadingMore || !current.hasMore || lastSnapshot == null) return
        viewModelScope.launch {
            _state.update { it.copy(isLoadingMore = true, error = null) }
            repository.fetchInvoicesPage(
                userId = currentUserId,
                sortNewestFirst = current.sortNewestFirst,
                statusFilter = current.statusFilter,
                startAfter = lastSnapshot,
            ).onSuccess { page ->
                lastSnapshot = page.lastSnapshot
                _state.update { st ->
                    val existingIds = st.loadedInvoices.map { it.id }.toHashSet()
                    val merged = st.loadedInvoices + page.items.filter { it.id !in existingIds }
                    st.copy(
                        loadedInvoices = merged,
                        hasMore = page.hasMore,
                        isLoadingMore = false,
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(isLoadingMore = false, error = friendlyFirestoreMessage(err))
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _state.update { it.copy(searchQuery = query) }
    }

    fun onStatusFilterChanged(status: PaymentStatus?) {
        if (_state.value.statusFilter == status) return
        _state.update { it.copy(statusFilter = status) }
        refresh()
    }

    fun onDateFilterChanged(filter: DateRangeFilter) {
        _state.update { it.copy(dateFilter = filter) }
    }

    fun toggleSortOrder() {
        _state.update { it.copy(sortNewestFirst = !it.sortNewestFirst) }
        refresh()
    }

    fun onInvoiceRemovedLocally(invoiceId: String) {
        _state.update { st ->
            st.copy(loadedInvoices = st.loadedInvoices.filterNot { it.id == invoiceId })
        }
    }

    fun onInvoiceStatusUpdatedLocally(invoiceId: String, status: PaymentStatus) {
        _state.update { st ->
            st.copy(
                loadedInvoices = st.loadedInvoices.map {
                    if (it.id == invoiceId) it.copy(paymentStatus = status.name) else it
                }
            )
        }
    }
}
