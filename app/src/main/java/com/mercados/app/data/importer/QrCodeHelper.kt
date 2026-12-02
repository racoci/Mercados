package com.mercados.app.data.importer

object QrCodeHelper {

    /**
     * Extrai a chave de acesso de 44 dígitos a partir de uma URL ou texto de QR Code de NFC-e.
     */
    fun extractAccessKey(rawQr: String): String? {
        val trimmed = rawQr.trim()
        // 1. Chave pura de 44 dígitos
        val digitsOnly = trimmed.replace(Regex("[^0-9]"), "")
        if (digitsOnly.length == 44) {
            return digitsOnly
        }

        // 2. Parâmetro p= na URL (ex: p=35261248124369000132650010000750811937839314|2|1|1|...)
        val pParamRegex = Regex("""[?&]p=([0-9]{44})""")
        val matchP = pParamRegex.find(trimmed)
        if (matchP != null) {
            return matchP.groupValues[1]
        }

        // 3. Qualquer bloco de 44 dígitos contínuos na URL
        val any44Regex = Regex("""\b([0-9]{44})\b""")
        val match44 = any44Regex.find(trimmed)
        if (match44 != null) {
            return match44.groupValues[1]
        }

        return null
    }

    /**
     * Normaliza a URL de consulta a partir do conteúdo lido do QR Code.
     * Se for apenas a chave, gera a URL oficial de consulta de SP.
     */
    fun normalizeUrl(rawQr: String): String {
        val trimmed = rawQr.trim()
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return trimmed
        }
        val key = extractAccessKey(trimmed)
        return if (key != null) {
            "https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=$key|2|1"
        } else {
            trimmed
        }
    }
}
