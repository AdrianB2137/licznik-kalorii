package pl.adrianboron.licznikkalorii.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.ui.diary.DiaryFormat
import pl.adrianboron.licznikkalorii.ui.meals.GramsEdit
import pl.adrianboron.licznikkalorii.ui.meals.IngredientRow
import pl.adrianboron.licznikkalorii.ui.meals.MealsFormat
import pl.adrianboron.licznikkalorii.ui.meals.NewMealUiState
import pl.adrianboron.licznikkalorii.ui.meals.NewMealViewModel
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/**
 * 6. Nowy posiłek albo edycja istniejącego. [pickedProductId] to produkt
 * właśnie wybrany na ekranie „Dodaj produkt”; po dodaniu go do listy ekran
 * woła [onPickedProductConsumed].
 */
@Composable
fun NewMealScreen(
    onClose: () -> Unit,
    onAddIngredientClick: () -> Unit,
    pickedProductId: Long? = null,
    onPickedProductConsumed: () -> Unit = {},
    viewModel: NewMealViewModel = viewModel(factory = NewMealViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(pickedProductId) {
        if (pickedProductId != null) {
            viewModel.addIngredient(pickedProductId)
            onPickedProductConsumed()
        }
    }
    LaunchedEffect(viewModel) { viewModel.saved.collect { onClose() } }

    val close = { if (state.isDirty) confirmDiscard = true else onClose() }
    BackHandler(enabled = state.isDirty) { confirmDiscard = true }

    NewMealContent(
        state = state,
        onClose = close,
        onSave = viewModel::save,
        onNameChange = viewModel::onNameChange,
        onAddIngredientClick = onAddIngredientClick,
        onIngredientClick = viewModel::editGrams,
        onRemoveIngredient = viewModel::removeIngredient,
    )

    state.gramsEdit?.let { edit ->
        GramsDialog(
            edit = edit,
            onChange = viewModel::onGramsChange,
            onConfirm = viewModel::confirmGrams,
            onDismiss = viewModel::cancelGramsEdit,
        )
    }
    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Odrzucić zmiany?") },
            text = { Text("Posiłek nie został zapisany. Wprowadzone zmiany zostaną utracone.") },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onClose() }) { Text("Odrzuć") }
            },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Wróć do edycji") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewMealContent(
    state: NewMealUiState,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onNameChange: (String) -> Unit,
    onAddIngredientClick: () -> Unit,
    onIngredientClick: (Long) -> Unit,
    onRemoveIngredient: (Long) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) "Edytuj posiłek" else "Nowy posiłek") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = "Anuluj")
                    }
                },
                actions = {
                    TextButton(onClick = onSave, enabled = !state.isLoading) { Text("Zapisz") }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            item(key = "name") {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onNameChange,
                    label = { Text("Nazwa posiłku") },
                    isError = state.visibleNameError != null,
                    supportingText = state.visibleNameError?.let { { Text(it) } },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
            item(key = "header") {
                Text(
                    "Składniki (${state.ingredients.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            items(state.ingredients, key = { it.key }) { row ->
                IngredientItem(row, onClick = { onIngredientClick(row.key) }, onRemove = { onRemoveIngredient(row.key) })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            item(key = "add") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = onAddIngredientClick, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Text("Dodaj składnik", modifier = Modifier.padding(start = 8.dp))
                    }
                    state.visibleIngredientsError?.let {
                        Text(
                            it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                }
            }
            item(key = "total") {
                TotalCard(state.total)
            }
        }
    }
}

@Composable
private fun IngredientItem(row: IngredientRow, onClick: () -> Unit, onRemove: () -> Unit) {
    ListItem(
        onClick = onClick,
        supportingContent = { Text("${DiaryFormat.grams(row.grams)} • ${DiaryFormat.kcal(row.nutrition.kcal)}") },
        trailingContent = {
            IconButton(onClick = onRemove) {
                Icon(Icons.Outlined.Delete, contentDescription = "Usuń ${row.product.name}")
            }
        },
    ) {
        Text(row.product.name)
    }
}

/** Karta (filled) z sumą kalorii i makroskładników całego posiłku. */
@Composable
private fun TotalCard(total: Nutrition) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Suma", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(DiaryFormat.kcal(total.kcal), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(MealsFormat.macros(total), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun GramsDialog(edit: GramsEdit, onChange: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(edit.productName) },
        text = {
            OutlinedTextField(
                value = edit.portion.grams,
                onValueChange = { text -> onChange(text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)) },
                label = { Text("Ilość w posiłku") },
                suffix = { Text("g") },
                isError = edit.portion.visibleError != null,
                supportingText = edit.portion.visibleError?.let { { Text(it) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm() }),
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}

@Preview(showBackground = true)
@Composable
private fun NewMealScreenPreview() {
    val bread = Product(id = 1, name = "Chleb żytni", kcal100 = 230.0, protein100 = 6.0, fat100 = 1.5, carbs100 = 45.0)
    val cheese = Product(id = 2, name = "Ser gouda", kcal100 = 353.0, protein100 = 25.0, fat100 = 27.0, carbs100 = 2.0)
    LicznikKaloriiTheme {
        NewMealContent(
            state = NewMealUiState(
                name = "Kanapka z serem",
                ingredients = listOf(IngredientRow(1, bread, 80.0), IngredientRow(2, cheese, 30.0)),
            ),
            onClose = {},
            onSave = {},
            onNameChange = {},
            onAddIngredientClick = {},
            onIngredientClick = {},
            onRemoveIngredient = {},
        )
    }
}
