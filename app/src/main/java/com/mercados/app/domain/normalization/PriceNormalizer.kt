package com.mercados.app.domain.normalization

import java.math.BigDecimal
import java.math.RoundingMode

object PriceNormalizer {

    private val MICROS_FACTOR = BigDecimal("1000000")
    private val CENTS_FACTOR = BigDecimal("100")

    /**
     * Calcula o preço por unidade-base em milionésimos (micros = 10^6).
     * Exemplo: R$ 12,345678/kg = 12_345_678L.
     *
     * @param totalMinor Valor total em centavos (ex: 733 para R$ 7,33).
     * @param normalizedQuantity Quantidade normalizada na unidade-base (ex: 0.074 para 74g convertidos para kg).
     */
    fun calculatePricePerBaseUnitMicros(
        totalMinor: Long,
        normalizedQuantity: BigDecimal
    ): Long? {
        if (normalizedQuantity <= BigDecimal.ZERO || totalMinor <= 0L) return null

        val totalAmount = BigDecimal(totalMinor).divide(CENTS_FACTOR, 6, RoundingMode.HALF_UP)
        val pricePerUnit = totalAmount.divide(normalizedQuantity, 6, RoundingMode.HALF_UP)
        val priceMicros = pricePerUnit.multiply(MICROS_FACTOR).setScale(0, RoundingMode.HALF_UP)

        return priceMicros.toLong()
    }

    /**
     * Formata um valor em micros para exibição em Reais (R$ 0,00 ou R$ 0,0000 se precisão extra).
     */
    fun formatMicrosToBrl(micros: Long, extraDecimals: Boolean = false): String {
        val amount = BigDecimal(micros).divide(MICROS_FACTOR, if (extraDecimals) 4 else 2, RoundingMode.HALF_UP)
        return String.format(java.util.Locale("pt", "BR"), "R$ %,.${if (extraDecimals) 4 else 2}f", amount.toDouble())
    }

    /**
     * Formata centavos (minor) para exibição em Reais (R$ 0,00).
     */
    fun formatMinorToBrl(minor: Long): String {
        val amount = BigDecimal(minor).divide(CENTS_FACTOR, 2, RoundingMode.HALF_UP)
        return String.format(java.util.Locale("pt", "BR"), "R$ %,.2f", amount.toDouble())
    }
}
