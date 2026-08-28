package com.example.data.reorder

import com.example.data.db.Medicine
import com.example.data.db.PurchaseInvoice
import com.example.data.db.PurchaseItem
import com.example.data.db.Supplier
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.builtins.ListSerializer
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Historical product summary extracted from previous purchase invoices for a supplier.
 */
@Serializable
data class ProcuredMedicineSummary(
    val name: String,
    val manufacturer: String = "",
    val composition: String = "",
    val lastBatch: String = "",
    val lastExpiry: String = "",
    val lastPurchaseRate: Double = 0.0,
    val avgPurchaseRate: Double = 0.0,
    val mrp: Double = 0.0,
    val gstRate: Double = 5.0,
    val totalUnitsPurchased: Int = 0,
    val purchaseCount: Int = 0,
    val lastPurchaseDate: Long = 0L,
    val lastPurchaseBillNo: String = "",
    val currentStockQty: Int = 0
)

/**
 * Comprehensive profile of a Wholesaler / Distributor linked to their purchase history.
 */
data class WholesalerProfile(
    val supplier: Supplier,
    val purchaseInvoices: List<PurchaseInvoice> = emptyList(),
    val procuredMedicines: List<ProcuredMedicineSummary> = emptyList(),
    val totalSpend: Double = 0.0,
    val totalInvoicesCount: Int = 0,
    val totalUnitsProcured: Int = 0,
    val lastOrderDate: Long = 0L,
    val creditUtilizationPercent: Double = 0.0,
    val isNearCreditLimit: Boolean = false,
    val isOverdue: Boolean = false,
    val pendingReorderItemCount: Int = 0
)

enum class ReorderUrgency(val label: String, val badgeColorHex: Long) {
    CRITICAL_ZERO_STOCK("Out of Stock (0 Units) 🚨", 0xFFD32F2F),
    HIGH_PRIORITY_LOW_STOCK("Critical Low Stock ⚠️", 0xFFE65100),
    STANDARD_REORDER("Below Buffer Threshold 📦", 0xFF0284C7)
}

/**
 * Recommendation for low-stock inventory replenishment linked to primary wholesaler.
 */
@Serializable
data class ReorderRecommendationItem(
    val medicineId: Int,
    val name: String,
    val manufacturer: String = "",
    val composition: String = "",
    val currentStock: Int,
    val threshold: Int,
    val suggestedOrderQty: Int,
    val lastPurchaseRate: Double,
    val mrp: Double,
    val gstRate: Double = 5.0,
    val matchedSupplierId: Int = 0,
    val matchedSupplierName: String = "",
    val matchedSupplierPhone: String = "",
    val matchedSupplierEmail: String = "",
    val urgency: ReorderUrgency = ReorderUrgency.STANDARD_REORDER,
    val matchSource: String = "Purchase History", // "Purchase History", "Manufacturer Affiliation", "Primary Stockist"
    val lastPurchaseDate: Long = 0L
) {
    val estimatedTaxableSubtotal: Double
        get() = suggestedOrderQty * lastPurchaseRate

    val estimatedGstAmount: Double
        get() = estimatedTaxableSubtotal * (gstRate / 100.0)

    val estimatedGrandTotal: Double
        get() = estimatedTaxableSubtotal + estimatedGstAmount
}

/**
 * Group of reorder recommendations for a specific Wholesaler.
 */
data class SupplierReorderGroup(
    val supplier: Supplier,
    val items: List<ReorderRecommendationItem>,
    val totalEstimatedTaxable: Double,
    val totalEstimatedGst: Double,
    val grandTotalEstimated: Double,
    val isOverCreditLimit: Boolean,
    val availableCredit: Double
)

@Serializable
data class PurchaseOrderItem(
    val medicineId: Int = 0,
    val name: String,
    val manufacturer: String = "",
    val composition: String = "",
    val currentStock: Int = 0,
    val orderQty: Int = 10,
    val unitRate: Double = 0.0,
    val gstRate: Double = 5.0,
    val mrp: Double = 0.0,
    val packInfo: String = "Standard Pack"
) {
    val taxableAmount: Double
        get() = orderQty * unitRate

    val gstAmount: Double
        get() = taxableAmount * (gstRate / 100.0)

    val totalAmount: Double
        get() = taxableAmount + gstAmount
}

@Serializable
data class PurchaseOrder(
    val id: String, // e.g. "PO-2026-0826-001"
    val supplierId: Int = 0,
    val supplierName: String,
    val supplierPhone: String = "",
    val supplierEmail: String = "",
    val supplierGstin: String = "",
    val contactPerson: String = "",
    val contactPersonPhone: String = "",
    val date: Long = System.currentTimeMillis(),
    val items: List<PurchaseOrderItem> = emptyList(),
    val totalEstimatedTaxable: Double = 0.0,
    val totalEstimatedGst: Double = 0.0,
    val grandTotalEstimated: Double = 0.0,
    val status: String = "Draft", // "Draft", "Sent via WhatsApp", "Sent via Email", "Acknowledged by Wholesaler", "Goods Inwarded"
    val notes: String = "",
    val deliveryInstructions: String = "Urgent pharmacy stock replenishment. Please supply fresh batch with min 18 months expiry.",
    val expectedDeliveryDate: Long = System.currentTimeMillis() + (2 * 86400000L),
    val createdBy: String = "Health Care Pharmacy",
    val convertedBillNo: String? = null
)

/**
 * Intelligent Engine for Linking Wholesalers, Purchase History, and Generating Reorders.
 */
object SupplierReorderEngine {

    private val json = Json { ignoreUnknownKeys = true }

    /**
     * Extracts and deduplicates all medicines purchased from a supplier across all invoices.
     */
    fun extractProcuredMedicines(
        invoices: List<PurchaseInvoice>,
        supplierId: Int,
        supplierName: String,
        currentMedicines: List<Medicine> = emptyList()
    ): List<ProcuredMedicineSummary> {
        val matchingInvoices = invoices.filter { inv ->
            (supplierId > 0 && inv.supplierId == supplierId) ||
                    inv.supplierName.equals(supplierName, ignoreCase = true) ||
                    inv.supplierName.contains(supplierName, ignoreCase = true) ||
                    (supplierName.isNotBlank() && supplierName.contains(inv.supplierName, ignoreCase = true))
        }.sortedByDescending { it.date }

        val medicineStockMap = currentMedicines.associateBy { it.name.trim().lowercase(Locale.ROOT) }
        val productMap = mutableMapOf<String, MutableList<Pair<PurchaseItem, PurchaseInvoice>>>()

        matchingInvoices.forEach { invoice ->
            val items: List<PurchaseItem> = try {
                if (invoice.itemsJson.isNotBlank()) {
                    json.decodeFromString(ListSerializer(PurchaseItem.serializer()), invoice.itemsJson)
                } else emptyList()
            } catch (e: Exception) {
                emptyList()
            }

            items.forEach { item ->
                val key = item.name.trim().lowercase(Locale.ROOT)
                if (key.isNotBlank()) {
                    val list = productMap.getOrPut(key) { mutableListOf() }
                    list.add(Pair(item, invoice))
                }
            }
        }

        return productMap.map { (key, purchaseList) ->
            val latest = purchaseList.first()
            val latestItem = latest.first
            val latestInvoice = latest.second

            val totalUnits = purchaseList.sumOf { it.first.qty }
            val totalCost = purchaseList.sumOf { it.first.qty * it.first.purchaseRate }
            val avgRate = if (totalUnits > 0) totalCost / totalUnits else latestItem.purchaseRate

            val matchingMed = medicineStockMap[key]

            ProcuredMedicineSummary(
                name = latestItem.name,
                manufacturer = latestItem.manufacturer.ifBlank { matchingMed?.manufacturer ?: "" },
                composition = matchingMed?.composition ?: "",
                lastBatch = latestItem.batch.ifBlank { matchingMed?.batch ?: "" },
                lastExpiry = latestItem.expiry.ifBlank { matchingMed?.expiry ?: "" },
                lastPurchaseRate = latestItem.purchaseRate,
                avgPurchaseRate = avgRate,
                mrp = latestItem.mrp.takeIf { it > 0.0 } ?: (matchingMed?.mrp ?: 0.0),
                gstRate = latestItem.gstRate.takeIf { it > 0.0 } ?: (matchingMed?.gstRate ?: 5.0),
                totalUnitsPurchased = totalUnits,
                purchaseCount = purchaseList.size,
                lastPurchaseDate = latestInvoice.date,
                lastPurchaseBillNo = latestInvoice.purchaseBillNo,
                currentStockQty = matchingMed?.stockQty ?: 0
            )
        }.sortedByDescending { it.lastPurchaseDate }
    }

    /**
     * Builds complete 360° Wholesaler Profiles with procurement insights.
     */
    fun buildWholesalerProfiles(
        suppliers: List<Supplier>,
        purchaseInvoices: List<PurchaseInvoice>,
        currentMedicines: List<Medicine>
    ): List<WholesalerProfile> {
        return suppliers.map { supplier ->
            val matchingInvoices = purchaseInvoices.filter { inv ->
                (supplier.id > 0 && inv.supplierId == supplier.id) ||
                        inv.supplierName.equals(supplier.name, ignoreCase = true) ||
                        inv.supplierName.contains(supplier.name, ignoreCase = true) ||
                        supplier.name.contains(inv.supplierName, ignoreCase = true)
            }

            val procured = extractProcuredMedicines(purchaseInvoices, supplier.id, supplier.name, currentMedicines)
            val totalSpend = matchingInvoices.sumOf { it.totalAmount }
            val totalUnits = procured.sumOf { it.totalUnitsPurchased }
            val lastDate = matchingInvoices.maxOfOrNull { it.date } ?: supplier.lastPaymentDate

            val limit = if (supplier.creditLimit > 0.0) supplier.creditLimit else 150000.0
            val util = if (limit > 0.0) (supplier.outstanding / limit) * 100.0 else 0.0
            val nearLimit = util >= 80.0
            val overdue = supplier.outstanding > 25000.0 || (limit > 0.0 && supplier.outstanding >= limit)

            WholesalerProfile(
                supplier = supplier,
                purchaseInvoices = matchingInvoices,
                procuredMedicines = procured,
                totalSpend = totalSpend,
                totalInvoicesCount = matchingInvoices.size,
                totalUnitsProcured = totalUnits,
                lastOrderDate = lastDate,
                creditUtilizationPercent = util.coerceIn(0.0, 100.0),
                isNearCreditLimit = nearLimit,
                isOverdue = overdue,
                pendingReorderItemCount = 0
            )
        }
    }

    /**
     * Finds the primary/best supplier for a low-stock medicine.
     * Priority:
     * 1. Most recent supplier from purchase invoices where this medicine was purchased.
     * 2. Supplier whose name or notes match medicine manufacturer.
     * 3. Highest rated active supplier in directory.
     */
    fun findPrimarySupplierForMedicine(
        medicine: Medicine,
        suppliers: List<Supplier>,
        purchaseInvoices: List<PurchaseInvoice>
    ): Pair<Supplier?, String> {
        val medNameKey = medicine.name.trim().lowercase(Locale.ROOT)
        val mfgKey = medicine.manufacturer.trim().lowercase(Locale.ROOT)

        // 1. Search in purchase invoices
        val sortedInvoices = purchaseInvoices.sortedByDescending { it.date }
        for (inv in sortedInvoices) {
            val items: List<PurchaseItem> = try {
                if (inv.itemsJson.isNotBlank()) {
                    json.decodeFromString(ListSerializer(PurchaseItem.serializer()), inv.itemsJson)
                } else emptyList()
            } catch (e: Exception) {
                emptyList()
            }

            val matchingItem = items.firstOrNull { it.name.trim().lowercase(Locale.ROOT) == medNameKey }
            if (matchingItem != null) {
                val sup = suppliers.firstOrNull { it.id == inv.supplierId }
                    ?: suppliers.firstOrNull { it.name.equals(inv.supplierName, ignoreCase = true) }
                    ?: Supplier(
                        id = inv.supplierId,
                        name = inv.supplierName,
                        phone = inv.supplierPhone,
                        gstin = inv.supplierGstin
                    )
                return Pair(sup, "Past Inward Bill (${inv.purchaseBillNo})")
            }
        }

        // 2. Search by manufacturer affiliation
        if (mfgKey.isNotBlank()) {
            val mfgSupplier = suppliers.firstOrNull { sup ->
                sup.name.lowercase(Locale.ROOT).contains(mfgKey) ||
                        sup.companyName.lowercase(Locale.ROOT).contains(mfgKey) ||
                        sup.notes.lowercase(Locale.ROOT).contains(mfgKey)
            }
            if (mfgSupplier != null) {
                return Pair(mfgSupplier, "Manufacturer Agency (${medicine.manufacturer})")
            }
        }

        // 3. Fallback to first active supplier
        val defaultSup = suppliers.firstOrNull { it.status.equals("Active", ignoreCase = true) }
            ?: suppliers.firstOrNull()

        return Pair(defaultSup, "Assigned Wholesaler")
    }

    /**
     * Scans inventory and generates grouped reorder suggestions.
     */
    fun generateReorderRecommendations(
        medicines: List<Medicine>,
        suppliers: List<Supplier>,
        purchaseInvoices: List<PurchaseInvoice>,
        lowStockThreshold: Int,
        targetMultiplier: Int = 4
    ): List<SupplierReorderGroup> {
        val lowStockMeds = medicines.filter { it.stockQty <= lowStockThreshold }
        if (lowStockMeds.isEmpty()) return emptyList()

        val recommendations = lowStockMeds.map { med ->
            val (matchedSupplier, source) = findPrimarySupplierForMedicine(med, suppliers, purchaseInvoices)
            
            // Calculate recommended reorder quantity
            val targetStock = (lowStockThreshold * targetMultiplier).coerceAtLeast(30)
            val suggestedQty = (targetStock - med.stockQty).coerceAtLeast(10)

            val urgency = when {
                med.stockQty <= 0 -> ReorderUrgency.CRITICAL_ZERO_STOCK
                med.stockQty <= 3 -> ReorderUrgency.HIGH_PRIORITY_LOW_STOCK
                else -> ReorderUrgency.STANDARD_REORDER
            }

            ReorderRecommendationItem(
                medicineId = med.id,
                name = med.name,
                manufacturer = med.manufacturer,
                composition = med.composition,
                currentStock = med.stockQty,
                threshold = lowStockThreshold,
                suggestedOrderQty = suggestedQty,
                lastPurchaseRate = if (med.purchaseRate > 0) med.purchaseRate else (med.mrp * 0.70),
                mrp = med.mrp,
                gstRate = med.gstRate,
                matchedSupplierId = matchedSupplier?.id ?: 0,
                matchedSupplierName = matchedSupplier?.name ?: "General Pharma Distributor",
                matchedSupplierPhone = matchedSupplier?.contactPersonPhone?.ifBlank { matchedSupplier.phone } ?: "",
                matchedSupplierEmail = matchedSupplier?.email ?: "",
                urgency = urgency,
                matchSource = source
            )
        }

        // Group by Supplier
        val groupedBySupplier = recommendations.groupBy { it.matchedSupplierName }

        return groupedBySupplier.map { (supplierName, items) ->
            val supplier = suppliers.firstOrNull { it.name.equals(supplierName, ignoreCase = true) }
                ?: suppliers.firstOrNull { it.id == items.firstOrNull()?.matchedSupplierId }
                ?: Supplier(name = supplierName, phone = items.firstOrNull()?.matchedSupplierPhone ?: "")

            val totalTaxable = items.sumOf { it.estimatedTaxableSubtotal }
            val totalGst = items.sumOf { it.estimatedGstAmount }
            val grandTotal = totalTaxable + totalGst

            val limit = if (supplier.creditLimit > 0) supplier.creditLimit else 150000.0
            val availableCredit = (limit - supplier.outstanding).coerceAtLeast(0.0)
            val isOverLimit = supplier.outstanding + grandTotal > limit

            SupplierReorderGroup(
                supplier = supplier,
                items = items.sortedBy { it.urgency.ordinal },
                totalEstimatedTaxable = totalTaxable,
                totalEstimatedGst = totalGst,
                grandTotalEstimated = grandTotal,
                isOverCreditLimit = isOverLimit,
                availableCredit = availableCredit
            )
        }.sortedByDescending { it.items.size }
    }

    /**
     * Formats clean, professional WhatsApp Purchase Order message.
     */
    fun formatWhatsAppPurchaseOrderMessage(
        po: PurchaseOrder,
        storeName: String = "HEALTH CARE PHARMACY",
        storeDl: String = "WB-20B-182940 / WB-21B-182941",
        storeGstin: String = "19AAACH1234F1Z8",
        storeAddress: String = "128 Medical College Road, Kolkata - 700073"
    ): String {
        val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)

        val sb = StringBuilder()
        sb.append("📦 *PURCHASE ORDER - $storeName*\n")
        sb.append("━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("📄 *PO Number:* `${po.id}`\n")
        sb.append("📅 *Date:* ${dateFormat.format(Date(po.date))}\n")
        sb.append("🏢 *Wholesaler:* ${po.supplierName}\n")
        if (po.contactPerson.isNotBlank()) {
            sb.append("👤 *Attn:* ${po.contactPerson}\n")
        }
        sb.append("🏥 *Store DL No:* $storeDl\n")
        sb.append("🧾 *Store GSTIN:* $storeGstin\n")
        sb.append("━━━━━━━━━━━━━━━━━━━━\n\n")

        sb.append("📋 *ORDERED MEDICINES LIST (REPLENISHMENT):*\n")
        po.items.forEachIndexed { index, item ->
            sb.append("${index + 1}. *${item.name}*")
            if (item.manufacturer.isNotBlank()) sb.append(" (${item.manufacturer})")
            sb.append("\n")
            sb.append("   • *Order Qty:* ${item.orderQty} Units")
            if (item.currentStock >= 0) sb.append(" _[Current Stock: ${item.currentStock}]_")
            sb.append("\n")
            if (item.unitRate > 0) {
                sb.append("   • *Est. Rate:* ${currencyFormat.format(item.unitRate)} | Subtotal: ${currencyFormat.format(item.taxableAmount)}\n")
            }
            sb.append("\n")
        }

        sb.append("━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("📊 *SUMMARY:*\n")
        sb.append("• *Total Items:* ${po.items.size} SKU(s)\n")
        sb.append("• *Total Units:* ${po.items.sumOf { it.orderQty }} Units\n")
        sb.append("• *Est. Taxable Value:* ${currencyFormat.format(po.totalEstimatedTaxable)}\n")
        sb.append("• *Est. GST:* ${currencyFormat.format(po.totalEstimatedGst)}\n")
        sb.append("• *Estimated Grand Total:* *${currencyFormat.format(po.grandTotalEstimated)}*\n\n")

        sb.append("🚚 *Delivery Location:*\n$storeAddress\n\n")
        if (po.deliveryInstructions.isNotBlank()) {
            sb.append("📝 *Instructions:* ${po.deliveryInstructions}\n\n")
        }
        sb.append("⚡ _Generated via Health Care Pharmacy Automated Reorder System. Please reply with invoice & dispatch confirmation._")

        return sb.toString()
    }

    /**
     * Formats clean Email Purchase Order text.
     */
    fun formatEmailPurchaseOrderText(
        po: PurchaseOrder,
        storeName: String = "HEALTH CARE PHARMACY",
        storeDl: String = "WB-20B-182940 / WB-21B-182941",
        storeGstin: String = "19AAACH1234F1Z8",
        storeAddress: String = "128 Medical College Road, Kolkata - 700073"
    ): String {
        val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

        val sb = StringBuilder()
        sb.append("Dear ${po.supplierName},\n\n")
        sb.append("Please find our urgent purchase order details below for immediate processing and dispatch:\n\n")
        sb.append("PURCHASE ORDER: ${po.id}\n")
        sb.append("Date: ${dateFormat.format(Date(po.date))}\n")
        sb.append("Pharmacy: $storeName\n")
        sb.append("Drug License No: $storeDl\n")
        sb.append("GSTIN: $storeGstin\n\n")

        sb.append("ITEMIZED REQUIREMENT:\n")
        sb.append(String.format(Locale.US, "%-4s %-32s %-12s %-12s %-12s\n", "No.", "Medicine Name", "Order Qty", "Est. Rate", "Subtotal"))
        sb.append("----------------------------------------------------------------------\n")
        po.items.forEachIndexed { idx, item ->
            val nameTrunc = if (item.name.length > 30) item.name.take(28) + ".." else item.name
            sb.append(String.format(Locale.US, "%-4d %-32s %-12d %-12s %-12s\n",
                idx + 1,
                nameTrunc,
                item.orderQty,
                currencyFormat.format(item.unitRate),
                currencyFormat.format(item.taxableAmount)
            ))
        }
        sb.append("----------------------------------------------------------------------\n")
        sb.append("Estimated Grand Total: ${currencyFormat.format(po.grandTotalEstimated)}\n\n")
        sb.append("Delivery Address:\n$storeAddress\n\n")
        sb.append("Notes: ${po.deliveryInstructions}\n\n")
        sb.append("Thank you,\n$storeName Procurement Team\n")

        return sb.toString()
    }
}
