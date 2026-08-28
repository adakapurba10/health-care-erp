package com.example.data.gst

import kotlinx.serialization.Serializable

/**
 * Period descriptor for Monthly GST Filing & Tax Computations
 */
data class GstTaxPeriod(
    val month: Int, // 1 to 12
    val year: Int,  // e.g., 2026
    val monthName: String, // e.g. "August"
    val returnPeriodCode: String, // MMYYYY e.g., "082026"
    val financialYear: String, // e.g. "2026-27"
    val startTimestamp: Long,
    val endTimestamp: Long
)

/**
 * Line item rate detail for GSTR-1 B2B invoices
 */
@Serializable
data class GstRateItemDetail(
    val num: Int = 1,
    val itm_det: GstTaxValueBreakdown
)

@Serializable
data class GstTaxValueBreakdown(
    val txval: Double = 0.0,
    val rt: Double = 5.0,
    val iamt: Double = 0.0,
    val camt: Double = 0.0,
    val samt: Double = 0.0,
    val csamt: Double = 0.0
)

/**
 * GSTR-1 B2B Invoice Structure (Compatible with GST Offline Tool & GST Portal)
 */
@Serializable
data class Gstr1B2BInvoiceEntry(
    val flag: String = "N",
    val updby: String = "R",
    val chksum: String = "",
    val inum: String,
    val idt: String, // dd-MM-yyyy
    val valAmount: Double,
    val pos: String = "19",
    val rchrg: String = "N",
    val etin: String = "",
    val inv_typ: String = "R",
    val itms: List<GstRateItemDetail>
)

@Serializable
data class Gstr1B2BGroup(
    val ctin: String,
    val cflag: String = "N",
    val receiverName: String = "",
    val inv: List<Gstr1B2BInvoiceEntry>
)

/**
 * GSTR-1 B2C Small (B2CS) Rate Summary
 */
@Serializable
data class Gstr1B2CSEntry(
    val sply_ty: String = "INTRA",
    val pos: String = "19",
    val typ: String = "OE",
    val rt: Double = 5.0,
    val txval: Double = 0.0,
    val iamt: Double = 0.0,
    val camt: Double = 0.0,
    val samt: Double = 0.0,
    val csamt: Double = 0.0
)

/**
 * GSTR-1 HSN Summary Item (Table 12)
 */
@Serializable
data class Gstr1HsnItem(
    val num: Int = 1,
    val hsn_sc: String = "3004",
    val desc: String = "Medicaments / Pharmaceutical Products",
    val uqc: String = "NOS",
    val qty: Int = 0,
    val valAmount: Double = 0.0,
    val txval: Double = 0.0,
    val rt: Double = 5.0,
    val iamt: Double = 0.0,
    val camt: Double = 0.0,
    val samt: Double = 0.0,
    val csamt: Double = 0.0
)

@Serializable
data class Gstr1HsnDataWrapper(
    val data: List<Gstr1HsnItem>
)

/**
 * GSTR-1 Document Issue Summary (Table 13)
 */
@Serializable
data class Gstr1DocDetailRange(
    val num: Int = 1,
    val from: String,
    val to: String,
    val totnum: Int,
    val canc: Int = 0,
    val net_issue: Int
)

@Serializable
data class Gstr1DocDetail(
    val doc_num: Int = 1,
    val doc_typ: String = "Invoices for outward supply",
    val docs: List<Gstr1DocDetailRange>
)

@Serializable
data class Gstr1DocIssueWrapper(
    val doc_det: List<Gstr1DocDetail>
)

/**
 * Root GSTR-1 JSON Schema (Directly accepted by GST Offline Tool & GST Portal)
 */
@Serializable
data class Gstr1PortalPayload(
    val gstin: String,
    val fp: String, // MMYYYY
    val gt: Double = 0.0,
    val cur_gt: Double = 0.0,
    val version: String = "GST3.2.3",
    val hash: String = "hash",
    val b2b: List<Gstr1B2BGroup> = emptyList(),
    val b2cs: List<Gstr1B2CSEntry> = emptyList(),
    val hsn: Gstr1HsnDataWrapper = Gstr1HsnDataWrapper(emptyList()),
    val doc_issue: Gstr1DocIssueWrapper = Gstr1DocIssueWrapper(emptyList())
)

/**
 * GSTR-3B Table 3.1 & Table 4 Summary
 */
data class Gstr3bSupplySummary(
    val taxableValue: Double = 0.0,
    val igst: Double = 0.0,
    val cgst: Double = 0.0,
    val sgst: Double = 0.0,
    val cess: Double = 0.0,
    val totalTax: Double = 0.0
)

data class Gstr3bItcSummary(
    val purchaseTaxable: Double = 0.0,
    val availableCgst: Double = 0.0,
    val availableSgst: Double = 0.0,
    val availableIgst: Double = 0.0,
    val reversedCgst: Double = 0.0,
    val reversedSgst: Double = 0.0,
    val reversedIgst: Double = 0.0,
    val netItcCgst: Double = 0.0,
    val netItcSgst: Double = 0.0,
    val netItcIgst: Double = 0.0,
    val totalNetItc: Double = 0.0
)

data class Gstr3bTaxPaymentSummary(
    val outwardCgst: Double = 0.0,
    val outwardSgst: Double = 0.0,
    val outwardIgst: Double = 0.0,
    val itcSetoffCgst: Double = 0.0,
    val itcSetoffSgst: Double = 0.0,
    val itcSetoffIgst: Double = 0.0,
    val netPayableCgst: Double = 0.0,
    val netPayableSgst: Double = 0.0,
    val netPayableIgst: Double = 0.0,
    val totalNetPayableTax: Double = 0.0
)

/**
 * Consolidated Monthly GST Audit & Tax Report Model
 */
data class MonthlyGstReport(
    val period: GstTaxPeriod,
    val companyName: String = "M/S HEALTH CARE",
    val gstin: String = "19CPZPA8994P1ZC",
    val stateCode: String = "19",
    val stateName: String = "West Bengal",
    
    // Summary Metrics
    val totalSalesCount: Int = 0,
    val totalSalesGross: Double = 0.0,
    val totalSalesTaxable: Double = 0.0,
    val totalSalesCgst: Double = 0.0,
    val totalSalesSgst: Double = 0.0,
    val totalSalesIgst: Double = 0.0,
    val totalSalesGst: Double = 0.0,
    val totalSalesGrandTotal: Double = 0.0,

    val totalPurchaseCount: Int = 0,
    val totalPurchaseTaxable: Double = 0.0,
    val totalPurchaseCgst: Double = 0.0,
    val totalPurchaseSgst: Double = 0.0,
    val totalPurchaseIgst: Double = 0.0,
    val totalPurchaseGst: Double = 0.0,
    val totalPurchaseGrandTotal: Double = 0.0,

    val totalReturnCount: Int = 0,
    val totalReturnTaxable: Double = 0.0,
    val totalReturnCgst: Double = 0.0,
    val totalReturnSgst: Double = 0.0,
    val totalReturnGrandCredit: Double = 0.0,

    // GSTR-1 Specifics
    val gstr1Payload: Gstr1PortalPayload,
    val b2bCount: Int = 0,
    val b2bTaxable: Double = 0.0,
    val b2bTax: Double = 0.0,
    val b2csTaxable: Double = 0.0,
    val b2csTax: Double = 0.0,
    val rateWiseTaxSummary: Map<Double, Gstr1B2CSEntry> = emptyMap(),
    
    // GSTR-3B Specifics
    val outwardSupplies: Gstr3bSupplySummary,
    val itcSummary: Gstr3bItcSummary,
    val taxPayment: Gstr3bTaxPaymentSummary,

    // Source Entities
    val salesInvoices: List<com.example.data.db.Invoice> = emptyList(),
    val purchaseInvoices: List<com.example.data.db.PurchaseInvoice> = emptyList(),
    val purchaseReturns: List<com.example.data.db.PurchaseReturn> = emptyList(),
    val rawJsonString: String = "",
    val generatedAt: Long = System.currentTimeMillis(),
    val dataSource: String = "Firestore Cloud & Local Room DB"
)
