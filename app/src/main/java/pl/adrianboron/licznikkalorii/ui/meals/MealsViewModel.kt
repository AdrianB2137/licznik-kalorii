package pl.adrianboron.licznikkalorii.ui.meals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import pl.adrianboron.licznikkalorii.data.local.entity.MealWithIngredients
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.diary.DiaryMessage

/**
 * Okno „Dodaj do dziennika” dla posiłku. Domyślnie cały posiłek
 * (suma gramatur składników), ale można wpisać mniejszą lub większą porcję.
 */
data class AddMealForm(
    val meal: MealWithIngredients,
    val portion: PortionForm,
    val mealType: MealType,
) {
    val nutrition: Nutrition? get() = portion.gramsValue?.let(meal::nutritionFor)

    companion object {
        fun wholeMeal(meal: MealWithIngredients, mealType: MealType) =
            AddMealForm(meal, PortionForm(MealsFormat.gramsInput(meal.totalGrams)), mealType)
    }
}

data class MealsUiState(
    val meals: List<MealWithIngredients> = emptyList(),
    val isLoading: Boolean = true,
    val addForm: AddMealForm? = null,
    /** Posiłek czekający na potwierdzenie usunięcia. */
    val deleteCandidate: MealWithIngredients? = null,
)

class MealsViewModel(
    private val meals: MealRepository,
    private val diary: DiaryRepository,
    private val today: () -> LocalDate = LocalDate::now,
    private val now: () -> LocalTime = LocalTime::now,
) : ViewModel() {
    private val addForm = MutableStateFlow<AddMealForm?>(null)
    private val deleteCandidate = MutableStateFlow<MealWithIngredients?>(null)

    val state: StateFlow<MealsUiState> = combine(meals.observeAll(), addForm, deleteCandidate) { list, form, toDelete ->
        MealsUiState(meals = list, isLoading = false, addForm = form, deleteCandidate = toDelete)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MealsUiState())

    private val _messages = Channel<DiaryMessage>(Channel.BUFFERED)
    val messages: Flow<DiaryMessage> = _messages.receiveAsFlow()

    private var saving = false

    fun startAddToDiary(meal: MealWithIngredients) {
        if (meal.totalGrams <= 0.0) return
        addForm.value = AddMealForm.wholeMeal(meal, MealType.forTime(now()))
    }

    fun onPortionChange(grams: String) = addForm.update { it?.copy(portion = PortionForm(grams)) }

    fun onMealTypeChange(type: MealType) = addForm.update { it?.copy(mealType = type) }

    fun cancelAddToDiary() {
        addForm.value = null
    }

    fun confirmAddToDiary() {
        val form = addForm.value ?: return
        val grams = form.portion.gramsValue
        if (grams == null) {
            addForm.value = form.copy(portion = form.portion.copy(showError = true))
            return
        }
        if (saving) return
        saving = true
        viewModelScope.launch {
            try {
                val entryId = diary.addMeal(today(), form.mealType, form.meal.meal.id, grams)
                addForm.value = null
                _messages.send(
                    DiaryMessage("Dodano do dziennika: ${form.meal.meal.name}") {
                        viewModelScope.launch { diary.delete(entryId) }
                    },
                )
            } finally {
                saving = false
            }
        }
    }

    fun askDelete(meal: MealWithIngredients) {
        deleteCandidate.value = meal
    }

    fun cancelDelete() {
        deleteCandidate.value = null
    }

    fun confirmDelete() {
        val meal = deleteCandidate.value ?: return
        deleteCandidate.value = null
        viewModelScope.launch {
            meals.delete(meal.meal.id)
            _messages.send(
                DiaryMessage("Usunięto: ${meal.meal.name}") {
                    viewModelScope.launch { meals.restore(meal.meal.id) }
                },
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LicznikKaloriiApplication).container
                MealsViewModel(container.mealRepository, container.diaryRepository)
            }
        }
    }
}
