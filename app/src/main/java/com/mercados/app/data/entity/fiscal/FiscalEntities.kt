package com.mercados.app.data.entity.fiscal

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "receipt",
    indices = [
        Index(value = ["accessKey"], unique = true),
        Index(value = ["issuerId", "issuedAt"]),
        Index(value = ["storeId"])
    ]
)
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val accessKey: String?,
    val model: String?,          // 65 NFC-e, 55 NF-e
    val series: String?,
    val number: String?,

    val issuedAt: String?,       // ISO-8601 ou texto original
    val authorizedAt: String?,
    val protocol: String?,

    val emissionType: String?,
    val environment: String?,    // Produção / Homologação
    val status: String?,         // Autorizada, cancelada, etc.

    val issuerId: Long?,
    val storeId: Long? = null,
    val consumerId: Long?,

    val totalProductsMinor: Long? = null,
    val totalDiscountMinor: Long? = 0L,
    val totalFreightMinor: Long? = 0L,
    val totalOtherMinor: Long? = 0L,
    val totalTaxMinor: Long? = null,
    val totalDocumentMinor: Long? = null,

    val currency: String = "BRL",
    val xmlVersion: String?,
    val importedAt: String,
    val lastScannedAt: String? = null,
    val sourceUrl: String? = null,
    val savedHtmlPath: String? = null,
    val sourceId: Long? = null,
    val rawDocumentId: Long? = null
)

@Entity(tableName = "issuer")
data class IssuerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val taxId: String?,          // CNPJ/CPF formatado ou dígitos
    val legalName: String?,
    val tradeName: String?,

    val stateRegistration: String?,
    val taxRegime: String?,

    val phone: String?,
    val email: String?,

    val addressId: Long?
)

@Entity(tableName = "consumer")
data class ConsumerEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val taxId: String?,          // CPF/CNPJ (minimizado/ofuscado se necessário)
    val name: String?,
    val email: String?
)

@Entity(tableName = "address")
data class AddressEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val street: String?,
    val number: String?,
    val complement: String?,
    val neighborhood: String?,
    val city: String?,
    val municipalityCode: String?,
    val state: String?,
    val postalCode: String?,
    val countryCode: String? = "1058"
)

@Entity(
    tableName = "payment",
    indices = [Index(value = ["receiptId"])]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val receiptId: Long,
    val methodCode: String?,
    val methodDescription: String?,

    val amountMinor: Long?,
    val cardBrand: String?,
    val authorizationCode: String?,
    val acquirerTaxId: String?,
    val integrationType: String?
)

@Entity(
    tableName = "receipt_event",
    indices = [Index(value = ["receiptId"])]
)
data class ReceiptEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val receiptId: Long,
    val eventType: String?,
    val eventCode: String?,
    val description: String?,
    val occurredAt: String?,
    val protocol: String?
)

@Entity(tableName = "import_source")
data class ImportSourceEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val sourceType: String,      // QR_URL, QR_PHOTO, XML, HTML, MANUAL
    val originalUrl: String?,
    val importedAt: String,
    val parserVersion: String?,
    val extractionConfidence: Double?,
    val contentHash: String?
)

@Entity(tableName = "raw_document")
data class RawDocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val mediaType: String?,      // text/html, application/xml, image/jpeg
    val storageUri: String?,
    val sha256: String?,
    val rawContent: String? = null,
    val capturedAt: String,
    val byteSize: Long?,
    val encrypted: Boolean = false
)

@Entity(
    tableName = "receipt_item",
    indices = [
        Index(value = ["receiptId", "itemNumber"], unique = true),
        Index(value = ["productId"]),
        Index(value = ["storeId"])
    ]
)
data class ReceiptItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val receiptId: Long,
    val itemNumber: Int,

    val productId: Long?,
    val storeId: Long?,

    // Snapshot fiscal original da nota
    val sourceCode: String?,
    val sourceName: String,
    val sourceGtin: String? = null,
    val sourceNcm: String? = null,
    val sourceCfop: String? = null,
    val sourceCest: String? = null,
    val quantity: String,
    val commercialUnit: String?,
    val taxableQuantity: String? = null,
    val taxableUnit: String? = null,

    val unitPrice: String?,
    val taxableUnitPrice: String? = null,

    val grossAmountMinor: Long? = null,
    val discountMinor: Long? = 0L,
    val freightMinor: Long? = 0L,
    val insuranceMinor: Long? = 0L,
    val otherAmountMinor: Long? = 0L,
    val netAmountMinor: Long? = null,

    val isIncludedInTotal: Boolean? = true,
    val itemNotes: String? = null
)

@Entity(
    tableName = "item_tax",
    indices = [Index(value = ["receiptItemId"])]
)
data class ItemTaxEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val receiptItemId: Long,

    val taxType: String,         // ICMS, IPI, PIS, COFINS, TRIBUTOS_LEI_12741
    val taxSituationCode: String? = null,
    val originCode: String? = null,

    val baseAmountMinor: Long? = null,
    val rate: String? = null,
    val amountMinor: Long? = null,

    val benefitCode: String? = null,
    val additionalData: String? = null
)

@Entity(
    tableName = "receipt_tax_summary",
    indices = [Index(value = ["receiptId"])]
)
data class ReceiptTaxSummaryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val receiptId: Long,
    val taxType: String,

    val baseAmountMinor: Long?,
    val amountMinor: Long?
)
