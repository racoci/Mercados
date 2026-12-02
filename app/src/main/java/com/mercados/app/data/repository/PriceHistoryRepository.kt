package com.mercados.app.data.repository

import com.mercados.app.data.dao.*
import com.mercados.app.data.database.AppDatabase
import com.mercados.app.data.entity.catalog.ProductEntity
import com.mercados.app.data.entity.catalog.StoreEntity
import kotlinx.coroutines.flow.Flow

class PriceHistoryRepository(private val database: AppDatabase) {

    private val priceDao: PriceObservationDao = database.priceObservationDao()
    private val productDao: ProductDao = database.productDao()
    private val storeDao: StoreDao = database.storeDao()

    fun getAllProducts(): Flow<List<ProductEntity>> =
        productDao.getAllProducts()

    fun searchProducts(query: String): Flow<List<ProductEntity>> =
        productDao.searchProducts(query)

    fun getAllStores(): Flow<List<StoreEntity>> =
        storeDao.getAllStores()

    fun getStoreComparison(productId: Long): Flow<List<StorePriceComparison>> =
        priceDao.getStoreComparisonForProduct(productId)

    fun getMonthlyHistory(productId: Long): Flow<List<MonthlyPriceStats>> =
        priceDao.getMonthlyHistoryForProduct(productId)

    fun getDetailedPriceRecords(productId: Long? = null, storeId: Long? = null): Flow<List<ProductPriceRecord>> =
        priceDao.getDetailedPriceRecords(productId, storeId)
}
