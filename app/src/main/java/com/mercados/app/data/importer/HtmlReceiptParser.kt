package com.mercados.app.data.importer

import org.jsoup.Jsoup
import java.util.regex.Pattern

object HtmlReceiptParser {

    /**
     * Parseia o HTML ou texto da consulta pública de NFC-e de São Paulo.
     * @param html Conteúdo HTML ou texto extraído da página.
     * @param fallbackAccessKey Chave de acesso extraída da URL caso não esteja explícita no texto.
     */
    fun parse(html: String, fallbackAccessKey: String? = null): ParsedNfce {
        val doc = Jsoup.parse(html)
        val isHtml = html.contains("<html", ignoreCase = true) || html.contains("<table", ignoreCase = true) || html.contains("<div", ignoreCase = true)
        val plainText = if (isHtml) {
            doc.select("br, p, tr, div, li, h1, h2, h3, h4, table").append("\n")
            doc.text()
        } else {
            html
        }
        // 1. Chave de acesso (44 dígitos)
        val extractedKey = extractAccessKey(html, plainText) ?: fallbackAccessKey.orEmpty()
        val cleanKey = extractedKey.replace(Regex("[^0-9]"), "")

        // 2. Emitente (CNPJ, Razão Social, Endereço)
        val cnpjMatcher = Pattern.compile("""CNPJ[:\s]+([\d\./-]+)""", Pattern.CASE_INSENSITIVE).matcher(plainText)
        val rawCnpj = if (cnpjMatcher.find()) cnpjMatcher.group(1).trim() else ""
        val issuerTaxId = if (rawCnpj.isNotBlank()) rawCnpj else {
            if (cleanKey.length == 44) {
                val digits = cleanKey.substring(6, 20)
                "${digits.substring(0, 2)}.${digits.substring(2, 5)}.${digits.substring(5, 8)}/${digits.substring(8, 12)}-${digits.substring(12, 14)}"
            } else ""
        }
        val issuerName = extractIssuerName(doc, plainText)
        val issuerAddress = extractIssuerAddress(plainText, issuerTaxId)

        // 3. Informações da Nota Fiscal
        val numberStr = extractPattern(plainText, """Número(?:\s*NFC-e)?[:\s]+([\d\.]+)""")
        val number = numberStr?.replace(".", "")?.trim()?.trimStart('0')?.ifBlank { "0" }
        val series = extractPattern(plainText, """Série[:\s]+(\d+)""")
        val issuedAt = extractPattern(plainText, """Emissão:\s*(\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2})""")
        // Protocolo e data de autorização
        val protocolStr = doc.select("strong:contains(Protocolo de Autorização)").firstOrNull()?.parent()?.text() ?: plainText
        val protocolMatch = Regex("""Protocolo de Autorização:\s*(\d+)""").find(protocolStr)
        val protocol = protocolMatch?.groupValues?.get(1) ?: extractPattern(plainText, """Protocolo de Autorização:\s*(\d+)""")
        val authMatch = Regex("""Protocolo de Autorização:\s*\d+\s+(\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2})""").find(protocolStr)
        val authorizedAt = authMatch?.groupValues?.get(1)

        // Informações adicionais de interesse do fisco / contribuinte
        val infoElem = doc.select("h4:contains(Informações de interesse) ~ ul li, h4:contains(Informações de interesse) ~ p").firstOrNull()
        val additionalInfo = infoElem?.text()?.trim()?.ifBlank { null }
            ?: extractPattern(plainText, """Informações de interesse do (?:fisco|contribuinte)[:\s]+([^\n\r<]+?)(?=\s*Data/Hora|\$)""")?.trim()?.ifBlank { null }
        val emissionType = extractPattern(plainText, """Tipo de Emissão[:\s]+(\d+\s*-\s*[A-Za-z]+|[A-Za-z]+)""")
            ?: extractPattern(plainText, """(EMISSÃO\s+NORMAL|EMISSÃO\s+CONTINGÊNCIA)""")
        val environment = extractPattern(plainText, """Ambiente de\s+([A-Za-zçãõ]+)""")
        val xmlVersion = extractPattern(plainText, """Versão XML:\s*([\d\.]+)""")

        // 4. Consumidor (extração precisa do DOM com fallback)
        val cpfElem = doc.select("strong:contains(CPF:)").firstOrNull()?.parent()
        val consumerTaxId = (cpfElem?.text()?.replace(Regex("""CPF[:\s]*""", RegexOption.IGNORE_CASE), "")?.trim()?.ifBlank { null })
            ?: extractPattern(plainText, """CPF[:\s]+([\d\.-]+)""")
        val nomeElem = doc.select("strong:contains(Nome:)").firstOrNull()?.parent()
        val rawConsumerName = (nomeElem?.text()?.replace(Regex("""Nome:\s*""", RegexOption.IGNORE_CASE), "")?.trim()?.ifBlank { null })
            ?: extractPattern(plainText, """Nome:\s*([^\n\r]+?)(?=\s*Informações|\s*Data/Hora|\$)""")
        val consumerName = rawConsumerName?.takeIf {
            it.isNotBlank() && !it.startsWith("Informações", ignoreCase = true)
        }?.trim()
        // 5. Itens da Nota (prioriza extração rica de abas completas com NCM, CFOP, EAN e CEST)
        val fullTabsItems = extractItemsFromFullTabs(doc)
        val items = if (fullTabsItems.isNotEmpty()) fullTabsItems else extractItems(doc, plainText)

        // 6. Totais e Pagamentos
        val totalQtyStr = extractPattern(plainText, """Qtd\.\s*total\s*de\s*itens\s*:\s*(\d+)""")
        val totalQty = totalQtyStr?.toIntOrNull() ?: items.size

        val totalAmountStr = extractPattern(plainText, """Valor\s*a\s*pagar\s*R\$\s*:\s*([\d\.,]+)""")
        val totalAmountMinor = parseCurrencyToMinor(totalAmountStr)

        val totalTaxesStr = extractPattern(plainText, """Informação dos Tributos Totais Incidentes.*?R\$\s*([\d\.,]+)""")
        val totalTaxesMinor = parseCurrencyToMinor(totalTaxesStr)

        val federalTaxesStr = extractPattern(plainText, """Federais\s*R\$\s*([\d\.,]+)""")
        val federalTaxesMinor = parseCurrencyToMinor(federalTaxesStr)

        val stateTaxesStr = extractPattern(plainText, """Estaduais\s*R\$\s*([\d\.,]+)""")
        val stateTaxesMinor = parseCurrencyToMinor(stateTaxesStr)

        // Pagamento
        val (paymentMethod, paymentAmountMinor) = extractPayment(plainText, totalAmountMinor)

        return ParsedNfce(
            accessKey = cleanKey,
            series = series,
            number = number,
            issuedAt = issuedAt,
            authorizedAt = authorizedAt,
            protocol = protocol,
            emissionType = emissionType,
            environment = environment,
            xmlVersion = xmlVersion,
            issuerName = issuerName,
            issuerTaxId = issuerTaxId,
            issuerAddress = issuerAddress,
            consumerTaxId = consumerTaxId,
            consumerName = consumerName?.trim(),
            items = items,
            totalQuantityItems = totalQty,
            totalAmountMinor = totalAmountMinor,
            totalTaxesMinor = totalTaxesMinor,
            federalTaxesMinor = federalTaxesMinor,
            stateTaxesMinor = stateTaxesMinor,
            paymentMethod = paymentMethod,
            paymentAmountMinor = paymentAmountMinor,
            additionalInfo = additionalInfo?.trim(),
            rawContent = html
        )
    }

    private fun extractAccessKey(html: String, plainText: String): String? {
        // Tenta achar 44 dígitos no texto
        val keyMatcher = Pattern.compile("""Chave de acesso:\s*([\d\s]{44,60})""").matcher(plainText)
        if (keyMatcher.find()) {
            val key = keyMatcher.group(1).replace(Regex("[^0-9]"), "")
            if (key.length == 44) return key
        }

        // Tenta achar qualquer sequência de 44 dígitos
        val digitsMatcher = Pattern.compile("""\b(\d{44})\b""").matcher(html)
        if (digitsMatcher.find()) {
            return digitsMatcher.group(1)
        }

        // Procura no parâmetro p= do link
        val urlParamMatcher = Pattern.compile("""p=([0-9]{44})""").matcher(html)
        if (urlParamMatcher.find()) {
            return urlParamMatcher.group(1)
        }

        return null
    }

    private fun extractIssuerName(doc: org.jsoup.nodes.Document, text: String): String {
        // Seletor CSS padrão do portal SEFAZ SP
        val topoElem = doc.select(".txtTopo, .topo, #conteudo h3, #conteudo .empresa").firstOrNull()
        if (topoElem != null && topoElem.text().isNotBlank()) {
            return topoElem.text().trim()
        }
        // Seletor ou regex de abas completas da SEFAZ
        val abasNameMatch = Regex("""Nome\s*/\s*Razão Social[:\s]+([^\n\r<]+?)(?=\s*Inscrição|\s*Nome Fantasia|\s*UF|$)""", RegexOption.IGNORE_CASE).find(text)
        if (abasNameMatch != null && abasNameMatch.groupValues[1].trim().isNotBlank()) {
            return abasNameMatch.groupValues[1].trim()
        }


        // Extrai a linha entre o cabeçalho auxiliar e o CNPJ
        val docAuxPattern = Pattern.compile(
            """DOCUMENTO AUXILIAR DA NOTA FISCAL DE CONSUMIDOR ELETRÔNICA\s+([^\n\r]+?)\s+CNPJ:""",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = docAuxPattern.matcher(text)
        if (matcher.find()) {
            return matcher.group(1).trim()
        }

        // Fallback: busca texto anterior ao primeiro CNPJ
        val lines = text.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }
        for (i in lines.indices) {
            if (lines[i].contains("CNPJ:", ignoreCase = true) && i > 0) {
                val candidate = lines[i - 1]
                if (!candidate.contains("DOCUMENTO AUXILIAR", ignoreCase = true)) {
                    return candidate
                }
            }
        }
        return "Estabelecimento Comercial"
    }

    private fun extractIssuerAddress(text: String, taxId: String): String? {
        val lines = text.split("\n", "\r").map { it.trim() }.filter { it.isNotBlank() }
        for (i in lines.indices) {
            if (lines[i].contains("CNPJ:", ignoreCase = true) && i + 1 < lines.size) {
                val nextLine = lines[i + 1]
                if (!nextLine.contains("Código:", ignoreCase = true)) {
                    return nextLine
                }
            }
        }
        return null
    }

    private fun extractItems(doc: org.jsoup.nodes.Document, plainText: String): List<ParsedItem> {
        val items = mutableListOf<ParsedItem>()

        // 0. Tentar extração da visualização completa em abas (NFe Abas Completas - ConsultaPublica.aspx)
        val tabItems = extractItemsFromFullTabs(doc)
        if (tabItems.isNotEmpty()) {
            return tabItems
        }

        // 1. Tentar extração via seletores CSS específicos da página oficial da SEFAZ SP (Consulta Resumida)
        val rows = doc.select("#tabResult tr, table.tableItems tr")
        if (rows.isNotEmpty()) {
            var itemIndex = 1
            for (row in rows) {
                val nameElem = row.select(".txtTit, .item-nome").firstOrNull()
                val codeElem = row.select(".RCod, .item-codigo").firstOrNull()
                val qtyElem = row.select(".Rqtd, .RQtde, .item-qtde").firstOrNull()
                val unitElem = row.select(".RUN, .item-unidade").firstOrNull()
                val priceElem = row.select(".RvlUnit, .item-preco").firstOrNull()
                val totalElem = row.select(".valor, .item-total").firstOrNull()

                if (nameElem != null && totalElem != null) {
                    val rawCode = codeElem?.text().orEmpty()
                    val codeMatch = Regex("""Código:\s*([^\s\)]+)""", RegexOption.IGNORE_CASE).find(rawCode)
                    val code = codeMatch?.groupValues?.get(1)?.trim()
                        ?: rawCode.replace(Regex("[^0-9a-zA-Z]"), "")
                            .removePrefix("Cdigo")
                            .removePrefix("Codigo")
                            .ifBlank { null }

                    val rawQty = qtyElem?.text().orEmpty()
                    val cleanQty = rawQty.replace(Regex("""Qtde\.:?""", RegexOption.IGNORE_CASE), "").trim()

                    val rawUnit = unitElem?.text().orEmpty()
                    val cleanUnit = rawUnit.replace(Regex("""UN:\s*""", RegexOption.IGNORE_CASE), "").trim().uppercase()

                    val rawPrice = priceElem?.text().orEmpty()
                    val cleanPrice = rawPrice.replace(Regex("""Vl\.\s*Unit\.:?""", RegexOption.IGNORE_CASE), "").trim()

                    // Extração de dados da visualização em abas detalhadas
                    val ncmElem = row.select(".ncm, span:contains(NCM)").firstOrNull()
                    val ncm = ncmElem?.text()?.replace(Regex("[^0-9]"), "")?.takeIf { it.isNotBlank() }

                    val cfopElem = row.select(".cfop, span:contains(CFOP)").firstOrNull()
                    val cfop = cfopElem?.text()?.replace(Regex("[^0-9]"), "")?.takeIf { it.isNotBlank() }

                    val gtinElem = row.select(".ean, .cEAN, span:contains(EAN), span:contains(GTIN)").firstOrNull()
                    val gtin = gtinElem?.text()?.replace(Regex("[^0-9]"), "")?.takeIf { it.isNotBlank() && it != "SEM GTIN" }

                    val cestElem = row.select(".cest, span:contains(CEST)").firstOrNull()
                    val cest = cestElem?.text()?.replace(Regex("[^0-9]"), "")?.takeIf { it.isNotBlank() }

                    items.add(
                        ParsedItem(
                            itemNumber = itemIndex++,
                            code = code,
                            name = nameElem.text().trim(),
                            quantity = cleanDecimal(if (cleanQty.isNotBlank()) cleanQty else "1"),
                            unit = if (cleanUnit.isNotBlank()) cleanUnit else "UN",
                            unitPrice = cleanDecimal(if (cleanPrice.isNotBlank()) cleanPrice else "0"),
                            totalAmountMinor = parseCurrencyToMinor(totalElem.text()),
                            gtin = gtin,
                            ncm = ncm,
                            cfop = cfop,
                            cest = cest
                        )
                    )
                }
            }
            if (items.isNotEmpty()) return items
        }

        // 2. Extração via Regex no texto do documento (formato clássico da SEFAZ SP colado pelo usuário)
        // Exemplo:
        // CAMOMILA NACIONAL (Código: 137 )
        // Qtde.:0,074   UN: KG   Vl. Unit.:   99    Vl. Total
        // 7,33
        val itemPattern = Pattern.compile(
            """([^\n\r]+?)\s*\(Código:\s*([^\)]+?)\s*\)\s*Qtde\.:\s*([\d\.,]+)\s+UN:\s*([A-Za-z0-9]+)\s+Vl\.\s*Unit\.:\s*([\d\.,]+)\s+Vl\.\s*Total\s*([\d\.,]+)""",
            Pattern.CASE_INSENSITIVE
        )

        val matcher = itemPattern.matcher(plainText)
        var itemNum = 1
        while (matcher.find()) {
            val rawName = matcher.group(1).trim()
            var name = rawName.split("\n", "\r")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .lastOrNull() ?: rawName

            // Remove eventuais fragmentos de cabeçalho que vazem na mesma linha
            if (name.contains("CNPJ:", ignoreCase = true) || name.contains("DOCUMENTO AUXILIAR", ignoreCase = true)) {
                val parts = name.split(Regex("""\bSP\b|\bRJ\b|\bMG\b|CNPJ:[^\s]+""", RegexOption.IGNORE_CASE))
                name = parts.lastOrNull()?.trim() ?: name
            }

            val rawCode = matcher.group(2).trim()
            val code = rawCode.replace(Regex("[^0-9a-zA-Z]"), "")
                .removePrefix("Cdigo")
                .removePrefix("Codigo")
                .ifBlank { null }
            val qty = matcher.group(3).trim()
            val unit = matcher.group(4).trim().uppercase()
            val unitPrice = matcher.group(5).trim()
            val total = matcher.group(6).trim()
            items.add(
                ParsedItem(
                    itemNumber = itemNum++,
                    code = code,
                    name = name,
                    quantity = cleanDecimal(qty),
                    unit = unit,
                    unitPrice = cleanDecimal(unitPrice),
                    totalAmountMinor = parseCurrencyToMinor(total)
                )
            )
        }

        return items
    }

    private fun extractItemsFromFullTabs(doc: org.jsoup.nodes.Document): List<ParsedItem> {
        val items = mutableListOf<ParsedItem>()
        val prodContainer = doc.select("#Prod, #Conteudo_pnlNFe_tabProdServ, #Conteudo_pnlNFe_body").firstOrNull() ?: return items

        // Localiza as seções ou blocos de cada produto na aba de Produtos
        var itemBlocks = prodContainer.select(".prod-item")
        if (itemBlocks.isEmpty()) {
            itemBlocks = prodContainer.select("tr[id*='Item'], tr[id*='item'], table.tabela_prod tr, tr:has(span:contains(Código do Produto)), tr:has(span:contains(Código)), fieldset:has(legend:contains(DADOS DOS PRODUTOS))")
        }

        if (itemBlocks.isEmpty()) {
            // Tenta busca por seções de produto baseadas em tabelas com colunas de Descrição
            val rows = prodContainer.select("table tr:has(td)")
            var num = 1
            for (row in rows) {
                val tds = row.select("td")
                if (tds.size >= 5) {
                    val name = tds[1].text().trim()
                    val qty = cleanDecimal(tds[2].text().trim())
                    val unit = tds[3].text().trim().uppercase()
                    val total = parseCurrencyToMinor(tds[4].text().trim())
                    if (name.isNotBlank() && total != null && total > 0) {
                        items.add(
                            ParsedItem(
                                itemNumber = num++,
                                code = null,
                                name = name,
                                quantity = qty,
                                unit = unit,
                                unitPrice = cleanDecimal(tds.getOrNull(5)?.text() ?: "0"),
                                totalAmountMinor = total
                            )
                        )
                    }
                }
            }
            if (items.isNotEmpty()) return items
        }

        var itemIndex = 1
        for (block in itemBlocks) {
            val blockText = block.text()
            val nameMatch = Regex("""(?:Descrição|Produto)[:\s]+([^\n\r]+?)(?=\s*Qtd|\s*Código|$)""", RegexOption.IGNORE_CASE).find(blockText)
            val name = nameMatch?.groupValues?.get(1)?.trim() ?: block.select(".txtTit, .prod-nome").text().trim()

            if (name.isNotBlank()) {
                val code = Regex("""(?:Código do Produto|Código)[:\s]+([^\s]+)""").find(blockText)?.groupValues?.get(1)
                val ncm = Regex("""(?:Código NCM|NCM)[:\s]+(\d{8})""").find(blockText)?.groupValues?.get(1)
                val cest = Regex("""(?:Código CEST|CEST)[:\s]+(\d{7})""").find(blockText)?.groupValues?.get(1)
                val cfop = Regex("""(?:CFOP)[:\s]+(\d{4})""").find(blockText)?.groupValues?.get(1)
                val gtin = Regex("""(?:Código EAN Comercial|Código EAN|EAN Comercial|cEAN|GTIN Comercial|Código de Barras)[:\s]+([0-9]{8,14})""").find(blockText)?.groupValues?.get(1)
                val qty = Regex("""Quantidade Comercial[:\s]+([\d\.,]+)""").find(blockText)?.groupValues?.get(1) ?: "1"
                val unit = Regex("""Unidade Comercial[:\s]+([A-Za-z0-9]+)""").find(blockText)?.groupValues?.get(1) ?: "UN"
                val price = Regex("""Valor unitário de comercialização[:\s]+([\d\.,]+)""").find(blockText)?.groupValues?.get(1) ?: "0"
                val totalMatch = Regex("""Valor\(R\$\)[:\s]+([\d\.,]+)""").find(blockText)
                val totalMinor = parseCurrencyToMinor(totalMatch?.groupValues?.get(1))

                items.add(
                    ParsedItem(
                        itemNumber = itemIndex++,
                        code = code,
                        name = name,
                        quantity = cleanDecimal(qty),
                        unit = unit.uppercase(),
                        unitPrice = cleanDecimal(price),
                        totalAmountMinor = totalMinor,
                        gtin = gtin,
                        ncm = ncm,
                        cfop = cfop,
                        cest = cest
                    )
                )
            }
        }
        return items
    }

    private fun extractPayment(plainText: String, totalMinor: Long?): Pair<String?, Long?> {
        // Formato 1: Abas Oficiais da SEFAZ (Forma de pagamento: Cartão de Crédito Valor pago R$: 12,56)
        val p1 = Pattern.compile("""Forma de pagamento[:\s]+([A-Za-zÀ-ÖØ-öø-ÿ\s]+?)(?=\s*Valor\s*pago|\s*R\$|$)""", Pattern.CASE_INSENSITIVE)
        val m1 = p1.matcher(plainText)
        if (m1.find()) {
            val method = m1.group(1).trim()
            if (method.isNotBlank() && !method.startsWith("Valor", ignoreCase = true)) {
                val valMatcher = Pattern.compile("""Valor\s*pago\s*R\$?[:\s]*([\d\.,]+)""", Pattern.CASE_INSENSITIVE).matcher(plainText)
                val amount = if (valMatcher.find()) parseCurrencyToMinor(valMatcher.group(1)) else totalMinor
                return Pair(method, amount)
            }
        }

        // Formato 2: Cupom resumido (Forma de pagamento: Valor pago R$: Cartão de Crédito183,87)
        val pattern = Pattern.compile(
            """Forma de pagamento:\s*Valor pago R\$:\s*([A-Za-zÀ-ÖØ-öø-ÿ\s]+?)\s*([\d\.,]+)"""
        )
        val matcher = pattern.matcher(plainText)
        if (matcher.find()) {
            val method = matcher.group(1).trim()
            val amount = parseCurrencyToMinor(matcher.group(2))
            return Pair(method, amount)
        }
        return Pair("Não especificado", totalMinor)
    }

    private fun extractPattern(text: String, regex: String): String? {
        val matcher = Pattern.compile(regex).matcher(text)
        return if (matcher.find()) matcher.group(1).trim() else null
    }

    fun parseCurrencyToMinor(valueStr: String?): Long? {
        if (valueStr == null) return null
        val cleaned = valueStr.trim()
            .replace("R$", "")
            .replace(" ", "")
            .replace(".", "")
            .replace(",", ".")
        return try {
            val doubleVal = cleaned.toDouble()
            Math.round(doubleVal * 100.0)
        } catch (e: Exception) {
            null
        }
    }

    fun cleanDecimal(valueStr: String): String {
        return valueStr.trim()
            .replace(" ", "")
            .replace(",", ".")
    }
}
