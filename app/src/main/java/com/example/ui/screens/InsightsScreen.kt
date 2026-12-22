package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CategorySalesPoint
import com.example.data.DailySalesPoint
import com.example.data.DashboardSummary
import com.example.data.FormatUtils
import com.example.data.Product
import com.example.data.StockStatus
import com.example.data.TopProductStat
import com.example.ui.components.SectionHeader
import com.example.ui.components.StockProgressBar
import com.example.ui.components.StockStatusBadge
import com.example.ui.theme.HealthyEmerald
import com.example.ui.theme.HealthyEmeraldBg
import com.example.ui.theme.LowStockAmber
import com.example.ui.theme.OutOfStockCrimson

@Composable
fun InsightsScreen(
    currency: String,
    summary: DashboardSummary,
    alertProducts: List<Product>,
    weeklyTrend: List<DailySalesPoint>,
    topProducts: List<TopProductStat>,
    categoryBreakdown: List<CategorySalesPoint>,
    onRestockClick: (Product) -> Unit,
    onProductClick: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Restock Plan, 1 = Analytics
    var selectedDayIndex by remember(weeklyTrend) {
        mutableIntStateOf((weeklyTrend.size - 1).coerceAtLeast(0))
    }

    val outItems = remember(alertProducts) { alertProducts.filter { it.status == StockStatus.OUT_OF_STOCK } }
    val lowItems = remember(alertProducts) { alertProducts.filter { it.status == StockStatus.LOW_STOCK } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text(
                    text = "Insights & Restock",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Purchase planning, low-stock warnings, and bestsellers",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SegmentedButton(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("insights_tab_restock")
                    ) {
                        Text("Restock (${alertProducts.size})")
                    }
                    SegmentedButton(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = { Icon(Icons.Rounded.AutoGraph, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("insights_tab_analytics")
                    ) {
                        Text("Analytics")
                    }
                }
            }
        }

        if (selectedTab == 0) {
            // Budget Summary
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ESTIMATED RESTOCK BUDGET",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = FormatUtils.formatCurrency(summary.estimatedRestockBudget, currency),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "${outItems.size} out of stock • ${lowItems.size} running low",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalShipping,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            if (alertProducts.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        shape = MaterialTheme.shapes.large,
                        color = HealthyEmeraldBg
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = HealthyEmerald,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "All shelves are stocked!",
                                style = MaterialTheme.typography.titleMedium,
                                color = HealthyEmerald
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Every tracked product is safely above its reorder threshold.",
                                style = MaterialTheme.typography.bodySmall,
                                color = HealthyEmerald.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                if (outItems.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Out of Stock",
                            subtitle = "Reorder immediately to avoid lost sales",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    items(outItems, key = { "out_${it.id}" }) { product ->
                        RestockItemCard(
                            product = product,
                            currency = currency,
                            urgent = true,
                            onCardClick = { onProductClick(product) },
                            onRestockClick = { onRestockClick(product) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                if (lowItems.isNotEmpty()) {
                    item {
                        SectionHeader(
                            title = "Running Low",
                            subtitle = "Plan purchase before shelves empty",
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    items(lowItems, key = { "low_${it.id}" }) { product ->
                        RestockItemCard(
                            product = product,
                            currency = currency,
                            urgent = false,
                            onCardClick = { onProductClick(product) },
                            onRestockClick = { onRestockClick(product) },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        } else {
            // 7-Day Interactive Bar Chart
            item {
                WeeklyTrendChartCard(
                    trend = weeklyTrend,
                    selectedIndex = selectedDayIndex,
                    currency = currency,
                    onSelectDay = { selectedDayIndex = it },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Popular Products Leaderboard
            item {
                SectionHeader(
                    title = "Popular Products",
                    subtitle = "Top movers by units sold",
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            if (topProducts.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Text(
                            text = "Record a few sales to see your best-selling products here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                val maxUnits = topProducts.maxOfOrNull { it.unitsSold }?.coerceAtLeast(1L) ?: 1L
                items(topProducts.withIndex().toList(), key = { "top_${it.value.productId}" }) { (idx, stat) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (idx == 0) MaterialTheme.colorScheme.secondaryContainer
                                            else MaterialTheme.colorScheme.primaryContainer
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (idx == 0) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stat.productName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${stat.unitsSold} sold")
                                            stat.currentStock?.let { append(" • $it left") }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = FormatUtils.formatCurrency(stat.revenue, currency, compactWhole = true),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth((stat.unitsSold.toFloat() / maxUnits.toFloat()).coerceIn(0.06f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            if (idx == 0) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // Category Revenue Mix
            if (categoryBreakdown.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Category Mix",
                        subtitle = "Share of sales revenue by category",
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                item {
                    val palette = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.tertiary,
                        HealthyEmerald,
                        LowStockAmber
                    )
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Stacked bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(50))
                            ) {
                                categoryBreakdown.forEachIndexed { idx, point ->
                                    if (point.share > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(point.share.coerceAtLeast(0.03f))
                                                .height(14.dp)
                                                .background(palette[idx % palette.size])
                                        )
                                    }
                                }
                            }
                            categoryBreakdown.forEachIndexed { idx, point ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(palette[idx % palette.size])
                                        )
                                        Text(
                                            text = point.category,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        Text(
                                            text = "(${(point.share * 100).toInt()}%)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = FormatUtils.formatCurrency(point.revenue, currency, compactWhole = true),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestockItemCard(
    product: Product,
    currency: String,
    urgent: Boolean,
    onCardClick: () -> Unit,
    onRestockClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            1.dp,
            if (urgent) OutOfStockCrimson.copy(alpha = 0.35f) else LowStockAmber.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("${product.quantity} / min ${product.reorderLevel} ${product.unit}")
                            if (product.supplier.isNotBlank()) append(" • ${product.supplier}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StockStatusBadge(status = product.status)
            }
            Spacer(Modifier.height(10.dp))
            StockProgressBar(
                quantity = product.quantity,
                reorderLevel = product.reorderLevel,
                status = product.status
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Suggested order",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "+${product.suggestedReorderQty} ${product.unit} • ${FormatUtils.formatCurrency(product.estimatedReorderCost, currency, compactWhole = true)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Button(
                    onClick = onRestockClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (urgent) OutOfStockCrimson else MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Restock Now")
                }
            }
        }
    }
}

@Composable
private fun WeeklyTrendChartCard(
    trend: List<DailySalesPoint>,
    selectedIndex: Int,
    currency: String,
    onSelectDay: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val activePoint = trend.getOrNull(selectedIndex)
    val maxRevenue = trend.maxOfOrNull { it.revenue }?.coerceAtLeast(1.0) ?: 1.0
    val barColor = MaterialTheme.colorScheme.primary
    val activeBarColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "7-DAY SALES TREND",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = FormatUtils.formatCurrency(activePoint?.revenue ?: 0.0, currency),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                activePoint?.let {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "${FormatUtils.formatDisplayDateKey(it.dateKey)} • ${it.count} orders",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            if (trend.isNotEmpty()) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(145.dp)
                        .pointerInput(trend) {
                            detectTapGestures { offset ->
                                val slot = size.width / trend.size.toFloat()
                                val tapped = (offset.x / slot).toInt().coerceIn(0, trend.lastIndex)
                                onSelectDay(tapped)
                            }
                        }
                ) {
                    val slotWidth = size.width / trend.size.toFloat()
                    val barWidth = (slotWidth * 0.56f).coerceAtMost(42.dp.toPx())
                    val maxHeight = size.height - 6.dp.toPx()

                    trend.forEachIndexed { idx, point ->
                        val centerX = slotWidth * idx + slotWidth / 2f
                        val left = centerX - barWidth / 2f
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(left, 0f),
                            size = Size(barWidth, maxHeight),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                        val barFraction = if (point.revenue <= 0.0) 0.03f else (point.revenue / maxRevenue).toFloat().coerceIn(0.06f, 1f)
                        val barHeight = maxHeight * barFraction
                        drawRoundRect(
                            color = if (idx == selectedIndex) activeBarColor else barColor,
                            topLeft = Offset(left, maxHeight - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    trend.forEachIndexed { idx, point ->
                        Text(
                            text = point.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal,
                            color = if (idx == selectedIndex) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectDay(idx) }
                        )
                    }
                }
            }
        }
    }
}
