package com.mercados.app.data.importer

data class ParsedNfce(
    val accessKey: String,
    val series: String?,
    val number: String?,
    val issuedAt: String?,
    val authorizedAt: String?,
    val protocol: String?,
    val emissionType: String?,
    val environment: String?,
    val xmlVersion: String?,

    // Emitente
    val issuerName: String,
    val issuerTaxId: String,
    val issuerAddress: String?,

    // Consumidor
    val consumerTaxId: String?,
    val consumerName: String?,

    // Itens
    val items: List<ParsedItem>,

    // Totais e pagamentos
    val totalQuantityItems: Int?,
    val totalAmountMinor: Long?,
    val totalTaxesMinor: Long?,
    val federalTaxesMinor: Long?,
    val stateTaxesMinor: Long?,

    val paymentMethod: String?,
    val paymentAmountMinor: Long?,
    val additionalInfo: String? = null,
    val rawContent: String
)

data class ParsedTax(
    val taxType: String,
    val taxSituationCode: String? = null,
    val baseAmountMinor: Long? = null,
    val rate: String? = null,
    val amountMinor: Long? = null
)

data class ParsedItem(
    val itemNumber: Int,
    val code: String?,
    val name: String,
    val quantity: String,
    val unit: String?,
    val unitPrice: String?,
    val totalAmountMinor: Long?,
    val gtin: String? = null,
    val ncm: String? = null,
    val cfop: String? = null,
    val cest: String? = null,
    val taxes: List<ParsedTax> = emptyList()
)
