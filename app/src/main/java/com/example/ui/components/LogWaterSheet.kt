package com.example.ui.components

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.LeakDetector
import com.example.data.LogSource
import com.example.data.WaterCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogWaterSheet(
    onDismiss: () -> Unit,
    onSave: (category: WaterCategory, liters: Int, flowRateLpm: Double?, note: String?, source: LogSource) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember { mutableStateOf(WaterCategory.BATHROOM) }
    var litersText by remember { mutableStateOf("40") }
    var flowRateText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val parsedLiters = litersText.toIntOrNull() ?: 0
    val parsedFlow = flowRateText.toDoubleOrNull()
    val liveWarning = remember(selectedCategory, parsedLiters, parsedFlow) {
        if (parsedLiters > 0) {
            LeakDetector.analyzeLogEntry(selectedCategory, parsedLiters, parsedFlow, null)
        } else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Log Water Usage",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Select category & liters consumed. High flow rates automatically trigger leak alerts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WaterCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = cat
                            if (litersText.toIntOrNull() == null || litersText == "40") {
                                litersText = cat.benchmarkPerUseLiters.toString()
                            }
                        },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = litersText,
                    onValueChange = { input ->
                        litersText = input.filter { it.isDigit() }.take(5)
                    },
                    label = { Text("Liters (L)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("log_liters_input")
                )
                OutlinedTextField(
                    value = flowRateText,
                    onValueChange = { input ->
                        flowRateText = input.filter { it.isDigit() || it == '.' }.take(5)
                    },
                    label = { Text("Flow L/min (opt)") },
                    placeholder = { Text("e.g. 8.5") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("log_flow_input")
                )
            }

            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it.take(140) },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g., Morning bucket bath, terrace tank") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("log_note_input")
            )

            if (liveWarning != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Leak warning",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "${liveWarning.title} — an alert will be created when saved.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = {
                    if (parsedLiters in 1..10000) {
                        onSave(
                            selectedCategory,
                            parsedLiters,
                            parsedFlow,
                            noteText.trim().ifBlank { null },
                            LogSource.MANUAL
                        )
                        onDismiss()
                    }
                },
                enabled = parsedLiters in 1..10000,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_water_log_button")
            ) {
                Text(
                    text = if (parsedLiters > 0) "Save $parsedLiters L Entry" else "Enter Liters",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
