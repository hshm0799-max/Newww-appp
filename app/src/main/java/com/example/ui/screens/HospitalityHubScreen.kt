package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ChecklistShift
import com.example.data.ExpenseCategory
import com.example.data.HotelDept
import com.example.data.HotelUnit
import com.example.data.IndiaWaterCatalog
import com.example.data.LeakDetector
import com.example.data.RewardsCalculator
import com.example.data.TicketStatus
import com.example.data.TicketType
import com.example.data.UnitStatus
import com.example.data.UnitType
import com.example.ui.HospitalitySnapshot
import com.example.ui.HospitalityViewModel
import com.example.ui.UiState
import com.example.ui.components.AddChecklistSheet
import com.example.ui.components.AddExpenseSheet
import com.example.ui.components.AddHotelUnitSheet
import com.example.ui.components.AddTicketSheet
import com.example.ui.components.BannerArtwork
import com.example.ui.theme.DeepSlateTeal
import java.util.Locale

private enum class HotelSection(val label: String, val icon: ImageVector) {
    UNITS("Rooms & Tables", Icons.Filled.Hotel),
    CHECKLIST("FSSAI & SOP", Icons.Filled.Checklist),
    BILLS("Bills & Tankers", Icons.Filled.ReceiptLong),
    TICKETS("Issues & Reviews", Icons.Filled.SupportAgent),
    AI_SOLVER("AI Fix", Icons.Filled.AutoAwesome)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HospitalityHubScreen(
    viewModel: HospitalityViewModel,
    city: String,
    rewardPoints: Int,
    onBack: () -> Unit,
    onOpenTutorial: () -> Unit,
    onOpenDigitalMenu: () -> Unit,
    onOpenBookWithPoints: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeSection by remember { mutableStateOf(HotelSection.UNITS) }
    var unitFilter by remember { mutableStateOf<UnitType?>(null) }
    var shiftFilter by remember { mutableStateOf<ChecklistShift?>(null) }
    var showAddUnit by remember { mutableStateOf(false) }
    var showAddTask by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    var showAddTicket by remember { mutableStateOf(false) }
    var aiProblemText by remember { mutableStateOf("") }
    var aiLanguage by remember { mutableStateOf("Hinglish") }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Hotel & Restaurant Suite",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Rooms, Tables, FSSAI, Bills, Issues & AI Solver",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("hotel_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenDigitalMenu, modifier = Modifier.testTag("hotel_qr_menu_icon_button")) {
                        Icon(
                            Icons.Filled.QrCode2,
                            contentDescription = "Open Digital Menu and QR Code",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onOpenTutorial, modifier = Modifier.testTag("hotel_tutorial_button")) {
                        Icon(
                            Icons.Filled.PlayCircleOutline,
                            contentDescription = "Watch app tutorial",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (activeSection != HotelSection.AI_SOLVER) {
                val (label, action) = when (activeSection) {
                    HotelSection.UNITS -> "Add Unit" to { showAddUnit = true }
                    HotelSection.CHECKLIST -> "Add SOP" to { showAddTask = true }
                    HotelSection.BILLS -> "Add Bill" to { showAddExpense = true }
                    HotelSection.TICKETS -> "Log Issue" to { showAddTicket = true }
                    HotelSection.AI_SOLVER -> "" to {}
                }
                ExtendedFloatingActionButton(
                    onClick = action,
                    icon = { Icon(Icons.Filled.Add, contentDescription = label) },
                    text = { Text(label) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("hotel_fab_add")
                )
            }
        }
    ) { innerPadding ->
        when (val s = state) {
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
                val snap = s.data
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Hero summary banner
                    item {
                        HotelHeroBanner(snapshot = snap)
                    }

                    // Digital Menu & QR Code Studio shortcut card
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(onClick = onOpenDigitalMenu)
                                .testTag("hotel_open_qr_menu_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.QrCode2,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Digital Menu & QR Code Studio",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Build menu • Customer cart & GST • Printable table QR",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    // Book with Reel Reward Points shortcut card
                    item {
                        val discInr = RewardsCalculator.pointsToRupees(rewardPoints)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable(onClick = onOpenBookWithPoints)
                                .testTag("hotel_book_with_points_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.CardGiftcard,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Book Room / Table with Reel Points",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Apply up to 50% off subtotal • Earn more points by making Reels",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.86f)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = if (rewardPoints > 0) "${LeakDetector.formatInr(discInr)} off" else "0 pts",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Section selector chips
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HotelSection.entries.forEach { sec ->
                                FilterChip(
                                    selected = activeSection == sec,
                                    onClick = { activeSection = sec },
                                    leadingIcon = {
                                        Icon(sec.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(sec.label) },
                                    modifier = Modifier.testTag("hotel_tab_${sec.name.lowercase()}")
                                )
                            }
                        }
                    }

                    when (activeSection) {
                        HotelSection.UNITS -> {
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 720.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(selected = unitFilter == null, onClick = { unitFilter = null }, label = { Text("All (${snap.units.size})") })
                                    FilterChip(selected = unitFilter == UnitType.ROOM, onClick = { unitFilter = UnitType.ROOM }, label = { Text("Rooms (${snap.rooms.size})") })
                                    FilterChip(selected = unitFilter == UnitType.TABLE, onClick = { unitFilter = UnitType.TABLE }, label = { Text("Tables (${snap.tables.size})") })
                                    FilterChip(selected = unitFilter == UnitType.ZONE, onClick = { unitFilter = UnitType.ZONE }, label = { Text("Kitchen & Zones (${snap.zones.size})") })
                                }
                            }

                            val filteredUnits = if (unitFilter == null) snap.units else snap.units.filter { UnitType.fromRaw(it.unitType) == unitFilter }
                            if (snap.units.isEmpty()) {
                                item {
                                    EmptySetupCard(
                                        title = "Start Your Hotel / Restaurant Setup",
                                        subtitle = "Load 9 ready-made rooms, dining tables, kitchen, laundry & rooftop tank zones in one tap — or add your own.",
                                        buttonText = "Load Starter Setup",
                                        busy = isBusy,
                                        onPrimary = { viewModel.loadStarterUnits() },
                                        onSecondary = { showAddUnit = true },
                                        secondaryText = "Add Manually"
                                    )
                                }
                            } else {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        MiniKpiBox("Occupied Rooms", "${snap.occupiedRooms}/${snap.rooms.size}", Modifier.weight(1f))
                                        MiniKpiBox("Active Tables", "${snap.occupiedTables}/${snap.tables.size}", Modifier.weight(1f))
                                        MiniKpiBox("Zone Water", LeakDetector.formatLiters(snap.totalZoneWaterLiters), Modifier.weight(1f))
                                    }
                                }
                                items(filteredUnits, key = { it.id }) { unit ->
                                    HotelUnitCard(
                                        unit = unit,
                                        onCycleStatus = { viewModel.cycleUnitStatus(unit) },
                                        onDelete = { viewModel.deleteUnit(unit.id) }
                                    )
                                }
                            }
                        }

                        HotelSection.CHECKLIST -> {
                            item {
                                Card(
                                    shape = RoundedCornerShape(18.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                    modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("Daily FSSAI & Water SOP Progress", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text("${snap.completedTasksCount}/${snap.checklists.size} (${snap.checklistCompletionPct}%)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                                        }
                                        LinearProgressIndicator(
                                            progress = { snap.checklistCompletionPct / 100f },
                                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                                        )
                                    }
                                }
                            }
                            if (snap.checklists.isEmpty()) {
                                item {
                                    EmptySetupCard(
                                        title = "Load Daily Hotel & FSSAI SOP Pack",
                                        subtitle = "Includes grease trap check, RO TDS log, cold-room temperature, tank float valve, linen water reuse & gas safety.",
                                        buttonText = "Load 10 SOP Tasks",
                                        busy = isBusy,
                                        onPrimary = { viewModel.loadStarterChecklists() },
                                        onSecondary = { showAddTask = true },
                                        secondaryText = "Create Custom"
                                    )
                                }
                            } else {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilterChip(selected = shiftFilter == null, onClick = { shiftFilter = null }, label = { Text("All Shifts") })
                                        ChecklistShift.entries.forEach { sh ->
                                            FilterChip(selected = shiftFilter == sh, onClick = { shiftFilter = sh }, label = { Text(sh.label) })
                                        }
                                    }
                                }
                                val filteredTasks = if (shiftFilter == null) snap.checklists else snap.checklists.filter { ChecklistShift.fromRaw(it.shift) == shiftFilter }
                                items(filteredTasks, key = { it.id }) { task ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = if (task.isDone) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                        tonalElevation = 1.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(max = 720.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { viewModel.toggleChecklist(task) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (task.isDone) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                                                contentDescription = if (task.isDone) "Completed" else "Pending",
                                                tint = if (task.isDone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = task.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None
                                                )
                                                Text(
                                                    text = "${ChecklistShift.fromRaw(task.shift).label} • ${HotelDept.fromRaw(task.dept).label} • ${task.assignee}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(onClick = { viewModel.deleteChecklist(task.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete task", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HotelSection.BILLS -> {
                            item {
                                val tankersEq = snap.tankerExpensesInr / 1200f
                                Row(
                                    modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MiniKpiBox("Total w/ GST", LeakDetector.formatInr(snap.totalExpensesWithGstInr), Modifier.weight(1f))
                                    MiniKpiBox("Pending Due", LeakDetector.formatInr(snap.pendingExpensesInr), Modifier.weight(1f))
                                    MiniKpiBox("Tankers Est.", String.format(Locale.US, "%.1f", tankersEq), Modifier.weight(1f))
                                }
                            }
                            if (snap.expenses.isEmpty()) {
                                item {
                                    EmptySetupCard(
                                        title = "Track Tanker, LPG & Vendor Bills",
                                        subtitle = "Record water tanker deliveries, electricity, LPG cylinders, groceries, and laundry bills with automatic GST totals.",
                                        buttonText = "Record First Bill",
                                        busy = false,
                                        onPrimary = { showAddExpense = true }
                                    )
                                }
                            } else {
                                items(snap.expenses, key = { it.id }) { exp ->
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
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(exp.vendor, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    text = "${ExpenseCategory.fromRaw(exp.category).label}${if (exp.quantityNote.isNotBlank()) " • ${exp.quantityNote}" else ""}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = "${LeakDetector.formatInr(exp.totalWithGstInr)} (incl. ${exp.gstPct}% GST)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (exp.isPaid) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { viewModel.toggleExpensePaid(exp) }
                                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                            ) {
                                                Text(
                                                    text = if (exp.isPaid) "Paid" else "Pending",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (exp.isPaid) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                            IconButton(onClick = { viewModel.deleteExpense(exp.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete bill", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HotelSection.TICKETS -> {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MiniKpiBox("Open Issues", "${snap.openTickets.size}", Modifier.weight(1f))
                                    MiniKpiBox("Resolved", "${snap.resolvedTickets.size}", Modifier.weight(1f))
                                    MiniKpiBox(
                                        "Guest Rating",
                                        if (snap.ratedTickets.isEmpty()) "--" else String.format(Locale.US, "%.1f ★", snap.avgGuestRating),
                                        Modifier.weight(1f)
                                    )
                                }
                            }
                            if (snap.tickets.isEmpty()) {
                                item {
                                    EmptySetupCard(
                                        title = "Service Tickets & Guest Feedback",
                                        subtitle = "Track plumbing leaks, kitchen repairs, AC/geyser issues, service delays, and 1–5 star guest eco-ratings in one place.",
                                        buttonText = "Log Issue or Review",
                                        busy = false,
                                        onPrimary = { showAddTicket = true }
                                    )
                                }
                            } else {
                                items(snap.tickets, key = { it.id }) { ticket ->
                                    val tStatus = TicketStatus.fromRaw(ticket.status)
                                    val isReview = TicketType.fromRaw(ticket.ticketType) == TicketType.GUEST_FEEDBACK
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
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(ticket.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                                                    if (isReview && ticket.rating != null) {
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(14.dp))
                                                        Text("${ticket.rating}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                                Text(
                                                    text = "${TicketType.fromRaw(ticket.ticketType).label} • ${ticket.location}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (ticket.description.isNotBlank()) {
                                                    Text(ticket.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = when (tStatus) {
                                                    TicketStatus.OPEN -> MaterialTheme.colorScheme.errorContainer
                                                    TicketStatus.IN_PROGRESS -> MaterialTheme.colorScheme.tertiaryContainer
                                                    TicketStatus.RESOLVED -> MaterialTheme.colorScheme.secondaryContainer
                                                },
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { viewModel.cycleTicketStatus(ticket) }
                                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                                            ) {
                                                Text(tStatus.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                            }
                                            IconButton(onClick = { viewModel.deleteTicket(ticket.id) }) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ticket", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HotelSection.AI_SOLVER -> {
                            hospitalityAiSection(
                                problemText = aiProblemText,
                                onProblemTextChange = { aiProblemText = it },
                                selectedLanguage = aiLanguage,
                                onLanguageChange = { aiLanguage = it },
                                aiState = aiState,
                                savedPlans = snap.aiPlans,
                                onSolveClick = {
                                    viewModel.solveProblemWithAi(aiProblemText, aiLanguage, snap, city)
                                },
                                onOpenSavedPlan = { viewModel.showSavedPlan(it) },
                                onDeleteSavedPlan = { viewModel.deleteSavedPlan(it) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddUnit) {
        AddHotelUnitSheet(
            onDismiss = { showAddUnit = false },
            onSave = { t, code, name, water, guests, note ->
                viewModel.addUnit(t, code, name, water, guests, note)
            }
        )
    }
    if (showAddTask) {
        AddChecklistSheet(
            onDismiss = { showAddTask = false },
            onSave = { d, title, sh, assignee -> viewModel.addChecklistItem(d, title, sh, assignee) }
        )
    }
    if (showAddExpense) {
        AddExpenseSheet(
            onDismiss = { showAddExpense = false },
            onSave = { c, v, amt, gst, qty, paid -> viewModel.addExpense(c, v, amt, gst, qty, paid) }
        )
    }
    if (showAddTicket) {
        AddTicketSheet(
            onDismiss = { showAddTicket = false },
            onSave = { t, d, title, desc, loc, sev, rating -> viewModel.addTicket(t, d, title, desc, loc, sev, rating) }
        )
    }
}

@Composable
private fun HotelHeroBanner(snapshot: HospitalitySnapshot) {
    Card(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .aspectRatio(16f / 7.5f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            BannerArtwork(
                resId = R.drawable.img_hotel_hub_banner_1798378936570,
                contentDescription = "Hotel & Restaurant Eco Operations",
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(DeepSlateTeal.copy(alpha = 0.92f), DeepSlateTeal.copy(alpha = 0.4f))
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Green Hospitality Hub",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "${snapshot.rooms.size} Rooms • ${snapshot.tables.size} Tables • ${snapshot.openTickets.size} Open Issues",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    Text(
                        text = "Covers: ${snapshot.totalCoversGuests} • Water: ${LeakDetector.formatLiters(snapshot.totalZoneWaterLiters)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondary
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${snapshot.greenHospitalityScore}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Eco Score",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HotelUnitCard(
    unit: HotelUnit,
    onCycleStatus: () -> Unit,
    onDelete: () -> Unit
) {
    val uType = UnitType.fromRaw(unit.unitType)
    val uStatus = UnitStatus.fromRaw(unit.status)
    val icon = when (uType) {
        UnitType.ROOM -> Icons.Filled.Hotel
        UnitType.TABLE -> Icons.Filled.Restaurant
        UnitType.ZONE -> Icons.Filled.Kitchen
    }
    val statusContainer = when (uStatus) {
        UnitStatus.READY -> MaterialTheme.colorScheme.secondaryContainer
        UnitStatus.OCCUPIED -> MaterialTheme.colorScheme.primaryContainer
        UnitStatus.CLEANING -> MaterialTheme.colorScheme.tertiaryContainer
        UnitStatus.MAINTENANCE -> MaterialTheme.colorScheme.errorContainer
    }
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
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("${unit.code} • ${unit.name}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${unit.waterLitersToday} L • ${unit.coversOrGuests} ${if (uType == UnitType.TABLE) "covers" else "guests/load"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (unit.note.isNotBlank()) {
                    Text(unit.note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = statusContainer,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCycleStatus)
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                Text(uStatus.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove unit", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptySetupCard(
    title: String,
    subtitle: String,
    buttonText: String,
    busy: Boolean,
    onPrimary: () -> Unit,
    onSecondary: (() -> Unit)? = null,
    secondaryText: String = ""
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onPrimary,
                    enabled = !busy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(if (busy) "Loading..." else buttonText)
                }
                if (onSecondary != null) {
                    OutlinedButton(
                        onClick = onSecondary,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text(secondaryText)
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniKpiBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
