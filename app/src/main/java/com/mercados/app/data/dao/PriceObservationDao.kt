package com.mercados.app.data.dao

import androidx.room.*
import com.mercados.app.data.entity.pricing.PriceAdjustmentEntity
import com.mercados.app.data.entity.pricing.PriceObservationEntity
import kotlinx.coroutines.flow.Flow

data class StorePriceComparison(
    @ColumnInfo(name = "store_id") val storeId: Long,
    @ColumnInfo(name = "store_name") val storeName: String,
    @ColumnInfo(name = "lowest_price") val lowestPriceMicros: Long,
    @ColumnInfo(name = "average_price") val averagePriceMicros: Long,
    @ColumnInfo(name = "observations") val observations: Int,
    @ColumnInfo(name = "last_observed_at") val lastObservedAt: String?
)

data class MonthlyPriceStats(
    @ColumnInfo(name = "month") val month: String,
    @ColumnInfo(name = "average_price") val averagePriceMicros: Double,
    @ColumnInfo(name = "minimum_price") val minimumPriceMicros: Long,
    @ColumnInfo(name = "maximum_price") val maximumPriceMicros: Long,
    @ColumnInfo(name = "sample_count") val sampleCount: Int
)

data class ProductPriceRecord(
    val observationId: Long,
    val productId: Long,
    val productName: String,
    val storeId: Long,
    val storeName: String,
    val observedAt: String,
    val quantity: String,
    val unitCode: String?,
    val totalPriceMinor: Long,
    val pricePerBaseUnitMicros: Long?,
    val baseUnitCode: String?
)

@Dao
interface PriceObservationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObservation(observation: PriceObservationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertObservations(observations: List<PriceObservationEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdjustment(adjustment: PriceAdjustmentEntity): Long

    @Query("""
        SELECT
            s.id AS store_id,
            s.name AS store_name,
            MIN(p.pricePerBaseUnitMicros) AS lowest_price,
            CAST(AVG(p.pricePerBaseUnitMicros) AS INTEGER) AS average_price,
            COUNT(*) AS observations,
            MAX(p.observedAt) AS last_observed_at
        FROM price_observation p
        JOIN store s ON s.id = p.storeId
        WHERE p.productId = :productId
          AND p.pricePerBaseUnitMicros IS NOT NULL
        GROUP BY s.id
        ORDER BY lowest_price ASC
    """)
    fun getStoreComparisonForProduct(productId: Long): Flow<List<StorePriceComparison>>

    @Query("""
        SELECT
            substr(p.observedAt, 1, 7) AS month,
            AVG(p.pricePerBaseUnitMicros) AS average_price,
            MIN(p.pricePerBaseUnitMicros) AS minimum_price,
            MAX(p.pricePerBaseUnitMicros) AS maximum_price,
            COUNT(*) AS sample_count
        FROM price_observation p
        WHERE p.productId = :productId
          AND p.pricePerBaseUnitMicros IS NOT NULL
        GROUP BY substr(p.observedAt, 1, 7)
        ORDER BY month ASC
    """)
    fun getMonthlyHistoryForProduct(productId: Long): Flow<List<MonthlyPriceStats>>

    @Query("""
        SELECT
            p.id AS observationId,
            prod.id AS productId,
            prod.canonicalName AS productName,
            s.id AS storeId,
            s.name AS storeName,
            p.observedAt AS observedAt,
            p.quantity AS quantity,
            u.code AS unitCode,
            p.totalPriceMinor AS totalPriceMinor,
            p.pricePerBaseUnitMicros AS pricePerBaseUnitMicros,
            bu.code AS baseUnitCode
        FROM price_observation p
        JOIN product prod ON prod.id = p.productId
        JOIN store s ON s.id = p.storeId
        LEFT JOIN unit u ON u.id = p.purchaseUnitId
        LEFT JOIN unit bu ON bu.id = p.baseUnitId
        WHERE (:productId IS NULL OR p.productId = :productId)
          AND (:storeId IS NULL OR p.storeId = :storeId)
        ORDER BY p.observedAt DESC
    """)
    fun getDetailedPriceRecords(productId: Long? = null, storeId: Long? = null): Flow<List<ProductPriceRecord>>

    @Query("SELECT COUNT(*) FROM price_observation")
    fun getObservationCount(): Flow<Int>
}
