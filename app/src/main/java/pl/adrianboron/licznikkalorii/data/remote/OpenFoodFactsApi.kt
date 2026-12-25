package pl.adrianboron.licznikkalorii.data.remote

import java.util.concurrent.TimeUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import pl.adrianboron.licznikkalorii.BuildConfig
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

    companion object {
        const val BASE_URL = "https://world.openfoodfacts.org/"

        /** Pobieramy tylko pola, których używa aplikacja. */
        const val FIELDS = "code,product_name,product_name_pl,generic_name,brands,nutriments"

        /**
         * Open Food Facts prosi, żeby aplikacje przedstawiały się nazwą
         * i wersją w nagłówku User-Agent (bez tego mogą być blokowane).
         */
        const val USER_AGENT = "LicznikKalorii/${BuildConfig.VERSION_NAME} (Android)"

        fun create(baseUrl: String = BASE_URL): OpenFoodFactsApi =
            retrofit(baseUrl).create(OpenFoodFactsApi::class.java)
    }
}

/**
 * Wyszukiwarka Open Food Facts po nazwie (osobny serwer):
 * `GET https://search.openfoodfacts.org/search?q=jogurt`.
 *
 * Starszy adres `/cgi/search.pl` wymaga zalogowania, więc aplikacja go nie używa.
 */
interface OpenFoodFactsSearchApi {
    /** [query] ma składnię Lucene; tekst od użytkownika trzeba wcześniej oczyścić. */
    @GET("search")
    suspend fun search(
        @Query("q") query: String,
        @Query("langs") languages: String = "pl",
        @Query("page_size") pageSize: Int = PAGE_SIZE,
        @Query("fields") fields: String = OpenFoodFactsApi.FIELDS,
    ): Response<OffSearchResponse>

    companion object {
        const val PAGE_SIZE = 25

        const val BASE_URL = "https://search.openfoodfacts.org/"

        fun create(baseUrl: String = BASE_URL): OpenFoodFactsSearchApi =
            retrofit(baseUrl).create(OpenFoodFactsSearchApi::class.java)
    }
}

private val json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

/** Wspólny klient HTTP obu serwerów, tworzony przy pierwszym użyciu. */
private val client by lazy {
    OkHttpClient.Builder()
        .addInterceptor { chain ->
            chain.proceed(chain.request().newBuilder().header("User-Agent", OpenFoodFactsApi.USER_AGENT).build())
        }
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
}

private fun retrofit(baseUrl: String): Retrofit = Retrofit.Builder()
    .baseUrl(baseUrl)
    .client(client)
    .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
    .build()

@Serializable
data class OffProductResponse(
    val code: String? = null,
    /** 1 = znaleziono, 0 = brak produktu. */
    val status: Int? = null,
    val product: OffProduct? = null,
)

@Serializable
data class OffSearchResponse(
    val hits: List<OffSearchHit> = emptyList(),
)

/** Wynik wyszukiwania. `brands` to lista z przedrostkiem języka, np. `["xx:Bakoma"]`. */
@Serializable
data class OffSearchHit(
    val code: String? = null,
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_pl") val productNamePl: String? = null,
    @SerialName("generic_name") val genericName: String? = null,
    val brands: List<String>? = null,
    val nutriments: JsonObject? = null,
)

/**
 * Produkt z Open Food Facts. `nutriments` jest zwykłym obiektem JSON, bo
 * wartości bywają liczbami albo tekstem (np. `"12.5"`), a części brakuje.
 */
@Serializable
data class OffProduct(
    @SerialName("product_name") val productName: String? = null,
    @SerialName("product_name_pl") val productNamePl: String? = null,
    @SerialName("generic_name") val genericName: String? = null,
    val brands: String? = null,
    val nutriments: JsonObject? = null,
)
