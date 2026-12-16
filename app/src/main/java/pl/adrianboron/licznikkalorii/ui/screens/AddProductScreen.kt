package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 2. Dodaj produkt. Przy [pickIngredient] = true ekran wybiera składnik do posiłku. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddProductScreen(
    pickIngredient: Boolean,
    onBack: () -> Unit,
    onScanClick: () -> Unit,
    onProductClick: (productId: Long) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (pickIngredient) "Wybierz składnik" else "Dodaj produkt") },
                navigationIcon = { BackButton(onBack) },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onScanClick,
                icon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
                text = { Text("Skanuj kod") },
            )
        },
    ) { padding ->
        ScreenPlaceholder(
            description = "Tu będzie wyszukiwarka produktów z listą ostatnio dodanych i ulubionych.",
            issue = 5,
            modifier = Modifier.padding(padding),
        ) {
            OutlinedButton(onClick = { onProductClick(EXAMPLE_PRODUCT_ID) }) {
                Text("Przykładowy produkt")
            }
        }
    }
}

/** Identyfikator używany przez zaślepki ekranów, dopóki nie ma bazy produktów. */
internal const val EXAMPLE_PRODUCT_ID = 1L

@Preview(showBackground = true)
@Composable
private fun AddProductScreenPreview() {
    LicznikKaloriiTheme {
        AddProductScreen(pickIngredient = false, onBack = {}, onScanClick = {}, onProductClick = {})
    }
}
