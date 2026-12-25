package pl.adrianboron.licznikkalorii

import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import pl.adrianboron.licznikkalorii.data.remote.OffProductMapper
import pl.adrianboron.licznikkalorii.data.remote.OffSearchResponse
import pl.adrianboron.licznikkalorii.data.remote.OpenFoodFactsApi
import pl.adrianboron.licznikkalorii.data.remote.OpenFoodFactsSearchApi
import pl.adrianboron.licznikkalorii.data.repository.DiaryRepository
import pl.adrianboron.licznikkalorii.data.repository.MealRepository
import pl.adrianboron.licznikkalorii.data.repository.OnlineSearchRepository
import pl.adrianboron.licznikkalorii.data.repository.OnlineSearchResult
import pl.adrianboron.licznikkalorii.data.repository.ProductRepository
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductEvent
import pl.adrianboron.licznikkalorii.ui.addproduct.AddProductViewModel
import pl.adrianboron.licznikkalorii.ui.addproduct.OnlineState

@OptIn(ExperimentalCoroutinesApi::class)
class OnlineSearchTest {
    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var server: MockWebServer
    private val productDao = FakeProductDao()
    private val products = ProductRepository(productDao)
    private lateinit var repository: OnlineSearchRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server = MockWebServer().apply { start() }
        repository = OnlineSearchRepository(products, OpenFoodFactsSearchApi.create(server.url("/").toString()))
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
    }

    private val twoYogurts = """
        {"count":4,"page":1,"hits":[
          {"code":"5900512350080","product_name":"Jogurt grecki","brands":["xx:mlekovita","xx:SM"],
           "nutriments":{"energy-kcal_100g":80.7,"proteins_100g":"3.5","fat_100g":6,"carbohydrates_100g":4}},
          {"code":"5900512350080","product_name":"Jogurt grecki (duplikat)","nutriments":{"energy-kcal_100g":80}},
          {"code":"4056489745518","product_name_pl":"Jogurt naturalny","product_name":"Natural yogurt","brands":["xx:Lidl"],
           "nutriments":{"energy-kj_100g":280.3}},
          {"code":"1111111111111","product_name":"Jogurt bez kalorii","nutriments":{}},
          {"product_name":"Jogurt bez kodu","nutriments":{"energy-kcal_100g":60}},
          {"code":"2222222222222","nutriments":{"energy-kcal_100g":60}}
        ]}
    """.trimIndent()

    // --- Mapowanie ---

    @Test
    fun `search keeps only products with code, name and calories without duplicates`() {
        val mapped = OffProductMapper.mapSearch(json.decodeFromString(OffSearchResponse.serializer(), twoYogurts))

        assertEquals(listOf("5900512350080", "4056489745518"), mapped.map { it.barcode })
        assertEquals(listOf("Jogurt grecki", "Jogurt naturalny"), mapped.map { it.name })
        assertEquals("Mlekovita", mapped[0].brand)
        assertEquals(3.5, mapped[0].protein100, 1e-9)
        assertEquals(67.0, mapped[1].kcal100, 0.05) // 280,3 kJ
        assertTrue(mapped.all { it.id == 0L })
    }

    @Test
    fun `empty search response maps to empty list`() {
        assertEquals(emptyList<Any>(), OffProductMapper.mapSearch(json.decodeFromString(OffSearchResponse.serializer(), """{"count":0,"hits":[]}""")))
    }

    // --- Repozytorium ---

    @Test
    fun `search sends terms with user agent and polish preferences`() = runTest {
        server.enqueue(MockResponse().setBody(twoYogurts))

        val result = repository.search("  jogurt naturalny ") as OnlineSearchResult.Found

        assertEquals(2, result.products.size)
        val request = server.takeRequest()
        val url = request.requestUrl!!
        assertEquals("/search", url.encodedPath)
        assertEquals("jogurt naturalny", url.queryParameter("q"))
        assertEquals("pl", url.queryParameter("langs"))
        assertEquals(OpenFoodFactsApi.USER_AGENT, request.getHeader("User-Agent"))
        assertEquals(0, productDao.products.size) // nic nie zapisujemy przed wyborem
    }

    @Test
    fun `special characters do not reach the search syntax`() = runTest {
        assertEquals("ser żółty x", OnlineSearchRepository.searchTerms(" ser (żółty: \"x "))
        assertEquals("mleko 3 2", OnlineSearchRepository.searchTerms("mleko 3,2%"))
        assertEquals("sok not a", OnlineSearchRepository.searchTerms("sok NOT a*"))

        assertEquals(OnlineSearchResult.Found(emptyList()), repository.search("(:"))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `network and server problems are reported`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertEquals(OnlineSearchResult.NoInternet, repository.search("jogurt"))

        server.enqueue(MockResponse().setResponseCode(500))
        assertEquals(OnlineSearchResult.ServerError("błąd 500"), repository.search("jogurt"))

        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setResponseCode(503))
        assertEquals(OnlineSearchResult.ServerError("serwer jest przeciążony"), repository.search("jogurt"))

        server.enqueue(MockResponse().setBody("<html>"))
        assertTrue(repository.search("jogurt") is OnlineSearchResult.ServerError)
    }

    @Test
    fun `busy server is asked once more`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503))
        server.enqueue(MockResponse().setBody(twoYogurts))

        val result = repository.search("jogurt")

        assertEquals(2, (result as OnlineSearchResult.Found).products.size)
        assertEquals(2, server.requestCount)
    }

    // --- ViewModel ---

    private fun viewModel(): AddProductViewModel {
        val mealDao = FakeMealDao(productDao)
        return AddProductViewModel(
            products = products,
            meals = MealRepository(mealDao),
            diary = DiaryRepository(FakeDiaryDao(), productDao, mealDao),
            date = LocalDate.of(2026, 12, 16),
            pickIngredient = false,
            online = repository,
        )
    }

    @Test
    fun `online search starts on request and waits while typing`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        vm.onQueryChange("jo")
        assertTrue(vm.state.value.canSearchOnline)
        assertEquals(0, server.requestCount)

        server.enqueue(MockResponse().setBody(twoYogurts))
        vm.searchOnline()
        // Prawdziwe zapytanie HTTP idzie poza wirtualnym czasem testu.
        waitFor { vm.state.value.online is OnlineState.Results }
        assertEquals(1, server.requestCount)
        assertEquals("jo", server.takeRequest().requestUrl!!.queryParameter("q"))

        // Kolejne litery: jedno zapytanie dopiero po przerwie w pisaniu.
        server.enqueue(MockResponse().setBody("""{"count":0,"hits":[]}"""))
        vm.onQueryChange("jog")
        vm.onQueryChange("jogu")
        vm.onQueryChange("jogurt")
        assertEquals(OnlineState.Loading, vm.state.value.online)
        advanceTimeBy(AddProductViewModel.ONLINE_DEBOUNCE_MS - 100)
        runCurrent()
        assertEquals(1, server.requestCount)
        advanceTimeBy(200)
        runCurrent()
        waitFor { vm.state.value.online == OnlineState.Results(emptyList()) }
        assertEquals(2, server.requestCount)
        assertEquals("jogurt", server.takeRequest().requestUrl!!.queryParameter("q"))

        // Wyczyszczenie pola wyłącza szukanie online.
        vm.onQueryChange("")
        assertEquals(OnlineState.Off, vm.state.value.online)
    }

    @Test
    fun `picked online product is saved and opened without duplicates`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        val events = mutableListOf<AddProductEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.events.collect { events += it } }
        server.enqueue(MockResponse().setBody(twoYogurts))
        vm.onQueryChange("jogurt")
        vm.searchOnline()
        waitFor { vm.state.value.online is OnlineState.Results }
        val greek = (vm.state.value.online as OnlineState.Results).products.first()

        vm.pickOnline(greek)
        // Drugi wybór tego samego produktu (np. po powrocie) nie tworzy kopii.
        vm.pickOnline(greek)

        assertEquals(listOf<AddProductEvent>(AddProductEvent.ProductCreated(1), AddProductEvent.ProductCreated(1)), events)
        assertEquals(listOf("Jogurt grecki"), productDao.products.map { it.name })
    }

    @Test
    fun `no internet shows retry`() = runTest {
        val vm = viewModel()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        vm.onQueryChange("jogurt")
        vm.searchOnline()
        waitFor { vm.state.value.online == OnlineState.NoInternet }

        server.enqueue(MockResponse().setBody(twoYogurts))
        vm.searchOnline()
        waitFor { vm.state.value.online is OnlineState.Results }
        assertEquals(2, server.requestCount)
    }

    /** Czeka (prawdziwym czasem) na odpowiedź z MockWebServer. */
    private fun waitFor(condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < end) { "Nie doczekano się stanu" }
            Thread.sleep(10)
        }
    }
}
