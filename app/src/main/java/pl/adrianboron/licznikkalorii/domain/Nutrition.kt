package pl.adrianboron.licznikkalorii.domain

/**
 * Kalorie i makroskładniki (w gramach) dla konkretnej porcji jedzenia.
 */
data class Nutrition(
    val kcal: Double,
    val protein: Double,
    val fat: Double,
    val carbs: Double,
) {
    operator fun plus(other: Nutrition) = Nutrition(
        kcal = kcal + other.kcal,
        protein = protein + other.protein,
        fat = fat + other.fat,
        carbs = carbs + other.carbs,
    )

    operator fun times(factor: Double) = Nutrition(
        kcal = kcal * factor,
        protein = protein * factor,
        fat = fat * factor,
        carbs = carbs * factor,
    )

    companion object {
        val ZERO = Nutrition(0.0, 0.0, 0.0, 0.0)
    }
}

fun Iterable<Nutrition>.sum(): Nutrition = fold(Nutrition.ZERO, Nutrition::plus)
