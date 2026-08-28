package com.example.data.model

import com.example.data.db.Invoice
import com.example.data.db.LedgerTransaction
import com.example.data.db.PurchaseInvoice
import com.example.data.db.PurchaseReturn
import com.example.data.db.Retailer
import com.example.data.db.Supplier
import kotlinx.serialization.Serializable

enum class PartyCategory {
    RETAILER, // Chemist / Pharmacy Customer (Receivables / Dues to Collect)
    SUPPLIER  // Distributor / Stockist Vendor (Payables / Dues to Pay)
}

@Serializable
data class LedgerEntryItem(
    val id: String,
    val date: Long,
    val referenceNo: String,
    val description: String,
    val type: String, // "CREDIT_SALE", "CASH_SALE", "CREDIT_PURCHASE", "CASH_PURCHASE", "PAYMENT_RECEIVED", "PAYMENT_MADE", "PURCHASE_RETURN"
    val paymentMode: String, // "CASH", "CREDIT", "UPI", "NEFT/RTGS", "CHEQUE"
    val debitAmount: Double = 0.0,  // Increase in party due (e.g. Credit Sale or Payment to Supplier)
    val creditAmount: Double = 0.0, // Decrease in party due (e.g. Payment from Retailer or Credit Purchase)
    val runningBalance: Double = 0.0,
    val status: String = "Completed"
)

@Serializable
data class AgingBreakdown(
    val current0to15Days: Double = 0.0,
    val days16to30: Double = 0.0,
    val days31to60: Double = 0.0,
    val overdueAbove60Days: Double = 0.0
)

@Serializable
data class AiPartyAuditResult(
    val partyName: String,
    val partyType: String,
    val healthGrade: String, // "A+ (Excellent)", "A (Reliable)", "B (Moderate Delay)", "C (High Credit Risk)"
    val creditRiskScore: Int, // 0 - 100 (100 = safest)
    val cashRatioPercent: Double,
    val averagePaymentTurnaroundDays: Int,
    val executiveSummary: String,
    val englishStatementNotice: String,
    val bengaliStatementNotice: String,
    val recommendedAction: String
)

@Serializable
data class PartyAccountProfile(
    val partyId: Int,
    val name: String,
    val category: PartyCategory,
    val phone: String,
    val gstin: String,
    val address: String = "",
    val upiVpa: String = "7435557693@indianbk",
    val bankAccount: String = "",
    val bankIfsc: String = "",
    
    // Financial Account Structure
    val totalCreditAmount: Double = 0.0,
    val totalCashAmount: Double = 0.0,
    val totalPaymentsAmount: Double = 0.0,
    val totalReturnsAmount: Double = 0.0,
    val currentDueBalance: Double = 0.0,
    val creditLimit: Double = 100000.0,
    val creditDays: Int = 30,
    val creditUtilizationPercent: Double = 0.0,
    
    // Aging & Breakdown
    val aging: AgingBreakdown = AgingBreakdown(),
    val ledgerEntries: List<LedgerEntryItem> = emptyList(),
    
    // AI Audit
    val aiAudit: AiPartyAuditResult? = null
)
