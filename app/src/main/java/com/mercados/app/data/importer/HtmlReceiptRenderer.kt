package com.mercados.app.data.importer

import com.mercados.app.domain.normalization.PriceNormalizer

object HtmlReceiptRenderer {

    /**
     * Reconstrói o HTML canônico padronizado da NFC-e a partir dos dados estruturados de ParsedNfce.
     * Esse HTML segue rigorosamente os seletores e a semântica da SEFAZ SP.
     */
    fun renderCanonicalHtml(parsed: ParsedNfce): String {
        val totalFormatted = parsed.totalAmountMinor?.let { formatCentsToBr(it) } ?: "0,00"
        val taxesFormatted = parsed.totalTaxesMinor?.let { formatCentsToBr(it) } ?: "0,00"
        val fedTaxesFormatted = parsed.federalTaxesMinor?.let { formatCentsToBr(it) } ?: "0,00"
        val stateTaxesFormatted = parsed.stateTaxesMinor?.let { formatCentsToBr(it) } ?: "0,00"

        val sb = StringBuilder()
        sb.append("<!DOCTYPE html>\n<html lang=\"pt-br\">\n<head><meta charset=\"utf-8\" /><title>Consulta Resumida NFC-e</title></head>\n<body>\n")
        sb.append("<div id=\"conteudo\">\n")

        // 1. Cabeçalho Emitente
        sb.append("  <div class=\"txtCenter\">\n")
        sb.append("    <p>DOCUMENTO AUXILIAR DA NOTA FISCAL DE CONSUMIDOR ELETRÔNICA</p>\n")
        sb.append("    <div class=\"txtTopo\">${escapeHtml(parsed.issuerName)}</div>\n")
        sb.append("    <div class=\"text\">CNPJ: ${escapeHtml(parsed.issuerTaxId)}</div>\n")
        if (!parsed.issuerAddress.isNullOrBlank()) {
            sb.append("    <div class=\"text\">${escapeHtml(parsed.issuerAddress)}</div>\n")
        }
        sb.append("  </div>\n")

        // 2. Tabela de Itens (#tabResult)
        sb.append("  <table id=\"tabResult\" class=\"filterable\">\n")
        for (item in parsed.items) {
            val itemTotalStr = item.totalAmountMinor?.let { formatCentsToBr(it) } ?: "0,00"
            val unitPriceStr = item.unitPrice?.replace(".", ",") ?: "0,00"
            val qtyStr = item.quantity.replace(".", ",")

            sb.append("    <tr id=\"Item + ${item.itemNumber}\">\n")
            sb.append("      <td>\n")
            sb.append("        <span class=\"txtTit\">${escapeHtml(item.name)}</span>\n")
            if (!item.code.isNullOrBlank()) {
                sb.append("        <span class=\"RCod\">(Código: ${escapeHtml(item.code)})</span>\n")
            }
            sb.append("        <span class=\"Rqtd\"><strong>Qtde.:</strong>$qtyStr</span>\n")
            sb.append("        <span class=\"RUN\"><strong>UN: </strong>${escapeHtml(item.unit ?: "UN")}</span>\n")
            sb.append("        <span class=\"RvlUnit\"><strong>Vl. Unit.:</strong> $unitPriceStr</span>\n")
            sb.append("      </td>\n")
            sb.append("      <td class=\"txtTit noWrap\">Vl. Total<br><span class=\"valor\">$itemTotalStr</span></td>\n")
            sb.append("    </tr>\n")
        }
        sb.append("  </table>\n")

        // 3. Totais e Pagamento (#totalNota)
        sb.append("  <div id=\"totalNota\">\n")
        sb.append("    <div id=\"linhaTotal\"><label>Qtd. total de itens:</label><span class=\"totalNumb\">${parsed.totalQuantityItems ?: parsed.items.size}</span></div>\n")
        sb.append("    <div id=\"linhaTotal\"><label>Valor a pagar R$:</label><span class=\"totalNumb\">$totalFormatted</span></div>\n")
        if (parsed.totalTaxesMinor != null && parsed.totalTaxesMinor > 0) {
            sb.append("    <div id=\"linhaTotal\"><label>Informação dos Tributos Totais Incidentes (Lei Federal 12.741/2012) R$</label><span class=\"totalNumb\">$taxesFormatted</span></div>\n")
            sb.append("    <div id=\"linhaTotal\">Federais R$ $fedTaxesFormatted Estaduais R$ $stateTaxesFormatted</div>\n")
        }
        if (!parsed.paymentMethod.isNullOrBlank()) {
            val payAmount = parsed.paymentAmountMinor?.let { formatCentsToBr(it) } ?: totalFormatted
            sb.append("    <div id=\"linhaForma\"><label>Forma de pagamento:</label><span>Valor pago R$:</span></div>\n")
            sb.append("    <div id=\"linhaTotal\"><label>${escapeHtml(parsed.paymentMethod)}</label><span class=\"totalNumb\">$payAmount</span></div>\n")
            sb.append("    <div id=\"linhaTotal\"><label>Troco</label><span class=\"totalNumb\">NaN</span></div>\n")
        }
        sb.append("  </div>\n")

        // 4. Informações gerais da Nota (#infos)
        sb.append("  <div id=\"infos\">\n")
        sb.append("    <h4>Informações gerais da Nota</h4>\n")
        sb.append("    <p>${escapeHtml(parsed.emissionType ?: "EMISSÃO NORMAL")}</p>\n")
        sb.append("    <p>Número: ${escapeHtml(parsed.number ?: "")} Série: ${escapeHtml(parsed.series ?: "1")} Emissão: ${escapeHtml(parsed.issuedAt ?: "")} - Via Consumidor</p>\n")
        val authSuffix = if (!parsed.authorizedAt.isNullOrBlank()) " ${parsed.authorizedAt}" else ""
        sb.append("    <p>Protocolo de Autorização: ${escapeHtml(parsed.protocol ?: "")}$authSuffix</p>\n")
        sb.append("    <p>Ambiente de ${escapeHtml(parsed.environment ?: "Produção")} - Versão XML: ${escapeHtml(parsed.xmlVersion ?: "4.00")}</p>\n")

        // Chave de acesso formatada em grupos de 4 dígitos
        val formattedKey = formatKeyToGroups(parsed.accessKey)
        sb.append("    <h4>Chave de acesso</h4>\n")
        sb.append("    <p>Chave de acesso: <span class=\"chave\">$formattedKey</span></p>\n")

        // Consumidor
        if (!parsed.consumerTaxId.isNullOrBlank() || !parsed.consumerName.isNullOrBlank()) {
            sb.append("    <h4>Consumidor</h4>\n")
            sb.append("    <ul>\n")
            if (!parsed.consumerTaxId.isNullOrBlank()) sb.append("      <li><strong>CPF: </strong>${escapeHtml(parsed.consumerTaxId)}</li>\n")
            if (!parsed.consumerName.isNullOrBlank()) sb.append("      <li><strong>Nome: </strong>${escapeHtml(parsed.consumerName)}</li>\n")
            sb.append("    </ul>\n")
        }

        // Informações adicionais
        if (!parsed.additionalInfo.isNullOrBlank()) {
            sb.append("    <h4>Informações de interesse do fisco</h4>\n")
            sb.append("    <ul>\n      <li>${escapeHtml(parsed.additionalInfo)}</li>\n    </ul>\n")
        }
        sb.append("  </div>\n")
        sb.append("</div>\n</body>\n</html>")

        return sb.toString()
    }

    private fun escapeHtml(text: String): String {
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private fun formatCentsToBr(cents: Long): String {
        val reais = cents / 100
        val centavos = Math.abs(cents % 100)
        return String.format(java.util.Locale("pt", "BR"), "%d,%02d", reais, centavos)
    }

    private fun formatKeyToGroups(key: String): String {
        val clean = key.replace(Regex("[^0-9]"), "")
        return clean.chunked(4).joinToString(" ")
    }
}
