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

data class DiaryUiState(
    val date: LocalDate,
    val today: LocalDate,
    val day: DiaryDay = DiaryDay.empty(date),
    /** `null`, dopóki użytkownik nie uzupełni profilu. */
    val goalKcal: Int? = null,
    val isLoading: Boolean = true,
) {
    val title: String get() = DiaryFormat.dateTitle(date, today)
    val macroGoals: MacroGoals? get() = goalKcal?.let(MacroGoals::forGoal)
    val eatenKcal: Double get() = day.total.kcal
    val isEmpty: Boolean get() = day.sections.all { it.entries.isEmpty() }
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
    private val selectedDate = MutableStateFlow(clock())

    val state: StateFlow<DiaryUiState> = combine(
        selectedDate.flatMapLatest { diary.observeDay(it) },
        profiles.profile,
    ) { day, profile ->
        DiaryUiState(
            date = day.date,
            today = clock(),
            day = day,
            goalKcal = profile?.dailyGoalKcal,
            isLoading = false,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DiaryUiState(date = selectedDate.value, today = clock()),
    )

    private val _messages = Channel<DiaryMessage>(Channel.BUFFERED)
    val messages: Flow<DiaryMessage> = _messages.receiveAsFlow()

    fun previousDay() = selectedDate.update { it.minusDays(1) }
    fun nextDay() = selectedDate.update { it.plusDays(1) }
    fun selectDate(date: LocalDate) = selectedDate.update { date }
    fun goToToday() = selectedDate.update { clock() }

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
