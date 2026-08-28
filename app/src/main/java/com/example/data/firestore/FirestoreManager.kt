package com.example.data.firestore

import android.util.Log
import com.example.data.db.Invoice
import com.example.data.db.LedgerTransaction
import com.example.data.db.Medicine
import com.example.data.db.PurchaseInvoice
import com.example.data.db.PurchaseReturn
import com.example.data.db.Retailer
import com.example.data.db.Supplier
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
import java.util.Locale

object FirestoreManager {
    private const val TAG = "FirestoreManager"
    private const val COLLECTION_MEDICINES = "medicines"
    private const val COLLECTION_INVOICES = "invoices"
    private const val COLLECTION_RETAILERS = "retailers"
    private const val COLLECTION_SUPPLIERS = "suppliers"
    private const val COLLECTION_PURCHASE_INVOICES = "purchase_invoices"
    private const val COLLECTION_PURCHASE_RETURNS = "purchase_returns"
    private const val COLLECTION_TRANSACTIONS = "transactions"
    private const val COLLECTION_SYNC_METADATA = "sync_metadata"

    val firestore: FirebaseFirestore?
        get() = try {
            FirebaseFirestore.getInstance()
        } catch (e: Throwable) {
            Log.w(TAG, "FirebaseFirestore not accessible: ${e.message}")
            null
        }

    private fun logFirestoreNotice(action: String, e: Exception) {
        if (e is FirebaseFirestoreException && (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED || e.code == FirebaseFirestoreException.Code.UNAUTHENTICATED)) {
            Log.w(TAG, "$action: Cloud access requires sign-in or permissions (${e.code})")
        } else {
            Log.w(TAG, "$action: ${e.message}")
        }
    }

    /**
     * Upload or update a medicine product in Cloud Firestore
     */
    suspend fun saveMedicineToCloud(medicine: Medicine): Boolean {
        val db = firestore ?: return false
        return try {
            val docId = if (medicine.barcode.isNotBlank()) {
                medicine.barcode
            } else if (medicine.id > 0) {
                "MED_${medicine.id}"
            } else {
                "${medicine.name.trim().lowercase(Locale.ROOT)}_${medicine.batch.trim()}"
            }

            val data = hashMapOf(
                "id" to medicine.id,
                "name" to medicine.name,
                "manufacturer" to medicine.manufacturer,
                "batch" to medicine.batch,
                "expiry" to medicine.expiry,
                "purchaseRate" to medicine.purchaseRate,
                "wholesaleRate" to medicine.wholesaleRate,
                "mrp" to medicine.mrp,
                "stockQty" to medicine.stockQty,
                "gstRate" to medicine.gstRate,
                "composition" to medicine.composition,
                "category" to medicine.category,
                "barcode" to medicine.barcode,
                "updatedAt" to System.currentTimeMillis()
            )

            db.collection(COLLECTION_MEDICINES)
                .document(docId)
                .set(data, SetOptions.merge())
                .await()

            Log.d(TAG, "Medicine saved to Firestore: ${medicine.name}")
            true
        } catch (e: Exception) {
            logFirestoreNotice("Error saving medicine to Firestore", e)
            false
        }
    }

    /**
     * Upload or update an invoice in Cloud Firestore
     */
    suspend fun saveInvoiceToCloud(invoice: Invoice): Boolean {
        val db = firestore ?: return false
        return try {
            val docId = if (invoice.invoiceNo.isNotBlank()) {
                invoice.invoiceNo.replace("/", "_")
            } else {
                "INV_${invoice.id}"
            }

            val data = hashMapOf(
                "id" to invoice.id,
                "invoiceNo" to invoice.invoiceNo,
                "retailerId" to invoice.retailerId,
                "retailerName" to invoice.retailerName,
                "customerAddress" to invoice.customerAddress,
                "customerPhone" to invoice.customerPhone,
                "customerGstin" to invoice.customerGstin,
                "customerBcdaNo" to invoice.customerBcdaNo,
                "date" to invoice.date,
                "totalAmount" to invoice.totalAmount,
                "totalGst" to invoice.totalGst,
                "grossAmount" to invoice.grossAmount,
                "discountAmount" to invoice.discountAmount,
                "cgstAmount" to invoice.cgstAmount,
                "sgstAmount" to invoice.sgstAmount,
                "roundOff" to invoice.roundOff,
                "paymentMode" to invoice.paymentMode,
                "status" to invoice.status,
                "itemsJson" to invoice.itemsJson,
                "receivedByName" to invoice.receivedByName,
                "deliveredAt" to invoice.deliveredAt,
                "hasSignature" to (invoice.signatureBlob != null && invoice.signatureBlob.isNotEmpty()),
                "updatedAt" to System.currentTimeMillis()
            )

            db.collection(COLLECTION_INVOICES)
                .document(docId)
                .set(data, SetOptions.merge())
                .await()

            Log.d(TAG, "Invoice saved to Firestore: ${invoice.invoiceNo}")
            true
        } catch (e: Exception) {
            logFirestoreNotice("Error saving invoice to Firestore", e)
            false
        }
    }

    /**
     * Upload or update a retailer in Cloud Firestore
     */
    suspend fun saveRetailerToCloud(retailer: Retailer): Boolean {
        val db = firestore ?: return false
        return try {
            val docId = "RET_${retailer.id}"
            val data = hashMapOf(
                "id" to retailer.id,
                "name" to retailer.name,
                "gstin" to retailer.gstin,
                "phone" to retailer.phone,
                "outstanding" to retailer.outstanding,
                "drugLicenseNo" to retailer.drugLicenseNo,
                "panNo" to retailer.panNo,
                "address" to retailer.address,
                "pincode" to retailer.pincode,
                "contactPerson" to retailer.contactPerson,
                "bcdaNo" to retailer.bcdaNo,
                "verificationStatus" to retailer.verificationStatus,
                "verifiedSource" to retailer.verifiedSource,
                "verificationDate" to retailer.verificationDate,
                "notes" to retailer.notes,
                "updatedAt" to System.currentTimeMillis()
            )

            db.collection(COLLECTION_RETAILERS)
                .document(docId)
                .set(data, SetOptions.merge())
                .await()
            true
        } catch (e: Exception) {
            logFirestoreNotice("Error saving retailer to Firestore", e)
            false
        }
    }

    /**
     * Upload or update a supplier in Cloud Firestore
     */
    suspend fun saveSupplierToCloud(supplier: Supplier): Boolean {
        val db = firestore ?: return false
        return try {
            val docId = if (supplier.id > 0) "SUP_${supplier.id}" else "SUP_${supplier.name.replace(" ", "_").lowercase(Locale.ROOT)}"
            val data = hashMapOf(
                "id" to supplier.id,
                "name" to supplier.name,
                "gstin" to supplier.gstin,
                "phone" to supplier.phone,
                "outstanding" to supplier.outstanding,
                "companyName" to supplier.companyName,
                "email" to supplier.email,
                "contactPerson" to supplier.contactPerson,
                "contactPersonPhone" to supplier.contactPersonPhone,
                "drugLicenseNo" to supplier.drugLicenseNo,
                "address" to supplier.address,
                "bankName" to supplier.bankName,
                "bankAccountNo" to supplier.bankAccountNo,
                "bankIfsc" to supplier.bankIfsc,
                "upiId" to supplier.upiId,
                "preferredPaymentMethod" to supplier.preferredPaymentMethod,
                "creditLimit" to supplier.creditLimit,
                "creditDays" to supplier.creditDays,
                "cashDiscountPercent" to supplier.cashDiscountPercent,
                "paymentTerms" to supplier.paymentTerms,
                "rating" to supplier.rating,
                "notes" to supplier.notes,
                "status" to supplier.status,
                "lastPaymentDate" to supplier.lastPaymentDate,
                "lastPaymentAmount" to supplier.lastPaymentAmount,
                "lastReminderSentDate" to supplier.lastReminderSentDate,
                "reminderCount" to supplier.reminderCount,
                "updatedAt" to System.currentTimeMillis()
            )

            db.collection(COLLECTION_SUPPLIERS)
                .document(docId)
                .set(data, SetOptions.merge())
                .await()
            true
        } catch (e: Exception) {
            logFirestoreNotice("Error saving supplier to Firestore", e)
            false
        }
    }

    /**
     * Upload or update a purchase invoice in Cloud Firestore
     */
    suspend fun savePurchaseInvoiceToCloud(invoice: PurchaseInvoice): Boolean {
        val db = firestore ?: return false
        return try {
            val docId = if (invoice.purchaseBillNo.isNotBlank()) {
                invoice.purchaseBillNo.replace("/", "_")
            } else {
                "PUR_${invoice.id}"
            }

            val data = hashMapOf(
                "id" to invoice.id,
                "purchaseBillNo" to invoice.purchaseBillNo,
                "supplierId" to invoice.supplierId,
                "supplierName" to invoice.supplierName,
                "supplierGstin" to invoice.supplierGstin,
                "supplierPhone" to invoice.supplierPhone,
                "date" to invoice.date,
                "totalAmount" to invoice.totalAmount,
                "totalGst" to invoice.totalGst,
                "itemsJson" to invoice.itemsJson,
                "status" to invoice.status,
                "updatedAt" to System.currentTimeMillis()
            )

            db.collection(COLLECTION_PURCHASE_INVOICES)
                .document(docId)
                .set(data, SetOptions.merge())
                .await()
            true
        } catch (e: Exception) {
            logFirestoreNotice("Error saving purchase invoice to Firestore", e)
            false
        }
    }

    /**
     * Upload or update a purchase return / credit note in Cloud Firestore
     */
    suspend fun savePurchaseReturnToCloud(purchaseReturn: PurchaseReturn): Boolean {
        val db = firestore ?: return false
        return try {
            val docId = if (purchaseReturn.creditNoteNo.isNotBlank()) {
                purchaseReturn.creditNoteNo.replace("/", "_")
            } else {
                "RET_${purchaseReturn.id}"
            }

            val data = hashMapOf(
                "id" to purchaseReturn.id,
                "creditNoteNo" to purchaseReturn.creditNoteNo,
                "originalPurchaseBillNo" to purchaseReturn.originalPurchaseBillNo,
                "originalPurchaseDate" to purchaseReturn.originalPurchaseDate,
                "supplierId" to purchaseReturn.supplierId,
                "supplierName" to purchaseReturn.supplierName,
                "supplierGstin" to purchaseReturn.supplierGstin,
                "supplierPhone" to purchaseReturn.supplierPhone,
                "date" to purchaseReturn.date,
                "taxableAmount" to purchaseReturn.taxableAmount,
                "cgstAmount" to purchaseReturn.cgstAmount,
                "sgstAmount" to purchaseReturn.sgstAmount,
                "roundOff" to purchaseReturn.roundOff,
                "grandTotalCredit" to purchaseReturn.grandTotalCredit,
                "reason" to purchaseReturn.reason,
                "status" to purchaseReturn.status,
                "itemsJson" to purchaseReturn.itemsJson,
                "updatedAt" to System.currentTimeMillis()
            )

            db.collection(COLLECTION_PURCHASE_RETURNS)
                .document(docId)
                .set(data, SetOptions.merge())
                .await()
            true
        } catch (e: Exception) {
            logFirestoreNotice("Error saving purchase return to Firestore", e)
            false
        }
    }

    /**
     * Upload or update a ledger transaction in Cloud Firestore
     */
    suspend fun saveTransactionToCloud(transaction: LedgerTransaction): Boolean {
        val db = firestore ?: return false
        return try {
            val docId = "TXN_${transaction.id}_${transaction.date}"
            val data = hashMapOf(
                "id" to transaction.id,
                "type" to transaction.type,
                "referenceId" to transaction.referenceId,
                "referenceName" to transaction.referenceName,
                "amount" to transaction.amount,
                "date" to transaction.date,
                "updatedAt" to System.currentTimeMillis()
            )

            db.collection(COLLECTION_TRANSACTIONS)
                .document(docId)
                .set(data, SetOptions.merge())
                .await()
            true
        } catch (e: Exception) {
            logFirestoreNotice("Error saving transaction to Firestore", e)
            false
        }
    }

    /**
     * Records sync execution metadata in Cloud Firestore for audit trail
     */
    suspend fun logSyncMetadata(result: SyncResult, syncTrigger: String) {
        val db = firestore ?: return
        try {
            val docId = "SYNC_${System.currentTimeMillis()}"
            val data = hashMapOf(
                "timestamp" to result.syncTimestamp,
                "trigger" to syncTrigger,
                "syncedMedicines" to result.syncedMedicines,
                "syncedInvoices" to result.syncedInvoices,
                "syncedRetailers" to result.syncedRetailers,
                "syncedSuppliers" to result.syncedSuppliers,
                "syncedPurchaseInvoices" to result.syncedPurchaseInvoices,
                "syncedPurchaseReturns" to result.syncedPurchaseReturns,
                "syncedTransactions" to result.syncedTransactions,
                "totalItemsSynced" to result.totalItemsSynced,
                "isSuccess" to result.isSuccess,
                "errorMessage" to (result.errorMessage ?: "")
            )
            db.collection(COLLECTION_SYNC_METADATA)
                .document(docId)
                .set(data)
                .await()
        } catch (e: Exception) {
            logFirestoreNotice("Failed to log sync metadata", e)
        }
    }

    /**
     * Query Firestore specifically for products where stockQty is less than or equal to threshold
     */
    suspend fun queryLowStockMedicinesFromCloud(threshold: Int): List<Medicine> {
        val db = firestore ?: return emptyList()
        return try {
            // First fetch all medicines from collection, then filter and sort by lowest stock first
            val snapshot = db.collection(COLLECTION_MEDICINES).get().await()
            val list = snapshot.documents.mapNotNull { doc ->
                try {
                    val stock = (doc.getLong("stockQty") ?: 0).toInt()
                    val name = doc.getString("name") ?: ""
                    if (name.isBlank()) return@mapNotNull null

                    Medicine(
                        id = (doc.getLong("id") ?: 0).toInt(),
                        name = name,
                        manufacturer = doc.getString("manufacturer") ?: "",
                        batch = doc.getString("batch") ?: "",
                        expiry = doc.getString("expiry") ?: "",
                        purchaseRate = doc.getDouble("purchaseRate") ?: 0.0,
                        wholesaleRate = doc.getDouble("wholesaleRate") ?: 0.0,
                        mrp = doc.getDouble("mrp") ?: 0.0,
                        stockQty = stock,
                        gstRate = doc.getDouble("gstRate") ?: 5.0,
                        composition = doc.getString("composition") ?: "",
                        category = doc.getString("category") ?: "Tablets",
                        barcode = doc.getString("barcode") ?: ""
                    )
                } catch (e: Exception) {
                    null
                }
            }
            list.filter { it.stockQty <= threshold }.sortedBy { it.stockQty }
        } catch (e: Exception) {
            logFirestoreNotice("Error querying low stock medicines from Firestore", e)
            emptyList()
        }
    }

    /**
     * Real-time listener for Firestore medicines collection that invokes callback with low-stock items
     */
    fun listenToLowStockMedicines(
        threshold: Int,
        onUpdate: (List<Medicine>) -> Unit,
        onError: ((Exception) -> Unit)? = null
    ): com.google.firebase.firestore.ListenerRegistration? {
        val db = firestore ?: return null
        return try {
            db.collection(COLLECTION_MEDICINES)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        logFirestoreNotice("Firestore stock snapshot listener notice", error)
                        onError?.invoke(error)
                        return@addSnapshotListener
                    }
                    if (snapshot != null) {
                        val lowStockList = snapshot.documents.mapNotNull { doc ->
                            try {
                                val stock = (doc.getLong("stockQty") ?: 0).toInt()
                                val name = doc.getString("name") ?: ""
                                if (name.isBlank()) return@mapNotNull null

                                Medicine(
                                    id = (doc.getLong("id") ?: 0).toInt(),
                                    name = name,
                                    manufacturer = doc.getString("manufacturer") ?: "",
                                    batch = doc.getString("batch") ?: "",
                                    expiry = doc.getString("expiry") ?: "",
                                    purchaseRate = doc.getDouble("purchaseRate") ?: 0.0,
                                    wholesaleRate = doc.getDouble("wholesaleRate") ?: 0.0,
                                    mrp = doc.getDouble("mrp") ?: 0.0,
                                    stockQty = stock,
                                    gstRate = doc.getDouble("gstRate") ?: 5.0,
                                    composition = doc.getString("composition") ?: "",
                                    category = doc.getString("category") ?: "Tablets",
                                    barcode = doc.getString("barcode") ?: ""
                                )
                            } catch (e: Exception) {
                                null
                            }
                        }.filter { it.stockQty <= threshold }.sortedBy { it.stockQty }

                        onUpdate(lowStockList)
                    }
                }
        } catch (e: Exception) {
            logFirestoreNotice("Failed to attach stock listener", e)
            null
        }
    }

    /**
     * Fetch all medicines from Cloud Firestore
     */
    suspend fun fetchMedicinesFromCloud(): List<Medicine> {
        val db = firestore ?: return emptyList()
        return try {
            val snapshot = db.collection(COLLECTION_MEDICINES).get().await()
            snapshot.documents.mapNotNull { doc ->
                try {
                    Medicine(
                        id = (doc.getLong("id") ?: 0).toInt(),
                        name = doc.getString("name") ?: "",
                        manufacturer = doc.getString("manufacturer") ?: "",
                        batch = doc.getString("batch") ?: "",
                        expiry = doc.getString("expiry") ?: "",
                        purchaseRate = doc.getDouble("purchaseRate") ?: 0.0,
                        wholesaleRate = doc.getDouble("wholesaleRate") ?: 0.0,
                        mrp = doc.getDouble("mrp") ?: 0.0,
                        stockQty = (doc.getLong("stockQty") ?: 0).toInt(),
                        gstRate = doc.getDouble("gstRate") ?: 5.0,
                        composition = doc.getString("composition") ?: "",
                        category = doc.getString("category") ?: "Tablets",
                        barcode = doc.getString("barcode") ?: ""
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            logFirestoreNotice("Error fetching medicines from Firestore", e)
            emptyList()
        }
    }

    /**
     * Fetch all invoices from Cloud Firestore
     */
    suspend fun fetchInvoicesFromCloud(): List<Invoice> {
        val db = firestore ?: return emptyList()
        return try {
            val snapshot = db.collection(COLLECTION_INVOICES).get().await()
            snapshot.documents.mapNotNull { doc ->
                try {
                    Invoice(
                        id = (doc.getLong("id") ?: 0).toInt(),
                        invoiceNo = doc.getString("invoiceNo") ?: "",
                        retailerId = (doc.getLong("retailerId") ?: 0).toInt(),
                        retailerName = doc.getString("retailerName") ?: "",
                        customerAddress = doc.getString("customerAddress") ?: "",
                        customerPhone = doc.getString("customerPhone") ?: "",
                        customerGstin = doc.getString("customerGstin") ?: "",
                        customerBcdaNo = doc.getString("customerBcdaNo") ?: "",
                        date = doc.getLong("date") ?: System.currentTimeMillis(),
                        totalAmount = doc.getDouble("totalAmount") ?: 0.0,
                        totalGst = doc.getDouble("totalGst") ?: 0.0,
                        grossAmount = doc.getDouble("grossAmount") ?: 0.0,
                        discountAmount = doc.getDouble("discountAmount") ?: 0.0,
                        cgstAmount = doc.getDouble("cgstAmount") ?: 0.0,
                        sgstAmount = doc.getDouble("sgstAmount") ?: 0.0,
                        roundOff = doc.getDouble("roundOff") ?: 0.0,
                        paymentMode = doc.getString("paymentMode") ?: "CASH",
                        status = doc.getString("status") ?: "Paid",
                        itemsJson = doc.getString("itemsJson") ?: "[]",
                        receivedByName = doc.getString("receivedByName") ?: "",
                        deliveredAt = doc.getLong("deliveredAt") ?: 0L,
                        signatureBlob = null
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            logFirestoreNotice("Error fetching invoices from Firestore", e)
            emptyList()
        }
    }

    /**
     * Fetch all suppliers from Cloud Firestore
     */
    suspend fun fetchSuppliersFromCloud(): List<Supplier> {
        val db = firestore ?: return emptyList()
        return try {
            val snapshot = db.collection(COLLECTION_SUPPLIERS).get().await()
            snapshot.documents.mapNotNull { doc ->
                try {
                    val name = doc.getString("name") ?: ""
                    if (name.isBlank()) return@mapNotNull null

                    Supplier(
                        id = (doc.getLong("id") ?: 0).toInt(),
                        name = name,
                        phone = doc.getString("phone") ?: "",
                        gstin = doc.getString("gstin") ?: "",
                        outstanding = doc.getDouble("outstanding") ?: 0.0,
                        companyName = doc.getString("companyName") ?: "",
                        email = doc.getString("email") ?: "",
                        contactPerson = doc.getString("contactPerson") ?: "",
                        contactPersonPhone = doc.getString("contactPersonPhone") ?: "",
                        drugLicenseNo = doc.getString("drugLicenseNo") ?: "",
                        address = doc.getString("address") ?: "",
                        bankName = doc.getString("bankName") ?: "",
                        bankAccountNo = doc.getString("bankAccountNo") ?: "",
                        bankIfsc = doc.getString("bankIfsc") ?: "",
                        upiId = doc.getString("upiId") ?: "",
                        preferredPaymentMethod = doc.getString("preferredPaymentMethod") ?: "NEFT/RTGS",
                        creditLimit = doc.getDouble("creditLimit") ?: 150000.0,
                        creditDays = (doc.getLong("creditDays") ?: 30).toInt(),
                        cashDiscountPercent = doc.getDouble("cashDiscountPercent") ?: 0.0,
                        paymentTerms = doc.getString("paymentTerms") ?: "Net 30 Days",
                        rating = doc.getDouble("rating") ?: 5.0,
                        notes = doc.getString("notes") ?: "",
                        status = doc.getString("status") ?: "Active",
                        lastPaymentDate = doc.getLong("lastPaymentDate") ?: 0L,
                        lastPaymentAmount = doc.getDouble("lastPaymentAmount") ?: 0.0,
                        lastReminderSentDate = doc.getLong("lastReminderSentDate") ?: 0L,
                        reminderCount = (doc.getLong("reminderCount") ?: 0).toInt()
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            logFirestoreNotice("Error fetching suppliers from Firestore", e)
            emptyList()
        }
    }

    /**
     * Fetch all purchase invoices from Cloud Firestore
     */
    suspend fun fetchPurchaseInvoicesFromCloud(): List<PurchaseInvoice> {
        val db = firestore ?: return emptyList()
        return try {
            val snapshot = db.collection(COLLECTION_PURCHASE_INVOICES).get().await()
            snapshot.documents.mapNotNull { doc ->
                try {
                    PurchaseInvoice(
                        id = (doc.getLong("id") ?: 0).toInt(),
                        purchaseBillNo = doc.getString("purchaseBillNo") ?: "",
                        supplierId = (doc.getLong("supplierId") ?: 0).toInt(),
                        supplierName = doc.getString("supplierName") ?: "",
                        supplierGstin = doc.getString("supplierGstin") ?: "",
                        supplierPhone = doc.getString("supplierPhone") ?: "",
                        date = doc.getLong("date") ?: System.currentTimeMillis(),
                        totalAmount = doc.getDouble("totalAmount") ?: 0.0,
                        totalGst = doc.getDouble("totalGst") ?: 0.0,
                        itemsJson = doc.getString("itemsJson") ?: "[]",
                        status = doc.getString("status") ?: "Received"
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            logFirestoreNotice("Error fetching purchase invoices from Firestore", e)
            emptyList()
        }
    }

    /**
     * Fetch all purchase returns from Cloud Firestore
     */
    suspend fun fetchPurchaseReturnsFromCloud(): List<PurchaseReturn> {
        val db = firestore ?: return emptyList()
        return try {
            val snapshot = db.collection(COLLECTION_PURCHASE_RETURNS).get().await()
            snapshot.documents.mapNotNull { doc ->
                try {
                    PurchaseReturn(
                        id = (doc.getLong("id") ?: 0).toInt(),
                        creditNoteNo = doc.getString("creditNoteNo") ?: "",
                        originalPurchaseBillNo = doc.getString("originalPurchaseBillNo") ?: "",
                        originalPurchaseDate = doc.getLong("originalPurchaseDate") ?: 0L,
                        supplierId = (doc.getLong("supplierId") ?: 0).toInt(),
                        supplierName = doc.getString("supplierName") ?: "",
                        supplierGstin = doc.getString("supplierGstin") ?: "",
                        supplierPhone = doc.getString("supplierPhone") ?: "",
                        date = doc.getLong("date") ?: System.currentTimeMillis(),
                        taxableAmount = doc.getDouble("taxableAmount") ?: 0.0,
                        cgstAmount = doc.getDouble("cgstAmount") ?: 0.0,
                        sgstAmount = doc.getDouble("sgstAmount") ?: 0.0,
                        roundOff = doc.getDouble("roundOff") ?: 0.0,
                        grandTotalCredit = doc.getDouble("grandTotalCredit") ?: 0.0,
                        reason = doc.getString("reason") ?: "Expired Stock",
                        status = doc.getString("status") ?: "Credit Note Issued",
                        itemsJson = doc.getString("itemsJson") ?: "[]"
                    )
                } catch (e: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            logFirestoreNotice("Error fetching purchase returns from Firestore", e)
            emptyList()
        }
    }

    /**
     * Bulk sync all local Room database changes to Cloud Firestore
     */
    suspend fun syncAllToCloud(
        medicines: List<Medicine>,
        invoices: List<Invoice>,
        retailers: List<Retailer>,
        suppliers: List<Supplier>,
        purchaseInvoices: List<PurchaseInvoice> = emptyList(),
        purchaseReturns: List<PurchaseReturn> = emptyList(),
        transactions: List<LedgerTransaction> = emptyList(),
        triggerSource: String = "Manual"
    ): SyncResult {
        var syncedMeds = 0
        var syncedInvs = 0
        var syncedRets = 0
        var syncedSups = 0
        var syncedPurchases = 0
        var syncedReturns = 0
        var syncedTxns = 0
        var errorMessage: String? = null

        try {
            for (med in medicines) {
                if (saveMedicineToCloud(med)) syncedMeds++
            }
            for (inv in invoices) {
                if (saveInvoiceToCloud(inv)) syncedInvs++
            }
            for (ret in retailers) {
                if (saveRetailerToCloud(ret)) syncedRets++
            }
            for (sup in suppliers) {
                if (saveSupplierToCloud(sup)) syncedSups++
            }
            for (pur in purchaseInvoices) {
                if (savePurchaseInvoiceToCloud(pur)) syncedPurchases++
            }
            for (ret in purchaseReturns) {
                if (savePurchaseReturnToCloud(ret)) syncedReturns++
            }
            for (txn in transactions) {
                if (saveTransactionToCloud(txn)) syncedTxns++
            }
        } catch (e: Exception) {
            errorMessage = e.message
            Log.e(TAG, "Error during bulk sync to Firestore: ${e.message}", e)
        }

        val totalSynced = syncedMeds + syncedInvs + syncedRets + syncedSups + syncedPurchases + syncedReturns + syncedTxns
        val result = SyncResult(
            syncedMedicines = syncedMeds,
            syncedInvoices = syncedInvs,
            syncedRetailers = syncedRets,
            syncedSuppliers = syncedSups,
            syncedPurchaseInvoices = syncedPurchases,
            syncedPurchaseReturns = syncedReturns,
            syncedTransactions = syncedTxns,
            totalItemsSynced = totalSynced,
            isSuccess = errorMessage == null,
            errorMessage = errorMessage,
            syncTimestamp = System.currentTimeMillis()
        )

        logSyncMetadata(result, triggerSource)
        return result
    }
}

data class SyncResult(
    val syncedMedicines: Int = 0,
    val syncedInvoices: Int = 0,
    val syncedRetailers: Int = 0,
    val syncedSuppliers: Int = 0,
    val syncedPurchaseInvoices: Int = 0,
    val syncedPurchaseReturns: Int = 0,
    val syncedTransactions: Int = 0,
    val totalItemsSynced: Int = 0,
    val isSuccess: Boolean = true,
    val errorMessage: String? = null,
    val syncTimestamp: Long = System.currentTimeMillis()
)
