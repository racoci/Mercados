package com.mercados.app.data.importer

import android.content.Context
import android.net.Uri
import com.mercados.app.data.database.AppDatabase
import com.mercados.app.data.network.NfceApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

data class BatchItemResult(
    val uri: Uri,
    val isSuccess: Boolean,
    val accessKey: String? = null,
    val storeName: String? = null,
    val totalAmountMinor: Long? = null,
    val errorMessage: String? = null
)

data class BatchProgress(
    val current: Int,
    val total: Int,
    val lastItem: BatchItemResult?,
    val isFinished: Boolean = false,
    val successCount: Int = 0,
    val failureCount: Int = 0
)

class BatchPhotoProcessor(
    private val context: Context,
    private val database: AppDatabase,
    private val apiService: NfceApiService = NfceApiService.create()
) {

    /**
     * Processa em lote uma lista de fotos contendo QR Codes de notas fiscais.
     */
    fun processBatch(uris: List<Uri>): Flow<BatchProgress> = flow {
        val total = uris.size
        var successCount = 0
        var failureCount = 0

        uris.forEachIndexed { index, uri ->
            emit(BatchProgress(index, total, null, isFinished = false, successCount, failureCount))

            var itemResult: BatchItemResult
            try {
                // 1. Escanear QR Code da foto (ML Kit com fallback ZXing)
                val qrText = QrCodeScannerManager.scanFromUri(context, uri)
                if (qrText.isNullOrBlank()) {
                    itemResult = BatchItemResult(
                        uri = uri,
                        isSuccess = false,
                        errorMessage = "Nenhum QR Code legível encontrado na foto."
                    )
                    failureCount++
                } else {
                    // 2. Normalizar URL ou chave
                    val accessKey = QrCodeHelper.extractAccessKey(qrText)
                    val url = QrCodeHelper.normalizeUrl(qrText)

                    // 3. Buscar HTML na SEFAZ SP
                    val html = apiService.fetchReceiptHtml(url)

                    // 4. Parsear HTML da nota
                    val parsed = HtmlReceiptParser.parse(html, fallbackAccessKey = accessKey)

                    // 5. Salvar nota, catálogo e observações de preço
                    ReceiptProcessor.processAndSave(
                        database = database,
                        parsed = parsed,
                        sourceType = "QR_PHOTO",
                        sourceUrl = url,
                        context = context
                    )

                    successCount++
                    itemResult = BatchItemResult(
                        uri = uri,
                        isSuccess = true,
                        accessKey = parsed.accessKey,
                        storeName = parsed.issuerName,
                        totalAmountMinor = parsed.totalAmountMinor
                    )
                }
            } catch (e: Exception) {
                failureCount++
                itemResult = BatchItemResult(
                    uri = uri,
                    isSuccess = false,
                    errorMessage = e.message ?: "Erro ao processar imagem ou consultar nota."
                )
            }

            emit(BatchProgress(index + 1, total, itemResult, isFinished = false, successCount, failureCount))
        }

        emit(BatchProgress(total, total, null, isFinished = true, successCount, failureCount))
    }.flowOn(Dispatchers.IO)
}
