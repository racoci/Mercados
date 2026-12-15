package com.mercados.app.data.importer

data class FullTabbedNfceData(
    val accessKey: String,
    val general: NfeGeneralInfo,
    val issuer: NfeIssuerInfo,
    val recipient: NfeRecipientInfo,
    val products: List<NfeProductFullInfo>,
    val totals: NfeTotalsInfo,
    val transport: NfeTransportInfo = NfeTransportInfo(),
    val payments: List<NfePaymentInfo>,
    val additional: NfeAdditionalInfo,
    val avulsa: NfeAvulsaInfo = NfeAvulsaInfo()
)

data class NfeGeneralInfo(
    val model: String = "65 (NFC-e)",
    val series: String = "1",
    val number: String = "",
    val issuedAt: String = "",
    val authorizedAt: String = "",
    val protocol: String = "",
    val emissionType: String = "1 - Normal",
    val purpose: String = "1 - Normal",
    val operationNature: String = "VENDA DE MERCADORIAS",
    val operationType: String = "1 - Saída",
    val digestValue: String = "",
    val environment: String = "Produção",
    val xmlVersion: String = "4.00",
    val municipalityCode: String = ""
)

data class NfeIssuerInfo(
    val legalName: String = "",
    val tradeName: String = "",
    val taxId: String = "",
    val stateRegistration: String = "",
    val state: String = "SP",
    val fullAddress: String = "",
    val municipality: String = ""
)

data class NfeRecipientInfo(
    val taxId: String = "Consumidor não identificado",
    val name: String = "Consumidor Final",
    val consumerType: String = "1 - Consumidor final",
    val operationDestination: String = "1 - Operação Interna",
    val buyerPresence: String = "1 - Operação presencial"
)

data class NfeProductFullInfo(
    val itemNumber: Int,
    val name: String,
    val code: String? = null,
    val ncm: String? = null,
    val cest: String? = null,
    val cfop: String? = null,
    val eanCommercial: String? = null,
    val eanTaxable: String? = null,
    val quantity: String = "1",
    val commercialUnit: String = "UN",
    val unitPrice: String = "0,00",
    val taxableQuantity: String = "1",
    val taxableUnit: String = "UN",
    val taxableUnitPrice: String = "0,00",
    val grossAmount: String = "0,00",
    val discountAmount: String = "0,00",
    val freightAmount: String = "0,00",
    val insuranceAmount: String = "0,00",
    val otherExpensesAmount: String = "0,00",
    val totalAmount: String = "0,00",
    val isIncludedInTotal: Boolean = true,
    val itemNotes: String? = null,
    val sourceOfEan: String? = null,
    val taxes: NfeProductTaxDetails = NfeProductTaxDetails()
)

data class NfeProductTaxDetails(
    val icmsCst: String? = null,
    val icmsOrigin: String? = "0 - Nacional",
    val icmsModBc: String? = null,
    val icmsBc: String? = null,
    val icmsRate: String? = null,
    val icmsAmount: String? = null,
    val icmsStBc: String? = null,
    val icmsStRate: String? = null,
    val icmsStAmount: String? = null,
    val icmsStRetBc: String? = null,
    val icmsStRetAmount: String? = null,
    val pisCst: String? = null,
    val pisBc: String? = null,
    val pisRate: String? = null,
    val pisAmount: String? = null,
    val cofinsCst: String? = null,
    val cofinsBc: String? = null,
    val cofinsRate: String? = null,
    val cofinsAmount: String? = null,
    val ibsStateRate: String? = null,
    val ibsStateAmount: String? = null,
    val ibsCityRate: String? = null,
    val ibsCityAmount: String? = null,
    val cbsRate: String? = null,
    val cbsAmount: String? = null,
    val approxTaxesAmount: String? = null
)

data class NfeTotalsInfo(
    val productsTotal: String = "0,00",
    val discountTotal: String = "0,00",
    val invoiceTotal: String = "0,00",
    val approxTaxesTotal: String = "0,00",
    val federalTaxes: String = "0,00",
    val stateTaxes: String = "0,00",
    val municipalTaxes: String = "0,00"
)

data class NfePaymentInfo(
    val method: String = "Cartão de Crédito",
    val amount: String = "0,00",
    val change: String? = null
)

data class NfeAdditionalInfo(
    val contributorNotes: String? = null,
    val fiscalNotes: String? = null,
    val qrCodeUrl: String? = null
)

data class NfeTransportInfo(
    val freightModality: String = "9 - Sem Ocorrência de Transporte",
    val carrierName: String? = null,
    val carrierTaxId: String? = null,
    val carrierIe: String? = null,
    val vehiclePlate: String? = null,
    val vehicleUf: String? = null,
    val packagesQuantity: String? = null,
    val netWeight: String? = null,
    val grossWeight: String? = null
)

data class NfeAvulsaInfo(
    val cnpjIssuer: String? = null,
    val issuingAgency: String? = null,
    val agentRegistration: String? = null,
    val issuedDate: String? = null,
    val totalDeduction: String? = null,
    val observations: String? = "Nota emitida por aplicativo próprio do contribuinte (emissão não avulsa)."
)
