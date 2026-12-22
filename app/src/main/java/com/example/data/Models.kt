package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    UPI("UPI"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CASH
    }
}

enum class RestockReason(val label: String) {
    RESTOCK("Restock"),
    ADJUSTMENT("Adjustment"),
    INITIAL("Initial Stock"),
    RETURN("Return");

    companion object {
        fun fromRaw(raw: String?): RestockReason =
            entries.firstOrNull { it.name == raw } ?: ADJUSTMENT
    }
}

enum class StockStatus(val label: String) {
    OUT_OF_STOCK("Out of Stock"),
    LOW_STOCK("Low Stock"),
    HEALTHY("In Stock")
}

enum class StockFilter(val label: String) {
    ALL("All"),
    LOW("Low Stock"),
    OUT("Out"),
    HEALTHY("Healthy")
}

enum class DateRangeFilter(val label: String) {
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    WEEK("7 Days"),
    ALL("All Time")
}

object ShopCatalog {
    val categories = listOf(
        "Groceries",
        "Beverages",
        "Bakery",
        "Household",
        "Personal Care",
        "Stationery",
        "Electronics",
        "General"
    )

    val units = listOf("pcs", "pack", "box", "bottle", "bag", "kg", "liter", "set")

    val currencies = listOf("$", "₹", "€", "£", "¥", "A$", "C$")
}

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val sku: String = "",
    val category: String = "General",
    val unitPrice: Double = 0.0,
    val costPrice: Double = 0.0,
    val quantity: Long = 0L,
    val reorderLevel: Long = 5L,
    val unit: String = "pcs",
    val supplier: String = "",
    val totalSold: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val status: StockStatus
        get() = when {
            quantity <= 0L -> StockStatus.OUT_OF_STOCK
            quantity <= reorderLevel -> StockStatus.LOW_STOCK
            else -> StockStatus.HEALTHY
        }

    val stockValue: Double
        get() = (quantity.coerceAtLeast(0L)) * costPrice

    val suggestedReorderQty: Long
        get() = if (reorderLevel <= 0L) 10L else (reorderLevel * 3L - quantity).coerceAtLeast(reorderLevel)

    val estimatedReorderCost: Double
        get() = suggestedReorderQty * costPrice
}

@Keep
@IgnoreExtraProperties
data class Sale(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val category: String = "General",
    val quantity: Long = 1L,
    val unitPrice: Double = 0.0,
    val costPrice: Double = 0.0,
    val totalAmount: Double = 0.0,
    val profitAmount: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.name,
    val note: String = "",
    val saleDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val method: PaymentMethod
        get() = PaymentMethod.fromRaw(paymentMethod)
}

@Keep
@IgnoreExtraProperties
data class RestockLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val productName: String = "",
    val delta: Long = 0L,
    val previousQty: Long = 0L,
    val newQty: Long = 0L,
    val reason: String = RestockReason.RESTOCK.name,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val movementReason: RestockReason
        get() = RestockReason.fromRaw(reason)
}

@Keep
@IgnoreExtraProperties
data class ShopProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shopName: String = "My Shop",
    val currencySymbol: String = "$",
    val ownerName: String = "",
    val lowStockAlertEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ProductDraft(
    val id: String? = null,
    val name: String,
    val sku: String = "",
    val category: String = "General",
    val unitPrice: Double,
    val costPrice: Double,
    val quantity: Long,
    val reorderLevel: Long,
    val unit: String = "pcs",
    val supplier: String = ""
)

data class DailySalesPoint(
    val dateKey: String,
    val shortLabel: String,
    val revenue: Double,
    val profit: Double,
    val units: Long,
    val count: Int
)

data class CategorySalesPoint(
    val category: String,
    val revenue: Double,
    val units: Long,
    val share: Float
)

data class TopProductStat(
    val productId: String,
    val productName: String,
    val category: String,
    val unitsSold: Long,
    val revenue: Double,
    val currentStock: Long?,
    val stockStatus: StockStatus?
)

data class DashboardSummary(
    val todayRevenue: Double = 0.0,
    val todayProfit: Double = 0.0,
    val todayUnits: Long = 0L,
    val todaySalesCount: Int = 0,
    val weekRevenue: Double = 0.0,
    val inventoryValue: Double = 0.0,
    val totalProducts: Int = 0,
    val totalUnitsInStock: Long = 0L,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val estimatedRestockBudget: Double = 0.0,
    val revenueDeltaPercent: Int? = null
)
