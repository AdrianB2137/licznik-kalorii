package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 3. Skaner kodu kreskowego. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(onBack: () -> Unit, onProductFound: (productId: Long) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Skanuj kod") },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { padding ->
        ScreenPlaceholder(
            description = "Tu będzie podgląd aparatu, który odczyta kod EAN i pobierze produkt z Open Food Facts.",
            issue = 8,
            modifier = Modifier.padding(padding),
        ) {
            OutlinedButton(onClick = { onProductFound(EXAMPLE_PRODUCT_ID) }) {
                Text("Wpisz kod ręcznie")
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ScannerScreenPreview() {
    LicznikKaloriiTheme { ScannerScreen(onBack = {}, onProductFound = {}) }
}

/** Identyfikator używany przez zaślepkę skanera, dopóki nie powstanie #8. */
internal const val EXAMPLE_PRODUCT_ID = 1L
