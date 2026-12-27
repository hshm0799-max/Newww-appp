package com.example.data

import com.example.security.SecurityGuard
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
import kotlin.random.Random

class JalMartRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to shop on JalMart.")

    fun observeCart(userId: String): Flow<List<ShopCartItem>> = flow {
        val path = "users/$userId/shop_cart"
        emitAll(
            db.collection("users").document(userId).collection("shop_cart")
                .snapshots()
                .map { it.toObjects(ShopCartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e -> logIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    fun observeWishlist(userId: String): Flow<List<ShopWishlistItem>> = flow {
        val path = "users/$userId/shop_wishlist"
        emitAll(
            db.collection("users").document(userId).collection("shop_wishlist")
                .snapshots()
                .map { it.toObjects(ShopWishlistItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e -> logIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    fun observeAddresses(userId: String): Flow<List<ShopAddress>> = flow {
        val path = "users/$userId/shop_addresses"
        emitAll(
            db.collection("users").document(userId).collection("shop_addresses")
                .snapshots()
                .map { it.toObjects(ShopAddress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { e -> logIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    fun observeOrders(userId: String): Flow<List<ShopOrder>> = flow {
        val path = "users/$userId/shop_orders"
        emitAll(
            db.collection("users").document(userId).collection("shop_orders")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ShopOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> logIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    fun observeReviews(productId: String): Flow<List<ShopReview>> = flow {
        if (!SecurityGuard.isValidFirestoreId(productId)) {
            emit(emptyList()); return@flow
        }
        val path = "shop_reviews"
        emitAll(
            db.collection("shop_reviews")
                .whereEqualTo("productId", productId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ShopReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { e -> logIfActive(e, OperationType.LIST, path); throw e }
        )
    }

    suspend fun setCartQuantity(productId: String, quantity: Int): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (!SecurityGuard.isValidFirestoreId(productId)) return Result.failure(IllegalArgumentException("Invalid product."))
        val ref = db.collection("users").document(uid).collection("shop_cart").document(productId)
        return try {
            if (quantity <= 0) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "productId" to productId,
                        "quantity" to quantity.coerceIn(1, 20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleWishlist(productId: String, currentlyWishlisted: Boolean): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (!SecurityGuard.isValidFirestoreId(productId)) return Result.failure(IllegalArgumentException("Invalid product."))
        val ref = db.collection("users").document(uid).collection("shop_wishlist").document(productId)
        return try {
            if (currentlyWishlisted) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "productId" to productId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun saveAddress(
        fullName: String,
        phone: String,
        pincode: String,
        addressLine: String,
        city: String,
        label: AddressLabel
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = SecurityGuard.sanitizeSingleLine(fullName, 60)
        val cleanPhone = phone.filter(Char::isDigit).take(10)
        val cleanPin = pincode.filter(Char::isDigit).take(6)
        val cleanLine = SecurityGuard.sanitizeSingleLine(addressLine, 160)
        val cleanCity = SecurityGuard.sanitizeSingleLine(city, 50)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Enter full name."))
        if (!Regex("^[0-9]{10}$").matches(cleanPhone)) return Result.failure(IllegalArgumentException("Enter valid 10-digit mobile number."))
        if (!Regex("^[1-9][0-9]{5}$").matches(cleanPin)) return Result.failure(IllegalArgumentException("Enter valid 6-digit Indian pincode."))
        if (cleanLine.length < 5) return Result.failure(IllegalArgumentException("Enter complete street/house address."))
        if (cleanCity.length < 2) return Result.failure(IllegalArgumentException("Enter city name."))

        val ref = db.collection("users").document(uid).collection("shop_addresses").document()
        return try {
            ref.set(
                mapOf(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "pincode" to cleanPin,
                    "addressLine" to cleanLine,
                    "city" to cleanCity,
                    "label" to label.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = db.collection("users").document(uid).collection("shop_addresses").document(addressId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun placeOrderWithPoints(
        cartItems: List<ShopCartItem>,
        address: ShopAddress,
        paymentMode: PaymentMode,
        applyPointsDiscount: Boolean
    ): Result<ShopOrder> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (cartItems.isEmpty()) return Result.failure(IllegalArgumentException("Your cart is empty."))

        val userRef = db.collection("users").document(uid)
        val walletRef = userRef.collection("reward_wallet").document("summary")
        val orderRef = userRef.collection("shop_orders").document()
        val txRef = userRef.collection("point_transactions").document()
        val dayKey = LeakDetector.todayKey()
        val orderCode = "JM-${Random.nextInt(1000, 9999)}"
        val totalCount = cartItems.sumOf { it.quantity.coerceIn(1, 20) }.coerceIn(1, 100)
        val summary = cartItems.mapNotNull { item ->
            val p = JalMartCatalog.productById(item.productId) ?: return@mapNotNull null
            "${item.quantity}x ${p.title.take(36)}"
        }.joinToString(", ").take(400).ifBlank { "$totalCount item(s)" }
        val shipping = "${address.fullName}, ${address.addressLine}, ${address.city} - ${address.pincode} (${address.phone})".take(260)

        return try {
            val created = db.runTransaction { tx ->
                val walletSnap = tx.get(walletRef)
                val availablePts = if (walletSnap.exists()) (walletSnap.getLong("balancePoints") ?: 0L).toInt().coerceAtLeast(0) else 0
                val curRedeemed = if (walletSnap.exists()) (walletSnap.getLong("totalRedeemed") ?: 0L).toInt().coerceAtLeast(0) else 0

                val calc = JalMartCatalog.calculateCheckoutBreakdown(cartItems, availablePts, applyPointsDiscount)
                if (calc.pointsUsed > 0) {
                    tx.update(
                        walletRef,
                        mapOf(
                            "balancePoints" to (availablePts - calc.pointsUsed).coerceAtLeast(0),
                            "totalRedeemed" to (curRedeemed + calc.pointsUsed).coerceIn(0, 1_000_000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "txType" to RewardTxType.REDEEM_BOOKING.name,
                            "points" to calc.pointsUsed,
                            "title" to "JalMart Order $orderCode".take(100),
                            "rupeeValue" to calc.discountInr,
                            "dayKey" to dayKey,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tx.set(
                    orderRef,
                    mapOf(
                        "userId" to uid,
                        "orderCode" to orderCode,
                        "itemCount" to totalCount,
                        "itemsSummary" to summary,
                        "shippingAddress" to shipping,
                        "paymentMode" to paymentMode.name,
                        "subtotalInr" to calc.subtotalInr,
                        "pointsUsed" to calc.pointsUsed,
                        "discountInr" to calc.discountInr,
                        "deliveryFeeInr" to calc.deliveryFeeInr,
                        "gstInr" to calc.gstInr,
                        "finalTotalInr" to calc.finalTotalInr,
                        "status" to OrderStatus.PLACED.name,
                        "dayKey" to dayKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                cartItems.forEach { item ->
                    if (SecurityGuard.isValidFirestoreId(item.productId)) {
                        tx.delete(userRef.collection("shop_cart").document(item.productId))
                    }
                }

                ShopOrder(
                    id = orderRef.id,
                    userId = uid,
                    orderCode = orderCode,
                    itemCount = totalCount,
                    itemsSummary = summary,
                    shippingAddress = shipping,
                    paymentMode = paymentMode.name,
                    subtotalInr = calc.subtotalInr,
                    pointsUsed = calc.pointsUsed,
                    discountInr = calc.discountInr,
                    deliveryFeeInr = calc.deliveryFeeInr,
                    gstInr = calc.gstInr,
                    finalTotalInr = calc.finalTotalInr,
                    status = OrderStatus.PLACED.name,
                    dayKey = dayKey
                )
            }.await()
            Result.success(created)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, orderRef.path)
            Result.failure(e)
        }
    }

    suspend fun cancelOrderAndRefundPoints(order: ShopOrder): Result<Int> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val userRef = db.collection("users").document(uid)
        val orderRef = userRef.collection("shop_orders").document(order.id)
        val walletRef = userRef.collection("reward_wallet").document("summary")
        val txRef = userRef.collection("point_transactions").document()
        val dayKey = LeakDetector.todayKey()
        return try {
            val refunded = db.runTransaction { tx ->
                val oSnap = tx.get(orderRef)
                if (oSnap.getString("status") == OrderStatus.CANCELLED.name) return@runTransaction 0
                val pts = (oSnap.getLong("pointsUsed") ?: 0L).toInt().coerceAtLeast(0)
                tx.update(
                    orderRef,
                    mapOf(
                        "status" to OrderStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (pts > 0) {
                    val wSnap = tx.get(walletRef)
                    val curBalance = (wSnap.getLong("balancePoints") ?: 0L).toInt().coerceAtLeast(0)
                    val curRedeemed = (wSnap.getLong("totalRedeemed") ?: 0L).toInt().coerceAtLeast(0)
                    tx.update(
                        walletRef,
                        mapOf(
                            "balancePoints" to (curBalance + pts).coerceIn(0, 1_000_000),
                            "totalRedeemed" to (curRedeemed - pts).coerceAtLeast(0),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "txType" to RewardTxType.REFUND_BOOKING.name,
                            "points" to pts,
                            "title" to "Refund Order ${order.orderCode}".take(100),
                            "rupeeValue" to RewardsCalculator.pointsToRupees(pts),
                            "dayKey" to dayKey,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                pts
            }.await()
            Result.success(refunded)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, orderRef.path)
            Result.failure(e)
        }
    }

    suspend fun postReview(productId: String, authorName: String, rating: Int, comment: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanComment = SecurityGuard.sanitizeMultiLine(comment, 400)
        if (cleanComment.length < 3) return Result.failure(IllegalArgumentException("Write at least 3 characters."))
        val ref = db.collection("shop_reviews").document()
        return try {
            ref.set(
                mapOf(
                    "productId" to productId,
                    "authorId" to uid,
                    "authorName" to SecurityGuard.sanitizeSingleLine(authorName, 50).ifBlank { "Buyer" },
                    "rating" to rating.coerceIn(1, 5),
                    "comment" to cleanComment,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deleteReview(reviewId: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = db.collection("shop_reviews").document(reviewId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    private fun logIfActive(error: Throwable, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        val ex = fsError ?: (error as? Exception)
        if (ex != null && auth.currentUser != null) handleFirestoreError(ex, op, path)
    }
}
