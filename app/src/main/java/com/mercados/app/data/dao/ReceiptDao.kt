package com.mercados.app.data.dao

import androidx.room.*
import com.mercados.app.data.entity.fiscal.*
import kotlinx.coroutines.flow.Flow

data class ReceiptWithDetails(
    @Embedded val receipt: ReceiptEntity,
    @Relation(
        parentColumn = "issuerId",
        entityColumn = "id"
    )
    val issuer: IssuerEntity?,
    @Relation(
        parentColumn = "consumerId",
        entityColumn = "id"
    )
    val consumer: ConsumerEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "receiptId"
    )
    val items: List<ReceiptItemEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "receiptId"
    )
    val payments: List<PaymentEntity>,
    @Relation(
        parentColumn = "rawDocumentId",
        entityColumn = "id"
    )
    val rawDocument: RawDocumentEntity? = null,
    @Relation(
        parentColumn = "sourceId",
        entityColumn = "id"
    )
    val importSource: ImportSourceEntity? = null
)

@Dao
interface ReceiptDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceipt(receipt: ReceiptEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIssuer(issuer: IssuerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConsumer(consumer: ConsumerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAddress(address: AddressEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceiptItem(item: ReceiptItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReceiptItems(items: List<ReceiptItemEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItemTax(tax: ItemTaxEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItemTaxes(taxes: List<ItemTaxEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImportSource(source: ImportSourceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRawDocument(raw: RawDocumentEntity): Long

    @Query("SELECT * FROM receipt WHERE accessKey = :accessKey LIMIT 1")
    suspend fun getByAccessKey(accessKey: String): ReceiptEntity?

    @Query("SELECT * FROM receipt WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ReceiptEntity?

    @Transaction
    @Query("SELECT * FROM receipt WHERE id = :id LIMIT 1")
    suspend fun getReceiptWithDetails(id: Long): ReceiptWithDetails?

    @Transaction
    @Query("SELECT * FROM receipt ORDER BY id DESC")
    fun getAllReceiptsWithDetails(): Flow<List<ReceiptWithDetails>>

    @Query("SELECT * FROM receipt ORDER BY id DESC")
    fun getAllReceipts(): Flow<List<ReceiptEntity>>

    @Query("SELECT * FROM receipt_item WHERE receiptId = :receiptId ORDER BY itemNumber ASC")
    suspend fun getItemsByReceiptId(receiptId: Long): List<ReceiptItemEntity>
    @Query("SELECT * FROM item_tax WHERE receiptItemId IN (SELECT id FROM receipt_item WHERE receiptId = :receiptId)")
    suspend fun getTaxesByReceiptId(receiptId: Long): List<ItemTaxEntity>


    @Query("SELECT COUNT(*) FROM receipt")
    fun getReceiptCount(): Flow<Int>

    @Query("DELETE FROM receipt WHERE id = :id")
    suspend fun deleteReceiptById(id: Long)

    @Query("DELETE FROM receipt_item WHERE receiptId = :receiptId")
    suspend fun deleteReceiptItemsByReceiptId(receiptId: Long)
}
