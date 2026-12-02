package com.mercados.app.data.entity.pricing

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "price_observation",
    indices = [
        Index(value = ["productId", "observedAt"]),
        Index(value = ["storeId", "observedAt"]),
        Index(value = ["productId", "storeId", "observedAt"]),
        Index(value = ["receiptItemId"])
    ]
)
data class PriceObservationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val receiptItemId: Long?,
    val productId: Long,
    val storeId: Long,

    val observedAt: String,      // ISO-8601
    val observationType: String = "receipt", // receipt, shelf, manual, online

    val quantity: String,
    val purchaseUnitId: Long?,

    val totalPriceMinor: Long,
    val discountMinor: Long? = 0,

    val baseUnitId: Long?,
    val normalizedQuantity: String?,

    // Preço em milionésimos da moeda por unidade-base (ex: R$ 12,345678/kg = 12_345_678L)
    val pricePerBaseUnitMicros: Long?,

    val currency: String = "BRL",

    val promotionType: String? = null,
    val promotionDescription: String? = null,
    val isPromotion: Boolean? = false,

    val confidence: Double? = 1.0,
    val calculationVersion: Int = 1
)

@Entity(
    tableName = "price_adjustment",
    indices = [Index(value = ["priceObservationId"])]
)
data class PriceAdjustmentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val priceObservationId: Long,
    val adjustmentType: String,  // desconto, cashback, clube, cupom
    val amountMinor: Long?,
    val percentage: String?,
    val description: String?
)

@Entity(
    tableName = "product_package",
    indices = [Index(value = ["productId"])]
)
data class ProductPackageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val productId: Long,
    val packageName: String?,

    val quantity: String,
    val unitId: Long,

    val packageGtin: String?,
    val isReferencePackage: Boolean = false
)

@Entity(
    tableName = "price_target",
    indices = [Index(value = ["productId", "storeId"])]
)
data class PriceTargetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val productId: Long,
    val storeId: Long?,

    val targetPriceMinor: Long,
    val targetUnitId: Long?,

    val createdAt: String,
    val active: Boolean = true
)
