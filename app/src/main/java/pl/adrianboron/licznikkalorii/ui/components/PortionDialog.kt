package pl.adrianboron.licznikkalorii.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.diary.DiaryFormat
import pl.adrianboron.licznikkalorii.ui.meals.MealsFormat

/**
 * Okno z ilością w gramach, porą posiłku i podsumowaniem „Razem: …”.
 * Używane przy dodawaniu posiłku do dziennika i przy edycji wpisu.
 */
@Composable
fun PortionDialog(
    title: String,
    portion: PortionForm,
    onPortionChange: (String) -> Unit,
    mealType: MealType,
    onMealTypeChange: (MealType) -> Unit,
    nutrition: Nutrition?,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    label: String = "Ilość",
    hint: String? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = portion.grams,
                    onValueChange = { text -> onPortionChange(text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)) },
                    label = { Text(label) },
                    suffix = { Text("g") },
                    isError = portion.visibleError != null,
                    supportingText = (portion.visibleError ?: hint)?.let { { Text(it) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    MealType.entries.forEachIndexed { index, type ->
                        SegmentedButton(
                            selected = type == mealType,
                            onClick = { onMealTypeChange(type) },
                            shape = SegmentedButtonDefaults.itemShape(index, MealType.entries.size),
                            icon = {},
                            label = { Text(type.shortLabel, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
                nutrition?.let {
                    Text(
                        "Razem: ${DiaryFormat.kcal(it.kcal)} • ${MealsFormat.macros(it)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}
