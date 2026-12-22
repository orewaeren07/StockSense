package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.ProductDraft
import com.example.data.RestockReason
import com.example.data.ShopCatalog
import com.example.data.ShopProfile
import com.example.ui.theme.HealthyEmerald
import com.example.ui.theme.LowStockAmber
import com.example.ui.theme.LowStockAmberBg
import com.example.ui.theme.OutOfStockCrimson

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductEditorSheet(
    existingProduct: Product?,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (ProductDraft) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(existingProduct?.name.orEmpty()) }
    var sku by remember { mutableStateOf(existingProduct?.sku.orEmpty()) }
    var category by remember { mutableStateOf(existingProduct?.category ?: ShopCatalog.categories.first()) }
    var unit by remember { mutableStateOf(existingProduct?.unit ?: ShopCatalog.units.first()) }
    var unitPrice by remember { mutableStateOf(existingProduct?.unitPrice?.toString().orEmpty()) }
    var costPrice by remember { mutableStateOf(existingProduct?.costPrice?.toString().orEmpty()) }
    var quantity by remember { mutableStateOf(existingProduct?.quantity?.toString() ?: "10") }
    var reorderLevel by remember { mutableStateOf(existingProduct?.reorderLevel?.toString() ?: "5") }
    var supplier by remember { mutableStateOf(existingProduct?.supplier.orEmpty()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val sellNum = unitPrice.toDoubleOrNull()
    val costNum = costPrice.toDoubleOrNull()
    val qtyNum = quantity.toLongOrNull()
    val reorderNum = reorderLevel.toLongOrNull()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existingProduct == null) "Add Product" else "Edit Product",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it; errorText = null },
                label = { Text("Product Name *") },
                placeholder = { Text("e.g. Arabica Coffee Beans") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = sku,
                    onValueChange = { sku = it },
                    label = { Text("SKU / Code") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = supplier,
                    onValueChange = { supplier = it },
                    label = { Text("Supplier") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Category", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ShopCatalog.categories) { cat ->
                    FilterChip(
                        selected = cat == category,
                        onClick = { category = cat },
                        label = { Text(cat) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = unitPrice,
                    onValueChange = { unitPrice = it; errorText = null },
                    label = { Text("Selling Price ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_price_input")
                )
                OutlinedTextField(
                    value = costPrice,
                    onValueChange = { costPrice = it; errorText = null },
                    label = { Text("Cost Price ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_cost_input")
                )
            }

            if (sellNum != null && costNum != null && sellNum > 0.0) {
                val margin = sellNum - costNum
                val pct = ((margin / sellNum) * 100).toInt()
                Text(
                    text = "Margin: ${FormatUtils.formatCurrency(margin, currency)} per $unit ($pct%)",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (margin >= 0) HealthyEmerald else OutOfStockCrimson
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it; errorText = null },
                    label = { Text("Stock Qty *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_qty_input")
                )
                OutlinedTextField(
                    value = reorderLevel,
                    onValueChange = { reorderLevel = it; errorText = null },
                    label = { Text("Low-Stock Alert ≤") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Text("Unit", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ShopCatalog.units) { u ->
                    FilterChip(
                        selected = u == unit,
                        onClick = { unit = u },
                        label = { Text(u) }
                    )
                }
            }

            errorText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val trimmedName = name.trim()
                    when {
                        trimmedName.isEmpty() -> errorText = "Please enter a product name."
                        trimmedName.length > 80 -> errorText = "Name must be 80 characters or fewer."
                        sellNum == null || sellNum < 0.0 -> errorText = "Enter a valid selling price."
                        costNum == null || costNum < 0.0 -> errorText = "Enter a valid cost price."
                        qtyNum == null || qtyNum < 0L -> errorText = "Enter a valid stock quantity."
                        reorderNum == null || reorderNum < 0L -> errorText = "Enter a valid low-stock threshold."
                        else -> onSave(
                            ProductDraft(
                                id = existingProduct?.id,
                                name = trimmedName,
                                sku = sku.trim(),
                                category = category,
                                unitPrice = sellNum,
                                costPrice = costNum,
                                quantity = qtyNum,
                                reorderLevel = reorderNum,
                                unit = unit,
                                supplier = supplier.trim()
                            )
                        )
                    }
                },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_product_button")
            ) {
                Text(if (isBusy) "Saving..." else if (existingProduct == null) "Save Product" else "Update Product")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordSaleSheet(
    products: List<Product>,
    initialProduct: Product?,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmSale: (Product, Long, PaymentMethod, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val inStockProducts = remember(products) { products.filter { it.quantity > 0L } }
    var selectedProduct by remember {
        mutableStateOf(
            initialProduct?.takeIf { it.quantity > 0L } ?: inStockProducts.firstOrNull()
        )
    }
    var saleQty by remember { mutableLongStateOf(1L) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Record Sale",
                style = MaterialTheme.typography.headlineSmall
            )

            if (inStockProducts.isEmpty()) {
                Text(
                    text = "All products are currently out of stock. Restock an item before recording a sale.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                    Text("Close")
                }
            } else {
                Text("Select Product", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(inStockProducts, key = { it.id }) { prod ->
                        val isSelected = selectedProduct?.id == prod.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            else null,
                            modifier = Modifier.clickable {
                                selectedProduct = prod
                                saleQty = 1L
                            }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    text = prod.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${prod.quantity} ${prod.unit} • ${FormatUtils.formatCurrency(prod.unitPrice, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                selectedProduct?.let { prod ->
                    val remaining = (prod.quantity - saleQty).coerceAtLeast(0L)
                    val total = prod.unitPrice * saleQty
                    val profit = (prod.unitPrice - prod.costPrice) * saleQty

                    // Quantity Stepper
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Quantity (${prod.unit})", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = "Remaining after sale: $remaining",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (remaining <= prod.reorderLevel) LowStockAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = { if (saleQty > 1L) saleQty-- },
                                    enabled = saleQty > 1L
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = "$saleQty",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    onClick = { if (saleQty < prod.quantity) saleQty++ },
                                    enabled = saleQty < prod.quantity
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    if (remaining <= prod.reorderLevel) {
                        Surface(
                            color = LowStockAmberBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = LowStockAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (remaining == 0L) "This sale will sell out ${prod.name}!"
                                    else "Heads up: ${prod.name} will drop to low stock ($remaining left).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LowStockAmber
                                )
                            }
                        }
                    }

                    Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { pm ->
                            FilterChip(
                                selected = method == pm,
                                onClick = { method = pm },
                                label = { Text(pm.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(200) },
                        label = { Text("Note (optional)") },
                        placeholder = { Text("e.g. Regular customer") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Total Due", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = FormatUtils.formatCurrency(total, currency),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = "+${FormatUtils.formatCurrency(profit, currency, compactWhole = true)} profit",
                                style = MaterialTheme.typography.labelLarge,
                                color = HealthyEmerald
                            )
                        }
                    }

                    Button(
                        onClick = { onConfirmSale(prod, saleQty, method, note) },
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("confirm_sale_button")
                    ) {
                        Text(if (isBusy) "Recording..." else "Complete Sale")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestockSheet(
    product: Product,
    currency: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, RestockReason, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isAdding by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf(product.suggestedReorderQty.toString()) }
    var reason by remember { mutableStateOf(RestockReason.RESTOCK) }
    var note by remember { mutableStateOf("") }

    val amount = amountText.toLongOrNull() ?: 0L
    val delta = if (isAdding) amount else -amount
    val newStock = (product.quantity + delta).coerceAtLeast(0L)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Update Stock • ${product.name}",
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Current: ${product.quantity} ${product.unit}  •  Alert ≤ ${product.reorderLevel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isAdding,
                    onClick = { isAdding = true; reason = RestockReason.RESTOCK },
                    label = { Text("+ Restock / Return") }
                )
                FilterChip(
                    selected = !isAdding,
                    onClick = { isAdding = false; reason = RestockReason.ADJUSTMENT },
                    label = { Text("- Remove / Adjust") }
                )
            }

            if (isAdding) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5L, 10L, 20L, product.suggestedReorderQty).distinct().forEach { preset ->
                        FilterChip(
                            selected = amount == preset,
                            onClick = { amountText = preset.toString() },
                            label = { Text("+$preset") }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Units (${product.unit})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(200) },
                label = { Text("Supplier / Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${product.quantity} → $newStock ${product.unit}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (isAdding && amount > 0L) {
                        Text(
                            text = "Est. cost ${FormatUtils.formatCurrency(amount * product.costPrice, currency, compactWhole = true)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Button(
                onClick = { onConfirm(delta, reason, note) },
                enabled = !isBusy && amount > 0L,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_restock_button")
            ) {
                Text(if (isBusy) "Updating..." else if (isAdding) "Add $amount ${product.unit}" else "Remove $amount ${product.unit}")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopSettingsSheet(
    profile: ShopProfile,
    userEmail: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var shopName by remember { mutableStateOf(profile.shopName) }
    var ownerName by remember { mutableStateOf(profile.ownerName) }
    var currency by remember { mutableStateOf(profile.currencySymbol) }
    var alertsEnabled by remember { mutableStateOf(profile.lowStockAlertEnabled) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Shop Settings", style = MaterialTheme.typography.headlineSmall)
            if (userEmail.isNotBlank()) {
                Text(
                    text = "Signed in as $userEmail",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = shopName,
                onValueChange = { shopName = it.take(60) },
                label = { Text("Shop Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = ownerName,
                onValueChange = { ownerName = it.take(60) },
                label = { Text("Owner Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Currency Symbol", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ShopCatalog.currencies) { symbol ->
                    FilterChip(
                        selected = currency == symbol,
                        onClick = { currency = symbol },
                        leadingIcon = if (currency == symbol) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        label = { Text(symbol) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Low-Stock Alert Banner", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Highlight low and out-of-stock warnings on Home",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = alertsEnabled,
                    onCheckedChange = { alertsEnabled = it }
                )
            }

            Button(
                onClick = { onSave(shopName.ifBlank { "StockSense Shop" }, currency, ownerName, alertsEnabled) },
                enabled = !isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(if (isBusy) "Saving..." else "Save Settings")
            }

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
