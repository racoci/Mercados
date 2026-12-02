package com.mercados.app.data.entity.catalog

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "store",
    indices = [
        Index(value = ["taxId", "branchCode"], unique = true),
        Index(value = ["taxId"])
    ]
)
data class StoreEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val taxId: String?,          // CNPJ
    val branchCode: String? = "0001",
    val name: String,
    val legalName: String?,

    val addressId: Long?,
    val latitude: Double? = null,
    val longitude: Double? = null,

    val chainId: Long? = null,
    val active: Boolean = true
)

@Entity(tableName = "store_chain")
data class StoreChainEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,
    val normalizedName: String?
)

@Entity(tableName = "product_category")
data class ProductCategoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val name: String,
    val parentCategoryId: Long? = null,
    val taxonomyCode: String? = null
)

@Entity(
    tableName = "product",
    indices = [
        Index(value = ["gtin"]),
        Index(value = ["normalizedName"])
    ]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val canonicalName: String,
    val normalizedName: String,

    val brand: String? = null,
    val manufacturer: String? = null,

    val categoryId: Long? = null,
    val gtin: String? = null,           // EAN/UPC
    val ncm: String? = null,
    val cest: String? = null,

    val baseUnitId: Long? = null,
    val packageQuantity: String? = null,
    val packageUnitId: Long? = null,

    val isVariableWeight: Boolean = false,
    val productType: String? = null,

    val createdAt: String,
    val updatedAt: String? = null
)

@Entity(
    tableName = "product_alias",
    indices = [
        Index(value = ["storeId", "sourceCode", "sourceName"]),
        Index(value = ["productId"])
    ]
)
data class ProductAliasEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val productId: Long,

    val storeId: Long?,
    val sourceCode: String?,
    val sourceName: String,

    val normalizedSourceName: String,
    val sourceGtin: String? = null,

    val confidence: Double? = 1.0,
    val matchingMethod: String? = "exact_code",  // manual, GTIN, fuzzy, exact_code
    val confirmedByUser: Boolean = false
)

@Entity(
    tableName = "unit",
    indices = [Index(value = ["code"], unique = true)]
)
data class UnitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val code: String,            // kg, g, l, ml, un, cx, pc
    val name: String,
    val dimension: String,       // mass, volume, count, length
    val canonicalCode: String    // kg, l, un
)

@Entity(
    tableName = "unit_conversion",
    indices = [Index(value = ["fromUnitId", "toUnitId"], unique = true)]
)
data class UnitConversionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val fromUnitId: Long,
    val toUnitId: Long,

    val multiplier: String,      // Multiplicador em formato String decimal para precisão arbitrária
    val conversionType: String   // exact, density-based, package-based
)
