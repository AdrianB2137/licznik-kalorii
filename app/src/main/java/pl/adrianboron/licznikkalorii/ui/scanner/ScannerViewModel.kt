package pl.adrianboron.licznikkalorii.ui.scanner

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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pl.adrianboron.licznikkalorii.LicznikKaloriiApplication
import pl.adrianboron.licznikkalorii.data.repository.BarcodeRepository
import pl.adrianboron.licznikkalorii.data.repository.BarcodeResult

/** Problem po odczytaniu kodu, pokazywany w oknie dialogowym. */
sealed interface ScannerProblem {
    val barcode: String

    /** Czy da się spróbować jeszcze raz (błąd sieci), czy dodać produkt ręcznie. */
    val canRetry: Boolean get() = this is NoInternet || this is ServerError

    data class NotFound(override val barcode: String) : ScannerProblem
    data class MissingNutrition(override val barcode: String, val name: String, val brand: String?) : ScannerProblem
    data class NoInternet(override val barcode: String) : ScannerProblem
    data class ServerError(override val barcode: String, val message: String) : ScannerProblem
}

/** Okno ręcznego wpisania kodu; [error] pokazuje się dopiero po „Szukaj”. */
data class ManualEntry(val code: String = "", val error: String? = null)

data class ScannerUiState(
    val isLoading: Boolean = false,
    val problem: ScannerProblem? = null,
    val manualEntry: ManualEntry? = null,
    /** Produkt znaleziony: ekran właśnie się zamyka i nie przyjmuje kolejnych kodów. */
    val isFinished: Boolean = false,
) {
    /** Aparat ignoruje kody, gdy trwa pobieranie, otwarte jest okno albo produkt już znaleziono. */
    val acceptsScans: Boolean get() = !isLoading && !isFinished && problem == null && manualEntry == null
}

/** Dane do formularza nowego produktu, gdy produktu nie ma w Open Food Facts. */
data class ManualProduct(val barcode: String, val name: String = "", val brand: String = "")

class ScannerViewModel(private val lookup: suspend (String) -> BarcodeResult) : ViewModel() {
    private val _state = MutableStateFlow(ScannerUiState())
    val state: StateFlow<ScannerUiState> = _state.asStateFlow()

    private val _found = Channel<Long>(Channel.BUFFERED)

    /** Identyfikator znalezionego produktu: czas przejść do szczegółów. */
    val found: Flow<Long> = _found.receiveAsFlow()

    /**
     * Kod, dla którego zamknięto okno „nie znaleziono”. Aparat widzi go dalej
     * kilka razy na sekundę, więc bez tego okno otwierałoby się w kółko.
     */
    private var dismissedBarcode: String? = null

    /** Kod odczytany przez aparat. */
    fun onScanned(raw: String) {
        if (!_state.value.acceptsScans) return
        val barcode = BarcodeRepository.normalize(raw) ?: return
        if (barcode == dismissedBarcode) return
        search(barcode)
    }

    fun openManualEntry() = _state.update { it.copy(manualEntry = ManualEntry()) }

    fun closeManualEntry() = _state.update { it.copy(manualEntry = null) }

    fun onManualCodeChange(code: String) =
        _state.update { it.copy(manualEntry = ManualEntry(code.filter { c -> c.isDigit() }.take(14))) }

    fun submitManualEntry() {
        val entry = _state.value.manualEntry ?: return
        val barcode = BarcodeRepository.normalize(entry.code)
        if (barcode == null) {
            _state.update { it.copy(manualEntry = entry.copy(error = "Kod EAN ma od 8 do 14 cyfr")) }
            return
        }
        _state.update { it.copy(manualEntry = null) }
        search(barcode)
    }

    fun retry() {
        val problem = _state.value.problem ?: return
        _state.update { it.copy(problem = null) }
        search(problem.barcode)
    }

    fun dismissProblem() {
        dismissedBarcode = _state.value.problem?.barcode
        _state.update { it.copy(problem = null) }
    }

    /** Dane do ręcznego dodania produktu, którego nie znaleziono. */
    fun manualProduct(): ManualProduct? = when (val problem = _state.value.problem) {
        is ScannerProblem.MissingNutrition -> ManualProduct(problem.barcode, problem.name, problem.brand.orEmpty())
        is ScannerProblem.NotFound -> ManualProduct(problem.barcode)
        else -> null
    }

    private fun search(barcode: String) {
        if (_state.value.isLoading || _state.value.isFinished) return
        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            val problem = when (val result = lookup(barcode)) {
                is BarcodeResult.Found -> {
                    // Aparat działa jeszcze w czasie animacji przejścia i widzi ten sam kod.
                    _state.update { it.copy(isFinished = true) }
                    _found.send(result.productId)
                    null
                }
                BarcodeResult.InvalidBarcode, BarcodeResult.NotFound -> ScannerProblem.NotFound(barcode)
                is BarcodeResult.MissingNutrition -> ScannerProblem.MissingNutrition(barcode, result.name, result.brand)
                BarcodeResult.NoInternet -> ScannerProblem.NoInternet(barcode)
                is BarcodeResult.ServerError -> ScannerProblem.ServerError(barcode, result.message)
            }
            _state.update { it.copy(isLoading = false, problem = problem) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LicznikKaloriiApplication).container
                ScannerViewModel(container.barcodeRepository::lookup)
            }
        }
    }
}
