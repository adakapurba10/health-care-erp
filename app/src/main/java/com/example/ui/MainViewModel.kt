package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
import com.example.util.UnifiedNotePrintModel
import com.example.data.repository.AppRepository
import com.example.util.CreditNotePrintModel
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.Context
import android.util.Log
import com.example.data.models.*
import com.example.data.partyorder.PartyOrder
import com.example.data.partyorder.PartyOrderItem
import com.example.data.partyorder.AiParsedPartyOrder
import com.example.util.AiPartyOrderParser
import com.example.util.NotificationHelper
import com.google.firebase.firestore.ListenerRegistration
import com.example.service.ProductExpiryScanner
import com.example.service.ExpiryScanReport
import com.example.service.ExpiryAlertItem
import com.example.service.ExpiryUrgency
import com.example.service.ExpiryScanningService
import com.example.service.sync.DatabaseSyncScheduler
import com.example.service.sync.FirestoreDatabaseSyncWorker
import com.example.data.gst.*
import com.example.service.gst.GstReportEngine
import com.example.service.gst.GstExportHelper
import com.example.data.firestore.FirestoreManager

class MainViewModel(private val repository: AppRepository) : ViewModel() {

    private val _expiryDaysThreshold = MutableStateFlow(90)
    val expiryDaysThreshold: StateFlow<Int> = _expiryDaysThreshold

    private val _expiryScanReport = MutableStateFlow<ExpiryScanReport?>(null)
    val expiryScanReport: StateFlow<ExpiryScanReport?> = _expiryScanReport

    private val _isScanningExpiry = MutableStateFlow(false)
    val isScanningExpiry: StateFlow<Boolean> = _isScanningExpiry

    private val _lastExpiryScanTime = MutableStateFlow(0L)
    val lastExpiryScanTime: StateFlow<Long> = _lastExpiryScanTime

    private val _activeExpiryAlertBanner = MutableStateFlow<String?>(null)
    val activeExpiryAlertBanner: StateFlow<String?> = _activeExpiryAlertBanner

    private val _isAutoExpiryAlertEnabled = MutableStateFlow(true)
    val isAutoExpiryAlertEnabled: StateFlow<Boolean> = _isAutoExpiryAlertEnabled

    private val _aiExpiryAdvice = MutableStateFlow<String?>(null)
    val aiExpiryAdvice: StateFlow<String?> = _aiExpiryAdvice

    private val _isGeneratingAiExpiryAdvice = MutableStateFlow(false)
    val isGeneratingAiExpiryAdvice: StateFlow<Boolean> = _isGeneratingAiExpiryAdvice

    init {
        viewModelScope.launch {
            try {
                repository.seedInitialHealthcareDataIfEmpty()
                // Run an initial scan to populate report
                runExpiryDatabaseScan(context = null, triggerPush = false)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error seeding data / initial scan: ${e.message}")
            }
        }
    }

    val medicines: StateFlow<List<Medicine>> = repository.medicines.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val nearExpiryMedicines: StateFlow<List<Medicine>> = repository.medicines.map { list ->
        val report = ProductExpiryScanner.scanProducts(list, _expiryDaysThreshold.value)
        _expiryScanReport.value = report
        if (report.totalAtRiskCount > 0) {
            _activeExpiryAlertBanner.value = "⚠️ ${report.expiredCount} Expired, ${report.totalAtRiskCount - report.expiredCount} Near-Expiry (Risk: ₹${String.format(Locale.US, "%.2f", report.totalPurchaseValueAtRisk)})"
        }
        report.alertItems.map { it.medicine }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private fun isNearExpiry(expiry: String): Boolean {
        val date = ProductExpiryScanner.parseExpiryDate(expiry) ?: return false
        val days = ProductExpiryScanner.calculateDaysRemaining(date)
        return days <= _expiryDaysThreshold.value
    }

    val retailers: StateFlow<List<Retailer>> = repository.retailers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
    
    val invoices: StateFlow<List<Invoice>> = repository.invoices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
    
    val suppliers: StateFlow<List<Supplier>> = repository.suppliers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
    
    val transactions: StateFlow<List<LedgerTransaction>> = repository.transactions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val purchaseInvoices: StateFlow<List<PurchaseInvoice>> = repository.purchaseInvoices.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val purchaseReturns: StateFlow<List<PurchaseReturn>> = repository.purchaseReturns.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val creditDebitNotes: StateFlow<List<CreditDebitNote>> = repository.creditDebitNotes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val staffMembers: StateFlow<List<com.example.data.db.StaffMember>> = repository.staffMembers.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val salaryPayments: StateFlow<List<com.example.data.db.SalaryPayment>> = repository.salaryPayments.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val totalPurchaseReturns: StateFlow<Double?> = repository.totalPurchaseReturns.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )
    
    val stockValue: StateFlow<Double?> = repository.stockValue.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )
    
    val totalOutstanding: StateFlow<Double?> = repository.totalOutstanding.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )
    
    val totalSales: StateFlow<Double?> = repository.totalSales.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    val totalSupplierPayable: StateFlow<Double?> = repository.totalSupplierPayable.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    val totalSupplierCreditLimit: StateFlow<Double?> = repository.totalSupplierCreditLimit.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0.0
    )

    val partyOrders: StateFlow<List<PartyOrder>> = repository.partyOrders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val pendingPartyOrdersCount: StateFlow<Int> = repository.pendingPartyOrdersCount.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    private val _isProcessingPartyOrder = MutableStateFlow(false)
    val isProcessingPartyOrder: StateFlow<Boolean> = _isProcessingPartyOrder

    private val _parsedPartyOrderDraft = MutableStateFlow<AiParsedPartyOrder?>(null)
    val parsedPartyOrderDraft: StateFlow<AiParsedPartyOrder?> = _parsedPartyOrderDraft

    private val _lowStockThreshold = MutableStateFlow(10)
    val lowStockThreshold: StateFlow<Int> = _lowStockThreshold
    
    private val _isDarkMode = MutableStateFlow<Boolean?>(null)
    val isDarkMode: StateFlow<Boolean?> = _isDarkMode

    fun toggleDarkMode(isDark: Boolean) {
        _isDarkMode.value = isDark
    }

    private val _isProcessingBill = MutableStateFlow(false)
    val isProcessingBill: StateFlow<Boolean> = _isProcessingBill

    private val _pendingInvoice = MutableStateFlow<ParsedInvoice?>(null)
    val pendingInvoice: StateFlow<ParsedInvoice?> = _pendingInvoice

    fun uploadPurchaseBill(base64Data: String, mimeType: String = "image/jpeg") {
        viewModelScope.launch {
            _isProcessingBill.value = true
            try {
                val jsonResult = repository.parseDocumentForInventory(base64Data, mimeType)
                
                // Remove potential markdown formatting (```json ... ```)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                
                val parsedInvoice = Json { ignoreUnknownKeys = true }.decodeFromString<ParsedInvoice>(cleanJson)
                
                // Basic check for empty or completely invalid return
                if (parsedInvoice.medicines.isEmpty()) {
                    Log.e("PurchaseBill", "No medicines parsed")
                } else {
                    _pendingInvoice.value = parsedInvoice
                }
            } catch (e: Exception) {
                Log.e("PurchaseBill", "Error parsing invoice: ${e.message}")
            } finally {
                _isProcessingBill.value = false
            }
        }
    }

    private val _isAnalyzingPurchase = MutableStateFlow(false)
    val isAnalyzingPurchase: StateFlow<Boolean> = _isAnalyzingPurchase

    private val _smartPurchaseAnalysis = MutableStateFlow<SmartPurchaseAnalysis?>(null)
    val smartPurchaseAnalysis: StateFlow<SmartPurchaseAnalysis?> = _smartPurchaseAnalysis

    fun processSmartPurchaseBill(
        base64Data: String,
        mimeType: String = "image/jpeg",
        userPrompt: String = "",
        onSuccess: (SmartPurchaseAnalysis) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isAnalyzingPurchase.value = true
            try {
                val jsonResult = repository.analyzeSmartPurchaseInvoice(
                    base64Data = base64Data,
                    mimeType = mimeType,
                    userPrompt = userPrompt
                )
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val parsed = Json { ignoreUnknownKeys = true }.decodeFromString<SmartPurchaseAnalysis>(cleanJson)
                _smartPurchaseAnalysis.value = parsed
                onSuccess(parsed)
            } catch (e: Exception) {
                Log.e("SmartPurchase", "Error analyzing purchase invoice: ${e.message}", e)
                onError(e.message ?: "Failed to analyze purchase document with AI")
            } finally {
                _isAnalyzingPurchase.value = false
            }
        }
    }

    fun saveSmartPurchaseToInventory(
        analysis: SmartPurchaseAnalysis,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                // Auto-save supplier to Retailers / Distributors table if GSTIN/name present
                if (analysis.supplierName.isNotBlank()) {
                    val existingRetailers = repository.getAllRetailersSync()
                    val match = existingRetailers.find { 
                        it.gstin.equals(analysis.supplierGstin, ignoreCase = true) || 
                        it.name.equals(analysis.supplierName, ignoreCase = true) 
                    }
                    if (match == null) {
                        repository.addRetailer(
                            Retailer(
                                name = analysis.supplierName,
                                gstin = analysis.supplierGstin.ifBlank { "Unregistered" },
                                phone = analysis.supplierPhone.ifBlank { "9876543210" },
                                outstanding = 0.0
                            )
                        )
                    }
                }

                // Also save supplier to suppliers table
                if (analysis.supplierName.isNotBlank()) {
                    val existingSuppliers = repository.getAllSuppliersSync()
                    val supMatch = existingSuppliers.find {
                        it.name.equals(analysis.supplierName, ignoreCase = true) ||
                        (it.gstin.isNotBlank() && it.gstin.equals(analysis.supplierGstin, ignoreCase = true))
                    }
                    if (supMatch == null) {
                        repository.addSupplier(
                            Supplier(
                                name = analysis.supplierName,
                                phone = analysis.supplierPhone.ifBlank { "9876543210" },
                                gstin = analysis.supplierGstin.ifBlank { "Unregistered" },
                                outstanding = analysis.grandTotal
                            )
                        )
                    } else {
                        repository.updateSupplierOutstanding(supMatch.id, analysis.grandTotal)
                    }
                }

                // Add or update every item in inventory stock
                analysis.items.forEach { item ->
                    val existing = repository.getMedicineByNameAndBatch(item.medicineName, item.batchNumber)
                    val totalQty = item.quantity + item.freeQuantity
                    if (existing != null) {
                        val updated = existing.copy(
                            manufacturer = if (item.manufacturer.isNotBlank()) item.manufacturer else existing.manufacturer,
                            mrp = if (item.mrp > 0.0) item.mrp else existing.mrp,
                            wholesaleRate = if (item.suggestedWholesaleRate > 0.0) item.suggestedWholesaleRate else (item.purchaseRate * 1.10),
                            purchaseRate = if (item.purchaseRate > 0.0) item.purchaseRate else existing.purchaseRate,
                            stockQty = existing.stockQty + totalQty,
                            expiry = if (item.expiryDate.isNotBlank()) item.expiryDate else existing.expiry,
                            composition = if (item.genericName.isNotBlank()) item.genericName else existing.composition,
                            category = if (item.packaging.isNotBlank()) item.packaging else existing.category,
                            gstRate = if (item.gstPercent > 0.0) item.gstPercent else existing.gstRate
                        )
                        repository.addMedicine(updated)
                    } else {
                        val newMed = Medicine(
                            name = item.medicineName.ifBlank { "Item ${System.currentTimeMillis() % 1000}" },
                            manufacturer = item.manufacturer.ifBlank { "Pharma Standard" },
                            batch = item.batchNumber.ifBlank { "B-${System.currentTimeMillis() % 100000}" },
                            expiry = item.expiryDate.ifBlank { "12/2027" },
                            purchaseRate = item.purchaseRate,
                            wholesaleRate = if (item.suggestedWholesaleRate > 0.0) item.suggestedWholesaleRate else (item.purchaseRate * 1.10),
                            mrp = if (item.mrp > 0.0) item.mrp else (item.purchaseRate * 1.25),
                            stockQty = totalQty,
                            gstRate = if (item.gstPercent > 0.0) item.gstPercent else 12.0,
                            composition = item.genericName,
                            category = item.packaging
                        )
                        repository.addMedicine(newMed)
                    }
                }
                _smartPurchaseAnalysis.value = null
                onSuccess()
            } catch (e: Exception) {
                Log.e("SmartPurchaseSave", "Error saving stock: ${e.message}", e)
                onError(e.message ?: "Failed to save purchase bill items into inventory")
            }
        }
    }

    fun clearSmartPurchaseAnalysis() {
        _smartPurchaseAnalysis.value = null
    }

    private val _isScanningPack = MutableStateFlow(false)
    val isScanningPack: StateFlow<Boolean> = _isScanningPack

    fun scanProductPack(
        base64Image: String,
        onSuccess: (ParsedPackInfo) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isScanningPack.value = true
            try {
                val jsonResult = repository.parsePhysicalMedicinePack(base64Image)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val parsedPack = Json { ignoreUnknownKeys = true }.decodeFromString<ParsedPackInfo>(cleanJson)
                onSuccess(parsedPack)
            } catch (e: Exception) {
                Log.e("PackScan", "Error scanning pack: ${e.message}")
                onError(e.message ?: "Failed to scan medicine pack")
            } finally {
                _isScanningPack.value = false
            }
        }
    }

    fun updateMedicine(medicine: Medicine) {
        viewModelScope.launch {
            repository.addMedicine(medicine)
        }
    }

    fun seedAllMasterMedicinesIntoStock(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val existing = repository.getAllMedicinesDirect()
                val existingNames = existing.map { it.name.trim().uppercase() }.toSet()
                
                val newMedicines = com.example.data.models.MasterMedicineCatalog.allMasterMedicines.filter {
                    !existingNames.contains(it.name.trim().uppercase())
                }.mapIndexed { _, item ->
                    Medicine(
                        name = item.name,
                        manufacturer = item.manufacturer,
                        batch = item.defaultBatch.ifBlank { "B-${(1000..9999).random()}" },
                        expiry = item.defaultExpiry,
                        purchaseRate = item.purchaseRate,
                        wholesaleRate = item.wholesaleRate,
                        mrp = item.standardMrp,
                        stockQty = item.defaultStock,
                        gstRate = item.gstRate,
                        barcode = item.barcode,
                        composition = item.genericName,
                        category = item.category
                    )
                }
                if (newMedicines.isNotEmpty()) {
                    repository.insertMedicines(newMedicines)
                }
                onDone(newMedicines.size)
            } catch (e: Exception) {
                Log.e("MasterCatalogSync", "Error syncing master medicines: ${e.message}")
                onDone(0)
            }
        }
    }

    private val _scannedBarcodeProduct = MutableStateFlow<ParsedBarcodeProduct?>(null)
    val scannedBarcodeProduct: StateFlow<ParsedBarcodeProduct?> = _scannedBarcodeProduct

    private val _isScanningBarcode = MutableStateFlow(false)
    val isScanningBarcode: StateFlow<Boolean> = _isScanningBarcode

    // Dedicated Barcode & Direct Purchase Inward Entry State
    private val _activeScannedInwardProduct = MutableStateFlow<DirectPurchaseInwardData?>(null)
    val activeScannedInwardProduct: StateFlow<DirectPurchaseInwardData?> = _activeScannedInwardProduct

    private val _isResolvingInward = MutableStateFlow(false)
    val isResolvingInward: StateFlow<Boolean> = _isResolvingInward

    private val _consignmentBatchItems = MutableStateFlow<List<DirectPurchaseInwardData>>(emptyList())
    val consignmentBatchItems: StateFlow<List<DirectPurchaseInwardData>> = _consignmentBatchItems

    private val _recentPurchaseInwards = MutableStateFlow<List<DirectPurchaseInwardReceipt>>(emptyList())
    val recentPurchaseInwards: StateFlow<List<DirectPurchaseInwardReceipt>> = _recentPurchaseInwards

    private val _lastCompletedInwardReceipt = MutableStateFlow<DirectPurchaseInwardReceipt?>(null)
    val lastCompletedInwardReceipt: StateFlow<DirectPurchaseInwardReceipt?> = _lastCompletedInwardReceipt

    /**
     * Resolves a company barcode or product name for direct purchase entry.
     * Checks local Room DB first, and falls back to AI pharmaceutical master.
     */
    fun resolveCompanyBarcodeForPurchaseEntry(
        barcodeQuery: String,
        onResult: (DirectPurchaseInwardData) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val cleanQuery = barcodeQuery.trim()
        if (cleanQuery.isBlank()) {
            onError("Barcode or search query cannot be empty")
            return
        }

        viewModelScope.launch {
            _isResolvingInward.value = true
            try {
                // 1. First check local database
                val localMed = repository.findMedicineByBarcodeOrName(cleanQuery, cleanQuery)
                if (localMed != null) {
                    val inwardData = DirectPurchaseInwardData(
                        medicineName = localMed.name,
                        genericComposition = localMed.composition,
                        manufacturer = localMed.manufacturer,
                        barcode = if (localMed.barcode.isNotBlank()) localMed.barcode else cleanQuery,
                        category = if (localMed.category.isNotBlank()) localMed.category else "Tablets",
                        hsnCode = "3004",
                        packaging = "10'S",
                        supplierName = "Primary Wholesale Distributor",
                        supplierBillNo = "PUR-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(java.util.Date()),
                        batchNumber = localMed.batch.ifBlank { "B-" + (System.currentTimeMillis() % 100000) },
                        expiryDate = localMed.expiry.ifBlank { "12/2028" },
                        purchaseQuantity = 10,
                        freeQuantity = 0,
                        purchaseRate = if (localMed.purchaseRate > 0) localMed.purchaseRate else (localMed.mrp * 0.70),
                        discountPercent = 0.0,
                        gstRate = if (localMed.gstRate > 0) localMed.gstRate else 12.0,
                        mrp = localMed.mrp,
                        wholesaleRate = if (localMed.wholesaleRate > 0) localMed.wholesaleRate else (localMed.mrp * 0.85),
                        paymentMode = "CREDIT",
                        isDatabaseMatched = true,
                        currentStockBeforeInward = localMed.stockQty,
                        databaseMedicineId = localMed.id
                    )
                    _activeScannedInwardProduct.value = inwardData
                    onResult(inwardData)
                    return@launch
                }

                // 2. Check Master Pharmaceutical Catalog (Instant offline match)
                val masterMatch = com.example.data.models.MasterMedicineCatalog.searchMasterMedicines(cleanQuery).firstOrNull()
                if (masterMatch != null) {
                    val inwardData = DirectPurchaseInwardData(
                        medicineName = masterMatch.name,
                        genericComposition = masterMatch.genericName,
                        manufacturer = masterMatch.manufacturer,
                        barcode = masterMatch.barcode.ifBlank { cleanQuery },
                        category = masterMatch.category,
                        hsnCode = "3004",
                        packaging = masterMatch.packaging,
                        supplierName = "${masterMatch.manufacturer} Eastern Depot",
                        supplierBillNo = "PUR-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(java.util.Date()),
                        batchNumber = masterMatch.defaultBatch.ifBlank { "BT-" + (System.currentTimeMillis() % 100000) },
                        expiryDate = masterMatch.defaultExpiry.ifBlank { "12/2028" },
                        purchaseQuantity = 10,
                        freeQuantity = 0,
                        purchaseRate = masterMatch.purchaseRate,
                        discountPercent = 0.0,
                        gstRate = masterMatch.gstRate,
                        mrp = masterMatch.standardMrp,
                        wholesaleRate = masterMatch.wholesaleRate,
                        paymentMode = "CREDIT",
                        isDatabaseMatched = true,
                        currentStockBeforeInward = 0,
                        databaseMedicineId = 0
                    )
                    _activeScannedInwardProduct.value = inwardData
                    onResult(inwardData)
                    return@launch
                }

                // 3. Fallback: Fetch from AI Pharmaceutical Master
                val jsonResult = repository.lookupProductByBarcodeOrCode(cleanQuery)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val parsed = Json { ignoreUnknownKeys = true }.decodeFromString<ParsedBarcodeProduct>(cleanJson)

                val inwardData = DirectPurchaseInwardData(
                    medicineName = parsed.name.ifBlank { "Product ($cleanQuery)" },
                    genericComposition = parsed.genericComposition,
                    manufacturer = parsed.manufacturer.ifBlank { "Pharmaceutical Co." },
                    barcode = parsed.barcode.ifBlank { cleanQuery },
                    category = parsed.category.ifBlank { "Tablets" },
                    hsnCode = "3004",
                    packaging = parsed.packaging.ifBlank { "10'S" },
                    supplierName = "${parsed.manufacturer.ifBlank { "Company" }} Depot / Wholesaler",
                    supplierBillNo = "PUR-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(java.util.Date()),
                    batchNumber = parsed.batch.ifBlank { "BT-" + (System.currentTimeMillis() % 100000) },
                    expiryDate = parsed.expiry.ifBlank { "09/2028" },
                    purchaseQuantity = 10,
                    freeQuantity = 0,
                    purchaseRate = if (parsed.purchaseRate > 0.0) parsed.purchaseRate else if (parsed.mrp > 0) (parsed.mrp * 0.70) else 50.0,
                    discountPercent = 0.0,
                    gstRate = if (parsed.gstRate > 0.0) parsed.gstRate else 12.0,
                    mrp = if (parsed.mrp > 0.0) parsed.mrp else 75.0,
                    wholesaleRate = if (parsed.wholesaleRate > 0.0) parsed.wholesaleRate else if (parsed.mrp > 0) (parsed.mrp * 0.85) else 65.0,
                    paymentMode = "CREDIT",
                    isDatabaseMatched = false,
                    currentStockBeforeInward = 0,
                    databaseMedicineId = 0
                )

                _activeScannedInwardProduct.value = inwardData
                onResult(inwardData)
            } catch (e: Exception) {
                Log.e("CompanyBarcode", "Error resolving barcode for purchase: ${e.message}")
                onError(e.message ?: "Failed to resolve medicine details for barcode $cleanQuery")
            } finally {
                _isResolvingInward.value = false
            }
        }
    }

    /**
     * Resolves medicine packaging or barcode photo from CameraX for direct purchase entry.
     */
    fun resolveCompanyBarcodeFromImage(
        base64Image: String,
        onResult: (DirectPurchaseInwardData) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isResolvingInward.value = true
            try {
                val jsonResult = repository.parseUniversalBarcodeOrProduct(base64Image)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val parsed = Json { ignoreUnknownKeys = true }.decodeFromString<ParsedBarcodeProduct>(cleanJson)

                // Check if barcode or name is in DB
                val localMed = if (parsed.barcode.isNotBlank()) {
                    repository.findMedicineByBarcodeOrName(parsed.barcode, parsed.name)
                } else if (parsed.name.isNotBlank()) {
                    repository.findMedicineByBarcodeOrName(parsed.name, parsed.name)
                } else null

                val isMatched = localMed != null
                val inwardData = DirectPurchaseInwardData(
                    medicineName = if (isMatched) localMed!!.name else parsed.name.ifBlank { "Scanned Medicine" },
                    genericComposition = if (isMatched && localMed!!.composition.isNotBlank()) localMed.composition else parsed.genericComposition,
                    manufacturer = if (isMatched && localMed!!.manufacturer.isNotBlank()) localMed.manufacturer else parsed.manufacturer.ifBlank { "Pharma Co." },
                    barcode = if (parsed.barcode.isNotBlank()) parsed.barcode else if (isMatched) localMed!!.barcode else "",
                    category = if (isMatched && localMed!!.category.isNotBlank()) localMed.category else parsed.category.ifBlank { "Tablets" },
                    hsnCode = "3004",
                    packaging = parsed.packaging.ifBlank { "10'S" },
                    supplierName = "${parsed.manufacturer.ifBlank { "Company" }} Wholesale Agency",
                    supplierBillNo = "PUR-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(java.util.Date()),
                    batchNumber = parsed.batch.ifBlank { if (isMatched) localMed!!.batch else "B-" + (System.currentTimeMillis() % 100000) },
                    expiryDate = parsed.expiry.ifBlank { if (isMatched) localMed!!.expiry else "12/2028" },
                    purchaseQuantity = 10,
                    freeQuantity = 0,
                    purchaseRate = if (parsed.purchaseRate > 0.0) parsed.purchaseRate else if (isMatched) localMed!!.purchaseRate else (parsed.mrp * 0.70),
                    discountPercent = 0.0,
                    gstRate = if (parsed.gstRate > 0.0) parsed.gstRate else if (isMatched) localMed!!.gstRate else 12.0,
                    mrp = if (parsed.mrp > 0.0) parsed.mrp else if (isMatched) localMed!!.mrp else 100.0,
                    wholesaleRate = if (parsed.wholesaleRate > 0.0) parsed.wholesaleRate else if (isMatched) localMed!!.wholesaleRate else (parsed.mrp * 0.85),
                    paymentMode = "CREDIT",
                    isDatabaseMatched = isMatched,
                    currentStockBeforeInward = localMed?.stockQty ?: 0,
                    databaseMedicineId = localMed?.id ?: 0
                )

                _activeScannedInwardProduct.value = inwardData
                onResult(inwardData)
            } catch (e: Exception) {
                Log.e("CompanyBarcodeImage", "Error scanning packaging for purchase: ${e.message}")
                onError(e.message ?: "Failed to scan medicine barcode from camera image")
            } finally {
                _isResolvingInward.value = false
            }
        }
    }

    /**
     * Executes direct purchase inward entry:
     * - Adds or updates stock quantity in Room DB & Cloud Firestore.
     * - Generates PurchaseInvoice record.
     * - Records Supplier Ledger transaction.
     */
    fun saveDirectCompanyPurchaseInward(
        inward: DirectPurchaseInwardData,
        onSuccess: (DirectPurchaseInwardReceipt) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                val totalPhysicalUnits = inward.purchaseQuantity + inward.freeQuantity
                if (totalPhysicalUnits <= 0) {
                    onError("Purchase quantity must be at least 1 unit")
                    return@launch
                }

                val netRate = inward.purchaseRate * (1.0 - (inward.discountPercent.coerceIn(0.0, 100.0) / 100.0))
                val subtotalTaxable = inward.purchaseQuantity * netRate
                val halfGstRate = inward.gstRate / 200.0
                val cgst = subtotalTaxable * halfGstRate
                val sgst = subtotalTaxable * halfGstRate
                val grandTotal = subtotalTaxable + cgst + sgst

                // 1. Update or Insert Medicine in Room DB
                val existingMed = if (inward.databaseMedicineId > 0) {
                    repository.getMedicineById(inward.databaseMedicineId)
                } else if (inward.barcode.isNotBlank()) {
                    repository.getMedicineByBarcode(inward.barcode)
                } else {
                    repository.findMedicineByBarcodeOrName("", inward.medicineName)
                }

                if (existingMed != null) {
                    val updatedMed = existingMed.copy(
                        name = inward.medicineName.ifBlank { existingMed.name },
                        manufacturer = inward.manufacturer.ifBlank { existingMed.manufacturer },
                        composition = inward.genericComposition.ifBlank { existingMed.composition },
                        barcode = if (inward.barcode.isNotBlank()) inward.barcode else existingMed.barcode,
                        category = if (inward.category.isNotBlank()) inward.category else existingMed.category,
                        batch = inward.batchNumber.ifBlank { existingMed.batch },
                        expiry = inward.expiryDate.ifBlank { existingMed.expiry },
                        purchaseRate = if (inward.purchaseRate > 0) inward.purchaseRate else existingMed.purchaseRate,
                        wholesaleRate = if (inward.wholesaleRate > 0) inward.wholesaleRate else existingMed.wholesaleRate,
                        mrp = if (inward.mrp > 0) inward.mrp else existingMed.mrp,
                        gstRate = if (inward.gstRate > 0) inward.gstRate else existingMed.gstRate,
                        stockQty = existingMed.stockQty + totalPhysicalUnits
                    )
                    repository.addMedicine(updatedMed)
                } else {
                    val newMed = Medicine(
                        name = inward.medicineName.ifBlank { "Medicine (${inward.barcode})" },
                        manufacturer = inward.manufacturer.ifBlank { "Generic" },
                        composition = inward.genericComposition,
                        barcode = inward.barcode,
                        category = inward.category.ifBlank { "Tablets" },
                        batch = inward.batchNumber.ifBlank { "B-${System.currentTimeMillis() % 100000}" },
                        expiry = inward.expiryDate.ifBlank { "12/2028" },
                        purchaseRate = inward.purchaseRate,
                        wholesaleRate = inward.wholesaleRate,
                        mrp = inward.mrp,
                        gstRate = inward.gstRate,
                        stockQty = totalPhysicalUnits
                    )
                    repository.addMedicine(newMed)
                }

                // 2. Create Purchase Invoice Record
                val billNo = inward.supplierBillNo.ifBlank {
                    "PUR-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(java.util.Date())
                }
                val purchaseItem = PurchaseItem(
                    name = inward.medicineName,
                    manufacturer = inward.manufacturer,
                    batch = inward.batchNumber,
                    expiry = inward.expiryDate,
                    qty = inward.purchaseQuantity,
                    purchaseRate = inward.purchaseRate,
                    mrp = inward.mrp,
                    gstRate = inward.gstRate
                )
                val itemsJson = Json.encodeToString(ListSerializer(PurchaseItem.serializer()), listOf(purchaseItem))

                repository.addPurchaseInvoice(
                    PurchaseInvoice(
                        purchaseBillNo = billNo,
                        supplierId = inward.supplierId,
                        supplierName = inward.supplierName.ifBlank { "${inward.manufacturer} Depot" },
                        supplierGstin = inward.supplierGstin,
                        supplierPhone = "",
                        date = System.currentTimeMillis(),
                        totalAmount = grandTotal,
                        totalGst = cgst + sgst,
                        itemsJson = itemsJson,
                        status = "Received"
                    )
                )

                // 3. Update Supplier & Ledger
                val supName = inward.supplierName.ifBlank { "${inward.manufacturer} Depot" }
                if (inward.paymentMode == "CREDIT") {
                    val sup = Supplier(name = supName, phone = "", gstin = inward.supplierGstin, outstanding = grandTotal)
                    repository.addSupplier(sup)
                }
                repository.addTransaction(
                    LedgerTransaction(
                        type = "Purchase",
                        referenceId = inward.supplierId,
                        referenceName = supName,
                        amount = grandTotal
                    )
                )

                // 4. Build Receipt
                val receipt = DirectPurchaseInwardReceipt(
                    purchaseBillNo = billNo,
                    supplierName = supName,
                    supplierGstin = inward.supplierGstin,
                    totalItemsCount = 1,
                    totalPhysicalUnits = totalPhysicalUnits,
                    subtotalTaxable = subtotalTaxable,
                    cgstAmount = cgst,
                    sgstAmount = sgst,
                    grandTotal = grandTotal,
                    paymentMode = inward.paymentMode,
                    items = listOf(inward)
                )

                _recentPurchaseInwards.value = listOf(receipt) + _recentPurchaseInwards.value.take(20)
                _lastCompletedInwardReceipt.value = receipt
                _activeScannedInwardProduct.value = null

                onSuccess(receipt)
            } catch (e: Exception) {
                Log.e("DirectPurchaseInward", "Failed to save direct purchase entry: ${e.message}")
                onError(e.message ?: "Failed to process purchase entry")
            }
        }
    }

    fun addConsignmentItem(item: DirectPurchaseInwardData) {
        _consignmentBatchItems.value = _consignmentBatchItems.value + item
    }

    fun removeConsignmentItem(index: Int) {
        val list = _consignmentBatchItems.value.toMutableList()
        if (index in list.indices) {
            list.removeAt(index)
            _consignmentBatchItems.value = list
        }
    }

    fun clearConsignmentBatch() {
        _consignmentBatchItems.value = emptyList()
    }

    fun commitConsignmentBatch(
        supplierName: String,
        supplierBillNo: String,
        supplierGstin: String,
        paymentMode: String,
        onSuccess: (DirectPurchaseInwardReceipt) -> Unit,
        onError: (String) -> Unit
    ) {
        val items = _consignmentBatchItems.value
        if (items.isEmpty()) {
            onError("No scanned items in consignment batch")
            return
        }

        viewModelScope.launch {
            try {
                var totalTaxable = 0.0
                var totalCgst = 0.0
                var totalSgst = 0.0
                var totalUnits = 0

                val purchaseItemsList = mutableListOf<PurchaseItem>()

                for (item in items) {
                    val totalPhysicalUnits = item.purchaseQuantity + item.freeQuantity
                    totalUnits += totalPhysicalUnits

                    val netRate = item.purchaseRate * (1.0 - (item.discountPercent.coerceIn(0.0, 100.0) / 100.0))
                    val taxable = item.purchaseQuantity * netRate
                    val halfGst = item.gstRate / 200.0
                    val cgst = taxable * halfGst
                    val sgst = taxable * halfGst

                    totalTaxable += taxable
                    totalCgst += cgst
                    totalSgst += sgst

                    // Update Stock in DB
                    val existing = if (item.databaseMedicineId > 0) {
                        repository.getMedicineById(item.databaseMedicineId)
                    } else if (item.barcode.isNotBlank()) {
                        repository.getMedicineByBarcode(item.barcode)
                    } else {
                        repository.findMedicineByBarcodeOrName("", item.medicineName)
                    }

                    if (existing != null) {
                        val updated = existing.copy(
                            batch = item.batchNumber.ifBlank { existing.batch },
                            expiry = item.expiryDate.ifBlank { existing.expiry },
                            purchaseRate = if (item.purchaseRate > 0) item.purchaseRate else existing.purchaseRate,
                            wholesaleRate = if (item.wholesaleRate > 0) item.wholesaleRate else existing.wholesaleRate,
                            mrp = if (item.mrp > 0) item.mrp else existing.mrp,
                            gstRate = if (item.gstRate > 0) item.gstRate else existing.gstRate,
                            stockQty = existing.stockQty + totalPhysicalUnits
                        )
                        repository.addMedicine(updated)
                    } else {
                        val newMed = Medicine(
                            name = item.medicineName.ifBlank { "Medicine (${item.barcode})" },
                            manufacturer = item.manufacturer.ifBlank { "Generic" },
                            composition = item.genericComposition,
                            barcode = item.barcode,
                            category = item.category.ifBlank { "Tablets" },
                            batch = item.batchNumber.ifBlank { "B-${System.currentTimeMillis() % 100000}" },
                            expiry = item.expiryDate.ifBlank { "12/2028" },
                            purchaseRate = item.purchaseRate,
                            wholesaleRate = item.wholesaleRate,
                            mrp = item.mrp,
                            gstRate = item.gstRate,
                            stockQty = totalPhysicalUnits
                        )
                        repository.addMedicine(newMed)
                    }

                    purchaseItemsList.add(
                        PurchaseItem(
                            name = item.medicineName,
                            manufacturer = item.manufacturer,
                            batch = item.batchNumber,
                            expiry = item.expiryDate,
                            qty = item.purchaseQuantity,
                            purchaseRate = item.purchaseRate,
                            mrp = item.mrp,
                            gstRate = item.gstRate
                        )
                    )
                }

                val grandTotal = totalTaxable + totalCgst + totalSgst
                val billNo = supplierBillNo.ifBlank {
                    "PUR-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(java.util.Date())
                }

                val pItemsJson = Json.encodeToString(ListSerializer(PurchaseItem.serializer()), purchaseItemsList)
                repository.addPurchaseInvoice(
                    PurchaseInvoice(
                        purchaseBillNo = billNo,
                        supplierId = 0,
                        supplierName = supplierName.ifBlank { "Consignment Supplier" },
                        supplierGstin = supplierGstin,
                        supplierPhone = "",
                        date = System.currentTimeMillis(),
                        totalAmount = grandTotal,
                        totalGst = totalCgst + totalSgst,
                        itemsJson = pItemsJson,
                        status = "Received"
                    )
                )

                if (paymentMode == "CREDIT") {
                    val sup = Supplier(name = supplierName.ifBlank { "Consignment Supplier" }, phone = "", gstin = supplierGstin, outstanding = grandTotal)
                    repository.addSupplier(sup)
                }

                repository.addTransaction(
                    LedgerTransaction(
                        type = "Purchase",
                        referenceId = 0,
                        referenceName = supplierName.ifBlank { "Consignment Supplier" },
                        amount = grandTotal
                    )
                )

                val receipt = DirectPurchaseInwardReceipt(
                    purchaseBillNo = billNo,
                    supplierName = supplierName.ifBlank { "Consignment Supplier" },
                    supplierGstin = supplierGstin,
                    totalItemsCount = items.size,
                    totalPhysicalUnits = totalUnits,
                    subtotalTaxable = totalTaxable,
                    cgstAmount = totalCgst,
                    sgstAmount = totalSgst,
                    grandTotal = grandTotal,
                    paymentMode = paymentMode,
                    items = items
                )

                _recentPurchaseInwards.value = listOf(receipt) + _recentPurchaseInwards.value.take(20)
                _lastCompletedInwardReceipt.value = receipt
                _consignmentBatchItems.value = emptyList()
                _activeScannedInwardProduct.value = null

                onSuccess(receipt)
            } catch (e: Exception) {
                Log.e("ConsignmentCommit", "Error committing consignment: ${e.message}")
                onError(e.message ?: "Failed to commit consignment batch")
            }
        }
    }

    fun clearActiveScannedInwardProduct() {
        _activeScannedInwardProduct.value = null
    }

    fun scanBarcodeImage(
        base64Image: String,
        onSuccess: (ParsedBarcodeProduct) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isScanningBarcode.value = true
            try {
                val jsonResult = repository.parseUniversalBarcodeOrProduct(base64Image)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val product = Json { ignoreUnknownKeys = true }.decodeFromString<ParsedBarcodeProduct>(cleanJson)
                _scannedBarcodeProduct.value = product
                onSuccess(product)
            } catch (e: Exception) {
                Log.e("BarcodeScan", "Error scanning barcode image: ${e.message}")
                onError(e.message ?: "Failed to scan barcode or product packaging")
            } finally {
                _isScanningBarcode.value = false
            }
        }
    }

    fun lookupBarcodeNumber(
        barcodeNumber: String,
        onSuccess: (ParsedBarcodeProduct) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isScanningBarcode.value = true
            try {
                val jsonResult = repository.lookupProductByBarcodeOrCode(barcodeNumber)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val product = Json { ignoreUnknownKeys = true }.decodeFromString<ParsedBarcodeProduct>(cleanJson)
                _scannedBarcodeProduct.value = product
                onSuccess(product)
            } catch (e: Exception) {
                Log.e("BarcodeLookup", "Error looking up barcode: ${e.message}")
                onError(e.message ?: "Failed to resolve product details from barcode")
            } finally {
                _isScanningBarcode.value = false
            }
        }
    }

    fun autoAddOrUpdateBarcodeProduct(
        product: ParsedBarcodeProduct,
        quantity: Int = 10,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                val existing = if (product.barcode.isNotBlank()) {
                    repository.getMedicineByBarcode(product.barcode)
                } else null

                if (existing != null) {
                    val updated = existing.copy(
                        name = if (product.name.isNotBlank()) product.name else existing.name,
                        manufacturer = if (product.manufacturer.isNotBlank()) product.manufacturer else existing.manufacturer,
                        batch = if (product.batch.isNotBlank()) product.batch else existing.batch,
                        expiry = if (product.expiry.isNotBlank()) product.expiry else existing.expiry,
                        mrp = if (product.mrp > 0.0) product.mrp else existing.mrp,
                        wholesaleRate = if (product.wholesaleRate > 0.0) product.wholesaleRate else existing.wholesaleRate,
                        purchaseRate = if (product.purchaseRate > 0.0) product.purchaseRate else existing.purchaseRate,
                        stockQty = existing.stockQty + quantity,
                        composition = if (product.genericComposition.isNotBlank()) product.genericComposition else existing.composition,
                        category = if (product.category.isNotBlank()) product.category else existing.category
                    )
                    repository.addMedicine(updated)
                } else {
                    val newMed = Medicine(
                        name = product.name.ifBlank { "Scanned Product (${product.barcode})" },
                        manufacturer = product.manufacturer.ifBlank { "Generic / Standard" },
                        barcode = product.barcode,
                        composition = product.genericComposition,
                        category = product.category,
                        batch = product.batch.ifBlank { "B-${System.currentTimeMillis() % 100000}" },
                        expiry = product.expiry.ifBlank { "12/2027" },
                        purchaseRate = if (product.purchaseRate > 0.0) product.purchaseRate else (product.mrp * 0.70),
                        wholesaleRate = if (product.wholesaleRate > 0.0) product.wholesaleRate else (product.mrp * 0.80),
                        mrp = if (product.mrp > 0.0) product.mrp else 100.0,
                        stockQty = quantity,
                        gstRate = if (product.gstRate > 0.0) product.gstRate else 12.0
                    )
                    repository.addMedicine(newMed)
                }
                onComplete()
            } catch (e: Exception) {
                Log.e("AutoAdd", "Error saving product: ${e.message}")
            }
        }
    }

    fun clearScannedBarcodeProduct() {
        _scannedBarcodeProduct.value = null
    }

    // ==========================================
    // BATCH QR SUCCESSION SCANNER & BATCH INVENTORY UPDATE ENGINE
    // ==========================================
    private val _batchScannedItems = MutableStateFlow<List<BatchScannedMedicineItem>>(emptyList())
    val batchScannedItems: StateFlow<List<BatchScannedMedicineItem>> = _batchScannedItems

    private val _isBatchProcessing = MutableStateFlow(false)
    val isBatchProcessing: StateFlow<Boolean> = _isBatchProcessing

    private val _autoCommitOnScan = MutableStateFlow(false)
    val autoCommitOnScan: StateFlow<Boolean> = _autoCommitOnScan

    private val _lastBatchSummary = MutableStateFlow<BatchProcessingSummary?>(null)
    val lastBatchSummary: StateFlow<BatchProcessingSummary?> = _lastBatchSummary

    fun toggleAutoCommit(enabled: Boolean) {
        _autoCommitOnScan.value = enabled
    }

    fun processScannedQrPayload(
        payload: String,
        onSuccess: (BatchScannedMedicineItem) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (payload.isBlank()) {
            onError("Scanned code payload is empty")
            return
        }

        viewModelScope.launch {
            try {
                // Parse QR string with intelligent parser (GS1 / Pharma KV / JSON / Barcode)
                val rawItem = com.example.util.PharmaQrParser.parseMedicineQrPayload(payload)
                
                // Match with existing inventory in Room
                val matchedMed = repository.resolveMedicineForBatchScan(rawItem)
                val finalItem = if (matchedMed != null) {
                    rawItem.copy(
                        medicineName = if (rawItem.medicineName.isNotBlank()) rawItem.medicineName else matchedMed.name,
                        manufacturer = if (rawItem.manufacturer.isNotBlank()) rawItem.manufacturer else matchedMed.manufacturer,
                        isDatabaseMatched = true,
                        matchedMedicineId = matchedMed.id,
                        matchedMedicineName = matchedMed.name,
                        existingInventoryBatch = matchedMed.batch,
                        existingInventoryExpiry = matchedMed.expiry,
                        existingInventoryStock = matchedMed.stockQty,
                        mrp = if (rawItem.mrp > 0) rawItem.mrp else matchedMed.mrp,
                        purchaseRate = if (rawItem.purchaseRate > 0) rawItem.purchaseRate else matchedMed.purchaseRate,
                        wholesaleRate = if (rawItem.wholesaleRate > 0) rawItem.wholesaleRate else matchedMed.wholesaleRate,
                        statusMessage = "Matched existing stock (${matchedMed.name} • Current: ${matchedMed.batch}, Exp: ${matchedMed.expiry})"
                    )
                } else {
                    rawItem.copy(
                        isDatabaseMatched = false,
                        statusMessage = "New Medicine/Batch will be added to inventory"
                    )
                }

                // If auto-commit is enabled, commit directly to inventory
                if (_autoCommitOnScan.value) {
                    repository.commitBatchScannedItems(listOf(finalItem), BatchCommitStrategy.UPDATE_EXISTING_RECORD)
                    val appliedItem = finalItem.copy(status = BatchUpdateStatus.AUTO_APPLIED, statusMessage = "Updated & committed to inventory!")
                    _batchScannedItems.value = listOf(appliedItem) + _batchScannedItems.value
                    onSuccess(appliedItem)
                } else {
                    _batchScannedItems.value = listOf(finalItem) + _batchScannedItems.value
                    onSuccess(finalItem)
                }
            } catch (e: Exception) {
                Log.e("BatchScan", "Error processing QR payload: ${e.message}", e)
                onError(e.message ?: "Failed to process QR code")
            }
        }
    }

    fun processMultiLineOrPastedPayloads(
        text: String,
        onSuccess: (Int) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                _isBatchProcessing.value = true
                val lines = text.split("\n").map { it.trim() }.filter { it.isNotBlank() }
                if (lines.isEmpty()) {
                    onError("No QR codes or payloads found in input")
                    return@launch
                }

                val newItems = mutableListOf<BatchScannedMedicineItem>()
                for (line in lines) {
                    val rawItem = com.example.util.PharmaQrParser.parseMedicineQrPayload(line)
                    val matchedMed = repository.resolveMedicineForBatchScan(rawItem)
                    val finalItem = if (matchedMed != null) {
                        rawItem.copy(
                            medicineName = if (rawItem.medicineName.isNotBlank()) rawItem.medicineName else matchedMed.name,
                            manufacturer = if (rawItem.manufacturer.isNotBlank()) rawItem.manufacturer else matchedMed.manufacturer,
                            isDatabaseMatched = true,
                            matchedMedicineId = matchedMed.id,
                            matchedMedicineName = matchedMed.name,
                            existingInventoryBatch = matchedMed.batch,
                            existingInventoryExpiry = matchedMed.expiry,
                            existingInventoryStock = matchedMed.stockQty,
                            mrp = if (rawItem.mrp > 0) rawItem.mrp else matchedMed.mrp,
                            purchaseRate = if (rawItem.purchaseRate > 0) rawItem.purchaseRate else matchedMed.purchaseRate,
                            wholesaleRate = if (rawItem.wholesaleRate > 0) rawItem.wholesaleRate else matchedMed.wholesaleRate
                        )
                    } else rawItem
                    newItems.add(finalItem)
                }

                _batchScannedItems.value = newItems + _batchScannedItems.value
                onSuccess(newItems.size)
            } catch (e: Exception) {
                onError(e.message ?: "Error processing batch payloads")
            } finally {
                _isBatchProcessing.value = false
            }
        }
    }

    fun scanBatchPackagingPhoto(
        base64Image: String,
        onSuccess: (BatchScannedMedicineItem) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBatchProcessing.value = true
            try {
                val jsonResult = repository.parseUniversalBarcodeOrProduct(base64Image)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val parsed = Json { ignoreUnknownKeys = true }.decodeFromString<ParsedBarcodeProduct>(cleanJson)

                val (isRisk, alertLabel) = com.example.util.PharmaQrParser.evaluateExpiryRisk(parsed.expiry)
                val rawItem = BatchScannedMedicineItem(
                    rawQrPayload = "AI_IMAGE_SCAN_${parsed.barcode}",
                    medicineName = parsed.name,
                    manufacturer = parsed.manufacturer,
                    barcode = parsed.barcode,
                    genericComposition = parsed.genericComposition,
                    category = parsed.category,
                    scannedBatchNumber = parsed.batch.ifBlank { "B-" + (System.currentTimeMillis() % 100000) },
                    scannedExpiryDate = com.example.util.PharmaQrParser.normalizeExpiryDate(parsed.expiry).ifBlank { com.example.util.PharmaQrParser.generateFutureExpiryDate(24) },
                    mrp = parsed.mrp,
                    purchaseRate = parsed.purchaseRate,
                    wholesaleRate = parsed.wholesaleRate,
                    quantityToUpdate = 10,
                    isNearExpiryOrExpired = isRisk,
                    expiryAlertLabel = alertLabel,
                    parsedFormat = "Gemini AI Vision & OCR"
                )

                val matchedMed = repository.resolveMedicineForBatchScan(rawItem)
                val finalItem = if (matchedMed != null) {
                    rawItem.copy(
                        medicineName = matchedMed.name,
                        manufacturer = matchedMed.manufacturer,
                        isDatabaseMatched = true,
                        matchedMedicineId = matchedMed.id,
                        matchedMedicineName = matchedMed.name,
                        existingInventoryBatch = matchedMed.batch,
                        existingInventoryExpiry = matchedMed.expiry,
                        existingInventoryStock = matchedMed.stockQty,
                        statusMessage = "Matched existing stock (${matchedMed.name})"
                    )
                } else {
                    rawItem.copy(statusMessage = "New Medicine/Batch will be registered")
                }

                _batchScannedItems.value = listOf(finalItem) + _batchScannedItems.value
                onSuccess(finalItem)
            } catch (e: Exception) {
                Log.e("BatchImageScan", "Error scanning batch image: ${e.message}", e)
                onError(e.message ?: "Failed to scan packaging photo")
            } finally {
                _isBatchProcessing.value = false
            }
        }
    }

    fun updateBatchScannedItem(updatedItem: BatchScannedMedicineItem) {
        _batchScannedItems.value = _batchScannedItems.value.map {
            if (it.id == updatedItem.id) updatedItem else it
        }
    }

    fun removeBatchScannedItem(id: String) {
        _batchScannedItems.value = _batchScannedItems.value.filter { it.id != id }
    }

    fun clearBatchScanQueue() {
        _batchScannedItems.value = emptyList()
    }

    fun commitAllBatchScannedItems(
        strategy: BatchCommitStrategy = BatchCommitStrategy.UPDATE_EXISTING_RECORD,
        onSuccess: (BatchProcessingSummary) -> Unit,
        onError: (String) -> Unit
    ) {
        val currentItems = _batchScannedItems.value
        if (currentItems.isEmpty()) {
            onError("No scanned medicine items in the batch queue")
            return
        }

        viewModelScope.launch {
            _isBatchProcessing.value = true
            try {
                val summary = repository.commitBatchScannedItems(currentItems, strategy)
                _lastBatchSummary.value = summary

                // Mark all items as committed
                _batchScannedItems.value = _batchScannedItems.value.map {
                    it.copy(status = BatchUpdateStatus.COMMITTED, statusMessage = "Successfully updated in inventory!")
                }

                onSuccess(summary)
            } catch (e: Exception) {
                Log.e("BatchCommit", "Error committing batch scan updates: ${e.message}", e)
                onError(e.message ?: "Failed to apply batch inventory updates")
            } finally {
                _isBatchProcessing.value = false
            }
        }
    }

    fun confirmPurchaseBill(verifiedInvoice: ParsedInvoice) {
        viewModelScope.launch {
            try {
                // Create the supplier if not exists (simplistic logic)
                val supplier = Supplier(name = verifiedInvoice.supplierName.ifBlank { "Unknown Supplier" }, phone = "", gstin = verifiedInvoice.supplierGstin, outstanding = verifiedInvoice.totalAmount)
                repository.addSupplier(supplier) // In a real app we'd retrieve the inserted ID
                
                // Add the transaction
                repository.addTransaction(LedgerTransaction(
                    type = "Purchase",
                    referenceId = 0, // Placeholder
                    referenceName = supplier.name,
                    amount = verifiedInvoice.totalAmount
                ))

                // Insert into Purchase Invoices for purchase return tracking
                val purchaseItems = verifiedInvoice.medicines.map { pm ->
                    PurchaseItem(
                        name = pm.name,
                        manufacturer = pm.manufacturer,
                        batch = pm.batch,
                        expiry = pm.expiry,
                        qty = pm.qty,
                        purchaseRate = pm.purchaseRate,
                        mrp = pm.mrp,
                        gstRate = pm.gstRate
                    )
                }
                val pItemsJson = Json.encodeToString(ListSerializer(PurchaseItem.serializer()), purchaseItems)
                val billNo = "PUR-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(java.util.Date())
                repository.addPurchaseInvoice(
                    PurchaseInvoice(
                        purchaseBillNo = billNo,
                        supplierId = 0,
                        supplierName = verifiedInvoice.supplierName.ifBlank { "Unknown Supplier" },
                        supplierGstin = verifiedInvoice.supplierGstin,
                        supplierPhone = "",
                        date = System.currentTimeMillis(),
                        totalAmount = verifiedInvoice.totalAmount,
                        totalGst = verifiedInvoice.totalGst,
                        itemsJson = pItemsJson,
                        status = "Received"
                    )
                )
                
                // Insert all medicines into stock
                verifiedInvoice.medicines.forEach { pm ->
                    repository.addMedicine(Medicine(
                        name = pm.name,
                        manufacturer = pm.manufacturer,
                        batch = pm.batch,
                        expiry = pm.expiry,
                        stockQty = pm.qty, // Map qty to stockQty
                        purchaseRate = pm.purchaseRate,
                        wholesaleRate = pm.purchaseRate * 1.1, // Mock wholesale rate
                        mrp = pm.mrp,
                        gstRate = pm.gstRate
                    ))
                }
            } finally {
                _pendingInvoice.value = null
            }
        }
    }

    fun processPurchaseReturn(
        originalInvoice: PurchaseInvoice?,
        supplierId: Int,
        supplierName: String,
        supplierGstin: String,
        supplierPhone: String,
        selectedItems: List<PurchaseReturnItem>,
        reasonSummary: String,
        onSuccess: (CreditNotePrintModel) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val nextNumber = (purchaseReturns.value.size + 1)
                val year = Calendar.getInstance().get(Calendar.YEAR)
                val creditNoteNo = "CN-$year-${String.format(Locale.US, "%03d", nextNumber)}"

                val taxableAmount = selectedItems.sumOf { it.taxableAmount }
                val cgstAmount = selectedItems.sumOf { it.cgstAmount }
                val sgstAmount = selectedItems.sumOf { it.sgstAmount }
                val totalBeforeRound = taxableAmount + cgstAmount + sgstAmount
                val roundedTotal = kotlin.math.round(totalBeforeRound)
                val roundOff = roundedTotal - totalBeforeRound

                val itemsJson = Json.encodeToString(
                    ListSerializer(PurchaseReturnItem.serializer()),
                    selectedItems
                )

                val purchaseReturn = PurchaseReturn(
                    creditNoteNo = creditNoteNo,
                    originalPurchaseBillNo = originalInvoice?.purchaseBillNo ?: "DIRECT-PUR-RET",
                    originalPurchaseDate = originalInvoice?.date ?: System.currentTimeMillis(),
                    supplierId = supplierId,
                    supplierName = supplierName.ifBlank { originalInvoice?.supplierName ?: "Supplier" },
                    supplierGstin = supplierGstin.ifBlank { originalInvoice?.supplierGstin ?: "" },
                    supplierPhone = supplierPhone.ifBlank { originalInvoice?.supplierPhone ?: "" },
                    date = System.currentTimeMillis(),
                    taxableAmount = taxableAmount,
                    cgstAmount = cgstAmount,
                    sgstAmount = sgstAmount,
                    roundOff = roundOff,
                    grandTotalCredit = roundedTotal,
                    reason = reasonSummary,
                    itemsJson = itemsJson,
                    status = "Processed"
                )

                repository.processPurchaseReturn(
                    purchaseReturn = purchaseReturn,
                    items = selectedItems,
                    originalInvoiceId = originalInvoice?.id ?: 0
                )

                val printModel = CreditNotePrintModel(
                    creditNoteNo = creditNoteNo,
                    date = purchaseReturn.date,
                    originalInvoiceNo = purchaseReturn.originalPurchaseBillNo,
                    originalInvoiceDate = purchaseReturn.originalPurchaseDate,
                    supplierName = purchaseReturn.supplierName,
                    supplierAddress = "KOLKATA, WEST BENGAL",
                    supplierGstin = purchaseReturn.supplierGstin,
                    supplierPhone = purchaseReturn.supplierPhone,
                    items = selectedItems,
                    taxableAmount = taxableAmount,
                    cgstAmount = cgstAmount,
                    sgstAmount = sgstAmount,
                    roundOff = roundOff,
                    grandTotalCredit = roundedTotal,
                    reasonSummary = reasonSummary
                )

                onSuccess(printModel)
            } catch (e: Exception) {
                Log.e("PurchaseReturn", "Error processing purchase return: ${e.message}", e)
            }
        }
    }

    fun discardPurchaseBill() {
        _pendingInvoice.value = null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val lowStockMedicines: StateFlow<List<Medicine>> = _lowStockThreshold
        .flatMapLatest { threshold -> repository.getLowStockMedicines(threshold) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _cloudLowStockMedicines = MutableStateFlow<List<Medicine>>(emptyList())
    val cloudLowStockMedicines: StateFlow<List<Medicine>> = _cloudLowStockMedicines

    private val _isCheckingCloudStock = MutableStateFlow(false)
    val isCheckingCloudStock: StateFlow<Boolean> = _isCheckingCloudStock

    private val _lastCloudStockCheckTime = MutableStateFlow<Long?>(null)
    val lastCloudStockCheckTime: StateFlow<Long?> = _lastCloudStockCheckTime

    private val _isAutoCloudStockAlertEnabled = MutableStateFlow(true)
    val isAutoCloudStockAlertEnabled: StateFlow<Boolean> = _isAutoCloudStockAlertEnabled

    private val _activeStockAlertBanner = MutableStateFlow<String?>(null)
    val activeStockAlertBanner: StateFlow<String?> = _activeStockAlertBanner

    private var firestoreStockListenerRegistration: ListenerRegistration? = null

    fun updateLowStockThreshold(threshold: Int, context: Context? = null) {
        _lowStockThreshold.value = threshold
        // Refresh cloud query if watcher is active or query requested
        if (context != null) {
            checkFirestoreLowStock(context = context, triggerPush = _isAutoCloudStockAlertEnabled.value)
        }
    }

    /**
     * Queries Firestore for medicines where stockQty <= lowStockThreshold
     * and optionally triggers a system push notification to the wholesaler.
     */
    fun checkFirestoreLowStock(
        context: Context? = null,
        triggerPush: Boolean = true,
        onComplete: ((List<Medicine>) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _isCheckingCloudStock.value = true
            try {
                val threshold = _lowStockThreshold.value
                val lowStockList = repository.queryCloudLowStockMedicines(threshold)
                _cloudLowStockMedicines.value = lowStockList
                _lastCloudStockCheckTime.value = System.currentTimeMillis()

                if (lowStockList.isNotEmpty()) {
                    _activeStockAlertBanner.value = "⚠️ ${lowStockList.size} products below threshold ($threshold units) in Firestore"
                    if (triggerPush && context != null && _isAutoCloudStockAlertEnabled.value) {
                        NotificationHelper.sendLowStockPushNotification(context, lowStockList, threshold)
                    }
                } else {
                    _activeStockAlertBanner.value = null
                }
                onComplete?.invoke(lowStockList)
            } catch (e: Exception) {
                Log.w("FirestoreLowStock", "Firestore low stock check notice: ${e.message}")
                onComplete?.invoke(emptyList())
            } finally {
                _isCheckingCloudStock.value = false
            }
        }
    }

    /**
     * Attaches a real-time Firestore listener for low stock medicines
     */
    fun startRealtimeCloudStockWatcher(context: Context) {
        firestoreStockListenerRegistration?.remove()
        firestoreStockListenerRegistration = null
        val threshold = _lowStockThreshold.value
        try {
            firestoreStockListenerRegistration = repository.listenToCloudLowStockMedicines(
                threshold = threshold,
                onUpdate = { lowStockList ->
                    _cloudLowStockMedicines.value = lowStockList
                    _lastCloudStockCheckTime.value = System.currentTimeMillis()
                    if (lowStockList.isNotEmpty()) {
                        _activeStockAlertBanner.value = "⚠️ ${lowStockList.size} products below stock threshold in Firestore"
                        if (_isAutoCloudStockAlertEnabled.value) {
                            NotificationHelper.sendLowStockPushNotification(context, lowStockList, threshold)
                        }
                    } else {
                        _activeStockAlertBanner.value = null
                    }
                },
                onError = { e ->
                    Log.w("CloudStockWatcher", "Real-time stock watcher notice: ${e.message}")
                    // Cleanly stop the registration on permission denied / failure to avoid continuous reconnect attempts
                    stopRealtimeCloudStockWatcher()
                }
            )
        } catch (e: Exception) {
            Log.w("CloudStockWatcher", "Watcher initialization notice: ${e.message}")
        }
    }

    fun stopRealtimeCloudStockWatcher() {
        firestoreStockListenerRegistration?.remove()
        firestoreStockListenerRegistration = null
    }

    fun toggleAutoCloudStockAlert(enabled: Boolean, context: Context? = null) {
        _isAutoCloudStockAlertEnabled.value = enabled
        if (enabled && context != null) {
            startRealtimeCloudStockWatcher(context)
            checkFirestoreLowStock(context, triggerPush = true)
        } else if (!enabled) {
            stopRealtimeCloudStockWatcher()
        }
    }

    fun dismissStockAlertBanner() {
        _activeStockAlertBanner.value = null
    }

    fun testPushNotification(context: Context) {
        val currentLow = _cloudLowStockMedicines.value.ifEmpty {
            lowStockMedicines.value.ifEmpty {
                listOf(
                    Medicine(
                        id = 999,
                        name = "Paracetamol 650mg Dolo",
                        manufacturer = "Micro Labs",
                        batch = "DL-2024",
                        expiry = "08/2027",
                        purchaseRate = 24.50,
                        wholesaleRate = 28.00,
                        mrp = 35.00,
                        stockQty = 3,
                        gstRate = 12.0
                    ),
                    Medicine(
                        id = 998,
                        name = "Azithromycin 500mg Azithral",
                        manufacturer = "Alembic",
                        batch = "AZ-881",
                        expiry = "11/2026",
                        purchaseRate = 72.00,
                        wholesaleRate = 84.00,
                        mrp = 115.00,
                        stockQty = 5,
                        gstRate = 12.0
                    )
                )
            }
        }
        NotificationHelper.sendLowStockPushNotification(context, currentLow, _lowStockThreshold.value)
    }

    fun setExpiryDaysThreshold(days: Int, context: Context? = null) {
        _expiryDaysThreshold.value = days
        runExpiryDatabaseScan(context, triggerPush = false)
    }

    fun dismissExpiryAlertBanner() {
        _activeExpiryAlertBanner.value = null
    }

    fun toggleAutoExpiryAlert(enabled: Boolean, context: Context? = null) {
        _isAutoExpiryAlertEnabled.value = enabled
        if (enabled && context != null) {
            runExpiryDatabaseScan(context, triggerPush = true)
        }
    }

    fun runExpiryDatabaseScan(
        context: Context? = null,
        triggerPush: Boolean = true,
        onComplete: ((ExpiryScanReport) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _isScanningExpiry.value = true
            try {
                // Fetch local medicines
                val localList = repository.getAllMedicinesDirect()
                
                // Fetch cloud medicines if available
                val cloudList = try {
                    com.example.data.firestore.FirestoreManager.fetchMedicinesFromCloud()
                } catch (e: Exception) {
                    emptyList()
                }

                // Combine and deduplicate
                val combinedMap = mutableMapOf<String, Medicine>()
                localList.forEach { med ->
                    val key = if (med.barcode.isNotBlank()) med.barcode else "${med.name.lowercase().trim()}_${med.batch.lowercase().trim()}"
                    combinedMap[key] = med
                }
                cloudList.forEach { med ->
                    val key = if (med.barcode.isNotBlank()) med.barcode else "${med.name.lowercase().trim()}_${med.batch.lowercase().trim()}"
                    if (!combinedMap.containsKey(key)) {
                        combinedMap[key] = med
                    }
                }

                val allMedicines = combinedMap.values.toList().ifEmpty { localList }
                val report = ProductExpiryScanner.scanProducts(
                    medicines = allMedicines,
                    daysThreshold = _expiryDaysThreshold.value,
                    sourceLabel = "Local & Cloud Database"
                )

                _expiryScanReport.value = report
                _lastExpiryScanTime.value = System.currentTimeMillis()

                if (report.totalAtRiskCount > 0) {
                    _activeExpiryAlertBanner.value = "⚠️ ${report.expiredCount} Expired, ${report.totalAtRiskCount - report.expiredCount} Near-Expiry (Risk: ₹${String.format(Locale.US, "%.2f", report.totalPurchaseValueAtRisk)})"
                    
                    if (triggerPush && context != null && _isAutoExpiryAlertEnabled.value) {
                        val summaryList = report.alertItems.take(6).map { alert ->
                            val statusStr = when (alert.urgency) {
                                ExpiryUrgency.EXPIRED -> "EXPIRED (${Math.abs(alert.daysRemaining)}d ago)"
                                ExpiryUrgency.CRITICAL_30 -> "Exp in ${alert.daysRemaining}d"
                                ExpiryUrgency.EXPIRING_60 -> "Exp in ${alert.daysRemaining}d"
                                ExpiryUrgency.EXPIRING_90 -> "Exp in ${alert.daysRemaining}d"
                                ExpiryUrgency.SAFE -> "Exp ${alert.medicine.expiry}"
                            }
                            "${alert.medicine.name} (Batch: ${alert.medicine.batch}) - $statusStr [Qty: ${alert.medicine.stockQty}]"
                        }

                        NotificationHelper.sendExpiryPushNotification(
                            context = context,
                            expiredCount = report.expiredCount,
                            nearExpiryCount = report.totalAtRiskCount - report.expiredCount,
                            daysThreshold = _expiryDaysThreshold.value,
                            itemsSummary = summaryList,
                            totalAtRiskValue = report.totalPurchaseValueAtRisk
                        )
                    }
                } else {
                    _activeExpiryAlertBanner.value = null
                }

                onComplete?.invoke(report)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error running expiry database scan: ${e.message}", e)
            } finally {
                _isScanningExpiry.value = false
            }
        }
    }

    fun triggerBackgroundExpiryScanService(context: Context) {
        ExpiryScanningService.startScan(
            context = context,
            daysThreshold = _expiryDaysThreshold.value,
            triggerPush = true
        )
    }

    fun sendTestExpiryPushNotification(context: Context) {
        val report = _expiryScanReport.value ?: ProductExpiryScanner.scanProducts(
            medicines = medicines.value,
            daysThreshold = _expiryDaysThreshold.value
        )
        
        val summaryList = if (report.alertItems.isNotEmpty()) {
            report.alertItems.take(5).map {
                "${it.medicine.name} (Batch: ${it.medicine.batch}) - ${it.urgency.label} [Qty: ${it.medicine.stockQty}]"
            }
        } else {
            listOf(
                "Augmentin 625 Duo (Batch: AG-2024) - EXPIRED 12d ago [Qty: 15]",
                "Pantocid 40 Tab (Batch: PN-901) - Exp in 18d [Qty: 40]",
                "Cetirizine 10mg (Batch: CT-114) - Exp in 28d [Qty: 25]"
            )
        }

        val expired = if (report.expiredCount > 0) report.expiredCount else 1
        val near = if (report.totalAtRiskCount > 0) report.totalAtRiskCount - report.expiredCount else 2
        val riskVal = if (report.totalPurchaseValueAtRisk > 0) report.totalPurchaseValueAtRisk else 3450.0

        NotificationHelper.sendExpiryPushNotification(
            context = context,
            expiredCount = expired,
            nearExpiryCount = near,
            daysThreshold = _expiryDaysThreshold.value,
            itemsSummary = summaryList,
            totalAtRiskValue = riskVal
        )
    }

    fun generateAiExpiryActionPlan(bengali: Boolean = true, onComplete: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            _isGeneratingAiExpiryAdvice.value = true
            try {
                val report = _expiryScanReport.value ?: ProductExpiryScanner.scanProducts(
                    medicines = medicines.value,
                    daysThreshold = _expiryDaysThreshold.value
                )

                val itemsJson = buildString {
                    append("{\n")
                    append("  \"totalScanned\": ${report.totalScannedCount},\n")
                    append("  \"expiredCount\": ${report.expiredCount},\n")
                    append("  \"nearExpiry30d\": ${report.critical30Count},\n")
                    append("  \"totalCapitalAtRisk\": ${report.totalPurchaseValueAtRisk},\n")
                    append("  \"totalMrpValue\": ${report.totalMrpValueAtRisk},\n")
                    append("  \"atRiskProducts\": [\n")
                    report.alertItems.forEachIndexed { i, itm ->
                        append("    {\n")
                        append("      \"name\": \"${itm.medicine.name}\",\n")
                        append("      \"manufacturer\": \"${itm.medicine.manufacturer}\",\n")
                        append("      \"batch\": \"${itm.medicine.batch}\",\n")
                        append("      \"expiry\": \"${itm.medicine.expiry}\",\n")
                        append("      \"daysRemaining\": ${itm.daysRemaining},\n")
                        append("      \"urgency\": \"${itm.urgency.name}\",\n")
                        append("      \"stockQty\": ${itm.medicine.stockQty},\n")
                        append("      \"purchaseRate\": ${itm.medicine.purchaseRate},\n")
                        append("      \"wholesaleRate\": ${itm.medicine.wholesaleRate},\n")
                        append("      \"mrp\": ${itm.medicine.mrp},\n")
                        append("      \"capitalRisk\": ${itm.purchaseValueAtRisk}\n")
                        append("    }${if (i < report.alertItems.size - 1) "," else ""}\n")
                    }
                    append("  ]\n")
                    append("}")
                }

                val aiAdvice = repository.analyzeExpiryInventoryWithAi(itemsJson, bengali)
                _aiExpiryAdvice.value = aiAdvice
                onComplete?.invoke(aiAdvice)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Failed to generate AI expiry plan: ${e.message}", e)
                val fallback = if (bengali) {
                    "❌ AI বিশ্লেষণ তৈরি করতে সমস্যা হয়েছে। অনুগ্রহ করে ইন্টারনেট সংযোগ পরীক্ষা করুন।"
                } else {
                    "❌ Could not generate AI analysis. Please check internet connection."
                }
                _aiExpiryAdvice.value = fallback
                onComplete?.invoke(fallback)
            } finally {
                _isGeneratingAiExpiryAdvice.value = false
            }
        }
    }

    fun clearAiExpiryAdvice() {
        _aiExpiryAdvice.value = null
    }

    fun syncLocalMedicinesToCloud(onComplete: (String) -> Unit) {
        syncAllToCloudFirestore(onComplete)
    }

    fun addMedicine(name: String, manufacturer: String, batch: String, expiry: String, 
                    purchaseRate: Double, wholesaleRate: Double, mrp: Double, stockQty: Int) {
        viewModelScope.launch {
            repository.addMedicine(Medicine(
                name = name, manufacturer = manufacturer, batch = batch, expiry = expiry,
                purchaseRate = purchaseRate, wholesaleRate = wholesaleRate, mrp = mrp, stockQty = stockQty
            ))
        }
    }

    fun addRetailer(name: String, gstin: String, phone: String, outstanding: Double) {
        viewModelScope.launch {
            repository.addRetailer(Retailer(
                name = name, gstin = gstin, phone = phone, outstanding = outstanding
            ))
        }
    }

    fun registerVerifiedRetailer(
        name: String,
        drugLicenseNo: String,
        gstin: String,
        panNo: String,
        phone: String,
        address: String,
        pincode: String,
        contactPerson: String,
        bcdaNo: String,
        outstanding: Double = 0.0,
        verificationStatus: String = "VERIFIED_AI",
        verifiedSource: String = "GST & DL PORTAL"
    ) {
        viewModelScope.launch {
            repository.addRetailer(
                Retailer(
                    name = name.trim().uppercase(java.util.Locale.ROOT),
                    drugLicenseNo = drugLicenseNo.trim().uppercase(java.util.Locale.ROOT),
                    gstin = gstin.trim().uppercase(java.util.Locale.ROOT),
                    panNo = panNo.trim().uppercase(java.util.Locale.ROOT),
                    phone = phone.trim(),
                    address = address.trim(),
                    pincode = pincode.trim(),
                    contactPerson = contactPerson.trim(),
                    bcdaNo = bcdaNo.trim(),
                    outstanding = outstanding,
                    verificationStatus = verificationStatus,
                    verifiedSource = verifiedSource,
                    verificationDate = System.currentTimeMillis()
                )
            )
        }
    }
    
    fun processDictatedStock(text: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isProcessingBill.value = true
            try {
                val jsonResult = repository.parseDictatedStock(text)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val parsed = Json.decodeFromString<com.example.data.models.ParsedMedicine>(cleanJson)
                
                if (parsed.name.isNotBlank()) {
                    repository.addMedicine(Medicine(
                        name = parsed.name,
                        manufacturer = parsed.manufacturer.ifBlank { "Unknown" },
                        batch = parsed.batch.ifBlank { "N/A" },
                        expiry = parsed.expiry.ifBlank { "12/2099" },
                        stockQty = parsed.qty,
                        purchaseRate = parsed.purchaseRate,
                        wholesaleRate = parsed.purchaseRate * 1.1,
                        mrp = parsed.mrp,
                        gstRate = parsed.gstRate
                    ))
                }
            } catch (e: Exception) {
                Log.e("VoiceDictation", "Failed to parse stock: ${e.message}")
            } finally {
                _isProcessingBill.value = false
                onComplete()
            }
        }
    }

    fun processDictatedSale(text: String, onComplete: () -> Unit) {
        viewModelScope.launch {
            _isProcessingBill.value = true
            try {
                val jsonResult = repository.parseDictatedSale(text)
                val cleanJson = jsonResult.removePrefix("```json").removeSuffix("```").trim()
                val parsed = Json.decodeFromString<com.example.data.models.ParsedDictatedSale>(cleanJson)
                
                if (parsed.retailerName.isNotBlank() && parsed.totalAmount > 0) {
                    addInvoice(
                        retailerId = 1, // Mock
                        retailerName = parsed.retailerName,
                        totalAmount = parsed.totalAmount,
                        totalGst = parsed.totalGst,
                        status = "Paid"
                    )
                }
            } catch (e: Exception) {
                Log.e("VoiceDictation", "Failed to parse sale: ${e.message}")
            } finally {
                _isProcessingBill.value = false
                onComplete()
            }
        }
    }

    fun validateLossProof(items: List<com.example.data.db.SaleInvoiceItem>): Pair<Boolean, List<String>> {
        val violations = mutableListOf<String>()
        val inventory = medicines.value
        for (item in items) {
            val med = inventory.firstOrNull {
                (it.batch.isNotBlank() && it.batch.equals(item.batch, ignoreCase = true)) ||
                it.name.equals(item.description, ignoreCase = true) ||
                it.name.contains(item.description, ignoreCase = true) ||
                item.description.contains(it.name, ignoreCase = true)
            }
            val cost = med?.purchaseRate?.takeIf { it > 0.0 } ?: (item.mrp * 0.70)
            val netRate = item.rate * (1.0 - (item.discountPercent / 100.0))
            if (netRate < cost - 0.001) {
                violations.add("${item.description} (Cost: ₹${String.format(Locale.US, "%.2f", cost)}, Net: ₹${String.format(Locale.US, "%.2f", netRate)})")
            }
        }
        return Pair(violations.isEmpty(), violations)
    }

    fun addDetailedGstInvoice(
        invoiceNo: String,
        retailerName: String,
        customerAddress: String,
        customerPhone: String,
        customerGstin: String,
        customerBcdaNo: String,
        paymentMode: String,
        items: List<com.example.data.db.SaleInvoiceItem>,
        grossAmount: Double,
        discountAmount: Double,
        cgstAmount: Double,
        sgstAmount: Double,
        roundOff: Double,
        grandTotal: Double,
        deliveryCharge: Double = 0.0,
        deliveryPerson: String = "",
        billedBy: String = ""
    ) {
        viewModelScope.launch {
            // Loss-Proof Guard: Ensure no item is persisted at a loss
            val inventory = medicines.value
            val lossGuardedItems = items.map { item ->
                val med = inventory.firstOrNull {
                    (it.batch.isNotBlank() && it.batch.equals(item.batch, ignoreCase = true)) ||
                    it.name.equals(item.description, ignoreCase = true) ||
                    it.name.contains(item.description, ignoreCase = true) ||
                    item.description.contains(it.name, ignoreCase = true)
                }
                val cost = med?.purchaseRate?.takeIf { it > 0.0 } ?: (item.mrp * 0.70)
                val netRate = item.rate * (1.0 - (item.discountPercent / 100.0))
                if (netRate < cost - 0.001) {
                    val safeRate = Math.ceil(cost * 1.05 * 100.0) / 100.0
                    val taxable = (safeRate * item.qty)
                    val gst = taxable * ((item.cgstPercent + item.sgstPercent) / 100.0)
                    item.copy(
                        rate = safeRate,
                        discountPercent = 0.0,
                        taxable = Math.round(taxable * 100.0) / 100.0,
                        amount = Math.round((taxable + gst) * 100.0) / 100.0
                    )
                } else {
                    item
                }
            }

            val itemsJson = Json.encodeToString(kotlinx.serialization.builtins.ListSerializer(com.example.data.db.SaleInvoiceItem.serializer()), lossGuardedItems)
            val invoice = Invoice(
                invoiceNo = invoiceNo,
                retailerId = 1,
                retailerName = retailerName,
                customerAddress = customerAddress,
                customerPhone = customerPhone,
                customerGstin = customerGstin,
                customerBcdaNo = customerBcdaNo,
                date = System.currentTimeMillis(),
                totalAmount = grandTotal,
                totalGst = cgstAmount + sgstAmount,
                grossAmount = grossAmount,
                discountAmount = discountAmount,
                cgstAmount = cgstAmount,
                sgstAmount = sgstAmount,
                roundOff = roundOff,
                paymentMode = paymentMode,
                status = if (paymentMode == "CREDIT") "Due" else "Paid",
                itemsJson = itemsJson,
                deliveryCharge = deliveryCharge,
                deliveryPerson = deliveryPerson,
                billedBy = billedBy
            )
            repository.addInvoice(invoice)
            repository.addTransaction(
                LedgerTransaction(
                    type = "Sale",
                    referenceId = 1,
                    referenceName = retailerName,
                    amount = grandTotal
                )
            )

            // Deduct stock for items
            items.forEach { item ->
                repository.deductStock(item.description, item.batch, item.qty)
            }

            if (paymentMode == "CREDIT") {
                repository.updateRetailerOutstanding(1, grandTotal)
            }
        }
    }

    // Staff & Payroll Management methods
    fun addStaffMember(staff: com.example.data.db.StaffMember, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.addStaffMember(staff)
            onComplete?.invoke()
        }
    }

    fun updateStaffAttendance(id: Int, days: Int) {
        viewModelScope.launch {
            repository.updateStaffAttendance(id, days)
        }
    }

    fun deleteStaffMember(id: Int) {
        viewModelScope.launch {
            repository.deleteStaffMember(id)
        }
    }

    fun addSalaryPayment(payment: com.example.data.db.SalaryPayment, onComplete: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.addSalaryPayment(payment)
            // Also record in financial ledger as Payment Out expense
            repository.addTransaction(
                LedgerTransaction(
                    type = "Payment Out",
                    referenceId = payment.staffId,
                    referenceName = "Salary: ${payment.staffName} (${payment.monthYear})",
                    amount = payment.netPaidAmount
                )
            )
            onComplete?.invoke()
        }
    }

    fun deleteSalaryPayment(id: Int) {
        viewModelScope.launch {
            repository.deleteSalaryPayment(id)
        }
    }

    // Financial Margin & Profit Analytics Engines
    fun calculateBillProfit(invoice: Invoice): com.example.util.BillProfitSummary {
        return com.example.util.ProfitAnalyticsEngine.calculateBillProfit(invoice, medicines.value)
    }

    fun calculateDailyProfit(targetDateMillis: Long = System.currentTimeMillis()): com.example.util.DailyProfitSummary {
        return com.example.util.ProfitAnalyticsEngine.calculateDailyProfit(
            targetDateMillis = targetDateMillis,
            invoices = invoices.value,
            medicines = medicines.value,
            staffMembers = staffMembers.value
        )
    }

    fun calculateMonthlyProfit(yearMonthKey: String): com.example.util.MonthlyProfitSummary {
        return com.example.util.ProfitAnalyticsEngine.calculateMonthlyProfit(
            yearMonthKey = yearMonthKey,
            invoices = invoices.value,
            medicines = medicines.value,
            staffMembers = staffMembers.value,
            salaryPayments = salaryPayments.value
        )
    }

    fun addInvoice(retailerId: Int, retailerName: String, totalAmount: Double, totalGst: Double, status: String) {
        viewModelScope.launch {
            repository.addInvoice(Invoice(
                retailerId = retailerId, retailerName = retailerName, totalAmount = totalAmount, totalGst = totalGst, status = status
            ))
            repository.addTransaction(LedgerTransaction(
                type = "Sale",
                referenceId = retailerId,
                referenceName = retailerName,
                amount = totalAmount
            ))
            
            // Add to outstanding by default
            repository.updateRetailerOutstanding(retailerId, totalAmount)
            
            // If it was paid immediately, record a payment which offsets the outstanding balance
            if (status == "Paid") {
                repository.recordRetailerPayment(retailerId, retailerName, totalAmount)
            }
        }
    }

    fun recordRetailerPayment(retailerId: Int, retailerName: String, amount: Double) {
        viewModelScope.launch {
            repository.recordRetailerPayment(retailerId, retailerName, amount)
        }
    }

    fun addSupplier(supplier: Supplier, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.addSupplier(supplier)
                onSuccess()
            } catch (e: Exception) {
                Log.e("SupplierCRM", "Failed to add supplier: ${e.message}", e)
                onError(e.message ?: "Failed to add supplier")
            }
        }
    }

    fun updateSupplier(supplier: Supplier, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.updateSupplier(supplier)
                onSuccess()
            } catch (e: Exception) {
                Log.e("SupplierCRM", "Failed to update supplier: ${e.message}", e)
                onError(e.message ?: "Failed to update supplier")
            }
        }
    }

    fun deleteSupplier(supplierId: Int, onSuccess: () -> Unit = {}, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.deleteSupplier(supplierId)
                onSuccess()
            } catch (e: Exception) {
                Log.e("SupplierCRM", "Failed to delete supplier: ${e.message}", e)
                onError(e.message ?: "Failed to delete supplier")
            }
        }
    }

    fun updateSupplierCreditTerms(
        supplierId: Int,
        creditLimit: Double,
        creditDays: Int,
        paymentTerms: String,
        cashDiscount: Double,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.updateSupplierCreditAgreement(supplierId, creditLimit, creditDays, paymentTerms, cashDiscount)
                onSuccess()
            } catch (e: Exception) {
                Log.e("SupplierCRM", "Failed to update credit terms: ${e.message}", e)
            }
        }
    }

    fun markSupplierReminderSent(supplierId: Int) {
        viewModelScope.launch {
            try {
                repository.markSupplierReminderSent(supplierId)
            } catch (e: Exception) {
                Log.e("SupplierCRM", "Failed to mark reminder sent: ${e.message}", e)
            }
        }
    }

    fun settleSupplierPaymentDetailed(
        supplierId: Int,
        supplierName: String,
        amount: Double,
        paymentMode: String,
        referenceNumber: String,
        notes: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.recordSupplierSettlementDetailed(
                    supplierId = supplierId,
                    supplierName = supplierName,
                    amount = amount,
                    paymentMode = paymentMode,
                    referenceNumber = referenceNumber,
                    notes = notes
                )
                onSuccess()
            } catch (e: Exception) {
                Log.e("SupplierCRM", "Failed to settle payment: ${e.message}", e)
                onError(e.message ?: "Failed to settle payment")
            }
        }
    }

    fun recordSupplierPayment(supplierId: Int, supplierName: String, amount: Double) {
        viewModelScope.launch {
            repository.recordSupplierPayment(supplierId, supplierName, amount)
        }
    }

    private val _chatMessages = MutableStateFlow<List<Pair<String, String>>>(emptyList())
    val chatMessages: StateFlow<List<Pair<String, String>>> = _chatMessages
    
    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading

    fun clearChat() {
        _chatMessages.value = emptyList()
    }

    fun askAiAssistant(prompt: String) {
        val userMsg = Pair("User", prompt)
        _chatMessages.value = _chatMessages.value + userMsg
        
        viewModelScope.launch {
            _isChatLoading.value = true
            try {
                // Comprehensive 9-Module Business Context
                val sales = totalSales.value ?: 0.0
                val out = totalOutstanding.value ?: 0.0
                val stockVal = stockValue.value ?: 0.0
                val supPayable = totalSupplierPayable.value ?: 0.0
                val totalMeds = medicines.value.size
                val lowStockList = lowStockMedicines.value
                val expReport = expiryScanReport.value
                val pendingOrders = partyOrders.value.filter { it.status == "BOOKED" || it.status == "ALLOCATED" }
                val totalInvoicesCount = invoices.value.size
                val topDebtors = retailers.value.filter { it.outstanding > 0 }
                    .sortedByDescending { it.outstanding }
                    .take(4)
                    .joinToString(", ") { "${it.name}: ₹${String.format(Locale.US, "%.2f", it.outstanding)}" }
                val topSuppliers = suppliers.value.filter { it.outstanding > 0 }
                    .sortedByDescending { it.outstanding }
                    .take(4)
                    .joinToString(", ") { "${it.name}: ₹${String.format(Locale.US, "%.2f", it.outstanding)}" }

                val dataContext = buildString {
                    appendLine("• Total Sales Turnover: ₹${String.format(Locale.US, "%.2f", sales)} ($totalInvoicesCount Invoices)")
                    appendLine("• Chemist/Retailer Outstanding Receivables: ₹${String.format(Locale.US, "%.2f", out)} [Top: ${topDebtors.ifBlank { "None" }}]")
                    appendLine("• Supplier Payables: ₹${String.format(Locale.US, "%.2f", supPayable)} [Top: ${topSuppliers.ifBlank { "None" }}]")
                    appendLine("• Inventory Valuation: ₹${String.format(Locale.US, "%.2f", stockVal)} across $totalMeds products")
                    appendLine("• Low Stock Alert Items (${lowStockList.size}): ${lowStockList.take(5).joinToString { "${it.name} (Qty: ${it.stockQty})" }.ifBlank { "None below threshold" }}")
                    if (expReport != null) {
                        appendLine("• Expiry Status: ${expReport.expiredCount} Expired, ${expReport.totalAtRiskCount - expReport.expiredCount} Near-Expiry (Capital at Risk: ₹${String.format(Locale.US, "%.2f", expReport.totalPurchaseValueAtRisk)})")
                    }
                    appendLine("• Advance Party Orders: ${pendingOrders.size} Pending (Value: ₹${String.format(Locale.US, "%.2f", pendingOrders.sumOf { it.grandTotal })})")
                    appendLine("• Indian Bank UPI QR: VPA=7435557693@indianbk, Payee='HEALTH CARE'")
                    appendLine("• License & Location: M/S HEALTH CARE, West Bengal, DL: WB/HWH/BIO/2024/091, GSTIN: 19AABCU9603R1ZM")
                }
                
                val response = repository.chatWithAssistant(prompt, dataContext)
                _chatMessages.value = _chatMessages.value + Pair("AI", response)
            } catch (e: Exception) {
                _chatMessages.value = _chatMessages.value + Pair("AI", "Error processing request: ${e.message}")
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun saveDeliverySignature(
        invoiceId: Int,
        invoiceNo: String,
        signatureBlob: ByteArray,
        receivedByName: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.saveDeliverySignature(
                    invoiceId = invoiceId,
                    invoiceNo = invoiceNo,
                    signatureBlob = signatureBlob,
                    receivedByName = receivedByName
                )
                onSuccess()
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error saving signature: ${e.message}")
            }
        }
    }

    suspend fun generateAiDispatchMessage(
        invoiceNo: String,
        retailerName: String,
        totalAmount: Double,
        itemCount: Int,
        language: String = "Bengali",
        receivedBy: String = ""
    ): String {
        val prompt = """
            You are an AI assistant for wholesale medicine distributor 'M/S HEALTH CARE' (Budge Budge, Kolkata).
            Generate a short, polite, highly professional WhatsApp message for Chemist/Retailer: '$retailerName'.
            Invoice No: $invoiceNo
            Total Payable Amount: ₹${String.format(Locale.US, "%.2f", totalAmount)}
            Total Medicines Items: $itemCount items
            Delivered & Received by: ${if (receivedBy.isNotBlank()) receivedBy else "Store Pharmacist"}
            Language requested: $language
            
            Include:
            1. Professional greeting from M/S HEALTH CARE
            2. Tax Invoice number and verified delivery confirmation
            3. Summary of total bill amount (₹$totalAmount) & digital signature verification note
            4. Note that verified computer generated Tax Invoice PDF with signature is attached
            5. Bank remittance / UPI payment info: A/C 439701010036611 (Union Bank of India, IFSC UBIN0543977)
            6. Warm closing with wholesale contact number (6289643928)
            
            Keep formatting clean with WhatsApp emojis (*bold*, 📄, 💊, 💰, ✍️, 🙏). Return ONLY the message text.
        """.trimIndent()
        
        return try {
            val response = repository.chatWithAssistant(prompt, "")
            if (response.isNotBlank() && !response.startsWith("Error")) {
                response.trim()
            } else {
                getFallbackDispatchMessage(invoiceNo, retailerName, totalAmount, itemCount, language, receivedBy)
            }
        } catch (e: Exception) {
            getFallbackDispatchMessage(invoiceNo, retailerName, totalAmount, itemCount, language, receivedBy)
        }
    }

    private fun getFallbackDispatchMessage(
        invoiceNo: String,
        retailerName: String,
        totalAmount: Double,
        itemCount: Int,
        language: String,
        receivedBy: String
    ): String {
        val formattedAmt = String.format(Locale.US, "%.2f", totalAmount)
        return when (language) {
            "Bengali" -> buildString {
                appendLine("নমস্কার *$retailerName*,")
                appendLine("M/S HEALTH CARE (বাজে বাজে, কলকাতা) থেকে আপনার অর্ডারকৃত ওষুধের পাকা GST ট্যাক্স ইনভয়েস পাঠানো হলো।")
                appendLine("━━━━━━━━━━━━━━━━━━━")
                appendLine("📄 *ইনভয়েস নং:* $invoiceNo")
                appendLine("💊 *মোট আইটেম:* $itemCount প্রকারের ওষুধ")
                appendLine("💰 *মোট প্রদেয় মূল্য:* *₹$formattedAmt*")
                if (receivedBy.isNotBlank()) {
                    appendLine("✍️ *ডেলিভারি রিসিভ করেছেন:* $receivedBy")
                }
                appendLine("━━━━━━━━━━━━━━━━━━━")
                appendLine("📎 *ডিজিটাল সাইনযুক্ত ভেরিফায়েড ট্যাক্স ইনভয়েস PDF এই মেসেজে সংযুক্ত আছে।*")
                appendLine("🏦 *ব্যাংক ট্র্যান্সফার / UPI:*")
                appendLine("ইউনিয়ন ব্যাঙ্ক অফ ইন্ডিয়া, A/C: 439701010036611, IFSC: UBIN0543977")
                appendLine("📞 যেকোনো প্রয়োজনে কল বা হোয়াটসঅ্যাপ করুন: 6289643928")
                appendLine("🙏 M/S HEALTH CARE এর সাথে ব্যবসার জন্য আন্তরিক ধন্যবাদ!")
            }
            "Banglish" -> buildString {
                appendLine("Nomoshkar *$retailerName*,")
                appendLine("M/S HEALTH CARE theke apnar GST Tax Invoice & Delivery Confirmation pathano holo.")
                appendLine("━━━━━━━━━━━━━━━━━━━")
                appendLine("📄 *Invoice No:* $invoiceNo")
                appendLine("💊 *Total Medicine Items:* $itemCount items")
                appendLine("💰 *Total Amount:* *₹$formattedAmt*")
                if (receivedBy.isNotBlank()) {
                    appendLine("✍️ *Received & Signed By:* $receivedBy")
                }
                appendLine("━━━━━━━━━━━━━━━━━━━")
                appendLine("📎 Signed Tax Invoice PDF shathe attach kora ache.")
                appendLine("🏦 *Bank / UPI:* Union Bank, A/C 439701010036611, IFSC UBIN0543977")
                appendLine("📞 Contact: 6289643928")
                appendLine("Thank you for choosing M/S HEALTH CARE!")
            }
            else -> buildString {
                appendLine("Dear *$retailerName*,")
                appendLine("Greetings from *M/S HEALTH CARE* (Wholesale Medicine Distributor).")
                appendLine("━━━━━━━━━━━━━━━━━━━")
                appendLine("📄 *Tax Invoice No:* $invoiceNo")
                appendLine("💊 *Total Items:* $itemCount pharmaceutical lines")
                appendLine("💰 *Grand Total:* *₹$formattedAmt*")
                if (receivedBy.isNotBlank()) {
                    appendLine("✍️ *Delivered & Signed by:* $receivedBy")
                }
                appendLine("━━━━━━━━━━━━━━━━━━━")
                appendLine("📎 The verified digital signed PDF invoice is attached with this message.")
                appendLine("🏦 *Bank Transfer / UPI Details:*")
                appendLine("Union Bank of India, A/C: 439701010036611, IFSC: UBIN0543977")
                appendLine("📞 For queries: 6289643928 | adakapurba10@gmail.com")
                appendLine("🙏 Thank you for your continued partnership!")
            }
        }
    }

    fun addSupplier(name: String, phone: String, outstanding: Double) {
        viewModelScope.launch {
            repository.addSupplier(Supplier(
                name = name, phone = phone, outstanding = outstanding
            ))
        }
    }

    fun addTransaction(type: String, referenceId: Int, referenceName: String, amount: Double) {
        viewModelScope.launch {
            repository.addTransaction(LedgerTransaction(
                type = type, referenceId = referenceId, referenceName = referenceName, amount = amount
            ))
        }
    }

    private val _isCloudSyncing = MutableStateFlow(false)
    val isCloudSyncing: StateFlow<Boolean> = _isCloudSyncing

    // Background Sync WorkManager State
    private val _syncSettings = MutableStateFlow(DatabaseSyncScheduler.SyncSettings())
    val syncSettings: StateFlow<DatabaseSyncScheduler.SyncSettings> = _syncSettings

    private val _isTriggeringWorkManagerSync = MutableStateFlow(false)
    val isTriggeringWorkManagerSync: StateFlow<Boolean> = _isTriggeringWorkManagerSync

    fun refreshSyncSettings(context: Context) {
        _syncSettings.value = DatabaseSyncScheduler.getSyncSettings(context)
    }

    fun configurePeriodicSync(
        context: Context,
        intervalMinutes: Long,
        enabled: Boolean,
        requireWifi: Boolean,
        requireIdle: Boolean,
        requireBatteryNotLow: Boolean = true
    ) {
        if (enabled) {
            DatabaseSyncScheduler.schedulePeriodicSync(
                context = context,
                intervalMinutes = intervalMinutes,
                requireWifi = requireWifi,
                requireBatteryNotLow = requireBatteryNotLow,
                requireIdle = false
            )
        } else {
            DatabaseSyncScheduler.cancelPeriodicSync(context)
        }

        if (requireIdle) {
            DatabaseSyncScheduler.scheduleIdleAutoSync(
                context = context,
                requireWifi = requireWifi,
                requireBatteryNotLow = requireBatteryNotLow
            )
        } else {
            DatabaseSyncScheduler.cancelIdleAutoSync(context)
        }

        refreshSyncSettings(context)
    }

    fun triggerWorkManagerSyncNow(
        context: Context,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _isTriggeringWorkManagerSync.value = true
            try {
                DatabaseSyncScheduler.triggerImmediateSync(
                    context = context,
                    triggerSource = "User Triggered WorkManager Sync",
                    requireWifi = _syncSettings.value.isWifiOnly
                )
                val result = repository.syncAllDataToCloud(triggerSource = "Immediate User Sync")
                refreshSyncSettings(context)
                onComplete?.invoke(
                    result.isSuccess,
                    if (result.isSuccess) "Synced ${result.totalItemsSynced} records to Firestore Cloud!" else (result.errorMessage ?: "Sync encountered errors")
                )
            } catch (e: Exception) {
                onComplete?.invoke(false, "Sync failed: ${e.message}")
            } finally {
                _isTriggeringWorkManagerSync.value = false
            }
        }
    }

    fun cancelAllBackgroundSync(context: Context) {
        DatabaseSyncScheduler.cancelAllSync(context)
        refreshSyncSettings(context)
    }

    fun syncAllToCloudFirestore(onComplete: (String) -> Unit) {
        viewModelScope.launch {
            _isCloudSyncing.value = true
            try {
                val result = repository.syncAllDataToCloud(triggerSource = "Direct Manual Cloud Sync")
                onComplete("Synced ${result.syncedMedicines} products, ${result.syncedInvoices} invoices, ${result.syncedRetailers} retailers to Firestore Cloud!")
            } catch (e: Exception) {
                onComplete("Cloud Sync failed: ${e.message}")
            } finally {
                _isCloudSyncing.value = false
            }
        }
    }

    fun restoreFromCloudFirestore(onComplete: (String) -> Unit) {
        viewModelScope.launch {
            _isCloudSyncing.value = true
            try {
                val count = repository.restoreAllDataFromCloud()
                onComplete("Restored $count records from Cloud Firestore!")
            } catch (e: Exception) {
                onComplete("Cloud restore failed: ${e.message}")
            } finally {
                _isCloudSyncing.value = false
            }
        }
    }

    fun getBackupJson(onSuccess: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val backup = repository.exportDatabase()
                val jsonStr = Json { encodeDefaults = true }.encodeToString(com.example.data.db.DatabaseBackup.serializer(), backup)
                onSuccess(jsonStr)
            } catch (e: Exception) {
                onError(e.message ?: "Backup failed")
            }
        }
    }

    fun restoreBackup(jsonStr: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val backup = Json { ignoreUnknownKeys = true }.decodeFromString(com.example.data.db.DatabaseBackup.serializer(), jsonStr)
                repository.importDatabase(backup)
                onSuccess()
            } catch (e: Exception) {
                onError(e.message ?: "Restore failed")
            }
        }
    }

    // ==========================================
    // GST Tax Reporting & Returns (GSTR-1 & 3B)
    // ==========================================
    private val _gstSelectedMonth = MutableStateFlow(Calendar.getInstance().get(Calendar.MONTH) + 1)
    val gstSelectedMonth: StateFlow<Int> = _gstSelectedMonth

    private val _gstSelectedYear = MutableStateFlow(Calendar.getInstance().get(Calendar.YEAR))
    val gstSelectedYear: StateFlow<Int> = _gstSelectedYear

    private val _gstReport = MutableStateFlow<MonthlyGstReport?>(null)
    val gstReport: StateFlow<MonthlyGstReport?> = _gstReport

    private val _isGeneratingGstReport = MutableStateFlow(false)
    val isGeneratingGstReport: StateFlow<Boolean> = _isGeneratingGstReport

    private val _gstErrorMessage = MutableStateFlow<String?>(null)
    val gstErrorMessage: StateFlow<String?> = _gstErrorMessage

    fun setGstPeriod(month: Int, year: Int) {
        _gstSelectedMonth.value = month
        _gstSelectedYear.value = year
        loadMonthlyGstReport(month, year)
    }

    fun loadMonthlyGstReport(
        month: Int = _gstSelectedMonth.value,
        year: Int = _gstSelectedYear.value,
        fetchFromCloudFirst: Boolean = false,
        onComplete: ((MonthlyGstReport?) -> Unit)? = null
    ) {
        viewModelScope.launch {
            _isGeneratingGstReport.value = true
            _gstErrorMessage.value = null
            try {
                val period = GstReportEngine.createTaxPeriod(month, year)

                var allInvoices = withContext(Dispatchers.IO) { repository.invoices.stateIn(viewModelScope).value }
                var allPurchases = withContext(Dispatchers.IO) { repository.purchaseInvoices.stateIn(viewModelScope).value }
                var allReturns = withContext(Dispatchers.IO) { repository.purchaseReturns.stateIn(viewModelScope).value }

                var dataSourceLabel = "Local Room DB Cache"

                if (fetchFromCloudFirst || allInvoices.isEmpty() || allPurchases.isEmpty()) {
                    try {
                        val cloudInvoices = FirestoreManager.fetchInvoicesFromCloud()
                        val cloudPurchases = FirestoreManager.fetchPurchaseInvoicesFromCloud()
                        val cloudReturns = FirestoreManager.fetchPurchaseReturnsFromCloud()

                        if (cloudInvoices.isNotEmpty()) {
                            // Merge without duplicating IDs or invoiceNos
                            val existingNos = allInvoices.map { it.invoiceNo }.toSet()
                            val mergedInvoices = allInvoices.toMutableList()
                            cloudInvoices.forEach { ci ->
                                if (ci.invoiceNo !in existingNos && mergedInvoices.none { it.id == ci.id && ci.id != 0 }) {
                                    mergedInvoices.add(ci)
                                }
                            }
                            allInvoices = mergedInvoices
                        }

                        if (cloudPurchases.isNotEmpty()) {
                            val existingBills = allPurchases.map { it.purchaseBillNo }.toSet()
                            val mergedPurchases = allPurchases.toMutableList()
                            cloudPurchases.forEach { cp ->
                                if (cp.purchaseBillNo !in existingBills && mergedPurchases.none { it.id == cp.id && cp.id != 0 }) {
                                    mergedPurchases.add(cp)
                                }
                            }
                            allPurchases = mergedPurchases
                        }

                        if (cloudReturns.isNotEmpty()) {
                            val existingNotes = allReturns.map { it.creditNoteNo }.toSet()
                            val mergedReturns = allReturns.toMutableList()
                            cloudReturns.forEach { cr ->
                                if (cr.creditNoteNo !in existingNotes && mergedReturns.none { it.id == cr.id && cr.id != 0 }) {
                                    mergedReturns.add(cr)
                                }
                            }
                            allReturns = mergedReturns
                        }

                        dataSourceLabel = "Live Firestore Cloud & Local Room DB"
                    } catch (e: Exception) {
                        Log.e("MainViewModel", "Could not fetch extra cloud GST records: ${e.message}")
                    }
                }

                val report = GstReportEngine.generateMonthlyReport(
                    period = period,
                    allInvoices = allInvoices,
                    allPurchaseInvoices = allPurchases,
                    allPurchaseReturns = allReturns,
                    dataSourceName = dataSourceLabel
                )

                _gstReport.value = report
                onComplete?.invoke(report)
            } catch (e: Exception) {
                _gstErrorMessage.value = e.message ?: "Failed to compute GST report"
                onComplete?.invoke(null)
            } finally {
                _isGeneratingGstReport.value = false
            }
        }
    }

    fun exportGstr1PortalJson(context: Context) {
        val report = _gstReport.value ?: return
        GstExportHelper.exportAndShareGstr1Json(context, report)
    }

    fun exportGstReportCsv(context: Context) {
        val report = _gstReport.value ?: return
        GstExportHelper.exportAndShareGstCsv(context, report)
    }

    fun exportGstReportPdf(context: Context) {
        val report = _gstReport.value ?: return
        GstExportHelper.exportAndShareGstPdf(context, report)
    }

    fun copyGstr1JsonClipboard(context: Context) {
        val report = _gstReport.value ?: return
        GstExportHelper.copyGstr1JsonToClipboard(context, report)
    }

    // ==========================================
    // UNIFIED CREDIT / DEBIT NOTE OPERATIONS (PURCHASE & SALE)
    // ==========================================

    fun processCreditDebitNote(
        note: CreditDebitNote,
        items: List<NoteItem>,
        onSuccess: (CreditDebitNote) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                // Validate 7-day rule for Sale Notes
                if (note.noteType.startsWith("SALE")) {
                    val daysDiff = if (note.originalBillDate > 0L) {
                        (System.currentTimeMillis() - note.originalBillDate) / (1000 * 60 * 60 * 24)
                    } else 0L

                    if (daysDiff > 7) {
                        onError("Cannot issue Sale Note: Original Sale Bill is $daysDiff days old (7-day policy exceeded).")
                        return@launch
                    }
                }

                repository.processCreditDebitNote(note, items)
                onSuccess(note)
            } catch (e: Exception) {
                onError(e.message ?: "Failed to process Credit/Debit Note")
            }
        }
    }

    fun deleteCreditDebitNote(note: CreditDebitNote) {
        viewModelScope.launch {
            repository.deleteCreditDebitNote(note.id)
        }
    }

    // ==========================================
    // ADVANCE PARTY ORDER BOOK & AI EXECUTION
    // ==========================================

    fun parsePartyOrderFromVoiceOrText(
        inputQuery: String,
        onSuccess: (AiParsedPartyOrder) -> Unit,
        onError: (String) -> Unit
    ) {
        if (inputQuery.isBlank()) {
            onError("Order dictation or text cannot be empty.")
            return
        }

        viewModelScope.launch {
            _isProcessingPartyOrder.value = true
            try {
                val currentRetailers = retailers.value
                val currentMeds = medicines.value
                val parsed = AiPartyOrderParser.parseOrderFromVoiceOrText(inputQuery, currentRetailers, currentMeds)
                _parsedPartyOrderDraft.value = parsed
                onSuccess(parsed)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error parsing party order: ${e.message}", e)
                onError(e.message ?: "Failed to parse party order with AI")
            } finally {
                _isProcessingPartyOrder.value = false
            }
        }
    }

    fun parsePartyOrderFromImage(
        base64Image: String,
        mimeType: String = "image/jpeg",
        onSuccess: (AiParsedPartyOrder) -> Unit,
        onError: (String) -> Unit
    ) {
        if (base64Image.isBlank()) {
            onError("Requisition image is empty.")
            return
        }

        viewModelScope.launch {
            _isProcessingPartyOrder.value = true
            try {
                val currentRetailers = retailers.value
                val currentMeds = medicines.value
                val parsed = AiPartyOrderParser.parseOrderFromRequisitionImage(base64Image, mimeType, currentRetailers, currentMeds)
                _parsedPartyOrderDraft.value = parsed
                onSuccess(parsed)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error parsing requisition image: ${e.message}", e)
                onError(e.message ?: "Failed to parse requisition image with AI Vision")
            } finally {
                _isProcessingPartyOrder.value = false
            }
        }
    }

    fun savePartyOrder(
        order: PartyOrder,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.addPartyOrder(order)
                _parsedPartyOrderDraft.value = null
                onSuccess()
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error saving party order: ${e.message}", e)
                onError(e.message ?: "Failed to save party order")
            }
        }
    }

    fun updatePartyOrderStatus(
        id: Int,
        status: String,
        executedInvoiceNo: String = "",
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            try {
                repository.updatePartyOrderStatus(
                    id = id,
                    status = status,
                    executedInvoiceNo = executedInvoiceNo,
                    executedAt = if (status == "EXECUTED") System.currentTimeMillis() else 0L
                )
                onSuccess()
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error updating party order status: ${e.message}", e)
            }
        }
    }

    fun deletePartyOrder(id: Int, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                repository.deletePartyOrder(id)
                onSuccess()
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error deleting party order: ${e.message}", e)
            }
        }
    }

    fun executePartyOrderToGstInvoice(
        order: PartyOrder,
        onSuccess: (Invoice) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isProcessingPartyOrder.value = true
            try {
                val invoice = repository.executePartyOrderToInvoice(order)
                onSuccess(invoice)
            } catch (e: Exception) {
                Log.e("MainViewModel", "Error executing party order: ${e.message}", e)
                onError(e.message ?: "Failed to execute order into GST Invoice")
            } finally {
                _isProcessingPartyOrder.value = false
            }
        }
    }

    fun clearPartyOrderDraft() {
        _parsedPartyOrderDraft.value = null
    }
}

class MainViewModelFactory(private val repository: AppRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
