package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CategorySalesPoint
import com.example.data.DailySalesPoint
import com.example.data.DashboardSummary
import com.example.data.DateRangeFilter
import com.example.data.FormatUtils
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.ProductDraft
import com.example.data.RestockLog
import com.example.data.RestockReason
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.StockFilter
import com.example.data.StockSenseRepository
import com.example.data.StockStatus
import com.example.data.TopProductStat
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StockSenseViewModel(
    private val repository: StockSenseRepository,
    val currentUserId: String,
    val userDisplayName: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedStockFilter = MutableStateFlow(StockFilter.ALL)
    val selectedStockFilter: StateFlow<StockFilter> = _selectedStockFilter.asStateFlow()

    private val _selectedDateRange = MutableStateFlow(DateRangeFilter.TODAY)
    val selectedDateRange: StateFlow<DateRangeFilter> = _selectedDateRange.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val productsState: StateFlow<UiState<List<Product>>> =
        repository.observeProducts(currentUserId)
            .map<List<Product>, UiState<List<Product>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapError(error, "Failed to load inventory")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val salesState: StateFlow<UiState<List<Sale>>> =
        repository.observeSales(currentUserId)
            .map<List<Sale>, UiState<List<Sale>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapError(error, "Failed to load sales")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val restockLogsState: StateFlow<UiState<List<RestockLog>>> =
        repository.observeRestockLogs(currentUserId)
            .map<List<RestockLog>, UiState<List<RestockLog>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapError(error, "Failed to load stock history")) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val shopProfileState: StateFlow<ShopProfile> =
        repository.observeShopProfile(currentUserId)
            .map { profile ->
                profile ?: ShopProfile(
                    userId = currentUserId,
                    shopName = if (userDisplayName.isNotBlank()) {
                        "${userDisplayName.substringBefore(" ")}'s Shop"
                    } else {
                        "StockSense Shop"
                    },
                    currencySymbol = "$",
                    ownerName = userDisplayName,
                    lowStockAlertEnabled = true
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Profile observation failed", firestoreError ?: error)
                emit(ShopProfile(userId = currentUserId, shopName = "StockSense Shop"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = ShopProfile(
                    userId = currentUserId,
                    shopName = if (userDisplayName.isNotBlank()) {
                        "${userDisplayName.substringBefore(" ")}'s Shop"
                    } else {
                        "StockSense Shop"
                    },
                    ownerName = userDisplayName
                )
            )

    val filteredProducts: StateFlow<List<Product>> = combine(
        productsState,
        _searchQuery,
        _selectedCategory,
        _selectedStockFilter
    ) { state, query, category, stockFilter ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        val trimmed = query.trim().lowercase()
        list.filter { product ->
            val matchesQuery = trimmed.isEmpty() ||
                product.name.lowercase().contains(trimmed) ||
                product.sku.lowercase().contains(trimmed) ||
                product.supplier.lowercase().contains(trimmed)
            val matchesCat = category == "All" || product.category == category
            val matchesStatus = when (stockFilter) {
                StockFilter.ALL -> true
                StockFilter.LOW -> product.status == StockStatus.LOW_STOCK
                StockFilter.OUT -> product.status == StockStatus.OUT_OF_STOCK
                StockFilter.HEALTHY -> product.status == StockStatus.HEALTHY
            }
            matchesQuery && matchesCat && matchesStatus
        }.sortedWith(
            compareBy<Product> {
                when (it.status) {
                    StockStatus.OUT_OF_STOCK -> 0
                    StockStatus.LOW_STOCK -> 1
                    StockStatus.HEALTHY -> 2
                }
            }.thenBy { it.name.lowercase() }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val filteredSales: StateFlow<List<Sale>> = combine(
        salesState,
        _selectedDateRange
    ) { state, range ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        val today = FormatUtils.todayKey()
        val yesterday = FormatUtils.yesterdayKey()
        val weekKeys = FormatUtils.lastNDays(7).map { it.first }.toSet()
        when (range) {
            DateRangeFilter.TODAY -> list.filter { it.saleDate == today }
            DateRangeFilter.YESTERDAY -> list.filter { it.saleDate == yesterday }
            DateRangeFilter.WEEK -> list.filter { it.saleDate in weekKeys }
            DateRangeFilter.ALL -> list
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val alertProducts: StateFlow<List<Product>> = productsState.map { state ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.filter { it.status != StockStatus.HEALTHY }
            .sortedWith(compareBy<Product> { it.quantity }.thenBy { it.name.lowercase() })
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val dashboardSummary: StateFlow<DashboardSummary> = combine(
        productsState,
        salesState
    ) { pState, sState ->
        val products = (pState as? UiState.Success)?.data.orEmpty()
        val sales = (sState as? UiState.Success)?.data.orEmpty()
        val today = FormatUtils.todayKey()
        val yesterday = FormatUtils.yesterdayKey()
        val weekKeys = FormatUtils.lastNDays(7).map { it.first }.toSet()

        val todaySales = sales.filter { it.saleDate == today }
        val yesterdayRevenue = sales.filter { it.saleDate == yesterday }.sumOf { it.totalAmount }
        val todayRevenue = todaySales.sumOf { it.totalAmount }
        val deltaPercent = if (yesterdayRevenue > 0.0) {
            (((todayRevenue - yesterdayRevenue) / yesterdayRevenue) * 100.0).toInt()
        } else {
            null
        }
        val lowItems = products.filter { it.status == StockStatus.LOW_STOCK }
        val outItems = products.filter { it.status == StockStatus.OUT_OF_STOCK }
        val restockBudget = (lowItems + outItems).sumOf { it.estimatedReorderCost }

        DashboardSummary(
            todayRevenue = todayRevenue,
            todayProfit = todaySales.sumOf { it.profitAmount },
            todayUnits = todaySales.sumOf { it.quantity },
            todaySalesCount = todaySales.size,
            weekRevenue = sales.filter { it.saleDate in weekKeys }.sumOf { it.totalAmount },
            inventoryValue = products.sumOf { it.stockValue },
            totalProducts = products.size,
            totalUnitsInStock = products.sumOf { it.quantity },
            lowStockCount = lowItems.size,
            outOfStockCount = outItems.size,
            estimatedRestockBudget = restockBudget,
            revenueDeltaPercent = deltaPercent
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardSummary()
    )

    val weeklyTrend: StateFlow<List<DailySalesPoint>> = salesState.map { state ->
        val sales = (state as? UiState.Success)?.data.orEmpty()
        val byDate = sales.groupBy { it.saleDate }
        FormatUtils.lastNDays(7).map { (dateKey, label) ->
            val daySales = byDate[dateKey].orEmpty()
            DailySalesPoint(
                dateKey = dateKey,
                shortLabel = label,
                revenue = daySales.sumOf { it.totalAmount },
                profit = daySales.sumOf { it.profitAmount },
                units = daySales.sumOf { it.quantity },
                count = daySales.size
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val topProducts: StateFlow<List<TopProductStat>> = combine(
        productsState,
        salesState
    ) { pState, sState ->
        val products = (pState as? UiState.Success)?.data.orEmpty()
        val sales = (sState as? UiState.Success)?.data.orEmpty()
        val prodMap = products.associateBy { it.id }

        val fromSales = sales.groupBy { it.productId }.map { (productId, items) ->
            val latest = items.first()
            val prod = prodMap[productId]
            TopProductStat(
                productId = productId,
                productName = prod?.name ?: latest.productName,
                category = prod?.category ?: latest.category,
                unitsSold = items.sumOf { it.quantity },
                revenue = items.sumOf { it.totalAmount },
                currentStock = prod?.quantity,
                stockStatus = prod?.status
            )
        }

        val salesProductIds = fromSales.map { it.productId }.toSet()
        val fromProductsOnly = products
            .filter { it.id !in salesProductIds && it.totalSold > 0L }
            .map { prod ->
                TopProductStat(
                    productId = prod.id,
                    productName = prod.name,
                    category = prod.category,
                    unitsSold = prod.totalSold,
                    revenue = prod.totalSold * prod.unitPrice,
                    currentStock = prod.quantity,
                    stockStatus = prod.status
                )
            }

        (fromSales + fromProductsOnly)
            .sortedWith(compareByDescending<TopProductStat> { it.unitsSold }.thenByDescending { it.revenue })
            .take(6)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val categoryBreakdown: StateFlow<List<CategorySalesPoint>> = salesState.map { state ->
        val sales = (state as? UiState.Success)?.data.orEmpty()
        val totalRevenue = sales.sumOf { it.totalAmount }
        if (totalRevenue <= 0.0) {
            emptyList()
        } else {
            sales.groupBy { it.category }
                .map { (category, list) ->
                    val rev = list.sumOf { it.totalAmount }
                    CategorySalesPoint(
                        category = category,
                        revenue = rev,
                        units = list.sumOf { it.quantity },
                        share = (rev / totalRevenue).toFloat().coerceIn(0f, 1f)
                    )
                }
                .sortedByDescending { it.revenue }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setSelectedStockFilter(filter: StockFilter) {
        _selectedStockFilter.value = filter
    }

    fun setSelectedDateRange(range: DateRangeFilter) {
        _selectedDateRange.value = range
    }

    fun saveProduct(draft: ProductDraft, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (draft.id.isNullOrBlank()) {
                repository.addProduct(draft)
            } else {
                repository.updateProduct(draft.id, draft).map { draft.id }
            }
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit(if (draft.id.isNullOrBlank()) "Added ${draft.name}" else "Updated ${draft.name}")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not save product")
            }
        }
    }

    fun deleteProduct(product: Product, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProduct(product.id)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Deleted ${product.name}")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not delete product")
            }
        }
    }

    fun adjustStock(
        product: Product,
        delta: Long,
        reason: RestockReason = if (delta >= 0) RestockReason.RESTOCK else RestockReason.ADJUSTMENT,
        note: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.adjustStock(product.id, delta, reason, note)
            _isBusy.value = false
            result.onSuccess { newQty ->
                val verb = if (delta > 0) "Restocked" else "Adjusted"
                _messages.tryEmit("$verb ${product.name} • $newQty ${product.unit} left")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not update stock")
            }
        }
    }

    fun recordSale(
        product: Product,
        quantity: Long,
        paymentMethod: PaymentMethod,
        note: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val currency = shopProfileState.value.currencySymbol
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.recordSale(
                productId = product.id,
                quantity = quantity,
                paymentMethod = paymentMethod,
                note = note
            )
            _isBusy.value = false
            result.onSuccess { total ->
                val remaining = (product.quantity - quantity).coerceAtLeast(0L)
                val alertHint = when {
                    remaining == 0L -> " • Now out of stock!"
                    remaining <= product.reorderLevel -> " • Low stock ($remaining left)"
                    else -> ""
                }
                _messages.tryEmit(
                    "Sale recorded: ${FormatUtils.formatCurrency(total, currency)}$alertHint"
                )
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not record sale")
            }
        }
    }

    fun voidSale(sale: Sale) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.voidSale(sale)
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Voided sale & restored ${sale.quantity} to stock")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not void sale")
            }
        }
    }

    fun saveShopProfile(
        shopName: String,
        currencySymbol: String,
        ownerName: String,
        lowStockAlertEnabled: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveShopProfile(
                shopName = shopName,
                currencySymbol = currencySymbol,
                ownerName = ownerName,
                lowStockAlertEnabled = lowStockAlertEnabled
            )
            _isBusy.value = false
            result.onSuccess {
                _messages.tryEmit("Shop settings saved")
                onSuccess()
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not save settings")
            }
        }
    }

    fun loadStarterCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.loadStarterCatalog()
            _isBusy.value = false
            result.onSuccess { count ->
                _messages.tryEmit("Loaded $count starter products & sample sales")
            }.onFailure { err ->
                _messages.tryEmit(err.message ?: "Could not load sample catalog")
            }
        }
    }

    private fun unwrapError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallback, rootError)
        return UiState.Error(rootError.message ?: fallback)
    }

    private companion object {
        const val TAG = "StockSenseVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
