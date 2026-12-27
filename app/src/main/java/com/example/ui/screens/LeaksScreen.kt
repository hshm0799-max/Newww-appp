package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Plumbing
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AlertStatus
import com.example.data.DetectedLeakCandidate
import com.example.data.IndiaWaterCatalog
import com.example.data.LeakAlert
import com.example.data.LeakDetector
import com.example.data.LeakSeverity
import com.example.ui.HouseholdSnapshot
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LeaksScreen(
    snapshot: HouseholdSnapshot,
    onCreateAlert: (DetectedLeakCandidate) -> Unit,
    onResolveAlert: (LeakAlert, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var nightReadingText by remember { mutableStateOf("") }
    var morningReadingText by remember { mutableStateOf("") }
    var hoursText by remember { mutableStateOf("6") }
    var selectedLocation by remember { mutableStateOf(IndiaWaterCatalog.fixtureLocations.first()) }
    var lastCheckMessage by remember { mutableStateOf<String?>(null) }

    var dripsSlider by remember { mutableFloatStateOf(20f) }
    val dripCalc = remember(dripsSlider) {
        LeakDetector.calculateDripLoss(dripsSlider.roundToInt())
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Text(
                    text = "Leak Detection & Alerts",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Spot hidden cistern leaks, dripping taps, and overnight pipe loss before your next bill or tanker order.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Summary status hero
        item {
            val hasOpen = snapshot.openAlerts.isNotEmpty()
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (hasOpen) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (hasOpen) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (hasOpen) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                                contentDescription = "Leak summary status",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column {
                        Text(
                            text = if (hasOpen) "${snapshot.openAlerts.size} Active Leak${if (snapshot.openAlerts.size > 1) "s" else ""} Flagged" else "No Active Leaks",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (hasOpen) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (hasOpen) {
                                "Losing ~${snapshot.openLossLph} L/hr • Est. ${LeakDetector.formatInr(snapshot.openLossMonthlyInr)}/month at risk"
                            } else {
                                "Run the overnight meter check below to verify zero silent flow."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = (if (hasOpen) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer)
                                .copy(alpha = 0.88f)
                        )
                    }
                }
            }
        }

        // Overnight static meter check tool
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Nightlight,
                            contentDescription = "Overnight meter check",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Overnight Meter Check",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "Enter meter/tank readings (in liters) before sleep and upon waking. Any drop above 4 L/hr flags a hidden leak.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = nightReadingText,
                            onValueChange = { nightReadingText = it.filter(Char::isDigit).take(7) },
                            label = { Text("Night (L)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("night_meter_input")
                        )
                        OutlinedTextField(
                            value = morningReadingText,
                            onValueChange = { morningReadingText = it.filter(Char::isDigit).take(7) },
                            label = { Text("Morning (L)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("morning_meter_input")
                        )
                        OutlinedTextField(
                            value = hoursText,
                            onValueChange = { hoursText = it.filter { c -> c.isDigit() || c == '.' }.take(4) },
                            label = { Text("Hours") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .width(78.dp)
                                .testTag("meter_hours_input")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IndiaWaterCatalog.fixtureLocations.forEach { loc ->
                            FilterChip(
                                selected = selectedLocation == loc,
                                onClick = { selectedLocation = loc },
                                label = { Text(loc) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val night = nightReadingText.toIntOrNull()
                            val morning = morningReadingText.toIntOrNull()
                            val hrs = hoursText.toDoubleOrNull() ?: 6.0
                            if (night == null || morning == null || morning < night) {
                                lastCheckMessage = "Enter valid readings where morning ≥ night."
                            } else {
                                val res = LeakDetector.analyzeOvernightMeter(night, morning, hrs, selectedLocation)
                                if (res.isLeakDetected && res.candidate != null) {
                                    onCreateAlert(res.candidate)
                                    lastCheckMessage = "Leak flagged! ${res.diffLiters} L lost (${String.format(Locale.US, "%.1f", res.lossLitersPerHour)} L/hr)."
                                    nightReadingText = ""
                                    morningReadingText = ""
                                } else {
                                    lastCheckMessage = "All clear! Only ${res.diffLiters} L variance over ${String.format(Locale.US, "%.1f", res.durationHours)}h."
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("run_meter_check_button")
                    ) {
                        Text("Analyze Overnight Flow")
                    }

                    if (lastCheckMessage != null) {
                        Text(
                            text = lastCheckMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Drip Rate Waste Calculator
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Plumbing,
                            contentDescription = "Drip calculator",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Tap Drip Loss Calculator",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${dripCalc.dripsPerMinute} drips / minute",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.1f", dripCalc.litersPerDay)} L/day",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Slider(
                        value = dripsSlider,
                        onValueChange = { dripsSlider = it },
                        valueRange = 0f..150f,
                        modifier = Modifier.testTag("drip_rate_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Monthly Waste: ${dripCalc.litersPerMonth} L",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Est. ${LeakDetector.formatInr(dripCalc.estimatedMonthlyCostInr)}/mo",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val lph = dripCalc.litersPerHour.roundToInt().coerceAtLeast(1)
                            onCreateAlert(
                                DetectedLeakCandidate(
                                    title = "Dripping tap (${dripCalc.dripsPerMinute} drops/min)",
                                    location = selectedLocation,
                                    severity = dripCalc.severity,
                                    estimatedLossLph = lph,
                                    detectionReason = "Wasting ~${dripCalc.litersPerMonth} L/month (${LeakDetector.formatInr(dripCalc.estimatedMonthlyCostInr)}/mo)."
                                )
                            )
                        },
                        enabled = dripCalc.dripsPerMinute >= 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_drip_alert_button")
                    ) {
                        Text("Log Dripping Fixture as Alert")
                    }
                }
            }
        }

        // Active Alerts section
        item {
            Text(
                text = "Active Alerts (${snapshot.openAlerts.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            )
        }

        if (snapshot.openAlerts.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WaterDrop,
                            contentDescription = "All clear",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "No open leaks right now. High flow entries or overnight drops will appear here automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(snapshot.openAlerts, key = { it.id.ifBlank { it.title + it.hashCode() } }) { alert ->
                LeakAlertCard(
                    alert = alert,
                    onMarkFixed = { onResolveAlert(alert, true) },
                    onDismiss = { onResolveAlert(alert, false) },
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }
        }

        if (snapshot.resolvedAlerts.isNotEmpty()) {
            item {
                Text(
                    text = "History (${snapshot.resolvedAlerts.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                )
            }
            items(snapshot.resolvedAlerts.take(10), key = { it.id.ifBlank { "hist-${it.hashCode()}" } }) { alert ->
                LeakAlertCard(
                    alert = alert,
                    onMarkFixed = null,
                    onDismiss = null,
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }
        }
    }
}

@Composable
private fun LeakAlertCard(
    alert: LeakAlert,
    onMarkFixed: (() -> Unit)?,
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val severity = LeakSeverity.fromRaw(alert.severity)
    val status = AlertStatus.fromRaw(alert.status)
    val badgeBg = when (severity) {
        LeakSeverity.CRITICAL, LeakSeverity.HIGH -> MaterialTheme.colorScheme.errorContainer
        LeakSeverity.MEDIUM -> AmberContainer
        LeakSeverity.LOW -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeText = when (severity) {
        LeakSeverity.CRITICAL, LeakSeverity.HIGH -> MaterialTheme.colorScheme.error
        LeakSeverity.MEDIUM -> AmberWarning
        LeakSeverity.LOW -> MaterialTheme.colorScheme.primary
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = severity.label.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeText,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = if (status == AlertStatus.OPEN) "~${alert.estimatedLossLph} L/hr" else status.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (status == AlertStatus.RESOLVED) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = alert.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${alert.location} • ${alert.detectionReason}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (status == AlertStatus.OPEN && onMarkFixed != null && onDismiss != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onMarkFixed,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("resolve_alert_${alert.id}")
                    ) {
                        Text("Mark Fixed")
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("dismiss_alert_${alert.id}")
                    ) {
                        Text("Dismiss")
                    }
                }
            }
        }
    }
}
