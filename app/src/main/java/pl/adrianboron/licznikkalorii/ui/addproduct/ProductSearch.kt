package pl.adrianboron.licznikkalorii.ui.addproduct

import java.text.Normalizer
import java.util.Locale
import pl.adrianboron.licznikkalorii.data.local.entity.Product

/** Lista, którą pokazuje ekran przy pustej wyszukiwarce. */
enum class ProductFilter(val label: String) {
    RECENT("Ostatnie"),
    FAVORITES("Ulubione"),
    ALL("Wszystkie"),

    /** Własne posiłki; nie ma ich przy wyborze składnika do posiłku. */
    MEALS("Moje posiłki"),
}

/**
 * Wyszukiwanie produktów po nazwie i marce, bez rozróżniania wielkości liter
 * i polskich znaków: „zytni” znajdzie „Chleb żytni”, a „LACIATE” – „Łaciate”.
 * Każde słowo frazy musi wystąpić w nazwie albo marce.
 */
object ProductSearch {
    private val polish: Locale = Locale.forLanguageTag("pl-PL")
    private val diacritics = Regex("\\p{Mn}+")

    fun normalize(text: String): String {
        val lower = text.lowercase(polish).replace('ł', 'l')
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replace(diacritics, "")
    }

    fun matches(product: Product, query: String): Boolean =
        matchesText(listOfNotNull(product.name, product.brand).joinToString(" "), query)

    /** To samo dopasowanie dla dowolnego tekstu, np. nazwy posiłku. */
    fun matchesText(text: String, query: String): Boolean {
        val words = normalize(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return true
        val haystack = normalize(text)
        return words.all { it in haystack }
    }

    /**
     * Wynik wyszukiwania: najpierw produkty, których nazwa zaczyna się od
     * frazy, potem ulubione, potem reszta alfabetycznie.
     */
    fun search(products: List<Product>, query: String): List<Product> {
        val normalizedQuery = normalize(query.trim())
        return products
            .filter { matches(it, query) }
            .sortedWith(
                compareByDescending<Product> { normalize(it.name).startsWith(normalizedQuery) }
                    .thenByDescending { it.isFavorite }
                    .thenBy { normalize(it.name) },
            )
    }
}
