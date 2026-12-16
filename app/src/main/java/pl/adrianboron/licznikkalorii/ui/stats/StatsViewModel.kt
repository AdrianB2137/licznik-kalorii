package pl.adrianboron.licznikkalorii.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import pl.adrianboron.licznikkalorii.LicznikKaloriiApplication
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.ProfileRepository
import pl.adrianboron.licznikkalorii.domain.StatsRange
import pl.adrianboron.licznikkalorii.domain.StatsSummary

data class StatsUiState(
    val range: StatsRange = StatsRange.WEEK,
    val summary: StatsSummary? = null,
) {
    val isLoading: Boolean get() = summary == null
}

class StatsViewModel(
    diary: DiaryRepository,
    profiles: ProfileRepository,
    private val clock: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val range = MutableStateFlow(StatsRange.WEEK)

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<StatsUiState> = range.flatMapLatest { range ->
        // Dzień liczymy przy każdej zmianie zakresu, żeby po północy nie pokazywać wczoraj jako dziś.
        val today = clock()
        combine(diary.observeDailyTotals(range.firstDay(today), today), profiles.profile) { totals, profile ->
            StatsUiState(range, StatsSummary.of(range, today, totals, profile?.dailyGoalKcal))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState(),
    )

    fun selectRange(newRange: StatsRange) {
        range.value = newRange
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LicznikKaloriiApplication).container
                StatsViewModel(container.diaryRepository, container.profileRepository)
            }
        }
    }
}
