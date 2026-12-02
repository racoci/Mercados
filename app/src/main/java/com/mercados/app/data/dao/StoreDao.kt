package com.mercados.app.data.dao

import androidx.room.*
import com.mercados.app.data.entity.catalog.StoreEntity
import com.mercados.app.data.entity.catalog.StoreChainEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StoreDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStore(store: StoreEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChain(chain: StoreChainEntity): Long

    @Query("SELECT * FROM store WHERE taxId = :taxId AND branchCode = :branchCode LIMIT 1")
    suspend fun getStoreByTaxIdAndBranch(taxId: String, branchCode: String): StoreEntity?

    @Query("SELECT * FROM store WHERE taxId = :taxId LIMIT 1")
    suspend fun getStoreByTaxId(taxId: String): StoreEntity?

    @Query("SELECT * FROM store WHERE id = :id LIMIT 1")
    suspend fun getStoreById(id: Long): StoreEntity?

    @Query("SELECT * FROM store WHERE active = 1 ORDER BY name ASC")
    fun getAllStores(): Flow<List<StoreEntity>>

    @Query("SELECT COUNT(*) FROM store")
    fun getStoreCount(): Flow<Int>
}
