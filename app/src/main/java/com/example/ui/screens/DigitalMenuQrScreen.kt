package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DietaryType
import com.example.data.LeakDetector
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.example.data.SpiceLevel
import com.example.qr.QrPosterGenerator
import com.example.ui.MenuViewModel
import com.example.ui.UiState
import com.example.ui.components.AddMenuDishSheet
import com.example.ui.theme.DeepSlateTeal
import com.example.ui.theme.MonsoonEmerald
import com.example.ui.theme.TerracottaAlert

private enum class MenuMode(val label: String, val icon: ImageVector) {
    MANAGE("Edit Menu", Icons.Filled.RestaurantMenu),
    PREVIEW("Customer View", Icons.Filled.MenuBook),
    QR_CODE("QR Poster", Icons.Filled.QrCode2)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigitalMenuQrScreen(
    viewModel: MenuViewModel,
    defaultRestaurantName: String,
    tableOptions: List<String>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val menuState by viewModel.menuState.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeMode by remember { mutableStateOf(MenuMode.MANAGE) }
    var selectedCategory by remember { mutableStateOf<MenuCategory?>(null) }
    var vegOnly by remember { mutableStateOf(false) }
    var showAddSheet by remember { mutableStateOf(false) }

    var restaurantName by remember(defaultRestaurantName) {
        mutableStateOf(defaultRestaurantName.ifBlank { "My Eco Restaurant" })
    }
    var selectedTable by remember { mutableStateOf("All Tables") }
    var useCustomUrl by remember { mutableStateOf(false) }
    var customMenuUrl by remember { mutableStateOf("") }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    val allTables = remember(tableOptions) {
        (listOf("All Tables") + tableOptions + listOf("T-01", "T-02", "T-03", "R-101")).distinct()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Digital Menu & QR Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Paperless menu, table cart & printable QR codes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("menu_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            if (activeMode == MenuMode.MANAGE) {
                ExtendedFloatingActionButton(
                    onClick = { showAddSheet = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = "Add dish") },
                    text = { Text("Add Dish") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("menu_fab_add_dish")
                )
            }
        }
    ) { innerPadding ->
        when (val s = menuState) {
            is UiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            is UiState.Error -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(s.message, color = MaterialTheme.colorScheme.error)
            }

            is UiState.Success -> {
                val allItems = s.data
                val filteredItems = allItems.filter { item ->
                    (selectedCategory == null || MenuCategory.fromRaw(item.category) == selectedCategory) &&
                        (!vegOnly || DietaryType.fromRaw(item.dietary).isVeg)
                }
                val previewItems = filteredItems.filter { it.isAvailable }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Mode switcher
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MenuMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = activeMode == mode,
                                    onClick = { activeMode = mode },
                                    leadingIcon = { Icon(mode.icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("menu_mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    if (activeMode == MenuMode.MANAGE || activeMode == MenuMode.PREVIEW) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = vegOnly,
                                    onClick = { vegOnly = !vegOnly },
                                    label = { Text("Veg Only") }
                                )
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategory = null },
                                    label = { Text("All (${allItems.size})") }
                                )
                                MenuCategory.entries.forEach { cat ->
                                    val count = allItems.count { MenuCategory.fromRaw(it.category) == cat }
                                    if (count > 0) {
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat },
                                            label = { Text("${cat.label} ($count)") }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (allItems.isEmpty() && activeMode != MenuMode.QR_CODE) {
                        item {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
                                    Text("Build Your Digital QR Menu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Load 12 popular Indian restaurant dishes in one tap, or add your own items with Veg/Non-Veg badges, GST cart preview, and printable table QR codes.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = { viewModel.loadStarterMenu() },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f).height(48.dp).testTag("load_starter_menu_button")
                                        ) {
                                            Text(if (isBusy) "Loading..." else "Load 12 Dishes")
                                        }
                                        OutlinedButton(
                                            onClick = { showAddSheet = true },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Add Dish")
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        when (activeMode) {
                            MenuMode.MANAGE -> {
                                items(filteredItems, key = { it.id }) { dish ->
                                    ManageDishCard(
                                        item = dish,
                                        onToggleAvailable = { viewModel.toggleAvailability(dish) },
                                        onToggleBestseller = { viewModel.toggleBestseller(dish) },
                                        onDelete = { viewModel.deleteDish(dish.id) }
                                    )
                                }
                            }

                            MenuMode.PREVIEW -> {
                                item {
                                    CustomerMenuHeader(
                                        restaurantName = restaurantName,
                                        tableLabel = selectedTable,
                                        itemCount = previewItems.size
                                    )
                                }
                                items(previewItems, key = { it.id }) { dish ->
                                    CustomerDishCard(
                                        item = dish,
                                        quantity = cart[dish.id] ?: 0,
                                        onAdd = { viewModel.incrementCart(dish.id) },
                                        onRemove = { viewModel.decrementCart(dish.id) }
                                    )
                                }
                                val cartLines = allItems.mapNotNull { item ->
                                    val qty = cart[item.id] ?: 0
                                    if (qty > 0) item to qty else null
                                }
                                if (cartLines.isNotEmpty()) {
                                    item {
                                        OrderSummaryCard(
                                            restaurantName = restaurantName,
                                            tableLabel = selectedTable,
                                            lines = cartLines,
                                            onClear = { viewModel.clearCart() },
                                            onShareOrder = { summaryText ->
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, summaryText)
                                                }
                                                context.startActivity(Intent.createChooser(intent, "Send Order to Kitchen"))
                                            }
                                        )
                                    }
                                }
                            }

                            MenuMode.QR_CODE -> {
                                item {
                                    QrStudioContent(
                                        restaurantName = restaurantName,
                                        onRestaurantNameChange = { restaurantName = it.take(40) },
                                        selectedTable = selectedTable,
                                        allTables = allTables,
                                        onSelectTable = { selectedTable = it },
                                        useCustomUrl = useCustomUrl,
                                        onToggleCustomUrl = { useCustomUrl = it },
                                        customMenuUrl = customMenuUrl,
                                        onCustomUrlChange = { customMenuUrl = it.take(300) },
                                        menuItems = allItems,
                                        onCopyText = { text ->
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            cm.setPrimaryClip(ClipData.newPlainText("Digital Menu", text))
                                        },
                                        onNotify = { msg ->
                                            // Reuse snackbar feedback cleanly
                                            showToastMessage(context, msg)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSheet) {
        AddMenuDishSheet(
            onDismiss = { showAddSheet = false },
            onSave = { name, cat, price, diet, desc, spice, best, tag ->
                viewModel.addDish(name, cat, price, diet, desc, spice, best, tag)
            }
        )
    }
}

private fun showToastMessage(context: Context, message: String) {
    android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
}

@Composable
private fun DietaryBadge(dietary: DietaryType) {
    val color = if (dietary.isVeg) MonsoonEmerald else TerracottaAlert
    Box(
        modifier = Modifier
            .size(16.dp)
            .border(1.5.dp, color, RoundedCornerShape(3.dp)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
private fun ManageDishCard(
    item: MenuItem,
    onToggleAvailable: () -> Unit,
    onToggleBestseller: () -> Unit,
    onDelete: () -> Unit
) {
    val dietary = DietaryType.fromRaw(item.dietary)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DietaryBadge(dietary)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${MenuCategory.fromRaw(item.category).label} • ${LeakDetector.formatInr(item.priceInr)} • ${SpiceLevel.fromRaw(item.spiceLevel).label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onToggleBestseller) {
                    Icon(
                        imageVector = if (item.isBestseller) Icons.Filled.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Toggle bestseller",
                        tint = if (item.isBestseller) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete dish", modifier = Modifier.size(18.dp))
                }
            }
            if (item.description.isNotBlank()) {
                Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (item.isAvailable) "Visible on QR Menu" else "Hidden (Sold Out)",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (item.isAvailable) MonsoonEmerald else MaterialTheme.colorScheme.error
                )
                Switch(checked = item.isAvailable, onCheckedChange = { onToggleAvailable() })
            }
        }
    }
}

@Composable
private fun CustomerMenuHeader(restaurantName: String, tableLabel: String, itemCount: Int) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = DeepSlateTeal,
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(restaurantName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                text = "Digital Menu • $tableLabel • $itemCount items available",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun CustomerDishCard(
    item: MenuItem,
    quantity: Int,
    onAdd: () -> Unit,
    onRemove: () -> Unit
) {
    val dietary = DietaryType.fromRaw(item.dietary)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DietaryBadge(dietary)
                    if (item.isBestseller) {
                        Text(
                            text = "BESTSELLER",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    if (item.waterTag.isNotBlank()) {
                        Text(
                            text = "• ${item.waterTag}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonsoonEmerald
                        )
                    }
                }
                Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(LeakDetector.formatInr(item.priceInr), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (quantity == 0) {
                OutlinedButton(
                    onClick = onAdd,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("ADD")
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
                    }
                    Text("$quantity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderSummaryCard(
    restaurantName: String,
    tableLabel: String,
    lines: List<Pair<MenuItem, Int>>,
    onClear: () -> Unit,
    onShareOrder: (String) -> Unit
) {
    val subtotal = lines.sumOf { (item, qty) -> item.priceInr * qty }
    val gst = (subtotal * 5) / 100
    val grandTotal = subtotal + gst
    val orderText = buildString {
        appendLine("New Table Order - $restaurantName ($tableLabel)")
        lines.forEach { (item, qty) ->
            appendLine("• $qty x ${item.name} = Rs.${item.priceInr * qty}")
        }
        appendLine("Subtotal: Rs.$subtotal")
        appendLine("GST (5%): Rs.$gst")
        appendLine("Total: Rs.$grandTotal")
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = DeepSlateTeal),
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ShoppingBag, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Table Order Estimate", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Text(
                text = "Subtotal: ${LeakDetector.formatInr(subtotal)}  •  GST 5%: ${LeakDetector.formatInr(gst)}",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f)
            )
            Text(
                text = "Grand Total: ${LeakDetector.formatInr(grandTotal)}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onShareOrder(orderText) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send to Kitchen")
                }
                OutlinedButton(
                    onClick = onClear,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Clear", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun QrStudioContent(
    restaurantName: String,
    onRestaurantNameChange: (String) -> Unit,
    selectedTable: String,
    allTables: List<String>,
    onSelectTable: (String) -> Unit,
    useCustomUrl: Boolean,
    onToggleCustomUrl: (Boolean) -> Unit,
    customMenuUrl: String,
    onCustomUrlChange: (String) -> Unit,
    menuItems: List<MenuItem>,
    onCopyText: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val menuText = remember(restaurantName, selectedTable, menuItems) {
        QrPosterGenerator.formatShareableMenuText(restaurantName, selectedTable, menuItems)
    }
    val qrPayload = if (useCustomUrl && customMenuUrl.isNotBlank()) customMenuUrl.trim() else menuText
    val qrBitmap = remember(qrPayload) {
        QrPosterGenerator.generateQrBitmap(qrPayload, sizePx = 640)
    }

    Column(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = restaurantName,
                    onValueChange = onRestaurantNameChange,
                    label = { Text("Hotel / Restaurant Name on Poster") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Select Table / Room", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allTables.forEach { t ->
                        FilterChip(selected = selectedTable == t, onClick = { onSelectTable(t) }, label = { Text(t) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !useCustomUrl,
                        onClick = { onToggleCustomUrl(false) },
                        label = { Text("Offline Smart Menu QR") }
                    )
                    FilterChip(
                        selected = useCustomUrl,
                        onClick = { onToggleCustomUrl(true) },
                        label = { Text("Custom Website / PDF Link") }
                    )
                }
                if (useCustomUrl) {
                    OutlinedTextField(
                        value = customMenuUrl,
                        onValueChange = onCustomUrlChange,
                        label = { Text("Your Menu URL (Website / Drive PDF / Zomato)") },
                        placeholder = { Text("https://...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Anyone scanning this QR sees your live dishes & ₹ prices instantly on their phone — no website or hosting required!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Printable table-tent poster preview
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = DeepSlateTeal),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(shape = RoundedCornerShape(20.dp), color = MonsoonEmerald) {
                    Text(
                        text = "SCAN FOR DIGITAL MENU",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
                Text(restaurantName.ifBlank { "Eco Restaurant" }, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                Text(
                    text = if (selectedTable == "All Tables") "ALL TABLES" else "TABLE $selectedTable",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    modifier = Modifier.size(230.dp)
                ) {
                    Box(modifier = Modifier.padding(14.dp), contentAlignment = Alignment.Center) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap.asImageBitmap(),
                                contentDescription = "Scannable QR code menu for $restaurantName",
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text("Unable to generate QR", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                Text(
                    text = if (useCustomUrl && customMenuUrl.isNotBlank()) "Opens your digital menu link" else "Paperless • Instant Phone Menu • JalRaksha",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        // Actions
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    val qr = qrBitmap ?: return@Button
                    val poster = QrPosterGenerator.renderTablePosterBitmap(
                        restaurantName = restaurantName,
                        tableLabel = selectedTable,
                        subtitle = if (useCustomUrl) "Point camera to open menu link" else "Point camera to read menu",
                        qrBitmap = qr
                    )
                    QrPosterGenerator.sharePosterPng(context, poster, restaurantName, selectedTable)
                        .onFailure { onNotify("Could not share poster image.") }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("share_qr_poster_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Print / Share QR")
            }
            OutlinedButton(
                onClick = {
                    onCopyText(qrPayload)
                    onNotify("Menu text copied!")
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp).testTag("copy_menu_text_button")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy")
            }
        }
    }
}
