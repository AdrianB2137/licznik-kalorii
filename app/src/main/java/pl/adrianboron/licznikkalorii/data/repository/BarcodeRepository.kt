package pl.adrianboron.licznikkalorii.data.repository

import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import pl.adrianboron.licznikkalorii.data.remote.OffMapping
import pl.adrianboron.licznikkalorii.data.remote.OffProductMapper
import pl.adrianboron.licznikkalorii.data.remote.OpenFoodFactsApi

/** Wynik szukania produktu po kodzie kreskowym. */
sealed interface BarcodeResult {
    /** Produkt jest w lokalnej bazie (był już albo właśnie został pobrany). */
    data class Found(val productId: Long, val downloaded: Boolean) : BarcodeResult

    /** Kod nie wygląda jak EAN-8, EAN-13, UPC ani podobny kod produktu. */
    data object InvalidBarcode : BarcodeResult

    /** Open Food Facts nie zna tego kodu. */
    data object NotFound : BarcodeResult

    /** Produkt jest w Open Food Facts, ale bez kalorii; można go dodać ręcznie. */
    data class MissingNutrition(val name: String, val brand: String?) : BarcodeResult

    /** Brak połączenia albo serwer nie odpowiada. */
    data object NoInternet : BarcodeResult

    /** Inny błąd serwera (np. HTTP 500 albo zła odpowiedź). */
    data class ServerError(val message: String) : BarcodeResult
}

/**
 * Szuka produktu po kodzie: najpierw w lokalnej bazie, a dopiero potem
 * w Open Food Facts. Pobrany produkt zapisuje w Room, więc kolejne
 * zeskanowanie tego samego kodu działa bez internetu.
 */
class BarcodeRepository(
    private val products: ProductRepository,
    private val api: OpenFoodFactsApi,
) {
    suspend fun lookup(rawBarcode: String): BarcodeResult {
        val barcode = normalize(rawBarcode) ?: return BarcodeResult.InvalidBarcode

        products.findByBarcode(barcode)?.let { return BarcodeResult.Found(it.id, downloaded = false) }

        val response = try {
            api.product(barcode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            return BarcodeResult.NoInternet
        } catch (e: SerializationException) {
            return BarcodeResult.ServerError("Nieczytelna odpowiedź serwera")
        }

        val body = response.body()
        if (response.code() == 404 || (response.isSuccessful && (body?.status == 0 || body?.product == null))) {
            return BarcodeResult.NotFound
        }
        if (!response.isSuccessful || body?.product == null) {
            return BarcodeResult.ServerError("Serwer odpowiedział kodem ${response.code()}")
        }

        return when (val mapped = OffProductMapper.map(barcode, body.product)) {
            is OffMapping.MissingNutrition -> BarcodeResult.MissingNutrition(mapped.name, mapped.brand)
            is OffMapping.Success -> BarcodeResult.Found(products.save(mapped.product), downloaded = true)
        }
    }

    companion object {
        /** Kody produktów mają od 8 (EAN-8) do 14 (GTIN-14) cyfr. */
        private val BARCODE = Regex("^\\d{8,14}$")

        /** Usuwa spacje i myślniki z ręcznie wpisanego kodu; `null`, gdy to nie kod. */
        fun normalize(raw: String): String? = raw.filterNot { it.isWhitespace() || it == '-' }.takeIf { BARCODE.matches(it) }
    }
}
