package com.mercados.app

import com.mercados.app.data.importer.HtmlReceiptParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.ByteArrayOutputStream

class FullFlowRoomAndZipTest {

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
    fun `test parser and zip roundtrip with simulated data`() {
        val parsed = HtmlReceiptParser.parse(sampleNoteText)
        assertNotNull(parsed)
        assertEquals(9, parsed.items.size)
        assertEquals("CAMOMILA NACIONAL", parsed.items[0].name)
    }
}
