package pl.adrianboron.licznikkalorii.ui.diary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.adrianboron.licznikkalorii.LicznikKaloriiApplication
import pl.adrianboron.licznikkalorii.data.local.entity.DiaryEntry
import pl.adrianboron.licznikkalorii.data.repository.DiaryDay
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.ProfileRepository
import pl.adrianboron.licznikkalorii.domain.MacroGoals
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.ui.details.PortionForm
import pl.adrianboron.licznikkalorii.ui.meals.MealsFormat

data class DiaryUiState(
    val date: LocalDate,
    val today: LocalDate,
    val day: DiaryDay = DiaryDay.empty(date),
    /** `null`, dopóki użytkownik nie uzupełni profilu. */
    val goalKcal: Int? = null,
    val isLoading: Boolean = true,
    /** Otwarte okno edycji wpisu. */
    val edit: EntryEdit? = null,
) {
    val isToday: Boolean get() = date == today
    val title: String get() = DiaryFormat.dateTitle(date, today)
    val macroGoals: MacroGoals? get() = goalKcal?.let(MacroGoals::forGoal)
    val eatenKcal: Double get() = day.total.kcal
    val isEmpty: Boolean get() = day.sections.all { it.entries.isEmpty() }
}

/**
 * Edycja wpisu: nowa gramatura i pora posiłku. Wartości na 100 g zostają z
 * wpisu (zapamiętane przy dodaniu), więc późniejsza zmiana produktu nie ma wpływu.
 */
data class EntryEdit(val entry: DiaryEntry, val portion: PortionForm, val mealType: MealType) {
    val nutrition: Nutrition? get() = portion.gramsValue?.let { entry.withGrams(it).nutrition }

    /** Zmieniony wpis albo `null`, gdy ilość jest błędna. */
    fun edited(): DiaryEntry? = portion.gramsValue?.let { entry.withGrams(it).copy(mealType = mealType) }

    companion object {
        fun of(entry: DiaryEntry) = EntryEdit(entry, PortionForm(MealsFormat.gramsInput(entry.grams)), entry.mealType)
    }
}

/** Wpis dodany na innym ekranie, o którym dziennik ma powiedzieć. */
data class AddedEntry(val id: Long, val name: String)

/** Komunikat do snackbara; [undo] jest akcją „Cofnij”. */
data class DiaryMessage(val text: String, val undo: (() -> Unit)? = null)

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModel(
    private val diary: DiaryRepository,
    profiles: ProfileRepository,
    private val clock: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val today = MutableStateFlow(clock())
    private val selectedDate = MutableStateFlow(today.value)
    private val edit = MutableStateFlow<EntryEdit?>(null)

    val state: StateFlow<DiaryUiState> = combine(
        selectedDate.flatMapLatest { diary.observeDay(it) },
        profiles.profile,
        edit,
        today,
    ) { day, profile, edit, today ->
        DiaryUiState(
            date = day.date,
            today = today,
            day = day,
            goalKcal = profile?.dailyGoalKcal,
            isLoading = false,
            edit = edit,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DiaryUiState(date = selectedDate.value, today = today.value),
    )

    private val _messages = Channel<DiaryMessage>(Channel.BUFFERED)
    val messages: Flow<DiaryMessage> = _messages.receiveAsFlow()

    fun previousDay() = selectedDate.update { it.minusDays(1) }
    fun nextDay() = selectedDate.update { it.plusDays(1) }
    fun selectDate(date: LocalDate) = selectedDate.update { date }

    /** „Wróć do dzisiaj”, widoczne przy innym dniu. */
    fun goToToday() {
        refreshToday()
        selectedDate.value = today.value
    }

    /**
     * Sprawdza, czy zaczął się nowy dzień (np. aplikacja została na noc w tle).
     * Dziennik otwarty na dzisiaj przechodzi wtedy na nowy dzień, żeby jedzenie
     * nie trafiało do wczoraj; inny dzień, wybrany przez użytkownika, zostaje.
     */
    fun refreshToday() {
        val now = clock()
        val previous = today.value
        if (now == previous) return
        today.value = now
        selectedDate.update { if (it == previous) now else it }
    }

    /** Pokazuje „Dodano” z możliwością cofnięcia (usuwa ten wpis). */
    fun showAdded(added: AddedEntry) {
        viewModelScope.launch {
            _messages.send(
                DiaryMessage("Dodano: ${added.name}") {
                    viewModelScope.launch { diary.delete(added.id) }
                },
            )
        }
    }

    fun startEdit(entry: DiaryEntry) {
        edit.value = EntryEdit.of(entry)
    }

    fun onEditGramsChange(grams: String) = edit.update { it?.copy(portion = PortionForm(grams)) }

    fun onEditMealTypeChange(type: MealType) = edit.update { it?.copy(mealType = type) }

    fun cancelEdit() {
        edit.value = null
    }

    fun confirmEdit() {
        val current = edit.value ?: return
        val updated = current.edited()
        if (updated == null) {
            edit.value = current.copy(portion = current.portion.copy(showError = true))
            return
        }
        edit.value = null
        if (updated == current.entry) return
        viewModelScope.launch {
            diary.update(updated)
            _messages.send(
                DiaryMessage("Zmieniono: ${updated.name}") {
                    viewModelScope.launch { diary.update(current.entry) }
                },
            )
        }
    }

    /** „Kopiuj z poprzedniego dnia” w menu pory posiłku. */
    fun copyFromPreviousDay(mealType: MealType) {
        val date = selectedDate.value
        val previous = date.minusDays(1)
        viewModelScope.launch {
            val ids = diary.copyMeal(from = previous, to = date, mealType = mealType)
            val message = if (ids.isEmpty()) {
                DiaryMessage(DiaryFormat.nothingToCopy(mealType, previous, clock()))
            } else {
                DiaryMessage(DiaryFormat.copied(ids.size)) {
                    viewModelScope.launch { diary.deleteAll(ids) }
                }
            }
            _messages.send(message)
        }
    }

    fun delete(entry: DiaryEntry) {
        viewModelScope.launch {
            diary.delete(entry.id)
            _messages.send(
                DiaryMessage("Usunięto: ${entry.name}") {
                    viewModelScope.launch { diary.restore(entry) }
                },
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LicznikKaloriiApplication).container
                DiaryViewModel(container.diaryRepository, container.profileRepository)
            }
        }
    }
}
