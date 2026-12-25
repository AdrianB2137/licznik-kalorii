package pl.adrianboron.licznikkalorii.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale
import kotlin.math.roundToInt
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.ui.components.BackButton
import pl.adrianboron.licznikkalorii.ui.details.AddedToDiary
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.details.ProductDetailsUiState
import pl.adrianboron.licznikkalorii.ui.details.ProductDetailsViewModel
import pl.adrianboron.licznikkalorii.ui.diary.DiaryFormat
import pl.adrianboron.licznikkalorii.ui.theme.LicznikKaloriiTheme

private val polish: Locale = Locale.forLanguageTag("pl-PL")

/** 4. Szczegóły produktu. Po dodaniu do dziennika wywołuje [onAddedToDiary]. */
@Composable
fun ProductDetailsScreen(
    onBack: () -> Unit,
    onAddedToDiary: (AddedToDiary) -> Unit,
    viewModel: ProductDetailsViewModel = viewModel(factory = ProductDetailsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.added.collect(onAddedToDiary)
    }

    ProductDetailsContent(
        state = state,
        onBack = onBack,
        onToggleFavorite = viewModel::toggleFavorite,
        onGramsChange = viewModel::onGramsChange,
        onMealTypeChange = viewModel::onMealTypeChange,
        onAdd = viewModel::addToDiary,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProductDetailsContent(
    state: ProductDetailsUiState,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onGramsChange: (String) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onAdd: () -> Unit,
) {
    val product = state.product
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Szczegóły produktu") },
                navigationIcon = { BackButton(onBack) },
                actions = {
                    if (product != null) {
                        IconButton(onClick = onToggleFavorite) {
                            if (product.isFavorite) {
                                Icon(Icons.Filled.Star, "Usuń z ulubionych", tint = MaterialTheme.colorScheme.primary)
                            } else {
                                Icon(Icons.Outlined.StarOutline, "Dodaj do ulubionych")
                            }
                        }
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            product == null -> ScreenMessage("Nie ma takiego produktu.", Modifier.padding(padding))
            else -> DetailsBody(
                product = product,
                state = state,
                onGramsChange = onGramsChange,
                onMealTypeChange = onMealTypeChange,
                onAdd = onAdd,
                modifier = Modifier.padding(padding),
            )
        }
    }
}

@Composable
private fun DetailsBody(
    product: Product,
    state: ProductDetailsUiState,
    onGramsChange: (String) -> Unit,
    onMealTypeChange: (MealType) -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    val grams = state.portion.gramsValue

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(product.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            val subtitle = listOfNotNull(product.brand?.takeIf { it.isNotBlank() }, product.barcode?.let { "EAN $it" })
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle.joinToString(" • "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        NutritionTable(per100g = product.per100g, portion = state.portionNutrition, grams = grams)

        OutlinedTextField(
            value = state.portion.grams,
            onValueChange = { text -> onGramsChange(text.filter { it.isDigit() || it == ',' || it == '.' }.take(6)) },
            label = { Text("Ilość") },
            suffix = { Text("g") },
            isError = state.portion.visibleError != null,
            supportingText = state.portion.visibleError?.let { { Text(it) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Posiłek", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                MealType.entries.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = type == state.mealType,
                        onClick = { onMealTypeChange(type) },
                        shape = SegmentedButtonDefaults.itemShape(index, MealType.entries.size),
                        label = { Text(type.shortLabel, maxLines = 1) },
                    )
                }
            }
        }

        state.portionNutrition?.let { portion ->
            Text(
                "Razem: ${portion.kcal.roundToInt()} kcal • B ${portion.protein.oneDecimal()} g • " +
                    "T ${portion.fat.oneDecimal()} g • W ${portion.carbs.oneDecimal()} g",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().height(48.dp)) {
            Text("Dodaj do dziennika")
        }
    }
}

/** Tabela wartości: kolumna na 100 g i kolumna dla wpisanej ilości. */
@Composable
private fun NutritionTable(per100g: Nutrition, portion: Nutrition?, grams: Double?) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            NutritionRow(
                label = "Wartości odżywcze",
                per100 = "100 g",
                portion = grams?.let { DiaryFormat.grams(it) } ?: "—",
                header = true,
            )
            val rows = listOf(
                Triple("Energia", per100g.kcal, portion?.kcal) to "kcal",
                Triple("Białko", per100g.protein, portion?.protein) to "g",
                Triple("Tłuszcze", per100g.fat, portion?.fat) to "g",
                Triple("Węglowodany", per100g.carbs, portion?.carbs) to "g",
            )
            rows.forEach { (values, unit) ->
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                val (label, per100, part) = values
                NutritionRow(
                    label = label,
                    per100 = per100.withUnit(unit),
                    portion = part?.withUnit(unit) ?: "—",
                )
            }
        }
    }
}

@Composable
private fun NutritionRow(label: String, per100: String, portion: String, header: Boolean = false) {
    val style = if (header) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium
    val weight = if (header) FontWeight.SemiBold else FontWeight.Normal
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = style, fontWeight = weight, modifier = Modifier.weight(1f))
        Text(per100, style = style, textAlign = TextAlign.End, modifier = Modifier.width(84.dp))
        Text(portion, style = style, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, modifier = Modifier.width(96.dp))
    }
}

@Composable
private fun ScreenMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

private fun Double.oneDecimal(): String = String.format(polish, "%.1f", this)

private fun Double.withUnit(unit: String): String =
    if (unit == "kcal") "${roundToInt()} kcal" else "${oneDecimal()} g"

@Preview(showBackground = true)
@Composable
private fun ProductDetailsScreenPreview() {
    val product = Product(
        id = 1, barcode = "5900820000011", name = "Jogurt naturalny", brand = "Piątnica",
        kcal100 = 61.0, protein100 = 4.5, fat100 = 3.0, carbs100 = 6.0,
    )
    LicznikKaloriiTheme {
        ProductDetailsContent(
            state = ProductDetailsUiState(product = product, portion = PortionForm("150"), mealType = MealType.LUNCH, isLoading = false),
            onBack = {},
            onToggleFavorite = {},
            onGramsChange = {},
            onMealTypeChange = {},
            onAdd = {},
        )
    }
}
