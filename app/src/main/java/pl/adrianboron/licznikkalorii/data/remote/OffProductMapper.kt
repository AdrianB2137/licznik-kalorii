package pl.adrianboron.licznikkalorii.data.remote

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import pl.adrianboron.licznikkalorii.data.local.entity.Product

/** Wynik zamiany odpowiedzi Open Food Facts na [Product]. */
sealed interface OffMapping {
    data class Success(val product: Product) : OffMapping

    /**
     * Produkt jest w bazie, ale bez kalorii. [name] i [brand] przydają się
     * do podpowiedzenia ręcznego uzupełnienia.
     */
    data class MissingNutrition(val name: String, val brand: String?) : OffMapping
}

object OffProductMapper {
    private const val KJ_PER_KCAL = 4.184

    fun map(barcode: String, off: OffProduct): OffMapping {
        val name = listOf(off.productNamePl, off.productName, off.genericName)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
            ?: "Produkt $barcode"
        // „Piątnica, Grupa Mlekpol” -> „Piątnica”
        val brand = off.brands?.split(',')?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }

        val nutriments = off.nutriments
        val kcal = nutriments?.kcal100g()
            ?: return OffMapping.MissingNutrition(name, brand)

        return OffMapping.Success(
            Product(
                barcode = barcode,
                name = name,
                brand = brand,
                kcal100 = kcal,
                // Brak makroskładnika w bazie traktujemy jako 0 g.
                protein100 = nutriments.gramsPer100g("proteins_100g"),
                fat100 = nutriments.gramsPer100g("fat_100g"),
                carbs100 = nutriments.gramsPer100g("carbohydrates_100g"),
            ),
        )
    }

    /**
     * Wyniki wyszukiwania: tylko produkty z kodem, nazwą i kaloriami,
     * bez powtórzeń tego samego kodu.
     */
    fun mapSearch(response: OffSearchResponse): List<Product> =
        response.products
            .mapNotNull { off ->
                val barcode = off.code?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                if (listOf(off.productNamePl, off.productName, off.genericName).all { it.isNullOrBlank() }) {
                    return@mapNotNull null
                }
                (map(barcode, off) as? OffMapping.Success)?.product
            }
            .distinctBy { it.barcode }

    /** Kalorie na 100 g; gdy jest tylko energia w kJ, przeliczamy ją na kcal. */
    private fun JsonObject.kcal100g(): Double? {
        number("energy-kcal_100g")?.let { return it }
        val kj = number("energy-kj_100g") ?: number("energy_100g") ?: return null
        return kj / KJ_PER_KCAL
    }

    private fun JsonObject.gramsPer100g(key: String): Double = number(key)?.coerceIn(0.0, 100.0) ?: 0.0

    /** Liczba z pola, także zapisana jako tekst; ujemne i nieliczbowe wartości pomijamy. */
    private fun JsonObject.number(key: String): Double? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        val value = primitive.content.trim().replace(',', '.').toDoubleOrNull() ?: return null
        return value.takeIf { it >= 0.0 && it.isFinite() }
    }
}
