package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DietaryType
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.example.data.MenuRepository
import com.example.data.SpiceLevel
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MenuViewModel(
    private val repository: MenuRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    private val _cart = MutableStateFlow<Map<String, Int>>(emptyMap())
    val cart: StateFlow<Map<String, Int>> = _cart

    val menuState: StateFlow<UiState<List<MenuItem>>> =
        repository.observeMenuItems(currentUserId)
            .map<List<MenuItem>, UiState<List<MenuItem>>> { UiState.Success(it) }
            .catch { error ->
                val root = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (root == null && error is CancellationException) throw error
                Log.w(TAG, "Menu stream error", root ?: error)
                emit(UiState.Error((root ?: error).message ?: "Unable to load digital menu"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun loadStarterMenu() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.loadStarterMenu()
                .onSuccess { count -> _events.tryEmit("Loaded $count popular restaurant dishes!") }
                .onFailure { _events.tryEmit("Could not load starter menu.") }
            _isBusy.value = false
        }
    }

    fun addDish(
        name: String,
        category: MenuCategory,
        priceInr: Int,
        dietary: DietaryType,
        description: String,
        spiceLevel: SpiceLevel,
        isBestseller: Boolean,
        waterTag: String
    ) {
        if (name.trim().isEmpty() || priceInr <= 0) {
            _events.tryEmit("Enter dish name and valid ₹ price.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.addMenuItem(
                name = name,
                category = category,
                priceInr = priceInr,
                dietary = dietary,
                description = description,
                spiceLevel = spiceLevel,
                isBestseller = isBestseller,
                waterTag = waterTag
            ).onSuccess {
                _events.tryEmit("$name added to digital menu.")
            }.onFailure {
                _events.tryEmit("Could not save dish.")
            }
            _isBusy.value = false
        }
    }

    fun toggleAvailability(item: MenuItem) {
        viewModelScope.launch {
            repository.toggleAvailability(item)
                .onFailure { _events.tryEmit("Could not update availability.") }
        }
    }

    fun toggleBestseller(item: MenuItem) {
        viewModelScope.launch {
            repository.toggleBestseller(item)
                .onFailure { _events.tryEmit("Could not update bestseller tag.") }
        }
    }

    fun deleteDish(itemId: String) {
        viewModelScope.launch {
            repository.deleteMenuItem(itemId)
                .onSuccess {
                    _cart.value = _cart.value - itemId
                    _events.tryEmit("Dish removed from menu.")
                }
                .onFailure { _events.tryEmit("Could not delete dish.") }
        }
    }

    fun incrementCart(itemId: String) {
        val current = _cart.value[itemId] ?: 0
        _cart.value = _cart.value + (itemId to (current + 1).coerceAtMost(50))
    }

    fun decrementCart(itemId: String) {
        val current = _cart.value[itemId] ?: 0
        _cart.value = if (current <= 1) _cart.value - itemId else _cart.value + (itemId to (current - 1))
    }

    fun clearCart() {
        _cart.value = emptyMap()
    }

    private companion object {
        const val TAG = "MenuVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
