package pl.adrianboron.licznikkalorii

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.ui.addproduct.NewProductForm
import pl.adrianboron.licznikkalorii.ui.addproduct.ProductSearch

class AddProductTest {
    private fun product(id: Long, name: String, brand: String? = null, favorite: Boolean = false) =
        Product(id = id, name = name, brand = brand, kcal100 = 100.0, protein100 = 1.0, fat100 = 1.0, carbs100 = 1.0, isFavorite = favorite)

    private val products = listOf(
        product(1, "Chleb żytni", "Oskroba"),
        product(2, "Mleko 2%", "Łaciate"),
        product(3, "Jogurt naturalny", "Piątnica"),
        product(4, "Serek wiejski", "Piątnica", favorite = true),
        product(5, "Ser żółty", "Mlekovita"),
    )

    private fun search(query: String) = ProductSearch.search(products, query).map { it.id }

    @Test
    fun `search ignores case and polish letters`() {
        assertEquals(listOf(1L), search("ZYTNI"))
        assertEquals(listOf(2L), search("laciate"))
        assertEquals(listOf(5L), search("zolty"))
        assertEquals(listOf(1L), search("żytni"))
    }

    @Test
    fun `search matches brand and requires every word`() {
        assertEquals(listOf(4L, 3L), search("piatnica"))
        assertEquals(listOf(3L), search("piatnica jogurt"))
        assertEquals(emptyList<Long>(), search("jogurt mleko"))
    }

    @Test
    fun `search puts names starting with query first, then favorites`() {
        // „ser” zaczyna „Ser żółty” i „Serek wiejski”; serek jest ulubiony.
        assertEquals(listOf(4L, 5L), search("ser"))
        // „mle” zaczyna „Mleko”, a „Mlekovita” to tylko marka sera.
        assertEquals(listOf(2L, 5L), search("mle"))
    }

    @Test
    fun `blank query matches everything`() {
        assertEquals(5, search("  ").size)
    }

    @Test
    fun `new product form builds product with optional brand and empty macros as zero`() {
        val product = NewProductForm(name = " Banan ", kcal = "89", carbs = "22,8").toProduct()!!

        assertEquals("Banan", product.name)
        assertNull(product.brand)
        assertEquals(89.0, product.kcal100, 1e-9)
        assertEquals(0.0, product.protein100, 1e-9)
        assertEquals(22.8, product.carbs100, 1e-9)
        assertNull(product.barcode)
    }

    @Test
    fun `new product form validates fields`() {
        val empty = NewProductForm()
        assertFalse(empty.isValid)
        assertNotNull(empty.nameError)
        assertNotNull(empty.kcalError)

        val valid = NewProductForm(name = "Masło", brand = "Mlekovita", kcal = "740", protein = "0,7", fat = "82", carbs = "0,7")
        assertTrue(valid.isValid)
        assertEquals("Mlekovita", valid.toProduct()!!.brand)

        assertNotNull(valid.copy(kcal = "950").kcalError)
        assertNotNull(valid.copy(fat = "120").fatError)
        assertNotNull(valid.copy(protein = "1,,2").proteinError)
        assertNotNull(valid.copy(protein = "30", carbs = "10").macrosError)
        assertNull(valid.copy(kcal = "950").toProduct())
    }
}
