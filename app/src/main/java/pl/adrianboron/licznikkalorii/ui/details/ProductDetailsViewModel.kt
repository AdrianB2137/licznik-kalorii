package pl.adrianboron.licznikkalorii.ui.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.adrianboron.licznikkalorii.LicznikKaloriiApplication
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.ui.navigation.Route

/** Gramatura wpisana przez użytkownika. */
data class PortionForm(val grams: String = "100", val showError: Boolean = false) {
    val gramsValue: Double? get() = grams.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && it <= MAX_GRAMS }
    val error: String? get() = if (gramsValue == null) "Podaj ilość od 1 do 5000 g" else null

    /** Błąd widać od razu przy złej wartości, a przy pustym polu dopiero po próbie dodania. */
    val visibleError: String? get() = error.takeIf { showError || grams.isNotBlank() }

    companion object {
        const val MAX_GRAMS = 5000.0
    }
}

data class ProductDetailsUiState(
    val product: Product? = null,
    val portion: PortionForm = PortionForm(),
    val mealType: MealType = MealType.SNACK,
    val isLoading: Boolean = true,
) {
    val notFound: Boolean get() = !isLoading && product == null

    /** Wartości dla wpisanej ilości albo `null`, gdy ilość jest błędna. */
    val portionNutrition: Nutrition? get() = portion.gramsValue?.let { product?.nutritionFor(it) }
}

/** Produkt trafił do dziennika: [entryId] pozwala go cofnąć. */
data class AddedToDiary(val entryId: Long, val name: String, val date: LocalDate)

class ProductDetailsViewModel(
    private val productId: Long,
    private val date: LocalDate,
    private val products: ProductRepository,
    private val diary: DiaryRepository,
    now: LocalTime = LocalTime.now(),
) : ViewModel() {
    private val portion = MutableStateFlow(PortionForm())
    private val mealType = MutableStateFlow(MealType.forTime(now))

    val state: StateFlow<ProductDetailsUiState> = combine(
        products.observe(productId),
        portion,
        mealType,
    ) { product, portion, mealType ->
        ProductDetailsUiState(product = product, portion = portion, mealType = mealType, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProductDetailsUiState(mealType = mealType.value))

    private val _added = Channel<AddedToDiary>(Channel.BUFFERED)
    val added: Flow<AddedToDiary> = _added.receiveAsFlow()

    private var saving = false

    fun onGramsChange(value: String) = portion.update { it.copy(grams = value) }
    fun onMealTypeChange(value: MealType) = mealType.update { value }

    fun toggleFavorite() {
        val product = state.value.product ?: return
        viewModelScope.launch { products.setFavorite(product.id, !product.isFavorite) }
    }

    fun addToDiary() {
        val current = state.value
        val product = current.product ?: return
        val grams = current.portion.gramsValue
        if (grams == null) {
            portion.update { it.copy(showError = true) }
            return
        }
        if (saving) return // podwójne kliknięcie nie doda produktu dwa razy
        saving = true
        viewModelScope.launch {
            val entryId = diary.addProduct(date, current.mealType, product.id, grams)
            _added.send(AddedToDiary(entryId, product.name, date))
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LicznikKaloriiApplication).container
                val route = createSavedStateHandle().toRoute<Route.ProductDetails>()
                ProductDetailsViewModel(
                    productId = route.productId,
                    date = route.epochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now(),
                    products = container.productRepository,
                    diary = container.diaryRepository,
                )
            }
        }
    }
}
