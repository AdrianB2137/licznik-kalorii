package pl.adrianboron.licznikkalorii.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import pl.adrianboron.licznikkalorii.domain.Nutrition

/**
 * Produkt spożywczy z wartościami odżywczymi na 100 g.
 *
 * [barcode] jest pusty dla produktów dodanych ręcznie. Produkt z Open Food
 * Facts ma kod EAN, który jest unikalny w bazie.
 */
@Entity(
    tableName = "products",
    indices = [Index(value = ["barcode"], unique = true), Index("name")],
)
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val barcode: String? = null,
    val name: String,
    val brand: String? = null,
    val kcal100: Double,
    val protein100: Double,
    val fat100: Double,
    val carbs100: Double,
    val isFavorite: Boolean = false,
) {
    /** Wartości odżywcze na 100 g. */
    val per100g: Nutrition get() = Nutrition(kcal100, protein100, fat100, carbs100)

    /** Wartości odżywcze dla podanej gramatury. */
    fun nutritionFor(grams: Double): Nutrition = per100g * (grams / 100.0)
}
