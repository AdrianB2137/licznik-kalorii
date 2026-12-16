package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.padding
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 1. Dziennik (ekran główny). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaryScreen(onAddClick: () -> Unit) {
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Dzisiaj") },
                actions = {
                    IconButton(onClick = { /* Wybór dnia: zadanie #4 */ }) {
                        Icon(Icons.Outlined.CalendarMonth, contentDescription = "Wybierz dzień")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Dodaj") },
            )
        },
    ) { padding ->
        ScreenPlaceholder(
            description = "Tu pojawi się podsumowanie dnia (kalorie i makroskładniki) " +
                "oraz lista posiłków: śniadanie, obiad, kolacja i przekąski.",
            issue = 4,
            modifier = Modifier.padding(padding),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DiaryScreenPreview() {
    LicznikKaloriiTheme { DiaryScreen(onAddClick = {}) }
}
