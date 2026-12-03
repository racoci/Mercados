package com.mercados.app

import com.mercados.app.data.importer.HtmlReceiptParser
import com.mercados.app.data.importer.QrCodeHelper
import org.junit.Assert.*
import org.junit.Test

class HtmlReceiptParserTest {

    private val sampleNoteText = """
        DOCUMENTO AUXILIAR DA NOTA FISCAL DE CONSUMIDOR ELETRÔNICA


        VITALLE EMPORIO NATURAL LTDA
        CNPJ: 48.124.369/0001-32
        Rua do Vaticano , 30 , ANEXO MERCADO , Jardim Sao Domingos , Americana , SP
        CAMOMILA NACIONAL (Código: 137 )
        Qtde.:0,074   UN: KG   Vl. Unit.:   99    Vl. Total
        7,33
        ALFAZEMA FLOR (Código: 555 )
        Qtde.:0,096   UN: KG   Vl. Unit.:   299    Vl. Total
        28,70
        MACA PERUANA (Código: 252 )
        Qtde.:0,116   UN: KG   Vl. Unit.:   129    Vl. Total
        14,96
        SOPA LOW CARB (Código: CFOP5102 )
        Qtde.:1   UN: UN   Vl. Unit.:   19,9    Vl. Total
        19,90
        CRAVO EM GRAO (Código: 157 )
        Qtde.:0,075   UN: KG   Vl. Unit.:   149    Vl. Total
        11,17
        DRAGEADO AMENDOA (Código: 125 )
        Qtde.:0,06   UN: KG   Vl. Unit.:   299    Vl. Total
        17,94
        LOURO EM FOLHAS (Código: 185 )
        Qtde.:1   UN: UN   Vl. Unit.:   6    Vl. Total
        6,00
        MORANGO LIOFI ZERO (Código: 309 )
        Qtde.:0,074   UN: KG   Vl. Unit.:   599    Vl. Total
        44,33
        MORANGO LIOFI ZERO (Código: 309 )
        Qtde.:0,056   UN: KG   Vl. Unit.:   599    Vl. Total
        33,54
        Qtd. total de itens:9
        Valor a pagar R$:183,87
        Forma de pagamento:Valor pago R$:
        Cartão de Crédito183,87
        TrocoNaN
        Informação dos Tributos Totais Incidentes (Lei Federal 12.741/2012) R$
        60,36
        Informações gerais da Nota
        EMISSÃO NORMAL

        Número: 75081 Série: 1 Emissão: 02/12/2026 19:49:58 - Via Consumidor

        Protocolo de Autorização: 13526008333429232 02/12/2026 19:49:52

        Ambiente de Produção - Versão XML: 4.00 - Versão XSLT: 2.05
        Chave de acesso
        Consulte pela Chave de Acesso em https://www.nfce.fazenda.sp.gov.br/consulta

        Chave de acesso:
        3526 1248 1243 6900 0132 6500 1000 0750 8119 3783 9314
        Consumidor
        CPF: 540.551.048-39
        Nome: Consumidor Final
        Informações de interesse do contribuinte
        Total aproximado de tributos: R$ 60,36 (32,83%) Federais R$ 27,27 (14,83%) Estaduais R$ 33,10 (18,00%) . Fonte IBPT.
        Data/Hora: 02/12/2026 20:34 
    """.trimIndent()

    @Test
    fun `parse sample note extracts all fields correctly`() {
        val parsed = HtmlReceiptParser.parse(sampleNoteText)

        assertEquals("35261248124369000132650010000750811937839314", parsed.accessKey)
        assertEquals("VITALLE EMPORIO NATURAL LTDA", parsed.issuerName)
        assertEquals("48.124.369/0001-32", parsed.issuerTaxId)
        assertEquals("75081", parsed.number)
        assertEquals("1", parsed.series)
        assertEquals("02/12/2026 19:49:58", parsed.issuedAt)
        assertEquals("13526008333429232", parsed.protocol)
        assertEquals("Produção", parsed.environment)
        assertEquals("4.00", parsed.xmlVersion)

        // Totais
        assertEquals(9, parsed.items.size)
        assertEquals(9, parsed.totalQuantityItems)
        assertEquals(18387L, parsed.totalAmountMinor) // R$ 183,87
        assertEquals(6036L, parsed.totalTaxesMinor)   // R$ 60,36
        assertEquals(2727L, parsed.federalTaxesMinor) // R$ 27,27
        assertEquals(3310L, parsed.stateTaxesMinor)   // R$ 33,10

        // Itens
        val item1 = parsed.items[0]
        assertEquals("CAMOMILA NACIONAL", item1.name)
        assertEquals("137", item1.code)
        assertEquals("0.074", item1.quantity)
        assertEquals("KG", item1.unit)
        assertEquals("99", item1.unitPrice)
        assertEquals(733L, item1.totalAmountMinor) // R$ 7,33

        val item4 = parsed.items[3]
        assertEquals("SOPA LOW CARB", item4.name)
        assertEquals("CFOP5102", item4.code)
        assertEquals("1", item4.quantity)
        assertEquals("UN", item4.unit)
        assertEquals("19.9", item4.unitPrice)
        assertEquals(1990L, item4.totalAmountMinor) // R$ 19,90

        val item8 = parsed.items[7]
        assertEquals("MORANGO LIOFI ZERO", item8.name)
        assertEquals("309", item8.code)
        assertEquals("0.074", item8.quantity)
        assertEquals("KG", item8.unit)
        assertEquals("599", item8.unitPrice)
        assertEquals(4433L, item8.totalAmountMinor) // R$ 44,33

        // Consumidor
        assertEquals("540.551.048-39", parsed.consumerTaxId)
        assertEquals("Consumidor Final", parsed.consumerName)

        // Pagamento
        assertEquals("Cartão de Crédito", parsed.paymentMethod)
        assertEquals(18387L, parsed.paymentAmountMinor)
    }

    @Test
    fun `extract access key from qr url`() {
        val url = "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=35261248124369000132650010000750811937839314|3|1"
        val key = QrCodeHelper.extractAccessKey(url)
        assertEquals("35261248124369000132650010000750811937839314", key)
    }

    @Test
    fun `parse single item sefaz html table extracts clean product name and code`() {
        val html = """
            <div class="txtTopo">J L DAOLIO &amp; CIA LTDA</div>
            <div class="text">CNPJ: 43.460.336/0009-05</div>
            <div class="text">RODOVIA SP 107 KM 32 - PREFEITO A , 0 , , CENTRO , HOLAMBRA , SP</div>
            <table border="0" align="center" cellpadding="0" cellspacing="0" id="tabResult" class="filterable">
              <tr id="Item + 1">
                <td valign="top">
                  <span class="txtTit">LEITE FERM YAKULT MOR</span>
                  <span class="RCod">
                    (Código:
                    748988
                    )
                  </span>
                  <br>
                  <span class="Rqtd">
                    <strong>Qtde.:</strong>1</span>
                  <span class="RUN">
                    <strong>UN: </strong>UN</span>
                  <span class="RvlUnit">
                    <strong>Vl. Unit.:</strong>
                    12,56</span>
                </td>
                <td align="right" valign="top" class="txtTit noWrap">
                  Vl. Total
                  <br><span class="valor">12,56</span></td>
              </tr>
            </table>
            <div id="linhaTotal">
              <label>Qtd. total de itens:</label>
              <span class="totalNumb">1</span>
            </div>
            <div id="linhaTotal">
              <label>Valor a pagar R$:</label>
              <span class="totalNumb txtRight">12,56</span>
            </div>
        """.trimIndent()

        val parsed = HtmlReceiptParser.parse(html)
        assertEquals("J L DAOLIO & CIA LTDA", parsed.issuerName)
        assertEquals(1, parsed.items.size)
        val item = parsed.items[0]
        assertEquals("LEITE FERM YAKULT MOR", item.name)
        assertEquals("748988", item.code)
        assertEquals("1", item.quantity)
        assertEquals("UN", item.unit)
        assertEquals("12.56", item.unitPrice)
        assertEquals(1256L, item.totalAmountMinor)
    }
}
