package pl.adrianboron.licznikkalorii.ui.meals

import java.util.Locale
import kotlin.math.roundToInt
import pl.adrianboron.licznikkalorii.domain.Nutrition

/** Teksty ekranu Moje posiłki. */
object MealsFormat {
    private val polish: Locale = Locale.forLanguageTag("pl-PL")

    /** „1 składnik”, „3 składniki”, „5 składników”, „22 składniki”, „12 składników”. */
    fun ingredients(count: Int): String {
        val lastTwo = count % 100
        val last = count % 10
        val word = when {
            count == 1 -> "składnik"
            last in 2..4 && lastTwo !in 12..14 -> "składniki"
            else -> "składników"
        }
        return "$count $word"
    }

    /** „B 18 g • T 12 g • W 40 g”; jedno miejsce po przecinku tylko poniżej 10 g. */
    fun macros(nutrition: Nutrition): String =
        "B ${amount(nutrition.protein)} g • T ${amount(nutrition.fat)} g • W ${amount(nutrition.carbs)} g"

    /** Gramatura do pola tekstowego: 250.0 -> "250", 72.5 -> "72,5". */
    fun gramsInput(value: Double): String {
        val rounded = (value * 10).roundToInt() / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toLong().toString() else String.format(polish, "%.1f", rounded)
    }

    private fun amount(value: Double): String =
        if (value < 10.0) String.format(polish, "%.1f", value).removeSuffix(",0") else value.roundToInt().toString()
}
