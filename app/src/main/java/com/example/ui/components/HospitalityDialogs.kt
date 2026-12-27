package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistShift
import com.example.data.ExpenseCategory
import com.example.data.HotelDept
import com.example.data.LeakDetector
import com.example.data.LeakSeverity
import com.example.data.TicketType
import com.example.data.UnitType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddHotelUnitSheet(
    onDismiss: () -> Unit,
    onSave: (UnitType, String, String, Int, Int, String) -> Unit
) {
    var type by remember { mutableStateOf(UnitType.ROOM) }
    var code by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var waterText by remember { mutableStateOf("180") }
    var guestsText by remember { mutableStateOf("2") }
    var note by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Room, Table or Zone",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UnitType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { type = t },
                        label = { Text(t.label) }
                    )
                }
            }
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.take(16) },
                label = { Text("Short Code (e.g. R-105, T-04, Z-BAR)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("hotel_unit_code_input")
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                label = { Text("Name (e.g. Deluxe Room 105)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("hotel_unit_name_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = waterText,
                    onValueChange = { waterText = it.filter(Char::isDigit).take(5) },
                    label = { Text("Water (L/day)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = guestsText,
                    onValueChange = { guestsText = it.filter(Char::isDigit).take(3) },
                    label = { Text(if (type == UnitType.TABLE) "Covers" else "Guests/Load") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(140) },
                label = { Text("Fixture / Service Note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val safeCode = code.trim().ifBlank {
                        when (type) {
                            UnitType.ROOM -> "R-NEW"
                            UnitType.TABLE -> "T-NEW"
                            UnitType.ZONE -> "Z-NEW"
                        }
                    }
                    onSave(
                        type,
                        safeCode,
                        name.trim().ifBlank { "${type.label} $safeCode" },
                        (waterText.toIntOrNull() ?: 0).coerceIn(0, 50_000),
                        (guestsText.toIntOrNull() ?: 0).coerceIn(0, 500),
                        note.trim()
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_hotel_unit_button")
            ) {
                Text("Save Unit")
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddChecklistSheet(
    onDismiss: () -> Unit,
    onSave: (HotelDept, String, ChecklistShift, String) -> Unit
) {
    var dept by remember { mutableStateOf(HotelDept.KITCHEN) }
    var shift by remember { mutableStateOf(ChecklistShift.MORNING) }
    var title by remember { mutableStateOf("") }
    var assignee by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Daily SOP Task",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text("Department", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HotelDept.entries.forEach { d ->
                    FilterChip(selected = dept == d, onClick = { dept = d }, label = { Text(d.label) })
                }
            }
            Text("Shift", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChecklistShift.entries.forEach { s ->
                    FilterChip(selected = shift == s, onClick = { shift = s }, label = { Text(s.label) })
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(100) },
                label = { Text("Task (e.g. Check RO TDS & grease trap)") },
                modifier = Modifier.fillMaxWidth().testTag("hotel_sop_title_input")
            )
            OutlinedTextField(
                value = assignee,
                onValueChange = { assignee = it.take(40) },
                label = { Text("Assigned Staff / Role") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    if (title.trim().isNotEmpty()) {
                        onSave(dept, title.trim(), shift, assignee.trim().ifBlank { "Duty Staff" })
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_hotel_sop_button")
            ) {
                Text("Add to Checklist")
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExpenseSheet(
    onDismiss: () -> Unit,
    onSave: (ExpenseCategory, String, Int, Int, String, Boolean) -> Unit
) {
    var category by remember { mutableStateOf(ExpenseCategory.WATER_TANKER) }
    var vendor by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var gstPct by remember { mutableIntStateOf(5) }
    var qtyNote by remember { mutableStateOf("") }
    var isPaid by remember { mutableStateOf(false) }

    val baseAmt = amountText.toIntOrNull() ?: 0
    val totalWithGst = baseAmt + ((baseAmt * gstPct) / 100)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Record Bill / Tanker Delivery",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpenseCategory.entries.forEach { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                }
            }
            OutlinedTextField(
                value = vendor,
                onValueChange = { vendor = it.take(80) },
                label = { Text("Vendor / Supplier Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("hotel_bill_vendor_input")
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit).take(7) },
                label = { Text("Base Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("hotel_bill_amount_input")
            )
            Text("GST Rate", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 5, 12, 18).forEach { rate ->
                    FilterChip(selected = gstPct == rate, onClick = { gstPct = rate }, label = { Text("$rate%") })
                }
            }
            if (baseAmt > 0) {
                Text(
                    text = "Total Payable with $gstPct% GST: ${LeakDetector.formatInr(totalWithGst)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            OutlinedTextField(
                value = qtyNote,
                onValueChange = { qtyNote = it.take(100) },
                label = { Text("Quantity / Ref (e.g. 10,000 L Tanker, 2 Cylinders)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Already Paid", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = isPaid, onCheckedChange = { isPaid = it })
            }
            Button(
                onClick = {
                    if (baseAmt > 0) {
                        onSave(category, vendor.trim().ifBlank { category.label }, baseAmt, gstPct, qtyNote.trim(), isPaid)
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_hotel_bill_button")
            ) {
                Text("Save Bill")
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddTicketSheet(
    onDismiss: () -> Unit,
    onSave: (TicketType, HotelDept, String, String, String, LeakSeverity, Int?) -> Unit
) {
    var ticketType by remember { mutableStateOf(TicketType.PLUMBING) }
    var dept by remember { mutableStateOf(HotelDept.WATER_UTILITY) }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(LeakSeverity.MEDIUM) }
    var rating by remember { mutableIntStateOf(4) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Log Issue or Guest Review",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TicketType.entries.forEach { t ->
                    FilterChip(
                        selected = ticketType == t,
                        onClick = { ticketType = t },
                        label = { Text(t.label) }
                    )
                }
            }
            if (ticketType == TicketType.GUEST_FEEDBACK) {
                Text("Guest Eco & Service Rating", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { star ->
                        IconButton(onClick = { rating = star }) {
                            Icon(
                                imageVector = if (star <= rating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$star stars",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            } else {
                Text("Severity", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LeakSeverity.entries.forEach { s ->
                        FilterChip(selected = severity == s, onClick = { severity = s }, label = { Text(s.label) })
                    }
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HotelDept.entries.forEach { d ->
                    FilterChip(selected = dept == d, onClick = { dept = d }, label = { Text(d.label) })
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(90) },
                label = { Text(if (ticketType == TicketType.GUEST_FEEDBACK) "Short Summary" else "Issue Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("hotel_ticket_title_input")
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it.take(60) },
                label = { Text("Room / Table / Area") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = desc,
                onValueChange = { desc = it.take(300) },
                label = { Text("Details / Guest Feedback") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val safeTitle = title.trim().ifBlank { ticketType.label }
                    onSave(
                        ticketType,
                        dept,
                        safeTitle,
                        desc.trim(),
                        location.trim().ifBlank { dept.label },
                        severity,
                        if (ticketType == TicketType.GUEST_FEEDBACK) rating else null
                    )
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_hotel_ticket_button")
            ) {
                Text(if (ticketType == TicketType.GUEST_FEEDBACK) "Save Review" else "Create Ticket")
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
