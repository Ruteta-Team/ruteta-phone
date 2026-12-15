package cat.ruteta.phone.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cat.ruteta.phone.ui.viewmodel.CommunityState

@Composable
internal fun CommunityFilterControls(state: CommunityState, onSort: (String) -> Unit, onFilters: (Map<String, String>) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf(false) }
    val orders = linkedMapOf("newest" to "Més recents", "duration_asc" to "Durada creixent",
        "duration_desc" to "Durada decreixent", "distance_asc" to "Longitud creixent",
        "distance_desc" to "Longitud decreixent", "difficulty_asc" to "Dificultat creixent",
        "difficulty_desc" to "Dificultat decreixent")
    if (state.place != null) orders["nearest"] = "Més properes"
    Row {
        Box {
            TextButton(onClick = { menu = true }) { Text("Ordenar per: ${orders[state.sort]}") }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                orders.forEach { (key, label) ->
                    DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; onSort(key) })
                }
            }
        }
        TextButton(onClick = { dialog = true }) { Text("Filtres") }
    }
    if (dialog) {
        val fields = linkedMapOf("minDistanceKm" to "Longitud mínima (km)", "maxDistanceKm" to "Longitud màxima (km)",
            "minDurationMin" to "Durada mínima (min)", "maxDurationMin" to "Durada màxima (min)",
            "minAscentM" to "Desnivell mínim (m)", "maxAscentM" to "Desnivell màxim (m)")
        val values = remember { mutableStateMapOf<String, String>().apply { putAll(state.filters) } }
        var error by remember { mutableStateOf(false) }
        AlertDialog(onDismissRequest = { dialog = false }, title = { Text("Filtrar rutes") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("FACIL" to "Fàcil", "MODERADA" to "Moderada", "DIFICIL" to "Difícil").forEach { (key, label) ->
                        val selected = values["difficulty"].orEmpty().split(",").filter { it.isNotBlank() }.toSet()
                        FilterChip(selected = key in selected, onClick = {
                            values["difficulty"] = (if (key in selected) selected - key else selected + key).joinToString(",")
                        }, label = { Text(label) })
                    }
                    fields.forEach { (key, label) ->
                        OutlinedTextField(value = values[key].orEmpty(), onValueChange = { values[key] = it },
                            label = { Text(label) }, singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
                    }
                    if (error) Text("Revisa els valors: han de ser positius i el mínim no pot superar el màxim.", color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val numbers = fields.keys.associateWith { key -> values[key].orEmpty().replace(',', '.').takeIf { it.isNotBlank() }?.toDoubleOrNull() }
                    error = fields.keys.any { key ->
                        !values[key].isNullOrBlank() && (numbers[key] == null || !numbers[key]!!.isFinite() || numbers[key]!! < 0)
                    } || listOf("DistanceKm", "DurationMin", "AscentM").any { suffix ->
                        val min = numbers["min$suffix"]; val max = numbers["max$suffix"]
                        min != null && max != null && min > max
                    }
                    if (!error) {
                        onFilters(values.filterValues { it.isNotBlank() }.mapValues { (key, value) ->
                            if (key in fields) value.replace(',', '.') else value
                        })
                        dialog = false
                    }
                }) { Text("Aplicar") }
            },
            dismissButton = { TextButton(onClick = { onFilters(emptyMap()); dialog = false }) { Text("Netejar") } })
    }
}
