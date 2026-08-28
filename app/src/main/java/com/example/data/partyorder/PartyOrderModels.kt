package com.example.data.partyorder

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "party_orders")
data class PartyOrder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val orderNo: String, // e.g. "APO-2026-0827-01"
    val retailerId: Int = 0,
    val retailerName: String,
    val retailerPhone: String = "",
    val retailerGstin: String = "",
    val retailerAddress: String = "",
    val retailerBcdaNo: String = "",
    val orderDate: Long = System.currentTimeMillis(),
    val deliveryTargetDate: Long = System.currentTimeMillis(),
    val deliveryTimeSlot: String = "Morning (10:00 AM - 1:00 PM)", // Morning, Afternoon, Evening, Urgent STAT
    val priority: String = "REGULAR", // URGENT, REGULAR, BULK_DEAL, SCHEDULED
    val bookingSource: String = "AI_VOICE", // AI_VOICE, AI_OCR_PRESCRIPTION, AI_TEXT, WHATSAPP, FIELD_REP, DIRECT_COUNTER
    val status: String = "BOOKED", // BOOKED, ALLOCATED, OUT_FOR_DELIVERY, EXECUTED, CANCELLED
    val itemsJson: String = "[]", // Serialized List<PartyOrderItem>
    val subtotalTaxable: Double = 0.0,
    val totalGst: Double = 0.0,
    val discountAmount: Double = 0.0,
    val roundOff: Double = 0.0,
    val grandTotal: Double = 0.0,
    val advancePaidAmount: Double = 0.0,
    val advancePaymentMode: String = "NONE", // NONE, CASH, UPI, CHEQUE, BANK_TRANSFER
    val advancePaymentRef: String = "",
    val balanceDue: Double = 0.0,
    val notes: String = "",
    val salesRepName: String = "Field Sales Rep",
    val executedInvoiceNo: String = "",
    val executedAt: Long = 0L,
    val routeArea: String = "Budge Budge" // Budge Budge, Achipur, Maheshtala, Pujali, Batanagar, Kolkata
)

@Serializable
data class PartyOrderItem(
    val medicineId: Int = 0,
    val name: String,
    val genericName: String = "",
    val manufacturer: String = "",
    val batch: String = "",
    val expiry: String = "",
    val orderedQty: Int = 1,
    val freeQty: Int = 0,
    val unit: String = "10'S",
    val mrp: Double = 0.0,
    val rate: Double = 0.0, // Wholesale selling rate to party
    val discountPercent: Double = 0.0,
    val gstPercent: Double = 12.0,
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val availableStockQty: Int = 0,
    val isStockShortage: Boolean = false,
    val aiSuggestedSubstitute: String = "",
    val aiSubstituteAvailableQty: Int = 0,
    val aiSubstituteRate: Double = 0.0,
    val isSubstituteApplied: Boolean = false
)

@Serializable
data class AiParsedPartyOrder(
    val retailerName: String = "",
    val retailerPhone: String = "",
    val retailerAddress: String = "",
    val deliveryDateDescription: String = "Today",
    val deliveryTimeSlot: String = "Morning (10:00 AM - 1:00 PM)",
    val priority: String = "REGULAR",
    val advancePaidAmount: Double = 0.0,
    val advancePaymentMode: String = "NONE",
    val advancePaymentRef: String = "",
    val specialNotes: String = "",
    val salesRepName: String = "",
    val items: List<AiParsedPartyItem> = emptyList(),
    val aiConfidenceScore: Double = 0.95,
    val aiSummary: String = ""
)

@Serializable
data class AiParsedPartyItem(
    val medicineName: String,
    val genericName: String = "",
    val manufacturer: String = "",
    val quantity: Int = 1,
    val freeQuantity: Int = 0,
    val unit: String = "10'S",
    val requestedBrand: String = "",
    val estimatedRate: Double = 0.0,
    val estimatedMrp: Double = 0.0,
    val discountPercent: Double = 0.0,
    val gstPercent: Double = 12.0,
    val matchedMedicineId: Int = 0,
    val isAvailableInStock: Boolean = true,
    val availableStock: Int = 0,
    val substituteSuggestion: String = "",
    val substituteAvailableQty: Int = 0,
    val substituteRate: Double = 0.0
)

enum class PartyOrderStatus(val label: String, val colorHex: Long) {
    BOOKED("📝 Booked (অপেক্ষমান)", 0xFF0284C7),
    ALLOCATED("📦 Packed & Ready", 0xFF8B5CF6),
    OUT_FOR_DELIVERY("🚚 Out for Delivery", 0xFFD97706),
    EXECUTED("✅ Invoiced & Settled", 0xFF16A34A),
    CANCELLED("❌ Cancelled", 0xFFDC2626)
}

enum class OrderPriority(val label: String, val colorHex: Long) {
    URGENT("⚡ URGENT / STAT", 0xFFDC2626),
    REGULAR("Standard", 0xFF0284C7),
    BULK_DEAL("🏷️ Bulk Deal Scheme", 0xFF7C3AED),
    SCHEDULED("📅 Scheduled Delivery", 0xFF059669)
}
