package pl.adrianboron.licznikkalorii.data.repository

import kotlinx.coroutines.flow.Flow
import pl.adrianboron.licznikkalorii.data.local.dao.ProductDao
import pl.adrianboron.licznikkalorii.data.local.entity.Product

class ProductRepository(private val dao: ProductDao) {
    fun observe(id: Long): Flow<Product?> = dao.observeById(id)

    suspend fun get(id: Long): Product? = dao.getById(id)

    suspend fun findByBarcode(barcode: String): Product? = dao.getByBarcode(barcode)

    /** Wyszukiwanie po nazwie lub marce. Pusta fraza zwraca wszystkie produkty. */
    fun search(query: String): Flow<List<Product>> = dao.search(query.trim())

    fun observeFavorites(): Flow<List<Product>> = dao.observeFavorites()

    fun observeRecent(limit: Int = RECENT_LIMIT): Flow<List<Product>> = dao.observeRecent(limit)

    /**
     * Zapisuje produkt i zwraca jego id. Nowy produkt z kodem, który już jest
     * w bazie, aktualizuje istniejący wpis (zostaje ulubiony, jeśli był).
     */
    suspend fun save(product: Product): Long {
        if (product.id != 0L) {
            dao.update(product)
            return product.id
        }
        val existing = product.barcode?.let { dao.getByBarcode(it) }
        if (existing != null) {
            dao.update(product.copy(id = existing.id, isFavorite = existing.isFavorite))
            return existing.id
        }
        return dao.insert(product)
    }

    suspend fun setFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    companion object {
        const val RECENT_LIMIT = 10
    }
}
