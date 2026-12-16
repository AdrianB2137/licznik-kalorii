package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 4. Szczegóły produktu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailsScreen(productId: Long, onBack: () -> Unit, onAddedToDiary: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Szczegóły produktu") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        ScreenPlaceholder(
            description = "Tu będą wartości odżywcze produktu (id $productId), " +
                "pole gramatury i wybór posiłku.",
            issue = 6,
            modifier = Modifier.padding(padding),
        ) {
            Button(onClick = onAddedToDiary) {
                Text("Dodaj do dziennika")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProductDetailsScreenPreview() {
    LicznikKaloriiTheme { ProductDetailsScreen(productId = 1, onBack = {}, onAddedToDiary = {}) }
}
