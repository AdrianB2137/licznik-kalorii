package pl.adrianboron.licznikkalorii.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.LocalDate
import pl.adrianboron.licznikkalorii.domain.MealType
import pl.adrianboron.licznikkalorii.domain.Nutrition

/**
 * Wpis w dzienniku: zjedzony produkt **albo** własny posiłek o danej wadze.
 *
 * Dokładnie jedno z pól [productId] i [mealId] jest ustawione. Wpisy tworzy
 * się przez [forProduct] i [forMeal], które tego pilnują. Usunięcie
 * własnego posiłku usuwa też jego wpisy z dziennika.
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
            onDelete = ForeignKey.CASCADE,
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
    val grams: Double,
) {
    init {
        require((productId == null) != (mealId == null)) {
            "Wpis musi wskazywać produkt albo posiłek, nie oba naraz."
        }
        require(grams > 0.0) { "Gramatura musi być większa od zera." }
    }

    companion object {
        fun forProduct(date: LocalDate, mealType: MealType, productId: Long, grams: Double) =
            DiaryEntry(date = date, mealType = mealType, productId = productId, grams = grams)

        fun forMeal(date: LocalDate, mealType: MealType, mealId: Long, grams: Double) =
            DiaryEntry(date = date, mealType = mealType, mealId = mealId, grams = grams)
    }
}

/** Wpis z dziennika razem z produktem albo posiłkiem, który wskazuje. */
data class DiaryEntryWithFood(
    @Embedded val entry: DiaryEntry,
    @Relation(parentColumn = "productId", entityColumn = "id")
    val product: Product?,
    @Relation(entity = Meal::class, parentColumn = "mealId", entityColumn = "id")
    val meal: MealWithIngredients?,
) {
    /** Nazwa do wyświetlenia w dzienniku. */
    val name: String get() = product?.name ?: meal?.meal?.name.orEmpty()

    /** Wartości odżywcze tego wpisu dla zapisanej gramatury. */
    val nutrition: Nutrition
        get() = product?.nutritionFor(entry.grams)
            ?: meal?.nutritionFor(entry.grams)
            ?: Nutrition.ZERO
}
