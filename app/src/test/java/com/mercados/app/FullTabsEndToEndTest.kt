package com.mercados.app

import com.mercados.app.data.importer.HtmlReceiptParser
import com.mercados.app.data.importer.TabbedNfceParser
import org.junit.Assert.*
import org.junit.Test
import java.io.InputStreamReader

class FullTabsEndToEndTest {

    private fun loadFixture(path: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream(path)
            ?: error("Fixture não encontrada: $path")
        return InputStreamReader(stream, Charsets.UTF_8).use { it.readText() }
    }

    @Test
    fun `test E2E - extracao exaustiva de todas as 9 abas oficiais com tributos NCM CFOP e EAN`() {
        val html = loadFixture("fixtures/nfce_sp_abas_completas_exemplo.html")
        val tabbedData = TabbedNfceParser.parseToFullTabs(html)

        // 1. ABA GERAL (NF-e)
        assertEquals("35261143460336000905653180000481631000886043", tabbedData.accessKey)
        assertEquals("65 (NFC-e)", tabbedData.general.model)
        assertEquals("48163", tabbedData.general.number)
        assertEquals("318", tabbedData.general.series)
        assertEquals("13526007878332253", tabbedData.general.protocol)
        assertEquals("1 - Normal", tabbedData.general.emissionType)
        assertEquals("1 - Normal", tabbedData.general.purpose)
        assertEquals("VENDA DE MERCADORIAS", tabbedData.general.operationNature)
        assertEquals("1 - Saída", tabbedData.general.operationType)
        assertEquals("Produção", tabbedData.general.environment)
        assertEquals("4.00", tabbedData.general.xmlVersion)

        // 2. ABA EMITENTE
        assertEquals("43.460.336/0009-05", tabbedData.issuer.taxId)
        assertTrue("Razão social deve conter DAOLIO", tabbedData.issuer.legalName.contains("DAOLIO"))
        assertEquals("SP", tabbedData.issuer.state)

        // 3. ABA DESTINATÁRIO
        assertEquals("369.333.138-32", tabbedData.recipient.taxId)
        assertEquals("1 - Consumidor final", tabbedData.recipient.consumerType)
        assertEquals("1 - Operação Interna", tabbedData.recipient.operationDestination)
        assertEquals("1 - Operação presencial", tabbedData.recipient.buyerPresence)

        // 4. ABA PRODUTOS OU SERVIÇOS
        assertEquals(1, tabbedData.products.size)
        val prod = tabbedData.products[0]
        assertEquals(1, prod.itemNumber)
        assertEquals("LEITE FERM YAKULT MOR", prod.name)
        assertEquals("748988", prod.code)
        assertEquals("04039000", prod.ncm)
        assertEquals("1702100", prod.cest)
        assertEquals("5405", prod.cfop)
        assertEquals("7891156076260", prod.eanCommercial)
        assertEquals("7891156076260", prod.eanTaxable)
        assertEquals("1.0000", prod.quantity)
        assertEquals("UN", prod.commercialUnit)
        assertEquals("12.5600000000", prod.unitPrice)
        assertEquals("12,56", prod.totalAmount)

        // Detalhes fiscais específicos do item (ICMS, PIS, COFINS, IBS/CBS)
        assertNotNull("Tributos do item não podem ser nulos", prod.taxes)
        assertTrue("CST do ICMS deve registrar substituição tributária (60)", prod.taxes.icmsCst?.contains("60") == true)
        assertEquals("0 - Nacional", prod.taxes.icmsOrigin)
        assertEquals("0,10%", prod.taxes.ibsStateRate)
        assertEquals("0,90%", prod.taxes.cbsRate)

        // 5. ABA TOTAIS
        assertEquals("12,56", tabbedData.totals.invoiceTotal)
        assertEquals("12,56", tabbedData.totals.productsTotal)

        // 6. ABA TRANSPORTE
        assertEquals("9 - Sem Ocorrência de Transporte", tabbedData.transport.freightModality)

        // 7. ABA COBRANÇA
        assertEquals(1, tabbedData.payments.size)
        assertEquals("Cartão de Crédito", tabbedData.payments[0].method)
        assertEquals("12,56", tabbedData.payments[0].amount)

        // 8. ABA INFORMAÇÕES ADICIONAIS
        assertNotNull(tabbedData.additional)
        assertTrue("Notas do contribuinte devem existir", tabbedData.additional.contributorNotes?.isNotBlank() == true)

        // 9. ABA AVULSA
        assertNotNull(tabbedData.avulsa)
    }

    @Test
    fun `test E2E - fixture extraida do aparelho J L Daolio 24 itens - 67917`() {
        val html = loadFixture("fixtures/extracted_from_device/nfce_35260843460336000905653040000679171001284956.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35260843460336000905653040000679171001284956", parsed.accessKey)
        assertEquals("67917", parsed.number)
        assertEquals("304", parsed.series)
        assertEquals("43.460.336/0009-05", parsed.issuerTaxId)
        assertTrue(parsed.issuerName.contains("DAOLIO"))
        assertEquals(24, parsed.items.size)

        val firstItem = parsed.items[0]
        assertEquals("AMAC YPE 1,5LT CONC", firstItem.name)
        assertEquals("564878", firstItem.code)
    }

    @Test
    fun `test E2E - fixture extraida do aparelho Rede Krill 20 itens - 73687`() {
        val html = loadFixture("fixtures/extracted_from_device/nfce_35261021010503000460650110000736871005672752.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261021010503000460650110000736871005672752", parsed.accessKey)
        assertEquals("73687", parsed.number)
        assertEquals("11", parsed.series)
        assertEquals("21.010.503/0004-60", parsed.issuerTaxId)
        assertTrue(parsed.issuerName.contains("KRILL"))
        assertEquals(20, parsed.items.size)

        val firstItem = parsed.items[0]
        assertEquals("BANANA NANICA kg", firstItem.name)
        assertEquals("1036", firstItem.code)
    }

    @Test
    fun `test E2E - fixture extraida do aparelho J A Mauro Farmacia 6 itens - 31378`() {
        val html = loadFixture("fixtures/extracted_from_device/nfce_35261244343044000190650010000313781710758486.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261244343044000190650010000313781710758486", parsed.accessKey)
        assertEquals("31378", parsed.number)
        assertEquals("1", parsed.series)
        assertEquals("44.343.044/0001-90", parsed.issuerTaxId)
        assertEquals(6, parsed.items.size)

        val item1 = parsed.items[0]
        assertEquals("CLOBETASOL POM 30G(FAB)", item1.name)
        assertEquals("027908", item1.code)
    }

    @Test
    fun `test E2E - fixture extraida do aparelho Auto Posto JP Combustiveis 1 item - 327534`() {
        val html = loadFixture("fixtures/extracted_from_device/nfce_35261260049475000102650020003275341109681858.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261260049475000102650020003275341109681858", parsed.accessKey)
        assertEquals("327534", parsed.number)
        assertEquals("2", parsed.series)
        assertEquals("60.049.475/0001-02", parsed.issuerTaxId)
        assertTrue(parsed.issuerName.contains("AUTO POSTO"))
        assertEquals(1, parsed.items.size)

        val fuelItem = parsed.items[0]
        assertEquals("ETANOL COMUM", fuelItem.name)
        assertEquals("17", fuelItem.code)
    }

    @Test
    fun `test E2E - condicao de exibicao do banner baseada em integridade fiscal (isFullyEnriched)`() {
        // 1. Nota com itens resumidos sem NCM e sem GTIN -> needsEnrichment deve ser TRUE
        val summaryHtml = loadFixture("fixtures/extracted_from_device/nfce_35261260049475000102650020003275341109681858.html")
        val summaryParsed = HtmlReceiptParser.parse(summaryHtml)
        val summaryFullTabs = TabbedNfceParser.parseToFullTabs(summaryHtml, summaryParsed)

        val isFullyEnrichedBefore = summaryFullTabs.products.isNotEmpty() && summaryFullTabs.products.any { !it.ncm.isNullOrBlank() || !it.eanCommercial.isNullOrBlank() }
        assertFalse("Nota resumida do QR Code não deve ser considerada enriquecida", isFullyEnrichedBefore)

        // 2. Nota após enriquecimento completo com abas -> isFullyEnriched deve ser TRUE
        val enrichedHtml = loadFixture("fixtures/nfce_sp_abas_completas_exemplo.html")
        val enrichedParsed = HtmlReceiptParser.parse(enrichedHtml)
        val enrichedFullTabs = TabbedNfceParser.parseToFullTabs(enrichedHtml, enrichedParsed)

        val isFullyEnrichedAfter = enrichedFullTabs.products.isNotEmpty() && enrichedFullTabs.products.any { !it.ncm.isNullOrBlank() || !it.eanCommercial.isNullOrBlank() }
        assertTrue("Nota após enriquecimento de abas deve ser considerada enriquecida (ocultando o banner)", isFullyEnrichedAfter)
    }
}
