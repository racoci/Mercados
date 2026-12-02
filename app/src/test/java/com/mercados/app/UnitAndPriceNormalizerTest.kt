package com.mercados.app

import com.mercados.app.data.entity.catalog.UnitEntity
import com.mercados.app.domain.normalization.PriceNormalizer
import com.mercados.app.domain.normalization.ProductMatcher
import com.mercados.app.domain.normalization.UnitNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.math.BigDecimal

class UnitAndPriceNormalizerTest {

    private val defaultUnits = listOf(
        UnitEntity(id = 1, code = "kg", name = "Quilograma", dimension = "mass", canonicalCode = "kg"),
        UnitEntity(id = 2, code = "g", name = "Grama", dimension = "mass", canonicalCode = "kg"),
        UnitEntity(id = 3, code = "l", name = "Litro", dimension = "volume", canonicalCode = "l"),
        UnitEntity(id = 4, code = "ml", name = "Mililitro", dimension = "volume", canonicalCode = "l"),
        UnitEntity(id = 5, code = "un", name = "Unidade", dimension = "count", canonicalCode = "un")
    )

    @Test
    fun `normalize gram to kilogram`() {
        // 74 gramas -> 0.074 kg
        val result = UnitNormalizer.normalizeQuantity(
            quantity = BigDecimal("74"),
            unitCode = "g",
            units = defaultUnits
        )

        assertEquals("kg", result.baseUnitCode)
        assertEquals(0, BigDecimal("0.074").compareTo(result.normalizedQuantity))
    }

    @Test
    fun `normalize kilogram keeps same quantity`() {
        val result = UnitNormalizer.normalizeQuantity(
            quantity = BigDecimal("0.074"),
            unitCode = "kg",
            units = defaultUnits
        )

        assertEquals("kg", result.baseUnitCode)
        assertEquals(0, BigDecimal("0.074").compareTo(result.normalizedQuantity))
    }

    @Test
    fun `calculate price per base unit micros for 74g at 7_33 BRL`() {
        // Camomila: R$ 7,33 (733 centavos) para 0,074 kg
        // Preço unitário por kg = 7,33 / 0,074 = 99,054054... R$/kg
        // Em micros = 99_054_054 L
        val micros = PriceNormalizer.calculatePricePerBaseUnitMicros(
            totalMinor = 733L,
            normalizedQuantity = BigDecimal("0.074")
        )

        assertNotNull(micros)
        assertEquals(99054054L, micros)

        val formatted = PriceNormalizer.formatMicrosToBrl(micros!!)
        assertEquals("R$ 99,05", formatted)
    }

    @Test
    fun `product matcher normalizes text by removing accents and extra spaces`() {
        val raw = "  MORANGO   LIOF.  S/ACÚCAR - 50G  "
        val normalized = ProductMatcher.normalize(raw)
        assertEquals("MORANGO LIOF S ACUCAR 50G", normalized)
    }
}
