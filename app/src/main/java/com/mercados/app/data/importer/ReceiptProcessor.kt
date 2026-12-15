package com.mercados.app.data.importer

import androidx.room.withTransaction
import com.mercados.app.data.database.AppDatabase
import com.mercados.app.data.entity.catalog.StoreEntity
import com.mercados.app.data.entity.fiscal.*
import com.mercados.app.data.entity.pricing.PriceObservationEntity
import com.mercados.app.domain.normalization.PriceNormalizer
import com.mercados.app.domain.normalization.ProductMatcher
import com.mercados.app.domain.normalization.UnitNormalizer
import java.math.BigDecimal
import java.security.MessageDigest
import java.time.Instant

object ReceiptProcessor {

    /**
     * Processa e persiste atomicamente a nota fiscal e suas entidades analíticas.
     * Retorna o ID da ReceiptEntity criada ou já existente.
     */
    suspend fun processAndSave(
        database: AppDatabase,
        parsed: ParsedNfce,
        sourceType: String = "QR_URL",
        sourceUrl: String? = null,
        context: android.content.Context? = null
    ): Long {
        val receiptDao = database.receiptDao()
        val storeDao = database.storeDao()
        val productDao = database.productDao()
        val priceDao = database.priceObservationDao()

        // 1. Verificar deduplicação por accessKey
        if (parsed.accessKey.isNotBlank()) {
            val existing = receiptDao.getByAccessKey(parsed.accessKey)
            if (existing != null) {
                return existing.id
            }
        }

        val nowIso = Instant.now().toString()
        val contentSha256 = sha256(parsed.rawContent)

        // Salvar HTML fisicamente no armazenamento do usuário
        val savedFile = if (context != null && parsed.rawContent.isNotBlank()) {
            try {
                com.mercados.app.data.storage.HtmlStorageManager.saveHtmlToFile(
                    context = context,
                    accessKey = parsed.accessKey,
                    number = parsed.number,
                    htmlContent = parsed.rawContent
                )
            } catch (e: Exception) {
                null
            }
        } else null
        val savedHtmlPath = savedFile?.absolutePath

        return database.withTransaction {
            // 2. Raw Document & Import Source
            val rawDocId = receiptDao.insertRawDocument(
                RawDocumentEntity(
                    mediaType = "text/html",
                    storageUri = savedHtmlPath ?: sourceUrl,
                    sha256 = contentSha256,
                    rawContent = parsed.rawContent,
                    capturedAt = nowIso,
                    byteSize = parsed.rawContent.toByteArray().size.toLong(),
                    encrypted = false
                )
            )
            val sourceId = receiptDao.insertImportSource(
                ImportSourceEntity(
                    sourceType = sourceType,
                    originalUrl = sourceUrl,
                    importedAt = nowIso,
                    parserVersion = "1.0",
                    extractionConfidence = 1.0,
                    contentHash = contentSha256
                )
            )

            // 3. Estabelecimento / Emitente
            val cleanCnpj = parsed.issuerTaxId.replace(Regex("[^0-9]"), "")
            var store = if (cleanCnpj.isNotBlank()) {
                storeDao.getStoreByTaxId(cleanCnpj)
            } else null

            if (store == null) {
                val storeId = storeDao.insertStore(
                    StoreEntity(
                        taxId = cleanCnpj,
                        branchCode = if (cleanCnpj.length >= 12) cleanCnpj.takeLast(6).take(4) else "0001",
                        name = parsed.issuerName,
                        legalName = parsed.issuerName,
                        addressId = null,
                        active = true
                    )
                )
                store = storeDao.getStoreById(storeId)!!
            }

            val issuerId = receiptDao.insertIssuer(
                IssuerEntity(
                    taxId = parsed.issuerTaxId,
                    legalName = parsed.issuerName,
                    tradeName = parsed.issuerName,
                    stateRegistration = null,
                    taxRegime = null,
                    phone = null,
                    email = null,
                    addressId = null
                )
            )

            // 4. Consumidor (se presente)
            val consumerId = if (!parsed.consumerTaxId.isNullOrBlank() || !parsed.consumerName.isNullOrBlank()) {
                receiptDao.insertConsumer(
                    ConsumerEntity(
                        taxId = parsed.consumerTaxId,
                        name = parsed.consumerName,
                        email = null
                    )
                )
            } else null

            // 5. Receipt Fiscal Entity (reaproveita ID existente para enriquecimento limpo)
            val existingReceipt = if (parsed.accessKey.isNotBlank()) receiptDao.getByAccessKey(parsed.accessKey) else null
            val receipt = ReceiptEntity(
                id = existingReceipt?.id ?: 0L,
                accessKey = parsed.accessKey.ifBlank { existingReceipt?.accessKey },
                model = "65",
                series = parsed.series ?: existingReceipt?.series,
                number = parsed.number ?: existingReceipt?.number,
                issuedAt = parsed.issuedAt ?: existingReceipt?.issuedAt ?: nowIso,
                authorizedAt = parsed.authorizedAt ?: existingReceipt?.authorizedAt,
                protocol = parsed.protocol ?: existingReceipt?.protocol,
                emissionType = parsed.emissionType ?: existingReceipt?.emissionType,
                environment = parsed.environment ?: existingReceipt?.environment,
                status = "AUTORIZADA",
                issuerId = issuerId,
                storeId = store.id,
                consumerId = consumerId ?: existingReceipt?.consumerId,
                totalProductsMinor = parsed.totalAmountMinor ?: existingReceipt?.totalProductsMinor,
                totalDiscountMinor = existingReceipt?.totalDiscountMinor ?: 0L,
                totalFreightMinor = existingReceipt?.totalFreightMinor ?: 0L,
                totalOtherMinor = existingReceipt?.totalOtherMinor ?: 0L,
                totalTaxMinor = parsed.totalTaxesMinor ?: existingReceipt?.totalTaxMinor,
                totalDocumentMinor = parsed.totalAmountMinor ?: existingReceipt?.totalDocumentMinor,
                currency = "BRL",
                xmlVersion = parsed.xmlVersion ?: existingReceipt?.xmlVersion ?: "4.00",
                importedAt = existingReceipt?.importedAt ?: nowIso,
                lastScannedAt = nowIso,
                sourceUrl = sourceUrl ?: existingReceipt?.sourceUrl,
                savedHtmlPath = savedHtmlPath ?: existingReceipt?.savedHtmlPath,
                sourceId = sourceId,
                rawDocumentId = rawDocId ?: existingReceipt?.rawDocumentId
            )
            val receiptId = receiptDao.insertReceipt(receipt)

            // 6. Pagamento
            if (parsed.paymentMethod != null || parsed.paymentAmountMinor != null) {
                receiptDao.insertPayment(
                    PaymentEntity(
                        receiptId = receiptId,
                        methodCode = null,
                        methodDescription = parsed.paymentMethod ?: "Pagamento",
                        amountMinor = parsed.paymentAmountMinor ?: parsed.totalAmountMinor,
                        cardBrand = null,
                        authorizationCode = null,
                        acquirerTaxId = null,
                        integrationType = null
                    )
                )
            }

            // 7. Processar itens fiscais e observações analíticas de preço
            val existingItemsMap = if (existingReceipt != null) {
                receiptDao.getItemsByReceiptId(existingReceipt.id).associateBy { it.itemNumber }
            } else {
                emptyMap()
            }
            val allUnits = productDao.getAllUnits()

            for (item in parsed.items) {
                val qtyBigDecimal = try {
                    BigDecimal(item.quantity)
                } catch (e: Exception) {
                    BigDecimal.ONE
                }

                // Normalização dimensional da unidade (ex: g -> kg)
                val unitNorm = UnitNormalizer.normalizeQuantity(
                    quantity = qtyBigDecimal,
                    unitCode = item.unit ?: "UN",
                    units = allUnits
                )

                // Resolução do produto canônico e alias
                val (product, _) = ProductMatcher.resolveOrCreateProduct(
                    productDao = productDao,
                    storeId = store.id,
                    sourceCode = item.code,
                    sourceName = item.name,
                    sourceGtin = item.gtin,
                    unitId = unitNorm.baseUnitId
                )

                // Persistir o item fiscal original (preserva fidelidade da nota e faz merge se já existe)
                val existingItem = existingItemsMap[item.itemNumber]
                val receiptItemId = receiptDao.insertReceiptItem(
                    ReceiptItemEntity(
                        id = existingItem?.id ?: 0L,
                        receiptId = receiptId,
                        itemNumber = item.itemNumber,
                        productId = product.id,
                        storeId = store.id,
                        sourceCode = item.code ?: existingItem?.sourceCode,
                        sourceName = item.name,
                        sourceGtin = item.gtin ?: existingItem?.sourceGtin,
                        sourceNcm = item.ncm ?: existingItem?.sourceNcm,
                        sourceCfop = item.cfop ?: existingItem?.sourceCfop,
                        sourceCest = item.cest ?: existingItem?.sourceCest,
                        quantity = item.quantity,
                        commercialUnit = item.unit,
                        taxableQuantity = item.quantity,
                        taxableUnit = item.unit,
                        unitPrice = item.unitPrice,
                        taxableUnitPrice = item.unitPrice,
                        grossAmountMinor = item.totalAmountMinor,
                        discountMinor = 0L,
                        freightMinor = 0L,
                        insuranceMinor = 0L,
                        otherAmountMinor = 0L,
                        netAmountMinor = item.totalAmountMinor,
                        isIncludedInTotal = true,
                        itemNotes = null
                    )
                )

                // Persistir tributos discriminados do item se disponíveis
                if (item.taxes.isNotEmpty()) {
                    val taxEntities = item.taxes.map { tax ->
                        ItemTaxEntity(
                            receiptItemId = receiptItemId,
                            taxType = tax.taxType,
                            taxSituationCode = tax.taxSituationCode,
                            originCode = null,
                            baseAmountMinor = tax.baseAmountMinor,
                            rate = tax.rate,
                            amountMinor = tax.amountMinor
                        )
                    }
                    receiptDao.insertItemTaxes(taxEntities)
                }

                // Calcular observação analítica de preço por unidade-base em micros
                val pricePerBaseMicros = if (item.totalAmountMinor != null) {
                    PriceNormalizer.calculatePricePerBaseUnitMicros(
                        totalMinor = item.totalAmountMinor,
                        normalizedQuantity = unitNorm.normalizedQuantity
                    )
                } else null

                // Persistir observação analítica de preço
                priceDao.insertObservation(
                    PriceObservationEntity(
                        receiptItemId = receiptItemId,
                        productId = product.id,
                        storeId = store.id,
                        observedAt = parsed.issuedAt ?: nowIso,
                        observationType = "receipt",
                        quantity = item.quantity,
                        purchaseUnitId = allUnits.find { it.code.equals(item.unit, ignoreCase = true) }?.id,
                        totalPriceMinor = item.totalAmountMinor ?: 0L,
                        discountMinor = 0L,
                        baseUnitId = unitNorm.baseUnitId,
                        normalizedQuantity = unitNorm.normalizedQuantity.toPlainString(),
                        pricePerBaseUnitMicros = pricePerBaseMicros,
                        currency = "BRL",
                        confidence = 1.0,
                        calculationVersion = 1
                    )
                )
            }

            receiptId
        }
    }

    private fun sha256(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(content.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }
}
