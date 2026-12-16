package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductEvent
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductUiState
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductViewModel
import pl.adrianboron.licznikkalorii.ui.addproduct.NewProductForm
import pl.adrianboron.licznikkalorii.ui.addproduct.OnlineState
import pl.adrianboron.licznikkalorii.ui.addproduct.ProductFilter
import pl.adrianboron.licznikkalorii.ui.components.PortionDialog
import pl.adrianboron.licznikkalorii.ui.details.AddedToDiary
import pl.adrianboron.licznikkalorii.ui.diary.DiaryFormat
import pl.adrianboron.licznikkalorii.ui.meals.MealsFormat
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

/**
 * 2. Dodaj produkt. Przy [pickIngredient] = true ekran wybiera składnik do
 * posiłku; inaczej kliknięcie w produkt otwiera jego szczegóły.
 */
@Composable
fun AddProductScreen(
    pickIngredient: Boolean,
    onBack: () -> Unit,
    onScanClick: () -> Unit,
    onProductClick: (productId: Long) -> Unit,
    newProductPrefill: NewProductForm? = null,
    onPrefillShown: () -> Unit = {},
    onAddedToDiary: (AddedToDiary) -> Unit = {},
    viewModel: AddProductViewModel = viewModel(factory = AddProductViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is AddProductEvent.QuickAdded -> launch {
                    // Kolejne „+” zastępuje poprzedni komunikat, zamiast czekać w kolejce.
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Cofnij",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.undoQuickAdd(event.entryId)
                }
                // Nowy produkt od razu przechodzi dalej, jak kliknięty na liście.
                is AddProductEvent.ProductCreated -> onProductClick(event.productId)
                is AddProductEvent.MealAdded -> onAddedToDiary(event.added)
            }
        }
    }

    AddProductContent(
        state = state,
        pickIngredient = pickIngredient,
        onBack = onBack,
        onQueryChange = viewModel::onQueryChange,
        onFilterChange = viewModel::onFilterChange,
        onProductClick = { onProductClick(it.id) },
        onToggleFavorite = viewModel::toggleFavorite,
        onQuickAdd = viewModel::quickAdd,
        snackbarHostState = snackbarHostState,
        onScanClick = onScanClick,
        onCreateProduct = viewModel::createProduct,
        newProductPrefill = newProductPrefill,
        onPrefillShown = onPrefillShown,
        onMealClick = viewModel::startAddMeal,
        onSearchOnline = viewModel::searchOnline,
        onOnlineProductClick = viewModel::pickOnline,
    )

    state.mealForm?.let { form ->
        PortionDialog(
            title = form.meal.meal.name,
            portion = form.portion,
            onPortionChange = viewModel::onMealPortionChange,
            mealType = form.mealType,
            onMealTypeChange = viewModel::onMealTypeChange,
            nutrition = form.nutrition,
            confirmLabel = "Dodaj do dziennika",
            onConfirm = viewModel::confirmAddMeal,
            onDismiss = viewModel::cancelAddMeal,
            label = "Porcja",
            hint = "Cały posiłek to ${DiaryFormat.grams(form.meal.totalGrams)}",
        )
    }
}

@Composable
internal fun AddProductContent(
    state: AddProductUiState,
    pickIngredient: Boolean,
    onBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onFilterChange: (ProductFilter) -> Unit,
    onProductClick: (Product) -> Unit,
    onToggleFavorite: (Product) -> Unit,
    onQuickAdd: ((Product) -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onScanClick: () -> Unit,
    onCreateProduct: (NewProductForm) -> Boolean,
    newProductPrefill: NewProductForm? = null,
    onPrefillShown: () -> Unit = {},
    onMealClick: (MealWithIngredients) -> Unit = {},
    onSearchOnline: () -> Unit = {},
    onOnlineProductClick: (Product) -> Unit = {},
) {
    // null = okno zamknięte; inaczej początkowe wartości (z wyszukiwarki albo skanera).
    var newProduct by remember { mutableStateOf<NewProductForm?>(null) }

    // Skaner nie znalazł produktu: od razu otwieramy formularz z jego kodem.
    LaunchedEffect(newProductPrefill) {
        if (newProductPrefill != null) {
            newProduct = newProductPrefill
            onPrefillShown()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            SearchField(
                query = state.query,
                onQueryChange = onQueryChange,
                placeholder = if (pickIngredient) "Szukaj składnika…" else "Szukaj produktu…",
                onBack = onBack,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onScanClick,
                // Tekst FAB-a nie trafia do drzewa dostępności, więc TalkBack dostaje opis wprost.
                modifier = Modifier.semantics { contentDescription = "Skanuj kod kreskowy" },
                icon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
                text = { Text("Skanuj kod") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            if (!state.isSearching) {
                item(key = "filters") {
                    FilterChips(selected = state.filter, onSelect = onFilterChange, showMeals = !pickIngredient)
                }
            }
            item(key = "header") {
                Text(
                    state.header,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                )
            }
            when {
                state.isLoading -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                state.isEmpty -> item(key = "empty") {
                    Text(
                        state.emptyMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                else -> {
                    // Przy wyszukiwaniu posiłki i produkty są w osobnych grupach.
                    val grouped = state.isSearching && state.meals.isNotEmpty()
                    if (grouped) item(key = "meals-header") { SubHeader("Moje posiłki") }
                    items(state.meals, key = { "meal-${it.meal.id}" }) { meal ->
                        MealRow(meal = meal, onClick = { onMealClick(meal) })
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                    if (grouped && state.products.isNotEmpty()) item(key = "products-header") { SubHeader("Produkty") }
                    items(state.products, key = { it.id }) { product ->
                        ProductRow(
                            product = product,
                            onClick = { onProductClick(product) },
                            onToggleFavorite = { onToggleFavorite(product) },
                            // Przy wyborze składnika „+” nie ma sensu: nic nie trafia do dziennika.
                            onQuickAdd = if (pickIngredient) null else onQuickAdd?.let { add -> { add(product) } },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
            if (state.isSearching) {
                onlineItems(state, onSearchOnline, onOnlineProductClick)
            }
            if (!state.showsMealsOnly) item(key = "new-product") {
                OutlinedButton(
                    onClick = { newProduct = NewProductForm(name = state.query.trim()) },
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(
                        if (state.isSearching) "Dodaj „${state.query.trim()}” jako nowy produkt" else "Dodaj własny produkt",
                        modifier = Modifier.padding(start = 8.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }

    newProduct?.let { initial ->
        NewProductDialog(
            initial = initial,
            onDismiss = { newProduct = null },
            onSave = { form ->
                val saved = onCreateProduct(form)
                if (saved) newProduct = null
                saved
            },
        )
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, placeholder: String, onBack: () -> Unit) {
    val focusManager = LocalFocusManager.current
    TextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        leadingIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wstecz")
            }
        },
        trailingIcon = {
            if (query.isEmpty()) {
                Icon(Icons.Filled.Search, contentDescription = null)
            } else {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Wyczyść")
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .height(56.dp),
    )
}

@Composable
private fun FilterChips(selected: ProductFilter, onSelect: (ProductFilter) -> Unit, showMeals: Boolean) {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProductFilter.entries.filter { showMeals || it != ProductFilter.MEALS }.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(filter.label) },
                leadingIcon = if (filter == selected) {
                    { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else {
                    null
                },
            )
        }
    }
}

/** Sekcja Open Food Facts pod wynikami z telefonu. */
private fun LazyListScope.onlineItems(
    state: AddProductUiState,
    onSearchOnline: () -> Unit,
    onProductClick: (Product) -> Unit,
) {
    val query = state.query.trim()
    when (val online = state.online) {
        OnlineState.Off -> if (state.canSearchOnline) item(key = "online-search") {
            OutlinedButton(onClick = onSearchOnline, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                Icon(Icons.Filled.TravelExplore, contentDescription = null)
                Text(
                    "Szukaj „$query” w Open Food Facts",
                    modifier = Modifier.padding(start = 8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        OnlineState.Loading -> item(key = "online-loading") {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Szukam w Open Food Facts…", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        is OnlineState.Results -> {
            item(key = "online-header") { SubHeader("Z Open Food Facts") }
            if (state.isSavingOnline) item(key = "online-saving") {
                LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            }
            if (online.products.isEmpty()) {
                item(key = "online-empty") {
                    OnlineMessage("Open Food Facts nie zna „$query”. Spróbuj innej nazwy albo dodaj produkt sam.")
                }
            }
            items(online.products, key = { "off-${it.barcode}" }) { product ->
                OnlineProductRow(product, enabled = !state.isSavingOnline, onClick = { onProductClick(product) })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
        }
        OnlineState.NoInternet -> item(key = "online-error") {
            OnlineMessage("Brak połączenia z internetem. Sprawdź sieć i spróbuj ponownie.", onRetry = onSearchOnline)
        }
        is OnlineState.Error -> item(key = "online-error") {
            OnlineMessage("Nie udało się przeszukać Open Food Facts: ${online.message}. Spróbuj za chwilę.", onRetry = onSearchOnline)
        }
    }
}

@Composable
private fun OnlineMessage(text: String, onRetry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (onRetry != null) {
            TextButton(onClick = onRetry) { Text("Spróbuj ponownie") }
        }
    }
}

/** Wynik z Open Food Facts: jeszcze nie w telefonie, więc bez gwiazdki. */
@Composable
private fun OnlineProductRow(product: Product, enabled: Boolean, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        enabled = enabled,
        leadingContent = {
            Icon(Icons.Outlined.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        },
        supportingContent = { Text(product.summary(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
    ) {
        Text(product.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SubHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
    )
}

/** Własny posiłek na liście; kliknięcie otwiera okno porcji. */
@Composable
private fun MealRow(meal: MealWithIngredients, onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        leadingContent = { Icon(Icons.Outlined.RestaurantMenu, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        supportingContent = {
            Text("${MealsFormat.ingredients(meal.ingredients.size)} • ${DiaryFormat.kcal(meal.totalNutrition.kcal)}")
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
    ) {
        Text(meal.meal.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ProductRow(
    product: Product,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onQuickAdd: (() -> Unit)? = null,
) {
    ListItem(
        onClick = onClick,
        supportingContent = { Text(product.summary(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            Row {
                // Jawne 48 dp: dwa przyciski obok siebie inaczej ściskają się do 40 dp.
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(48.dp)) {
                    if (product.isFavorite) {
                        Icon(Icons.Filled.Star, contentDescription = "Usuń z ulubionych", tint = MaterialTheme.colorScheme.primary)
                    } else {
                        Icon(Icons.Outlined.StarOutline, contentDescription = "Dodaj do ulubionych")
                    }
                }
                if (onQuickAdd != null) {
                    IconButton(onClick = onQuickAdd, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Filled.AddCircle,
                            contentDescription = "Dodaj szybko: ${product.name}",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
    ) {
        Text(product.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** „Piątnica • 61 kcal / 100 g” albo „89 kcal / 100 g”, gdy nie ma marki. */
private fun Product.summary(): String =
    listOfNotNull(brand?.takeIf { it.isNotBlank() }, "${kcal100.roundToInt()} kcal / 100 g").joinToString(" • ")

@Composable
private fun NewProductDialog(initial: NewProductForm, onDismiss: () -> Unit, onSave: (NewProductForm) -> Boolean) {
    var form by remember { mutableStateOf(initial) }
    var showErrors by remember { mutableStateOf(false) }
    fun errorOf(message: String?) = message.takeIf { showErrors }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nowy produkt") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (form.barcode.isNotBlank()) {
                    Text(
                        "Kod EAN: ${form.barcode}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                FormField("Nazwa", form.name, { form = form.copy(name = it) }, errorOf(form.nameError), text = true)
                FormField("Marka (opcjonalnie)", form.brand, { form = form.copy(brand = it) }, null, text = true)
                Text(
                    "Wartości na 100 g",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                FormField("Kalorie", form.kcal, { form = form.copy(kcal = it) }, errorOf(form.kcalError), suffix = "kcal")
                FormField("Białko", form.protein, { form = form.copy(protein = it) }, errorOf(form.proteinError), suffix = "g")
                FormField("Tłuszcze", form.fat, { form = form.copy(fat = it) }, errorOf(form.fatError), suffix = "g")
                FormField("Węglowodany", form.carbs, { form = form.copy(carbs = it) }, errorOf(form.carbsError), suffix = "g")
                errorOf(form.macrosError)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (!onSave(form)) showErrors = true }) { Text("Zapisz") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Anuluj") } },
    )
}

@Composable
private fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    suffix: String? = null,
    text: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(if (text) input.take(80) else input.filter { it.isDigit() || it == ',' || it == '.' }.take(6))
        },
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        singleLine = true,
        keyboardOptions = if (text) {
            KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next)
        } else {
            KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Preview(showBackground = true)
@Composable
private fun AddProductScreenPreview() {
    val products = listOf(
        Product(id = 1, name = "Jogurt naturalny", brand = "Piątnica", kcal100 = 61.0, protein100 = 4.3, fat100 = 3.0, carbs100 = 4.4, isFavorite = true),
        Product(id = 2, name = "Chleb żytni", brand = "Oskroba", kcal100 = 230.0, protein100 = 6.0, fat100 = 1.5, carbs100 = 45.0),
        Product(id = 3, name = "Banan", kcal100 = 89.0, protein100 = 1.1, fat100 = 0.3, carbs100 = 23.0),
    )
    LicznikKaloriiTheme {
        AddProductContent(
            state = AddProductUiState(products = products, isLoading = false),
            pickIngredient = false,
            onBack = {},
            onQueryChange = {},
            onFilterChange = {},
            onProductClick = {},
            onToggleFavorite = {},
            onScanClick = {},
            onCreateProduct = { true },
        )
    }
}
