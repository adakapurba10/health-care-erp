package com.example.data.repository

import com.example.data.db.AppDao
import com.example.data.db.Medicine
import com.example.data.db.Retailer
import com.example.data.db.Invoice
import com.example.data.db.Supplier
import com.example.data.db.LedgerTransaction
import com.example.data.db.PurchaseInvoice
import com.example.data.db.PurchaseItem
import com.example.data.db.PurchaseReturn
import com.example.data.db.PurchaseReturnItem
import com.example.data.db.CreditDebitNote
import com.example.data.db.NoteItem
import com.example.data.db.SaleInvoiceItem
import com.example.data.partyorder.PartyOrder
import com.example.data.partyorder.PartyOrderItem
import com.example.data.partyorder.AiParsedPartyOrder
import com.example.util.AiPartyOrderParser
import com.example.data.models.BatchScannedMedicineItem
import com.example.data.models.BatchCommitStrategy
import com.example.data.models.BatchProcessingSummary
import com.example.data.models.BatchUpdateStatus
import com.example.data.api.*
import android.util.Log
import com.example.data.firestore.FirestoreManager
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import kotlinx.serialization.builtins.ListSerializer
import com.example.BuildConfig

class AppRepository(private val dao: AppDao) {
    val medicines: Flow<List<Medicine>> = dao.getAllMedicines()
    val retailers: Flow<List<Retailer>> = dao.getAllRetailers()
    val invoices: Flow<List<Invoice>> = dao.getAllInvoices()
    val suppliers: Flow<List<Supplier>> = dao.getAllSuppliers()
    val transactions: Flow<List<LedgerTransaction>> = dao.getAllTransactions()
    val purchaseInvoices: Flow<List<PurchaseInvoice>> = dao.getAllPurchaseInvoices()
    val purchaseReturns: Flow<List<PurchaseReturn>> = dao.getAllPurchaseReturns()
    val totalPurchaseReturns: Flow<Double?> = dao.getTotalPurchaseReturns()
    val creditDebitNotes: Flow<List<CreditDebitNote>> = dao.getAllCreditDebitNotes()
    val partyOrders: Flow<List<PartyOrder>> = dao.getAllPartyOrders()
    val pendingPartyOrdersCount: Flow<Int> = dao.getPendingPartyOrdersCount()
    val staffMembers: Flow<List<com.example.data.db.StaffMember>> = dao.getAllStaffMembers()
    val salaryPayments: Flow<List<com.example.data.db.SalaryPayment>> = dao.getAllSalaryPayments()
    
    fun getLowStockMedicines(threshold: Int): Flow<List<Medicine>> = dao.getLowStockMedicines(threshold)

    val stockValue: Flow<Double?> = dao.getStockValue()
    val totalOutstanding: Flow<Double?> = dao.getTotalOutstanding()
    val totalSales: Flow<Double?> = dao.getTotalSales()
    val totalSupplierPayable: Flow<Double?> = dao.getTotalSupplierPayable()
    val totalSupplierCreditLimit: Flow<Double?> = dao.getTotalSupplierCreditLimit()

    suspend fun analyzeSmartPurchaseInvoice(
        base64Data: String,
        mimeType: String = "image/jpeg",
        userPrompt: String = ""
    ): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val prompt = """
            You are an advanced AI Wholesale Pharmaceutical Purchase & GST Auditor specializing in Indian Pharma Distribution.
            Analyze this wholesale purchase invoice / tax invoice document (which may be a photo of a physical bill, thermal receipt, tax invoice pdf, or scanned distributor sheet).
            ${if (userPrompt.isNotBlank()) "User context / instructions: $userPrompt" else ""}

            Perform a comprehensive optical audit and intelligence extraction:
            1. SUPPLIER / DISTRIBUTOR: Extract supplier name, GSTIN (15 chars), address, phone, invoice number, invoice date (DD/MM/YYYY), and payment credit terms.
            2. TOTALS & GST BREAKDOWN: Extract taxable subtotal, CGST, SGST, IGST, total discount given, round-off, and final Grand Total in INR (₹).
            3. LINE ITEMS (MEDICINES): For EVERY SINGLE line item printed on the purchase bill:
               - medicineName (Exact commercial brand name, e.g., 'Pan-D Capsule', 'Augmentin 625 Duo', 'Telma 40')
               - genericName (Active chemical salt, e.g., 'Pantoprazole 40mg + Domperidone 30mg')
               - manufacturer (e.g., 'Alkem', 'GSK', 'Cipla', 'Mankind', 'Sun Pharma')
               - hsnCode (typically '3004')
               - packaging (e.g., '10\'S', '15\'S', '100ml', '30g')
               - batchNumber (B.No. printed on bill)
               - expiryDate (EXP in MM/yyyy format)
               - quantity (billed quantity as integer)
               - freeQuantity (bonus/scheme free qty, e.g. 10+1 free scheme -> freeQuantity: 1)
               - mrp (Maximum Retail Price printed per pack in ₹)
               - purchaseRate (Wholesale purchase cost rate per pack in ₹)
               - discountPercent (trade discount % if applied on this line)
               - gstPercent (5.0, 12.0, or 18.0)
               - suggestedWholesaleRate (Wholesale billing rate to chemists, typically purchaseRate * 1.10 to 1.15)
               - profitMarginPercent (calculated margin % between purchase cost and wholesale selling rate)
               - isNearExpiry (true if expiry is within 6 months of current date 2026)
               - rateAlertNote (any anomaly, like 'Purchase Rate higher than standard DPCO ceiling' or 'Scheme 10+2 detected')
               - confidenceScore (0.0 to 1.0 based on text clarity)
            4. FRAUD & AUDIT RISK ALERTS: Check for GSTIN validity format, rate mismatch, expired stock warnings, DPCO ceiling violations, or arithmetic discrepancy.
            5. PRICING AUDIT INSIGHTS: Highlight supplier schemes, discounts achieved, expected net profit margins, and recommended cash discount deductions.
            6. OVERALL SUMMARY: 2-3 sentence executive AI summary of the purchase bill.

            Return the output STRICTLY as a valid JSON object matching this schema without markdown fences:
            {
              "invoiceNumber": "string",
              "invoiceDate": "string",
              "supplierName": "string",
              "supplierGstin": "string",
              "supplierAddress": "string",
              "supplierPhone": "string",
              "paymentTerms": "string",
              "subtotalTaxable": double,
              "totalCgst": double,
              "totalSgst": double,
              "totalIgst": double,
              "totalDiscount": double,
              "roundOff": double,
              "grandTotal": double,
              "items": [
                {
                  "medicineName": "string",
                  "genericName": "string",
                  "manufacturer": "string",
                  "hsnCode": "string",
                  "packaging": "string",
                  "batchNumber": "string",
                  "expiryDate": "string",
                  "quantity": int,
                  "freeQuantity": int,
                  "mrp": double,
                  "purchaseRate": double,
                  "discountPercent": double,
                  "gstPercent": double,
                  "suggestedWholesaleRate": double,
                  "profitMarginPercent": double,
                  "isNearExpiry": boolean,
                  "rateAlertNote": "string",
                  "confidenceScore": double
                }
              ],
              "fraudRiskAlerts": ["string"],
              "pricingAuditInsights": ["string"],
              "overallAiSummary": "string",
              "rawOcrText": "string"
            }
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(
                Content(
                    parts = listOf(
                        Part(text = prompt),
                        Part(inlineData = InlineData(mimeType = mimeType, data = base64Data))
                    )
                )
            ),
            generationConfig = GenerationConfig(
                responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json"))
            )
        )
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "{}"
    }

    suspend fun parseDocumentForInventory(base64Data: String, mimeType: String = "image/jpeg"): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val prompt = """
            Analyze this wholesale purchase bill/invoice or product details list. 
            Extract the supplier name, supplier GSTIN, total amount, total GST amount, and the list of medicines/products.
            For each medicine/product, extract:
            - name
            - manufacturer
            - batch (if available)
            - expiry (in MM/yyyy format, if available)
            - qty (integer, if available)
            - purchaseRate (double, map 'Purchase Rate' or similar)
            - mrp (double, map 'MRP' or 'Sale Rate' or similar)
            - gstRate (double, default to 12.0 if not found)
            
            Return the output STRICTLY as a JSON object with this structure, without any markdown formatting or extra text:
            {
              "supplierName": "string",
              "supplierGstin": "string",
              "totalAmount": double,
              "totalGst": double,
              "medicines": [
                {
                  "name": "string",
                  "manufacturer": "string",
                  "batch": "string",
                  "expiry": "string",
                  "qty": int,
                  "purchaseRate": double,
                  "mrp": double,
                  "gstRate": double
                }
              ]
            }
        """.trimIndent()
        
        val request = GenerateContentRequest(
            contents = listOf(Content(
                parts = listOf(
                    Part(text = prompt),
                    Part(inlineData = InlineData(mimeType = mimeType, data = base64Data))
                )
            )),
            generationConfig = GenerationConfig(
                responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json"))
            )
        )
        
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "{}"
    }

    suspend fun parsePhysicalMedicinePack(base64Image: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val prompt = """
            Analyze this photo of a physical medicine product packaging, medicine strip, blister pack, box, bottle, or vial.
            Carefully inspect the printed details on the physical packaging:
            - Medicine / Brand Name
            - Manufacturer / Marketer Name
            - Batch Number (often labeled as B.No., Batch, Batch No., Lot No., etc.)
            - Expiry Date (often labeled as EXP., EXP DATE, Expiry, Best Before, in MM/yyyy or MM/yy format, e.g., 08/2027)
            - MRP (Maximum Retail Price in INR / Rs. / ₹, e.g., 145.50)
            
            Return the output STRICTLY as a JSON object matching this structure, without any markdown formatting:
            {
              "name": "string",
              "manufacturer": "string",
              "batch": "string",
              "expiry": "string",
              "mrp": double
            }
            Ensure batch, expiry, and mrp are accurately captured from the physical medicine package. If any value is missing or unreadable, return empty string for text and 0.0 for mrp.
        """.trimIndent()
        
        val request = GenerateContentRequest(
            contents = listOf(Content(
                parts = listOf(
                    Part(text = prompt),
                    Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64Image))
                )
            )),
            generationConfig = GenerationConfig(
                responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json"))
            )
        )
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "{}"
    }

    suspend fun parseUniversalBarcodeOrProduct(base64Image: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val prompt = """
            You are an expert AI Barcode, Medicine & Consumer Product Intelligence Engine.
            Analyze this photo which contains a Barcode (EAN-13, UPC, Code 128, GS1-128, 2D DataMatrix, QR Code) and/or a Product Packaging (Medicine strip, tablet box, syrup bottle, healthcare product, OTC product, FMCG product).
            
            Perform deep optical scanning and intelligence extraction:
            1. Read and decode the Barcode numbers/digits from the barcode lines or numbers printed below it.
            2. Identify the exact Product / Brand Name (with dosage/strength if applicable, e.g., "Augmentin 625 Duo", "Dolo 650mg", "Dettol Antiseptic Liquid 250ml", "Volini Pain Relief Gel 30g").
            3. Extract the Generic Chemical Composition / Active Salt Molecules (e.g., "Amoxycillin (500mg) + Clavulanic Acid (125mg)", "Paracetamol (650mg)").
            4. Identify Manufacturer / Marketer Company (e.g., "GlaxoSmithKline", "Micro Labs", "Reckitt Benckiser", "Cipla").
            5. Determine Packaging type & unit size (e.g., "Strip of 10 Tablets", "Bottle of 200ml", "Box of 30g Tube").
            6. Determine Category (e.g., "Antibiotic / Prescription", "Analgesic & Antipyretic", "OTC Healthcare", "Personal Care & FMCG", "Ayurvedic & Herbal", "Medical Consumable").
            7. Extract or calculate realistic MRP in Indian Rupees (₹), standard Wholesale/Trade Rate (₹) with realistic distributor margin, and purchase rate (₹).
            8. Extract Batch Number (B.No/Lot) printed on package. If not clearly legible, generate a valid realistic batch format.
            9. Extract Expiry Date (EXP / Expiry) in MM/yyyy format (e.g., "09/2027").
            10. Determine GST Rate % (5.0, 12.0, or 18.0).
            11. Summarize key Medical Indications/Usage Description and Storage Advice.
            12. Check whether Prescription (Rx / Schedule H) is required.

            Return the output STRICTLY as a valid JSON object matching this structure:
            {
              "barcode": "string",
              "name": "string",
              "genericComposition": "string",
              "manufacturer": "string",
              "packaging": "string",
              "category": "string",
              "mrp": double,
              "wholesaleRate": double,
              "purchaseRate": double,
              "gstRate": double,
              "batch": "string",
              "expiry": "string",
              "usageDescription": "string",
              "storageAdvice": "string",
              "isPrescriptionRequired": boolean
            }
        """.trimIndent()
        
        val request = GenerateContentRequest(
            contents = listOf(Content(
                parts = listOf(
                    Part(text = prompt),
                    Part(inlineData = InlineData(mimeType = "image/jpeg", data = base64Image))
                )
            )),
            generationConfig = GenerationConfig(
                responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json"))
            )
        )
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "{}"
    }

    suspend fun lookupProductByBarcodeOrCode(barcodeQuery: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val prompt = """
            You are an expert AI Product & Medicine Barcode Database.
            Look up this Barcode Number, GTIN, EAN-13, UPC, or Product identifier: '$barcodeQuery'.
            
            Identify the exact product, brand name, generic chemical composition, manufacturer, packaging type, category, realistic MRP in INR (₹), wholesale rate (₹), purchase rate (₹), GST %, batch format, expiry estimate (e.g. 2-3 years from now in MM/yyyy), therapeutic usage, and prescription requirement.
            
            Return the output STRICTLY as a valid JSON object matching this structure:
            {
              "barcode": "$barcodeQuery",
              "name": "string",
              "genericComposition": "string",
              "manufacturer": "string",
              "packaging": "string",
              "category": "string",
              "mrp": double,
              "wholesaleRate": double,
              "purchaseRate": double,
              "gstRate": double,
              "batch": "string",
              "expiry": "string",
              "usageDescription": "string",
              "storageAdvice": "string",
              "isPrescriptionRequired": boolean
            }
        """.trimIndent()
        
        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            generationConfig = GenerationConfig(
                responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json"))
            )
        )
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "{}"
    }

    suspend fun parseDictatedStock(text: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val prompt = """
            Extract medicine/product details from this dictated text: '$text'.
            Return the output STRICTLY as a JSON object matching this structure:
            {
              "name": "string",
              "manufacturer": "string",
              "batch": "string",
              "expiry": "string",
              "qty": int,
              "purchaseRate": double,
              "mrp": double,
              "gstRate": double
            }
            Use default empty strings for missing text and 0 for missing numbers. Default gstRate to 12.0.
        """.trimIndent()
        
        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            generationConfig = GenerationConfig(
                responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json"))
            )
        )
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "{}"
    }

    suspend fun parseDictatedSale(text: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val prompt = """
            Extract sale/invoice details from this dictated text: '$text'.
            Return the output STRICTLY as a JSON object matching this structure:
            {
              "retailerName": "string",
              "totalAmount": double,
              "totalGst": double
            }
            Use default empty strings for missing text and 0 for missing numbers.
        """.trimIndent()
        
        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            generationConfig = GenerationConfig(
                responseFormat = ResponseFormat(text = ResponseFormatText(mimeType = "application/json"))
            )
        )
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "{}"
    }

    suspend fun chatWithAssistant(chatPrompt: String, dataContext: String): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val systemInstruction = """
            You are the Master AI Operations Commander & Chief Pharmacist Advisor for 'M/S HEALTH CARE' (Proprietor: Apurba Adak, West Bengal - BCDA Registered Wholesale & Distribution).
            You have deep real-time intelligence and full operational integration across ALL 9 CORE PILLARS of the business:
            1. 📋 ADVANCE PARTY ORDER BOOK: Chemist requisition booking (Voice/WhatsApp/OCR) with 1-tap conversion to GST Tax Invoices.
            2. 📥 PURCHASE INWARD: Supplier GST tax invoices, OCR bill entry, direct barcode inward, automated stock increment & purchase register.
            3. ↩️ PURCHASE RETURN & SUPPLIER DEBIT NOTES: Return expired/breakage/excess stock to distributors, automated stock deduction, supplier ledger debit.
            4. 🏷️ SALE BILLING & GST TAX INVOICING: Wholesale sales, batch & expiry verification, cash/credit billing, GSTR-1 tax posting.
            5. 🔄 SALE RETURN & RETAILER CREDIT NOTES: Chemist returns, stock restoration or damage quarantine, credit adjustments.
            6. 📦 LIVE INVENTORY & BATCH STOCK: Live on-hand stock, batch-wise tracking, low stock reorder thresholds, barcode & continuous QR scanning.
            7. 💳 PARTY & SUPPLIER ACCOUNT LEDGERS (খাতা): Double-entry ledger accounting, chemist credit limits, supplier credit lines, payment reconciliation.
            8. ⏰ PHARMACY EXPIRY RADAR: 30/60/90-day expiry loss radar, capital-at-risk analysis, 1-tap automated supplier return drafting.
            9. 💰 PAYMENT COLLECTIONS & UPI QR: Instant settlements via Indian Bank UPI QR (VPA: 7435557693@indianbk, Name: HEALTH CARE), Cash/Cheque/Bank transfers, WhatsApp receipts.

            When answering user questions or executing commands:
            - If the user communicates in Bengali (বাংলা) or Hinglish, reply warmly and clearly in Bengali with English medicine names & figures, or English as appropriate.
            - Always use the real-time business context provided below to give precise numbers (Total Sales, Outstanding, Stock Value, Expired Count, Payables).
            - Format answers with clear bold headings, emojis, and bullet points for maximum readability.
            - Highlight critical actionable items (e.g. "Action needed: 3 expired medicines need immediate Supplier Return", "Collect ₹14,500 from Roy Medical").

            CURRENT LIVE BUSINESS CONTEXT SNAPSHOT:
            $dataContext
        """.trimIndent()
            
        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = chatPrompt)))),
            systemInstruction = Content(parts = listOf(Part(text = systemInstruction)))
        )
        
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "I'm sorry, I couldn't process that. Please try again."
    }

    suspend fun analyzeExpiryInventoryWithAi(expirySummaryJson: String, languageBengali: Boolean): String {
        val apiKey = BuildConfig.GEMINI_API_KEY
        val systemInstruction = """
            You are the Chief AI Pharmaceutical Inventory & Risk Advisor for 'M/S HEALTH CARE' (Proprietor: Apurba Adak, West Bengal).
            Your job is to analyze the pharmacy's expired and near-expiry medicine inventory and provide an actionable, easy-to-follow risk-mitigation and profit-saving blueprint.
            ${if (languageBengali) "Give the response primarily in clear, easy-to-understand Bengali (বাংলা) with English medicine names & numbers, so the business owner has zero difficulty." else "Give the response in clear, concise English with bullet points and bold highlights."}
            Structure your response into:
            1. 📊 সারসংক্ষেপ ও আর্থিক ঝুঁকি (Executive Risk & Financial Impact) - Total capital at risk, total expired items vs near-expiry items.
            2. 🔴 অবিলম্বে কোম্পানির ফেরত ও ক্রেডিট নোট (Immediate Supplier Return Action) - Which expired items should be returned to companies/distributors immediately for 100% Credit Note claim.
            3. 🟡 কেমিস্টদের জন্য ফ্ল্যাশ ক্লিয়ারেন্স অফার (Chemist Flash Liquidation Deals) - Recommended discounts (e.g. 20% to 40% OFF) for items expiring in 30-60 days to liquidate before expiry.
            4. 🟢 প্রথম মেয়াদোত্তীর্ণ আগে বিক্রি (FEFO Stock Rotation) - Smart inventory rules.
            Keep it actionable, encouraging, and crystal clear.
        """.trimIndent()

        val prompt = "Here is the current at-risk medicine expiry audit data:\n$expirySummaryJson\nPlease generate the smart AI Expiry Action Plan."

        val request = GenerateContentRequest(
            contents = listOf(Content(parts = listOf(Part(text = prompt)))),
            systemInstruction = Content(parts = listOf(Part(text = systemInstruction)))
        )
        val response = RetrofitClient.service.generateContent(apiKey, request)
        return response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text ?: "AI analysis could not be generated at this moment."
    }

    suspend fun getAllMedicinesSync(): List<Medicine> = dao.getAllMedicinesSync()
    suspend fun getAllRetailersSync(): List<Retailer> = dao.getAllRetailersSync()
    suspend fun getAllSuppliersSync(): List<Supplier> = dao.getAllSuppliersSync()

    suspend fun getMedicineByNameAndBatch(name: String, batch: String): Medicine? {
        val all = dao.getAllMedicinesSync()
        return all.find { 
            it.name.equals(name, ignoreCase = true) && (batch.isBlank() || it.batch.equals(batch, ignoreCase = true))
        } ?: all.find { it.name.equals(name, ignoreCase = true) }
    }

    suspend fun addMedicine(medicine: Medicine) {
        dao.insertMedicine(medicine)
        try {
            com.example.data.firestore.FirestoreManager.saveMedicineToCloud(medicine)
        } catch (e: Exception) {
            android.util.Log.e("AppRepository", "Failed to sync medicine to Firestore: ${e.message}")
        }
    }

    suspend fun getMedicineByBarcode(barcode: String): Medicine? {
        return dao.getMedicineByBarcode(barcode)
    }

    suspend fun getMedicineById(id: Int): Medicine? {
        return dao.getMedicineById(id)
    }

    suspend fun findMedicineByBarcodeOrName(code: String, query: String = code): Medicine? {
        return dao.findMedicineByBarcodeOrName(code, query)
    }

    fun searchMedicinesWithBarcode(query: String): Flow<List<Medicine>> {
        return dao.searchMedicinesWithBarcode(query)
    }

    suspend fun resolveMedicineForBatchScan(item: BatchScannedMedicineItem): Medicine? {
        val all = dao.getAllMedicinesSync()
        // 1. Match by Barcode / GTIN if present
        if (item.barcode.isNotBlank()) {
            val byBarcode = all.find { it.barcode.equals(item.barcode, ignoreCase = true) }
            if (byBarcode != null) return byBarcode
        }
        // 2. Match by exact Name
        if (item.medicineName.isNotBlank()) {
            val byExactName = all.find { it.name.equals(item.medicineName.trim(), ignoreCase = true) }
            if (byExactName != null) return byExactName
            
            // 3. Match by prefix/contains
            val byContains = all.find { 
                it.name.contains(item.medicineName.trim(), ignoreCase = true) || 
                item.medicineName.contains(it.name.trim(), ignoreCase = true) 
            }
            if (byContains != null) return byContains
        }
        return null
    }

    suspend fun commitBatchScannedItems(
        items: List<BatchScannedMedicineItem>,
        strategy: BatchCommitStrategy
    ): BatchProcessingSummary {
        var updatedCount = 0
        var createdNewCount = 0
        var totalQty = 0
        var totalValueDelta = 0.0
        var expiredCount = 0
        var nearExpCount = 0

        for (item in items) {
            if (item.status == BatchUpdateStatus.SKIPPED) continue

            val resolvedMed = if (item.matchedMedicineId != null && item.matchedMedicineId > 0) {
                dao.getMedicineById(item.matchedMedicineId)
            } else {
                resolveMedicineForBatchScan(item)
            }

            if (item.isNearExpiryOrExpired) {
                if (item.expiryAlertLabel.contains("EXPIRED", ignoreCase = true)) {
                    expiredCount++
                } else {
                    nearExpCount++
                }
            }

            totalQty += item.quantityToUpdate

            if (resolvedMed != null) {
                when (strategy) {
                    BatchCommitStrategy.UPDATE_EXISTING_RECORD -> {
                        val updatedMed = resolvedMed.copy(
                            batch = item.scannedBatchNumber.ifBlank { resolvedMed.batch },
                            expiry = item.scannedExpiryDate.ifBlank { resolvedMed.expiry },
                            stockQty = resolvedMed.stockQty + item.quantityToUpdate,
                            mrp = if (item.mrp > 0) item.mrp else resolvedMed.mrp,
                            purchaseRate = if (item.purchaseRate > 0) item.purchaseRate else resolvedMed.purchaseRate,
                            wholesaleRate = if (item.wholesaleRate > 0) item.wholesaleRate else resolvedMed.wholesaleRate,
                            barcode = if (item.barcode.isNotBlank()) item.barcode else resolvedMed.barcode
                        )
                        addMedicine(updatedMed)
                        updatedCount++
                        totalValueDelta += (item.quantityToUpdate * (if (item.purchaseRate > 0) item.purchaseRate else resolvedMed.purchaseRate))
                    }
                    BatchCommitStrategy.REPLACE_STOCK_WITH_VERIFIED -> {
                        val updatedMed = resolvedMed.copy(
                            batch = item.scannedBatchNumber.ifBlank { resolvedMed.batch },
                            expiry = item.scannedExpiryDate.ifBlank { resolvedMed.expiry },
                            stockQty = item.quantityToUpdate,
                            mrp = if (item.mrp > 0) item.mrp else resolvedMed.mrp,
                            purchaseRate = if (item.purchaseRate > 0) item.purchaseRate else resolvedMed.purchaseRate,
                            wholesaleRate = if (item.wholesaleRate > 0) item.wholesaleRate else resolvedMed.wholesaleRate,
                            barcode = if (item.barcode.isNotBlank()) item.barcode else resolvedMed.barcode
                        )
                        addMedicine(updatedMed)
                        updatedCount++
                        totalValueDelta += (item.quantityToUpdate * (if (item.purchaseRate > 0) item.purchaseRate else resolvedMed.purchaseRate))
                    }
                    BatchCommitStrategy.CREATE_NEW_BATCH_ENTRY -> {
                        val newBatchMed = Medicine(
                            name = resolvedMed.name,
                            manufacturer = resolvedMed.manufacturer.ifBlank { item.manufacturer },
                            batch = item.scannedBatchNumber.ifBlank { "B-" + (System.currentTimeMillis() % 100000) },
                            expiry = item.scannedExpiryDate.ifBlank { resolvedMed.expiry },
                            purchaseRate = if (item.purchaseRate > 0) item.purchaseRate else resolvedMed.purchaseRate,
                            wholesaleRate = if (item.wholesaleRate > 0) item.wholesaleRate else resolvedMed.wholesaleRate,
                            mrp = if (item.mrp > 0) item.mrp else resolvedMed.mrp,
                            stockQty = item.quantityToUpdate,
                            gstRate = resolvedMed.gstRate,
                            barcode = item.barcode.ifBlank { resolvedMed.barcode },
                            composition = resolvedMed.composition,
                            category = resolvedMed.category
                        )
                        addMedicine(newBatchMed)
                        createdNewCount++
                        totalValueDelta += (item.quantityToUpdate * newBatchMed.purchaseRate)
                    }
                }
            } else {
                // New Medicine Record
                val newMed = Medicine(
                    name = item.medicineName.ifBlank { "Scanned Pharma Item ${item.scannedBatchNumber}" },
                    manufacturer = item.manufacturer.ifBlank { "Generic Pharma" },
                    batch = item.scannedBatchNumber.ifBlank { "B-" + (System.currentTimeMillis() % 100000) },
                    expiry = item.scannedExpiryDate.ifBlank { com.example.util.PharmaQrParser.generateFutureExpiryDate(24) },
                    purchaseRate = if (item.purchaseRate > 0) item.purchaseRate else 50.0,
                    wholesaleRate = if (item.wholesaleRate > 0) item.wholesaleRate else 65.0,
                    mrp = if (item.mrp > 0) item.mrp else 85.0,
                    stockQty = item.quantityToUpdate,
                    gstRate = item.gstRate,
                    barcode = item.barcode,
                    composition = item.genericComposition,
                    category = item.category
                )
                addMedicine(newMed)
                createdNewCount++
                totalValueDelta += (item.quantityToUpdate * newMed.purchaseRate)
            }
        }

        return BatchProcessingSummary(
            totalScanned = items.size,
            totalUpdated = updatedCount,
            totalCreatedNew = createdNewCount,
            totalQuantityAdjusted = totalQty,
            totalInventoryValueDelta = totalValueDelta,
            expiredCount = expiredCount,
            nearExpiryCount = nearExpCount,
            timestamp = System.currentTimeMillis()
        )
    }

    suspend fun addRetailer(retailer: Retailer) {
        dao.insertRetailer(retailer)
        try {
            com.example.data.firestore.FirestoreManager.saveRetailerToCloud(retailer)
        } catch (e: Exception) {
            android.util.Log.e("AppRepository", "Failed to sync retailer to Firestore: ${e.message}")
        }
    }
    
    suspend fun addInvoice(invoice: Invoice) {
        dao.insertInvoice(invoice)
        try {
            com.example.data.firestore.FirestoreManager.saveInvoiceToCloud(invoice)
        } catch (e: Exception) {
            android.util.Log.e("AppRepository", "Failed to sync invoice to Firestore: ${e.message}")
        }
    }
    
    suspend fun addSupplier(supplier: Supplier) {
        dao.insertSupplier(supplier)
        try {
            com.example.data.firestore.FirestoreManager.saveSupplierToCloud(supplier)
        } catch (e: Exception) {
            android.util.Log.e("AppRepository", "Failed to sync supplier to Firestore: ${e.message}")
        }
    }

    suspend fun queryCloudLowStockMedicines(threshold: Int): List<Medicine> {
        return com.example.data.firestore.FirestoreManager.queryLowStockMedicinesFromCloud(threshold)
    }

    fun listenToCloudLowStockMedicines(
        threshold: Int,
        onUpdate: (List<Medicine>) -> Unit,
        onError: ((Exception) -> Unit)? = null
    ): com.google.firebase.firestore.ListenerRegistration? {
        return com.example.data.firestore.FirestoreManager.listenToLowStockMedicines(threshold, onUpdate, onError)
    }

    suspend fun syncAllDataToCloud(triggerSource: String = "Manual"): com.example.data.firestore.SyncResult {
        val meds = dao.getAllMedicinesSync()
        val invs = dao.getAllInvoicesSync()
        val rets = dao.getAllRetailersSync()
        val sups = dao.getAllSuppliersSync()
        val purchases = dao.getAllPurchaseInvoicesSync()
        val returns = dao.getAllPurchaseReturnsSync()
        val txns = dao.getAllTransactionsSync()
        return com.example.data.firestore.FirestoreManager.syncAllToCloud(
            medicines = meds,
            invoices = invs,
            retailers = rets,
            suppliers = sups,
            purchaseInvoices = purchases,
            purchaseReturns = returns,
            transactions = txns,
            triggerSource = triggerSource
        )
    }

    suspend fun restoreAllDataFromCloud(): Int {
        val cloudMeds = com.example.data.firestore.FirestoreManager.fetchMedicinesFromCloud()
        val cloudInvs = com.example.data.firestore.FirestoreManager.fetchInvoicesFromCloud()
        if (cloudMeds.isNotEmpty()) {
            dao.insertMedicines(cloudMeds)
        }
        for (inv in cloudInvs) {
            dao.insertInvoice(inv)
        }
        return cloudMeds.size + cloudInvs.size
    }

    suspend fun addTransaction(transaction: LedgerTransaction) {
        dao.insertTransaction(transaction)
    }

    fun getRetailerTransactions(refId: Int): Flow<List<LedgerTransaction>> = dao.getRetailerTransactions(refId)
    
    fun getSupplierTransactions(refId: Int): Flow<List<LedgerTransaction>> = dao.getSupplierTransactions(refId)

    suspend fun updateRetailerOutstanding(retailerId: Int, amountChange: Double) {
        dao.updateRetailerOutstanding(retailerId, amountChange)
    }

    suspend fun updateSupplierOutstanding(supplierId: Int, amountChange: Double) {
        dao.updateSupplierOutstanding(supplierId, amountChange)
    }

    suspend fun recordRetailerPayment(retailerId: Int, retailerName: String, amount: Double) {
        dao.insertTransaction(LedgerTransaction(
            type = "Payment In",
            referenceId = retailerId,
            referenceName = retailerName,
            amount = amount
        ))
        dao.updateRetailerOutstanding(retailerId, -amount)
    }

    suspend fun getSupplierById(supplierId: Int): Supplier? = dao.getSupplierById(supplierId)

    suspend fun updateSupplier(supplier: Supplier) {
        dao.insertSupplier(supplier)
        try {
            FirestoreManager.saveSupplierToCloud(supplier)
        } catch (e: Exception) {
            Log.w("AppRepository", "Cloud save skipped for supplier: ${e.message}")
        }
    }

    suspend fun deleteSupplier(supplierId: Int) {
        dao.deleteSupplierById(supplierId)
    }

    suspend fun updateSupplierCreditAgreement(
        supplierId: Int,
        creditLimit: Double,
        creditDays: Int,
        paymentTerms: String,
        cashDiscount: Double
    ) {
        dao.updateSupplierCreditAgreement(supplierId, creditLimit, creditDays, paymentTerms, cashDiscount)
        val sup = dao.getSupplierById(supplierId)
        if (sup != null) {
            try {
                FirestoreManager.saveSupplierToCloud(sup)
            } catch (e: Exception) {
                Log.w("AppRepository", "Cloud sync skipped: ${e.message}")
            }
        }
    }

    suspend fun markSupplierReminderSent(supplierId: Int) {
        val now = System.currentTimeMillis()
        dao.updateSupplierReminder(supplierId, now)
        val sup = dao.getSupplierById(supplierId)
        if (sup != null) {
            try {
                FirestoreManager.saveSupplierToCloud(sup)
            } catch (e: Exception) {
                Log.w("AppRepository", "Cloud sync skipped: ${e.message}")
            }
        }
    }

    suspend fun recordSupplierSettlementDetailed(
        supplierId: Int,
        supplierName: String,
        amount: Double,
        paymentMode: String = "NEFT/RTGS",
        referenceNumber: String = "",
        notes: String = ""
    ) {
        val now = System.currentTimeMillis()
        val desc = if (referenceNumber.isNotBlank()) {
            "$paymentMode Ref: $referenceNumber ${if (notes.isNotBlank()) "($notes)" else ""}"
        } else {
            "$paymentMode ${if (notes.isNotBlank()) "($notes)" else ""}"
        }

        val txn = LedgerTransaction(
            type = "Payment Out",
            referenceId = supplierId,
            referenceName = "$supplierName - $desc".trim(),
            amount = amount,
            date = now
        )
        dao.insertTransaction(txn)
        dao.recordSupplierSettlement(supplierId, amount, now)

        val sup = dao.getSupplierById(supplierId)
        if (sup != null) {
            try {
                FirestoreManager.saveSupplierToCloud(sup)
                FirestoreManager.saveTransactionToCloud(txn)
            } catch (e: Exception) {
                Log.w("AppRepository", "Cloud sync skipped: ${e.message}")
            }
        }
    }

    suspend fun recordSupplierPayment(supplierId: Int, supplierName: String, amount: Double) {
        recordSupplierSettlementDetailed(
            supplierId = supplierId,
            supplierName = supplierName,
            amount = amount,
            paymentMode = "NEFT/RTGS",
            referenceNumber = "PAY-" + (System.currentTimeMillis() % 100000),
            notes = "Direct Settlement"
        )
    }

    suspend fun deductStock(name: String, batch: String, qty: Int) {
        dao.deductStock(name, batch, qty)
    }

    suspend fun addPurchaseInvoice(invoice: PurchaseInvoice) {
        dao.insertPurchaseInvoice(invoice)
    }

    suspend fun getPurchaseInvoiceById(id: Int): PurchaseInvoice? = dao.getPurchaseInvoiceById(id)

    suspend fun getPurchaseInvoiceByBillNo(billNo: String): PurchaseInvoice? = dao.getPurchaseInvoiceByBillNo(billNo)

    suspend fun processPurchaseReturn(
        purchaseReturn: PurchaseReturn,
        items: List<PurchaseReturnItem>,
        originalInvoiceId: Int = 0
    ) {
        // 1. Insert the Credit Note / Purchase Return Record
        dao.insertPurchaseReturn(purchaseReturn)

        // 2. Adjust Stock Levels Automatically in Room Database for each item
        for (item in items) {
            dao.deductStock(item.name, item.batch, item.returnQty)
        }

        // 3. Adjust Supplier Ledger & Outstanding
        if (purchaseReturn.supplierId > 0 || purchaseReturn.supplierName.isNotBlank()) {
            dao.updateSupplierOutstanding(purchaseReturn.supplierId, -purchaseReturn.grandTotalCredit)
            dao.insertTransaction(
                LedgerTransaction(
                    type = "Purchase Return",
                    referenceId = purchaseReturn.supplierId,
                    referenceName = purchaseReturn.supplierName,
                    amount = purchaseReturn.grandTotalCredit
                )
            )
        }

        // 4. Update status of the original Purchase Invoice
        if (originalInvoiceId > 0 || purchaseReturn.originalPurchaseBillNo.isNotBlank()) {
            dao.updatePurchaseInvoiceStatus(
                originalInvoiceId,
                purchaseReturn.originalPurchaseBillNo,
                "Partially / Fully Returned"
            )
        }
    }

    suspend fun processCreditDebitNote(
        note: CreditDebitNote,
        items: List<NoteItem>,
        adjustStock: Boolean = true
    ) {
        // 1. Insert the Credit/Debit Note
        dao.insertCreditDebitNote(note)

        // 2. Adjust Stock according to Note Type
        if (adjustStock) {
            when (note.noteType) {
                "PURCHASE_DEBIT_NOTE", "PURCHASE_RETURN" -> {
                    // Outward return to supplier -> deduct stock
                    for (item in items) {
                        dao.deductStock(item.name, item.batch, item.qty)
                    }
                }
                "SALE_CREDIT_NOTE" -> {
                    // Inward return from retailer/customer within 7 days -> restore stock back to inventory
                    for (item in items) {
                        dao.restoreStock(item.name, item.batch, item.qty)
                    }
                }
                "SALE_DEBIT_NOTE" -> {
                    // Sale Debit Note is typically a price adjustment or underbilling, no stock deduction unless specified
                }
                "PURCHASE_CREDIT_NOTE" -> {
                    // Purchase Credit Note is typically a supplier discount/credit received
                }
            }
        }

        // 3. Adjust Party Ledgers & Outstandings
        when (note.noteType) {
            "PURCHASE_DEBIT_NOTE", "PURCHASE_CREDIT_NOTE", "PURCHASE_RETURN" -> {
                if (note.partyId > 0 || note.partyName.isNotBlank()) {
                    dao.updateSupplierOutstanding(note.partyId, -note.grandTotal)
                    dao.insertTransaction(
                        LedgerTransaction(
                            type = if (note.noteType == "PURCHASE_DEBIT_NOTE") "Purchase Debit Note" else "Purchase Credit Note",
                            referenceId = note.partyId,
                            referenceName = note.partyName,
                            amount = note.grandTotal
                        )
                    )
                }
            }
            "SALE_CREDIT_NOTE" -> {
                if (note.partyId > 0 || note.partyName.isNotBlank()) {
                    // Reduce retailer outstanding
                    dao.updateRetailerOutstanding(note.partyId, -note.grandTotal)
                    dao.insertTransaction(
                        LedgerTransaction(
                            type = "Sale Credit Note (7-Day Return)",
                            referenceId = note.partyId,
                            referenceName = note.partyName,
                            amount = note.grandTotal
                        )
                    )
                }
            }
            "SALE_DEBIT_NOTE" -> {
                if (note.partyId > 0 || note.partyName.isNotBlank()) {
                    // Increase retailer outstanding (additional charge/rate difference)
                    dao.updateRetailerOutstanding(note.partyId, note.grandTotal)
                    dao.insertTransaction(
                        LedgerTransaction(
                            type = "Sale Debit Note",
                            referenceId = note.partyId,
                            referenceName = note.partyName,
                            amount = note.grandTotal
                        )
                    )
                }
            }
        }
    }

    suspend fun deleteCreditDebitNote(id: Int) {
        dao.deleteCreditDebitNoteById(id)
    }

    suspend fun getAllMedicinesDirect(): List<Medicine> = dao.getAllMedicinesSync()

    suspend fun seedInitialHealthcareDataIfEmpty() {
        val existingMeds = dao.getAllMedicinesSync()
        if (existingMeds.isEmpty()) {
            val sampleMeds = listOf(
                Medicine(name = "ACEMIZ PLUS", manufacturer = "LUPIN", batch = "AT003026", expiry = "12/2027", purchaseRate = 14.50, wholesaleRate = 16.80, mrp = 135.75, stockQty = 150, gstRate = 5.0, composition = "Aceclofenac + Paracetamol", category = "Tablets"),
                Medicine(name = "ACEMIZ S", manufacturer = "LUPIN", batch = "AT-006626", expiry = "01/2028", purchaseRate = 22.00, wholesaleRate = 26.75, mrp = 130.92, stockQty = 120, gstRate = 5.0, composition = "Aceclofenac + Serratiopeptidase", category = "Tablets"),
                Medicine(name = "ASCODEX LS", manufacturer = "GLENMARK", batch = "P2EEY021", expiry = "11/2027", purchaseRate = 34.00, wholesaleRate = 39.29, mrp = 144.85, stockQty = 80, gstRate = 5.0, composition = "Levosalbutamol + Ambroxol + Guaiphenesin", category = "Syrup"),
                Medicine(name = "CLOBETA-GM", manufacturer = "LABORATE", batch = "QC062", expiry = "02/2028", purchaseRate = 9.50, wholesaleRate = 11.00, mrp = 89.10, stockQty = 200, gstRate = 5.0, composition = "Clobetasol + Neomycin + Miconazole", category = "Ointment"),
                Medicine(name = "MUPICIP OINT", manufacturer = "CIPLA", batch = "026M3026", expiry = "06/2028", purchaseRate = 26.00, wholesaleRate = 31.00, mrp = 109.00, stockQty = 100, gstRate = 5.0, composition = "Mupirocin 2%", category = "Ointment"),
                Medicine(name = "OFLOTAS OZ TAB", manufacturer = "INTAS", batch = "IPL26080", expiry = "12/2027", purchaseRate = 16.00, wholesaleRate = 19.70, mrp = 145.31, stockQty = 140, gstRate = 5.0, composition = "Ofloxacin + Ornidazole", category = "Tablets"),
                Medicine(name = "PARACIP-650", manufacturer = "CIPLA", batch = "ICHT6293", expiry = "04/2029", purchaseRate = 10.50, wholesaleRate = 13.00, mrp = 32.28, stockQty = 300, gstRate = 5.0, composition = "Paracetamol 650mg", category = "Tablets"),
                // Near Expiry and Expired demo stock for automated scanner alerts:
                Medicine(name = "AUGMENTIN 625 DUO", manufacturer = "GSK", batch = "AG-2691", expiry = "09/2026", purchaseRate = 110.00, wholesaleRate = 125.00, mrp = 204.50, stockQty = 25, gstRate = 12.0, composition = "Amoxycillin + Clavulanic Acid", category = "Tablets"),
                Medicine(name = "PANTOCID 40 TAB", manufacturer = "SUN PHARMA", batch = "PN-8802", expiry = "10/2026", purchaseRate = 78.50, wholesaleRate = 92.00, mrp = 162.00, stockQty = 40, gstRate = 12.0, composition = "Pantoprazole 40mg", category = "Tablets"),
                Medicine(name = "AZITHRAL 500", manufacturer = "ALEMBIC", batch = "AZ-7140", expiry = "07/2026", purchaseRate = 68.00, wholesaleRate = 80.00, mrp = 124.00, stockQty = 18, gstRate = 12.0, composition = "Azithromycin 500mg", category = "Tablets")
            )
            dao.insertMedicines(sampleMeds)

            val sampleSuppliers = listOf(
                Supplier(
                    id = 1,
                    name = "LUPIN PHARMACEUTICALS DISTRIBUTORS",
                    companyName = "Lupin Eastern Logistics Depot Pvt Ltd",
                    phone = "9830112233",
                    email = "orders.kolkata@lupin.com",
                    contactPerson = "Subhashish Roy (Regional Area Mgr)",
                    contactPersonPhone = "9830112233",
                    gstin = "19AAACL2834P1Z4",
                    drugLicenseNo = "WB-KOL-20B-184920",
                    address = "Plot 42, Sector V, Salt Lake, Kolkata, WB - 700091",
                    bankName = "HDFC Bank (Salt Lake Branch)",
                    bankAccountNo = "50200088991122",
                    bankIfsc = "HDFC0001024",
                    upiId = "lupinwb@hdfcbank",
                    preferredPaymentMethod = "NEFT/RTGS",
                    creditLimit = 250000.0,
                    creditDays = 30,
                    cashDiscountPercent = 1.5,
                    paymentTerms = "Net 30 Days (1.5% Cash Disc if paid in 7 days)",
                    outstanding = 45000.0,
                    rating = 4.9,
                    notes = "Delivers every Tuesday and Friday. Stockist for Acemiz, Ondero & Lupisulin series.",
                    status = "Active"
                ),
                Supplier(
                    id = 2,
                    name = "GLENMARK PHARMA DEPOT WB",
                    companyName = "Glenmark Lifesciences C&F Agency",
                    phone = "9830223344",
                    email = "wb.distribution@glenmarkpharma.com",
                    contactPerson = "Anirban Mukherjee (C&F In-Charge)",
                    contactPersonPhone = "9830223344",
                    gstin = "19AABCG4412M1ZF",
                    drugLicenseNo = "WB-HOW-21B-998811",
                    address = "NH-6 Warehouse Park, Dhulagarh, Howrah, WB - 711302",
                    bankName = "State Bank of India (Commercial Branch)",
                    bankAccountNo = "33445566778",
                    bankIfsc = "SBIN0004128",
                    upiId = "glenmarkcf@sbi",
                    preferredPaymentMethod = "UPI",
                    creditLimit = 180000.0,
                    creditDays = 21,
                    cashDiscountPercent = 2.0,
                    paymentTerms = "Net 21 Days (2% early discount)",
                    outstanding = 165000.0,
                    rating = 4.7,
                    notes = "Near credit limit threshold! Reminder required. High volume for Ascodex & Canditral.",
                    status = "Active"
                ),
                Supplier(
                    id = 3,
                    name = "CIPLA WHOLESALE DISTRIBUTORS KOLKATA",
                    companyName = "Eastern Pharma Syndicate (Cipla Super Stockist)",
                    phone = "9830334455",
                    email = "accounts@easternpharmakol.in",
                    contactPerson = "Debasish Bannerjee (Sales Head)",
                    contactPersonPhone = "9830334455",
                    gstin = "19AAACC0128D1ZQ",
                    drugLicenseNo = "WB-CAL-20B-334455",
                    address = "12 Ezra Street, Wholesale Market, Kolkata - 700001",
                    bankName = "ICICI Bank (Ezra Street Branch)",
                    bankAccountNo = "000805019876",
                    bankIfsc = "ICIC0000008",
                    upiId = "easternpharma@icici",
                    preferredPaymentMethod = "NEFT/RTGS",
                    creditLimit = 300000.0,
                    creditDays = 45,
                    cashDiscountPercent = 1.0,
                    paymentTerms = "Net 45 Days",
                    outstanding = 12200.0,
                    rating = 5.0,
                    notes = "Preferred partner with highest credit limit and lenient return terms for short-expiry medicines.",
                    status = "Active"
                ),
                Supplier(
                    id = 4,
                    name = "SUN PHARMA C&F DISTRIBUTORS",
                    companyName = "Sun Pharmaceutical Industries Agency",
                    phone = "9830445566",
                    email = "supply.wb@sunpharma.com",
                    contactPerson = "Amitava Ghosh (Distribution Lead)",
                    contactPersonPhone = "9830445566",
                    gstin = "19AAACS2843P1Z9",
                    drugLicenseNo = "WB-KOL-21B-441199",
                    address = "Budge Budge Trunk Road, Maheshtala, Kolkata - 700141",
                    bankName = "Axis Bank (Budge Budge Branch)",
                    bankAccountNo = "919020038844112",
                    bankIfsc = "UTIB0002481",
                    upiId = "sunpharmasupply@axisbank",
                    preferredPaymentMethod = "NEFT/RTGS",
                    creditLimit = 400000.0,
                    creditDays = 30,
                    cashDiscountPercent = 2.0,
                    paymentTerms = "Net 30 Days",
                    outstanding = 310000.0,
                    rating = 4.8,
                    notes = "Overdue by 8 days! High priority payment reminder needed. Primary supplier of Pantocid, Rosuvas & Volibo.",
                    status = "Active"
                )
            )
            dao.insertSuppliers(sampleSuppliers)

            val sampleRetailers = listOf(
                Retailer(
                    name = "ALEXTER PHARMACY",
                    gstin = "19CPZPA8994P1ZC",
                    drugLicenseNo = "WB/PGS/BIO/W/708325",
                    panNo = "CPZPA8994P",
                    phone = "6289643928",
                    address = "GOURANGATALA, BUDGE BUDGE, SOUTH 24 PGS",
                    pincode = "700138",
                    bcdaNo = "24S/4648",
                    contactPerson = "MR. S. MONDAL",
                    verificationStatus = "VERIFIED_AI",
                    verifiedSource = "DRUG LICENCE & GST PORTAL",
                    outstanding = 0.0
                ),
                Retailer(
                    name = "GETWELL CHEMIST AND DRUGGIST PVT LTD",
                    gstin = "19AABCC99671R1ZM",
                    drugLicenseNo = "WB/KOL/20B/48190",
                    panNo = "AABCC9967R",
                    phone = "7278114988",
                    address = "63 RASH BEHARI AVENUE, KOLKATA",
                    pincode = "700026",
                    bcdaNo = "KOL/1102",
                    contactPerson = "DR. S. K. ROY",
                    verificationStatus = "VERIFIED_AI",
                    verifiedSource = "STATE DRUG CONTROL & GSTN",
                    outstanding = 0.0
                ),
                Retailer(
                    name = "APOLLO PHARMACY BUDGE BUDGE",
                    gstin = "19AAACA2101F1ZX",
                    drugLicenseNo = "WB/PGS/21B/66120",
                    panNo = "AAACA2101F",
                    phone = "9830123456",
                    address = "BUDGE BUDGE STATION ROAD, KOLKATA",
                    pincode = "700137",
                    bcdaNo = "24S/9921",
                    contactPerson = "A. BANERJEE",
                    verificationStatus = "VERIFIED_AI",
                    verifiedSource = "DRUG LICENCE PORTAL",
                    outstanding = 1250.0
                ),
                Retailer(
                    name = "MEDPLUS HEALTH SERVICES",
                    gstin = "19AAGCM8890K1ZY",
                    drugLicenseNo = "WB/HOW/20B/99210",
                    panNo = "AAGCM8890K",
                    phone = "9831987654",
                    address = "G.T. ROAD, SHIBPUR, HOWRAH",
                    pincode = "711101",
                    bcdaNo = "HOW/3041",
                    contactPerson = "P. DAS",
                    verificationStatus = "VERIFIED_AI",
                    verifiedSource = "GST PORTAL & PAN",
                    outstanding = 0.0
                )
            )
            dao.insertRetailers(sampleRetailers)

            val sampleItems = listOf(
                com.example.data.db.SaleInvoiceItem(sr = 1, description = "ACEMIZ PLUS", hsn = "3004", mfg = "LUPI", qty = 20, unit = "10 TAB", batch = "AT003026", expDt = "12/27", mrp = 135.75, rate = 16.80, discountPercent = 0.0, taxable = 336.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 352.80),
                com.example.data.db.SaleInvoiceItem(sr = 2, description = "ACEMIZ S", hsn = "3004", mfg = "LUPI", qty = 20, unit = "10 TAB", batch = "AT-006626", expDt = "01/28", mrp = 130.92, rate = 26.75, discountPercent = 0.0, taxable = 535.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 561.76),
                com.example.data.db.SaleInvoiceItem(sr = 3, description = "ASCODEX LS", hsn = "3004", mfg = "G M", qty = 6, unit = "SYP", batch = "P2EEY021", expDt = "11/27", mrp = 144.85, rate = 39.29, discountPercent = 0.0, taxable = 235.74, cgstPercent = 2.5, sgstPercent = 2.5, amount = 247.52),
                com.example.data.db.SaleInvoiceItem(sr = 4, description = "CLOBETA-GM", hsn = "3004", mfg = "LABO", qty = 10, unit = "CREAM", batch = "QC062", expDt = "02/28", mrp = 89.10, rate = 11.00, discountPercent = 0.0, taxable = 110.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 115.50),
                com.example.data.db.SaleInvoiceItem(sr = 5, description = "MUPICIP OINT", hsn = "3004", mfg = "CIPL", qty = 10, unit = "5G OINT", batch = "026M3026", expDt = "06/28", mrp = 109.00, rate = 31.00, discountPercent = 0.0, taxable = 310.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 325.50),
                com.example.data.db.SaleInvoiceItem(sr = 6, description = "OFLOTAS OZ TAB", hsn = "3004", mfg = "INTE", qty = 20, unit = "10'S", batch = "IPL26080", expDt = "12/27", mrp = 145.31, rate = 19.70, discountPercent = 0.0, taxable = 394.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 413.70),
                com.example.data.db.SaleInvoiceItem(sr = 7, description = "PARACIP-650", hsn = "3004", mfg = "CIPL", qty = 40, unit = "10'S", batch = "ICHT6293", expDt = "04/29", mrp = 32.28, rate = 13.00, discountPercent = 0.0, taxable = 520.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 546.00)
            )
            val itemsJson = kotlinx.serialization.json.Json.encodeToString(kotlinx.serialization.builtins.ListSerializer(com.example.data.db.SaleInvoiceItem.serializer()), sampleItems)

            dao.insertInvoice(
                Invoice(
                    invoiceNo = "WH-314",
                    retailerId = 1,
                    retailerName = "GETWELL CHEMIST AND DRUGGIST PVT LTD",
                    customerAddress = "63 RASH BEHARI AVENUE KOLKATA",
                    customerPhone = "7278114988",
                    customerGstin = "19AABCC99671R1ZM",
                    customerBcdaNo = "24S/4648",
                    date = System.currentTimeMillis(),
                    totalAmount = 2563.00,
                    totalGst = 122.04,
                    grossAmount = 2440.74,
                    discountAmount = 0.0,
                    cgstAmount = 61.02,
                    sgstAmount = 61.02,
                    roundOff = 0.22,
                    paymentMode = "CASH",
                    status = "Paid",
                    itemsJson = itemsJson
                )
            )

            // Seed Past Purchase Invoices for Instant Purchase Return Testing
            val lupinPurchaseItems = listOf(
                PurchaseItem(name = "ACEMIZ PLUS", manufacturer = "LUPIN", batch = "AT003026", expiry = "12/2027", qty = 150, purchaseRate = 14.50, mrp = 135.75, gstRate = 5.0),
                PurchaseItem(name = "ACEMIZ S", manufacturer = "LUPIN", batch = "AT-006626", expiry = "01/2028", qty = 120, purchaseRate = 22.00, mrp = 130.92, gstRate = 5.0)
            )
            val lupinJson = Json.encodeToString(ListSerializer(PurchaseItem.serializer()), lupinPurchaseItems)
            dao.insertPurchaseInvoice(
                PurchaseInvoice(
                    purchaseBillNo = "PUR-2026-901",
                    supplierId = 1,
                    supplierName = "LUPIN PHARMACEUTICALS DISTRIBUTORS",
                    supplierGstin = "19AAACL2834P1Z4",
                    supplierPhone = "9830112233",
                    date = System.currentTimeMillis() - 7 * 86400000L, // 7 days ago
                    totalAmount = 5055.75,
                    totalGst = 240.75,
                    itemsJson = lupinJson,
                    status = "Received"
                )
            )

            val glenmarkPurchaseItems = listOf(
                PurchaseItem(name = "ASCODEX LS", manufacturer = "GLENMARK", batch = "P2EEY021", expiry = "11/2027", qty = 80, purchaseRate = 34.00, mrp = 144.85, gstRate = 5.0),
                PurchaseItem(name = "CLOBETA-GM", manufacturer = "LABORATE", batch = "QC062", expiry = "02/2028", qty = 200, purchaseRate = 9.50, mrp = 89.10, gstRate = 5.0)
            )
            val glenmarkJson = Json.encodeToString(ListSerializer(PurchaseItem.serializer()), glenmarkPurchaseItems)
            dao.insertPurchaseInvoice(
                PurchaseInvoice(
                    purchaseBillNo = "PUR-2026-874",
                    supplierId = 2,
                    supplierName = "GLENMARK PHARMA DEPOT WB",
                    supplierGstin = "19AABCG4412M1ZF",
                    supplierPhone = "9830223344",
                    date = System.currentTimeMillis() - 14 * 86400000L, // 14 days ago
                    totalAmount = 4851.00,
                    totalGst = 231.00,
                    itemsJson = glenmarkJson,
                    status = "Received"
                )
            )

            val ciplaPurchaseItems = listOf(
                PurchaseItem(name = "MUPICIP OINT", manufacturer = "CIPLA", batch = "026M3026", expiry = "06/2028", qty = 100, purchaseRate = 26.00, mrp = 109.00, gstRate = 5.0),
                PurchaseItem(name = "PARACIP-650", manufacturer = "CIPLA", batch = "ICHT6293", expiry = "04/2029", qty = 300, purchaseRate = 10.50, mrp = 32.28, gstRate = 5.0)
            )
            val ciplaJson = Json.encodeToString(ListSerializer(PurchaseItem.serializer()), ciplaPurchaseItems)
            dao.insertPurchaseInvoice(
                PurchaseInvoice(
                    purchaseBillNo = "PUR-2026-620",
                    supplierId = 3,
                    supplierName = "CIPLA WHOLESALE DISTRIBUTORS KOLKATA",
                    supplierGstin = "19AAACC0128D1ZQ",
                    supplierPhone = "9830334455",
                    date = System.currentTimeMillis() - 21 * 86400000L, // 21 days ago
                    totalAmount = 6037.50,
                    totalGst = 287.50,
                    itemsJson = ciplaJson,
                    status = "Received"
                )
            )
        }

        // Seed Sample Advance Party Orders if empty
        val existingOrders = dao.getAllPartyOrdersSync()
        if (existingOrders.isEmpty()) {
            val sampleItems1 = listOf(
                PartyOrderItem(
                    medicineId = 1,
                    name = "AUGMENTIN-625 DUO",
                    genericName = "Amoxycillin + Clavulanic Acid",
                    manufacturer = "GSK",
                    batch = "AUG8821",
                    expiry = "11/2028",
                    orderedQty = 30,
                    freeQty = 3,
                    unit = "10'S",
                    mrp = 223.40,
                    rate = 175.50,
                    discountPercent = 2.0,
                    gstPercent = 12.0,
                    taxableAmount = 5159.70,
                    cgstAmount = 309.58,
                    sgstAmount = 309.58,
                    totalAmount = 5778.86,
                    availableStockQty = 120
                ),
                PartyOrderItem(
                    medicineId = 2,
                    name = "PAN-D CAPSULE",
                    genericName = "Pantoprazole + Domperidone",
                    manufacturer = "ALKEM",
                    batch = "PND4490",
                    expiry = "08/2028",
                    orderedQty = 50,
                    freeQty = 5,
                    unit = "15'S",
                    mrp = 199.00,
                    rate = 142.00,
                    discountPercent = 0.0,
                    gstPercent = 12.0,
                    taxableAmount = 7100.00,
                    cgstAmount = 426.00,
                    sgstAmount = 426.00,
                    totalAmount = 7952.00,
                    availableStockQty = 200
                )
            )
            val jsonItems1 = Json.encodeToString(ListSerializer(PartyOrderItem.serializer()), sampleItems1)
            dao.insertPartyOrder(
                PartyOrder(
                    orderNo = "APO-2026-0827-01",
                    retailerId = 1,
                    retailerName = "ROY MEDICAL STORE (BUDGE BUDGE)",
                    retailerPhone = "9830123456",
                    retailerGstin = "19AABCR1234F1ZP",
                    retailerAddress = "Budge Budge Station Road, Budge Budge, Kolkata - 700137",
                    retailerBcdaNo = "BCDA-WB-S24P-8891",
                    orderDate = System.currentTimeMillis() - 3600000L * 3,
                    deliveryTargetDate = System.currentTimeMillis() + 3600000L * 4,
                    deliveryTimeSlot = "Morning (10:00 AM - 1:00 PM)",
                    priority = "URGENT",
                    bookingSource = "AI_VOICE",
                    status = "BOOKED",
                    itemsJson = jsonItems1,
                    subtotalTaxable = 12259.70,
                    totalGst = 1471.16,
                    discountAmount = 105.30,
                    roundOff = 0.14,
                    grandTotal = 13731.00,
                    advancePaidAmount = 3000.00,
                    advancePaymentMode = "UPI",
                    advancePaymentRef = "UPI/983012/66412",
                    balanceDue = 10731.00,
                    notes = "Deliver urgently to station counter before 1 PM. 10+1 scheme applied on Augmentin & Pan-D.",
                    salesRepName = "Subhash Roy (Field Rep)",
                    routeArea = "Budge Budge"
                )
            )

            val sampleItems2 = listOf(
                PartyOrderItem(
                    medicineId = 3,
                    name = "TELMA-40 TABLET",
                    genericName = "Telmisartan 40mg",
                    manufacturer = "GLENMARK",
                    batch = "TLM9912",
                    expiry = "06/2028",
                    orderedQty = 40,
                    freeQty = 0,
                    unit = "15'S",
                    mrp = 145.00,
                    rate = 98.00,
                    discountPercent = 3.0,
                    gstPercent = 12.0,
                    taxableAmount = 3802.40,
                    cgstAmount = 228.14,
                    sgstAmount = 228.14,
                    totalAmount = 4258.68,
                    availableStockQty = 150
                )
            )
            val jsonItems2 = Json.encodeToString(ListSerializer(PartyOrderItem.serializer()), sampleItems2)
            dao.insertPartyOrder(
                PartyOrder(
                    orderNo = "APO-2026-0827-02",
                    retailerId = 2,
                    retailerName = "ALEXTER PHARMACY & SURGICALS",
                    retailerPhone = "9830987654",
                    retailerGstin = "19AABCA9876E1ZQ",
                    retailerAddress = "Achipur Main Road, Budge Budge, Kolkata - 700138",
                    retailerBcdaNo = "BCDA-WB-S24P-4432",
                    orderDate = System.currentTimeMillis() - 7200000L,
                    deliveryTargetDate = System.currentTimeMillis() + 86400000L,
                    deliveryTimeSlot = "Afternoon (2:00 PM - 5:00 PM)",
                    priority = "REGULAR",
                    bookingSource = "AI_OCR_PRESCRIPTION",
                    status = "ALLOCATED",
                    itemsJson = jsonItems2,
                    subtotalTaxable = 3802.40,
                    totalGst = 456.28,
                    discountAmount = 117.60,
                    roundOff = 0.32,
                    grandTotal = 4259.00,
                    advancePaidAmount = 1000.00,
                    advancePaymentMode = "CASH",
                    advancePaymentRef = "CASH-REC-01",
                    balanceDue = 3259.00,
                    notes = "Packed in Box #4. Ready for afternoon delivery van.",
                    salesRepName = "Field Sales Rep",
                    routeArea = "Achipur"
                )
            )
        }

        // Seed Sample Staff Members if empty
        val existingStaff = dao.getAllStaffMembersSync()
        if (existingStaff.isEmpty()) {
            val sampleStaff = listOf(
                com.example.data.db.StaffMember(
                    staffCode = "ADM-001",
                    name = "Subhadeep Roy (Admin)",
                    phone = "9830099881",
                    role = "ADMIN",
                    pin = "9999",
                    monthlySalary = 35000.0,
                    dailyWage = 1200.0,
                    salaryType = "MONTHLY",
                    workingDaysThisMonth = 28,
                    incentivePercent = 0.0,
                    address = "Salt Lake, Sector V, Kolkata"
                ),
                com.example.data.db.StaffMember(
                    staffCode = "PHR-102",
                    name = "Tanmoy Chatterjee",
                    phone = "9831122334",
                    role = "PHARMACIST",
                    pin = "1122",
                    monthlySalary = 22000.0,
                    dailyWage = 750.0,
                    salaryType = "MONTHLY",
                    workingDaysThisMonth = 26,
                    incentivePercent = 1.0,
                    address = "Budge Budge, South 24 Parganas"
                ),
                com.example.data.db.StaffMember(
                    staffCode = "CSH-103",
                    name = "Priyanka Sen",
                    phone = "9832233445",
                    role = "BILLING_CASHIER",
                    pin = "1234",
                    monthlySalary = 16000.0,
                    dailyWage = 550.0,
                    salaryType = "MONTHLY",
                    workingDaysThisMonth = 25,
                    incentivePercent = 0.5,
                    address = "Rash Behari Avenue, Kolkata"
                ),
                com.example.data.db.StaffMember(
                    staffCode = "DLV-104",
                    name = "Bikash Mondal",
                    phone = "9833344556",
                    role = "DELIVERY_EXECUTIVE",
                    pin = "5566",
                    monthlySalary = 13500.0,
                    dailyWage = 480.0,
                    salaryType = "MONTHLY",
                    workingDaysThisMonth = 26,
                    incentivePercent = 1.5,
                    address = "Achipur, Budge Budge"
                )
            )
            dao.insertStaffMembers(sampleStaff)

            // Seed Sample Salary Payments for previous month
            val samplePayments = listOf(
                com.example.data.db.SalaryPayment(
                    staffId = 2,
                    staffName = "Tanmoy Chatterjee",
                    monthYear = "07/2026",
                    baseAmount = 22000.0,
                    bonusIncentive = 1250.0,
                    deductions = 500.0,
                    netPaidAmount = 22750.0,
                    paymentDate = System.currentTimeMillis() - 25 * 86400000L,
                    paymentMode = "BANK_TRANSFER",
                    remarks = "July 2026 Full Settlement",
                    status = "PAID"
                ),
                com.example.data.db.SalaryPayment(
                    staffId = 3,
                    staffName = "Priyanka Sen",
                    monthYear = "07/2026",
                    baseAmount = 16000.0,
                    bonusIncentive = 850.0,
                    deductions = 0.0,
                    netPaidAmount = 16850.0,
                    paymentDate = System.currentTimeMillis() - 25 * 86400000L,
                    paymentMode = "UPI",
                    remarks = "July 2026 Salary via UPI",
                    status = "PAID"
                ),
                com.example.data.db.SalaryPayment(
                    staffId = 4,
                    staffName = "Bikash Mondal",
                    monthYear = "07/2026",
                    baseAmount = 13500.0,
                    bonusIncentive = 1400.0,
                    deductions = 300.0,
                    netPaidAmount = 14600.0,
                    paymentDate = System.currentTimeMillis() - 25 * 86400000L,
                    paymentMode = "CASH",
                    remarks = "July 2026 Cash Disbursal",
                    status = "PAID"
                )
            )
            dao.insertSalaryPayments(samplePayments)
        }
    }

    suspend fun addStaffMember(staff: com.example.data.db.StaffMember): Long = dao.insertStaffMember(staff)
    suspend fun updateStaffAttendance(id: Int, days: Int) = dao.updateStaffAttendance(id, days)
    suspend fun deleteStaffMember(id: Int) = dao.deleteStaffMemberById(id)
    suspend fun getAllStaffMembersDirect(): List<com.example.data.db.StaffMember> = dao.getAllStaffMembersSync()

    suspend fun addSalaryPayment(payment: com.example.data.db.SalaryPayment): Long = dao.insertSalaryPayment(payment)
    suspend fun deleteSalaryPayment(id: Int) = dao.deleteSalaryPaymentById(id)

    suspend fun addPartyOrder(order: PartyOrder): Long = dao.insertPartyOrder(order)

    suspend fun updatePartyOrderStatus(id: Int, status: String, executedInvoiceNo: String = "", executedAt: Long = 0L) {
        dao.updatePartyOrderStatus(id, status, executedInvoiceNo, executedAt)
    }

    suspend fun deletePartyOrder(id: Int) {
        dao.deletePartyOrderById(id)
    }

    suspend fun executePartyOrderToInvoice(partyOrder: PartyOrder): Invoice {
        val items = try {
            Json { ignoreUnknownKeys = true }.decodeFromString(
                ListSerializer(PartyOrderItem.serializer()),
                partyOrder.itemsJson
            )
        } catch (e: Exception) {
            emptyList()
        }

        val saleInvoiceItems = items.mapIndexed { idx, item ->
            SaleInvoiceItem(
                sr = idx + 1,
                description = item.name,
                hsn = "3004",
                mfg = item.manufacturer,
                qty = item.orderedQty,
                freeQty = item.freeQty,
                unit = item.unit,
                batch = item.batch.ifBlank { "B-${System.currentTimeMillis() % 100000}" },
                expDt = item.expiry.ifBlank { "12/2028" },
                mrp = item.mrp,
                rate = item.rate,
                discountPercent = item.discountPercent,
                taxable = item.taxableAmount,
                cgstPercent = item.gstPercent / 2.0,
                sgstPercent = item.gstPercent / 2.0,
                amount = item.totalAmount
            )
        }

        val itemsJson = Json.encodeToString(ListSerializer(SaleInvoiceItem.serializer()), saleInvoiceItems)
        val invoiceNo = "HC/26-27/ORD-${partyOrder.orderNo.takeLast(6)}"

        val invoice = Invoice(
            invoiceNo = invoiceNo,
            retailerId = partyOrder.retailerId,
            retailerName = partyOrder.retailerName,
            customerAddress = partyOrder.retailerAddress,
            customerPhone = partyOrder.retailerPhone,
            customerGstin = partyOrder.retailerGstin,
            customerBcdaNo = partyOrder.retailerBcdaNo,
            date = System.currentTimeMillis(),
            totalAmount = partyOrder.grandTotal,
            totalGst = partyOrder.totalGst,
            grossAmount = partyOrder.subtotalTaxable,
            discountAmount = partyOrder.discountAmount,
            cgstAmount = partyOrder.totalGst / 2.0,
            sgstAmount = partyOrder.totalGst / 2.0,
            roundOff = partyOrder.roundOff,
            paymentMode = if (partyOrder.balanceDue <= 0) "PAID (${partyOrder.advancePaymentMode})" else "CREDIT",
            status = if (partyOrder.balanceDue <= 0) "Paid" else "Due",
            itemsJson = itemsJson
        )

        dao.insertInvoice(invoice)

        // 1. Deduct Stock for all items
        items.forEach { item ->
            val totalDeduct = item.orderedQty + item.freeQty
            dao.deductStock(item.name, item.batch, totalDeduct)
        }

        // 2. Adjust Retailer Ledger
        if (partyOrder.retailerId > 0) {
            if (partyOrder.balanceDue > 0) {
                dao.updateRetailerOutstanding(partyOrder.retailerId, partyOrder.balanceDue)
            }
            // Record Sale Transaction
            dao.insertTransaction(
                LedgerTransaction(
                    type = "Sale",
                    referenceId = partyOrder.retailerId,
                    referenceName = partyOrder.retailerName,
                    amount = partyOrder.grandTotal
                )
            )
            // Record Advance Payment In if any
            if (partyOrder.advancePaidAmount > 0) {
                dao.insertTransaction(
                    LedgerTransaction(
                        type = "Payment In",
                        referenceId = partyOrder.retailerId,
                        referenceName = partyOrder.retailerName,
                        amount = partyOrder.advancePaidAmount
                    )
                )
            }
        }

        // 3. Mark Party Order as EXECUTED
        dao.updatePartyOrderStatus(
            id = partyOrder.id,
            status = "EXECUTED",
            executedInvoiceNo = invoiceNo,
            executedAt = System.currentTimeMillis()
        )

        // 4. Cloud Backup to Firestore
        try {
            FirestoreManager.saveInvoiceToCloud(invoice)
        } catch (e: Exception) {
            Log.w("AppRepository", "Could not sync invoice to cloud: ${e.message}")
        }

        return invoice
    }

    suspend fun saveDeliverySignature(
        invoiceId: Int,
        invoiceNo: String,
        signatureBlob: ByteArray,
        receivedByName: String,
        deliveredAt: Long = System.currentTimeMillis()
    ) {
        dao.updateDeliverySignature(invoiceId, invoiceNo, signatureBlob, receivedByName, deliveredAt)
    }

    suspend fun getInvoiceById(id: Int): Invoice? = dao.getInvoiceById(id)

    suspend fun getInvoiceByNo(invoiceNo: String): Invoice? = dao.getInvoiceByNo(invoiceNo)

    suspend fun exportDatabase(): com.example.data.db.DatabaseBackup {
        return com.example.data.db.DatabaseBackup(
            medicines = dao.getAllMedicinesSync(),
            retailers = dao.getAllRetailersSync(),
            invoices = dao.getAllInvoicesSync(),
            suppliers = dao.getAllSuppliersSync(),
            transactions = dao.getAllTransactionsSync()
        )
    }

    suspend fun importDatabase(backup: com.example.data.db.DatabaseBackup) {
        dao.restoreDatabase(backup)
    }
}
