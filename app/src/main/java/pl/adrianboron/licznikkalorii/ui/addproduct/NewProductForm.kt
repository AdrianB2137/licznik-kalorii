package pl.adrianboron.licznikkalorii.ui.addproduct

import pl.adrianboron.licznikkalorii.data.local.entity.Product

/**
 * Formularz ręcznego dodania produktu. Wartości są na 100 g. [barcode] jest
 * wypełniony, gdy produkt dodajemy po nieudanym skanowaniu.
 */
data class NewProductForm(
    val barcode: String = "",
    val name: String = "",
    val brand: String = "",
    val kcal: String = "",
    val protein: String = "",
    val fat: String = "",
    val carbs: String = "",
) {
    private val kcalValue get() = kcal.toDecimal()?.takeIf { it in 0.0..MAX_KCAL }
    private val proteinValue get() = protein.toDecimalOrZero()?.takeIf { it in 0.0..100.0 }
    private val fatValue get() = fat.toDecimalOrZero()?.takeIf { it in 0.0..100.0 }
    private val carbsValue get() = carbs.toDecimalOrZero()?.takeIf { it in 0.0..100.0 }

    val nameError: String? get() = if (name.isBlank()) "Podaj nazwę" else null
    val kcalError: String? get() = if (kcalValue == null) "Od 0 do 900 kcal" else null
    val proteinError: String? get() = if (proteinValue == null) "Od 0 do 100 g" else null
    val fatError: String? get() = if (fatValue == null) "Od 0 do 100 g" else null
    val carbsError: String? get() = if (carbsValue == null) "Od 0 do 100 g" else null

    /** Na 100 g produktu nie może być więcej niż 100 g makroskładników. */
    val macrosError: String?
        get() {
            val sum = (proteinValue ?: return null) + (fatValue ?: return null) + (carbsValue ?: return null)
            return if (sum > 100.0) "Białko, tłuszcze i węglowodany razem przekraczają 100 g" else null
        }

    val isValid: Boolean
        get() = listOf(nameError, kcalError, proteinError, fatError, carbsError, macrosError).all { it == null }

    /** Produkt do zapisania albo `null`, gdy formularz ma błędy. */
    fun toProduct(): Product? {
        if (!isValid) return null
        return Product(
            barcode = barcode.ifBlank { null },
            name = name.trim(),
            brand = brand.trim().ifEmpty { null },
            kcal100 = kcalValue!!,
            protein100 = proteinValue!!,
            fat100 = fatValue!!,
            carbs100 = carbsValue!!,
        )
    }

    companion object {
        const val MAX_KCAL = 900.0

        private fun String.toDecimal(): Double? = trim().replace(',', '.').toDoubleOrNull()

        /** Puste pole makroskładnika to 0 g. */
        private fun String.toDecimalOrZero(): Double? = if (isBlank()) 0.0 else toDecimal()
    }
}
