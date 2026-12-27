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

class MenuRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeMenuItems(userId: String): Flow<List<MenuItem>> = flow {
        val path = "users/$userId/menu_items"
        emitAll(
            db.collection("users").document(userId).collection("menu_items")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MenuItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<MenuItem>({ it.category }, { !it.isBestseller }, { it.name.lowercase() })
                    )
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun addMenuItem(
        name: String,
        category: MenuCategory,
        priceInr: Int,
        dietary: DietaryType,
        description: String,
        spiceLevel: SpiceLevel,
        isBestseller: Boolean,
        waterTag: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/menu_items"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("menu_items").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().ifBlank { "Special Dish" }.take(80),
                    "category" to category.name,
                    "priceInr" to priceInr.coerceIn(1, 50_000),
                    "dietary" to dietary.name,
                    "description" to description.trim().take(180),
                    "spiceLevel" to spiceLevel.name,
                    "isBestseller" to isBestseller,
                    "isAvailable" to true,
                    "waterTag" to waterTag.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun toggleAvailability(item: MenuItem): Result<Unit> =
        updateFields(
            item = item,
            updates = mapOf(
                "isAvailable" to !item.isAvailable,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    suspend fun toggleBestseller(item: MenuItem): Result<Unit> =
        updateFields(
            item = item,
            updates = mapOf(
                "isBestseller" to !item.isBestseller,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

    private suspend fun updateFields(item: MenuItem, updates: Map<String, Any>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/menu_items/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("menu_items").document(item.id)
            docPath = ref.path
            val merged = mutableMapOf<String, Any>(
                "name" to item.name,
                "category" to item.category,
                "priceInr" to item.priceInr.coerceIn(1, 50_000),
                "dietary" to item.dietary,
                "description" to item.description,
                "spiceLevel" to item.spiceLevel,
                "isBestseller" to item.isBestseller,
                "isAvailable" to item.isAvailable,
                "waterTag" to item.waterTag
            )
            merged.putAll(updates)
            ref.update(merged).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMenuItem(itemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/menu_items/$itemId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("menu_items").document(itemId)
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

    suspend fun loadStarterMenu(): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/menu_items"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("menu_items")
            val batch = db.batch()
            RestaurantMenuStarterPack.dishes.forEach { dish ->
                val ref = col.document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "name" to dish.name,
                        "category" to dish.category.name,
                        "priceInr" to dish.priceInr,
                        "dietary" to dish.dietary.name,
                        "description" to dish.description,
                        "spiceLevel" to dish.spiceLevel.name,
                        "isBestseller" to dish.isBestseller,
                        "isAvailable" to true,
                        "waterTag" to dish.waterTag,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(RestaurantMenuStarterPack.dishes.size)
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
