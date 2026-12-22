package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.max

class StockSenseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access your shop data.")

    private fun productsRef(uid: String) =
        db.collection("users").document(uid).collection("products")

    private fun salesRef(uid: String) =
        db.collection("users").document(uid).collection("sales")

    private fun restockLogsRef(uid: String) =
        db.collection("users").document(uid).collection("restockLogs")

    private fun profileDocRef(uid: String) =
        db.collection("users").document(uid).collection("profile").document("shop")

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/products"
        emitAll(
            productsRef(userId)
                .orderBy("name", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeSales(userId: String): Flow<List<Sale>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/sales"
        emitAll(
            salesRef(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(250)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Sale::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRestockLogs(userId: String): Flow<List<RestockLog>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/restockLogs"
        emitAll(
            restockLogsRef(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RestockLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeShopProfile(userId: String): Flow<ShopProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/profile/shop"
        emitAll(
            profileDocRef(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            ShopProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, userId, OperationType.GET, path)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: error
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    suspend fun addProduct(draft: ProductDraft): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val clean = validateProductDraft(draft)
            val docRef = productsRef(uid).document()
            val logRef = restockLogsRef(uid).document()
            path = docRef.path

            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "userId" to uid,
                    "name" to clean.name,
                    "sku" to clean.sku,
                    "category" to clean.category,
                    "unitPrice" to clean.unitPrice,
                    "costPrice" to clean.costPrice,
                    "quantity" to clean.quantity,
                    "reorderLevel" to clean.reorderLevel,
                    "unit" to clean.unit,
                    "supplier" to clean.supplier,
                    "totalSold" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (clean.quantity > 0L) {
                batch.set(
                    logRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to docRef.id,
                        "productName" to clean.name,
                        "delta" to clean.quantity,
                        "previousQty" to 0L,
                        "newQty" to clean.quantity,
                        "reason" to RestockReason.INITIAL.name,
                        "note" to "Opening inventory count",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(productId: String, draft: ProductDraft): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "Product ID is required." }
            val clean = validateProductDraft(draft)
            val docRef = productsRef(uid).document(productId)
            path = docRef.path

            docRef.update(
                mapOf(
                    "name" to clean.name,
                    "sku" to clean.sku,
                    "category" to clean.category,
                    "unitPrice" to clean.unitPrice,
                    "costPrice" to clean.costPrice,
                    "quantity" to clean.quantity,
                    "reorderLevel" to clean.reorderLevel,
                    "unit" to clean.unit,
                    "supplier" to clean.supplier,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "Product ID is required." }
            val docRef = productsRef(uid).document(productId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adjustStock(
        productId: String,
        delta: Long,
        reason: RestockReason,
        note: String = ""
    ): Result<Long> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products/$productId"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "Product ID is required." }
            require(delta != 0L) { "Stock change cannot be zero." }
            require(delta in -1_000_000L..1_000_000L) { "Stock adjustment is out of range." }
            val cleanNote = note.trim().take(200)
            val prodRef = productsRef(uid).document(productId)
            val logRef = restockLogsRef(uid).document()
            path = prodRef.path

            val newQty = db.runTransaction { txn ->
                val snapshot = txn.get(prodRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException("This product no longer exists.")
                }
                val prevQty = snapshot.getLong("quantity") ?: 0L
                val prodName = snapshot.getString("name").orEmpty().ifBlank { "Product" }
                val updatedQty = max(0L, prevQty + delta).coerceAtMost(1_000_000L)
                val actualDelta = updatedQty - prevQty

                txn.update(
                    prodRef,
                    mapOf(
                        "quantity" to updatedQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                txn.set(
                    logRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to productId,
                        "productName" to prodName.take(80),
                        "delta" to actualDelta,
                        "previousQty" to prevQty,
                        "newQty" to updatedQty,
                        "reason" to reason.name,
                        "note" to cleanNote,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                updatedQty
            }.await()

            Result.success(newQty)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun recordSale(
        productId: String,
        quantity: Long,
        paymentMethod: PaymentMethod,
        note: String = "",
        saleDate: String = FormatUtils.todayKey()
    ): Result<Double> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sales"
        return try {
            val uid = requireUserId()
            require(productId.isNotBlank()) { "Please select a product." }
            require(quantity in 1L..100_000L) { "Quantity must be between 1 and 100,000." }
            require(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$").matches(saleDate)) {
                "Invalid sale date format."
            }
            val cleanNote = note.trim().take(200)
            val prodRef = productsRef(uid).document(productId)
            val saleRef = salesRef(uid).document()
            path = saleRef.path

            val totalAmount = db.runTransaction { txn ->
                val snapshot = txn.get(prodRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException("Selected product was not found.")
                }
                val currentQty = snapshot.getLong("quantity") ?: 0L
                val currentSold = snapshot.getLong("totalSold") ?: 0L
                val name = snapshot.getString("name").orEmpty().ifBlank { "Item" }
                val category = snapshot.getString("category").orEmpty().ifBlank { "General" }
                val unitPrice = snapshot.getDouble("unitPrice") ?: 0.0
                val costPrice = snapshot.getDouble("costPrice") ?: 0.0

                if (currentQty < quantity) {
                    throw IllegalStateException("Only $currentQty left in stock for $name.")
                }

                val newQty = currentQty - quantity
                val newSold = (currentSold + quantity).coerceAtMost(10_000_000L)
                val total = (unitPrice * quantity).coerceIn(0.0, 100_000_000.0)
                val profit = ((unitPrice - costPrice) * quantity).coerceIn(-100_000_000.0, 100_000_000.0)

                txn.update(
                    prodRef,
                    mapOf(
                        "quantity" to newQty,
                        "totalSold" to newSold,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                txn.set(
                    saleRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to productId,
                        "productName" to name.take(80),
                        "category" to category.take(40),
                        "quantity" to quantity,
                        "unitPrice" to unitPrice,
                        "costPrice" to costPrice,
                        "totalAmount" to total,
                        "profitAmount" to profit,
                        "paymentMethod" to paymentMethod.name,
                        "note" to cleanNote,
                        "saleDate" to saleDate,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                total
            }.await()

            Result.success(totalAmount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun voidSale(sale: Sale): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sales/${sale.id}"
        return try {
            val uid = requireUserId()
            require(sale.id.isNotBlank()) { "Sale ID is required." }
            val saleRef = salesRef(uid).document(sale.id)
            path = saleRef.path

            db.runTransaction { txn ->
                val saleSnap = txn.get(saleRef)
                if (!saleSnap.exists()) return@runTransaction

                val prodRef = if (sale.productId.isNotBlank()) {
                    productsRef(uid).document(sale.productId)
                } else {
                    null
                }
                val prodSnap = prodRef?.let { txn.get(it) }

                if (prodRef != null && prodSnap != null && prodSnap.exists()) {
                    val prevQty = prodSnap.getLong("quantity") ?: 0L
                    val prevSold = prodSnap.getLong("totalSold") ?: 0L
                    txn.update(
                        prodRef,
                        mapOf(
                            "quantity" to (prevQty + sale.quantity).coerceAtMost(1_000_000L),
                            "totalSold" to max(0L, prevSold - sale.quantity),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                txn.delete(saleRef)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveShopProfile(
        shopName: String,
        currencySymbol: String,
        ownerName: String,
        lowStockAlertEnabled: Boolean
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/profile/shop"
        return try {
            val uid = requireUserId()
            val cleanShop = shopName.trim()
            val cleanCurrency = currencySymbol.trim().ifEmpty { "$" }.take(4)
            val cleanOwner = ownerName.trim().take(60)
            require(cleanShop.length in 1..60) { "Shop name must be 1 to 60 characters." }

            val docRef = profileDocRef(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "shopName" to cleanShop,
                        "currencySymbol" to cleanCurrency,
                        "ownerName" to cleanOwner,
                        "lowStockAlertEnabled" to lowStockAlertEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "shopName" to cleanShop,
                        "currencySymbol" to cleanCurrency,
                        "ownerName" to cleanOwner,
                        "lowStockAlertEnabled" to lowStockAlertEnabled,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun loadStarterCatalog(): Result<Int> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/products"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val days = FormatUtils.lastNDays(7)
            val starterItems = listOf(
                ProductDraft(name = "Arabica Coffee Beans", sku = "BEV-101", category = "Beverages", unitPrice = 14.50, costPrice = 8.00, quantity = 18, reorderLevel = 6, unit = "bag", supplier = "Roast House"),
                ProductDraft(name = "Organic Oat Milk", sku = "BEV-104", category = "Beverages", unitPrice = 4.75, costPrice = 2.60, quantity = 4, reorderLevel = 8, unit = "bottle", supplier = "Green Dairy"),
                ProductDraft(name = "Sourdough Country Loaf", sku = "BAK-201", category = "Bakery", unitPrice = 6.50, costPrice = 3.20, quantity = 0, reorderLevel = 5, unit = "pcs", supplier = "Corner Hearth"),
                ProductDraft(name = "Green Tea Tin", sku = "BEV-108", category = "Beverages", unitPrice = 9.90, costPrice = 5.40, quantity = 14, reorderLevel = 5, unit = "box", supplier = "Leaf & Co."),
                ProductDraft(name = "Extra Virgin Olive Oil", sku = "GRO-302", category = "Groceries", unitPrice = 16.00, costPrice = 9.80, quantity = 3, reorderLevel = 5, unit = "bottle", supplier = "Sun Harvest"),
                ProductDraft(name = "Bamboo Dish Brush", sku = "HOU-401", category = "Household", unitPrice = 7.25, costPrice = 3.10, quantity = 22, reorderLevel = 6, unit = "pcs", supplier = "Earth Goods"),
                ProductDraft(name = "Dot-Grid Notebook", sku = "STA-501", category = "Stationery", unitPrice = 12.00, costPrice = 5.50, quantity = 2, reorderLevel = 5, unit = "pcs", supplier = "Paper Studio"),
                ProductDraft(name = "Shea Hand Cream", sku = "PER-602", category = "Personal Care", unitPrice = 8.50, costPrice = 4.20, quantity = 11, reorderLevel = 4, unit = "pack", supplier = "Botanica")
            )

            val createdIds = mutableListOf<Pair<String, ProductDraft>>()
            starterItems.forEach { item ->
                val ref = productsRef(uid).document()
                createdIds.add(ref.id to item)
                val soldCount = when (item.sku) {
                    "BEV-101" -> 12L
                    "BEV-104" -> 15L
                    "BAK-201" -> 10L
                    "GRO-302" -> 7L
                    "STA-501" -> 6L
                    else -> 4L
                }
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to item.name,
                        "sku" to item.sku,
                        "category" to item.category,
                        "unitPrice" to item.unitPrice,
                        "costPrice" to item.costPrice,
                        "quantity" to item.quantity,
                        "reorderLevel" to item.reorderLevel,
                        "unit" to item.unit,
                        "supplier" to item.supplier,
                        "totalSold" to soldCount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            // Seed a few sample recent sales across the past 7 days so charts are immediately informative
            val sampleSales = listOf(
                Triple(0, days[6].first, 2L to PaymentMethod.CARD),
                Triple(1, days[6].first, 3L to PaymentMethod.UPI),
                Triple(3, days[6].first, 1L to PaymentMethod.CASH),
                Triple(0, days[5].first, 3L to PaymentMethod.CARD),
                Triple(2, days[5].first, 4L to PaymentMethod.CASH),
                Triple(1, days[4].first, 5L to PaymentMethod.UPI),
                Triple(4, days[4].first, 2L to PaymentMethod.CARD),
                Triple(5, days[3].first, 3L to PaymentMethod.CASH),
                Triple(6, days[2].first, 4L to PaymentMethod.CARD),
                Triple(0, days[1].first, 4L to PaymentMethod.UPI),
                Triple(2, days[1].first, 3L to PaymentMethod.CASH),
                Triple(7, days[0].first, 3L to PaymentMethod.CARD)
            )
            sampleSales.forEach { (idx, dateKey, qtyAndMethod) ->
                val (prodId, prod) = createdIds[idx]
                val (qty, method) = qtyAndMethod
                val sRef = salesRef(uid).document()
                batch.set(
                    sRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to prodId,
                        "productName" to prod.name,
                        "category" to prod.category,
                        "quantity" to qty,
                        "unitPrice" to prod.unitPrice,
                        "costPrice" to prod.costPrice,
                        "totalAmount" to prod.unitPrice * qty,
                        "profitAmount" to (prod.unitPrice - prod.costPrice) * qty,
                        "paymentMethod" to method.name,
                        "note" to "Sample starter sale",
                        "saleDate" to dateKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            path = productsRef(uid).path
            batch.commit().await()
            Result.success(starterItems.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun validateProductDraft(draft: ProductDraft): ProductDraft {
        val cleanName = draft.name.trim()
        val cleanSku = draft.sku.trim().take(32)
        val cleanCategory = draft.category.trim().ifEmpty { "General" }.take(40)
        val cleanUnit = draft.unit.trim().ifEmpty { "pcs" }.take(20)
        val cleanSupplier = draft.supplier.trim().take(80)

        require(cleanName.length in 1..80) { "Product name must be 1 to 80 characters." }
        require(draft.unitPrice in 0.0..1_000_000.0) { "Selling price must be between 0 and 1,000,000." }
        require(draft.costPrice in 0.0..1_000_000.0) { "Cost price must be between 0 and 1,000,000." }
        require(draft.quantity in 0L..1_000_000L) { "Stock quantity must be between 0 and 1,000,000." }
        require(draft.reorderLevel in 0L..100_000L) { "Low-stock alert level must be between 0 and 100,000." }

        return draft.copy(
            name = cleanName,
            sku = cleanSku,
            category = cleanCategory,
            unit = cleanUnit,
            supplier = cleanSupplier
        )
    }
}
