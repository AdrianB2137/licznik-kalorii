package pl.adrianboron.licznikkalorii.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.ui.graphics.vector.ImageVector

/** Zakładki dolnego paska nawigacji. */
enum class TopLevelDestination(
    val route: Route,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DIARY(Route.Diary, "Dziennik", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    MEALS(Route.Meals, "Posiłki", Icons.Filled.Restaurant, Icons.Outlined.Restaurant),
    STATS(Route.Stats, "Statystyki", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    PROFILE(Route.Profile, "Profil", Icons.Filled.Person, Icons.Outlined.Person),
}
