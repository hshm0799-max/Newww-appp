package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AddressLabel
import com.example.data.JalMartCatalog
import com.example.data.OrderStatus
import com.example.data.PaymentMode
import com.example.data.ShopAddress
import com.example.data.ShopCartItem
import com.example.data.ShopCategory
import com.example.data.ShopOrder
import com.example.data.ShopProduct
import com.example.data.ShopSort
import com.example.ui.JalMartSnapshot
import com.example.ui.JalMartViewModel
import com.example.ui.UiState
import java.text.SimpleDateFormat
import java.util.Locale

enum class JalMartTab(val label: String, val icon: ImageVector) {
    STORE("Store", Icons.Filled.Storefront),
    WISHLIST("Wishlist", Icons.Filled.Favorite),
    CART("Cart", Icons.Filled.ShoppingCart),
    ORDERS("Orders", Icons.Filled.Inventory2)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JalMartScreen(
    viewModel: JalMartViewModel,
    currentUserName: String,
    onBack: () -> Unit,
    initialTab: JalMartTab = JalMartTab.STORE
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedProductId by viewModel.selectedProductId.collectAsState()
    val activeReviews by viewModel.activeReviews.collectAsState()
    val isBusy by viewModel.isBusy.collectAsState()

    var currentTab by remember { mutableStateOf(initialTab) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ShopCategory?>(null) }
    var selectedSort by remember { mutableStateOf(ShopSort.POPULAR) }
    var showAddAddressSheet by remember { mutableStateOf(false) }
    var selectedAddressId by remember { mutableStateOf<String?>(null) }
    var selectedPayment by remember { mutableStateOf(PaymentMode.COD) }
    var applyPointsDiscount by remember { mutableStateOf(true) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val snapshot = (uiState as? UiState.Success)?.data ?: JalMartSnapshot()
    val totalCartItems = remember(snapshot.cart) { snapshot.cart.sumOf { it.quantity } }

    LaunchedEffect(snapshot.addresses) {
        if (selectedAddressId == null || snapshot.addresses.none { it.id == selectedAddressId }) {
            selectedAddressId = snapshot.addresses.firstOrNull()?.id
        }
    }

    val detailProduct = selectedProductId?.let { JalMartCatalog.productById(it) }
    if (detailProduct != null) {
        val qty = snapshot.cart.firstOrNull { it.productId == detailProduct.id }?.quantity ?: 0
        JalMartProductDetailScreen(
            product = detailProduct,
            reviews = activeReviews,
            isWishlisted = snapshot.wishlist.contains(detailProduct.id),
            cartQty = qty,
            currentUserId = viewModel.currentUserId,
            currentUserName = currentUserName,
            walletPoints = snapshot.walletPoints,
            onBack = { viewModel.closeProduct() },
            onToggleWishlist = {
                viewModel.toggleWishlist(detailProduct.id, snapshot.wishlist.contains(detailProduct.id))
            },
            onAddToCart = { viewModel.addToCart(detailProduct.id, qty) },
            onBuyNow = {
                if (qty == 0) viewModel.addToCart(detailProduct.id, 0)
                viewModel.closeProduct()
                currentTab = JalMartTab.CART
            },
            onPostReview = { rating, comment, onDone ->
                viewModel.postReview(
                    productId = detailProduct.id,
                    authorName = currentUserName.ifBlank { "JalRaksha Buyer" },
                    rating = rating,
                    comment = comment,
                    onPosted = onDone
                )
            },
            onDeleteReview = { viewModel.deleteReview(it) }
        )
        return
    }

    BackHandler(onBack = onBack)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiary
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingBag,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "JalMart",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${snapshot.walletPoints} Reel pts available",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("jalmart_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    if (currentTab == JalMartTab.STORE) {
                        IconButton(
                            onClick = { searchVisible = !searchVisible },
                            modifier = Modifier.testTag("jalmart_search_toggle")
                        ) {
                            Icon(
                                imageVector = if (searchVisible) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = "Search products"
                            )
                        }
                    }
                    IconButton(
                        onClick = { currentTab = JalMartTab.CART },
                        modifier = Modifier.testTag("jalmart_top_cart_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (totalCartItems > 0) {
                                    Badge { Text("$totalCartItems") }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingCart,
                                contentDescription = "Open cart"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            NavigationBar {
                JalMartTab.entries.forEach { tab ->
                    val badgeCount = when (tab) {
                        JalMartTab.CART -> totalCartItems
                        JalMartTab.WISHLIST -> snapshot.wishlist.size
                        JalMartTab.ORDERS -> snapshot.orders.count { it.status == OrderStatus.PLACED.name }
                        JalMartTab.STORE -> 0
                    }
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        modifier = Modifier.testTag("jalmart_tab_${tab.name.lowercase()}"),
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (badgeCount > 0) Badge { Text("$badgeCount") }
                                }
                            ) {
                                Icon(tab.icon, contentDescription = tab.label)
                            }
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (uiState) {
                is UiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is UiState.Error -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = (uiState as UiState.Error).message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(onClick = onBack) { Text("Go Back") }
                    }
                }
                is UiState.Success -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (searchVisible && currentTab == JalMartTab.STORE) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search aerators, smart meters, hotel kits...") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("jalmart_search_input")
                            )
                        }

                        when (currentTab) {
                            JalMartTab.STORE -> JalMartStoreContent(
                                snapshot = snapshot,
                                searchQuery = searchQuery,
                                selectedCategory = selectedCategory,
                                selectedSort = selectedSort,
                                onSelectCategory = { selectedCategory = it },
                                onSelectSort = { selectedSort = it },
                                onOpenProduct = { viewModel.openProduct(it) },
                                onToggleWishlist = { pid, saved -> viewModel.toggleWishlist(pid, saved) },
                                onAddToCart = { pid, qty -> viewModel.addToCart(pid, qty) }
                            )
                            JalMartTab.WISHLIST -> JalMartWishlistContent(
                                wishlistIds = snapshot.wishlist,
                                cart = snapshot.cart,
                                onOpenProduct = { viewModel.openProduct(it) },
                                onRemoveWishlist = { viewModel.toggleWishlist(it, true) },
                                onMoveToCart = { pid, qty ->
                                    viewModel.addToCart(pid, qty)
                                    viewModel.toggleWishlist(pid, true)
                                },
                                onExploreStore = { currentTab = JalMartTab.STORE }
                            )
                            JalMartTab.CART -> JalMartCartContent(
                                snapshot = snapshot,
                                selectedAddressId = selectedAddressId,
                                selectedPayment = selectedPayment,
                                applyPointsDiscount = applyPointsDiscount,
                                isBusy = isBusy,
                                onSelectAddress = { selectedAddressId = it },
                                onDeleteAddress = { viewModel.deleteAddress(it) },
                                onOpenAddAddress = { showAddAddressSheet = true },
                                onSelectPayment = { selectedPayment = it },
                                onTogglePoints = { applyPointsDiscount = it },
                                onSetQty = { pid, qty -> viewModel.setCartQty(pid, qty) },
                                onOpenProduct = { viewModel.openProduct(it) },
                                onPlaceOrder = { addr ->
                                    viewModel.placeOrder(
                                        cartItems = snapshot.cart,
                                        address = addr,
                                        paymentMode = selectedPayment,
                                        applyPointsDiscount = applyPointsDiscount,
                                        onSuccess = { currentTab = JalMartTab.ORDERS }
                                    )
                                },
                                onExploreStore = { currentTab = JalMartTab.STORE }
                            )
                            JalMartTab.ORDERS -> JalMartOrdersContent(
                                orders = snapshot.orders,
                                isBusy = isBusy,
                                onCancelOrder = { viewModel.cancelOrder(it) },
                                onExploreStore = { currentTab = JalMartTab.STORE }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddAddressSheet) {
        AddAddressSheet(
            isBusy = isBusy,
            onDismiss = { showAddAddressSheet = false },
            onSave = { name, phone, pin, line, city, label ->
                viewModel.saveAddress(
                    fullName = name,
                    phone = phone,
                    pincode = pin,
                    addressLine = line,
                    city = city,
                    label = label,
                    onSaved = { showAddAddressSheet = false }
                )
            }
        )
    }
}

@Composable
private fun JalMartStoreContent(
    snapshot: JalMartSnapshot,
    searchQuery: String,
    selectedCategory: ShopCategory?,
    selectedSort: ShopSort,
    onSelectCategory: (ShopCategory?) -> Unit,
    onSelectSort: (ShopSort) -> Unit,
    onOpenProduct: (String) -> Unit,
    onToggleWishlist: (String, Boolean) -> Unit,
    onAddToCart: (String, Int) -> Unit
) {
    val products = remember(searchQuery, selectedCategory, selectedSort) {
        JalMartCatalog.filterAndSort(JalMartCatalog.products, selectedCategory, searchQuery, selectedSort)
    }
    val cartQtyMap = remember(snapshot.cart) { snapshot.cart.associate { it.productId to it.quantity } }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 168.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Flipkart-style promotional Reel Points banner
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MaterialTheme.colorScheme.tertiary
                            ) {
                                Text(
                                    text = "BIG WATER-SAVER SALE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onTertiary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            Text(
                                text = "Use Reel Points for up to 50% OFF",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "2 pts = ₹1 off • Free delivery ≥ ₹${JalMartCatalog.FREE_DELIVERY_THRESHOLD}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f),
                            modifier = Modifier.size(50.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.LocalOffer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Category strip
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All Deals") },
                    modifier = Modifier.testTag("jalmart_cat_all")
                )
                ShopCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onSelectCategory(if (selectedCategory == cat) null else cat) },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("jalmart_cat_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // Sort strip
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sort:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
                ShopSort.entries.forEach { sort ->
                    FilterChip(
                        selected = selectedSort == sort,
                        onClick = { onSelectSort(sort) },
                        label = { Text(sort.label) },
                        modifier = Modifier.testTag("jalmart_sort_${sort.name.lowercase()}")
                    )
                }
            }
        }

        if (products.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No products match \"$searchQuery\"",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        } else {
            items(products, key = { it.id }) { product ->
                JalMartProductCard(
                    product = product,
                    isWishlisted = snapshot.wishlist.contains(product.id),
                    cartQty = cartQtyMap[product.id] ?: 0,
                    onClick = { onOpenProduct(product.id) },
                    onToggleWishlist = {
                        onToggleWishlist(product.id, snapshot.wishlist.contains(product.id))
                    },
                    onAddToCart = { onAddToCart(product.id, cartQtyMap[product.id] ?: 0) }
                )
            }
        }
    }
}

@Composable
private fun JalMartProductCard(
    product: ShopProduct,
    isWishlisted: Boolean,
    cartQty: Int,
    onClick: () -> Unit,
    onToggleWishlist: () -> Unit,
    onAddToCart: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("jalmart_product_${product.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.05f)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Image(
                    painter = painterResource(JalMartCatalog.imageResForKey(product.imageKey)),
                    contentDescription = product.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                IconButton(
                    onClick = onToggleWishlist,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("jalmart_wish_${product.id}")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isWishlisted) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Toggle wishlist",
                                tint = if (isWishlisted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (product.discountPct > 0) {
                    Surface(
                        shape = RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 8.dp)
                    ) {
                        Text(
                            text = "${product.discountPct}% OFF",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = product.brand,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (product.assured) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "Assured",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Text(
                    text = product.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f", product.rating),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                    Text(
                        text = "(${product.ratingCount})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "₹${product.priceInr}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "₹${product.mrpInr}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textDecoration = TextDecoration.LineThrough
                    )
                }

                Button(
                    onClick = onAddToCart,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("jalmart_add_${product.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (cartQty > 0) "In Cart ($cartQty)" else "Add",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun JalMartWishlistContent(
    wishlistIds: Set<String>,
    cart: List<ShopCartItem>,
    onOpenProduct: (String) -> Unit,
    onRemoveWishlist: (String) -> Unit,
    onMoveToCart: (String, Int) -> Unit,
    onExploreStore: () -> Unit
) {
    val items = remember(wishlistIds) { wishlistIds.mapNotNull { JalMartCatalog.productById(it) } }
    if (items.isEmpty()) {
        EmptyStateBlock(
            icon = Icons.Outlined.FavoriteBorder,
            title = "Your wishlist is empty",
            subtitle = "Tap the heart on any water-saving gadget or hotel supply kit to save it here.",
            ctaLabel = "Explore Store",
            onCta = onExploreStore
        )
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(items, key = { it.id }) { p ->
            val currentQty = cart.firstOrNull { it.productId == p.id }?.quantity ?: 0
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenProduct(p.id) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(JalMartCatalog.imageResForKey(p.imageKey)),
                        contentDescription = p.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = p.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "₹${p.priceInr}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${p.discountPct}% off",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onMoveToCart(p.id, currentQty) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Move to Cart")
                            }
                            IconButton(onClick = { onRemoveWishlist(p.id) }) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Remove from wishlist",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JalMartCartContent(
    snapshot: JalMartSnapshot,
    selectedAddressId: String?,
    selectedPayment: PaymentMode,
    applyPointsDiscount: Boolean,
    isBusy: Boolean,
    onSelectAddress: (String) -> Unit,
    onDeleteAddress: (String) -> Unit,
    onOpenAddAddress: () -> Unit,
    onSelectPayment: (PaymentMode) -> Unit,
    onTogglePoints: (Boolean) -> Unit,
    onSetQty: (String, Int) -> Unit,
    onOpenProduct: (String) -> Unit,
    onPlaceOrder: (ShopAddress) -> Unit,
    onExploreStore: () -> Unit
) {
    if (snapshot.cart.isEmpty()) {
        EmptyStateBlock(
            icon = Icons.Filled.ShoppingCart,
            title = "Your cart is empty",
            subtitle = "Add tap aerators, smart meters, or hotel kits and save up to 50% with Reel Points.",
            ctaLabel = "Start Shopping",
            onCta = onExploreStore
        )
        return
    }

    val breakdown = remember(snapshot.cart, snapshot.walletPoints, applyPointsDiscount) {
        JalMartCatalog.calculateCheckoutBreakdown(snapshot.cart, snapshot.walletPoints, applyPointsDiscount)
    }
    val selectedAddress = snapshot.addresses.firstOrNull { it.id == selectedAddressId }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(snapshot.cart, key = { it.productId }) { item ->
            val p = JalMartCatalog.productById(item.productId) ?: return@items
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(JalMartCatalog.imageResForKey(p.imageKey)),
                        contentDescription = p.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenProduct(p.id) }
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = p.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "₹${p.priceInr} × ${item.quantity} = ₹${p.priceInr * item.quantity}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(
                                onClick = { onSetQty(p.id, item.quantity - 1) },
                                modifier = Modifier.testTag("jalmart_qty_minus_${p.id}")
                            ) {
                                Icon(
                                    imageVector = if (item.quantity <= 1) Icons.Filled.Delete else Icons.Filled.Remove,
                                    contentDescription = "Decrease quantity",
                                    tint = if (item.quantity <= 1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${item.quantity}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { onSetQty(p.id, item.quantity + 1) },
                                enabled = item.quantity < 20,
                                modifier = Modifier.testTag("jalmart_qty_plus_${p.id}")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                            }
                        }
                    }
                }
            }
        }

        // Reel Points redemption card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Apply Reel Reward Points",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Text(
                            text = if (breakdown.maxUsablePoints > 0) {
                                "Use ${breakdown.maxUsablePoints} pts to save ₹${breakdown.maxUsablePoints / 2} (max 50% off)"
                            } else {
                                "Earn Reel Points by uploading videos to unlock discounts"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                        )
                    }
                    Switch(
                        checked = applyPointsDiscount && breakdown.maxUsablePoints > 0,
                        onCheckedChange = onTogglePoints,
                        enabled = breakdown.maxUsablePoints > 0,
                        modifier = Modifier.testTag("jalmart_points_switch")
                    )
                }
            }
        }

        // Delivery address card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Delivery Address",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = onOpenAddAddress,
                            modifier = Modifier.testTag("jalmart_add_address_button")
                        ) {
                            Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add New")
                        }
                    }

                    if (snapshot.addresses.isEmpty()) {
                        Text(
                            text = "Add your home, hotel, or restaurant delivery address to place this order.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        snapshot.addresses.forEach { addr ->
                            val selected = addr.id == selectedAddressId
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectAddress(addr.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RadioButton(
                                        selected = selected,
                                        onClick = { onSelectAddress(addr.id) }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = addr.fullName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.secondaryContainer
                                            ) {
                                                Text(
                                                    text = addr.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${addr.addressLine}, ${addr.city} - ${addr.pincode}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Ph: ${addr.phone}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteAddress(addr.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.Delete,
                                            contentDescription = "Delete address",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Payment method card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Payment Option",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    PaymentMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectPayment(mode) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedPayment == mode,
                                onClick = { onSelectPayment(mode) }
                            )
                            Column {
                                Text(mode.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(mode.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Price breakdown card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Price Details",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    PriceRow("Cart Subtotal", "₹${breakdown.subtotalInr}")
                    if (breakdown.discountInr > 0) {
                        PriceRow(
                            "Reel Points (${breakdown.pointsUsed} pts)",
                            "- ₹${breakdown.discountInr}",
                            highlight = true
                        )
                    }
                    PriceRow(
                        "Delivery Fee",
                        if (breakdown.deliveryFeeInr == 0) "FREE" else "₹${breakdown.deliveryFeeInr}",
                        highlight = breakdown.deliveryFeeInr == 0
                    )
                    PriceRow("GST (${JalMartCatalog.GST_PERCENT}%)", "₹${breakdown.gstInr}")
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Total Payable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text("₹${breakdown.finalTotalInr}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Button(
                        onClick = { if (selectedAddress != null) onPlaceOrder(selectedAddress) },
                        enabled = !isBusy && selectedAddress != null,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("jalmart_place_order_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onTertiary
                            )
                        } else {
                            Text(
                                text = if (selectedAddress == null) "Select Delivery Address" else "Place Order • ₹${breakdown.finalTotalInr}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun JalMartOrdersContent(
    orders: List<ShopOrder>,
    isBusy: Boolean,
    onCancelOrder: (ShopOrder) -> Unit,
    onExploreStore: () -> Unit
) {
    if (orders.isEmpty()) {
        EmptyStateBlock(
            icon = Icons.Filled.Inventory2,
            title = "No orders placed yet",
            subtitle = "Track your JalMart deliveries and refunds right here.",
            ctaLabel = "Browse Deals",
            onCta = onExploreStore
        )
        return
    }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(orders, key = { it.id }) { order ->
            val isPlaced = order.status == OrderStatus.PLACED.name
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = order.orderCode.ifBlank { "JM-ORDER" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            order.createdAt?.toDate()?.let { d ->
                                Text(
                                    text = dateFmt.format(d),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (isPlaced) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPlaced) Icons.Filled.LocalShipping else Icons.Filled.Close,
                                    contentDescription = null,
                                    tint = if (isPlaced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = OrderStatus.fromRaw(order.status).label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPlaced) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (isPlaced) {
                        LinearProgressIndicator(
                            progress = { 0.45f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(99.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Text("Confirmed", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            }
                            Text("Packing", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Shipped", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Delivered", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Text(
                        text = order.itemsSummary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Deliver to: ${order.shippingAddress}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "₹${order.finalTotalInr} • ${order.paymentMode.replace("_", " ")}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (order.pointsUsed > 0) {
                                Text(
                                    text = "Saved ₹${order.discountInr} with ${order.pointsUsed} Reel pts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (isPlaced) {
                            OutlinedButton(
                                onClick = { onCancelOrder(order) },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("jalmart_cancel_order_${order.id}")
                            ) {
                                Text(if (order.pointsUsed > 0) "Cancel & Refund" else "Cancel")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateBlock(
    icon: ImageVector,
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCta: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(onClick = onCta, shape = RoundedCornerShape(12.dp)) {
            Text(ctaLabel)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddAddressSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, AddressLabel) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var pincode by remember { mutableStateOf("") }
    var addressLine by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var label by remember { mutableStateOf(AddressLabel.HOME) }

    val phoneValid = phone.matches(Regex("^[6-9][0-9]{9}$"))
    val pinValid = pincode.matches(Regex("^[1-9][0-9]{5}$"))
    val formValid = fullName.trim().length >= 2 && phoneValid && pinValid &&
        addressLine.trim().length >= 5 && city.trim().length >= 2

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Add Delivery Address", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = fullName,
                onValueChange = { if (it.length <= 60) fullName = it },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("jalmart_addr_name")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = phone,
                    onValueChange = { if (it.length <= 10 && it.all(Char::isDigit)) phone = it },
                    label = { Text("10-digit Mobile") },
                    isError = phone.isNotEmpty() && !phoneValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("jalmart_addr_phone")
                )
                OutlinedTextField(
                    value = pincode,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pincode = it },
                    label = { Text("Pincode") },
                    isError = pincode.isNotEmpty() && !pinValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.8f).testTag("jalmart_addr_pincode")
                )
            }
            OutlinedTextField(
                value = addressLine,
                onValueChange = { if (it.length <= 140) addressLine = it },
                label = { Text("House / Flat / Hotel Name, Street, Area") },
                modifier = Modifier.fillMaxWidth().testTag("jalmart_addr_line")
            )
            OutlinedTextField(
                value = city,
                onValueChange = { if (it.length <= 50) city = it },
                label = { Text("City / District") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("jalmart_addr_city")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AddressLabel.entries.forEach { item ->
                    FilterChip(
                        selected = label == item,
                        onClick = { label = item },
                        leadingIcon = {
                            val ic = when (item) {
                                AddressLabel.HOME -> Icons.Filled.Home
                                AddressLabel.HOTEL -> Icons.Filled.Hotel
                                AddressLabel.WORK -> Icons.Filled.Work
                            }
                            Icon(ic, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(item.label) }
                    )
                }
            }
            Button(
                onClick = { onSave(fullName.trim(), phone, pincode, addressLine.trim(), city.trim(), label) },
                enabled = formValid && !isBusy,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("jalmart_save_address_button")
            ) {
                Text("Save Address", fontWeight = FontWeight.Bold)
            }
        }
    }
}
