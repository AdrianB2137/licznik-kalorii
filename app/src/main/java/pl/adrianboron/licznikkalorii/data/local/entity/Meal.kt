package pl.adrianboron.licznikkalorii.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import pl.adrianboron.licznikkalorii.domain.Nutrition
import pl.adrianboron.licznikkalorii.domain.sum

/**
 * Własny posiłek złożony z kilku produktów.
 *
 * Usunięty posiłek tylko dostaje [isDeleted] i znika z listy posiłków.
 * Zostaje w bazie, bo wskazują go wpisy w dzienniku (ich nazwa i kalorie
 * są zapamiętane we wpisie, więc się nie zmieniają).
 */
@Entity(tableName = "meals")
data class Meal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isDeleted: Boolean = false,
)

/** Produkt w posiłku razem z jego gramaturą. */
@Entity(
    tableName = "meal_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = Meal::class,
            parentColumns = ["id"],
            childColumns = ["mealId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
        ),
    ],
    indices = [Index("mealId"), Index("productId")],
)
data class MealIngredient(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mealId: Long,
    val productId: Long,
    val grams: Double,
)

data class IngredientWithProduct(
    @Embedded val ingredient: MealIngredient,
    @Relation(parentColumn = "productId", entityColumn = "id")
    val product: Product,
) {
    val nutrition: Nutrition get() = product.nutritionFor(ingredient.grams)
}

data class MealWithIngredients(
    @Embedded val meal: Meal,
    @Relation(
        entity = MealIngredient::class,
        parentColumn = "id",
        entityColumn = "mealId",
    )
    val ingredients: List<IngredientWithProduct>,
) {
    /** Łączna waga wszystkich składników w gramach. */
    val totalGrams: Double get() = ingredients.sumOf { it.ingredient.grams }

    /** Wartości odżywcze całego posiłku. */
    val totalNutrition: Nutrition get() = ingredients.map { it.nutrition }.sum()

    /**
     * Wartości odżywcze dla części posiłku o podanej wadze, proporcjonalnie
     * do łącznej wagi składników. Pusty posiłek ma same zera.
     */
    fun nutritionFor(grams: Double): Nutrition {
        val total = totalGrams
        if (total <= 0.0) return Nutrition.ZERO
        return totalNutrition * (grams / total)
    }
}
