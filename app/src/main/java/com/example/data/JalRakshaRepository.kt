package com.example.data

import android.content.Context
import com.example.R
import com.example.ai.GeneratedViralKit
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

class JalRakshaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeWaterLogs(userId: String): Flow<List<WaterLog>> = flow {
        val path = "users/$userId/water_logs"
        emitAll(
            db.collection("users").document(userId).collection("water_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WaterLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeLeakAlerts(userId: String): Flow<List<LeakAlert>> = flow {
        val path = "users/$userId/leak_alerts"
        emitAll(
            db.collection("users").document(userId).collection("leak_alerts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeakAlert::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<LeakAlert> { AlertStatus.fromRaw(it.status) != AlertStatus.OPEN }
                            .thenByDescending { LeakSeverity.fromRaw(it.severity).rank }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeLeaderboard(userId: String): Flow<List<LeaderboardEntry>> = flow {
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<LeaderboardEntry> { it.monthlySavingsLiters }
                            .thenByDescending { it.efficiencyPct }
                    )
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeViralKits(userId: String): Flow<List<ViralKit>> = flow {
        val path = "users/$userId/viral_kits"
        emitAll(
            db.collection("users").document(userId).collection("viral_kits")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ViralKit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun saveViralKit(
        videoName: String,
        language: String,
        kit: GeneratedViralKit
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/viral_kits"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("viral_kits").document()
            docPath = ref.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "videoName" to videoName.trim().ifBlank { "Video" }.take(140),
                "language" to language.trim().ifBlank { "Hinglish" }.take(40),
                "viralTopic" to kit.viralTopic.trim().ifBlank { "Viral Video" }.take(140),
                "viralScore" to kit.viralScore.coerceIn(0, 100),
                "contentSummary" to kit.contentSummary.take(400),
                "ytTitle" to kit.ytTitle.take(160),
                "ytAltTitle" to kit.ytAltTitle.take(160),
                "ytHook" to kit.ytHook.take(300),
                "ytDescription" to kit.ytDescription.take(1500),
                "ytHashtags" to kit.ytHashtags.take(400),
                "ytBestTime" to kit.ytBestTime.take(120),
                "ytStrategy" to kit.ytStrategy.take(700),
                "igHook" to kit.igHook.take(300),
                "igCaption" to kit.igCaption.take(1200),
                "igHashtags" to kit.igHashtags.take(500),
                "igCoverTip" to kit.igCoverTip.take(300),
                "igBestTime" to kit.igBestTime.take(120),
                "igStrategy" to kit.igStrategy.take(700),
                "fbHeadline" to kit.fbHeadline.take(200),
                "fbPost" to kit.fbPost.take(1200),
                "fbHashtags" to kit.fbHashtags.take(350),
                "fbBestTime" to kit.fbBestTime.take(120),
                "fbStrategy" to kit.fbStrategy.take(700),
                "growthChecklist" to kit.growthChecklist.take(800),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteViralKit(kitId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/viral_kits/$kitId"
        return try {
            val uid = requireUserId()
            require(kitId.isNotBlank()) { "Kit ID cannot be blank" }
            val ref = db.collection("users").document(uid).collection("viral_kits").document(kitId)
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

    suspend fun ensureProfileInitialized(
        displayName: String,
        city: String = "Bengaluru",
        locality: String = "",
        householdMembers: Int = 4
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (existing.exists()) return Result.success(Unit)

            val safeMembers = householdMembers.coerceIn(1, 20)
            val safeName = displayName.trim().ifBlank { "JalRaksha Home" }.take(50)
            val safeCity = city.trim().ifBlank { "Bengaluru" }.take(40)
            val safeLocality = locality.trim().take(60)
            val goal = (safeMembers * IndiaWaterCatalog.RECOMMENDED_LPCD_GOAL).coerceIn(50, 5000)

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "displayName" to safeName,
                "city" to safeCity,
                "locality" to safeLocality,
                "householdMembers" to safeMembers,
                "dailyGoalLiters" to goal,
                "meterMode" to MeterMode.MANUAL_LOG.name,
                "totalLitersUsed" to 0,
                "totalLitersSaved" to 0,
                "streakDays" to 1,
                "activeLeaksCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        displayName: String,
        city: String,
        locality: String,
        householdMembers: Int,
        dailyGoalLiters: Int,
        meterMode: MeterMode
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val updates = mapOf<String, Any>(
                "displayName" to displayName.trim().ifBlank { "JalRaksha Home" }.take(50),
                "city" to city.trim().ifBlank { "Bengaluru" }.take(40),
                "locality" to locality.trim().take(60),
                "householdMembers" to householdMembers.coerceIn(1, 20),
                "dailyGoalLiters" to dailyGoalLiters.coerceIn(50, 5000),
                "meterMode" to meterMode.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addWaterLog(
        category: WaterCategory,
        liters: Int,
        flowRateLpm: Double?,
        note: String?,
        source: LogSource,
        dayKey: String = LeakDetector.todayKey()
    ): Result<DetectedLeakCandidate?> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/water_logs"
        return try {
            val uid = requireUserId()
            val safeLiters = liters.coerceIn(1, 10000)
            val safeFlow = flowRateLpm?.coerceIn(0.0, 200.0)
            val safeNote = note?.trim()?.take(140)?.ifBlank { null }

            val logRef = db.collection("users").document(uid).collection("water_logs").document()
            docPath = logRef.path
            val payload = linkedMapOf<String, Any?>(
                "userId" to uid,
                "category" to category.name,
                "liters" to safeLiters,
                "flowRateLpm" to safeFlow,
                "note" to safeNote,
                "dayKey" to dayKey,
                "source" to source.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value as Any }

            logRef.set(payload).await()

            // Increment cumulative total on profile safely
            val userRef = db.collection("users").document(uid)
            userRef.update(
                mapOf(
                    "totalLitersUsed" to FieldValue.increment(safeLiters.toLong()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // Run deterministic anomaly analyzer
            val leakCandidate = LeakDetector.analyzeLogEntry(
                category = category,
                liters = safeLiters,
                flowRateLpm = safeFlow,
                note = safeNote
            )
            if (leakCandidate != null) {
                createLeakAlert(leakCandidate)
            }
            Result.success(leakCandidate)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWaterLog(log: WaterLog): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/water_logs/${log.id}"
        return try {
            val uid = requireUserId()
            require(log.id.isNotBlank()) { "Log ID cannot be blank" }
            val ref = db.collection("users").document(uid).collection("water_logs").document(log.id)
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

    suspend fun createLeakAlert(candidate: DetectedLeakCandidate): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leak_alerts"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("leak_alerts").document()
            docPath = ref.path
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "title" to candidate.title.trim().ifBlank { "Potential leak detected" }.take(80),
                "location" to candidate.location.trim().ifBlank { "Main Supply Pipe" }.take(50),
                "severity" to candidate.severity.name,
                "estimatedLossLph" to candidate.estimatedLossLph.coerceIn(1, 1000),
                "status" to AlertStatus.OPEN.name,
                "detectionReason" to candidate.detectionReason.trim().ifBlank { "Unusual usage anomaly" }.take(160),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            db.collection("users").document(uid).update(
                mapOf(
                    "activeLeaksCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveLeakAlert(alert: LeakAlert, resolved: Boolean): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/leak_alerts/${alert.id}"
        return try {
            val uid = requireUserId()
            require(alert.id.isNotBlank()) { "Alert ID cannot be blank" }
            val newStatus = if (resolved) AlertStatus.RESOLVED else AlertStatus.DISMISSED
            val ref = db.collection("users").document(uid).collection("leak_alerts").document(alert.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to newStatus.name,
                    "resolvedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val avoidedDailyLiters = if (resolved) (alert.estimatedLossLph * 24).coerceIn(24, 5000) else 0
            val userRef = db.collection("users").document(uid)
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avoidedDailyLiters > 0) {
                updates["totalLitersSaved"] = FieldValue.increment(avoidedDailyLiters.toLong())
            }
            userRef.update(updates).await()
            Result.success(avoidedDailyLiters)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncLeaderboardEntry(
        profile: UserProfile,
        monthlySavingsLiters: Int,
        efficiencyPct: Int
    ): Result<Unit> {
        var docPath = "leaderboard/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("leaderboard").document(uid)
            docPath = ref.path
            val safeSavings = monthlySavingsLiters.coerceIn(0, 1_000_000)
            val safeEff = efficiencyPct.coerceIn(0, 100)
            val badge = BadgeTier.forSavings(safeSavings)
            val snapshot = ref.get().await()

            if (snapshot.exists()) {
                ref.update(
                    mapOf(
                        "visibility" to "PUBLIC",
                        "displayName" to profile.displayName.trim().ifBlank { "JalRaksha Home" }.take(50),
                        "city" to profile.city.trim().ifBlank { "Bengaluru" }.take(40),
                        "locality" to profile.locality.trim().take(60),
                        "householdMembers" to profile.householdMembers.coerceIn(1, 20),
                        "monthlySavingsLiters" to safeSavings,
                        "efficiencyPct" to safeEff,
                        "streakDays" to profile.streakDays.coerceIn(0, 36500),
                        "badgeTier" to badge.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "visibility" to "PUBLIC",
                        "displayName" to profile.displayName.trim().ifBlank { "JalRaksha Home" }.take(50),
                        "city" to profile.city.trim().ifBlank { "Bengaluru" }.take(40),
                        "locality" to profile.locality.trim().take(60),
                        "householdMembers" to profile.householdMembers.coerceIn(1, 20),
                        "monthlySavingsLiters" to safeSavings,
                        "efficiencyPct" to safeEff,
                        "streakDays" to profile.streakDays.coerceIn(0, 36500),
                        "badgeTier" to badge.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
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
