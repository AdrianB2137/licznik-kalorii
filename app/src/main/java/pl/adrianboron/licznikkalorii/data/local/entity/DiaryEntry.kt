package pl.adrianboron.licznikkalorii.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition

/**
 * Wpis w dzienniku: zjedzony produkt **albo** własny posiłek o danej wadze.
 *
 * Wpis zapamiętuje nazwę i wartości odżywcze na 100 g z chwili dodania.
 * Dzięki temu późniejsza zmiana produktu, edycja albo usunięcie posiłku nie
 * zmieniają tego, co zostało już zapisane w dzienniku. [productId] i [mealId]
 * wskazują źródło wpisu (dokładnie jedno z nich jest ustawione), np. żeby
 * dodać to samo jeszcze raz.
 *
 * Wpisy tworzy się przez [forProduct] i [forMeal].
 */
@Entity(
    tableName = "diary_entries",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
        ),
        ForeignKey(
            entity = Meal::class,
            parentColumns = ["id"],
            childColumns = ["mealId"],
        ),
    ],
    indices = [Index("date"), Index("productId"), Index("mealId")],
)
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val mealType: MealType,
    val productId: Long? = null,
    val mealId: Long? = null,
    val name: String,
    val grams: Double,
    val kcal100: Double,
    val protein100: Double,
    val fat100: Double,
    val carbs100: Double,
) {
    init {
        require((productId == null) != (mealId == null)) {
            "Wpis musi wskazywać produkt albo posiłek, nie oba naraz."
        }
        require(grams > 0.0) { "Gramatura musi być większa od zera." }
    }

    /** Wartości odżywcze tego wpisu, liczone z zapamiętanych wartości na 100 g. */
    val nutrition: Nutrition
        get() = Nutrition(kcal100, protein100, fat100, carbs100) * (grams / 100.0)

    /** Ten sam wpis z inną gramaturą; wartości na 100 g zostają te same. */
    fun withGrams(newGrams: Double) = copy(grams = newGrams)

    companion object {
        fun forProduct(date: LocalDate, mealType: MealType, product: Product, grams: Double) =
            create(date, mealType, grams, product.name, product.per100g, productId = product.id)

        /**
         * Wpis z części posiłku. Wartości na 100 g to suma składników
         * podzielona przez łączną wagę posiłku.
         */
        fun forMeal(date: LocalDate, mealType: MealType, meal: MealWithIngredients, grams: Double): DiaryEntry {
            require(meal.totalGrams > 0.0) { "Posiłek nie ma składników." }
            val per100g = meal.totalNutrition * (100.0 / meal.totalGrams)
            return create(date, mealType, grams, meal.meal.name, per100g, mealId = meal.meal.id)
        }

        private fun create(
            date: LocalDate,
            mealType: MealType,
            grams: Double,
            name: String,
            per100g: Nutrition,
            productId: Long? = null,
            mealId: Long? = null,
        ) = DiaryEntry(
            date = date,
            mealType = mealType,
            productId = productId,
            mealId = mealId,
            name = name,
            grams = grams,
            kcal100 = per100g.kcal,
            protein100 = per100g.protein,
            fat100 = per100g.fat,
            carbs100 = per100g.carbs,
        )
    }
}
