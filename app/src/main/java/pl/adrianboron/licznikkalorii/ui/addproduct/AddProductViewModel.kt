package pl.adrianboron.licznikkalorii.ui.addproduct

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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.adrianboron.licznikkalorii.LicznikKaloriiApplication
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.ui.details.AddedToDiary
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.meals.AddMealForm
import pl.adrianboron.licznikkalorii.ui.navigation.Route

data class AddProductUiState(
    val query: String = "",
    val filter: ProductFilter = ProductFilter.RECENT,
    val products: List<Product> = emptyList(),
    /** Posiłki pasujące do filtra albo wyszukiwania (puste przy wyborze składnika). */
    val meals: List<MealWithIngredients> = emptyList(),
    val isLoading: Boolean = true,
    /** Otwarte okno porcji posiłku dodawanego do dziennika. */
    val mealForm: AddMealForm? = null,
) {
    val isSearching: Boolean get() = query.isNotBlank()
    val showsMealsOnly: Boolean get() = !isSearching && filter == ProductFilter.MEALS
    val isEmpty: Boolean get() = products.isEmpty() && meals.isEmpty()

    val header: String
        get() = when {
            isSearching -> "Wyniki wyszukiwania"
            filter == ProductFilter.RECENT -> "Ostatnio dodawane"
            filter == ProductFilter.FAVORITES -> "Ulubione"
            filter == ProductFilter.MEALS -> "Moje posiłki"
            else -> "Wszystkie produkty"
        }

    val emptyMessage: String
        get() = when {
            isSearching -> "Nie znaleziono „${query.trim()}”."
            filter == ProductFilter.RECENT -> "Nic jeszcze nie trafiło do dziennika. Wyszukaj produkt, zeskanuj kod albo dodaj własny."
            filter == ProductFilter.FAVORITES -> "Nie masz jeszcze ulubionych. Oznacz produkt gwiazdką."
            filter == ProductFilter.MEALS -> "Nie masz jeszcze posiłków. Złóż posiłek z kilku produktów w zakładce Posiłki."
            else -> "Nie ma jeszcze żadnych produktów. Zeskanuj kod albo dodaj własny."
        }
}

/** Zdarzenia jednorazowe: utworzony produkt albo posiłek dodany do dziennika. */
sealed interface AddProductEvent {
    data class ProductCreated(val productId: Long) : AddProductEvent
    data class MealAdded(val added: AddedToDiary) : AddProductEvent
}

/** Filtr, wyszukiwanie i okno posiłku razem, żeby zmieścić się w `combine`. */
private data class Controls(val query: String, val filter: ProductFilter, val mealForm: AddMealForm?)

class AddProductViewModel(
    private val products: ProductRepository,
    meals: MealRepository,
    private val diary: DiaryRepository,
    private val date: LocalDate,
    private val pickIngredient: Boolean,
    private val now: () -> LocalTime = LocalTime::now,
) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(ProductFilter.RECENT)
    private val mealForm = MutableStateFlow<AddMealForm?>(null)

    val state: StateFlow<AddProductUiState> = combine(
        combine(query, filter, mealForm, ::Controls),
        products.search(""),
        products.observeRecent(RECENT_LIMIT),
        if (pickIngredient) flowOf(emptyList()) else meals.observeAll(),
    ) { controls, all, recent, allMeals ->
        val (query, filter, form) = controls
        val searching = query.isNotBlank()
        val list = when {
            searching -> ProductSearch.search(all, query)
            filter == ProductFilter.RECENT -> recent
            filter == ProductFilter.FAVORITES -> all.filter { it.isFavorite }
            filter == ProductFilter.MEALS -> emptyList()
            else -> all
        }
        val mealList = when {
            searching -> allMeals.filter { ProductSearch.matchesText(it.meal.name, query) }
            filter == ProductFilter.MEALS -> allMeals
            else -> emptyList()
        }
        AddProductUiState(query = query, filter = filter, products = list, meals = mealList, isLoading = false, mealForm = form)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddProductUiState())

    private val _events = Channel<AddProductEvent>(Channel.BUFFERED)
    val events: Flow<AddProductEvent> = _events.receiveAsFlow()

    private var saving = false

    fun onQueryChange(value: String) = query.update { value }
    fun onFilterChange(value: ProductFilter) = filter.update { value }

    fun toggleFavorite(product: Product) {
        viewModelScope.launch { products.setFavorite(product.id, !product.isFavorite) }
    }

    /** Zapisuje nowy produkt. Zwraca `false`, gdy formularz ma błędy. */
    fun createProduct(form: NewProductForm): Boolean {
        val product = form.toProduct() ?: return false
        viewModelScope.launch {
            val id = products.save(product)
            _events.send(AddProductEvent.ProductCreated(id))
        }
        return true
    }

    fun startAddMeal(meal: MealWithIngredients) {
        if (meal.totalGrams <= 0.0) return
        mealForm.value = AddMealForm.wholeMeal(meal, MealType.forTime(now()))
    }

    fun onMealPortionChange(grams: String) = mealForm.update { it?.copy(portion = PortionForm(grams)) }

    fun onMealTypeChange(type: MealType) = mealForm.update { it?.copy(mealType = type) }

    fun cancelAddMeal() {
        mealForm.value = null
    }

    /** Dodaje posiłek do dnia otwartego w dzienniku. */
    fun confirmAddMeal() {
        val form = mealForm.value ?: return
        val grams = form.portion.gramsValue
        if (grams == null) {
            mealForm.value = form.copy(portion = form.portion.copy(showError = true))
            return
        }
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                val id = diary.addMeal(date, form.mealType, form.meal.meal.id, grams)
                mealForm.value = null
                _events.send(AddProductEvent.MealAdded(AddedToDiary(id, form.meal.meal.name, date)))
            } finally {
                saving = false
            }
        }
    }

    companion object {
        const val RECENT_LIMIT = 20

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LicznikKaloriiApplication).container
                val route = createSavedStateHandle().toRoute<Route.AddProduct>()
                AddProductViewModel(
                    products = container.productRepository,
                    meals = container.mealRepository,
                    diary = container.diaryRepository,
                    date = route.epochDay?.let(LocalDate::ofEpochDay) ?: LocalDate.now(),
                    pickIngredient = route.pickIngredient,
                )
            }
        }
    }
}
