package com.example.data.models

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class BatchUpdateStatus {
    PENDING_REVIEW,
    AUTO_APPLIED,
    COMMITTED,
    SKIPPED,
    ERROR
}

@Serializable
enum class BatchCommitStrategy {
    UPDATE_EXISTING_RECORD,      // Updates batch, expiry and adds quantity to existing medicine
    REPLACE_STOCK_WITH_VERIFIED, // Updates batch, expiry and sets exact stock to verified count
    CREATE_NEW_BATCH_ENTRY       // Creates a new separate inventory item for this batch
}

@Serializable
data class BatchScannedMedicineItem(
    val id: String = UUID.randomUUID().toString(),
    val rawQrPayload: String = "",
    val scanTimestamp: Long = System.currentTimeMillis(),
    val medicineName: String = "",
    val manufacturer: String = "",
    val genericComposition: String = "",
    val category: String = "Tablets",
    val barcode: String = "",
    val scannedBatchNumber: String = "",
    val scannedExpiryDate: String = "", // e.g. "12/2027" or "08/26"
    val mrp: Double = 0.0,
    val purchaseRate: Double = 0.0,
    val wholesaleRate: Double = 0.0,
    val gstRate: Double = 12.0,
    val quantityToUpdate: Int = 10,
    val isDatabaseMatched: Boolean = false,
    val matchedMedicineId: Int? = null,
    val matchedMedicineName: String? = null,
    val existingInventoryBatch: String = "",
    val existingInventoryExpiry: String = "",
    val existingInventoryStock: Int = 0,
    val status: BatchUpdateStatus = BatchUpdateStatus.PENDING_REVIEW,
    val statusMessage: String = "",
    val isNearExpiryOrExpired: Boolean = false,
    val expiryAlertLabel: String = "",
    val parsedFormat: String = "GS1 2D QR / DataMatrix"
)

@Serializable
data class BatchProcessingSummary(
    val totalScanned: Int = 0,
    val totalUpdated: Int = 0,
    val totalCreatedNew: Int = 0,
    val totalQuantityAdjusted: Int = 0,
    val totalInventoryValueDelta: Double = 0.0,
    val expiredCount: Int = 0,
    val nearExpiryCount: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)
