package pl.adrianboron.licznikkalorii.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import pl.adrianboron.licznikkalorii.data.local.entity.Product

@Dao
interface ProductDao {
    @Insert
    suspend fun insert(product: Product): Long

    @Update
    suspend fun update(product: Product)

    @Query("SELECT * FROM products WHERE id = :id")
    fun observeById(id: Long): Flow<Product?>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Long): Product?

    @Query("SELECT * FROM products WHERE barcode = :barcode")
    suspend fun getByBarcode(barcode: String): Product?

    /** Produkty, których nazwa albo marka zawiera [query] (bez rozróżniania wielkości liter). */
    @Query(
        """
        SELECT * FROM products
        WHERE name LIKE '%' || :query || '%' OR brand LIKE '%' || :query || '%'
        ORDER BY isFavorite DESC, name COLLATE NOCASE
        """,
    )
    fun search(query: String): Flow<List<Product>>

    @Query("SELECT * FROM products WHERE isFavorite = 1 ORDER BY name COLLATE NOCASE")
    fun observeFavorites(): Flow<List<Product>>

    /** Produkty ostatnio dodane do dziennika, od najnowszego. */
    @Query(
        """
        SELECT p.* FROM products p
        JOIN diary_entries d ON d.productId = p.id
        GROUP BY p.id
        ORDER BY MAX(d.id) DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(limit: Int): Flow<List<Product>>

    @Query("UPDATE products SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)
}
