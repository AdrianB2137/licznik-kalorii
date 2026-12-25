package pl.adrianboron.licznikkalorii.data.repository

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerializationException
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.remote.OffProductMapper
import pl.adrianboron.licznikkalorii.data.remote.OpenFoodFactsSearchApi

/** Wynik wyszukiwania po nazwie w Open Food Facts. */
sealed interface OnlineSearchResult {
    /** Produkty z kaloriami; jeszcze niezapisane w bazie (`id = 0`). */
    data class Found(val products: List<Product>) : OnlineSearchResult
    data object NoInternet : OnlineSearchResult
    data class ServerError(val message: String) : OnlineSearchResult
}

/**
 * Szuka produktów po nazwie w Open Food Facts. Wyniki nie trafiają do bazy,
 * dopóki użytkownik żadnego nie wybierze ([save]).
 */
class OnlineSearchRepository(
    private val products: ProductRepository,
    private val api: OpenFoodFactsSearchApi,
) {
    suspend fun search(query: String): OnlineSearchResult {
        val terms = searchTerms(query)
        if (terms.isEmpty()) return OnlineSearchResult.Found(emptyList())
        var attempt = 1
        while (true) {
            val response = try {
                api.search(terms)
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                return OnlineSearchResult.NoInternet
            } catch (e: SerializationException) {
                return OnlineSearchResult.ServerError("nieczytelna odpowiedź serwera")
            }
            val body = response.body()
            if (response.isSuccessful && body != null) {
                return OnlineSearchResult.Found(OffProductMapper.mapSearch(body))
            }
            // Wyszukiwarka OFF bywa chwilowo przeciążona; jedna powtórka zwykle wystarcza.
            if (response.code() in BUSY_CODES && attempt < MAX_ATTEMPTS) {
                attempt++
                delay(RETRY_DELAY_MS)
                continue
            }
            val message = if (response.code() in BUSY_CODES) "serwer jest przeciążony" else "błąd ${response.code()}"
            return OnlineSearchResult.ServerError(message)
        }
    }

    /**
     * Zapisuje wybrany produkt. Gdy produkt o tym kodzie już jest w bazie,
     * zostaje zaktualizowany (z zachowaniem ulubionych), a nie zdublowany.
     */
    suspend fun save(product: Product): Long = products.save(product)

    companion object {
        private val NOT_WORD = Regex("[^\\p{L}\\p{N}]+")

        /**
         * Same słowa, małymi literami. Znaki takie jak `:`, `(` czy `"` oraz AND, OR
         * i NOT mają w wyszukiwarce specjalne znaczenie i mogłyby skończyć się błędem 400.
         */
        fun searchTerms(query: String): String = query.replace(NOT_WORD, " ").trim().lowercase()

        private val BUSY_CODES = 502..504
        private const val MAX_ATTEMPTS = 2
        private const val RETRY_DELAY_MS = 1_000L
    }
}
