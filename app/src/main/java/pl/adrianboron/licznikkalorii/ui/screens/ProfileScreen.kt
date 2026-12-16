package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 7. Profil i dzienny cel. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen() {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Profil i dzienny cel") }) },
    ) { padding ->
        ScreenPlaceholder(
            description = "Tu będą waga, wzrost, wiek, płeć i poziom aktywności, " +
                "z których aplikacja wyliczy dzienny cel kalorii.",
            issue = 3,
            modifier = Modifier.padding(padding),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScreenPreview() {
    LicznikKaloriiTheme { ProfileScreen() }
}
