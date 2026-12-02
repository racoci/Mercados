package com.mercados.app.domain.normalization

import com.mercados.app.data.entity.catalog.UnitEntity
import java.math.BigDecimal
import java.math.RoundingMode

data class NormalizedQuantityResult(
    val baseUnitCode: String,
    val normalizedQuantity: BigDecimal,
    val baseUnitId: Long?
)

object UnitNormalizer {

    /**
     * Normaliza a quantidade comprada para a unidade canônica dimensional (ex: g -> kg, ml -> l).
     */
    fun normalizeQuantity(
        quantity: BigDecimal,
        unitCode: String,
        units: List<UnitEntity>
    ): NormalizedQuantityResult {
        val cleanCode = unitCode.trim().lowercase()
        val currentUnit = units.find { it.code.lowercase() == cleanCode }

        if (currentUnit == null) {
            // Unidade desconhecida, assume ela mesma
            return NormalizedQuantityResult(
                baseUnitCode = cleanCode,
                normalizedQuantity = quantity,
                baseUnitId = null
            )
        }

        val canonicalCode = currentUnit.canonicalCode.lowercase()
        val canonicalUnit = units.find { it.code.lowercase() == canonicalCode }

        val normalizedQty = when {
            cleanCode == "g" && canonicalCode == "kg" -> {
                quantity.divide(BigDecimal("1000"), 8, RoundingMode.HALF_UP)
            }
            cleanCode == "kg" && canonicalCode == "kg" -> {
                quantity
            }
            cleanCode == "ml" && canonicalCode == "l" -> {
                quantity.divide(BigDecimal("1000"), 8, RoundingMode.HALF_UP)
            }
            cleanCode == "l" && canonicalCode == "l" -> {
                quantity
            }
            else -> {
                quantity
            }
        }

        return NormalizedQuantityResult(
            baseUnitCode = canonicalCode,
            normalizedQuantity = normalizedQty,
            baseUnitId = canonicalUnit?.id ?: currentUnit.id
        )
    }
}
