package pl.adrianboron.licznikkalorii

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.local.dao.ProductDao
import pl.adrianboron.licznikkalorii.data.local.entity.Product
import pl.adrianboron.licznikkalorii.data.remote.OffMapping
import pl.adrianboron.licznikkalorii.data.remote.OffProduct
import pl.adrianboron.licznikkalorii.data.remote.OffProductMapper
import pl.adrianboron.licznikkalorii.data.remote.OpenFoodFactsApi
import pl.adrianboron.licznikkalorii.data.repository.BarcodeRepository
import pl.adrianboron.licznikkalorii.data.repository.BarcodeResult
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository

class OpenFoodFactsTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun off(text: String) = json.decodeFromString(OffProduct.serializer(), text)

    // --- Mapowanie odpowiedzi ---

    @Test
    fun `maps name, first brand and nutriments per 100 g`() {
        val product = off(
            """{"product_name":"Jogurt naturalny","brands":"Piątnica, Grupa Mlekpol",
               "nutriments":{"energy-kcal_100g":61,"proteins_100g":4.5,"fat_100g":3,"carbohydrates_100g":"6.0","salt_100g":0.1}}""",
        )

        val mapped = OffProductMapper.map("5900820000011", product) as OffMapping.Success

        with(mapped.product) {
            assertEquals("5900820000011", barcode)
            assertEquals("Jogurt naturalny", name)
            assertEquals("Piątnica", brand)
            assertEquals(61.0, kcal100, 1e-9)
            assertEquals(4.5, protein100, 1e-9)
            assertEquals(3.0, fat100, 1e-9)
            assertEquals(6.0, carbs100, 1e-9)
        }
    }

    @Test
    fun `prefers polish name and falls back to generic name or code`() {
        val polish = off("""{"product_name":"Natural yogurt","product_name_pl":"Jogurt naturalny","nutriments":{"energy-kcal_100g":61}}""")
        val generic = off("""{"product_name":"  ","generic_name":"Jogurt","nutriments":{"energy-kcal_100g":61}}""")
        val nameless = off("""{"nutriments":{"energy-kcal_100g":61}}""")

        assertEquals("Jogurt naturalny", (OffProductMapper.map("1", polish) as OffMapping.Success).product.name)
        assertEquals("Jogurt", (OffProductMapper.map("1", generic) as OffMapping.Success).product.name)
        assertEquals("Produkt 12345678", (OffProductMapper.map("12345678", nameless) as OffMapping.Success).product.name)
    }

    @Test
    fun `converts kilojoules when kcal are missing`() {
        val product = off("""{"product_name":"Sok","nutriments":{"energy-kj_100g":184.1}}""")

        val mapped = OffProductMapper.map("1", product) as OffMapping.Success

        assertEquals(44.0, mapped.product.kcal100, 0.01)
    }

    @Test
    fun `missing macros count as zero and missing energy is reported`() {
        val onlyKcal = off("""{"product_name":"Cukier","nutriments":{"energy-kcal_100g":400,"carbohydrates_100g":100}}""")
        val noEnergy = off("""{"product_name":"Herbata","brands":"Lipton","nutriments":{"proteins_100g":0}}""")
        val noNutriments = off("""{"product_name":"Woda"}""")

        val sugar = (OffProductMapper.map("1", onlyKcal) as OffMapping.Success).product
        assertEquals(0.0, sugar.protein100, 1e-9)
        assertEquals(0.0, sugar.fat100, 1e-9)
        assertEquals(OffMapping.MissingNutrition("Herbata", "Lipton"), OffProductMapper.map("1", noEnergy))
        assertEquals(OffMapping.MissingNutrition("Woda", null), OffProductMapper.map("1", noNutriments))
    }

    @Test
    fun `ignores negative and non numeric values`() {
        val product = off("""{"product_name":"X","nutriments":{"energy-kcal_100g":"abc","energy-kj_100g":418.4,"fat_100g":-3}}""")

        val mapped = (OffProductMapper.map("1", product) as OffMapping.Success).product

        assertEquals(100.0, mapped.kcal100, 1e-9)
        assertEquals(0.0, mapped.fat100, 1e-9)
    }

    @Test
    fun `barcode is normalized and validated`() {
        assertEquals("5900820000011", BarcodeRepository.normalize(" 590 0820-000011 "))
        assertEquals("12345678", BarcodeRepository.normalize("12345678"))
        assertNull(BarcodeRepository.normalize("1234567"))
        assertNull(BarcodeRepository.normalize("59008200000AB"))
    }

    // --- Wyszukiwanie po kodzie (lokalnie, potem Open Food Facts) ---

    private lateinit var server: MockWebServer
    private lateinit var dao: FakeProductDao
    private lateinit var repository: BarcodeRepository

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        dao = FakeProductDao()
        repository = BarcodeRepository(ProductRepository(dao), OpenFoodFactsApi.create(server.url("/").toString()))
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `downloads product, sends user agent and saves it locally`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"code":"5900820000011","status":1,"product":{"product_name":"Jogurt","brands":"Piątnica",
                   "nutriments":{"energy-kcal_100g":61,"proteins_100g":4.5,"fat_100g":3,"carbohydrates_100g":6}}}""",
            ),
        )

        val result = repository.lookup("5900820000011")

        assertTrue(result is BarcodeResult.Found && result.downloaded)
        val request = server.takeRequest()
        assertTrue(request.path!!.startsWith("/api/v2/product/5900820000011.json?fields="))
        assertEquals(OpenFoodFactsApi.USER_AGENT, request.getHeader("User-Agent"))
        assertEquals("Jogurt", dao.getByBarcode("5900820000011")?.name)
    }

    @Test
    fun `local product is used without internet`() = runTest {
        val id = dao.insert(Product(barcode = "5900820000011", name = "Mój jogurt", kcal100 = 60.0, protein100 = 4.0, fat100 = 3.0, carbs100 = 5.0))

        val result = repository.lookup("5900820000011")

        assertEquals(BarcodeResult.Found(id, downloaded = false), result)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `unknown code is not found`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"code":"5900000000000","status":0,"status_verbose":"product not found"}"""))

        assertEquals(BarcodeResult.NotFound, repository.lookup("5900000000000"))
    }

    @Test
    fun `product without energy is reported and not saved`() = runTest {
        server.enqueue(MockResponse().setBody("""{"status":1,"product":{"product_name":"Herbata","nutriments":{}}}"""))

        assertEquals(BarcodeResult.MissingNutrition("Herbata", null), repository.lookup("5900000000001"))
        assertNull(dao.getByBarcode("5900000000001"))
    }

    @Test
    fun `network and server errors are reported`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertEquals(BarcodeResult.NoInternet, repository.lookup("5900000000002"))

        server.enqueue(MockResponse().setResponseCode(500))
        assertTrue(repository.lookup("5900000000002") is BarcodeResult.ServerError)

        server.enqueue(MockResponse().setBody("to nie jest JSON"))
        assertTrue(repository.lookup("5900000000002") is BarcodeResult.ServerError)
    }

    @Test
    fun `invalid code is rejected without request`() = runTest {
        assertEquals(BarcodeResult.InvalidBarcode, repository.lookup("abc"))
        assertEquals(0, server.requestCount)
    }
}

/** Prosta baza produktów w pamięci, tylko z tym, czego używa wyszukiwanie po kodzie. */
private class FakeProductDao : ProductDao {
    private val products = mutableListOf<Product>()

    override suspend fun insert(product: Product): Long {
        val id = (products.maxOfOrNull { it.id } ?: 0) + 1
        products += product.copy(id = id)
        return id
    }

    override suspend fun update(product: Product) {
        products.replaceAll { if (it.id == product.id) product else it }
    }

    override suspend fun getById(id: Long) = products.find { it.id == id }
    override suspend fun getByBarcode(barcode: String) = products.find { it.barcode == barcode }
    override fun observeById(id: Long): Flow<Product?> = flowOf(products.find { it.id == id })
    override fun search(query: String): Flow<List<Product>> = flowOf(products.toList())
    override fun observeFavorites(): Flow<List<Product>> = flowOf(products.filter { it.isFavorite })
    override fun observeRecent(limit: Int): Flow<List<Product>> = flowOf(emptyList())
    override suspend fun setFavorite(id: Long, favorite: Boolean) {
        products.replaceAll { if (it.id == id) it.copy(isFavorite = favorite) else it }
    }
}
