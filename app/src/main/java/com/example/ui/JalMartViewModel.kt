package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AddressLabel
import com.example.data.JalMartRepository
import com.example.data.PaymentMode
import com.example.data.ReelsRewardsRepository
import com.example.data.ShopAddress
import com.example.data.ShopCartItem
import com.example.data.ShopOrder
import com.example.data.ShopReview
import com.example.data.ShopWishlistItem
import com.example.security.ActionRateLimiter
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class JalMartSnapshot(
    val cart: List<ShopCartItem> = emptyList(),
    val wishlist: Set<String> = emptySet(),
    val addresses: List<ShopAddress> = emptyList(),
    val orders: List<ShopOrder> = emptyList(),
    val walletPoints: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class JalMartViewModel(
    private val repository: JalMartRepository,
    rewardsRepository: ReelsRewardsRepository,
    val currentUserId: String
) : ViewModel() {

    private val rateLimiter = ActionRateLimiter()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy

    private val _selectedProductId = MutableStateFlow<String?>(null)
    val selectedProductId: StateFlow<String?> = _selectedProductId

    val uiState: StateFlow<UiState<JalMartSnapshot>> = combine(
        repository.observeCart(currentUserId),
        repository.observeWishlist(currentUserId),
        repository.observeAddresses(currentUserId),
        repository.observeOrders(currentUserId),
        rewardsRepository.observeWallet(currentUserId)
    ) { cart, wish, addrs, orders, wallet ->
        JalMartSnapshot(
            cart = cart.sortedBy { it.productId },
            wishlist = wish.map(ShopWishlistItem::productId).toSet(),
            addresses = addrs,
            orders = orders,
            walletPoints = wallet.balancePoints.coerceAtLeast(0)
        )
    }
        .map<JalMartSnapshot, UiState<JalMartSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error(fsError?.message ?: error.message ?: "Unable to load JalMart."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UiState.Loading
        )

    val activeReviews: StateFlow<List<ShopReview>> = _selectedProductId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(emptyList())
            else repository.observeReviews(pid).catch { emit(emptyList()) }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun openProduct(productId: String) {
        _selectedProductId.value = productId
    }

    fun closeProduct() {
        _selectedProductId.value = null
    }

    fun addToCart(productId: String, currentQty: Int) {
        viewModelScope.launch {
            repository.setCartQuantity(productId, (currentQty + 1).coerceAtMost(20))
                .onSuccess { _events.tryEmit("Added to cart!") }
                .onFailure { _events.tryEmit(it.message ?: "Could not update cart.") }
        }
    }

    fun setCartQty(productId: String, qty: Int) {
        viewModelScope.launch {
            repository.setCartQuantity(productId, qty)
                .onFailure { _events.tryEmit(it.message ?: "Could not update quantity.") }
        }
    }

    fun toggleWishlist(productId: String, currentlyWishlisted: Boolean) {
        viewModelScope.launch {
            repository.toggleWishlist(productId, currentlyWishlisted)
                .onSuccess { saved ->
                    _events.tryEmit(if (saved) "Saved to Wishlist" else "Removed from Wishlist")
                }
                .onFailure { _events.tryEmit(it.message ?: "Could not update wishlist.") }
        }
    }

    fun saveAddress(
        fullName: String,
        phone: String,
        pincode: String,
        addressLine: String,
        city: String,
        label: AddressLabel,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveAddress(fullName, phone, pincode, addressLine, city, label)
            _isBusy.value = false
            res.onSuccess {
                _events.tryEmit("Delivery address saved!")
                onSaved()
            }.onFailure { _events.tryEmit(it.message ?: "Invalid address details.") }
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            repository.deleteAddress(addressId)
                .onSuccess { _events.tryEmit("Address removed.") }
        }
    }

    fun placeOrder(
        cartItems: List<ShopCartItem>,
        address: ShopAddress,
        paymentMode: PaymentMode,
        applyPointsDiscount: Boolean,
        onSuccess: (ShopOrder) -> Unit
    ) {
        if (!rateLimiter.allow("order", maxActions = 2, windowMs = 15_000L)) {
            _events.tryEmit("Please wait a moment before placing another order.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.placeOrderWithPoints(cartItems, address, paymentMode, applyPointsDiscount)
            _isBusy.value = false
            res.onSuccess { order ->
                _events.tryEmit("Order ${order.orderCode} placed!")
                onSuccess(order)
            }.onFailure { _events.tryEmit(it.message ?: "Could not place order.") }
        }
    }

    fun cancelOrder(order: ShopOrder) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.cancelOrderAndRefundPoints(order)
            _isBusy.value = false
            res.onSuccess { pts ->
                val msg = if (pts > 0) "Order cancelled. $pts Reel pts refunded!" else "Order cancelled."
                _events.tryEmit(msg)
            }.onFailure { _events.tryEmit(it.message ?: "Could not cancel order.") }
        }
    }

    fun postReview(productId: String, authorName: String, rating: Int, comment: String, onPosted: () -> Unit) {
        if (!rateLimiter.allow("review", maxActions = 2, windowMs = 20_000L)) {
            _events.tryEmit("Please wait before posting another review.")
            return
        }
        viewModelScope.launch {
            repository.postReview(productId, authorName, rating, comment)
                .onSuccess {
                    _events.tryEmit("Thanks for your review!")
                    onPosted()
                }
                .onFailure { _events.tryEmit(it.message ?: "Could not post review.") }
        }
    }

    fun deleteReview(reviewId: String) {
        viewModelScope.launch {
            repository.deleteReview(reviewId)
                .onSuccess { _events.tryEmit("Review deleted.") }
        }
    }
}
