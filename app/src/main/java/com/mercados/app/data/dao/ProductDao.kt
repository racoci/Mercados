package com.mercados.app.data.dao

import androidx.room.*
import com.mercados.app.data.entity.catalog.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlias(alias: ProductAliasEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnit(unit: UnitEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnits(units: List<UnitEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConversion(conversion: UnitConversionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertConversions(conversions: List<UnitConversionEntity>)

    @Query("SELECT * FROM product WHERE gtin = :gtin LIMIT 1")
    suspend fun getProductByGtin(gtin: String): ProductEntity?

    @Query("SELECT * FROM product WHERE normalizedName = :normalizedName LIMIT 1")
    suspend fun getProductByNormalizedName(normalizedName: String): ProductEntity?

    @Query("SELECT * FROM product WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: Long): ProductEntity?

    @Query("""
        SELECT p.* FROM product p
        INNER JOIN product_alias a ON a.productId = p.id
        WHERE (:storeId IS NULL OR a.storeId = :storeId)
          AND a.sourceCode = :sourceCode
        LIMIT 1
    """)
    suspend fun findProductByAliasCode(storeId: Long?, sourceCode: String): ProductEntity?

    @Query("""
        SELECT p.* FROM product p
        INNER JOIN product_alias a ON a.productId = p.id
        WHERE a.normalizedSourceName = :normalizedSourceName
        LIMIT 1
    """)
    suspend fun findProductByAliasNormalizedName(normalizedSourceName: String): ProductEntity?

    @Query("SELECT * FROM product_alias WHERE productId = :productId")
    suspend fun getAliasesForProduct(productId: Long): List<ProductAliasEntity>

    @Query("SELECT * FROM unit WHERE code = :code LIMIT 1")
    suspend fun getUnitByCode(code: String): UnitEntity?

    @Query("SELECT * FROM unit")
    suspend fun getAllUnits(): List<UnitEntity>

    @Query("SELECT * FROM unit_conversion WHERE fromUnitId = :fromId AND toUnitId = :toId LIMIT 1")
    suspend fun getConversion(fromId: Long, toId: Long): UnitConversionEntity?

    @Query("SELECT * FROM product ORDER BY canonicalName ASC")
    fun getAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM product WHERE canonicalName LIKE '%' || :query || '%' OR normalizedName LIKE '%' || :query || '%'")
    fun searchProducts(query: String): Flow<List<ProductEntity>>

    @Query("SELECT COUNT(*) FROM product")
    fun getProductCount(): Flow<Int>
}
