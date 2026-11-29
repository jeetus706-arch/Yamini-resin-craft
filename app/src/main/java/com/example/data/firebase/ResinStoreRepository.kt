package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.ResinOrder
import com.example.data.model.ResinProduct
import com.example.data.model.StoreSettings
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ResinStoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    // --- Store Settings (Seller UPI & Shop Config) ---

    fun observeStoreSettings(): Flow<StoreSettings?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("store_settings").document("config")
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            StoreSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, docRef.path, uid) }
        )
    }

    suspend fun saveStoreSettings(settings: StoreSettings): Result<Unit> {
        val path = "store_settings/config"
        return try {
            val uid = requireUserId()
            val shopName = settings.shopName.trim().take(60)
            val payeeName = settings.sellerPayeeName.trim().take(60)
            require(shopName.length >= 2) { "Shop name must be at least 2 characters." }
            require(payeeName.length >= 2) { "Payee name must be at least 2 characters." }

            val docRef = db.collection("store_settings").document("config")
            val existingSnap = docRef.get().await()

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "ownerUid" to uid,
                    "shopName" to shopName,
                    "sellerPayeeName" to payeeName,
                    "sellerUpiId" to settings.sellerUpiId.trim().take(80),
                    "sellerUpiNumber" to settings.sellerUpiNumber.trim().take(20),
                    "sellerPhone" to settings.sellerPhone.trim().take(20),
                    "sellerCity" to settings.sellerCity.trim().take(60),
                    "shopTagline" to settings.shopTagline.trim().take(140),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "shopName" to shopName,
                    "sellerPayeeName" to payeeName,
                    "sellerUpiId" to settings.sellerUpiId.trim().take(80),
                    "sellerUpiNumber" to settings.sellerUpiNumber.trim().take(20),
                    "sellerPhone" to settings.sellerPhone.trim().take(20),
                    "sellerCity" to settings.sellerCity.trim().take(60),
                    "shopTagline" to settings.shopTagline.trim().take(140),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Buyer / User Profile ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, docRef.path, uid) }
        )
    }

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val fullName = profile.fullName.trim().take(80)
            require(fullName.isNotEmpty()) { "Full name is required." }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existingSnap = docRef.get().await()

            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to fullName,
                    "email" to (profile.email.ifBlank { auth.currentUser?.email.orEmpty() }).trim().take(120),
                    "phone" to profile.phone.trim().take(20),
                    "addressLine" to profile.addressLine.trim().take(200),
                    "city" to profile.city.trim().take(60),
                    "state" to profile.state.trim().take(60),
                    "pincode" to profile.pincode.trim().take(12),
                    "buyerUpiId" to profile.buyerUpiId.trim().take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val payload = mapOf(
                    "fullName" to fullName,
                    "email" to (profile.email.ifBlank { auth.currentUser?.email.orEmpty() }).trim().take(120),
                    "phone" to profile.phone.trim().take(20),
                    "addressLine" to profile.addressLine.trim().take(200),
                    "city" to profile.city.trim().take(60),
                    "state" to profile.state.trim().take(60),
                    "pincode" to profile.pincode.trim().take(12),
                    "buyerUpiId" to profile.buyerUpiId.trim().take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- Resin Products Catalog ---

    fun observeCatalogProducts(): Flow<List<ResinProduct>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection(path)
                .whereEqualTo("available", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ResinProduct::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeSellerProducts(sellerUid: String, isBootstrapAdmin: Boolean): Flow<List<ResinProduct>> = flow {
        val uid = requireUserId()
        val path = "products"
        val query = if (isBootstrapAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("sellerUid", sellerUid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ResinProduct::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun saveProduct(product: ResinProduct): Result<Unit> {
        var docPath = "products"
        return try {
            val uid = requireUserId()
            val title = product.title.trim().take(100)
            val category = product.category.trim().take(40)
            require(title.length >= 2) { "Product title must be at least 2 characters." }
            require(category.length >= 2) { "Please choose a category." }
            require(product.priceInr > 0 && product.priceInr <= 500000.0) { "Enter a valid price between ₹1 and ₹5,00,000." }
            require(product.stock in 0L..10000L) { "Stock must be between 0 and 10,000." }
            val boundedPhotos = product.photos.take(3).map { it.take(180000) }

            if (product.id.isBlank()) {
                val docRef = db.collection("products").document()
                docPath = docRef.path
                val payload = mapOf(
                    "sellerUid" to uid,
                    "title" to title,
                    "category" to category,
                    "priceInr" to product.priceInr,
                    "description" to product.description.trim().take(1500),
                    "dimensions" to product.dimensions.trim().take(80),
                    "resinType" to product.resinType.trim().take(80),
                    "colors" to product.colors.trim().take(120),
                    "weight" to product.weight.trim().take(40),
                    "makingTime" to product.makingTime.trim().take(60),
                    "careInstructions" to product.careInstructions.trim().take(400),
                    "stock" to product.stock,
                    "available" to product.available,
                    "customizable" to product.customizable,
                    "photos" to boundedPhotos,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = db.collection("products").document(product.id)
                docPath = docRef.path
                val payload = mapOf(
                    "title" to title,
                    "category" to category,
                    "priceInr" to product.priceInr,
                    "description" to product.description.trim().take(1500),
                    "dimensions" to product.dimensions.trim().take(80),
                    "resinType" to product.resinType.trim().take(80),
                    "colors" to product.colors.trim().take(120),
                    "weight" to product.weight.trim().take(40),
                    "makingTime" to product.makingTime.trim().take(60),
                    "careInstructions" to product.careInstructions.trim().take(400),
                    "stock" to product.stock,
                    "available" to product.available,
                    "customizable" to product.customizable,
                    "photos" to boundedPhotos,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val path = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank()) { "Invalid product ID" }
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Orders & UPI Payments ---

    fun observeBuyerOrders(buyerUid: String): Flow<List<ResinOrder>> = flow {
        val uid = requireUserId()
        check(uid == buyerUid) { "Signed-in user mismatch" }
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("buyerUid", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ResinOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    fun observeSellerOrders(sellerUid: String, isBootstrapAdmin: Boolean): Flow<List<ResinOrder>> = flow {
        val uid = requireUserId()
        val path = "orders"
        val query = if (isBootstrapAdmin) {
            db.collection(path)
        } else {
            db.collection(path).whereEqualTo("sellerUid", sellerUid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ResinOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun placeOrder(
        product: ResinProduct,
        quantity: Long,
        customNote: String,
        buyerName: String,
        buyerPhone: String,
        buyerAddress: String,
        buyerUpiId: String,
        sellerUpiId: String,
        sellerUpiNumber: String,
        paymentMethod: PaymentMethod,
        paymentStatus: PaymentStatus,
        upiTransactionRef: String
    ): Result<String> {
        var docPath = "orders"
        return try {
            val uid = requireUserId()
            val cleanName = buyerName.trim().take(80)
            val cleanPhone = buyerPhone.trim().take(20)
            val cleanAddress = buyerAddress.trim().take(300)
            require(cleanName.length >= 2) { "Please enter recipient's full name." }
            require(cleanPhone.length >= 7) { "Please enter a valid contact number." }
            require(cleanAddress.length >= 5) { "Please enter complete delivery address." }
            require(quantity in 1L..50L) { "Quantity must be between 1 and 50." }

            val totalAmount = product.priceInr * quantity
            val docRef = db.collection("orders").document()
            docPath = docRef.path

            val safePaymentStatus = if (paymentStatus == PaymentStatus.PAID_REPORTED) {
                PaymentStatus.PAID_REPORTED.name
            } else {
                PaymentStatus.PENDING.name
            }

            val payload = mapOf(
                "buyerUid" to uid,
                "sellerUid" to product.sellerUid,
                "productId" to product.id,
                "productTitle" to product.title.trim().take(120),
                "productPhoto" to product.photos.firstOrNull().orEmpty().take(180000),
                "quantity" to quantity,
                "unitPriceInr" to product.priceInr,
                "totalAmountInr" to totalAmount,
                "customNote" to customNote.trim().take(300),
                "buyerName" to cleanName,
                "buyerPhone" to cleanPhone,
                "buyerAddress" to cleanAddress,
                "buyerUpiId" to buyerUpiId.trim().take(80),
                "sellerUpiId" to sellerUpiId.trim().take(80),
                "sellerUpiNumber" to sellerUpiNumber.trim().take(20),
                "paymentMethod" to paymentMethod.name,
                "paymentStatus" to safePaymentStatus,
                "upiTransactionRef" to upiTransactionRef.trim().take(80),
                "status" to OrderStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitUpiPayment(
        orderId: String,
        buyerUpiId: String,
        upiTransactionRef: String
    ): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            require(upiTransactionRef.trim().length >= 4) { "Please enter your UPI Transaction / UTR Reference ID." }

            db.collection("orders").document(orderId).update(
                mapOf(
                    "buyerUpiId" to buyerUpiId.trim().take(80),
                    "upiTransactionRef" to upiTransactionRef.trim().take(80),
                    "paymentStatus" to PaymentStatus.PAID_REPORTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelOrderByBuyer(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrderStatusBySeller(
        orderId: String,
        newStatus: OrderStatus,
        newPaymentStatus: PaymentStatus
    ): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "Order ID is required." }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to newStatus.name,
                    "paymentStatus" to newPaymentStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
