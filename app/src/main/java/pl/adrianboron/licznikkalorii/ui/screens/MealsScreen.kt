package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.adrianboron.licznikkalorii.data.local.entity.IngredientWithProduct
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.diary.DiaryFormat
import pl.adrianboron.licznikkalorii.ui.meals.AddMealForm
import pl.adrianboron.licznikkalorii.ui.meals.MealsFormat
import pl.adrianboron.licznikkalorii.ui.meals.MealsUiState
import pl.adrianboron.licznikkalorii.ui.meals.MealsViewModel
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/** 5. Moje posiłki. */
@Composable
fun MealsScreen(
    onNewMealClick: () -> Unit,
    onEditMeal: (mealId: Long) -> Unit,
    viewModel: MealsViewModel = viewModel(factory = MealsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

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

    MealsContent(
        state = state,
        snackbarHostState = snackbarHostState,
        onNewMealClick = onNewMealClick,
        onEdit = { onEditMeal(it.meal.id) },
        onAddToDiary = viewModel::startAddToDiary,
        onDelete = viewModel::askDelete,
    )

    state.addForm?.let { form ->
        AddMealDialog(
            form = form,
            onPortionChange = viewModel::onPortionChange,
            onMealTypeChange = viewModel::onMealTypeChange,
            onConfirm = viewModel::confirmAddToDiary,
            onDismiss = viewModel::cancelAddToDiary,
        )
    }
    state.deleteCandidate?.let { meal ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text("Usunąć posiłek?") },
            text = { Text("„${meal.meal.name}” zniknie z listy posiłków. Wpisy w dzienniku zostaną bez zmian.") },
            confirmButton = { TextButton(onClick = viewModel::confirmDelete) { Text("Usuń") } },
            dismissButton = { TextButton(onClick = viewModel::cancelDelete) { Text("Anuluj") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MealsContent(
    state: MealsUiState,
    onNewMealClick: () -> Unit,
    onEdit: (MealWithIngredients) -> Unit,
    onAddToDiary: (MealWithIngredients) -> Unit,
    onDelete: (MealWithIngredients) -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Moje posiłki") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onNewMealClick) {
                Icon(Icons.Filled.Add, contentDescription = "Nowy posiłek")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.meals.isEmpty() -> EmptyMeals(Modifier.padding(padding))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.meals, key = { it.meal.id }) { meal ->
                    MealCard(
                        meal = meal,
                        onClick = { onEdit(meal) },
                        onAddToDiary = { onAddToDiary(meal) },
                        onEdit = { onEdit(meal) },
                        onDelete = { onDelete(meal) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MealCard(
    meal: MealWithIngredients,
    onClick: () -> Unit,
    onAddToDiary: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val nutrition = meal.totalNutrition
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(meal.meal.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(
                    "${MealsFormat.ingredients(meal.ingredients.size)} • ${DiaryFormat.kcal(nutrition.kcal)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    MealsFormat.macros(nutrition),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MealMenu(canAdd = meal.totalGrams > 0.0, onAddToDiary = onAddToDiary, onEdit = onEdit, onDelete = onDelete)
        }
    }
}

@Composable
private fun MealMenu(canAdd: Boolean, onAddToDiary: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = "Więcej opcji")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Dodaj do dziennika") },
                leadingIcon = { Icon(Icons.Outlined.PostAdd, contentDescription = null) },
                enabled = canAdd,
                onClick = { expanded = false; onAddToDiary() },
            )
            DropdownMenuItem(
                text = { Text("Edytuj") },
                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                onClick = { expanded = false; onEdit() },
            )
            DropdownMenuItem(
                text = { Text("Usuń") },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
                onClick = { expanded = false; onDelete() },
            )
        }
    }
}

@Composable
private fun EmptyMeals(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.RestaurantMenu,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Text(
            "Nie masz jeszcze posiłków",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
        )
        Text(
            "Złóż posiłek z kilku produktów, np. owsiankę albo kanapkę, i dodawaj go potem do dziennika jednym kliknięciem. Zacznij od przycisku „+”.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AddMealDialog(
    form: AddMealForm,
    onPortionChange: (String) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(form.meal.meal.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = form.portion.grams,
                    onValueChange = { text -> onPortionChange(text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)) },
                    label = { Text("Porcja") },
                    suffix = { Text("g") },
                    isError = form.portion.visibleError != null,
                    supportingText = {
                        Text(form.portion.visibleError ?: "Cały posiłek to ${DiaryFormat.grams(form.meal.totalGrams)}")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    MealType.entries.forEachIndexed { index, type ->
                        SegmentedButton(
                            selected = type == form.mealType,
                            onClick = { onMealTypeChange(type) },
                            shape = SegmentedButtonDefaults.itemShape(index, MealType.entries.size),
                            icon = {},
                            label = { Text(type.shortLabel, maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
                form.nutrition?.let {
                    Text(
                        "Razem: ${DiaryFormat.kcal(it.kcal)} • ${MealsFormat.macros(it)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Dodaj do dziennika") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}

@Preview(showBackground = true)
@Composable
private fun MealsScreenPreview() {
    val bread = Product(id = 1, name = "Chleb", kcal100 = 250.0, protein100 = 8.0, fat100 = 2.0, carbs100 = 48.0)
    val cheese = Product(id = 2, name = "Ser żółty", kcal100 = 350.0, protein100 = 25.0, fat100 = 27.0, carbs100 = 0.0)
    val sandwich = MealWithIngredients(
        Meal(id = 1, name = "Kanapka z serem"),
        listOf(
            IngredientWithProduct(MealIngredient(mealId = 1, productId = 1, grams = 80.0), bread),
            IngredientWithProduct(MealIngredient(mealId = 1, productId = 2, grams = 30.0), cheese),
        ),
    )
    LicznikKaloriiTheme {
        MealsContent(
            state = MealsUiState(meals = listOf(sandwich), isLoading = false),
            onNewMealClick = {},
            onEdit = {},
            onAddToDiary = {},
            onDelete = {},
        )
    }
}
