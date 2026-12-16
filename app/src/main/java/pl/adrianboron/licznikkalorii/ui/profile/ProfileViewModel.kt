package pl.adrianboron.licznikkalorii.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import pl.adrianboron.licznikkalorii.data.repository.ProfileRepository
import pl.adrianboron.licznikkalorii.domain.ActivityLevel
import pl.adrianboron.licznikkalorii.domain.Sex

data class ProfileUiState(
    val form: ProfileForm = ProfileForm(),
    /** Błędy pokazujemy dopiero po pierwszej próbie zapisu. */
    val showErrors: Boolean = false,
    val isLoading: Boolean = true,
)

class ProfileViewModel(private val repository: ProfileRepository) : ViewModel() {
    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)

    /** Jednorazowe komunikaty do snackbara. */
    val messages: Flow<String> = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            val saved = repository.profile.first()
            _state.update {
                it.copy(form = saved?.let(ProfileForm::from) ?: it.form, isLoading = false)
            }
        }
    }

    fun onWeightChange(value: String) = updateForm { copy(weight = value) }
    fun onHeightChange(value: String) = updateForm { copy(height = value) }
    fun onAgeChange(value: String) = updateForm { copy(age = value) }
    fun onSexChange(value: Sex) = updateForm { copy(sex = value) }
    fun onActivityChange(value: ActivityLevel) = updateForm { copy(activity = value) }
    fun onGoalChange(value: String) = updateForm { withManualGoal(value) }
    fun onUseCalculatedGoal() = updateForm { withCalculatedGoal() }

    fun save() {
        val profile = _state.value.form.toProfile()
        if (profile == null) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        viewModelScope.launch {
            repository.save(profile)
            _state.update { it.copy(form = ProfileForm.from(profile), showErrors = false) }
            _messages.send("Zapisano. Dzienny cel: ${profile.dailyGoalKcal} kcal")
        }
    }

    private fun updateForm(change: ProfileForm.() -> ProfileForm) {
        _state.update { it.copy(form = it.form.change()) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as LicznikKaloriiApplication
                ProfileViewModel(app.container.profileRepository)
            }
        }
    }
}
