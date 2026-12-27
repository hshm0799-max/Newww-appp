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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DietaryType
import com.example.data.MenuCategory
import com.example.data.SpiceLevel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMenuDishSheet(
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        category: MenuCategory,
        priceInr: Int,
        dietary: DietaryType,
        description: String,
        spiceLevel: SpiceLevel,
        isBestseller: Boolean,
        waterTag: String
    ) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MenuCategory.MAIN_COURSE) }
    var priceText by remember { mutableStateOf("") }
    var dietary by remember { mutableStateOf(DietaryType.VEG) }
    var spice by remember { mutableStateOf(SpiceLevel.MEDIUM) }
    var description by remember { mutableStateOf("") }
    var waterTag by remember { mutableStateOf("") }
    var isBestseller by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add Dish to Digital Menu",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(80) },
                label = { Text("Dish / Drink Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("menu_dish_name_input")
            )

            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it.filter(Char::isDigit).take(5) },
                label = { Text("Price (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("menu_dish_price_input")
            )

            Text("Category", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MenuCategory.entries.forEach { c ->
                    FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) })
                }
            }

            Text("Dietary Type", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DietaryType.entries.forEach { d ->
                    FilterChip(selected = dietary == d, onClick = { dietary = d }, label = { Text(d.label) })
                }
            }

            Text("Spice Level", style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SpiceLevel.entries.forEach { s ->
                    FilterChip(selected = spice == s, onClick = { spice = s }, label = { Text(s.label) })
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(180) },
                label = { Text("Short Description (optional)") },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = waterTag,
                onValueChange = { waterTag = it.take(40) },
                label = { Text("Eco / Special Tag (e.g. Low Water, RO Filtered)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mark as Bestseller", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = isBestseller, onCheckedChange = { isBestseller = it })
            }

            Button(
                onClick = {
                    val price = priceText.toIntOrNull() ?: 0
                    if (name.trim().isNotEmpty() && price > 0) {
                        onSave(name.trim(), category, price, dietary, description.trim(), spice, isBestseller, waterTag.trim())
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_menu_dish_button")
            ) {
                Text("Add to QR Menu")
            }
            Spacer(modifier = Modifier.height(18.dp))
        }
    }
}
