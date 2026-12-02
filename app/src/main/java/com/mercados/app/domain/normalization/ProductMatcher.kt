package com.mercados.app.domain.normalization

import com.mercados.app.data.dao.ProductDao
import com.mercados.app.data.entity.catalog.ProductAliasEntity
import com.mercados.app.data.entity.catalog.ProductEntity
import java.text.Normalizer
import java.time.Instant

object ProductMatcher {

    /**
     * Normaliza uma string de texto de produto para comparação e indexação:
     * Remove diacríticos/acentos, pontuação excessiva, múltiplos espaços e converte para maiúsculo.
     */
    fun normalize(text: String): String {
        val nfd = Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
        val withoutAccents = Regex("\\p{InCombiningDiacriticalMarks}+").replace(nfd, "")
        val cleanChars = Regex("[^A-Za-z0-9\\s]").replace(withoutAccents, " ")
        return Regex("\\s+").replace(cleanChars, " ").trim().uppercase()
    }

    /**
     * Resolve ou cria a entidade canônica do produto e seu alias rastreável.
     */
    suspend fun resolveOrCreateProduct(
        productDao: ProductDao,
        storeId: Long?,
        sourceCode: String?,
        sourceName: String,
        sourceGtin: String?,
        unitId: Long?
    ): Pair<ProductEntity, ProductAliasEntity> {
        val normalizedSource = normalize(sourceName)

        // 1. Tentar por GTIN se presente e válido (EAN 8, 12, 13, 14)
        if (!sourceGtin.isNullOrBlank() && sourceGtin != "SEM GTIN") {
            val byGtin = productDao.getProductByGtin(sourceGtin)
            if (byGtin != null) {
                val alias = recordAlias(productDao, byGtin.id, storeId, sourceCode, sourceName, normalizedSource, sourceGtin, "GTIN")
                return Pair(byGtin, alias)
            }
        }

        // 2. Tentar por código de item na mesma loja
        if (!sourceCode.isNullOrBlank()) {
            val byCode = productDao.findProductByAliasCode(storeId, sourceCode)
            if (byCode != null) {
                val alias = recordAlias(productDao, byCode.id, storeId, sourceCode, sourceName, normalizedSource, sourceGtin, "exact_code")
                return Pair(byCode, alias)
            }
        }

        // 3. Tentar por alias existente com o mesmo nome normalizado
        val byAlias = productDao.findProductByAliasNormalizedName(normalizedSource)
        if (byAlias != null) {
            val alias = recordAlias(productDao, byAlias.id, storeId, sourceCode, sourceName, normalizedSource, sourceGtin, "exact_name")
            return Pair(byAlias, alias)
        }

        // 4. Tentar por nome canônico normalizado
        val byCanonical = productDao.getProductByNormalizedName(normalizedSource)
        if (byCanonical != null) {
            val alias = recordAlias(productDao, byCanonical.id, storeId, sourceCode, sourceName, normalizedSource, sourceGtin, "canonical_name")
            return Pair(byCanonical, alias)
        }

        // 5. Novo produto canônico
        val now = Instant.now().toString()
        val newProduct = ProductEntity(
            canonicalName = sourceName.trim(),
            normalizedName = normalizedSource,
            gtin = sourceGtin,
            baseUnitId = unitId,
            createdAt = now
        )
        val newProductId = productDao.insertProduct(newProduct)
        val createdProduct = newProduct.copy(id = newProductId)

        val alias = recordAlias(productDao, newProductId, storeId, sourceCode, sourceName, normalizedSource, sourceGtin, "initial_creation")
        return Pair(createdProduct, alias)
    }

    private suspend fun recordAlias(
        productDao: ProductDao,
        productId: Long,
        storeId: Long?,
        sourceCode: String?,
        sourceName: String,
        normalizedSource: String,
        sourceGtin: String?,
        method: String
    ): ProductAliasEntity {
        val alias = ProductAliasEntity(
            productId = productId,
            storeId = storeId,
            sourceCode = sourceCode,
            sourceName = sourceName,
            normalizedSourceName = normalizedSource,
            sourceGtin = sourceGtin,
            confidence = 1.0,
            matchingMethod = method,
            confirmedByUser = false
        )
        val aliasId = productDao.insertAlias(alias)
        return alias.copy(id = aliasId)
    }
}
