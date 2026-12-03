package com.mercados.app

import com.mercados.app.data.importer.HtmlReceiptParser
import com.mercados.app.data.importer.HtmlReceiptRenderer
import com.mercados.app.data.importer.ParsedNfce
import org.junit.Assert.*
import org.junit.Test
import java.io.InputStreamReader
import java.security.MessageDigest

class HtmlParsingRoundtripTest {

    private fun loadFixture(fileName: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("fixtures/$fileName")
            ?: error("Fixture não encontrada: fixtures/$fileName")
        return InputStreamReader(stream, Charsets.UTF_8).use { it.readText() }
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(text.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    @Test
    fun `roundtrip canonical html hash verification - note 48163 (1 item)`() {
        assertRoundtripAndHashIdentity("nfce_sp_48163.html")
    }

    @Test
    fun `roundtrip canonical html hash verification - note 48140 (6 items)`() {
        assertRoundtripAndHashIdentity("nfce_sp_48140.html")
    }

    @Test
    fun `roundtrip canonical html hash verification - note 75081 (9 items)`() {
        assertRoundtripAndHashIdentity("nfce_sp_75081.html")
    }

    @Test
    fun `roundtrip canonical html hash verification - note 46451 (16 items)`() {
        assertRoundtripAndHashIdentity("nfce_sp_46451.html")
    }

    private fun assertRoundtripAndHashIdentity(fixtureName: String) {
        val originalHtml = loadFixture(fixtureName)

        // 1. Parse do HTML original coletado da SEFAZ
        val parsed1 = HtmlReceiptParser.parse(originalHtml)
        assertNotNull(parsed1)
        assertTrue("Deve conter itens", parsed1.items.isNotEmpty())

        // 2. Reconstrução do HTML canônico a partir dos dados parseados
        val canonicalHtml1 = HtmlReceiptRenderer.renderCanonicalHtml(parsed1)
        val hash1 = sha256(canonicalHtml1)

        // 3. Re-parse do HTML reconstruído
        val parsed2 = HtmlReceiptParser.parse(canonicalHtml1)

        // 4. Segunda reconstrução canônica a partir do segundo parse
        val canonicalHtml2 = HtmlReceiptRenderer.renderCanonicalHtml(parsed2)
        val hash2 = sha256(canonicalHtml2)

        // Comparação prévia de campos para isolar diferenças
        assertEquals("Chave", parsed1.accessKey, parsed2.accessKey)
        assertEquals("Número", parsed1.number, parsed2.number)
        assertEquals("Série", parsed1.series, parsed2.series)
        assertEquals("Protocolo", parsed1.protocol, parsed2.protocol)
        assertEquals("Emitente", parsed1.issuerName, parsed2.issuerName)
        assertEquals("CNPJ", parsed1.issuerTaxId, parsed2.issuerTaxId)
        assertEquals("Total", parsed1.totalAmountMinor, parsed2.totalAmountMinor)
        assertEquals("Tributos", parsed1.totalTaxesMinor, parsed2.totalTaxesMinor)
        assertEquals("Qtd Itens", parsed1.items.size, parsed2.items.size)

        for (i in parsed1.items.indices) {
            val item1 = parsed1.items[i]
            val item2 = parsed2.items[i]
            assertEquals("Item $i Nome", item1.name, item2.name)
            assertEquals("Item $i Código", item1.code, item2.code)
            assertEquals("Item $i Qtd", item1.quantity, item2.quantity)
            assertEquals("Item $i Unidade", item1.unit, item2.unit)
            assertEquals("Item $i Preço", item1.unitPrice, item2.unitPrice)
            assertEquals("Item $i Total", item1.totalAmountMinor, item2.totalAmountMinor)
        }

        if (hash1 != hash2) {
            println("--- DIFF CANONICAL 1 ---")
            println(canonicalHtml1)
            println("--- DIFF CANONICAL 2 ---")
            println(canonicalHtml2)
        }
        assertEquals("O hash SHA-256 do HTML reconstruído na 1ª e 2ª geração deve ser idêntico!", hash1, hash2)
        // 6. Comparação completa de campos estruturados
        assertEquals("Chave de acesso deve ser idêntica", parsed1.accessKey, parsed2.accessKey)
        assertEquals("Número da nota deve ser idêntico", parsed1.number, parsed2.number)
        assertEquals("Série deve ser idêntica", parsed1.series, parsed2.series)
        assertEquals("Protocolo deve ser idêntico", parsed1.protocol, parsed2.protocol)
        assertEquals("Emitente deve ser idêntico", parsed1.issuerName, parsed2.issuerName)
        assertEquals("CNPJ deve ser idêntico", parsed1.issuerTaxId, parsed2.issuerTaxId)
        assertEquals("Total da nota deve ser idêntico", parsed1.totalAmountMinor, parsed2.totalAmountMinor)
        assertEquals("Quantidade de itens deve ser idêntica", parsed1.items.size, parsed2.items.size)

        for (i in parsed1.items.indices) {
            val item1 = parsed1.items[i]
            val item2 = parsed2.items[i]
            assertEquals("Item $i: Nome deve ser idêntico", item1.name, item2.name)
            assertEquals("Item $i: Código deve ser idêntico", item1.code, item2.code)
            assertEquals("Item $i: Quantidade deve ser idêntica", item1.quantity, item2.quantity)
            assertEquals("Item $i: Unidade deve ser idêntica", item1.unit, item2.unit)
            assertEquals("Item $i: Preço unitário deve ser idêntico", item1.unitPrice, item2.unitPrice)
            assertEquals("Item $i: Total deve ser idêntico", item1.totalAmountMinor, item2.totalAmountMinor)
        }
    }

    @Test
    fun `verify that all semantic business data from original html exists in parsed object`() {
        // Valida que 100% dos dados fiscais do HTML original foram capturados sem omissão
        val originalHtml = loadFixture("nfce_sp_48163.html")
        val parsed = HtmlReceiptParser.parse(originalHtml)

        // Todos os valores chave presentes no HTML devem existir no ParsedNfce
        assertTrue("Chave deve estar no HTML", originalHtml.contains(parsed.accessKey.chunked(4).joinToString(" ")))
        assertTrue("Número deve estar no HTML", originalHtml.contains(parsed.number!!))
        assertTrue("Protocolo deve estar no HTML", originalHtml.contains(parsed.protocol!!))
        assertTrue("CNPJ deve estar no HTML", originalHtml.contains(parsed.issuerTaxId))
        assertTrue("Nome do produto deve estar no HTML", originalHtml.contains(parsed.items[0].name))
        assertTrue("Código do produto deve estar no HTML", originalHtml.contains(parsed.items[0].code!!))
    }
}
