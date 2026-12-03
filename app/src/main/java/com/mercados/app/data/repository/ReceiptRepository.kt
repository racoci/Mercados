package com.mercados.app.data.repository

import com.mercados.app.data.dao.ReceiptDao
import com.mercados.app.data.dao.ReceiptWithDetails
import com.mercados.app.data.database.AppDatabase
import com.mercados.app.data.entity.fiscal.ReceiptEntity
import com.mercados.app.data.importer.HtmlReceiptParser
import com.mercados.app.data.importer.QrCodeHelper
import com.mercados.app.data.importer.ReceiptProcessor
import com.mercados.app.data.network.NfceApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class ReceiptRepository(
    private val context: android.content.Context? = null,
    private val database: AppDatabase,
    private val apiService: NfceApiService = NfceApiService.create()
) {
    private val receiptDao: ReceiptDao = database.receiptDao()

    fun getAllReceiptsWithDetails(): Flow<List<ReceiptWithDetails>> =
        receiptDao.getAllReceiptsWithDetails()

    fun getAllReceipts(): Flow<List<ReceiptEntity>> =
        receiptDao.getAllReceipts()

    suspend fun getReceiptDetails(id: Long): ReceiptWithDetails? = withContext(Dispatchers.IO) {
        receiptDao.getReceiptWithDetails(id)
    }

    /**
     * Importa uma nota fiscal a partir da URL do QR Code ou chave.
     */
    suspend fun importFromUrlOrKey(rawInput: String): Long = withContext(Dispatchers.IO) {
        val accessKey = QrCodeHelper.extractAccessKey(rawInput)
        val url = QrCodeHelper.normalizeUrl(rawInput)

        // Requisição HTTP via Retrofit à consulta pública da Fazenda SP
        val htmlContent = apiService.fetchReceiptHtml(url)
        val parsed = HtmlReceiptParser.parse(htmlContent, fallbackAccessKey = accessKey)

        ReceiptProcessor.processAndSave(
            database = database,
            parsed = parsed,
            sourceType = "QR_URL",
            sourceUrl = url,
            context = context
        )
    }

    /**
     * Importa diretamente de HTML ou texto bruto da nota fiscal.
     */
    suspend fun importFromRawText(rawTextOrHtml: String, fallbackKey: String? = null): Long = withContext(Dispatchers.IO) {
        val parsed = HtmlReceiptParser.parse(rawTextOrHtml, fallbackAccessKey = fallbackKey)
        ReceiptProcessor.processAndSave(
            database = database,
            parsed = parsed,
            sourceType = "TEXT_IMPORT",
            sourceUrl = null,
            context = context
        )
    }

    /**
     * Enriquece uma nota fiscal existente com os dados de abas completas (NCM, CFOP, CEST, GTIN).
     */
    suspend fun enrichReceiptWithHtml(receiptId: Long, fullHtml: String): Long = withContext(Dispatchers.IO) {
        val existing = receiptDao.getById(receiptId) ?: error("Nota não encontrada: id $receiptId")
        val parsed = HtmlReceiptParser.parse(fullHtml, fallbackAccessKey = existing.accessKey)
        ReceiptProcessor.processAndSave(
            database = database,
            parsed = parsed,
            sourceType = "TABBED_AUTOMATION",
            sourceUrl = existing.sourceUrl,
            context = context
        )
    }

    suspend fun getItemTaxesForReceipt(receiptId: Long): List<com.mercados.app.data.entity.fiscal.ItemTaxEntity> = withContext(Dispatchers.IO) {
        receiptDao.getTaxesByReceiptId(receiptId)
    }

    suspend fun deleteReceipt(receiptId: Long) = withContext(Dispatchers.IO) {
        receiptDao.deleteReceiptItemsByReceiptId(receiptId)
        receiptDao.deleteReceiptById(receiptId)
    }
}
