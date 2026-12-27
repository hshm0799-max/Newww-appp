package com.example.data

import com.example.ai.GeneratedHospitalityPlan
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

class HospitalityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeUnits(userId: String): Flow<List<HotelUnit>> = flow {
        val path = "users/$userId/hotel_units"
        emitAll(
            db.collection("users").document(userId).collection("hotel_units")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HotelUnit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.unitType }, { it.code }))
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeChecklists(userId: String): Flow<List<HotelChecklistItem>> = flow {
        val path = "users/$userId/hotel_checklists"
        emitAll(
            db.collection("users").document(userId).collection("hotel_checklists")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HotelChecklistItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.isDone }, { it.shift }, { it.dept }, { it.title }))
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeExpenses(userId: String): Flow<List<HotelExpense>> = flow {
        val path = "users/$userId/hotel_expenses"
        emitAll(
            db.collection("users").document(userId).collection("hotel_expenses")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HotelExpense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeTickets(userId: String): Flow<List<HotelTicket>> = flow {
        val path = "users/$userId/hotel_tickets"
        emitAll(
            db.collection("users").document(userId).collection("hotel_tickets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HotelTicket::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<HotelTicket> { TicketStatus.fromRaw(it.status) == TicketStatus.RESOLVED }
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

    fun observeAiPlans(userId: String): Flow<List<HotelAiPlan>> = flow {
        val path = "users/$userId/hotel_ai_plans"
        emitAll(
            db.collection("users").document(userId).collection("hotel_ai_plans")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HotelAiPlan::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logIfActiveUser(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    suspend fun addUnit(
        unitType: UnitType,
        code: String,
        name: String,
        status: UnitStatus,
        waterLitersToday: Int,
        coversOrGuests: Int,
        note: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_units"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_units").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "unitType" to unitType.name,
                    "code" to code.trim().ifBlank { "U-1" }.take(16),
                    "name" to name.trim().ifBlank { unitType.label }.take(60),
                    "status" to status.name,
                    "waterLitersToday" to waterLitersToday.coerceIn(0, 50_000),
                    "coversOrGuests" to coversOrGuests.coerceIn(0, 500),
                    "note" to note.trim().take(140),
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

    suspend fun updateUnitStatusAndUsage(
        unit: HotelUnit,
        newStatus: UnitStatus,
        waterLitersToday: Int = unit.waterLitersToday,
        coversOrGuests: Int = unit.coversOrGuests,
        note: String = unit.note
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_units/${unit.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_units").document(unit.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to newStatus.name,
                    "waterLitersToday" to waterLitersToday.coerceIn(0, 50_000),
                    "coversOrGuests" to coversOrGuests.coerceIn(0, 500),
                    "note" to note.trim().take(140),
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

    suspend fun deleteUnit(unitId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_units/$unitId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_units").document(unitId)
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

    suspend fun loadStarterUnits(): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_units"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("hotel_units")
            val batch = db.batch()
            HospitalityStarterPack.unitTemplates.forEach { tpl ->
                val ref = col.document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "unitType" to tpl.unitType.name,
                        "code" to tpl.code,
                        "name" to tpl.name,
                        "status" to UnitStatus.READY.name,
                        "waterLitersToday" to tpl.waterLitersToday,
                        "coversOrGuests" to tpl.coversOrGuests,
                        "note" to tpl.note,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(HospitalityStarterPack.unitTemplates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addChecklistItem(
        dept: HotelDept,
        title: String,
        shift: ChecklistShift,
        assignee: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_checklists"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_checklists").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "dept" to dept.name,
                    "title" to title.trim().ifBlank { "Check fixture" }.take(100),
                    "shift" to shift.name,
                    "isDone" to false,
                    "dayKey" to LeakDetector.todayKey(),
                    "assignee" to assignee.trim().take(40),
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

    suspend fun toggleChecklistItem(item: HotelChecklistItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_checklists/${item.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_checklists").document(item.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "isDone" to !item.isDone,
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

    suspend fun deleteChecklistItem(taskId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_checklists/$taskId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_checklists").document(taskId)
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

    suspend fun loadStarterChecklists(): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_checklists"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("hotel_checklists")
            val today = LeakDetector.todayKey()
            val batch = db.batch()
            HospitalityStarterPack.checklistTemplates.forEach { tpl ->
                val ref = col.document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "dept" to tpl.dept.name,
                        "title" to tpl.title,
                        "shift" to tpl.shift.name,
                        "isDone" to false,
                        "dayKey" to today,
                        "assignee" to tpl.assignee,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(HospitalityStarterPack.checklistTemplates.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExpense(
        category: ExpenseCategory,
        vendor: String,
        amountInr: Int,
        gstPct: Int,
        quantityNote: String,
        isPaid: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_expenses"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_expenses").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "category" to category.name,
                    "vendor" to vendor.trim().ifBlank { category.label }.take(80),
                    "amountInr" to amountInr.coerceIn(1, 10_000_000),
                    "gstPct" to gstPct.coerceIn(0, 28),
                    "quantityNote" to quantityNote.trim().take(100),
                    "dayKey" to LeakDetector.todayKey(),
                    "isPaid" to isPaid,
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

    suspend fun toggleExpensePaid(expense: HotelExpense): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_expenses/${expense.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_expenses").document(expense.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "isPaid" to !expense.isPaid,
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

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_expenses").document(expenseId)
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

    suspend fun addTicket(
        ticketType: TicketType,
        dept: HotelDept,
        title: String,
        description: String,
        location: String,
        severity: LeakSeverity,
        rating: Int? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_tickets"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_tickets").document()
            docPath = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "ticketType" to ticketType.name,
                "dept" to dept.name,
                "title" to title.trim().ifBlank { ticketType.label }.take(90),
                "description" to description.trim().take(300),
                "location" to location.trim().take(60),
                "severity" to severity.name,
                "status" to TicketStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (rating != null) {
                payload["rating"] = rating.coerceIn(1, 5)
            }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTicketStatus(ticket: HotelTicket, newStatus: TicketStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_tickets/${ticket.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_tickets").document(ticket.id)
            docPath = ref.path
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == TicketStatus.RESOLVED) {
                updates["resolvedAt"] = FieldValue.serverTimestamp()
            }
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTicket(ticketId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_tickets/$ticketId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_tickets").document(ticketId)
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

    suspend fun saveAiPlan(
        language: String,
        plan: GeneratedHospitalityPlan
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_ai_plans"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_ai_plans").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "problemSummary" to plan.problemSummary.trim().ifBlank { "Hotel Ops Plan" }.take(160),
                    "language" to language.trim().take(30),
                    "rootCause" to plan.rootCause.take(500),
                    "urgency" to plan.urgency.take(30),
                    "monthlySavingsInr" to plan.monthlySavingsInr.coerceIn(0, 10_000_000),
                    "waterImpactLiters" to plan.waterImpactLiters.coerceIn(0, 1_000_000),
                    "immediateSteps" to plan.immediateSteps.take(1200),
                    "staffSop" to plan.staffSop.take(1200),
                    "preventionTips" to plan.preventionTips.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAiPlan(planId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/hotel_ai_plans/$planId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("hotel_ai_plans").document(planId)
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
