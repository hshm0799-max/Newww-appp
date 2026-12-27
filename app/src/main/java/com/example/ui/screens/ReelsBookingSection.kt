package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.BookingRecord
import com.example.data.BookingStatus
import com.example.data.BookingType
import com.example.data.LeakDetector
import com.example.data.PointTransaction
import com.example.data.RewardTxType
import com.example.data.RewardsCalculator
import com.example.ui.theme.DeepSlateTeal
import com.example.ui.theme.MonsoonEmerald
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

fun LazyListScope.bookingSection(
    availablePoints: Int,
    defaultGuestName: String,
    bookings: List<BookingRecord>,
    isBusy: Boolean,
    onConfirmBooking: (
        type: BookingType,
        itemName: String,
        guestName: String,
        dateKey: String,
        timeSlot: String,
        guestsOrNights: Int,
        baseAmountInr: Int,
        applyPointsDiscount: Boolean
    ) -> Unit,
    onCancelBooking: (BookingRecord) -> Unit
) {
    item {
        BookingCheckoutCard(
            availablePoints = availablePoints,
            defaultGuestName = defaultGuestName,
            isBusy = isBusy,
            onConfirmBooking = onConfirmBooking
        )
    }

    if (bookings.isNotEmpty()) {
        item {
            Text(
                text = "My Bookings (${bookings.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
            )
        }
        items(bookings, key = { it.id }) { booking ->
            BookingHistoryCard(
                booking = booking,
                onCancel = { onCancelBooking(booking) }
            )
        }
    }
}

@Composable
private fun BookingCheckoutCard(
    availablePoints: Int,
    defaultGuestName: String,
    isBusy: Boolean,
    onConfirmBooking: (
        type: BookingType,
        itemName: String,
        guestName: String,
        dateKey: String,
        timeSlot: String,
        guestsOrNights: Int,
        baseAmountInr: Int,
        applyPointsDiscount: Boolean
    ) -> Unit
) {
    var selectedType by remember { mutableStateOf(BookingType.HOTEL_ROOM) }
    val options = remember(selectedType) {
        RewardsCalculator.bookingCatalog.filter { it.bookingType == selectedType }
    }
    var selectedOptionIndex by remember(selectedType) { mutableIntStateOf(0) }
    val selectedOption = options.getOrElse(selectedOptionIndex) { options.first() }
    val slots = remember(selectedType) {
        if (selectedType == BookingType.HOTEL_ROOM) RewardsCalculator.hotelTimeSlots else RewardsCalculator.diningTimeSlots
    }
    var selectedSlot by remember(selectedType) { mutableStateOf(slots.first()) }
    var guestName by remember(defaultGuestName) { mutableStateOf(defaultGuestName.ifBlank { "Guest" }) }
    var count by remember(selectedType) { mutableIntStateOf(1) }
    var applyDiscount by remember { mutableStateOf(availablePoints >= 2) }

    val dateOptions = remember {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        (0..2).map { add ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, add)
            val label = when (add) {
                0 -> "Today"
                1 -> "Tomorrow"
                else -> SimpleDateFormat("dd MMM", Locale.US).format(cal.time)
            }
            label to fmt.format(cal.time)
        }
    }
    var selectedDateIndex by remember { mutableIntStateOf(0) }

    val baseTotal = selectedOption.unitPriceInr * count
    val breakdown = RewardsCalculator.calculateBookingBreakdown(
        bookingType = selectedType,
        baseAmountInr = baseTotal,
        availablePoints = availablePoints,
        applyPointsDiscount = applyDiscount && availablePoints >= 2
    )

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Book Hotel or Restaurant Table",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedType == BookingType.HOTEL_ROOM,
                    onClick = { selectedType = BookingType.HOTEL_ROOM },
                    leadingIcon = { Icon(Icons.Filled.Hotel, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Hotel Room") },
                    modifier = Modifier.testTag("booking_type_hotel")
                )
                FilterChip(
                    selected = selectedType == BookingType.RESTAURANT_TABLE,
                    onClick = { selectedType = BookingType.RESTAURANT_TABLE },
                    leadingIcon = { Icon(Icons.Filled.Restaurant, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Restaurant Table") },
                    modifier = Modifier.testTag("booking_type_table")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEachIndexed { idx, opt ->
                    val chosen = idx == selectedOptionIndex
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedOptionIndex = idx }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(opt.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text(opt.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = LeakDetector.formatInr(opt.unitPriceInr),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = guestName,
                onValueChange = { guestName = it.take(60) },
                label = { Text("Guest Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                dateOptions.forEachIndexed { idx, (label, _) ->
                    FilterChip(
                        selected = selectedDateIndex == idx,
                        onClick = { selectedDateIndex = idx },
                        label = { Text(label) }
                    )
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                slots.forEach { slot ->
                    FilterChip(selected = selectedSlot == slot, onClick = { selectedSlot = slot }, label = { Text(slot) })
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedType == BookingType.HOTEL_ROOM) "Number of Nights" else "Number of Guests / Tables",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (count > 1) count -= 1 }) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease")
                    }
                    Text("$count", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { if (count < 10) count += 1 }) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase")
                    }
                }
            }

            // Reward Points discount toggle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.CardGiftcard, contentDescription = null, tint = MonsoonEmerald)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Use Reel Reward Points",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (availablePoints >= 2)
                                "Available: $availablePoints pts • Max off ${LeakDetector.formatInr(breakdown.maxUsablePoints / 2)} (10 pts = ₹5)"
                            else
                                "Create a Reel to earn points & unlock instant discounts!",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Switch(
                        checked = applyDiscount && availablePoints >= 2,
                        enabled = availablePoints >= 2,
                        onCheckedChange = { applyDiscount = it },
                        modifier = Modifier.testTag("booking_apply_points_switch")
                    )
                }
            }

            // Live checkout breakdown
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = DeepSlateTeal,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BillLine("Base Price", LeakDetector.formatInr(breakdown.baseAmountInr), Color.White)
                    if (breakdown.discountInr > 0) {
                        BillLine(
                            "Reel Points Discount (-${breakdown.pointsUsed} pts)",
                            "-${LeakDetector.formatInr(breakdown.discountInr)}",
                            Color(0xFF7BE8B8)
                        )
                    }
                    BillLine(
                        "GST (${selectedType.gstPct}%)",
                        LeakDetector.formatInr(breakdown.gstInr),
                        Color.White.copy(alpha = 0.85f)
                    )
                    HorizontalDivider(color = Color.White.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Final Payable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
                        Text(LeakDetector.formatInr(breakdown.finalAmountInr), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }

            Button(
                onClick = {
                    onConfirmBooking(
                        selectedType,
                        selectedOption.title,
                        guestName.trim().ifBlank { "Guest" },
                        dateOptions[selectedDateIndex].second,
                        selectedSlot,
                        count,
                        baseTotal,
                        applyDiscount && availablePoints >= 2
                    )
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_booking_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isBusy) "Booking..."
                    else if (breakdown.discountInr > 0) "Confirm Booking • Save ₹${breakdown.discountInr}"
                    else "Confirm Booking"
                )
            }
        }
    }
}

@Composable
private fun BillLine(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = color)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = color)
    }
}

@Composable
private fun BookingHistoryCard(
    booking: BookingRecord,
    onCancel: () -> Unit
) {
    val isCancelled = BookingStatus.fromRaw(booking.status) == BookingStatus.CANCELLED
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = booking.itemName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (isCancelled) TextDecoration.LineThrough else TextDecoration.None
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isCancelled) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "${booking.bookingCode} • ${BookingStatus.fromRaw(booking.status).label}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Text(
                text = "${booking.dateKey} • ${booking.timeSlot} • ${booking.guestName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(
                        text = "Paid: ${LeakDetector.formatInr(booking.finalAmountInr)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    if (booking.discountInr > 0) {
                        Text(
                            text = "Saved ${LeakDetector.formatInr(booking.discountInr)} (${booking.pointsUsed} pts used)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MonsoonEmerald
                        )
                    }
                }
                if (!isCancelled) {
                    OutlinedButton(onClick = onCancel, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

fun LazyListScope.walletLedgerSection(transactions: List<PointTransaction>) {
    if (transactions.isEmpty()) {
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No Points History Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Record or upload your first Reel to earn up to 100 points (₹50 discount value) for hotel & restaurant bookings!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        items(transactions, key = { it.id }) { tx ->
            val type = RewardTxType.fromRaw(tx.txType)
            val isCredit = type != RewardTxType.REDEEM_BOOKING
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
                        Text(tx.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("${type.label} • ${tx.dayKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${if (isCredit) "+" else "-"}${tx.points} pts",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isCredit) MonsoonEmerald else MaterialTheme.colorScheme.error
                        )
                        Text("₹${tx.rupeeValue} value", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
