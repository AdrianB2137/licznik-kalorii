package pl.adrianboron.licznikkalorii.ui.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.adrianboron.licznikkalorii.LicznikKaloriiApplication
import pl.adrianboron.licznikkalorii.data.local.entity.Meal
import pl.adrianboron.licznikkalorii.data.local.entity.MealIngredient
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.domain.sum
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.navigation.Route

/** Składnik w formularzu. [key] odróżnia wiersze, bo ten sam produkt może być dwa razy. */
data class IngredientRow(val key: Long, val product: Product, val grams: Double) {
    val nutrition: Nutrition get() = product.nutritionFor(grams)
}

/** Okno zmiany gramatury składnika. */
data class GramsEdit(val key: Long, val productName: String, val portion: PortionForm)

data class NewMealUiState(
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val name: String = "",
    val ingredients: List<IngredientRow> = emptyList(),
    val gramsEdit: GramsEdit? = null,
    /** Błędy pokazujemy dopiero po pierwszej próbie zapisu. */
    val showErrors: Boolean = false,
    val isDirty: Boolean = false,
) {
    val total: Nutrition get() = ingredients.map { it.nutrition }.sum()

    val nameError: String? get() = if (name.isBlank()) "Podaj nazwę posiłku" else null
    val ingredientsError: String? get() = if (ingredients.isEmpty()) "Dodaj co najmniej jeden składnik" else null

    val visibleNameError: String? get() = nameError.takeIf { showErrors }
    val visibleIngredientsError: String? get() = ingredientsError.takeIf { showErrors }
}

class NewMealViewModel(
    private val mealId: Long?,
    private val meals: MealRepository,
    private val products: ProductRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(NewMealUiState(isEditing = mealId != null, isLoading = mealId != null))
    val state: StateFlow<NewMealUiState> = _state.asStateFlow()

    private val _saved = Channel<Long>(Channel.BUFFERED)

    /** Posiłek zapisany: czas wrócić do listy. */
    val saved: Flow<Long> = _saved.receiveAsFlow()

    private var nextKey = 1L
    private var saving = false

    init {
        if (mealId != null) {
            viewModelScope.launch {
                val meal = meals.observe(mealId).first()
                _state.update { state ->
                    state.copy(
                        isLoading = false,
                        name = meal?.meal?.name.orEmpty(),
                        ingredients = meal?.ingredients.orEmpty().map { IngredientRow(nextKey++, it.product, it.ingredient.grams) },
                    )
                }
            }
        }
    }

    fun onNameChange(name: String) = _state.update { it.copy(name = name.take(MAX_NAME), isDirty = true) }

    /** Produkt wybrany na ekranie „Dodaj produkt”: dodaje 100 g i od razu pyta o ilość. */
    fun addIngredient(productId: Long) {
        viewModelScope.launch {
            val product = products.get(productId) ?: return@launch
            val row = IngredientRow(nextKey++, product, DEFAULT_GRAMS)
            _state.update {
                it.copy(
                    ingredients = it.ingredients + row,
                    gramsEdit = GramsEdit(row.key, product.name, PortionForm(MealsFormat.gramsInput(row.grams))),
                    isDirty = true,
                )
            }
        }
    }

    fun editGrams(key: Long) = _state.update { state ->
        val row = state.ingredients.find { it.key == key } ?: return@update state
        state.copy(gramsEdit = GramsEdit(key, row.product.name, PortionForm(MealsFormat.gramsInput(row.grams))))
    }

    fun onGramsChange(text: String) = _state.update { state ->
        state.copy(gramsEdit = state.gramsEdit?.copy(portion = PortionForm(text)))
    }

    fun cancelGramsEdit() = _state.update { it.copy(gramsEdit = null) }

    fun confirmGrams() = _state.update { state ->
        val edit = state.gramsEdit ?: return@update state
        val grams = edit.portion.gramsValue
            ?: return@update state.copy(gramsEdit = edit.copy(portion = edit.portion.copy(showError = true)))
        state.copy(
            ingredients = state.ingredients.map { if (it.key == edit.key) it.copy(grams = grams) else it },
            gramsEdit = null,
            isDirty = true,
        )
    }

    fun removeIngredient(key: Long) = _state.update { state ->
        state.copy(ingredients = state.ingredients.filterNot { it.key == key }, isDirty = true)
    }

    fun save() {
        val state = _state.value
        if (state.nameError != null || state.ingredientsError != null) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        if (saving || state.isLoading) return
        saving = true
        viewModelScope.launch {
            try {
                val id = meals.save(
                    Meal(id = mealId ?: 0, name = state.name),
                    state.ingredients.map { MealIngredient(mealId = 0, productId = it.product.id, grams = it.grams) },
                )
                _state.update { it.copy(isDirty = false) }
                _saved.send(id)
            } finally {
                saving = false
            }
        }
    }

    companion object {
        const val DEFAULT_GRAMS = 100.0
        const val MAX_NAME = 60

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LicznikKaloriiApplication).container
                val route = createSavedStateHandle().toRoute<Route.NewMeal>()
                NewMealViewModel(route.mealId, container.mealRepository, container.productRepository)
            }
        }
    }
}
