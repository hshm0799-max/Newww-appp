package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.HospitalityAiEngine
import com.example.data.ChecklistShift
import com.example.data.ExpenseCategory
import com.example.data.HospitalityRepository
import com.example.data.HotelAiPlan
import com.example.data.HotelChecklistItem
import com.example.data.HotelDept
import com.example.data.HotelExpense
import com.example.data.HotelTicket
import com.example.data.HotelUnit
import com.example.data.LeakSeverity
import com.example.data.TicketStatus
import com.example.data.TicketType
import com.example.data.UnitStatus
import com.example.data.UnitType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HospitalitySnapshot(
    val units: List<HotelUnit> = emptyList(),
    val checklists: List<HotelChecklistItem> = emptyList(),
    val expenses: List<HotelExpense> = emptyList(),
    val tickets: List<HotelTicket> = emptyList(),
    val aiPlans: List<HotelAiPlan> = emptyList()
) {
    val rooms: List<HotelUnit> get() = units.filter { UnitType.fromRaw(it.unitType) == UnitType.ROOM }
    val tables: List<HotelUnit> get() = units.filter { UnitType.fromRaw(it.unitType) == UnitType.TABLE }
    val zones: List<HotelUnit> get() = units.filter { UnitType.fromRaw(it.unitType) == UnitType.ZONE }

    val occupiedRooms: Int get() = rooms.count { UnitStatus.fromRaw(it.status) == UnitStatus.OCCUPIED }
    val occupiedTables: Int get() = tables.count { UnitStatus.fromRaw(it.status) == UnitStatus.OCCUPIED }
    val totalZoneWaterLiters: Int get() = units.sumOf { it.waterLitersToday }
    val totalCoversGuests: Int get() = units.sumOf { it.coversOrGuests }

    val completedTasksCount: Int get() = checklists.count { it.isDone }
    val checklistCompletionPct: Int
        get() = if (checklists.isEmpty()) 0 else (completedTasksCount * 100) / checklists.size

    val totalExpensesWithGstInr: Int get() = expenses.sumOf { it.totalWithGstInr }
    val pendingExpensesInr: Int get() = expenses.filter { !it.isPaid }.sumOf { it.totalWithGstInr }
    val tankerExpensesInr: Int
        get() = expenses
            .filter { ExpenseCategory.fromRaw(it.category) == ExpenseCategory.WATER_TANKER }
            .sumOf { it.totalWithGstInr }

    val openTickets: List<HotelTicket>
        get() = tickets.filter { TicketStatus.fromRaw(it.status) != TicketStatus.RESOLVED }
    val resolvedTickets: List<HotelTicket>
        get() = tickets.filter { TicketStatus.fromRaw(it.status) == TicketStatus.RESOLVED }
    val ratedTickets: List<HotelTicket> get() = tickets.filter { (it.rating ?: 0) in 1..5 }
    val avgGuestRating: Float
        get() = if (ratedTickets.isEmpty()) 0f
        else ratedTickets.map { it.rating ?: 0 }.average().toFloat()

    val greenHospitalityScore: Int
        get() {
            var score = 45
            if (checklists.isNotEmpty()) score += (checklistCompletionPct * 0.30f).toInt()
            if (openTickets.isEmpty()) score += 15 else score -= (openTickets.size * 3).coerceAtMost(20)
            if (avgGuestRating >= 4.0f) score += 10
            if (units.any { UnitStatus.fromRaw(it.status) == UnitStatus.MAINTENANCE }) score -= 5
            return score.coerceIn(10, 100)
        }
}

sealed interface AiPlanState {
    data object Idle : AiPlanState
    data object Generating : AiPlanState
    data class Success(val plan: HotelAiPlan) : AiPlanState
    data class Error(val message: String) : AiPlanState
}

class HospitalityViewModel(
    private val repository: HospitalityRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    private val _aiState = MutableStateFlow<AiPlanState>(AiPlanState.Idle)
    val aiState: StateFlow<AiPlanState> = _aiState

    private val unitsFlow = repository.observeUnits(currentUserId)
        .map<List<HotelUnit>, UiState<List<HotelUnit>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            Log.w(TAG, "Units stream error", root ?: err)
            emit(UiState.Error((root ?: err).message ?: "Unable to load rooms & tables"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val checklistsFlow = repository.observeChecklists(currentUserId)
        .map<List<HotelChecklistItem>, UiState<List<HotelChecklistItem>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            Log.w(TAG, "Checklists stream error", root ?: err)
            emit(UiState.Error((root ?: err).message ?: "Unable to load SOP checklists"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val expensesFlow = repository.observeExpenses(currentUserId)
        .map<List<HotelExpense>, UiState<List<HotelExpense>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            Log.w(TAG, "Expenses stream error", root ?: err)
            emit(UiState.Error((root ?: err).message ?: "Unable to load bills & expenses"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val ticketsFlow = repository.observeTickets(currentUserId)
        .map<List<HotelTicket>, UiState<List<HotelTicket>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            Log.w(TAG, "Tickets stream error", root ?: err)
            emit(UiState.Error((root ?: err).message ?: "Unable to load tickets"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val aiPlansFlow = repository.observeAiPlans(currentUserId)
        .map<List<HotelAiPlan>, UiState<List<HotelAiPlan>>> { UiState.Success(it) }
        .catch { err ->
            val root = unwrapFirestoreError(err)
            if (root == null && err is CancellationException) throw err
            Log.w(TAG, "AI plans stream error", root ?: err)
            emit(UiState.Success(emptyList()))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val uiState: StateFlow<UiState<HospitalitySnapshot>> = combine(
        unitsFlow, checklistsFlow, expensesFlow, ticketsFlow, aiPlansFlow
    ) { u, c, e, t, p ->
        when {
            u is UiState.Error -> UiState.Error(u.message)
            c is UiState.Error -> UiState.Error(c.message)
            e is UiState.Error -> UiState.Error(e.message)
            t is UiState.Error -> UiState.Error(t.message)
            u is UiState.Loading && c is UiState.Loading -> UiState.Loading
            else -> UiState.Success(
                HospitalitySnapshot(
                    units = (u as? UiState.Success)?.data.orEmpty(),
                    checklists = (c as? UiState.Success)?.data.orEmpty(),
                    expenses = (e as? UiState.Success)?.data.orEmpty(),
                    tickets = (t as? UiState.Success)?.data.orEmpty(),
                    aiPlans = (p as? UiState.Success)?.data.orEmpty()
                )
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun loadStarterUnits() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.loadStarterUnits()
                .onSuccess { count -> _events.tryEmit("Added $count starter rooms, tables & kitchen zones!") }
                .onFailure { err -> _events.tryEmit("Could not add starter setup: ${err.localizedMessage ?: "Try again"}") }
            _isBusy.value = false
        }
    }

    fun addUnit(
        unitType: UnitType,
        code: String,
        name: String,
        waterLitersToday: Int,
        coversOrGuests: Int,
        note: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addUnit(unitType, code, name, UnitStatus.READY, waterLitersToday, coversOrGuests, note)
                .onSuccess { _events.tryEmit("${code.ifBlank { name }} added.") }
                .onFailure { _events.tryEmit("Failed to add unit.") }
            _isBusy.value = false
        }
    }

    fun cycleUnitStatus(unit: HotelUnit) {
        val nextStatus = UnitStatus.fromRaw(unit.status).next()
        viewModelScope.launch {
            repository.updateUnitStatusAndUsage(unit, nextStatus)
                .onSuccess { _events.tryEmit("${unit.code} marked ${nextStatus.label}.") }
                .onFailure { _events.tryEmit("Could not update status.") }
        }
    }

    fun deleteUnit(unitId: String) {
        viewModelScope.launch {
            repository.deleteUnit(unitId)
                .onSuccess { _events.tryEmit("Unit removed.") }
                .onFailure { _events.tryEmit("Could not remove unit.") }
        }
    }

    fun loadStarterChecklists() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.loadStarterChecklists()
                .onSuccess { count -> _events.tryEmit("Loaded $count FSSAI, hygiene & water SOP tasks!") }
                .onFailure { _events.tryEmit("Could not load starter SOPs.") }
            _isBusy.value = false
        }
    }

    fun addChecklistItem(dept: HotelDept, title: String, shift: ChecklistShift, assignee: String) {
        viewModelScope.launch {
            repository.addChecklistItem(dept, title, shift, assignee)
                .onSuccess { _events.tryEmit("SOP task added.") }
                .onFailure { _events.tryEmit("Could not add task.") }
        }
    }

    fun toggleChecklist(item: HotelChecklistItem) {
        viewModelScope.launch {
            repository.toggleChecklistItem(item)
                .onFailure { _events.tryEmit("Could not update task.") }
        }
    }

    fun deleteChecklist(taskId: String) {
        viewModelScope.launch {
            repository.deleteChecklistItem(taskId)
                .onFailure { _events.tryEmit("Could not remove task.") }
        }
    }

    fun addExpense(
        category: ExpenseCategory,
        vendor: String,
        amountInr: Int,
        gstPct: Int,
        quantityNote: String,
        isPaid: Boolean
    ) {
        if (amountInr <= 0) {
            _events.tryEmit("Enter a valid bill amount in ₹.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.addExpense(category, vendor, amountInr, gstPct, quantityNote, isPaid)
                .onSuccess { _events.tryEmit("Bill saved for $vendor.") }
                .onFailure { _events.tryEmit("Could not save bill.") }
            _isBusy.value = false
        }
    }

    fun toggleExpensePaid(expense: HotelExpense) {
        viewModelScope.launch {
            repository.toggleExpensePaid(expense)
                .onSuccess {
                    _events.tryEmit(if (!expense.isPaid) "Marked Paid." else "Marked Pending.")
                }
                .onFailure { _events.tryEmit("Could not update bill.") }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
                .onSuccess { _events.tryEmit("Bill deleted.") }
                .onFailure { _events.tryEmit("Could not delete bill.") }
        }
    }

    fun addTicket(
        ticketType: TicketType,
        dept: HotelDept,
        title: String,
        description: String,
        location: String,
        severity: LeakSeverity,
        rating: Int?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addTicket(ticketType, dept, title, description, location, severity, rating)
                .onSuccess {
                    val label = if (ticketType == TicketType.GUEST_FEEDBACK) "Guest review saved." else "Issue ticket logged."
                    _events.tryEmit(label)
                }
                .onFailure { _events.tryEmit("Could not save ticket.") }
            _isBusy.value = false
        }
    }

    fun cycleTicketStatus(ticket: HotelTicket) {
        val next = TicketStatus.fromRaw(ticket.status).next()
        viewModelScope.launch {
            repository.updateTicketStatus(ticket, next)
                .onSuccess { _events.tryEmit("Ticket marked ${next.label}.") }
                .onFailure { _events.tryEmit("Could not update ticket.") }
        }
    }

    fun deleteTicket(ticketId: String) {
        viewModelScope.launch {
            repository.deleteTicket(ticketId)
                .onSuccess { _events.tryEmit("Ticket removed.") }
                .onFailure { _events.tryEmit("Could not remove ticket.") }
        }
    }

    fun solveProblemWithAi(problemText: String, language: String, snapshot: HospitalitySnapshot, city: String) {
        val cleaned = problemText.trim()
        if (cleaned.length < 6) {
            _events.tryEmit("Please describe the hotel or restaurant problem first.")
            return
        }
        val propertyContext = "City: $city, Rooms: ${snapshot.rooms.size}, Dining Tables: ${snapshot.tables.size}, " +
            "Checklist completion: ${snapshot.checklistCompletionPct}%, Open Tickets: ${snapshot.openTickets.size}, " +
            "Monthly Bills: ₹${snapshot.totalExpensesWithGstInr}, Water Logged in Zones: ${snapshot.totalZoneWaterLiters} L"

        viewModelScope.launch {
            _aiState.value = AiPlanState.Generating
            HospitalityAiEngine.solveHospitalityProblem(
                problemDescription = cleaned,
                propertyContext = propertyContext,
                language = language
            ).onSuccess { generated ->
                val localPlan = HotelAiPlan(
                    userId = currentUserId,
                    problemSummary = generated.problemSummary,
                    language = language,
                    rootCause = generated.rootCause,
                    urgency = generated.urgency,
                    monthlySavingsInr = generated.monthlySavingsInr,
                    waterImpactLiters = generated.waterImpactLiters,
                    immediateSteps = generated.immediateSteps,
                    staffSop = generated.staffSop,
                    preventionTips = generated.preventionTips
                )
                repository.saveAiPlan(language, generated)
                    .onSuccess { savedId ->
                        _aiState.value = AiPlanState.Success(localPlan.copy(id = savedId))
                        _events.tryEmit("AI action plan ready & saved!")
                    }
                    .onFailure {
                        _aiState.value = AiPlanState.Success(localPlan)
                        _events.tryEmit("Plan ready (could not sync history).")
                    }
            }.onFailure { err ->
                _aiState.value = AiPlanState.Error(err.message ?: "Could not analyze problem.")
            }
        }
    }

    fun showSavedPlan(plan: HotelAiPlan) {
        _aiState.value = AiPlanState.Success(plan)
    }

    fun deleteSavedPlan(planId: String) {
        viewModelScope.launch {
            repository.deleteAiPlan(planId)
                .onSuccess { _events.tryEmit("Saved plan deleted.") }
                .onFailure { _events.tryEmit("Could not delete plan.") }
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "HospitalityVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
