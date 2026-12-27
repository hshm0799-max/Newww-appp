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

class JalTubeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to interact with JalTube.")

    fun observePublicVideos(): Flow<List<VideoPost>> = flow {
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VideoPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeComments(videoId: String): Flow<List<VideoComment>> = flow {
        if (!SecurityGuard.isValidFirestoreId(videoId)) {
            emit(emptyList())
            return@flow
        }
        val path = "videos/$videoId/comments"
        emitAll(
            db.collection("videos").document(videoId).collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VideoComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeInteractions(userId: String): Flow<List<VideoInteraction>> = flow {
        val path = "users/$userId/video_interactions"
        emitAll(
            db.collection("users").document(userId).collection("video_interactions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VideoInteraction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeSubscriptions(userId: String): Flow<List<ChannelSubscription>> = flow {
        val path = "users/$userId/subscriptions"
        emitAll(
            db.collection("users").document(userId).collection("subscriptions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChannelSubscription::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePlaylists(userId: String): Flow<List<VideoPlaylist>> = flow {
        val path = "users/$userId/playlists"
        emitAll(
            db.collection("users").document(userId).collection("playlists")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        VideoPlaylist::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActive(error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun publishVideo(
        channelName: String,
        title: String,
        description: String,
        category: VideoCategory,
        tags: String,
        durationSec: Int,
        isShort: Boolean,
        thumbnailKey: String
    ): Result<String> {
        var docPath = "videos"
        return try {
            val uid = requireUserId()
            val videoRef = db.collection("videos").document()
            docPath = videoRef.path
            val safeTitle = SecurityGuard.sanitizeSingleLine(title, 120)
            require(safeTitle.length >= 3) { "Title must be at least 3 characters." }

            videoRef.set(
                mapOf(
                    "ownerId" to uid,
                    "visibility" to "PUBLIC",
                    "channelId" to uid,
                    "channelName" to SecurityGuard.sanitizeSingleLine(channelName, 60).ifBlank { "Creator" },
                    "title" to safeTitle,
                    "description" to SecurityGuard.sanitizeMultiLine(description, 1500),
                    "category" to category.name,
                    "tags" to SecurityGuard.sanitizeSingleLine(tags, 200),
                    "durationSec" to durationSec.coerceIn(1, 14400),
                    "isShort" to isShort,
                    "thumbnailKey" to SecurityGuard.sanitizeSingleLine(thumbnailKey, 80).ifBlank { "thumb_ro" },
                    "viewsCount" to 0,
                    "likesCount" to 0,
                    "dislikesCount" to 0,
                    "commentsCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(videoRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(videoId: String): Result<Unit> {
        val docPath = "videos/$videoId"
        return try {
            requireUserId()
            require(SecurityGuard.isValidFirestoreId(videoId)) { "Invalid video ID." }
            db.collection("videos").document(videoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordView(video: VideoPost, isCloudBacked: Boolean, progressSec: Int = 0): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeId = video.id.takeIf { SecurityGuard.isValidFirestoreId(it) } ?: return Result.success(Unit)
        val interactionRef = db.collection("users").document(uid).collection("video_interactions").document(safeId)
        val videoRef = db.collection("videos").document(safeId)
        return try {
            db.runTransaction { tx ->
                val iSnap = tx.get(interactionRef)
                val prevReaction = if (iSnap.exists()) iSnap.getString("reaction") ?: "NONE" else "NONE"
                val prevSaved = if (iSnap.exists()) iSnap.getBoolean("savedWatchLater") ?: false else false
                val prevProgress = if (iSnap.exists()) (iSnap.getLong("watchProgressSec") ?: 0L).toInt() else 0

                if (isCloudBacked) {
                    val vSnap = tx.get(videoRef)
                    if (vSnap.exists()) {
                        val curViews = (vSnap.getLong("viewsCount") ?: 0L).toInt().coerceAtLeast(0)
                        tx.update(
                            videoRef,
                            mapOf(
                                "viewsCount" to curViews + 1,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                tx.set(
                    interactionRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to safeId,
                        "reaction" to prevReaction,
                        "savedWatchLater" to prevSaved,
                        "watchProgressSec" to progressSec.coerceIn(prevProgress.coerceAtMost(86400), 86400),
                        "videoTitle" to SecurityGuard.sanitizeSingleLine(video.title, 120),
                        "channelName" to SecurityGuard.sanitizeSingleLine(video.channelName, 60),
                        "isShort" to video.isShort,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, interactionRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(
        video: VideoPost,
        target: VideoReaction,
        isCloudBacked: Boolean
    ): Result<VideoReaction> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeId = video.id.takeIf { SecurityGuard.isValidFirestoreId(it) } ?: return Result.success(VideoReaction.NONE)
        val interactionRef = db.collection("users").document(uid).collection("video_interactions").document(safeId)
        val videoRef = db.collection("videos").document(safeId)
        return try {
            val resultReaction = db.runTransaction { tx ->
                val iSnap = tx.get(interactionRef)
                val current = if (iSnap.exists()) VideoReaction.fromRaw(iSnap.getString("reaction")) else VideoReaction.NONE
                val next = if (current == target) VideoReaction.NONE else target
                val saved = if (iSnap.exists()) iSnap.getBoolean("savedWatchLater") ?: false else false
                val progress = if (iSnap.exists()) (iSnap.getLong("watchProgressSec") ?: 0L).toInt() else 0

                if (isCloudBacked) {
                    val vSnap = tx.get(videoRef)
                    if (vSnap.exists()) {
                        var likes = (vSnap.getLong("likesCount") ?: 0L).toInt().coerceAtLeast(0)
                        var dislikes = (vSnap.getLong("dislikesCount") ?: 0L).toInt().coerceAtLeast(0)
                        if (current == VideoReaction.LIKE) likes = (likes - 1).coerceAtLeast(0)
                        if (current == VideoReaction.DISLIKE) dislikes = (dislikes - 1).coerceAtLeast(0)
                        if (next == VideoReaction.LIKE) likes += 1
                        if (next == VideoReaction.DISLIKE) dislikes += 1
                        tx.update(
                            videoRef,
                            mapOf(
                                "likesCount" to likes,
                                "dislikesCount" to dislikes,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }

                tx.set(
                    interactionRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to safeId,
                        "reaction" to next.name,
                        "savedWatchLater" to saved,
                        "watchProgressSec" to progress.coerceIn(0, 86400),
                        "videoTitle" to SecurityGuard.sanitizeSingleLine(video.title, 120),
                        "channelName" to SecurityGuard.sanitizeSingleLine(video.channelName, 60),
                        "isShort" to video.isShort,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                next
            }.await()
            Result.success(resultReaction)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, interactionRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleWatchLater(video: VideoPost): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeId = video.id.takeIf { SecurityGuard.isValidFirestoreId(it) } ?: return Result.success(false)
        val ref = db.collection("users").document(uid).collection("video_interactions").document(safeId)
        return try {
            val savedNow = db.runTransaction { tx ->
                val snap = tx.get(ref)
                val prevReaction = if (snap.exists()) snap.getString("reaction") ?: "NONE" else "NONE"
                val prevSaved = if (snap.exists()) snap.getBoolean("savedWatchLater") ?: false else false
                val prevProgress = if (snap.exists()) (snap.getLong("watchProgressSec") ?: 0L).toInt() else 0
                val nextSaved = !prevSaved
                tx.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "videoId" to safeId,
                        "reaction" to prevReaction,
                        "savedWatchLater" to nextSaved,
                        "watchProgressSec" to prevProgress.coerceIn(0, 86400),
                        "videoTitle" to SecurityGuard.sanitizeSingleLine(video.title, 120),
                        "channelName" to SecurityGuard.sanitizeSingleLine(video.channelName, 60),
                        "isShort" to video.isShort,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                nextSaved
            }.await()
            Result.success(savedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        videoId: String,
        authorName: String,
        text: String,
        isCloudBacked: Boolean
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (!SecurityGuard.isValidFirestoreId(videoId)) return Result.failure(IllegalArgumentException("Invalid video ID."))
        val safeText = SecurityGuard.sanitizeMultiLine(text, 500)
        if (safeText.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty."))

        val videoRef = db.collection("videos").document(videoId)
        val commentRef = videoRef.collection("comments").document()
        return try {
            db.runTransaction { tx ->
                if (isCloudBacked) {
                    val vSnap = tx.get(videoRef)
                    if (vSnap.exists()) {
                        val curComments = (vSnap.getLong("commentsCount") ?: 0L).toInt().coerceAtLeast(0)
                        tx.update(
                            videoRef,
                            mapOf(
                                "commentsCount" to curComments + 1,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                tx.set(
                    commentRef,
                    mapOf(
                        "authorId" to uid,
                        "authorName" to SecurityGuard.sanitizeSingleLine(authorName, 50).ifBlank { "Member" },
                        "text" to safeText,
                        "likesCount" to 0,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteComment(videoId: String, commentId: String, isCloudBacked: Boolean): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (!SecurityGuard.isValidFirestoreId(videoId) || !SecurityGuard.isValidFirestoreId(commentId)) {
            return Result.failure(IllegalArgumentException("Invalid identifier."))
        }
        val videoRef = db.collection("videos").document(videoId)
        val commentRef = videoRef.collection("comments").document(commentId)
        return try {
            db.runTransaction { tx ->
                if (isCloudBacked) {
                    val vSnap = tx.get(videoRef)
                    if (vSnap.exists()) {
                        val curComments = (vSnap.getLong("commentsCount") ?: 0L).toInt().coerceAtLeast(0)
                        tx.update(
                            videoRef,
                            mapOf(
                                "commentsCount" to (curComments - 1).coerceAtLeast(0),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                tx.delete(commentRef)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleSubscription(channelId: String, channelName: String, currentlySubscribed: Boolean): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeChannel = SecurityGuard.sanitizeSingleLine(channelId, 128)
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        if (!SecurityGuard.isValidFirestoreId(safeChannel)) return Result.failure(IllegalArgumentException("Invalid channel."))
        val ref = db.collection("users").document(uid).collection("subscriptions").document(safeChannel)
        return try {
            if (currentlySubscribed) {
                ref.delete().await()
                Result.success(false)
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "channelId" to safeChannel,
                        "channelName" to SecurityGuard.sanitizeSingleLine(channelName, 60).ifBlank { "Creator" },
                        "notificationsOn" to true,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleSubscriptionBell(channelId: String, enabled: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (!SecurityGuard.isValidFirestoreId(channelId)) return Result.failure(IllegalArgumentException("Invalid channel."))
        val ref = db.collection("users").document(uid).collection("subscriptions").document(channelId)
        return try {
            ref.update(mapOf("notificationsOn" to enabled)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun createPlaylist(title: String, initialVideoId: String? = null): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeTitle = SecurityGuard.sanitizeSingleLine(title, 60)
        if (safeTitle.isEmpty()) return Result.failure(IllegalArgumentException("Enter a playlist name."))
        val ref = db.collection("users").document(uid).collection("playlists").document()
        return try {
            val initialIds = if (initialVideoId != null && SecurityGuard.isValidFirestoreId(initialVideoId)) {
                listOf(initialVideoId)
            } else emptyList()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to safeTitle,
                    "videoIds" to initialIds,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun toggleVideoInPlaylist(playlist: VideoPlaylist, videoId: String): Result<Boolean> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        if (!SecurityGuard.isValidFirestoreId(playlist.id) || !SecurityGuard.isValidFirestoreId(videoId)) {
            return Result.failure(IllegalArgumentException("Invalid identifier."))
        }
        val ref = db.collection("users").document(uid).collection("playlists").document(playlist.id)
        return try {
            val added = if (videoId in playlist.videoIds) {
                val updated = playlist.videoIds.filterNot { it == videoId }
                ref.update(mapOf("videoIds" to updated, "updatedAt" to FieldValue.serverTimestamp())).await()
                false
            } else {
                if (playlist.videoIds.size >= 100) {
                    return Result.failure(IllegalStateException("Playlist is full (max 100 videos)."))
                }
                val updated = (playlist.videoIds + videoId).distinct()
                ref.update(mapOf("videoIds" to updated, "updatedAt" to FieldValue.serverTimestamp())).await()
                true
            }
            Result.success(added)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, ref.path)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val ref = db.collection("users").document(uid).collection("playlists").document(playlistId)
        return try {
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
        if (ex != null && auth.currentUser != null) {
            handleFirestoreError(ex, op, path)
        }
    }
}
