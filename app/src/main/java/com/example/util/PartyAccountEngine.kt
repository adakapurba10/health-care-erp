package com.example.util

import com.example.BuildConfig
import com.example.data.api.Content
import com.example.data.api.GenerateContentRequest
import com.example.data.api.Part
import com.example.data.api.RetrofitClient
import com.example.data.db.Invoice
import com.example.data.db.LedgerTransaction
import com.example.data.db.PurchaseInvoice
import com.example.data.db.PurchaseReturn
import com.example.data.db.Retailer
import com.example.data.db.Supplier
import com.example.data.model.AgingBreakdown
import com.example.data.model.AiPartyAuditResult
import com.example.data.model.LedgerEntryItem
import com.example.data.model.PartyAccountProfile
import com.example.data.model.PartyCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PartyAccountEngine {

    private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)

    /**
     * Builds full credit & cash account structure for a Retail Chemist.
     */
    fun buildRetailerAccountProfile(
        retailer: Retailer,
        invoices: List<Invoice>,
        transactions: List<LedgerTransaction>
    ): PartyAccountProfile {
        val retailerInvoices = invoices.filter { it.retailerId == retailer.id || it.retailerName.equals(retailer.name, ignoreCase = true) }
        val retailerTxns = transactions.filter { it.referenceId == retailer.id && (it.type == "Payment In" || it.type == "Sale") }

        var totalCredit = 0.0
        var totalCash = 0.0
        var totalPayments = 0.0
        val now = System.currentTimeMillis()
        val dayMs = 24 * 60 * 60 * 1000L

        var aging0to15 = 0.0
        var aging16to30 = 0.0
        var aging31to60 = 0.0
        var agingAbove60 = 0.0

        val ledgerItems = mutableListOf<LedgerEntryItem>()

        // Process invoices
        retailerInvoices.sortedBy { it.date }.forEach { inv ->
            val isCredit = inv.paymentMode.equals("CREDIT", ignoreCase = true) || inv.status.equals("Due", ignoreCase = true)
            if (isCredit) {
                totalCredit += inv.totalAmount
                val ageDays = ((now - inv.date) / dayMs).toInt()
                when {
                    ageDays <= 15 -> aging0to15 += inv.totalAmount
                    ageDays <= 30 -> aging16to30 += inv.totalAmount
                    ageDays <= 60 -> aging31to60 += inv.totalAmount
                    else -> agingAbove60 += inv.totalAmount
                }
            } else {
                totalCash += inv.totalAmount
            }

            ledgerItems.add(
                LedgerEntryItem(
                    id = "INV-${inv.id}",
                    date = inv.date,
                    referenceNo = if (inv.invoiceNo.isNotBlank()) inv.invoiceNo else "INV-${inv.id}",
                    description = "GST Sale Invoice (${if (isCredit) "Credit Bill" else "Cash Bill"})",
                    type = if (isCredit) "CREDIT_SALE" else "CASH_SALE",
                    paymentMode = inv.paymentMode,
                    debitAmount = inv.totalAmount,
                    creditAmount = if (!isCredit) inv.totalAmount else 0.0,
                    status = inv.status
                )
            )
        }

        // Process payments
        retailerTxns.filter { it.type == "Payment In" }.forEach { txn ->
            totalPayments += txn.amount
            ledgerItems.add(
                LedgerEntryItem(
                    id = "TXN-${txn.id}",
                    date = txn.date,
                    referenceNo = "RCT-${txn.id}",
                    description = "Payment Received (খাতা জমা)",
                    type = "PAYMENT_RECEIVED",
                    paymentMode = "UPI/CASH",
                    debitAmount = 0.0,
                    creditAmount = txn.amount,
                    status = "Settled"
                )
            )
        }

        // Calculate running balances
        var runningBal = 0.0
        val sortedLedger = ledgerItems.sortedBy { it.date }.map { item ->
            runningBal += (item.debitAmount - item.creditAmount)
            item.copy(runningBalance = runningBal)
        }

        val effectiveDue = if (retailer.outstanding > 0) retailer.outstanding else maxOf(0.0, runningBal)
        val creditLimit = 100000.0
        val creditUtil = if (creditLimit > 0) ((effectiveDue / creditLimit) * 100.0).coerceAtMost(100.0) else 0.0

        return PartyAccountProfile(
            partyId = retailer.id,
            name = retailer.name,
            category = PartyCategory.RETAILER,
            phone = retailer.phone,
            gstin = retailer.gstin,
            upiVpa = QrCodeGenerator.DEFAULT_UPI_VPA,
            totalCreditAmount = totalCredit,
            totalCashAmount = totalCash,
            totalPaymentsAmount = totalPayments,
            totalReturnsAmount = 0.0,
            currentDueBalance = effectiveDue,
            creditLimit = creditLimit,
            creditDays = 30,
            creditUtilizationPercent = creditUtil,
            aging = AgingBreakdown(
                current0to15Days = aging0to15,
                days16to30 = aging16to30,
                days31to60 = aging31to60,
                overdueAbove60Days = agingAbove60
            ),
            ledgerEntries = sortedLedger.reversed() // Most recent first for display
        )
    }

    /**
     * Builds full credit & cash account structure for a Supplier / Stockist.
     */
    fun buildSupplierAccountProfile(
        supplier: Supplier,
        purchaseInvoices: List<PurchaseInvoice>,
        purchaseReturns: List<PurchaseReturn>,
        transactions: List<LedgerTransaction>
    ): PartyAccountProfile {
        val supPurchases = purchaseInvoices.filter { it.supplierId == supplier.id || it.supplierName.equals(supplier.name, ignoreCase = true) }
        val supReturns = purchaseReturns.filter { it.supplierId == supplier.id || it.supplierName.equals(supplier.name, ignoreCase = true) }
        val supTxns = transactions.filter { it.referenceId == supplier.id && (it.type == "Payment Out" || it.type == "Purchase") }

        var totalCredit = 0.0
        var totalCash = 0.0
        var totalPayments = 0.0
        var totalReturns = 0.0
        val now = System.currentTimeMillis()
        val dayMs = 24 * 60 * 60 * 1000L

        var aging0to15 = 0.0
        var aging16to30 = 0.0
        var aging31to60 = 0.0
        var agingAbove60 = 0.0

        val ledgerItems = mutableListOf<LedgerEntryItem>()

        supPurchases.forEach { p ->
            totalCredit += p.totalAmount
            val ageDays = ((now - p.date) / dayMs).toInt()
            when {
                ageDays <= 15 -> aging0to15 += p.totalAmount
                ageDays <= 30 -> aging16to30 += p.totalAmount
                ageDays <= 60 -> aging31to60 += p.totalAmount
                else -> agingAbove60 += p.totalAmount
            }

            ledgerItems.add(
                LedgerEntryItem(
                    id = "PINV-${p.id}",
                    date = p.date,
                    referenceNo = p.purchaseBillNo,
                    description = "Stock Inward Purchase Bill",
                    type = "CREDIT_PURCHASE",
                    paymentMode = "CREDIT",
                    debitAmount = 0.0,
                    creditAmount = p.totalAmount, // Increases supplier payable
                    status = p.status
                )
            )
        }

        supReturns.forEach { ret ->
            totalReturns += ret.grandTotalCredit
            ledgerItems.add(
                LedgerEntryItem(
                    id = "PRET-${ret.id}",
                    date = ret.date,
                    referenceNo = ret.creditNoteNo,
                    description = "Purchase Return / Debit Note (${ret.reason})",
                    type = "PURCHASE_RETURN",
                    paymentMode = "CREDIT_NOTE",
                    debitAmount = ret.grandTotalCredit, // Reduces supplier payable
                    creditAmount = 0.0,
                    status = ret.status
                )
            )
        }

        supTxns.filter { it.type == "Payment Out" }.forEach { txn ->
            totalPayments += txn.amount
            ledgerItems.add(
                LedgerEntryItem(
                    id = "STXN-${txn.id}",
                    date = txn.date,
                    referenceNo = "DISB-${txn.id}",
                    description = "Supplier Payment Disbursed",
                    type = "PAYMENT_MADE",
                    paymentMode = "NEFT/UPI",
                    debitAmount = txn.amount,
                    creditAmount = 0.0,
                    status = "Settled"
                )
            )
        }

        // Calculate running balances
        var runningBal = 0.0
        val sortedLedger = ledgerItems.sortedBy { it.date }.map { item ->
            runningBal += (item.creditAmount - item.debitAmount) // For supplier, credit increases our debt
            item.copy(runningBalance = runningBal)
        }

        val effectiveDue = if (supplier.outstanding > 0) supplier.outstanding else maxOf(0.0, runningBal)
        val creditLimit = if (supplier.creditLimit > 0) supplier.creditLimit else 150000.0
        val creditUtil = if (creditLimit > 0) ((effectiveDue / creditLimit) * 100.0).coerceAtMost(100.0) else 0.0

        return PartyAccountProfile(
            partyId = supplier.id,
            name = supplier.name,
            category = PartyCategory.SUPPLIER,
            phone = supplier.phone,
            gstin = supplier.gstin,
            address = supplier.address,
            upiVpa = if (supplier.upiId.isNotBlank()) supplier.upiId else QrCodeGenerator.DEFAULT_UPI_VPA,
            bankAccount = supplier.bankAccountNo,
            bankIfsc = supplier.bankIfsc,
            totalCreditAmount = totalCredit,
            totalCashAmount = totalCash,
            totalPaymentsAmount = totalPayments,
            totalReturnsAmount = totalReturns,
            currentDueBalance = effectiveDue,
            creditLimit = creditLimit,
            creditDays = supplier.creditDays,
            creditUtilizationPercent = creditUtil,
            aging = AgingBreakdown(
                current0to15Days = aging0to15,
                days16to30 = aging16to30,
                days31to60 = aging31to60,
                overdueAbove60Days = agingAbove60
            ),
            ledgerEntries = sortedLedger.reversed()
        )
    }

    /**
     * Executes AI Automatic Audit & Statement Generation via Gemini (with instant deterministic fallback).
     */
    suspend fun generateAiPartyAudit(
        profile: PartyAccountProfile,
        apiKey: String = BuildConfig.GEMINI_API_KEY
    ): AiPartyAuditResult = withContext(Dispatchers.IO) {
        val totalVolume = profile.totalCreditAmount + profile.totalCashAmount
        val cashRatio = if (totalVolume > 0) (profile.totalCashAmount / totalVolume) * 100.0 else 25.0
        val overdueAmount = profile.aging.days31to60 + profile.aging.overdueAbove60Days
        val isOverdueHigh = overdueAmount > (profile.currentDueBalance * 0.4)

        val defaultGrade = when {
            profile.currentDueBalance == 0.0 -> "A+ (Excellent)"
            !isOverdueHigh && profile.creditUtilizationPercent < 60.0 -> "A (Reliable)"
            profile.creditUtilizationPercent < 85.0 -> "B (Moderate Delay)"
            else -> "C (High Credit Risk)"
        }

        val defaultScore = when (defaultGrade) {
            "A+ (Excellent)" -> 96
            "A (Reliable)" -> 85
            "B (Moderate Delay)" -> 68
            else -> 45
        }

        val defaultEnglishNotice = """
            Dear ${profile.name},
            Greetings from M/S HEALTH CARE.
            As per our ledger account as of ${dateFormat.format(Date())}:
            • Total Outstanding Due: ₹${String.format(Locale.US, "%.2f", profile.currentDueBalance)}
            • Current Billing: ₹${String.format(Locale.US, "%.2f", profile.aging.current0to15Days)}
            • Overdue Balance: ₹${String.format(Locale.US, "%.2f", overdueAmount)}
            
            Please settle via Indian Bank UPI: ${QrCodeGenerator.DEFAULT_UPI_VPA} (Payee: ${QrCodeGenerator.DEFAULT_PAYEE_NAME}).
            Prompt payments enjoy 2% early cash discount benefits.
            Thank you for your valued business.
        """.trimIndent()

        val defaultBengaliNotice = """
            শ্রদ্ধেয় ${profile.name},
            মেসার্স হেলথ কেয়ার (HEALTH CARE) এর পক্ষ থেকে সাদর নমস্কার।
            ${dateFormat.format(Date())} তারিখ পর্যন্ত আপনার খাতার হিসাব বিবরণী:
            • মোট বাকি বা বকেয়া পরিমাণ: ₹${String.format(Locale.US, "%.2f", profile.currentDueBalance)}
            • চলতি বিলের পরিমাণ: ₹${String.format(Locale.US, "%.2f", profile.aging.current0to15Days)}
            • মেয়াদোত্তীর্ণ (Overdue) বকেয়া: ₹${String.format(Locale.US, "%.2f", overdueAmount)}
            
            অনুগ্রহ করে ইন্ডিয়ান ব্যাংক ইউপিআই (UPI ID: ${QrCodeGenerator.DEFAULT_UPI_VPA}) এর মাধ্যমে বকেয়া পরিশোধ করুন।
            সময়মতো পরিশোধে আকর্ষণীয় ২% ক্যাশ ডিসকাউন্ট সুবিধা উপলব্ধ। ধন্যবাদ!
        """.trimIndent()

        val defaultAction = when {
            profile.currentDueBalance > 50000.0 && isOverdueHigh -> "Issue immediate WhatsApp overdue reminder with Indian Bank UPI link and restrict fresh credit bills."
            profile.currentDueBalance > 0.0 -> "Send polite automated settlement statement via WhatsApp with dynamic Indian Bank QR code."
            else -> "Account fully settled. Eligible for enhanced credit limits and preferential wholesale rate discounts."
        }

        if (apiKey.isBlank()) {
            return@withContext AiPartyAuditResult(
                partyName = profile.name,
                partyType = profile.category.name,
                healthGrade = defaultGrade,
                creditRiskScore = defaultScore,
                cashRatioPercent = cashRatio,
                averagePaymentTurnaroundDays = if (isOverdueHigh) 42 else 21,
                executiveSummary = "Party has ₹${String.format(Locale.US, "%.2f", profile.currentDueBalance)} active balance with ${String.format(Locale.US, "%.1f", profile.creditUtilizationPercent)}% credit limit utilization.",
                englishStatementNotice = defaultEnglishNotice,
                bengaliStatementNotice = defaultBengaliNotice,
                recommendedAction = defaultAction
            )
        }

        try {
            val prompt = """
                You are an expert pharmaceutical ERP accountant and credit auditor for M/S HEALTH CARE (West Bengal, India).
                Analyze the following party account structure:
                Party Name: ${profile.name}
                Party Type: ${profile.category.name}
                Current Due Balance: INR ${profile.currentDueBalance}
                Total Credit Sales/Purchases: INR ${profile.totalCreditAmount}
                Total Cash Sales/Purchases: INR ${profile.totalCashAmount}
                Credit Limit: INR ${profile.creditLimit}
                Credit Utilization: ${profile.creditUtilizationPercent}%
                Aging 0-15 Days: INR ${profile.aging.current0to15Days}
                Aging 16-30 Days: INR ${profile.aging.days16to30}
                Aging Overdue >30 Days: INR ${profile.aging.days31to60 + profile.aging.overdueAbove60Days}
                
                Provide a JSON response with:
                1. "healthGrade": A+, A, B, or C
                2. "creditRiskScore": 0-100 integer
                3. "averagePaymentTurnaroundDays": average days integer
                4. "executiveSummary": 1-2 sentence account overview
                5. "englishStatementNotice": professional formal WhatsApp due settlement notice mentioning Indian Bank UPI: ${QrCodeGenerator.DEFAULT_UPI_VPA} and HEALTH CARE
                6. "bengaliStatementNotice": professional polite Bengali (বাংলা) WhatsApp due settlement notice mentioning Indian Bank UPI: ${QrCodeGenerator.DEFAULT_UPI_VPA}
                7. "recommendedAction": actionable business advice
                
                Return JSON only.
            """.trimIndent()

            val request = GenerateContentRequest(
                contents = listOf(Content(parts = listOf(Part(text = prompt))))
            )
            val response = RetrofitClient.service.generateContent(apiKey = apiKey, request = request)
            val responseText = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: ""
            
            // Clean markdown code fence if present
            val cleaned = responseText.replace("```json", "").replace("```", "").trim()
            val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
            val parsedObj = json.decodeFromString<kotlinx.serialization.json.JsonObject>(cleaned)

            AiPartyAuditResult(
                partyName = profile.name,
                partyType = profile.category.name,
                healthGrade = parsedObj["healthGrade"]?.toString()?.replace("\"", "") ?: defaultGrade,
                creditRiskScore = parsedObj["creditRiskScore"]?.toString()?.toIntOrNull() ?: defaultScore,
                cashRatioPercent = cashRatio,
                averagePaymentTurnaroundDays = parsedObj["averagePaymentTurnaroundDays"]?.toString()?.toIntOrNull() ?: 24,
                executiveSummary = parsedObj["executiveSummary"]?.toString()?.replace("\"", "") ?: "Account analyzed successfully.",
                englishStatementNotice = parsedObj["englishStatementNotice"]?.toString()?.replace("\"", "") ?: defaultEnglishNotice,
                bengaliStatementNotice = parsedObj["bengaliStatementNotice"]?.toString()?.replace("\"", "") ?: defaultBengaliNotice,
                recommendedAction = parsedObj["recommendedAction"]?.toString()?.replace("\"", "") ?: defaultAction
            )
        } catch (e: Exception) {
            e.printStackTrace()
            AiPartyAuditResult(
                partyName = profile.name,
                partyType = profile.category.name,
                healthGrade = defaultGrade,
                creditRiskScore = defaultScore,
                cashRatioPercent = cashRatio,
                averagePaymentTurnaroundDays = 21,
                executiveSummary = "Party holds ₹${String.format(Locale.US, "%.2f", profile.currentDueBalance)} outstanding balance with ${String.format(Locale.US, "%.1f", profile.creditUtilizationPercent)}% credit utilization.",
                englishStatementNotice = defaultEnglishNotice,
                bengaliStatementNotice = defaultBengaliNotice,
                recommendedAction = defaultAction
            )
        }
    }
}
