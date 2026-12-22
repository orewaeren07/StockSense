package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.data.Product
import com.example.data.StockSenseRepository
import com.example.data.UiState
import com.example.ui.StockSenseViewModel
import com.example.ui.components.ProductEditorSheet
import com.example.ui.components.RecordSaleSheet
import com.example.ui.components.RestockSheet
import com.example.ui.components.ShopSettingsSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.theme.StockSenseTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    INVENTORY("Stock", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2, "nav_inventory"),
    SALES("Sales", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_sales"),
    INSIGHTS("Insights", Icons.Rounded.Insights, Icons.Outlined.Insights, "nav_insights")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StockSenseTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            val viewModel: StockSenseViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        StockSenseViewModel(
                            repository = StockSenseRepository(db),
                            currentUserId = user.uid,
                            userDisplayName = user.displayName.orEmpty()
                        )
                    }
                }
            )
            StockSenseShell(
                viewModel = viewModel,
                userEmail = user.email.orEmpty(),
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun StockSenseShell(
    viewModel: StockSenseViewModel,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val productsState by viewModel.productsState.collectAsStateWithLifecycle()
    val salesState by viewModel.salesState.collectAsStateWithLifecycle()
    val restockLogsState by viewModel.restockLogsState.collectAsStateWithLifecycle()
    val shopProfile by viewModel.shopProfileState.collectAsStateWithLifecycle()
    val filteredProducts by viewModel.filteredProducts.collectAsStateWithLifecycle()
    val filteredSales by viewModel.filteredSales.collectAsStateWithLifecycle()
    val alertProducts by viewModel.alertProducts.collectAsStateWithLifecycle()
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val weeklyTrend by viewModel.weeklyTrend.collectAsStateWithLifecycle()
    val topProducts by viewModel.topProducts.collectAsStateWithLifecycle()
    val categoryBreakdown by viewModel.categoryBreakdown.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedStockFilter by viewModel.selectedStockFilter.collectAsStateWithLifecycle()
    val selectedDateRange by viewModel.selectedDateRange.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var activeDetailProductId by remember { mutableStateOf<String?>(null) }

    var showProductEditor by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }

    var showRecordSale by remember { mutableStateOf(false) }
    var saleInitialProduct by remember { mutableStateOf<Product?>(null) }

    var restockingProduct by remember { mutableStateOf<Product?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val allProducts = (productsState as? UiState.Success)?.data.orEmpty()
    val allLogs = (restockLogsState as? UiState.Success)?.data.orEmpty()
    val activeDetailProduct = activeDetailProductId?.let { id ->
        allProducts.firstOrNull { it.id == id }
    }
    val currency = shopProfile.currencySymbol

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && activeDetailProduct == null) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                                    if (tab == AppTab.INSIGHTS && alertProducts.isNotEmpty()) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text("${alertProducts.size}")
                                                }
                                            }
                                        ) {
                                            Icon(icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (activeDetailProduct == null) {
                    when (currentTab) {
                        AppTab.INVENTORY -> ExtendedFloatingActionButton(
                            onClick = {
                                editingProduct = null
                                showProductEditor = true
                            },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                            text = { Text("Add Item") },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_product")
                        )
                        AppTab.SALES -> ExtendedFloatingActionButton(
                            onClick = {
                                saleInitialProduct = null
                                showRecordSale = true
                            },
                            icon = { Icon(Icons.Rounded.PointOfSale, contentDescription = null) },
                            text = { Text("Record Sale") },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_record_sale")
                        )
                        else -> Unit
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && activeDetailProduct == null) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                                    if (tab == AppTab.INSIGHTS && alertProducts.isNotEmpty()) {
                                        BadgedBox(
                                            badge = {
                                                Badge { Text("${alertProducts.size}") }
                                            }
                                        ) {
                                            Icon(icon, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        if (activeDetailProduct != null) {
                            ProductDetailScreen(
                                product = activeDetailProduct,
                                currency = currency,
                                logs = allLogs,
                                onBack = { activeDetailProductId = null },
                                onEdit = {
                                    editingProduct = activeDetailProduct
                                    showProductEditor = true
                                },
                                onSell = {
                                    saleInitialProduct = activeDetailProduct
                                    showRecordSale = true
                                },
                                onRestock = { restockingProduct = activeDetailProduct },
                                onDelete = {
                                    viewModel.deleteProduct(activeDetailProduct) {
                                        activeDetailProductId = null
                                    }
                                }
                            )
                        } else {
                            Crossfade(
                                targetState = currentTab,
                                label = "tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    AppTab.HOME -> DashboardScreen(
                                        shopProfile = shopProfile,
                                        summary = summary,
                                        productsState = productsState,
                                        salesState = salesState,
                                        alertProducts = alertProducts,
                                        isBusy = isBusy,
                                        onOpenSettings = { showSettings = true },
                                        onRecordSaleClick = {
                                            saleInitialProduct = null
                                            showRecordSale = true
                                        },
                                        onAddProductClick = {
                                            editingProduct = null
                                            showProductEditor = true
                                        },
                                        onRestockProductClick = { restockingProduct = it },
                                        onOpenProductDetail = { activeDetailProductId = it.id },
                                        onNavigateToAlerts = { currentTab = AppTab.INSIGHTS },
                                        onNavigateToSales = { currentTab = AppTab.SALES },
                                        onNavigateToInventory = { currentTab = AppTab.INVENTORY },
                                        onLoadStarterCatalog = { viewModel.loadStarterCatalog() }
                                    )
                                    AppTab.INVENTORY -> InventoryScreen(
                                        productsState = productsState,
                                        filteredProducts = filteredProducts,
                                        searchQuery = searchQuery,
                                        selectedCategory = selectedCategory,
                                        selectedStockFilter = selectedStockFilter,
                                        currency = currency,
                                        isBusy = isBusy,
                                        onSearchChange = viewModel::setSearchQuery,
                                        onCategoryChange = viewModel::setSelectedCategory,
                                        onStockFilterChange = viewModel::setSelectedStockFilter,
                                        onProductClick = { activeDetailProductId = it.id },
                                        onQuickSellClick = {
                                            saleInitialProduct = it
                                            showRecordSale = true
                                        },
                                        onQuickRestockClick = { restockingProduct = it },
                                        onAddProductClick = {
                                            editingProduct = null
                                            showProductEditor = true
                                        },
                                        onLoadStarterCatalog = { viewModel.loadStarterCatalog() }
                                    )
                                    AppTab.SALES -> SalesScreen(
                                        salesState = salesState,
                                        filteredSales = filteredSales,
                                        selectedRange = selectedDateRange,
                                        currency = currency,
                                        canRecordSale = allProducts.any { it.quantity > 0L },
                                        onRangeChange = viewModel::setSelectedDateRange,
                                        onRecordSaleClick = {
                                            saleInitialProduct = null
                                            showRecordSale = true
                                        },
                                        onVoidSale = viewModel::voidSale
                                    )
                                    AppTab.INSIGHTS -> InsightsScreen(
                                        currency = currency,
                                        summary = summary,
                                        alertProducts = alertProducts,
                                        weeklyTrend = weeklyTrend,
                                        topProducts = topProducts,
                                        categoryBreakdown = categoryBreakdown,
                                        onRestockClick = { restockingProduct = it },
                                        onProductClick = { activeDetailProductId = it.id }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showProductEditor) {
        ProductEditorSheet(
            existingProduct = editingProduct,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { showProductEditor = false },
            onSave = { draft ->
                viewModel.saveProduct(draft) { showProductEditor = false }
            }
        )
    }

    if (showRecordSale) {
        RecordSaleSheet(
            products = allProducts,
            initialProduct = saleInitialProduct,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { showRecordSale = false },
            onConfirmSale = { product, qty, method, note ->
                viewModel.recordSale(product, qty, method, note) {
                    showRecordSale = false
                }
            }
        )
    }

    restockingProduct?.let { product ->
        RestockSheet(
            product = product,
            currency = currency,
            isBusy = isBusy,
            onDismiss = { restockingProduct = null },
            onConfirm = { delta, reason, note ->
                viewModel.adjustStock(product, delta, reason, note) {
                    restockingProduct = null
                }
            }
        )
    }

    if (showSettings) {
        ShopSettingsSheet(
            profile = shopProfile,
            userEmail = userEmail,
            isBusy = isBusy,
            onDismiss = { showSettings = false },
            onSave = { shopName, curr, owner, alerts ->
                viewModel.saveShopProfile(shopName, curr, owner, alerts) {
                    showSettings = false
                }
            },
            onSignOut = {
                showSettings = false
                onSignOut()
            }
        )
    }
}
