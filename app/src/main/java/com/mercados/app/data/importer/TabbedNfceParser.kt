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
        val operationNature = extractField(doc, text, "Natureza da Operação", "Natureza") ?: "VENDA DE MERCADORIAS"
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
        val consumerType = extractField(doc, text, "Consumidor final") ?: "1 - Consumidor final"
        val operationDest = extractField(doc, text, "Destino da operação") ?: "1 - Operação Interna"
        val buyerPres = extractField(doc, text, "Presença do Comprador") ?: "1 - Operação presencial"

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

            val icmsCst = extractRegex(chunk, """(?:Tributação do ICMS|CST)[:\s]+([^\n\r<]+?)(?=\s*Alíquota|\s*Valor|$)""")
            val ibsState = extractRegex(chunk, """Aliquota do IBS da UF[:\s]+([\d\.,]+)""")
            val cbs = extractRegex(chunk, """Aliquota da CBS[:\s]+([\d\.,]+)""")

            NfeProductFullInfo(
                itemNumber = item.itemNumber,
                name = item.name,
                code = item.code,
                ncm = item.ncm,
                cest = item.cest,
                cfop = item.cfop,
                eanCommercial = item.gtin,
                eanTaxable = item.gtin,
                quantity = item.quantity,
                commercialUnit = item.unit ?: "UN",
                unitPrice = item.unitPrice ?: "0,00",
                totalAmount = item.totalAmountMinor?.let { formatCentsToBr(it) } ?: "0,00",
                taxes = NfeProductTaxDetails(
                    icmsCst = icmsCst ?: "60 - Cobrado por ST",
                    icmsOrigin = "0 - Nacional",
                    ibsStateRate = ibsState ?: "0,10%",
                    cbsRate = cbs ?: "0,90%"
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
