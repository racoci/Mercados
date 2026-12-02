package com.mercados.app.data.dao

import androidx.room.*
import com.mercados.app.data.entity.catalog.*
import com.mercados.app.data.entity.fiscal.*
import com.mercados.app.data.entity.pricing.*

@Dao
interface BackupDao {
    @Query("SELECT * FROM receipt")
    suspend fun getAllReceipts(): List<ReceiptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReceipts(list: List<ReceiptEntity>)

    @Query("SELECT * FROM issuer")
    suspend fun getAllIssuers(): List<IssuerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllIssuers(list: List<IssuerEntity>)

    @Query("SELECT * FROM consumer")
    suspend fun getAllConsumers(): List<ConsumerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllConsumers(list: List<ConsumerEntity>)

    @Query("SELECT * FROM address")
    suspend fun getAllAddresses(): List<AddressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllAddresses(list: List<AddressEntity>)

    @Query("SELECT * FROM payment")
    suspend fun getAllPayments(): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPayments(list: List<PaymentEntity>)

    @Query("SELECT * FROM receipt_item")
    suspend fun getAllReceiptItems(): List<ReceiptItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReceiptItems(list: List<ReceiptItemEntity>)

    @Query("SELECT * FROM item_tax")
    suspend fun getAllItemTaxes(): List<ItemTaxEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllItemTaxes(list: List<ItemTaxEntity>)

    @Query("SELECT * FROM store")
    suspend fun getAllStores(): List<StoreEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllStores(list: List<StoreEntity>)

    @Query("SELECT * FROM store_chain")
    suspend fun getAllStoreChains(): List<StoreChainEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllStoreChains(list: List<StoreChainEntity>)

    @Query("SELECT * FROM product")
    suspend fun getAllProducts(): List<ProductEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllProducts(list: List<ProductEntity>)

    @Query("SELECT * FROM product_alias")
    suspend fun getAllProductAliases(): List<ProductAliasEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllProductAliases(list: List<ProductAliasEntity>)

    @Query("SELECT * FROM unit")
    suspend fun getAllUnits(): List<UnitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllUnits(list: List<UnitEntity>)

    @Query("SELECT * FROM unit_conversion")
    suspend fun getAllUnitConversions(): List<UnitConversionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllUnitConversions(list: List<UnitConversionEntity>)

    @Query("SELECT * FROM price_observation")
    suspend fun getAllPriceObservations(): List<PriceObservationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPriceObservations(list: List<PriceObservationEntity>)

    @Query("SELECT * FROM import_source")
    suspend fun getAllImportSources(): List<ImportSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllImportSources(list: List<ImportSourceEntity>)

    @Query("SELECT * FROM raw_document")
    suspend fun getAllRawDocuments(): List<RawDocumentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllRawDocuments(list: List<RawDocumentEntity>)
}
