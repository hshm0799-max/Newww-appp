package com.example.data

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

class ReelsRewardsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeReels(userId: String): Flow<List<ReelEntry>> = flow {
        val path = "users/$userId/reels"
        emitAll(
            db.collection("users").document(userId).collection("reels")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReelEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeWallet(userId: String): Flow<RewardWallet> = flow {
        val path = "users/$userId/reward_wallet/summary"
        emitAll(
            db.collection("users").document(userId).collection("reward_wallet").document("summary")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            RewardWallet::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: RewardWallet(userId = userId)
                    } else {
                        RewardWallet(userId = userId)
                    }
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<PointTransaction>> = flow {
        val path = "users/$userId/point_transactions"
        emitAll(
            db.collection("users").document(userId).collection("point_transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PointTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeBookings(userId: String): Flow<List<BookingRecord>> = flow {
        val path = "users/$userId/bookings"
        emitAll(
            db.collection("users").document(userId).collection("bookings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BookingRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun publishReelAndAwardPoints(
        title: String,
        caption: String,
        category: ReelCategory,
        hashtags: String,
        durationSec: Int,
        videoName: String
    ): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val reelRef = userRef.collection("reels").document()
            val walletRef = userRef.collection("reward_wallet").document("summary")
            val txRef = userRef.collection("point_transactions").document()
            docPath = reelRef.path

            val safeDuration = durationSec.coerceIn(1, 600)
            val safeTitle = title.trim().ifBlank { category.label }.take(100)
            val safeCaption = caption.trim().take(300)
            val safeTags = hashtags.trim().ifBlank { category.defaultHashtags }.take(200)
            val earnedPts = RewardsCalculator.calculateReelPoints(safeDuration, safeCaption, safeTags)
            val rupeeValue = RewardsCalculator.pointsToRupees(earnedPts)
            val dayKey = LeakDetector.todayKey()

            db.runTransaction { transaction ->
                val walletSnap = transaction.get(walletRef)
                if (walletSnap.exists()) {
                    val curBalance = (walletSnap.getLong("balancePoints") ?: 0L).toInt()
                    val curEarned = (walletSnap.getLong("totalEarned") ?: 0L).toInt()
                    val curReels = (walletSnap.getLong("reelsCount") ?: 0L).toInt()
                    transaction.update(
                        walletRef,
                        mapOf(
                            "balancePoints" to (curBalance + earnedPts).coerceIn(0, 1_000_000),
                            "totalEarned" to (curEarned + earnedPts).coerceIn(0, 1_000_000),
                            "reelsCount" to (curReels + 1).coerceIn(0, 100_000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    transaction.set(
                        walletRef,
                        mapOf(
                            "userId" to uid,
                            "balancePoints" to earnedPts,
                            "totalEarned" to earnedPts,
                            "totalRedeemed" to 0,
                            "reelsCount" to 1,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.set(
                    reelRef,
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "caption" to safeCaption,
                        "category" to category.name,
                        "hashtags" to safeTags,
                        "durationSec" to safeDuration,
                        "videoName" to videoName.trim().ifBlank { "reel_video.mp4" }.take(140),
                        "pointsEarned" to earnedPts,
                        "dayKey" to dayKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                transaction.set(
                    txRef,
                    mapOf(
                        "userId" to uid,
                        "txType" to RewardTxType.EARN_REEL.name,
                        "points" to earnedPts,
                        "title" to "Reel: $safeTitle".take(100),
                        "rupeeValue" to rupeeValue,
                        "dayKey" to dayKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(earnedPts)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReel(reelId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reels/$reelId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("reels").document(reelId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createBookingWithPoints(
        bookingType: BookingType,
        itemName: String,
        guestName: String,
        dateKey: String,
        timeSlot: String,
        guestsOrNights: Int,
        baseAmountInr: Int,
        applyPointsDiscount: Boolean
    ): Result<BookingRecord> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookings"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val walletRef = userRef.collection("reward_wallet").document("summary")
            val bookingRef = userRef.collection("bookings").document()
            val txRef = userRef.collection("point_transactions").document()
            docPath = bookingRef.path

            val safeCode = "JR-${Random.nextInt(1000, 9999)}"
            val safeGuest = guestName.trim().ifBlank { "Guest" }.take(60)
            val safeItem = itemName.trim().ifBlank { bookingType.label }.take(80)
            val dayKey = LeakDetector.todayKey()

            val created = db.runTransaction { transaction ->
                val walletSnap = transaction.get(walletRef)
                val availablePts = if (walletSnap.exists()) {
                    (walletSnap.getLong("balancePoints") ?: 0L).toInt().coerceAtLeast(0)
                } else 0
                val curRedeemed = if (walletSnap.exists()) {
                    (walletSnap.getLong("totalRedeemed") ?: 0L).toInt().coerceAtLeast(0)
                } else 0

                val breakdown = RewardsCalculator.calculateBookingBreakdown(
                    bookingType = bookingType,
                    baseAmountInr = baseAmountInr,
                    availablePoints = availablePts,
                    applyPointsDiscount = applyPointsDiscount
                )

                if (breakdown.pointsUsed > 0) {
                    transaction.update(
                        walletRef,
                        mapOf(
                            "balancePoints" to (availablePts - breakdown.pointsUsed).coerceAtLeast(0),
                            "totalRedeemed" to (curRedeemed + breakdown.pointsUsed).coerceIn(0, 1_000_000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    transaction.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "txType" to RewardTxType.REDEEM_BOOKING.name,
                            "points" to breakdown.pointsUsed,
                            "title" to "Discount on $safeItem".take(100),
                            "rupeeValue" to breakdown.discountInr,
                            "dayKey" to dayKey,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                transaction.set(
                    bookingRef,
                    mapOf(
                        "userId" to uid,
                        "bookingType" to bookingType.name,
                        "itemName" to safeItem,
                        "guestName" to safeGuest,
                        "dateKey" to dateKey.take(10).ifBlank { dayKey },
                        "timeSlot" to timeSlot.take(30).ifBlank { "Standard" },
                        "guestsOrNights" to guestsOrNights.coerceIn(1, 30),
                        "baseAmountInr" to breakdown.baseAmountInr,
                        "pointsUsed" to breakdown.pointsUsed,
                        "discountInr" to breakdown.discountInr,
                        "gstInr" to breakdown.gstInr,
                        "finalAmountInr" to breakdown.finalAmountInr,
                        "status" to BookingStatus.CONFIRMED.name,
                        "bookingCode" to safeCode,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                BookingRecord(
                    id = bookingRef.id,
                    userId = uid,
                    bookingType = bookingType.name,
                    itemName = safeItem,
                    guestName = safeGuest,
                    dateKey = dateKey,
                    timeSlot = timeSlot,
                    guestsOrNights = guestsOrNights,
                    baseAmountInr = breakdown.baseAmountInr,
                    pointsUsed = breakdown.pointsUsed,
                    discountInr = breakdown.discountInr,
                    gstInr = breakdown.gstInr,
                    finalAmountInr = breakdown.finalAmountInr,
                    status = BookingStatus.CONFIRMED.name,
                    bookingCode = safeCode
                )
            }.await()

            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelBookingAndRefundPoints(booking: BookingRecord): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/bookings/${booking.id}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val bookingRef = userRef.collection("bookings").document(booking.id)
            val walletRef = userRef.collection("reward_wallet").document("summary")
            val txRef = userRef.collection("point_transactions").document()
            docPath = bookingRef.path
            val dayKey = LeakDetector.todayKey()

            val refunded = db.runTransaction { transaction ->
                val bSnap = transaction.get(bookingRef)
                if (bSnap.getString("status") == BookingStatus.CANCELLED.name) {
                    return@runTransaction 0
                }
                val ptsToRefund = (bSnap.getLong("pointsUsed") ?: 0L).toInt().coerceAtLeast(0)
                transaction.update(
                    bookingRef,
                    mapOf(
                        "status" to BookingStatus.CANCELLED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (ptsToRefund > 0) {
                    val wSnap = transaction.get(walletRef)
                    val curBalance = (wSnap.getLong("balancePoints") ?: 0L).toInt().coerceAtLeast(0)
                    val curRedeemed = (wSnap.getLong("totalRedeemed") ?: 0L).toInt().coerceAtLeast(0)
                    val nextRedeemed = (curRedeemed - ptsToRefund).coerceAtLeast(0)
                    transaction.update(
                        walletRef,
                        mapOf(
                            "balancePoints" to (curBalance + ptsToRefund).coerceIn(0, 1_000_000),
                            "totalRedeemed" to nextRedeemed,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    transaction.set(
                        txRef,
                        mapOf(
                            "userId" to uid,
                            "txType" to RewardTxType.REFUND_BOOKING.name,
                            "points" to ptsToRefund,
                            "title" to "Refund: ${booking.bookingCode}".take(100),
                            "rupeeValue" to RewardsCalculator.pointsToRupees(ptsToRefund),
                            "dayKey" to dayKey,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                ptsToRefund
            }.await()

            Result.success(refunded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun logIfActiveUser(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
