package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AlertStatus
import com.example.data.DailyUsagePoint
import com.example.data.DetectedLeakCandidate
import com.example.data.IndiaWaterCatalog
import com.example.data.JalRakshaRepository
import com.example.data.LeakAlert
import com.example.data.LeakDetector
import com.example.data.LeaderboardEntry
import com.example.data.LogSource
import com.example.data.MeterMode
import com.example.data.UserProfile
import com.example.data.WaterCategory
import com.example.data.WaterLog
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

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class HouseholdSnapshot(
    val profile: UserProfile?,
    val logs: List<WaterLog>,
    val alerts: List<LeakAlert>,
    val leaderboard: List<LeaderboardEntry>,
    val todayKey: String = LeakDetector.todayKey()
) {
    val effectiveMembers: Int get() = (profile?.householdMembers ?: 4).coerceIn(1, 20)
    val dailyGoalLiters: Int get() = (profile?.dailyGoalLiters ?: (effectiveMembers * IndiaWaterCatalog.RECOMMENDED_LPCD_GOAL)).coerceAtLeast(50)
    val cpheeoBenchmarkLiters: Int get() = effectiveMembers * IndiaWaterCatalog.CPHEEO_LPCD_BENCHMARK
    val todayLogs: List<WaterLog> get() = logs.filter { it.dayKey == todayKey }
    val todayUsedLiters: Int get() = todayLogs.sumOf { it.liters }
    val todayRemainingLiters: Int get() = (dailyGoalLiters - todayUsedLiters).coerceAtLeast(0)
    val todayLpcd: Int get() = todayUsedLiters / effectiveMembers
    val weeklyPoints: List<DailyUsagePoint> get() = LeakDetector.lastSevenDays(logs)
    val categoryTotals: Map<WaterCategory, Int>
        get() = todayLogs
            .groupBy { WaterCategory.fromRaw(it.category) }
            .mapValues { (_, list) -> list.sumOf { it.liters } }
            .toList()
            .sortedByDescending { it.second }
            .toMap()
    val openAlerts: List<LeakAlert> get() = alerts.filter { AlertStatus.fromRaw(it.status) == AlertStatus.OPEN }
    val resolvedAlerts: List<LeakAlert> get() = alerts.filter { AlertStatus.fromRaw(it.status) != AlertStatus.OPEN }
    val openLossLph: Int get() = openAlerts.sumOf { it.estimatedLossLph }
    val openLossMonthlyInr: Int
        get() = (openLossLph * 24 * 30 * IndiaWaterCatalog.AVG_TARIFF_INR_PER_LITER).toInt()
    val efficiencyPct: Int get() = LeakDetector.computeEfficiencyPct(todayUsedLiters, effectiveMembers)
    val monthlyProjectedSavings: Int
        get() = LeakDetector.computeMonthlyProjectedSavings(
            logs = logs,
            members = effectiveMembers,
            bonusLeakSavingsLiters = profile?.totalLitersSaved ?: 0
        )
}

class JalRakshaViewModel(
    private val repository: JalRakshaRepository,
    private val currentUserId: String,
    private val initialDisplayName: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    private val profileFlow: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Profile stream error", root)
                emit(UiState.Error(root.message ?: "Unable to load household profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val logsFlow: StateFlow<UiState<List<WaterLog>>> =
        repository.observeWaterLogs(currentUserId)
            .map<List<WaterLog>, UiState<List<WaterLog>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Water logs stream error", root)
                emit(UiState.Error(root.message ?: "Unable to load consumption logs"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val alertsFlow: StateFlow<UiState<List<LeakAlert>>> =
        repository.observeLeakAlerts(currentUserId)
            .map<List<LeakAlert>, UiState<List<LeakAlert>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Leak alerts stream error", root)
                emit(UiState.Error(root.message ?: "Unable to load leak alerts"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val leaderboardFlow: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard(currentUserId)
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Leaderboard stream error", root)
                emit(UiState.Error(root.message ?: "Unable to load community leaderboard"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val uiState: StateFlow<UiState<HouseholdSnapshot>> = combine(
        profileFlow,
        logsFlow,
        alertsFlow,
        leaderboardFlow
    ) { profileState, logsState, alertsState, boardState ->
        when {
            profileState is UiState.Error -> UiState.Error(profileState.message)
            logsState is UiState.Error -> UiState.Error(logsState.message)
            alertsState is UiState.Error -> UiState.Error(alertsState.message)
            profileState is UiState.Loading && logsState is UiState.Loading -> UiState.Loading
            else -> {
                val profile = (profileState as? UiState.Success)?.data
                val logs = (logsState as? UiState.Success)?.data.orEmpty()
                val alerts = (alertsState as? UiState.Success)?.data.orEmpty()
                val board = (boardState as? UiState.Success)?.data.orEmpty()
                UiState.Success(
                    HouseholdSnapshot(
                        profile = profile,
                        logs = logs,
                        alerts = alerts,
                        leaderboard = board
                    )
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureProfileInitialized(displayName = initialDisplayName)
                .onFailure { err ->
                    Log.w(TAG, "Profile initialization failed", err)
                }
        }
    }

    fun logWaterUsage(
        category: WaterCategory,
        liters: Int,
        flowRateLpm: Double? = null,
        note: String? = null,
        source: LogSource = LogSource.MANUAL
    ) {
        if (liters !in 1..10000) {
            _events.tryEmit("Enter a valid volume between 1 and 10,000 liters.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.addWaterLog(
                category = category,
                liters = liters,
                flowRateLpm = flowRateLpm,
                note = note,
                source = source
            ).onSuccess { leakCandidate ->
                if (leakCandidate != null) {
                    _events.tryEmit("Logged $liters L. Leak alert created: ${leakCandidate.title}")
                } else {
                    _events.tryEmit("Logged $liters L under ${category.label}")
                }
            }.onFailure { err ->
                _events.tryEmit("Could not save log: ${err.localizedMessage ?: "Try again"}")
            }
            _isBusy.value = false
        }
    }

    fun deleteWaterLog(log: WaterLog) {
        viewModelScope.launch {
            repository.deleteWaterLog(log)
                .onSuccess { _events.tryEmit("Entry removed.") }
                .onFailure { _events.tryEmit("Could not delete entry.") }
        }
    }

    fun reportLeakCandidate(candidate: DetectedLeakCandidate) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createLeakAlert(candidate)
                .onSuccess { _events.tryEmit("Leak alert saved to your Leaks dashboard.") }
                .onFailure { err ->
                    _events.tryEmit("Could not save alert: ${err.localizedMessage ?: "Try again"}")
                }
            _isBusy.value = false
        }
    }

    fun updateAlertStatus(alert: LeakAlert, resolved: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.resolveLeakAlert(alert, resolved)
                .onSuccess { avoidedLiters ->
                    if (resolved) {
                        _events.tryEmit("Leak marked fixed! Est. $avoidedLiters L/day saved.")
                    } else {
                        _events.tryEmit("Alert dismissed.")
                    }
                }
                .onFailure { err ->
                    _events.tryEmit("Could not update alert: ${err.localizedMessage ?: "Try again"}")
                }
            _isBusy.value = false
        }
    }

    fun saveHouseholdProfile(
        displayName: String,
        city: String,
        locality: String,
        householdMembers: Int,
        dailyGoalLiters: Int,
        meterMode: MeterMode
    ) {
        if (displayName.trim().isEmpty()) {
            _events.tryEmit("Please enter a household name.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(
                displayName = displayName,
                city = city,
                locality = locality,
                householdMembers = householdMembers,
                dailyGoalLiters = dailyGoalLiters,
                meterMode = meterMode
            ).onSuccess {
                _events.tryEmit("Household settings saved.")
            }.onFailure { err ->
                _events.tryEmit("Save failed: ${err.localizedMessage ?: "Try again"}")
            }
            _isBusy.value = false
        }
    }

    fun publishToLeaderboard(snapshot: HouseholdSnapshot) {
        val profile = snapshot.profile ?: UserProfile(
            userId = currentUserId,
            displayName = initialDisplayName.ifBlank { "JalRaksha Home" },
            city = "Bengaluru",
            householdMembers = snapshot.effectiveMembers,
            dailyGoalLiters = snapshot.dailyGoalLiters
        )
        viewModelScope.launch {
            _isBusy.value = true
            repository.syncLeaderboardEntry(
                profile = profile,
                monthlySavingsLiters = snapshot.monthlyProjectedSavings,
                efficiencyPct = snapshot.efficiencyPct
            ).onSuccess {
                _events.tryEmit("Score synced to the ${profile.city} community board!")
            }.onFailure { err ->
                _events.tryEmit("Sync failed: ${err.localizedMessage ?: "Try again"}")
            }
            _isBusy.value = false
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "JalRakshaVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
