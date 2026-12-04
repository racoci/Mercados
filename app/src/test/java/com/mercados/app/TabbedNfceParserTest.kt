package com.mercados.app

import com.mercados.app.data.importer.TabbedNfceParser
import org.junit.Assert.*
import org.junit.Test
import java.io.InputStreamReader

class TabbedNfceParserTest {

    private fun loadFixture(fileName: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("fixtures/$fileName")
            ?: error("Fixture não encontrada: fixtures/$fileName")
        return InputStreamReader(stream, Charsets.UTF_8).use { it.readText() }
    }

    @Test
    fun `test parseToFullTabs extracts all 7 tabs from full tabbed html`() {
        val html = loadFixture("nfce_sp_abas_completas_exemplo.html")
        val tabbedData = TabbedNfceParser.parseToFullTabs(html)

        // 1. Aba Geral (NF-e)
        assertEquals("35261143460336000905653180000481631000886043", tabbedData.accessKey)
        assertEquals("48163", tabbedData.general.number)
        assertEquals("318", tabbedData.general.series)
        assertEquals("13526007878332253", tabbedData.general.protocol)
        assertEquals("1 - Normal", tabbedData.general.emissionType)

        // 2. Aba Emitente
        assertEquals("43.460.336/0009-05", tabbedData.issuer.taxId)
        assertTrue(tabbedData.issuer.legalName.contains("DAOLIO"))

        // 3. Aba Destinatário
        assertEquals("369.333.138-32", tabbedData.recipient.taxId)

        // 4. Aba Produtos (com NCM, CFOP, CEST e GTIN)
        assertEquals(1, tabbedData.products.size)
        val prod = tabbedData.products[0]
        assertEquals("LEITE FERM YAKULT MOR", prod.name)
        assertEquals("748988", prod.code)
        assertEquals("04039000", prod.ncm)
        assertEquals("1702100", prod.cest)
        assertEquals("5405", prod.cfop)
        assertEquals("7891156076260", prod.eanCommercial)

        // 5. Aba Totais
        assertEquals("12,56", tabbedData.totals.invoiceTotal)

        // 6. Aba Transporte
        assertEquals("9 - Sem Ocorrência de Transporte", tabbedData.transport.freightModality)

        // 7. Aba Cobrança
        assertEquals(1, tabbedData.payments.size)
        assertEquals("12,56", tabbedData.payments[0].amount)

        // 8. Aba Informações Adicionais
        assertNotNull(tabbedData.additional)

        // 9. Aba Avulsa
        assertNotNull(tabbedData.avulsa)
    }

    @Test
    fun `test parseToFullTabs handles basic summary note gracefully`() {
        val html = loadFixture("nfce_sp_75081.html")
        val tabbedData = TabbedNfceParser.parseToFullTabs(html)

        // Valida que os dados básicos do cupom preenchem as abas nativas
        assertEquals("35261248124369000132650010000750811937839314", tabbedData.accessKey)
        assertEquals("75081", tabbedData.general.number)
        assertEquals("48.124.369/0001-32", tabbedData.issuer.taxId)
        assertEquals(9, tabbedData.products.size)
        assertEquals("183,87", tabbedData.totals.invoiceTotal)
    }
}
