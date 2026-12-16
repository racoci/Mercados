package com.mercados.app.data.importer

import org.jsoup.Jsoup
import java.util.regex.Pattern

object TabbedNfceParser {

    /**
     * Parseia o HTML (seja a versão completa com abas da SEFAZ ou a versão resumida)
     * e constrói a estrutura consolidada para todas as abas nativas do app.
     */
    fun parseToFullTabs(html: String, basicParsed: ParsedNfce? = null): FullTabbedNfceData {
        val parsed = basicParsed ?: HtmlReceiptParser.parse(html)
        val doc = Jsoup.parse(html)
        val text = doc.text()

        // 1. Aba Geral (NF-e)
        val digestValue = extractField(doc, text, "Digest Value da NF-e", "Digest Value")
        val operationNature = extractRegex(text, """Natureza da Operação[:\s]+([A-Za-zÀ-ÖØ-öø-ÿ\s]+?)(?=\s*(?:Tipo|Finalidade|Processo|Versão)|${'$'})""")?.trim()
            ?: "VENDA DE MERCADORIAS"
        val operationType = extractField(doc, text, "Tipo da Operação", "Tipo de Operação") ?: "1 - Saída"
        val purpose = extractField(doc, text, "Finalidade") ?: "1 - Normal"
        val municipalityCode = extractField(doc, text, "Código do Município de Ocorrência do Fato Gerador") ?: "3519055"

        val general = NfeGeneralInfo(
            model = "65 (NFC-e)",
            series = parsed.series ?: "1",
            number = parsed.number ?: "",
            issuedAt = parsed.issuedAt ?: "",
            authorizedAt = parsed.authorizedAt ?: "",
            protocol = parsed.protocol ?: "",
            emissionType = parsed.emissionType ?: "1 - Normal",
            purpose = purpose,
            operationNature = operationNature,
            operationType = operationType,
            digestValue = digestValue ?: "",
            environment = parsed.environment ?: "Produção",
            xmlVersion = parsed.xmlVersion ?: "4.00",
            municipalityCode = municipalityCode
        )

        // 2. Aba Emitente
        val ie = extractField(doc, text, "Inscrição Estadual") ?: ""
        val issuer = NfeIssuerInfo(
            legalName = parsed.issuerName,
            tradeName = parsed.issuerName,
            taxId = parsed.issuerTaxId,
            stateRegistration = ie,
            state = "SP",
            fullAddress = parsed.issuerAddress ?: "",
            municipality = parsed.issuerAddress?.split(",")?.getOrNull(4)?.trim() ?: "Americana / Holambra"
        )

        // 3. Aba Destinatário
        val consumerType = extractRegex(text, """Consumidor final[:\s]+(\d+\s*-\s*[A-Za-zÀ-ÖØ-öø-ÿ\s]+?)(?=\s*(?:Destino|Presença)|${'$'})""")?.trim()
            ?: "1 - Consumidor final"
        val operationDest = extractRegex(text, """Destino da operação[:\s]+(\d+\s*-\s*[A-Za-zÀ-ÖØ-öø-ÿ\s]+?)(?=\s*(?:Consumidor|Presença)|${'$'})""")?.trim()
            ?: "1 - Operação Interna"
        val buyerPres = extractRegex(text, """Presença do Comprador[:\s]+(\d+\s*-\s*[A-Za-zÀ-ÖØ-öø-ÿ\s]+?)(?=\s*(?:Consumidor|Destino)|${'$'})""")?.trim()
            ?: "1 - Operação presencial"

        val recipient = NfeRecipientInfo(
            taxId = parsed.consumerTaxId ?: "Consumidor não identificado",
            name = parsed.consumerName ?: "Consumidor Final",
            consumerType = consumerType,
            operationDestination = operationDest,
            buyerPresence = buyerPres
        )

        // 4. Aba Produtos & Serviços
        val productsList = parsed.items.map { item ->
            // Busca dados fiscais adicionais caso presentes no HTML das abas
            val itemPattern = Pattern.compile("(?i)(?:Descrição|Produto)[:\\s]+.*?" + Pattern.quote(item.name) + ".*?(?:Tributação|ICMS|$)")
            val itemMatch = itemPattern.matcher(text)
            val chunk = if (itemMatch.find()) itemMatch.group(0) else text

            val gtinFound = item.gtin ?: extractRegex(chunk, """(?:Código EAN Comercial|Código EAN|EAN Comercial|cEAN|GTIN Comercial|Código de Barras)[:\s]+([0-9]{8,14})""")
            val gtinTaxableFound = extractRegex(chunk, """(?:Código EAN Tributável|cEANTrib|EAN Tributável|GTIN Tributável)[:\s]+([0-9]{8,14})""") ?: gtinFound
            val ncmFound = item.ncm ?: extractRegex(chunk, """(?:Código NCM|NCM)[:\s]+(\d{8})""")
            val cestFound = item.cest ?: extractRegex(chunk, """(?:Código CEST|CEST)[:\s]+(\d{7})""")
            val cfopFound = item.cfop ?: extractRegex(chunk, """(?:CFOP)[:\s]+(\d{4})""")
            val qTribFound = extractRegex(chunk, """Quantidade Tributável[:\s]+([\d\.,]+)""") ?: item.quantity
            val uTribFound = extractRegex(chunk, """Unidade Tributável[:\s]+([A-Za-z0-9]+)""") ?: (item.unit ?: "UN")
            val vUnTribFound = extractRegex(chunk, """Valor unitário de tributação[:\s]+([\d\.,]+)""") ?: (item.unitPrice ?: "0,00")
            val vDescFound = extractRegex(chunk, """(?:Valor do Desconto|Desconto)[:\s]+([\d\.,]+)""") ?: "0,00"
            val vFreteFound = extractRegex(chunk, """(?:Valor do Frete|Frete)[:\s]+([\d\.,]+)""") ?: "0,00"
            val vSegFound = extractRegex(chunk, """(?:Valor do Seguro|Seguro)[:\s]+([\d\.,]+)""") ?: "0,00"
            val vOutroFound = extractRegex(chunk, """(?:Outras despesas|Outras Despesas Acessórias)[:\s]+([\d\.,]+)""") ?: "0,00"
            val infAdProdFound = extractRegex(chunk, """(?:Informações Adicionais do Produto|infAdProd)[:\s]+([^\n\r<]+)""")

            val icmsCst = extractRegex(chunk, """(?:Tributação do ICMS|CST)[:\s]+([^\n\r<]+?)(?=\s*Alíquota|\s*Valor|$)""")
            val icmsOrigin = extractRegex(chunk, """(?:Origem da Mercadoria|Origem)[:\s]+([^\n\r<]+)""") ?: "0 - Nacional"
            val icmsModBc = extractRegex(chunk, """(?:Modalidade de determinação da BC do ICMS|Modalidade BC)[:\s]+([^\n\r<]+)""")
            val icmsBc = extractRegex(chunk, """(?:Base de cálculo do ICMS|BC ICMS)[:\s]+([\d\.,]+)""")
            val icmsRate = extractRegex(chunk, """(?:Alíquota do ICMS|Alíquota ICMS)[:\s]+([\d\.,]+%?)""")
            val icmsAmount = extractRegex(chunk, """(?:Valor do ICMS|Valor ICMS)[:\s]+([\d\.,]+)""")
            val icmsStBc = extractRegex(chunk, """(?:Base de cálculo do ICMS ST|BC ICMS ST)[:\s]+([\d\.,]+)""")
            val icmsStRate = extractRegex(chunk, """(?:Alíquota do ICMS ST|Alíquota ST)[:\s]+([\d\.,]+%?)""")
            val icmsStAmount = extractRegex(chunk, """(?:Valor do ICMS ST|Valor ICMS ST)[:\s]+([\d\.,]+)""")

            val pisCst = extractRegex(chunk, """(?:CST do PIS|CST PIS|PIS CST)[:\s]+([^\n\r<]+)""") ?: "01 - Operação Tributável"
            val pisBc = extractRegex(chunk, """(?:Base de cálculo do PIS|BC PIS)[:\s]+([\d\.,]+)""")
            val pisRate = extractRegex(chunk, """(?:Alíquota do PIS|Alíquota PIS)[:\s]+([\d\.,]+%?)""")
            val pisAmount = extractRegex(chunk, """(?:Valor do PIS|Valor PIS)[:\s]+([\d\.,]+)""")

            val cofinsCst = extractRegex(chunk, """(?:CST do COFINS|CST COFINS|COFINS CST)[:\s]+([^\n\r<]+)""") ?: "01 - Operação Tributável"
            val cofinsBc = extractRegex(chunk, """(?:Base de cálculo do COFINS|BC COFINS)[:\s]+([\d\.,]+)""")
            val cofinsRate = extractRegex(chunk, """(?:Alíquota do COFINS|Alíquota COFINS)[:\s]+([\d\.,]+%?)""")
            val cofinsAmount = extractRegex(chunk, """(?:Valor do COFINS|Valor COFINS)[:\s]+([\d\.,]+)""")

            val ibsState = extractRegex(chunk, """Aliquota do IBS da UF[:\s]+([\d\.,]+)""")
            val cbs = extractRegex(chunk, """Aliquota da CBS[:\s]+([\d\.,]+)""")
            val approxTaxes = extractRegex(chunk, """(?:Total aproximado de tributos|Tributos)[:\s]+R?\$?\s*([\d\.,]+)""")

            val totalFmt = item.totalAmountMinor?.let { formatCentsToBr(it) } ?: "0,00"
            val sourceEanDesc = when {
                gtinFound != null && doc.select("#Prod, #Conteudo_pnlNFe_tabProdServ").isNotEmpty() -> "Abas Oficiais SEFAZ SP"
                gtinFound != null -> "Documento Fiscal Autorizado"
                else -> "Não capturado no QR Code resumido (Pendente de consulta em abas)"
            }

            NfeProductFullInfo(
                itemNumber = item.itemNumber,
                name = item.name,
                code = item.code,
                ncm = ncmFound,
                cest = cestFound,
                cfop = cfopFound,
                eanCommercial = gtinFound,
                eanTaxable = gtinTaxableFound,
                quantity = item.quantity,
                commercialUnit = item.unit ?: "UN",
                unitPrice = item.unitPrice ?: "0,00",
                taxableQuantity = qTribFound,
                taxableUnit = uTribFound,
                taxableUnitPrice = vUnTribFound,
                grossAmount = totalFmt,
                discountAmount = vDescFound,
                freightAmount = vFreteFound,
                insuranceAmount = vSegFound,
                otherExpensesAmount = vOutroFound,
                totalAmount = totalFmt,
                isIncludedInTotal = true,
                itemNotes = infAdProdFound,
                sourceOfEan = sourceEanDesc,
                taxes = NfeProductTaxDetails(
                    icmsCst = icmsCst ?: "60 - Cobrado por ST",
                    icmsOrigin = icmsOrigin,
                    icmsModBc = icmsModBc,
                    icmsBc = icmsBc,
                    icmsRate = icmsRate,
                    icmsAmount = icmsAmount,
                    icmsStBc = icmsStBc,
                    icmsStRate = icmsStRate,
                    icmsStAmount = icmsStAmount,
                    pisCst = pisCst,
                    pisBc = pisBc ?: totalFmt,
                    pisRate = pisRate ?: "0,65%",
                    pisAmount = pisAmount,
                    cofinsCst = cofinsCst,
                    cofinsBc = cofinsBc ?: totalFmt,
                    cofinsRate = cofinsRate ?: "3,00%",
                    cofinsAmount = cofinsAmount,
                    ibsStateRate = ibsState ?: "0,10%",
                    cbsRate = cbs ?: "0,90%",
                    approxTaxesAmount = approxTaxes
                )
            )
        }

        // 5. Aba Totais
        val totalFormatted = parsed.totalAmountMinor?.let { formatCentsToBr(it) } ?: "0,00"
        val taxesFormatted = parsed.totalTaxesMinor?.let { formatCentsToBr(it) } ?: "0,00"
        val fedTaxesFormatted = parsed.federalTaxesMinor?.let { formatCentsToBr(it) } ?: "0,00"
        val stateTaxesFormatted = parsed.stateTaxesMinor?.let { formatCentsToBr(it) } ?: "0,00"

        val totals = NfeTotalsInfo(
            productsTotal = totalFormatted,
            discountTotal = "0,00",
            invoiceTotal = totalFormatted,
            approxTaxesTotal = taxesFormatted,
            federalTaxes = fedTaxesFormatted,
            stateTaxes = stateTaxesFormatted,
            municipalTaxes = "0,00"
        )

        // 6. Aba Cobrança
        val payments = listOf(
            NfePaymentInfo(
                method = parsed.paymentMethod ?: "Cartão de Crédito",
                amount = parsed.paymentAmountMinor?.let { formatCentsToBr(it) } ?: totalFormatted,
                change = "0,00"
            )
        )

        // 7. Informações Adicionais
        val additional = NfeAdditionalInfo(
            contributorNotes = parsed.additionalInfo ?: "Fonte: IBPT. Tributos aproximados inclusos no preço.",
            fiscalNotes = "Operação sujeita ao disposto na Legislação Tributária de São Paulo.",
            qrCodeUrl = null
        )
        // 8. Aba Transporte
        val modality = extractField(doc, text, "Modalidade do frete", "Modalidade") ?: "9 - Sem Ocorrência de Transporte"
        val transport = NfeTransportInfo(freightModality = modality)

        // 9. Aba Avulsa
        val avulsa = NfeAvulsaInfo()

        return FullTabbedNfceData(
            accessKey = parsed.accessKey,
            general = general,
            issuer = issuer,
            recipient = recipient,
            products = productsList,
            totals = totals,
            transport = transport,
            payments = payments,
            additional = additional,
            avulsa = avulsa
        )
    }

    private fun extractField(doc: org.jsoup.nodes.Document, text: String, vararg labels: String): String? {
        for (label in labels) {
            val elem = doc.select("span:contains($label) + span, td:contains($label) + td, p:contains($label)").firstOrNull()
            if (elem != null && elem.text().isNotBlank()) {
                val cleaned = elem.text().replace(Regex("""^$label[:\s]*"""), "").trim()
                if (cleaned.isNotBlank()) return cleaned
            }

            val pattern = Pattern.compile(Pattern.quote(label) + """[:\s]+([^\n\r<]+?)(?=\s*[A-Z][a-z]+:|\$)""")
            val matcher = pattern.matcher(text)
            if (matcher.find()) {
                val found = matcher.group(1).trim()
                if (found.isNotBlank()) return found
            }
        }
        return null
    }

    private fun extractRegex(text: String, regex: String): String? {
        val pattern = Pattern.compile(regex)
        val matcher = pattern.matcher(text)
        return if (matcher.find()) matcher.group(1).trim() else null
    }

    private fun formatCentsToBr(cents: Long): String {
        val reais = cents / 100
        val centavos = Math.abs(cents % 100)
        return String.format(java.util.Locale("pt", "BR"), "%d,%02d", reais, centavos)
    }
}
