package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 6. Nowy posiłek; z [mealId] edycja istniejącego. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewMealScreen(mealId: Long?, onClose: () -> Unit, onAddIngredientClick: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (mealId == null) "Nowy posiłek" else "Edytuj posiłek") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = "Zamknij")
                    }
                },
                actions = {
                    TextButton(onClick = onClose) { Text("Zapisz") }
                },
            )
        },
    ) { padding ->
        ScreenPlaceholder(
            description = "Tu będzie nazwa posiłku, lista składników z gramaturą i suma kalorii.",
            issue = 10,
            modifier = Modifier.padding(padding),
        ) {
            OutlinedButton(onClick = onAddIngredientClick) {
                Text("Dodaj składnik")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NewMealScreenPreview() {
    LicznikKaloriiTheme { NewMealScreen(mealId = null, onClose = {}, onAddIngredientClick = {}) }
}
