package pl.adrianboron.licznikkalorii.ui.addproduct

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository

data class AddProductUiState(
    val query: String = "",
    val filter: ProductFilter = ProductFilter.RECENT,
    val products: List<Product> = emptyList(),
    val isLoading: Boolean = true,
) {
    val isSearching: Boolean get() = query.isNotBlank()

    val header: String
        get() = when {
            isSearching -> "Wyniki wyszukiwania"
            filter == ProductFilter.RECENT -> "Ostatnio dodawane"
            filter == ProductFilter.FAVORITES -> "Ulubione"
            else -> "Wszystkie produkty"
        }

    val emptyMessage: String
        get() = when {
            isSearching -> "Nie znaleziono „${query.trim()}”."
            filter == ProductFilter.RECENT -> "Nic jeszcze nie trafiło do dziennika. Wyszukaj produkt, zeskanuj kod albo dodaj własny."
            filter == ProductFilter.FAVORITES -> "Nie masz jeszcze ulubionych. Oznacz produkt gwiazdką."
            else -> "Nie ma jeszcze żadnych produktów. Zeskanuj kod albo dodaj własny."
        }
}

/** Zdarzenia jednorazowe: wybrany albo właśnie utworzony produkt. */
sealed interface AddProductEvent {
    data class ProductCreated(val productId: Long) : AddProductEvent
}

class AddProductViewModel(private val products: ProductRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(ProductFilter.RECENT)

    val state: StateFlow<AddProductUiState> = combine(
        query,
        filter,
        products.search(""),
        products.observeRecent(RECENT_LIMIT),
    ) { query, filter, all, recent ->
        val list = when {
            query.isNotBlank() -> ProductSearch.search(all, query)
            filter == ProductFilter.RECENT -> recent
            filter == ProductFilter.FAVORITES -> all.filter { it.isFavorite }
            else -> all
        }
        AddProductUiState(query = query, filter = filter, products = list, isLoading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddProductUiState())

    private val _events = Channel<AddProductEvent>(Channel.BUFFERED)
    val events: Flow<AddProductEvent> = _events.receiveAsFlow()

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

    companion object {
        const val RECENT_LIMIT = 20

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LicznikKaloriiApplication).container
                AddProductViewModel(container.productRepository)
            }
        }
    }
}
