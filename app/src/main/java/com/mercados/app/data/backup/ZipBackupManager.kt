package com.mercados.app.data.backup

import androidx.room.withTransaction
import com.mercados.app.data.database.AppDatabase
import com.mercados.app.data.entity.catalog.*
import com.mercados.app.data.entity.fiscal.*
import com.mercados.app.data.entity.pricing.PriceObservationEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupStats(
    val receiptsCount: Int,
    val itemsCount: Int,
    val storesCount: Int,
    val productsCount: Int,
    val observationsCount: Int
)

object ZipBackupManager {

    /**
     * Exporta todos os dados das tabelas SQLite em um arquivo ZIP com CSVs.
     */
    suspend fun exportToZip(outputStream: OutputStream, database: AppDatabase): BackupStats = withContext(Dispatchers.IO) {
        val backupDao = database.backupDao()
        val zipOut = ZipOutputStream(outputStream)

        val receipts = backupDao.getAllReceipts()
        val items = backupDao.getAllReceiptItems()
        val stores = backupDao.getAllStores()
        val chains = backupDao.getAllStoreChains()
        val products = backupDao.getAllProducts()
        val aliases = backupDao.getAllProductAliases()
        val units = backupDao.getAllUnits()
        val conversions = backupDao.getAllUnitConversions()
        val observations = backupDao.getAllPriceObservations()
        val issuers = backupDao.getAllIssuers()
        val consumers = backupDao.getAllConsumers()
        val payments = backupDao.getAllPayments()
        val sources = backupDao.getAllImportSources()
        val rawDocs = backupDao.getAllRawDocuments()

        // 1. receipt.csv
        writeEntry(zipOut, "receipt.csv") {
            append(CsvHelper.toCsvLine(listOf(
                "id", "accessKey", "model", "series", "number", "issuedAt", "authorizedAt",
                "protocol", "emissionType", "environment", "status", "issuerId", "storeId",
                "consumerId", "totalProductsMinor", "totalTaxMinor", "totalDocumentMinor",
                "currency", "xmlVersion", "importedAt", "sourceUrl", "savedHtmlPath", "sourceId", "rawDocumentId"
            )))
            receipts.forEach {
                append(CsvHelper.toCsvLine(listOf(
                    it.id, it.accessKey, it.model, it.series, it.number, it.issuedAt, it.authorizedAt,
                    it.protocol, it.emissionType, it.environment, it.status, it.issuerId, it.storeId,
                    it.consumerId, it.totalProductsMinor, it.totalTaxMinor, it.totalDocumentMinor,
                    it.currency, it.xmlVersion, it.importedAt, it.sourceUrl, it.savedHtmlPath, it.sourceId, it.rawDocumentId
                )))
            }
        }

        // 2. store.csv
        writeEntry(zipOut, "store.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "taxId", "branchCode", "name", "legalName", "addressId", "chainId", "active")))
            stores.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.taxId, it.branchCode, it.name, it.legalName, it.addressId, it.chainId, it.active)))
            }
        }

        // 3. product.csv
        writeEntry(zipOut, "product.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "canonicalName", "normalizedName", "gtin", "baseUnitId", "createdAt")))
            products.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.canonicalName, it.normalizedName, it.gtin, it.baseUnitId, it.createdAt)))
            }
        }

        // 4. product_alias.csv
        writeEntry(zipOut, "product_alias.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "productId", "storeId", "sourceCode", "sourceName", "normalizedSourceName", "sourceGtin", "matchingMethod")))
            aliases.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.productId, it.storeId, it.sourceCode, it.sourceName, it.normalizedSourceName, it.sourceGtin, it.matchingMethod)))
            }
        }

        // 5. receipt_item.csv
        writeEntry(zipOut, "receipt_item.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "receiptId", "itemNumber", "productId", "storeId", "sourceCode", "sourceName", "quantity", "commercialUnit", "unitPrice", "netAmountMinor")))
            items.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.receiptId, it.itemNumber, it.productId, it.storeId, it.sourceCode, it.sourceName, it.quantity, it.commercialUnit, it.unitPrice, it.netAmountMinor)))
            }
        }

        // 6. price_observation.csv
        writeEntry(zipOut, "price_observation.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "receiptItemId", "productId", "storeId", "observedAt", "observationType", "quantity", "purchaseUnitId", "totalPriceMinor", "baseUnitId", "normalizedQuantity", "pricePerBaseUnitMicros", "currency")))
            observations.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.receiptItemId, it.productId, it.storeId, it.observedAt, it.observationType, it.quantity, it.purchaseUnitId, it.totalPriceMinor, it.baseUnitId, it.normalizedQuantity, it.pricePerBaseUnitMicros, it.currency)))
            }
        }

        // 7. unit.csv
        writeEntry(zipOut, "unit.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "code", "name", "dimension", "canonicalCode")))
            units.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.code, it.name, it.dimension, it.canonicalCode)))
            }
        }

        // 8. issuer.csv
        writeEntry(zipOut, "issuer.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "taxId", "legalName", "tradeName")))
            issuers.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.taxId, it.legalName, it.tradeName)))
            }
        }

        // 9. consumer.csv
        writeEntry(zipOut, "consumer.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "taxId", "name")))
            consumers.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.taxId, it.name)))
            }
        }

        // 10. payment.csv
        writeEntry(zipOut, "payment.csv") {
            append(CsvHelper.toCsvLine(listOf("id", "receiptId", "methodDescription", "amountMinor")))
            payments.forEach {
                append(CsvHelper.toCsvLine(listOf(it.id, it.receiptId, it.methodDescription, it.amountMinor)))
            }
        }

        zipOut.finish()
        zipOut.flush()

        BackupStats(
            receiptsCount = receipts.size,
            itemsCount = items.size,
            storesCount = stores.size,
            productsCount = products.size,
            observationsCount = observations.size
        )
    }

    /**
     * Importa dados a partir de um arquivo ZIP contendo CSVs.
     */
    suspend fun importFromZip(inputStream: InputStream, database: AppDatabase): BackupStats = withContext(Dispatchers.IO) {
        val backupDao = database.backupDao()
        val zipIn = ZipInputStream(inputStream)
        var entry: ZipEntry? = zipIn.nextEntry

        val filesContent = mutableMapOf<String, String>()

        while (entry != null) {
            val fileName = entry.name.substringAfterLast("/")
            val content = zipIn.bufferedReader(StandardCharsets.UTF_8).readText()
            filesContent[fileName] = content
            zipIn.closeEntry()
            entry = zipIn.nextEntry
        }

        var importedReceipts = 0
        var importedItems = 0
        var importedStores = 0
        var importedProducts = 0
        var importedObservations = 0

        database.withTransaction {
            // Importa lojas primeiro
            filesContent["store.csv"]?.let { csv ->
                val rows = CsvHelper.parseCsv(csv).drop(1)
                val list = rows.mapNotNull { cols ->
                    if (cols.size >= 5) {
                        StoreEntity(
                            id = cols[0].toLongOrNull() ?: 0L,
                            taxId = cols[1].ifBlank { null },
                            branchCode = cols.getOrNull(2) ?: "0001",
                            name = cols[3],
                            legalName = cols[4].ifBlank { null },
                            addressId = cols.getOrNull(5)?.toLongOrNull(),
                            chainId = cols.getOrNull(6)?.toLongOrNull(),
                            active = cols.getOrNull(7)?.toBoolean() ?: true
                        )
                    } else null
                }
                backupDao.insertAllStores(list)
                importedStores = list.size
            }

            // Importa unidades
            filesContent["unit.csv"]?.let { csv ->
                val rows = CsvHelper.parseCsv(csv).drop(1)
                val list = rows.mapNotNull { cols ->
                    if (cols.size >= 5) {
                        UnitEntity(
                            id = cols[0].toLongOrNull() ?: 0L,
                            code = cols[1],
                            name = cols[2],
                            dimension = cols[3],
                            canonicalCode = cols[4]
                        )
                    } else null
                }
                backupDao.insertAllUnits(list)
            }

            // Importa produtos
            filesContent["product.csv"]?.let { csv ->
                val rows = CsvHelper.parseCsv(csv).drop(1)
                val list = rows.mapNotNull { cols ->
                    if (cols.size >= 3) {
                        ProductEntity(
                            id = cols[0].toLongOrNull() ?: 0L,
                            canonicalName = cols[1],
                            normalizedName = cols[2],
                            gtin = cols.getOrNull(3)?.ifBlank { null },
                            baseUnitId = cols.getOrNull(4)?.toLongOrNull(),
                            createdAt = cols.getOrNull(5) ?: ""
                        )
                    } else null
                }
                backupDao.insertAllProducts(list)
                importedProducts = list.size
            }

            // Importa aliases
            filesContent["product_alias.csv"]?.let { csv ->
                val rows = CsvHelper.parseCsv(csv).drop(1)
                val list = rows.mapNotNull { cols ->
                    if (cols.size >= 6) {
                        ProductAliasEntity(
                            id = cols[0].toLongOrNull() ?: 0L,
                            productId = cols[1].toLongOrNull() ?: 0L,
                            storeId = cols[2].toLongOrNull(),
                            sourceCode = cols[3].ifBlank { null },
                            sourceName = cols[4],
                            normalizedSourceName = cols[5],
                            sourceGtin = cols.getOrNull(6)?.ifBlank { null },
                            matchingMethod = cols.getOrNull(7) ?: "import"
                        )
                    } else null
                }
                backupDao.insertAllProductAliases(list)
            }

            // Importa recibos
            filesContent["receipt.csv"]?.let { csv ->
                val rows = CsvHelper.parseCsv(csv).drop(1)
                val list = rows.mapNotNull { cols ->
                    if (cols.size >= 6) {
                        ReceiptEntity(
                            id = cols[0].toLongOrNull() ?: 0L,
                            accessKey = cols[1].ifBlank { null },
                            model = cols.getOrNull(2),
                            series = cols.getOrNull(3),
                            number = cols.getOrNull(4),
                            issuedAt = cols.getOrNull(5),
                            authorizedAt = cols.getOrNull(6),
                            protocol = cols.getOrNull(7),
                            emissionType = cols.getOrNull(8),
                            environment = cols.getOrNull(9),
                            status = cols.getOrNull(10),
                            issuerId = cols.getOrNull(11)?.toLongOrNull(),
                            storeId = cols.getOrNull(12)?.toLongOrNull(),
                            consumerId = cols.getOrNull(13)?.toLongOrNull(),
                            totalProductsMinor = cols.getOrNull(14)?.toLongOrNull(),
                            totalTaxMinor = cols.getOrNull(15)?.toLongOrNull(),
                            totalDocumentMinor = cols.getOrNull(16)?.toLongOrNull(),
                            currency = cols.getOrNull(17) ?: "BRL",
                            xmlVersion = cols.getOrNull(18),
                            importedAt = cols.getOrNull(19) ?: "",
                            sourceUrl = cols.getOrNull(20)?.ifBlank { null },
                            savedHtmlPath = cols.getOrNull(21)?.ifBlank { null },
                            sourceId = cols.getOrNull(22)?.toLongOrNull(),
                            rawDocumentId = cols.getOrNull(23)?.toLongOrNull()
                        )
                    } else null
                }
                backupDao.insertAllReceipts(list)
                importedReceipts = list.size
            }

            // Importa itens de recibo
            filesContent["receipt_item.csv"]?.let { csv ->
                val rows = CsvHelper.parseCsv(csv).drop(1)
                val list = rows.mapNotNull { cols ->
                    if (cols.size >= 7) {
                        ReceiptItemEntity(
                            id = cols[0].toLongOrNull() ?: 0L,
                            receiptId = cols[1].toLongOrNull() ?: 0L,
                            itemNumber = cols[2].toIntOrNull() ?: 1,
                            productId = cols[3].toLongOrNull(),
                            storeId = cols[4].toLongOrNull(),
                            sourceCode = cols[5].ifBlank { null },
                            sourceName = cols[6],
                            quantity = cols.getOrNull(7) ?: "1",
                            commercialUnit = cols.getOrNull(8),
                            unitPrice = cols.getOrNull(9),
                            netAmountMinor = cols.getOrNull(10)?.toLongOrNull()
                        )
                    } else null
                }
                backupDao.insertAllReceiptItems(list)
                importedItems = list.size
            }

            // Importa observações de preço
            filesContent["price_observation.csv"]?.let { csv ->
                val rows = CsvHelper.parseCsv(csv).drop(1)
                val list = rows.mapNotNull { cols ->
                    if (cols.size >= 7) {
                        PriceObservationEntity(
                            id = cols[0].toLongOrNull() ?: 0L,
                            receiptItemId = cols[1].toLongOrNull(),
                            productId = cols[2].toLongOrNull() ?: 0L,
                            storeId = cols[3].toLongOrNull() ?: 0L,
                            observedAt = cols[4],
                            observationType = cols[5],
                            quantity = cols[6],
                            purchaseUnitId = cols.getOrNull(7)?.toLongOrNull(),
                            totalPriceMinor = cols.getOrNull(8)?.toLongOrNull() ?: 0L,
                            baseUnitId = cols.getOrNull(9)?.toLongOrNull(),
                            normalizedQuantity = cols.getOrNull(10),
                            pricePerBaseUnitMicros = cols.getOrNull(11)?.toLongOrNull(),
                            currency = cols.getOrNull(12) ?: "BRL"
                        )
                    } else null
                }
                backupDao.insertAllPriceObservations(list)
                importedObservations = list.size
            }
        }

        BackupStats(
            receiptsCount = importedReceipts,
            itemsCount = importedItems,
            storesCount = importedStores,
            productsCount = importedProducts,
            observationsCount = importedObservations
        )
    }

    private fun writeEntry(zipOut: ZipOutputStream, fileName: String, block: StringBuilder.() -> Unit) {
        val sb = StringBuilder()
        sb.block()
        val entry = ZipEntry(fileName)
        zipOut.putNextEntry(entry)
        zipOut.write(sb.toString().toByteArray(StandardCharsets.UTF_8))
        zipOut.closeEntry()
    }
}
