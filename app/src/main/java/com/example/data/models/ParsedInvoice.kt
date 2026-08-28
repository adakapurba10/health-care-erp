package com.example.data.models

import kotlinx.serialization.Serializable

@Serializable
data class ParsedMedicine(
    val name: String = "",
    val manufacturer: String = "",
    val batch: String = "",
    val expiry: String = "",
    val qty: Int = 0,
    val purchaseRate: Double = 0.0,
    val mrp: Double = 0.0,
    val gstRate: Double = 12.0
)

@Serializable
data class ParsedDictatedSale(
    val retailerName: String = "",
    val totalAmount: Double = 0.0,
    val totalGst: Double = 0.0
)

@Serializable
data class ParsedPackInfo(
    val name: String = "",
    val manufacturer: String = "",
    val batch: String = "",
    val expiry: String = "",
    val mrp: Double = 0.0
)

@Serializable
data class ParsedBarcodeProduct(
    val barcode: String = "",
    val name: String = "",
    val genericComposition: String = "",
    val manufacturer: String = "",
    val packaging: String = "",
    val category: String = "",
    val mrp: Double = 0.0,
    val wholesaleRate: Double = 0.0,
    val purchaseRate: Double = 0.0,
    val gstRate: Double = 12.0,
    val batch: String = "",
    val expiry: String = "",
    val usageDescription: String = "",
    val storageAdvice: String = "",
    val isPrescriptionRequired: Boolean = false
)

@Serializable
data class ParsedInvoice(
    val supplierName: String = "",
    val supplierGstin: String = "",
    val totalAmount: Double = 0.0,
    val totalGst: Double = 0.0,
    val medicines: List<ParsedMedicine> = emptyList()
)

@Serializable
data class SmartPurchaseItem(
    val medicineName: String = "",
    val genericName: String = "",
    val manufacturer: String = "",
    val hsnCode: String = "3004",
    val packaging: String = "10'S",
    val batchNumber: String = "",
    val expiryDate: String = "",
    val quantity: Int = 1,
    val freeQuantity: Int = 0,
    val mrp: Double = 0.0,
    val purchaseRate: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstPercent: Double = 12.0,
    val suggestedWholesaleRate: Double = 0.0,
    val profitMarginPercent: Double = 0.0,
    val isNearExpiry: Boolean = false,
    val rateAlertNote: String = "",
    val confidenceScore: Double = 0.95
)

@Serializable
data class SmartPurchaseAnalysis(
    val invoiceNumber: String = "",
    val invoiceDate: String = "",
    val supplierName: String = "",
    val supplierGstin: String = "",
    val supplierAddress: String = "",
    val supplierPhone: String = "",
    val paymentTerms: String = "Credit 30 Days",
    val subtotalTaxable: Double = 0.0,
    val totalCgst: Double = 0.0,
    val totalSgst: Double = 0.0,
    val totalIgst: Double = 0.0,
    val totalDiscount: Double = 0.0,
    val roundOff: Double = 0.0,
    val grandTotal: Double = 0.0,
    val items: List<SmartPurchaseItem> = emptyList(),
    val fraudRiskAlerts: List<String> = emptyList(),
    val pricingAuditInsights: List<String> = emptyList(),
    val overallAiSummary: String = "",
    val rawOcrText: String = ""
)

@Serializable
data class DirectPurchaseInwardData(
    val medicineName: String = "",
    val genericComposition: String = "",
    val manufacturer: String = "",
    val barcode: String = "",
    val category: String = "Tablets",
    val hsnCode: String = "3004",
    val packaging: String = "10'S",
    val supplierId: Int = 0,
    val supplierName: String = "",
    val supplierGstin: String = "",
    val supplierBillNo: String = "",
    val batchNumber: String = "",
    val expiryDate: String = "",
    val purchaseQuantity: Int = 10,
    val freeQuantity: Int = 0,
    val purchaseRate: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstRate: Double = 12.0,
    val mrp: Double = 0.0,
    val wholesaleRate: Double = 0.0,
    val paymentMode: String = "CREDIT", // "CREDIT", "CASH", "BANK_TRANSFER"
    val isDatabaseMatched: Boolean = false,
    val currentStockBeforeInward: Int = 0,
    val databaseMedicineId: Int = 0
)

@Serializable
data class DirectPurchaseInwardReceipt(
    val purchaseBillNo: String,
    val date: Long = System.currentTimeMillis(),
    val supplierName: String,
    val supplierGstin: String = "",
    val totalItemsCount: Int = 1,
    val totalPhysicalUnits: Int = 0,
    val subtotalTaxable: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val grandTotal: Double = 0.0,
    val paymentMode: String = "CREDIT",
    val items: List<DirectPurchaseInwardData> = emptyList()
)
