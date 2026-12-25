package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.DiaryDay
import pl.adrianboron.licznikkalorii.data.repository.DiarySection
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.components.PortionDialog
import pl.adrianboron.licznikkalorii.ui.diary.AddedEntry
import pl.adrianboron.licznikkalorii.ui.diary.DiaryFormat
import pl.adrianboron.licznikkalorii.ui.diary.DiaryUiState
import pl.adrianboron.licznikkalorii.ui.diary.DiaryViewModel
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L

/** Co ile otwarty dziennik sprawdza, czy zaczął się nowy dzień. */
private const val TODAY_CHECK_MS = 30_000L

/** 1. Dziennik (ekran główny). */
@Composable
fun DiaryScreen(
    onAddClick: (LocalDate) -> Unit,
    onSetGoalClick: () -> Unit,
    addedEntry: AddedEntry? = null,
    onAddedEntryShown: () -> Unit = {},
    viewModel: DiaryViewModel = viewModel(factory = DiaryViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // Od razu po powrocie do aplikacji, a potem co jakiś czas, gdy ekran jest otwarty o północy.
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.refreshToday()
                delay(TODAY_CHECK_MS)
            }
        }
    }

    LaunchedEffect(addedEntry) {
        if (addedEntry != null) {
            viewModel.showAdded(addedEntry)
            onAddedEntryShown()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            val result = snackbarHostState.showSnackbar(
                message = message.text,
                actionLabel = if (message.undo != null) "Cofnij" else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) message.undo?.invoke()
        }
    }

    DiaryContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onPreviousDay = viewModel::previousDay,
        onNextDay = viewModel::nextDay,
        onSelectDate = viewModel::selectDate,
        onTodayClick = viewModel::goToToday,
        onDelete = viewModel::delete,
        onEntryClick = viewModel::startEdit,
        onCopyFromPreviousDay = viewModel::copyFromPreviousDay,
        onAddClick = { onAddClick(state.date) },
        onSetGoalClick = onSetGoalClick,
    )

    state.edit?.let { edit ->
        PortionDialog(
            title = edit.entry.name,
            portion = edit.portion,
            onPortionChange = viewModel::onEditGramsChange,
            mealType = edit.mealType,
            onMealTypeChange = viewModel::onEditMealTypeChange,
            nutrition = edit.nutrition,
            confirmLabel = "Zapisz",
            onConfirm = viewModel::confirmEdit,
            onDismiss = viewModel::cancelEdit,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DiaryContent(
    state: DiaryUiState,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onSelectDate: (LocalDate) -> Unit,
    onDelete: (DiaryEntry) -> Unit,
    onEntryClick: (DiaryEntry) -> Unit,
    onAddClick: () -> Unit,
    onSetGoalClick: () -> Unit,
    onCopyFromPreviousDay: (MealType) -> Unit = {},
    onTodayClick: () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    var showDatePicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CenterAlignedTopAppBar(
                    title = { Text(state.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onPreviousDay) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Poprzedni dzień")
                        }
                    },
                    actions = {
                        IconButton(onClick = onNextDay) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Następny dzień")
                        }
                        IconButton(onClick = { showDatePicker = true }) {
                            Icon(Icons.Outlined.CalendarMonth, contentDescription = "Wybierz dzień")
                        }
                    },
                )
                // Poza listą, żeby był widoczny niezależnie od jej przewinięcia.
                if (!state.isToday) {
                    TextButton(onClick = onTodayClick) { Text("Wróć do dzisiaj") }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddClick,
                // Tekst FAB-a nie trafia do drzewa dostępności, więc TalkBack dostaje opis wprost.
                modifier = Modifier.semantics { contentDescription = "Dodaj produkt" },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Dodaj") },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Miejsce na FAB pod ostatnim wpisem.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        ) {
            item(key = "summary") {
                SummaryCard(state = state, onSetGoalClick = onSetGoalClick)
                Spacer(Modifier.height(8.dp))
            }
            state.day.sections.forEach { section -> diarySection(section, onDelete, onEntryClick, onCopyFromPreviousDay) }
            if (!state.isLoading && state.isEmpty) {
                item(key = "hint") {
                    Text(
                        "Nic tu jeszcze nie ma. Dodaj pierwszy produkt przyciskiem „Dodaj”.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        DiaryDatePicker(
            selected = state.date,
            onConfirm = {
                onSelectDate(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

@Composable
private fun SummaryCard(state: DiaryUiState, onSetGoalClick: () -> Unit) {
    val total = state.day.total
    val goal = state.goalKcal
    val macroGoals = state.macroGoals

    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            KcalRing(eaten = total.kcal, goal = goal)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MacroBar("Białko", total.protein, macroGoals?.protein)
                MacroBar("Tłuszcze", total.fat, macroGoals?.fat)
                MacroBar("Węglowodany", total.carbs, macroGoals?.carbs)
            }
        }
        if (goal == null) {
            TextButton(onClick = onSetGoalClick, modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) {
                Text("Ustaw dzienny cel w profilu")
            }
        } else {
            val left = goal - total.kcal.roundToInt()
            Text(
                text = if (left >= 0) "Zostało $left kcal" else "Ponad cel o ${abs(left)} kcal",
                style = MaterialTheme.typography.bodyMedium,
                color = if (left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
            )
        }
    }
}

@Composable
private fun KcalRing(eaten: Double, goal: Int?) {
    val eatenRounded = eaten.roundToInt()
    val over = goal != null && eatenRounded > goal
    Box(
        modifier = Modifier
            .size(120.dp)
            .semantics {
                contentDescription = if (goal != null) "Zjedzono $eatenRounded z $goal kcal" else "Zjedzono $eatenRounded kcal"
            },
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(
            progress = { if (goal != null && goal > 0) (eaten / goal).toFloat().coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxSize(),
            color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            strokeWidth = 10.dp,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$eatenRounded", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(
                if (goal != null) "/ $goal kcal" else "kcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MacroBar(label: String, eaten: Double, goal: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                if (goal != null) "${eaten.roundToInt()} / $goal g" else "${eaten.roundToInt()} g",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LinearProgressIndicator(
            progress = { if (goal != null && goal > 0) (eaten / goal).toFloat().coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth(),
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
    }
}

private fun LazyListScope.diarySection(
    section: DiarySection,
    onDelete: (DiaryEntry) -> Unit,
    onEntryClick: (DiaryEntry) -> Unit,
    onCopyFromPreviousDay: (MealType) -> Unit,
) {
    item(key = "header-${section.mealType}") {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(section.mealType.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                DiaryFormat.kcal(section.total.kcal),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionMenu(section.mealType, onCopyFromPreviousDay)
        }
    }
    if (section.entries.isEmpty()) {
        item(key = "empty-${section.mealType}") {
            Text(
                "Brak produktów",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            HorizontalDivider()
        }
    } else {
        items(section.entries, key = { "entry-${it.id}" }) { entry ->
            DiaryEntryRow(entry = entry, onClick = { onEntryClick(entry) }, onDelete = { onDelete(entry) })
            HorizontalDivider()
        }
    }
}

/** Menu ⋮ przy porze posiłku. */
@Composable
private fun SectionMenu(mealType: MealType, onCopyFromPreviousDay: (MealType) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Więcej: ${mealType.label}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Kopiuj z poprzedniego dnia") },
                leadingIcon = { Icon(Icons.Outlined.ContentCopy, contentDescription = null) },
                onClick = {
                    expanded = false
                    onCopyFromPreviousDay(mealType)
                },
            )
        }
    }
}

/** Wpis w dzienniku. Przesunięcie w lewo usuwa go (z możliwością cofnięcia). */
@Composable
private fun DiaryEntryRow(entry: DiaryEntry, onClick: () -> Unit, onDelete: () -> Unit) {
    // Zwykłe remember zamiast rememberSwipeToDismissBoxState (rememberSaveable): lista
    // zapamiętuje stan po kluczu wpisu, więc po „Cofnij” przywrócony wiersz byłby
    // od razu znowu w stanie „usunięty” i znikałby drugi raz.
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    val dismissState = remember(entry.id) {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold)
    }
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        onDismiss = { onDelete() },
        backgroundContent = {
            // Tło tylko w trakcie przesuwania, żeby nie prześwitywało spod zaokrąglonych rogów.
            if (dismissState.dismissDirection != SwipeToDismissBoxValue.EndToStart) return@SwipeToDismissBox
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Usuń", color = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
    ) {
        ListItem(
            onClick = onClick,
            // Przesunięcia palcem nie da się zrobić z TalkBackiem, więc „Usuń” jest też akcją dostępności.
            modifier = Modifier.semantics {
                customActions = listOf(CustomAccessibilityAction("Usuń") { onDelete(); true })
            },
            supportingContent = { Text(DiaryFormat.grams(entry.grams)) },
            trailingContent = {
                Text(DiaryFormat.kcal(entry.nutrition.kcal), style = MaterialTheme.typography.labelLarge)
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
        ) {
            Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiaryDatePicker(selected: LocalDate, onConfirm: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // DatePicker liczy w milisekundach UTC od północy wybranego dnia.
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = selected.toEpochDay() * MILLIS_PER_DAY)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) onConfirm(LocalDate.ofEpochDay(millis / MILLIS_PER_DAY)) else onDismiss()
                },
            ) { Text("Wybierz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    ) {
        DatePicker(
            state = pickerState,
            title = { Text("Wybierz dzień", modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DiaryScreenPreview() {
    val today = LocalDate.of(2026, 12, 13)
    val oats = Product(id = 1, name = "Owsianka z bananem", kcal100 = 124.0, protein100 = 4.0, fat100 = 2.5, carbs100 = 21.0)
    val coffee = Product(id = 2, name = "Kawa z mlekiem", kcal100 = 55.0, protein100 = 3.0, fat100 = 2.0, carbs100 = 5.0)
    val entries = listOf(
        DiaryEntry.forProduct(today, MealType.BREAKFAST, oats, 250.0).copy(id = 1),
        DiaryEntry.forProduct(today, MealType.BREAKFAST, coffee, 200.0).copy(id = 2),
    )
    LicznikKaloriiTheme {
        DiaryContent(
            state = DiaryUiState(date = today, today = today, day = DiaryDay.of(today, entries), goalKcal = 2000, isLoading = false),
            onPreviousDay = {},
            onNextDay = {},
            onSelectDate = {},
            onDelete = {},
            onEntryClick = {},
            onAddClick = {},
            onSetGoalClick = {},
        )
    }
}
