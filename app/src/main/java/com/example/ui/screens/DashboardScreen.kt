package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DashboardSummary
import com.example.data.FormatUtils
import com.example.data.Product
import com.example.data.Sale
import com.example.data.ShopProfile
import com.example.data.StockStatus
import com.example.data.UiState
import com.example.ui.components.ErrorBanner
import com.example.ui.components.KpiTile
import com.example.ui.components.PaymentMethodBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StockProgressBar
import com.example.ui.components.StockStatusBadge
import com.example.ui.theme.LowStockAmber
import com.example.ui.theme.LowStockAmberBg
import com.example.ui.theme.OutOfStockCrimson

@Composable
fun DashboardScreen(
    shopProfile: ShopProfile,
    summary: DashboardSummary,
    productsState: UiState<List<Product>>,
    salesState: UiState<List<Sale>>,
    alertProducts: List<Product>,
    isBusy: Boolean,
    onOpenSettings: () -> Unit,
    onRecordSaleClick: () -> Unit,
    onAddProductClick: () -> Unit,
    onRestockProductClick: (Product) -> Unit,
    onOpenProductDetail: (Product) -> Unit,
    onNavigateToAlerts: () -> Unit,
    onNavigateToSales: () -> Unit,
    onNavigateToInventory: () -> Unit,
    onLoadStarterCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = shopProfile.currencySymbol
    val products = (productsState as? UiState.Success)?.data.orEmpty()
    val sales = (salesState as? UiState.Success)?.data.orEmpty()
    val recentSales = sales.take(5)
    val showEmptyStarter = productsState is UiState.Success && products.isEmpty()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Greeting Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shopProfile.shopName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Daily stock & sales command center",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("settings_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Shop settings",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // Error Banner if needed
        if (productsState is UiState.Error) {
            item {
                ErrorBanner(
                    message = productsState.message,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Hero Revenue Card
        item {
            HeroRevenueCard(
                currency = currency,
                summary = summary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Low-Stock Warning Banner
        item {
            AnimatedVisibility(
                visible = shopProfile.lowStockAlertEnabled &&
                    (summary.lowStockCount > 0 || summary.outOfStockCount > 0)
            ) {
                AlertBannerCard(
                    lowCount = summary.lowStockCount,
                    outCount = summary.outOfStockCount,
                    estimatedBudget = FormatUtils.formatCurrency(summary.estimatedRestockBudget, currency, compactWhole = true),
                    onClick = onNavigateToAlerts,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Quick Actions
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionButton(
                    label = "Sell",
                    icon = Icons.Rounded.PointOfSale,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = onRecordSaleClick,
                    tag = "quick_sell_button",
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    label = "Add Item",
                    icon = Icons.Rounded.Add,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    onClick = onAddProductClick,
                    tag = "quick_add_button",
                    modifier = Modifier.weight(1f)
                )
                QuickActionButton(
                    label = "Alerts",
                    icon = Icons.Rounded.LocalShipping,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = onNavigateToAlerts,
                    tag = "quick_alerts_button",
                    bordered = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // KPI Grid
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KpiTile(
                    label = "Stock Value",
                    value = FormatUtils.formatShortMoney(summary.inventoryValue, currency),
                    icon = Icons.Rounded.Inventory2,
                    tint = MaterialTheme.colorScheme.primary,
                    helperText = "${summary.totalProducts} SKUs • ${summary.totalUnitsInStock} units",
                    onClick = onNavigateToInventory,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = "7-Day Sales",
                    value = FormatUtils.formatShortMoney(summary.weekRevenue, currency),
                    icon = Icons.Rounded.TrendingUp,
                    tint = MaterialTheme.colorScheme.tertiary,
                    helperText = "${summary.todayUnits} units sold today",
                    onClick = onNavigateToSales,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Loading state
        if (productsState is UiState.Loading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // First-time Empty Onboarding Card
        if (showEmptyStarter) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_stock_1797913034909),
                            contentDescription = "Empty shop shelf waiting for products",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Set up your shop shelves",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Add your first product to track live stock counts, or load a starter retail catalog to explore charts and restock alerts right away.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = onAddProductClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("empty_add_first_product")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Add First Product")
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onLoadStarterCatalog,
                            enabled = !isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("load_starter_catalog_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isBusy) "Loading..." else "Try Sample Shop Data")
                        }
                    }
                }
            }
        }

        // Needs Attention Carousel
        if (alertProducts.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Needs Attention",
                    subtitle = "${alertProducts.size} items at or below reorder threshold",
                    actionLabel = "See All",
                    onActionClick = onNavigateToAlerts,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(alertProducts.take(6), key = { it.id }) { product ->
                        AttentionProductCard(
                            product = product,
                            currency = currency,
                            onCardClick = { onOpenProductDetail(product) },
                            onRestockClick = { onRestockProductClick(product) }
                        )
                    }
                }
            }
        }

        // Recent Sales Activity
        if (recentSales.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent Sales",
                    subtitle = "Latest counter transactions",
                    actionLabel = "Ledger",
                    onActionClick = onNavigateToSales,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(recentSales, key = { it.id }) { sale ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sale.productName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PaymentMethodBadge(method = sale.method)
                                Text(
                                    text = "${sale.quantity} × ${FormatUtils.formatCurrency(sale.unitPrice, currency)} • ${FormatUtils.formatDisplayDateKey(sale.saleDate)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = FormatUtils.formatCurrency(sale.totalAmount, currency),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = FormatUtils.formatTime(sale.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroRevenueCard(
    currency: String,
    summary: DashboardSummary,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        shadowElevation = 4.dp,
        color = MaterialTheme.colorScheme.primary
    ) {
        Box {
            Image(
                painter = painterResource(id = R.drawable.img_dashboard_banner_1797913035774),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TODAY'S REVENUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f),
                        fontWeight = FontWeight.Bold
                    )
                    summary.revenueDeltaPercent?.let { delta ->
                        val positive = delta >= 0
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (positive) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${if (positive) "+" else ""}$delta% vs yday",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = FormatUtils.formatCurrency(summary.todayRevenue, currency),
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Column {
                        Text(
                            text = "Est. Profit",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Text(
                            text = FormatUtils.formatCurrency(summary.todayProfit, currency, compactWhole = true),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = "Orders",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Text(
                            text = "${summary.todaySalesCount}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = "Units Sold",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        Text(
                            text = "${summary.todayUnits}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertBannerCard(
    lowCount: Int,
    outCount: Int,
    estimatedBudget: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasOut = outCount > 0
    val accent = if (hasOut) OutOfStockCrimson else LowStockAmber
    val bg = if (hasOut) Color(0xFFFCE9E7) else LowStockAmberBg

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("low_stock_alert_banner"),
        shape = MaterialTheme.shapes.large,
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "Stock alert",
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                val headline = buildString {
                    if (outCount > 0) append("$outCount out of stock")
                    if (outCount > 0 && lowCount > 0) append(" • ")
                    if (lowCount > 0) append("$lowCount running low")
                }
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Est. reorder budget: $estimatedBudget • Tap to plan",
                    style = MaterialTheme.typography.bodySmall,
                    color = accent.copy(alpha = 0.85f)
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open restock plan",
                tint = accent
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    tag: String,
    bordered: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(52.dp)
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = if (bordered) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        tonalElevation = if (bordered) 0.dp else 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AttentionProductCard(
    product: Product,
    currency: String,
    onCardClick: () -> Unit,
    onRestockClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(205.dp)
            .clickable(onClick = onCardClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            StockStatusBadge(status = product.status)
            Spacer(Modifier.height(10.dp))
            Text(
                text = product.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${product.quantity} ${product.unit} left (min ${product.reorderLevel})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            StockProgressBar(
                quantity = product.quantity,
                reorderLevel = product.reorderLevel,
                status = product.status
            )
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(
                onClick = onRestockClick,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (product.status == StockStatus.OUT_OF_STOCK) {
                        OutOfStockCrimson.copy(alpha = 0.12f)
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (product.status == StockStatus.OUT_OF_STOCK) {
                        OutOfStockCrimson
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "+${product.suggestedReorderQty} • ${FormatUtils.formatShortMoney(product.estimatedReorderCost, currency)}",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1
                )
            }
        }
    }
}
