package pl.adrianboron.licznikkalorii.data.remote

import java.util.concurrent.TimeUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * API Open Food Facts, wersja 2:
 * `GET https://world.openfoodfacts.org/api/v2/product/{kod_ean}.json`.
 *
 * Nieznany kod zwraca HTTP 404 z `status: 0`, dlatego metoda zwraca
 * [Response], a nie rzuca wyjątku przy kodzie innym niż 2xx.
 */
interface OpenFoodFactsApi {
    @GET("api/v2/product/{barcode}.json")
    suspend fun product(
        @Path("barcode") barcode: String,
        @Query("fields") fields: String = FIELDS,
    ): Response<OffProductResponse>

    /**
     * Wyszukiwanie tekstowe (`/cgi/search.pl`, jedyne w OFF, które szuka po nazwie).
     * Polskie produkty (`cc=pl`) i polskie nazwy (`lc=pl`) są wyżej w wynikach.
     */
    @GET("cgi/search.pl")
    suspend fun search(
        @Query("search_terms") terms: String,
        @Query("page_size") pageSize: Int = SEARCH_PAGE_SIZE,
        @Query("fields") fields: String = FIELDS,
        @Query("search_simple") simple: Int = 1,
        @Query("action") action: String = "process",
        @Query("json") json: Int = 1,
        @Query("cc") country: String = "pl",
        @Query("lc") language: String = "pl",
    ): Response<OffSearchResponse>

    companion object {
        const val SEARCH_PAGE_SIZE = 25

        const val BASE_URL = "https://world.openfoodfacts.org/"

        /** Pobieramy tylko pola, których używa aplikacja. */
        const val FIELDS = "code,product_name,product_name_pl,generic_name,brands,nutriments"

        /**
         * Open Food Facts prosi, żeby aplikacje przedstawiały się nazwą
         * i wersją w nagłówku User-Agent (bez tego mogą być blokowane).
         */
        const val USER_AGENT = "LicznikKalorii/0.1.0 (Android)"

        private val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
        }

        fun create(baseUrl: String = BASE_URL): OpenFoodFactsApi {
            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    chain.proceed(chain.request().newBuilder().header("User-Agent", USER_AGENT).build())
                }
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(OpenFoodFactsApi::class.java)
        }
    }
}

@Serializable
data class OffProductResponse(
    val code: String? = null,
    /** 1 = znaleziono, 0 = brak produktu. */
    val status: Int? = null,
    val product: OffProduct? = null,
)

/**
 * Produkt z Open Food Facts. `nutriments` jest zwykłym obiektem JSON, bo
 * wartości bywają liczbami albo tekstem (np. `"12.5"`), a części brakuje.
 */
@Serializable
data class OffSearchResponse(
    val count: Int = 0,
    val products: List<OffProduct> = emptyList(),
)

@Serializable
data class OffProduct(
    /** Kod EAN; jest tylko w wynikach wyszukiwania (przy pobieraniu po kodzie leży obok). */
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_pl") val productNamePl: String? = null,
    @SerialName("generic_name") val genericName: String? = null,
    val brands: String? = null,
    val nutriments: JsonObject? = null,
)
