package com.example.data

import android.content.Context
import android.util.Log
import com.example.security.SecurityGuard
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Offline-first repository combining Firestore cloud sync (/users/{uid}/oneflow_items)
 * with a user-scoped local JSON cache in app-private filesDir so saved items open immediately
 * even with zero internet connectivity.
 */
class OneFlowRepository(
    private val db: FirebaseFirestore,
    private val appContext: Context
) {
    private val auth = Firebase.auth

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync OneFlow Vault.")

    private fun itemsCol(uid: String) =
        db.collection("users").document(uid).collection("oneflow_items")

    private fun cacheFile(uid: String): File {
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(appContext.filesDir, "oneflow_cache_$safeUid.json")
    }

    fun loadCachedItems(uid: String): List<OneFlowItem> = runCatching {
        val file = cacheFile(uid)
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        (0 until arr.length()).mapNotNull { idx ->
            val o = arr.optJSONObject(idx) ?: return@mapNotNull null
            val createdMs = o.optLong("createdAtMs", 0L)
            val updatedMs = o.optLong("updatedAtMs", 0L)
            OneFlowItem(
                id = o.optString("id"),
                userId = o.optString("userId", uid),
                title = o.optString("title"),
                summary = o.optString("summary"),
                rawText = o.optString("rawText"),
                category = o.optString("category", OneFlowCategory.OTHER.name),
                sourceType = o.optString("sourceType", OneFlowSourceType.TEXT.name),
                tagsCsv = o.optString("tagsCsv"),
                dueDateIso = o.optString("dueDateIso"),
                amountInr = o.optInt("amountInr", 0),
                refCode = o.optString("refCode"),
                sourceUrl = o.optString("sourceUrl"),
                actionTip = o.optString("actionTip"),
                reminderDone = o.optBoolean("reminderDone", false),
                pinned = o.optBoolean("pinned", false),
                createdAt = if (createdMs > 0L) Timestamp(Date(createdMs)) else null,
                updatedAt = if (updatedMs > 0L) Timestamp(Date(updatedMs)) else null
            )
        }
    }.getOrElse {
        Log.w("OneFlowCache", "Failed to read cache: ${it.message}")
        emptyList()
    }

    private fun saveCachedItems(uid: String, items: List<OneFlowItem>) {
        runCatching {
            val arr = JSONArray()
            items.take(200).forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("userId", item.userId)
                        put("title", item.title)
                        put("summary", item.summary)
                        put("rawText", item.rawText)
                        put("category", item.category)
                        put("sourceType", item.sourceType)
                        put("tagsCsv", item.tagsCsv)
                        put("dueDateIso", item.dueDateIso)
                        put("amountInr", item.amountInr)
                        put("refCode", item.refCode)
                        put("sourceUrl", item.sourceUrl)
                        put("actionTip", item.actionTip)
                        put("reminderDone", item.reminderDone)
                        put("pinned", item.pinned)
                        put("createdAtMs", item.createdAt?.toDate()?.time ?: 0L)
                        put("updatedAtMs", item.updatedAt?.toDate()?.time ?: 0L)
                    }
                )
            }
            cacheFile(uid).writeText(arr.toString())
        }.onFailure {
            Log.w("OneFlowCache", "Failed to save cache: ${it.message}")
        }
    }

    suspend fun clearLocalCache(uid: String) = withContext(Dispatchers.IO) {
        runCatching { cacheFile(uid).delete() }
    }

    fun observeItems(userId: String): Flow<OneFlowSnapshot> = callbackFlow {
        val cached = loadCachedItems(userId)
        if (cached.isNotEmpty()) {
            trySend(
                OneFlowSnapshot(
                    items = cached,
                    isOfflineCache = true,
                    lastSyncedLabel = "Loaded offline cache"
                )
            )
        }
        val reg = itemsCol(userId).addSnapshotListener { snap, err ->
            if (err != null) {
                handleFirestoreError(err, OperationType.LIST, "users/$userId/oneflow_items")
                val fallback = loadCachedItems(userId)
                if (fallback.isNotEmpty()) {
                    trySend(
                        OneFlowSnapshot(
                            items = fallback,
                            isOfflineCache = true,
                            lastSyncedLabel = "Offline mode"
                        )
                    )
                } else {
                    close(err)
                }
                return@addSnapshotListener
            }
            val list = snap?.documents
                ?.mapNotNull { it.toObject(OneFlowItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                ?.sortedWith(
                    compareByDescending<OneFlowItem> { it.pinned }
                        .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                )
                .orEmpty()
            saveCachedItems(userId, list)
            val stamp = SimpleDateFormat("hh:mm a", Locale.US).format(Date())
            trySend(
                OneFlowSnapshot(
                    items = list,
                    isOfflineCache = false,
                    lastSyncedLabel = "Synced $stamp"
                )
            )
        }
        awaitClose { reg.remove() }
    }

    suspend fun addItem(
        title: String,
        summary: String,
        rawText: String,
        category: OneFlowCategory,
        sourceType: OneFlowSourceType,
        tagsCsv: String,
        dueDateIso: String,
        amountInr: Int,
        refCode: String,
        sourceUrl: String,
        actionTip: String,
        pinned: Boolean = false
    ): Result<String> {
        return try {
            val uid = requireUid()
            val cleanTitle = SecurityGuard.sanitizeSingleLine(title, 120).ifBlank { "Saved Note" }
            val cleanSummary = SecurityGuard.sanitizeMultiLine(summary, 500).ifBlank { "Saved in OneFlow Vault." }
            val cleanRaw = SecurityGuard.sanitizeMultiLine(rawText, 2000)
            val cleanTags = SecurityGuard.sanitizeSingleLine(tagsCsv, 240)
            val cleanDate = OneFlowUtils.normalizeIsoDate(dueDateIso)
            val cleanAmount = amountInr.coerceIn(0, 10_000_000)
            val cleanRef = SecurityGuard.sanitizeSingleLine(refCode, 64)
            val cleanUrl = OneFlowUtils.sanitizeSafeUrl(sourceUrl)
            val cleanTip = SecurityGuard.sanitizeSingleLine(actionTip, 240)

            val docRef = itemsCol(uid).document()
            docRef.set(
                hashMapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "summary" to cleanSummary,
                    "rawText" to cleanRaw,
                    "category" to category.name,
                    "sourceType" to sourceType.name,
                    "tagsCsv" to cleanTags,
                    "dueDateIso" to cleanDate,
                    "amountInr" to cleanAmount,
                    "refCode" to cleanRef,
                    "sourceUrl" to cleanUrl,
                    "actionTip" to cleanTip,
                    "reminderDone" to false,
                    "pinned" to pinned,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/${auth.currentUser?.uid}/oneflow_items")
            Result.failure(e)
        }
    }

    suspend fun toggleReminderDone(item: OneFlowItem): Result<Unit> {
        return try {
            val uid = requireUid()
            itemsCol(uid).document(item.id).update(
                hashMapOf<String, Any>(
                    "reminderDone" to !item.reminderDone,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/oneflow_items/${item.id}")
            Result.failure(e)
        }
    }

    suspend fun togglePinned(item: OneFlowItem): Result<Unit> {
        return try {
            val uid = requireUid()
            itemsCol(uid).document(item.id).update(
                hashMapOf<String, Any>(
                    "pinned" to !item.pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}/oneflow_items/${item.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteItem(itemId: String): Result<Unit> {
        return try {
            val uid = requireUid()
            itemsCol(uid).document(itemId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid}/oneflow_items/$itemId")
            Result.failure(e)
        }
    }
}
