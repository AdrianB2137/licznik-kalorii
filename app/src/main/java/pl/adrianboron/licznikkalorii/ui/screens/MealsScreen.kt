package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 5. Moje posiłki. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MealsScreen(onNewMealClick: () -> Unit) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Moje posiłki") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onNewMealClick) {
                Icon(Icons.Filled.Add, contentDescription = "Nowy posiłek")
            }
        },
    ) { padding ->
        ScreenPlaceholder(
            description = "Tu pojawią się zapisane posiłki z sumą kalorii i makroskładników.",
            issue = 9,
            modifier = Modifier.padding(padding),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun MealsScreenPreview() {
    LicznikKaloriiTheme { MealsScreen(onNewMealClick = {}) }
}
