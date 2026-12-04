package com.mercados.app

import com.mercados.app.data.importer.HtmlReceiptParser
import org.junit.Assert.*
import org.junit.Test
import java.io.InputStreamReader

class RealReceiptsRegressionTest {

    private fun loadFixture(fileName: String): String {
        val stream = javaClass.classLoader?.getResourceAsStream("fixtures/$fileName")
            ?: error("Fixture não encontrada: fixtures/$fileName")
        return InputStreamReader(stream, Charsets.UTF_8).use { it.readText() }
    }

    @Test
    fun `test note 1 - Daolio 22 items - 46451`() {
        val html = loadFixture("nfce_sp_46451.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261243460336000905653200000464511000832983", parsed.accessKey)
        assertEquals("46451", parsed.number)
        assertEquals("320", parsed.series)
        assertEquals("13526008306889881", parsed.protocol)
        assertEquals("J L DAOLIO & CIA LTDA", parsed.issuerName)
        assertEquals("43.460.336/0009-05", parsed.issuerTaxId)
        assertEquals(18538L, parsed.totalAmountMinor) // R$ 185,38
        assertEquals(16, parsed.items.size)

        // Valida primeiro item: BISC NATURAL S/GLUTE
        val item1 = parsed.items[0]
        assertEquals("BISC NATURAL S/GLUTE", item1.name)
        assertEquals("456753", item1.code)
        assertEquals("1", item1.quantity)
        assertEquals("UN", item1.unit)
        assertEquals("15.49", item1.unitPrice)
        assertEquals(1549L, item1.totalAmountMinor)

        // Garante que nenhum item contenha prefixos indevidos
        parsed.items.forEach { item ->
            assertFalse("Nome não pode conter DOCUMENTO AUXILIAR", item.name.contains("DOCUMENTO AUXILIAR"))
            assertFalse("Nome não pode conter CNPJ", item.name.contains("CNPJ:"))
            assertFalse("Código não pode conter 'Cdigo'", item.code?.startsWith("Cdigo", ignoreCase = true) == true)
            assertFalse("Unidade não pode ter prefixo 'UN: '", item.unit?.startsWith("UN: ") == true)
            assertFalse("Preço não pode ter prefixo 'Vl.'", item.unitPrice?.startsWith("Vl") == true)
        }
    }

    @Test
    fun `test note 2 - Daolio 6 items - 48140`() {
        val html = loadFixture("nfce_sp_48140.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261143460336000905653180000481401000885816", parsed.accessKey)
        assertEquals("48140", parsed.number)
        assertEquals("318", parsed.series)
        assertEquals("13526007875282748", parsed.protocol)
        assertEquals("J L DAOLIO & CIA LTDA", parsed.issuerName)
        assertEquals(3985L, parsed.totalAmountMinor) // R$ 39,85
        assertEquals(6, parsed.items.size)

        val item1 = parsed.items[0]
        assertEquals("AMEND ELMA JAP 145G", item1.name)
        assertEquals("599887", item1.code)
        assertEquals("1", item1.quantity)
        assertEquals("UN", item1.unit)
        assertEquals("7.99", item1.unitPrice)
        assertEquals(799L, item1.totalAmountMinor)

        parsed.items.forEach { item ->
            assertFalse("Nome não pode conter cabeçalho", item.name.contains("DOCUMENTO AUXILIAR"))
            assertFalse("Código não pode conter 'Cdigo'", item.code?.startsWith("Cdigo") == true)
        }
    }

    @Test
    fun `test note 3 - Vitalle 9 items - 75081`() {
        val html = loadFixture("nfce_sp_75081.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261248124369000132650010000750811937839314", parsed.accessKey)
        assertEquals("75081", parsed.number)
        assertEquals("1", parsed.series)
        assertEquals("13526008333429232", parsed.protocol)
        assertEquals("VITALLE EMPORIO NATURAL LTDA", parsed.issuerName)
        assertEquals("48.124.369/0001-32", parsed.issuerTaxId)
        assertEquals(18387L, parsed.totalAmountMinor) // R$ 183,87
        assertEquals(9, parsed.items.size)

        val camomila = parsed.items.find { it.name.contains("CAMOMILA") }
        assertNotNull(camomila)
        assertEquals("137", camomila?.code)
        assertEquals("0.074", camomila?.quantity)
        assertEquals("KG", camomila?.unit)
        assertEquals(733L, camomila?.totalAmountMinor)
    }

    @Test
    fun `test note 4 - Daolio single item - 48163`() {
        val html = loadFixture("nfce_sp_48163.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261143460336000905653180000481631000886043", parsed.accessKey)
        assertEquals("48163", parsed.number)
        assertEquals("318", parsed.series)
        assertEquals("13526007878332253", parsed.protocol)
        assertEquals("J L DAOLIO & CIA LTDA", parsed.issuerName)
        assertEquals(1256L, parsed.totalAmountMinor) // R$ 12,56
        assertEquals(1, parsed.items.size)

        val yakult = parsed.items[0]
        assertEquals("LEITE FERM YAKULT MOR", yakult.name)
        assertEquals("748988", yakult.code)
        assertEquals("1", yakult.quantity)
        assertEquals("UN", yakult.unit)
        assertEquals("12.56", yakult.unitPrice)
        assertEquals(1256L, yakult.totalAmountMinor)
    }

    // --- Testes específicos cobrindo as 3 URLs solicitadas pelo usuário ---

    @Test
    fun `test URL 1 - Daolio 48140`() {
        val url = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=35261143460336000905653180000481401000885816|2|1|1|5b7f5a0058b2e9ab9fbcee8677d92950f356fd73"
        val key = com.mercados.app.data.importer.QrCodeHelper.extractAccessKey(url)
        assertEquals("35261143460336000905653180000481401000885816", key)

        val html = loadFixture("nfce_sp_48140.html")
        val parsed = HtmlReceiptParser.parse(html, fallbackAccessKey = key)

        assertEquals("35261143460336000905653180000481401000885816", parsed.accessKey)
        assertEquals("48140", parsed.number)
        assertEquals("318", parsed.series)
        assertEquals("13526007875282748", parsed.protocol)
        assertEquals("J L DAOLIO & CIA LTDA", parsed.issuerName)
        assertEquals("43.460.336/0009-05", parsed.issuerTaxId)
        assertEquals(3985L, parsed.totalAmountMinor)
        assertEquals(6, parsed.items.size)
    }

    @Test
    fun `test URL 2 - Daolio 48163`() {
        val url = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=35261143460336000905653180000481631000886043|2|1|1|f509bcca65c359f232e7a2c5f0aeb15cb739d154"
        val key = com.mercados.app.data.importer.QrCodeHelper.extractAccessKey(url)
        assertEquals("35261143460336000905653180000481631000886043", key)

        val html = loadFixture("nfce_sp_48163.html")
        val parsed = HtmlReceiptParser.parse(html, fallbackAccessKey = key)

        assertEquals("35261143460336000905653180000481631000886043", parsed.accessKey)
        assertEquals("48163", parsed.number)
        assertEquals("318", parsed.series)
        assertEquals("13526007878332253", parsed.protocol)
        assertEquals("J L DAOLIO & CIA LTDA", parsed.issuerName)
        assertEquals("43.460.336/0009-05", parsed.issuerTaxId)
        assertEquals(1256L, parsed.totalAmountMinor)
        assertEquals(1, parsed.items.size)
        assertEquals("LEITE FERM YAKULT MOR", parsed.items[0].name)
        assertEquals("748988", parsed.items[0].code)
    }

    @Test
    fun `test URL 3 - Vitalle 75081`() {
        val url = "https://www.nfce.fazenda.sp.gov.br/qrcode?p=35261248124369000132650010000750811937839314|3|1"
        val key = com.mercados.app.data.importer.QrCodeHelper.extractAccessKey(url)
        assertEquals("35261248124369000132650010000750811937839314", key)

        val html = loadFixture("nfce_sp_75081.html")
        val parsed = HtmlReceiptParser.parse(html, fallbackAccessKey = key)

        assertEquals("35261248124369000132650010000750811937839314", parsed.accessKey)
        assertEquals("75081", parsed.number)
        assertEquals("1", parsed.series)
        assertEquals("13526008333429232", parsed.protocol)
        assertEquals("VITALLE EMPORIO NATURAL LTDA", parsed.issuerName)
        assertEquals("48.124.369/0001-32", parsed.issuerTaxId)
        assertEquals(18387L, parsed.totalAmountMinor)
        assertEquals(9, parsed.items.size)
    }

    @Test
    fun `test full tabbed view extraction with NCM CFOP CEST and GTIN`() {
        val html = loadFixture("nfce_sp_abas_completas_exemplo.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261143460336000905653180000481631000886043", parsed.accessKey)
        assertEquals("48163", parsed.number)
        assertEquals("318", parsed.series)
        assertEquals("13526007878332253", parsed.protocol)
        assertEquals(1, parsed.items.size)

        val item = parsed.items[0]
        assertEquals("LEITE FERM YAKULT MOR", item.name)
        assertEquals("748988", item.code)
        assertEquals("04039000", item.ncm)
        assertEquals("1702100", item.cest)
        assertEquals("5405", item.cfop)
        assertEquals("7891156076260", item.gtin)
        assertEquals("1.0000", item.quantity)
        assertEquals("UN", item.unit)
        assertEquals(1256L, item.totalAmountMinor)
    }

    @Test
    fun `test note 5 - Drogaria Sao Paulo 3 items - 146690`() {
        val html = loadFixture("nfce_sp_146690.html")
        val parsed = HtmlReceiptParser.parse(html)

        assertEquals("35261261412110027436650320001466901840252710", parsed.accessKey)
        assertEquals("146690", parsed.number)
        assertEquals("32", parsed.series)
        assertEquals("DROGARIA SAO PAULO SA", parsed.issuerName)
        assertEquals("61.412.110/0274-36", parsed.issuerTaxId)
        assertEquals(9657L, parsed.totalAmountMinor) // R$ 96,57
        assertEquals(3, parsed.items.size)

        val item1 = parsed.items[0]
        assertEquals("LORATADIN 10MG 12CP CI", item1.name)
        assertEquals("769355", item1.code)
        assertEquals("1", item1.quantity)
        assertEquals("UN", item1.unit)
        assertEquals("22.36", item1.unitPrice)
        assertEquals(2236L, item1.totalAmountMinor)

        val item3 = parsed.items[2]
        assertEquals("GEL LIM DARROW OIL 400", item3.name)
        assertEquals("887145", item3.code)
        assertEquals("1", item3.quantity)
        assertEquals("UN", item3.unit)
        assertEquals("75.99", item3.unitPrice)
        assertEquals(7599L, item3.totalAmountMinor)

        // Consumidor
        assertEquals("540.551.048-39", parsed.consumerTaxId)
        assertEquals("MARIANA GOMES DE MELO", parsed.consumerName)
    }
}
