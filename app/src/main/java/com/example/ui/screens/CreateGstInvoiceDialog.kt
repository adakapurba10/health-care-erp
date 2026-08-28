package com.example.ui.screens

import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.Medicine
import com.example.data.db.Retailer
import com.example.data.db.SaleInvoiceItem
import com.example.ui.MainViewModel
import com.example.util.InvoicePrintModel
import com.example.util.NumberToWords
import com.example.util.PdfGenerator
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGstInvoiceDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onInvoiceCreated: (InvoicePrintModel) -> Unit
) {
    val context = LocalContext.current
    val inventoryMedicines by viewModel.medicines.collectAsStateWithLifecycle()
    val existingRetailers by viewModel.retailers.collectAsStateWithLifecycle()
    val staffMembers by viewModel.staffMembers.collectAsStateWithLifecycle()
    val activeSession by com.example.data.auth.AuthManager.activeSession.collectAsStateWithLifecycle()

    var invoiceNo by remember { mutableStateOf("WH-${(100..999).random()}") }
    var paymentMode by remember { mutableStateOf("CASH") }
    var customerName by remember { mutableStateOf("ALEXTER PHARMACY") }
    var customerAddress by remember { mutableStateOf("GOURANGATALA BUDGE BUDGE") }
    var doctorName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("6289643928") }
    var customerGstin by remember { mutableStateOf("19CPZPA8994P1ZC") }
    var customerBcdaNo by remember { mutableStateOf("24S/4648") }
    var deliveryChargeText by remember { mutableStateOf("40.0") }
    var deliveryPerson by remember { mutableStateOf("Bikash Mondal (Van #1)") }
    var billedBy by remember { mutableStateOf(activeSession?.displayName ?: "Subhadeep Roy (Admin)") }

    val items = remember {
        mutableStateListOf<SaleInvoiceItem>()
    }

    var quickOrderText by remember { mutableStateOf("") }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showProductPicker by remember { mutableStateOf(false) }
    var showRetailerPicker by remember { mutableStateOf(false) }
    var showVoiceAssistantDialog by remember { mutableStateOf(false) }

    fun loadAlexterPharmacyTemplate() {
        invoiceNo = "WH-338"
        customerName = "ALEXTER PHARMACY"
        customerAddress = "GOURANGATALA BUDGE BUDGE"
        doctorName = ""
        customerPhone = ""
        customerGstin = ""
        customerBcdaNo = "24S/4648"
        paymentMode = "CASH"

        items.clear()
        items.addAll(
            listOf(
                SaleInvoiceItem(
                    sr = 1,
                    description = "CAVISAN",
                    hsn = "3004",
                    mfg = "MULL",
                    qty = 2,
                    unit = "PASTE",
                    batch = "AT102",
                    expDt = "11/27",
                    mrp = 88.00,
                    rate = 88.00,
                    discountPercent = 0.0,
                    taxable = 176.00,
                    cgstPercent = 2.5,
                    sgstPercent = 2.5,
                    amount = 184.80
                ),
                SaleInvoiceItem(
                    sr = 2,
                    description = "CTD",
                    hsn = "3004",
                    mfg = "IPCA",
                    qty = 2,
                    unit = "6.25",
                    batch = "CT882",
                    expDt = "08/27",
                    mrp = 97.68,
                    rate = 97.68,
                    discountPercent = 5.0,
                    taxable = 185.59,
                    cgstPercent = 2.5,
                    sgstPercent = 2.5,
                    amount = 194.87
                ),
                SaleInvoiceItem(
                    sr = 3,
                    description = "HIMALAYA BABY SET",
                    hsn = "3304",
                    mfg = "HIMA",
                    qty = 1,
                    unit = "SET",
                    batch = "HM409",
                    expDt = "03/28",
                    mrp = 155.00,
                    rate = 155.00,
                    discountPercent = 0.0,
                    taxable = 155.00,
                    cgstPercent = 9.0,
                    sgstPercent = 9.0,
                    amount = 182.90
                ),
                SaleInvoiceItem(
                    sr = 4,
                    description = "PAN",
                    hsn = "3004",
                    mfg = "ALKE",
                    qty = 20,
                    unit = "40 MG",
                    batch = "PN990",
                    expDt = "01/28",
                    mrp = 146.90,
                    rate = 146.90,
                    discountPercent = 10.0,
                    taxable = 2644.20,
                    cgstPercent = 2.5,
                    sgstPercent = 2.5,
                    amount = 2776.42
                )
            )
        )
    }

    fun loadGetwellChemistTemplate() {
        invoiceNo = "WH-102"
        customerName = "GETWELL CHEMIST AND DRUGGIST PVT LTD"
        customerAddress = "63 RASH BEHARI AVENUE KOLKATA"
        doctorName = "DR. S. K. ROY"
        customerPhone = "7278114988"
        customerGstin = "19AABCC99671R1ZM"
        customerBcdaNo = "24S/4648"
        paymentMode = "CASH"

        items.clear()
        items.addAll(
            listOf(
                SaleInvoiceItem(sr = 1, description = "ACEMIZ PLUS", hsn = "3004", mfg = "LUPI", qty = 20, unit = "10 TAB", batch = "AT003026", expDt = "12/27", mrp = 135.75, rate = 16.80, discountPercent = 0.0, taxable = 336.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 352.80),
                SaleInvoiceItem(sr = 2, description = "ACEMIZ S", hsn = "3004", mfg = "LUPI", qty = 20, unit = "10 TAB", batch = "AT-006626", expDt = "01/28", mrp = 130.92, rate = 26.75, discountPercent = 0.0, taxable = 535.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 561.76),
                SaleInvoiceItem(sr = 3, description = "ASCODEX LS", hsn = "3004", mfg = "G M", qty = 6, unit = "SYP", batch = "P2EEY021", expDt = "11/27", mrp = 144.85, rate = 39.29, discountPercent = 0.0, taxable = 235.74, cgstPercent = 2.5, sgstPercent = 2.5, amount = 247.52),
                SaleInvoiceItem(sr = 4, description = "CLOBETA-GM", hsn = "3004", mfg = "LABO", qty = 10, unit = "CREAM", batch = "QC062", expDt = "02/28", mrp = 89.10, rate = 11.00, discountPercent = 0.0, taxable = 110.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 115.50),
                SaleInvoiceItem(sr = 5, description = "MUPICIP OINT", hsn = "3004", mfg = "CIPL", qty = 10, unit = "5G OINT", batch = "026M3026", expDt = "06/28", mrp = 109.00, rate = 31.00, discountPercent = 0.0, taxable = 310.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 325.50),
                SaleInvoiceItem(sr = 6, description = "OFLOTAS OZ TAB", hsn = "3004", mfg = "INTE", qty = 20, unit = "10'S", batch = "IPL26080", expDt = "12/27", mrp = 145.31, rate = 19.70, discountPercent = 0.0, taxable = 394.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 413.70),
                SaleInvoiceItem(sr = 7, description = "PARACIP-650", hsn = "3004", mfg = "CIPL", qty = 40, unit = "10'S", batch = "ICHT6293", expDt = "04/29", mrp = 32.28, rate = 13.00, discountPercent = 0.0, taxable = 520.00, cgstPercent = 2.5, sgstPercent = 2.5, amount = 546.00)
            )
        )
    }

    fun applyBulkDiscount(percent: Double) {
        for (i in items.indices) {
            val itm = items[i]
            val taxable = (itm.rate * itm.qty) * (1.0 - (percent / 100.0))
            val gst = taxable * ((itm.cgstPercent + itm.sgstPercent) / 100.0)
            items[i] = itm.copy(
                discountPercent = percent,
                taxable = Math.round(taxable * 100.0) / 100.0,
                amount = Math.round((taxable + gst) * 100.0) / 100.0
            )
        }
        Toast.makeText(context, "Applied $percent% discount to all items", Toast.LENGTH_SHORT).show()
    }

    fun applyMarginToRates(marginPct: Double) {
        for (i in items.indices) {
            val itm = items[i]
            val newRate = Math.round((itm.mrp * (1.0 - (marginPct / 100.0))) * 100.0) / 100.0
            val taxable = (newRate * itm.qty) * (1.0 - (itm.discountPercent / 100.0))
            val gst = taxable * ((itm.cgstPercent + itm.sgstPercent) / 100.0)
            items[i] = itm.copy(
                rate = newRate,
                taxable = Math.round(taxable * 100.0) / 100.0,
                amount = Math.round((taxable + gst) * 100.0) / 100.0
            )
        }
        Toast.makeText(context, "Calculated trade rates with $marginPct% margin", Toast.LENGTH_SHORT).show()
    }

    fun parseAndAddAiOrderText(raw: String) {
        if (raw.isBlank()) return
        val tokens = raw.split(",", ";", "\n")
        var added = 0
        for (tok in tokens) {
            val trimmed = tok.trim()
            if (trimmed.isBlank()) continue
            val qtyMatch = Regex("""\b(\d+)\s*(?:qty|tab|strip|box|pcs)?\b""", RegexOption.IGNORE_CASE).find(trimmed)
            val qty = qtyMatch?.groupValues?.get(1)?.toIntOrNull() ?: 10

            val discMatch = Regex("""(\d+(?:\.\d+)?)\s*%\s*disc""", RegexOption.IGNORE_CASE).find(trimmed)
            val disc = discMatch?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0

            val nameClean = trimmed
                .replace(Regex("""\b\d+\s*(?:qty|tab|strip|box|pcs)?\b""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\d+(?:\.\d+)?\s*%\s*disc""", RegexOption.IGNORE_CASE), "")
                .trim()

            val desc = if (nameClean.isNotBlank()) nameClean.uppercase(Locale.US) else "MEDICINE ITEM"
            val isCosmeticOrBaby = desc.contains("BABY") || desc.contains("CREAM") || desc.contains("SET") || desc.contains("LOTION")
            val cgst = if (isCosmeticOrBaby) 9.0 else 2.5
            val sgst = if (isCosmeticOrBaby) 9.0 else 2.5
            val hsn = if (isCosmeticOrBaby) "3304" else "3004"
            val mfg = if (desc.contains("HIMALAYA")) "HIMA" else if (desc.contains("PAN")) "ALKE" else if (desc.contains("CAVISAN")) "MULL" else "GEN"

            val rate = 85.0
            val mrp = 100.0
            val taxable = (rate * qty) * (1.0 - (disc / 100.0))
            val amount = taxable * (1.0 + ((cgst + sgst) / 100.0))

            items.add(
                SaleInvoiceItem(
                    sr = items.size + 1,
                    description = desc,
                    hsn = hsn,
                    mfg = mfg,
                    qty = qty,
                    unit = if (desc.contains("SET")) "SET" else "10'S",
                    batch = "BT${(100..999).random()}",
                    expDt = "12/28",
                    mrp = mrp,
                    rate = rate,
                    discountPercent = disc,
                    taxable = Math.round(taxable * 100.0) / 100.0,
                    cgstPercent = cgst,
                    sgstPercent = sgst,
                    amount = Math.round(amount * 100.0) / 100.0
                )
            )
            added++
        }
        quickOrderText = ""
        Toast.makeText(context, "AI added $added items to invoice!", Toast.LENGTH_SHORT).show()
    }

    // Quick add default authentic sample template on initial launch
    LaunchedEffect(Unit) {
        if (items.isEmpty()) {
            loadAlexterPharmacyTemplate()
        }
    }

    // Live Calculations
    val grossAmount = items.sumOf { (it.rate * it.qty) }
    val totalDiscount = items.sumOf { (it.rate * it.qty) * (it.discountPercent / 100.0) }
    val netTaxableAmount = items.sumOf { it.taxable }
    val totalCgst = items.sumOf { it.taxable * (it.cgstPercent / 100.0) }
    val totalSgst = items.sumOf { it.taxable * (it.sgstPercent / 100.0) }
    val rawGrandTotal = netTaxableAmount + totalCgst + totalSgst
    val roundedGrandTotal = Math.round(rawGrandTotal * 100.0) / 100.0
    val roundedFinal = Math.round(roundedGrandTotal).toDouble()
    val roundOff = Math.round((roundedFinal - rawGrandTotal) * 100.0) / 100.0

    fun getItemCostRate(item: SaleInvoiceItem): Double {
        val matched = inventoryMedicines.firstOrNull {
            (it.batch.isNotBlank() && it.batch.equals(item.batch, ignoreCase = true)) ||
            it.name.equals(item.description, ignoreCase = true) ||
            it.name.contains(item.description, ignoreCase = true) ||
            item.description.contains(it.name, ignoreCase = true)
        }
        return matched?.purchaseRate?.takeIf { it > 0.0 } ?: (item.mrp * 0.70)
    }

    fun isItemLoss(item: SaleInvoiceItem): Boolean {
        val cost = getItemCostRate(item)
        val effectiveRate = item.rate * (1.0 - (item.discountPercent / 100.0))
        return effectiveRate < cost - 0.001
    }

    val totalPurchaseCost = items.sumOf { getItemCostRate(it) * it.qty }
    val overallMarginRs = netTaxableAmount - totalPurchaseCost
    val overallMarginPct = if (totalPurchaseCost > 0) (overallMarginRs / totalPurchaseCost) * 100.0 else 0.0
    val lossItems = items.filter { isItemLoss(it) }
    val hasLoss = lossItems.isNotEmpty()

    // Dynamic Tax Slabs Breakdown
    var slab0Taxable = 0.0
    var slab5Taxable = 0.0
    var slab5Cgst = 0.0
    var slab5Sgst = 0.0
    var slab12Taxable = 0.0
    var slab12Cgst = 0.0
    var slab12Sgst = 0.0
    var slab18Taxable = 0.0
    var slab18Cgst = 0.0
    var slab18Sgst = 0.0

    for (itm in items) {
        val totalGstPct = itm.cgstPercent + itm.sgstPercent
        val itmTaxable = itm.taxable
        val itmCgst = itmTaxable * (itm.cgstPercent / 100.0)
        val itmSgst = itmTaxable * (itm.sgstPercent / 100.0)

        when {
            totalGstPct <= 0.1 -> {
                slab0Taxable += itmTaxable
            }
            totalGstPct in 4.0..6.0 -> {
                slab5Taxable += itmTaxable
                slab5Cgst += itmCgst
                slab5Sgst += itmSgst
            }
            totalGstPct in 10.0..14.0 -> {
                slab12Taxable += itmTaxable
                slab12Cgst += itmCgst
                slab12Sgst += itmSgst
            }
            totalGstPct in 16.0..20.0 -> {
                slab18Taxable += itmTaxable
                slab18Cgst += itmCgst
                slab18Sgst += itmSgst
            }
            else -> {
                slab5Taxable += itmTaxable
                slab5Cgst += itmCgst
                slab5Sgst += itmSgst
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.98f)
                .fillMaxHeight(0.97f)
                .padding(4.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text("AI Easy GST Billing Calculator", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("M/S HEALTH CARE (19CPZPA8994P1ZC)", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                            }
                        },
                        actions = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    )
                },
                bottomBar = {
                    Surface(
                        tonalElevation = 4.dp,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            // Totals Strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Items: ${items.size} | Qty: ${items.sumOf { it.qty }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Gross: ₹${String.format(Locale.US, "%.2f", grossAmount)} | Disc: ₹${String.format(Locale.US, "%.2f", totalDiscount)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "GST (CGST+SGST): ₹${String.format(Locale.US, "%.2f", totalCgst + totalSgst)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(text = "G.Total (Rs.)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "₹${String.format(Locale.US, "%.2f", roundedFinal)}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF1B5E20)
                                    )
                                    if (roundOff != 0.0) {
                                        Text(
                                            text = "R/Off: ${if (roundOff > 0) "+" else ""}${String.format(Locale.US, "%.2f", roundOff)}",
                                            fontSize = 9.sp,
                                            color = Color.Gray
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onDismiss,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel")
                                }

                                Button(
                                    onClick = {
                                        if (customerName.isBlank()) {
                                            Toast.makeText(context, "Please enter customer name", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        if (items.isEmpty()) {
                                            Toast.makeText(context, "Please add at least 1 item", Toast.LENGTH_SHORT).show()
                                            return@Button
                                        }
                                        if (hasLoss) {
                                            val lossDescriptions = lossItems.joinToString(", ") { "${it.description} (Net ₹${String.format(Locale.US, "%.2f", it.rate * (1.0 - it.discountPercent / 100.0))} < Cost ₹${String.format(Locale.US, "%.2f", getItemCostRate(it))})" }
                                            Toast.makeText(
                                                context,
                                                "🚫 LOSS-PROOF RESTRICTION: লসে বিল করা সম্পূর্ণ নিষিদ্ধ! Please fix: $lossDescriptions",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            return@Button
                                        }

                                        val model = InvoicePrintModel(
                                            invoiceNo = invoiceNo,
                                            date = System.currentTimeMillis(),
                                            paymentMode = paymentMode,
                                            customerName = customerName,
                                            customerAddress = customerAddress,
                                            customerPhone = customerPhone,
                                            customerGstin = customerGstin,
                                            customerBcdaNo = customerBcdaNo,
                                            items = items.toList(),
                                            grossAmount = grossAmount,
                                            discountAmount = totalDiscount,
                                            cgstAmount = totalCgst,
                                            sgstAmount = totalSgst,
                                            roundOff = roundOff,
                                            grandTotal = roundedFinal,
                                            doctorName = doctorName
                                        )

                                        // Persist in Room DB
                                        viewModel.addDetailedGstInvoice(
                                            invoiceNo = invoiceNo,
                                            retailerName = customerName,
                                            customerAddress = customerAddress,
                                            customerPhone = customerPhone,
                                            customerGstin = customerGstin,
                                            customerBcdaNo = customerBcdaNo,
                                            paymentMode = paymentMode,
                                            items = items.toList(),
                                            grossAmount = grossAmount,
                                            discountAmount = totalDiscount,
                                            cgstAmount = totalCgst,
                                            sgstAmount = totalSgst,
                                            roundOff = roundOff,
                                            grandTotal = roundedFinal,
                                            deliveryCharge = deliveryChargeText.toDoubleOrNull() ?: 0.0,
                                            deliveryPerson = deliveryPerson,
                                            billedBy = billedBy
                                        )

                                        Toast.makeText(context, "Invoice $invoiceNo Created Successfully!", Toast.LENGTH_SHORT).show()
                                        onInvoiceCreated(model)
                                    },
                                    colors = if (hasLoss) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors(),
                                    modifier = Modifier.weight(2f)
                                ) {
                                    Icon(if (hasLoss) Icons.Default.GppBad else Icons.Default.Check, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (hasLoss) "❌ Blocked: ${lossItems.size} Loss Item(s)" else "Finalize & Generate Bill")
                                }
                            }
                        }
                    }
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Loss-Proof Live Status Header
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (hasLoss) Color(0xFFFFF1F2) else Color(0xFFF0FDF4)
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (hasLoss) Color(0xFFF43F5E) else Color(0xFF22C55E)
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            imageVector = if (hasLoss) Icons.Default.GppBad else Icons.Default.GppGood,
                                            contentDescription = "Loss Guard",
                                            tint = if (hasLoss) Color(0xFFE11D48) else Color(0xFF16A34A),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (hasLoss) "🚨 ZERO-LOSS GUARD: ${lossItems.size} Item(s) Below Cost" else "🛡️ ZERO-LOSS BILLING GUARD: 100% Profitable",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (hasLoss) Color(0xFFE11D48) else Color(0xFF16A34A)
                                        )
                                    }

                                    if (hasLoss) {
                                        Button(
                                            onClick = {
                                                for (i in items.indices) {
                                                    val itm = items[i]
                                                    if (isItemLoss(itm)) {
                                                        val cost = getItemCostRate(itm)
                                                        val safeRate = Math.ceil(cost * 1.05 * 100.0) / 100.0
                                                        val taxable = (safeRate * itm.qty)
                                                        val gst = taxable * ((itm.cgstPercent + itm.sgstPercent) / 100.0)
                                                        items[i] = itm.copy(
                                                            rate = safeRate,
                                                            discountPercent = 0.0,
                                                            taxable = Math.round(taxable * 100.0) / 100.0,
                                                            amount = Math.round((taxable + gst) * 100.0) / 100.0
                                                        )
                                                    }
                                                }
                                                Toast.makeText(context, "All items updated to +5% wholesale profit! ✅", Toast.LENGTH_SHORT).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE11D48)),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Auto-Fix All", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Text(
                                    text = "Total Cost: ₹${String.format(Locale.US, "%.2f", totalPurchaseCost)} | Taxable Sale: ₹${String.format(Locale.US, "%.2f", netTaxableAmount)} | Profit Margin: ₹${String.format(Locale.US, "%.2f", overallMarginRs)} (${String.format(Locale.US, "%.1f", overallMarginPct)}%)",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (hasLoss) {
                                    Text(
                                        text = "⚠️ পলিসি নির্দেশ: কোনো আইটেম লসে বিল করা সম্পূর্ণ নিষিদ্ধ (Zero Loss Policy). অনুগ্রহ করে রেট বৃদ্ধি করুন বা Auto-Fix চাপুন।",
                                        fontSize = 9.5.sp,
                                        color = Color(0xFFBE123C),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                    // Quick Format Presets Bar
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("⚡ Quick Format Presets", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SuggestionChip(
                                        onClick = { loadAlexterPharmacyTemplate() },
                                        label = { Text("🌟 Alexter (WH-338)", fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                                    )
                                    SuggestionChip(
                                        onClick = { loadGetwellChemistTemplate() },
                                        label = { Text("📋 Getwell (WH-102)", fontSize = 10.5.sp) }
                                    )
                                    SuggestionChip(
                                        onClick = { items.clear() },
                                        label = { Text("🧹 Blank", fontSize = 10.5.sp) }
                                    )
                                }
                            }
                        }
                    }

                    // 1. Invoice Meta Card
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = invoiceNo,
                                        onValueChange = { invoiceNo = it },
                                        label = { Text("Invoice No") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )

                                    // Mode Selector
                                    Column(modifier = Modifier.weight(1.2f)) {
                                        Text("Payment Mode", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            listOf("CASH", "CREDIT", "UPI").forEach { mode ->
                                                FilterChip(
                                                    selected = paymentMode == mode,
                                                    onClick = { paymentMode = mode },
                                                    label = { Text(mode, fontSize = 9.5.sp) }
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Customer / Chemist Info", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    TextButton(onClick = { showRetailerPicker = true }) {
                                        Icon(Icons.Default.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Select Retailer", fontSize = 12.sp)
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customerName,
                                        onValueChange = { customerName = it },
                                        label = { Text("Customer / Pharmacy Name") },
                                        modifier = Modifier.weight(1.3f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = doctorName,
                                        onValueChange = { doctorName = it },
                                        label = { Text("Dr. Name (Optional)") },
                                        modifier = Modifier.weight(0.9f),
                                        singleLine = true
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customerPhone,
                                        onValueChange = { customerPhone = it },
                                        label = { Text("Mobile No") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = customerGstin,
                                        onValueChange = { customerGstin = it },
                                        label = { Text("GSTIN") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = customerAddress,
                                        onValueChange = { customerAddress = it },
                                        label = { Text("Address / City") },
                                        modifier = Modifier.weight(1.3f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = customerBcdaNo,
                                        onValueChange = { customerBcdaNo = it },
                                        label = { Text("B.C.D.A No") },
                                        modifier = Modifier.weight(0.7f),
                                        singleLine = true
                                    )
                                }
                            }
                        }
                    }

                    // 2. AI Automation Calculator & Fast Discount Toolbelt
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("⚡ AI Automation & Smart Calculator", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                    Text("One-Tap Batch Apply", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                // Quick Bulk Discount Buttons
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Disc:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    listOf(0.0, 5.0, 10.0, 15.0, 20.0).forEach { disc ->
                                        FilledTonalButton(
                                            onClick = { applyBulkDiscount(disc) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("${disc.toInt()}%", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                // Quick Margin to Rate Converter
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("MRP Margin:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    listOf(10.0, 15.0, 20.0, 25.0).forEach { margin ->
                                        OutlinedButton(
                                            onClick = { applyMarginToRates(margin) },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text("-${margin.toInt()}%", fontSize = 10.sp)
                                        }
                                    }
                                }

                                // AI Natural Text / WhatsApp Order Parser
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = quickOrderText,
                                        onValueChange = { quickOrderText = it },
                                        placeholder = { Text("e.g. 20 PAN 10% disc, 2 CTD 5% disc, CAVISAN", fontSize = 11.sp) },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    Button(
                                        onClick = { parseAndAddAiOrderText(quickOrderText) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("AI Fill", fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    // 3. Action Bar for Adding Medicines
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { showProductPicker = true },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pick Stock", fontSize = 11.5.sp)
                                }

                                FilledTonalButton(
                                    onClick = { showBarcodeScanner = true },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Barcode", fontSize = 11.5.sp)
                                }

                                IconButton(
                                    onClick = { showVoiceAssistantDialog = true },
                                    modifier = Modifier.background(MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(8.dp))
                                ) {
                                    Icon(Icons.Default.Mic, contentDescription = "Voice Dictate", tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                }

                                IconButton(
                                    onClick = {
                                        items.add(
                                            SaleInvoiceItem(
                                                sr = items.size + 1,
                                                description = "NEW MEDICINE",
                                                hsn = "3004",
                                                mfg = "GEN",
                                                qty = 10,
                                                unit = "10'S",
                                                batch = "BAT${(100..999).random()}",
                                                expDt = "12/28",
                                                mrp = 100.0,
                                                rate = 80.0,
                                                discountPercent = 0.0,
                                                taxable = 800.0,
                                                cgstPercent = 2.5,
                                                sgstPercent = 2.5,
                                                amount = 840.0
                                            )
                                        )
                                    },
                                    modifier = Modifier.background(MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(8.dp))
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Row", tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                            }
                        }
                    }

                    // 4. Line Items Editor
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Bill Line Items (${items.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("15 Columns Format", fontSize = 11.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    itemsIndexed(items) { index, item ->
                        val costRate = getItemCostRate(item)
                        val netRate = item.rate * (1.0 - (item.discountPercent / 100.0))
                        val isLoss = isItemLoss(item)
                        val marginPercent = if (costRate > 0) ((netRate - costRate) / costRate) * 100.0 else 0.0

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isLoss) Color(0xFFFFF1F2) else MaterialTheme.colorScheme.surface
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                if (isLoss) 1.5.dp else 1.dp,
                                if (isLoss) Color(0xFFE11D48) else MaterialTheme.colorScheme.outlineVariant
                            )
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                if (isLoss) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFFFE4E6),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF43F5E))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Dangerous,
                                                    contentDescription = "Loss Warning",
                                                    tint = Color(0xFFBE123C),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = "🚫 LOSS: Cost ₹${String.format(Locale.US, "%.2f", costRate)} > Net ₹${String.format(Locale.US, "%.2f", netRate)} (${String.format(Locale.US, "%.1f", marginPercent)}%)",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFBE123C)
                                                )
                                            }
                                            Button(
                                                onClick = {
                                                    val safeRate = Math.ceil(costRate * 1.05 * 100.0) / 100.0
                                                    val taxable = (safeRate * item.qty)
                                                    val gst = taxable * ((item.cgstPercent + item.sgstPercent) / 100.0)
                                                    items[index] = item.copy(
                                                        rate = safeRate,
                                                        discountPercent = 0.0,
                                                        taxable = Math.round(taxable * 100.0) / 100.0,
                                                        amount = Math.round((taxable + gst) * 100.0) / 100.0
                                                    )
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                                modifier = Modifier.height(24.dp),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text("🛡️ Fix to +5%", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${index + 1}. ${item.description}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )

                                    // Quick +/- Stepper
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        FilledTonalIconButton(
                                            onClick = {
                                                if (item.qty > 1) {
                                                    val newQ = item.qty - 1
                                                    val taxable = (item.rate * newQ) * (1.0 - (item.discountPercent / 100.0))
                                                    val gst = taxable * ((item.cgstPercent + item.sgstPercent) / 100.0)
                                                    items[index] = item.copy(qty = newQ, taxable = Math.round(taxable * 100.0) / 100.0, amount = Math.round((taxable + gst) * 100.0) / 100.0)
                                                }
                                            },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Text("-", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }

                                        Text("${item.qty}", fontWeight = FontWeight.Black, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))

                                        FilledTonalIconButton(
                                            onClick = {
                                                val newQ = item.qty + 1
                                                val taxable = (item.rate * newQ) * (1.0 - (item.discountPercent / 100.0))
                                                val gst = taxable * ((item.cgstPercent + item.sgstPercent) / 100.0)
                                                items[index] = item.copy(qty = newQ, taxable = Math.round(taxable * 100.0) / 100.0, amount = Math.round((taxable + gst) * 100.0) / 100.0)
                                            },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Text("+", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }

                                        Spacer(modifier = Modifier.width(6.dp))

                                        IconButton(
                                            onClick = { items.removeAt(index) },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedTextField(
                                        value = item.description,
                                        onValueChange = { items[index] = item.copy(description = it) },
                                        label = { Text("Description") },
                                        modifier = Modifier.weight(1.4f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = item.hsn,
                                        onValueChange = { items[index] = item.copy(hsn = it) },
                                        label = { Text("HSN") },
                                        modifier = Modifier.weight(0.7f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = item.mfg,
                                        onValueChange = { items[index] = item.copy(mfg = it) },
                                        label = { Text("MFG") },
                                        modifier = Modifier.weight(0.7f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = item.unit,
                                        onValueChange = { items[index] = item.copy(unit = it) },
                                        label = { Text("Unit") },
                                        modifier = Modifier.weight(0.8f),
                                        singleLine = true
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedTextField(
                                        value = item.batch,
                                        onValueChange = { items[index] = item.copy(batch = it) },
                                        label = { Text("Batch") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = item.expDt,
                                        onValueChange = { items[index] = item.copy(expDt = it) },
                                        label = { Text("ExpDt") },
                                        modifier = Modifier.weight(0.8f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = "${item.mrp}",
                                        onValueChange = {
                                            val m = it.toDoubleOrNull() ?: 0.0
                                            items[index] = item.copy(mrp = m)
                                        },
                                        label = { Text("MRP") },
                                        modifier = Modifier.weight(0.9f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = "${item.rate}",
                                        onValueChange = {
                                            val r = it.toDoubleOrNull() ?: 0.0
                                            val taxable = (r * item.qty) * (1.0 - (item.discountPercent / 100.0))
                                            val gst = taxable * ((item.cgstPercent + item.sgstPercent) / 100.0)
                                            items[index] = item.copy(rate = r, taxable = Math.round(taxable * 100.0) / 100.0, amount = Math.round((taxable + gst) * 100.0) / 100.0)
                                        },
                                        label = { Text("Rate") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    OutlinedTextField(
                                        value = "${item.discountPercent}",
                                        onValueChange = {
                                            val d = it.toDoubleOrNull() ?: 0.0
                                            val taxable = (item.rate * item.qty) * (1.0 - (d / 100.0))
                                            val gst = taxable * ((item.cgstPercent + item.sgstPercent) / 100.0)
                                            items[index] = item.copy(discountPercent = d, taxable = Math.round(taxable * 100.0) / 100.0, amount = Math.round((taxable + gst) * 100.0) / 100.0)
                                        },
                                        label = { Text("Disc%") },
                                        modifier = Modifier.weight(0.8f),
                                        singleLine = true
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        listOf(2.5 to 2.5, 9.0 to 9.0, 6.0 to 6.0, 0.0 to 0.0).forEach { (cg, sg) ->
                                            val totalG = (cg + sg).toInt()
                                            val isSel = (item.cgstPercent == cg && item.sgstPercent == sg)
                                            FilterChip(
                                                selected = isSel,
                                                onClick = {
                                                    val gst = item.taxable * ((cg + sg) / 100.0)
                                                    items[index] = item.copy(cgstPercent = cg, sgstPercent = sg, amount = Math.round((item.taxable + gst) * 100.0) / 100.0)
                                                },
                                                label = { Text("GST ${totalG}%", fontSize = 9.sp) },
                                                modifier = Modifier.height(24.dp)
                                            )
                                        }
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "Cost: ₹${String.format(Locale.US, "%.2f", costRate)} | Net: ₹${String.format(Locale.US, "%.2f", netRate)} (${if (marginPercent >= 0) "+" else ""}${String.format(Locale.US, "%.1f", marginPercent)}%)",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isLoss) Color(0xFFBE123C) else Color(0xFF15803D)
                                        )
                                        Text(
                                            text = "Taxable: ₹${String.format(Locale.US, "%.2f", item.taxable)} | Total: ₹${String.format(Locale.US, "%.2f", item.amount)}",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = if (isLoss) Color(0xFFBE123C) else Color(0xFF1B5E20)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Live Tax Breakdown Table Card
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.Gray)
                        ) {
                            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("📊 Live Tax Slab Matrix (0%, 5%, 12%, 18%)", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                HorizontalDivider(thickness = 0.5.dp, color = Color.Gray)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("TAXABLE GST", fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                                    Text("0%", fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                                    Text("5%", fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                                    Text("12%", fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                                    Text("18%", fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("TAXABLE", fontSize = 9.sp)
                                    Text(if (slab0Taxable > 0) String.format(Locale.US, "%.2f", slab0Taxable) else "0.00", fontSize = 9.sp)
                                    Text(if (slab5Taxable > 0) String.format(Locale.US, "%.2f", slab5Taxable) else "0.00", fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (slab12Taxable > 0) String.format(Locale.US, "%.2f", slab12Taxable) else "0.00", fontSize = 9.sp)
                                    Text(if (slab18Taxable > 0) String.format(Locale.US, "%.2f", slab18Taxable) else "0.00", fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("CGST", fontSize = 9.sp)
                                    Text("0.00", fontSize = 9.sp)
                                    Text(if (slab5Cgst > 0) String.format(Locale.US, "%.2f", slab5Cgst) else "0.00", fontSize = 9.sp)
                                    Text(if (slab12Cgst > 0) String.format(Locale.US, "%.2f", slab12Cgst) else "0.00", fontSize = 9.sp)
                                    Text(if (slab18Cgst > 0) String.format(Locale.US, "%.2f", slab18Cgst) else "0.00", fontSize = 9.sp)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("SGST", fontSize = 9.sp)
                                    Text("0.00", fontSize = 9.sp)
                                    Text(if (slab5Sgst > 0) String.format(Locale.US, "%.2f", slab5Sgst) else "0.00", fontSize = 9.sp)
                                    Text(if (slab12Sgst > 0) String.format(Locale.US, "%.2f", slab12Sgst) else "0.00", fontSize = 9.sp)
                                    Text(if (slab18Sgst > 0) String.format(Locale.US, "%.2f", slab18Sgst) else "0.00", fontSize = 9.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Product Picker Dialog from Stock & Master Catalog
    if (showProductPicker) {
        var searchQuery by remember { mutableStateOf("") }
        val filtered = inventoryMedicines.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.batch.contains(searchQuery, ignoreCase = true) || it.composition.contains(searchQuery, ignoreCase = true)
        }
        val masterFiltered = remember(searchQuery) {
            if (searchQuery.length >= 2) {
                com.example.data.models.MasterMedicineCatalog.searchMasterMedicines(searchQuery).filter { master ->
                    inventoryMedicines.none { it.name.equals(master.name, ignoreCase = true) }
                }.take(10)
            } else emptyList()
        }

        AlertDialog(
            onDismissRequest = { showProductPicker = false },
            title = { Text("Pick Medicine from Stock / Master") },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search medicine name, salt, batch...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyColumn(modifier = Modifier.height(320.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (filtered.isNotEmpty()) {
                            item {
                                Text("In-Stock Medicines (${filtered.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            items(filtered) { med ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val qty = 10
                                            val safeCost = if (med.purchaseRate > 0) med.purchaseRate else (med.mrp * 0.70)
                                            val baseRate = if (med.wholesaleRate > 0) med.wholesaleRate else safeCost * 1.15
                                            val rate = Math.round(maxOf(baseRate, safeCost * 1.05) * 100.0) / 100.0
                                            val taxable = Math.round((rate * qty) * 100.0) / 100.0
                                            val gst = med.gstRate
                                            val cgst = gst / 2.0
                                            val sgst = gst / 2.0
                                            val totalTax = taxable * (gst / 100.0)
                                            val amount = Math.round((taxable + totalTax) * 100.0) / 100.0

                                            items.add(
                                                SaleInvoiceItem(
                                                    sr = items.size + 1,
                                                    description = med.name,
                                                    hsn = "3004",
                                                    mfg = med.manufacturer.take(6),
                                                    qty = qty,
                                                    unit = if (med.category.isNotBlank()) med.category else "10'S",
                                                    batch = med.batch.ifBlank { "BAT01" },
                                                    expDt = med.expiry.ifBlank { "12/28" },
                                                    mrp = med.mrp,
                                                    rate = rate,
                                                    discountPercent = 0.0,
                                                    taxable = taxable,
                                                    cgstPercent = cgst,
                                                    sgstPercent = sgst,
                                                    amount = amount
                                                )
                                            )
                                            showProductPicker = false
                                        },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(med.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text("${med.manufacturer} | Batch: ${med.batch} | Exp: ${med.expiry}", fontSize = 10.sp)
                                            Text("Cost: ₹${med.purchaseRate} | Safe Wholesale: ₹${if (med.wholesaleRate > 0) med.wholesaleRate else med.purchaseRate * 1.15}", fontSize = 9.5.sp, color = Color(0xFF15803D), fontWeight = FontWeight.SemiBold)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("₹${med.wholesaleRate}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                            Text("Stock: ${med.stockQty}", fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }

                        if (masterFiltered.isNotEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("⚡ Master Pharma Database Matches (Auto-Add)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                            }
                            items(masterFiltered) { master ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val qty = 10
                                            val rate = master.wholesaleRate
                                            val taxable = Math.round((rate * qty) * 100.0) / 100.0
                                            val cgst = master.gstRate / 2.0
                                            val sgst = master.gstRate / 2.0
                                            val totalTax = taxable * (master.gstRate / 100.0)
                                            val amount = Math.round((taxable + totalTax) * 100.0) / 100.0

                                            items.add(
                                                SaleInvoiceItem(
                                                    sr = items.size + 1,
                                                    description = master.name,
                                                    hsn = "3004",
                                                    mfg = master.manufacturer.take(6),
                                                    qty = qty,
                                                    unit = master.packaging,
                                                    batch = master.defaultBatch.ifBlank { "BAT" + (100..999).random() },
                                                    expDt = master.defaultExpiry,
                                                    mrp = master.standardMrp,
                                                    rate = rate,
                                                    discountPercent = 0.0,
                                                    taxable = taxable,
                                                    cgstPercent = cgst,
                                                    sgstPercent = sgst,
                                                    amount = amount
                                                )
                                            )
                                            showProductPicker = false
                                        },
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF93C5FD))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(master.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1E40AF))
                                                Surface(shape = RoundedCornerShape(4.dp), color = Color(0xFFDBEAFE)) {
                                                    Text("Master DB", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8), modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                                                }
                                            }
                                            Text("${master.manufacturer} | ${master.genericName}", fontSize = 10.sp, color = Color(0xFF1E40AF).copy(alpha = 0.8f))
                                            Text("MRP: ₹${master.standardMrp} | GST: ${master.gstRate}%", fontSize = 9.5.sp, color = Color(0xFF15803D), fontWeight = FontWeight.SemiBold)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("₹${master.wholesaleRate}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF1D4ED8))
                                            Text("Pack: ${master.packaging}", fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }

                        if (filtered.isEmpty() && masterFiltered.isEmpty()) {
                            item {
                                Text("No medicine found matching '$searchQuery'.", fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProductPicker = false }) { Text("Close") }
            }
        )
    }

    // Retailer Picker Dialog
    var showAiOnboardInInvoice by remember { mutableStateOf(false) }

    if (showRetailerPicker) {
        AlertDialog(
            onDismissRequest = { showRetailerPicker = false },
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Select Retail Chemist", fontWeight = FontWeight.Bold)
                    IconButton(onClick = {
                        showRetailerPicker = false
                        showAiOnboardInInvoice = true
                    }) {
                        Icon(Icons.Default.AddBusiness, contentDescription = "Add New Chemist", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        Button(
                            onClick = {
                                showRetailerPicker = false
                                showAiOnboardInInvoice = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("⚡ AI Onboard New Retail Chemist", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    items(existingRetailers) { ret ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    customerName = ret.name
                                    customerPhone = ret.phone
                                    customerGstin = if (ret.gstin.isNotBlank()) ret.gstin else ret.panNo
                                    if (ret.address.isNotBlank()) {
                                        customerAddress = "${ret.address}${if (ret.pincode.isNotBlank()) " - ${ret.pincode}" else ""}"
                                    }
                                    if (ret.bcdaNo.isNotBlank()) {
                                        customerBcdaNo = ret.bcdaNo
                                    }
                                    showRetailerPicker = false
                                },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(ret.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (ret.drugLicenseNo.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = Color(0xFFE8F5E9)
                                        ) {
                                            Text(
                                                "DL Verified ✅",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF2E7D32),
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text("DL: ${if (ret.drugLicenseNo.isNotBlank()) ret.drugLicenseNo else "N/A"} | GST: ${if (ret.gstin.isNotBlank()) ret.gstin else ret.panNo.ifBlank { "N/A" }}", fontSize = 10.5.sp)
                                if (ret.address.isNotBlank()) {
                                    Text("📍 ${ret.address}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRetailerPicker = false }) { Text("Close") }
            }
        )
    }

    if (showAiOnboardInInvoice) {
        AiRetailerOnboardingDialog(
            viewModel = viewModel,
            onDismiss = { showAiOnboardInInvoice = false },
            onRegistered = { newShopName ->
                customerName = newShopName
                showRetailerPicker = false
            }
        )
    }

    // Barcode Scanner Dialog Integration
    if (showBarcodeScanner) {
        UniversalBarcodeScannerDialog(
            viewModel = viewModel,
            title = "Scan Product to Add into Bill",
            onProductSelected = { prod ->
                val qty = 10
                val rate = if (prod.wholesaleRate > 0.0) prod.wholesaleRate else if (prod.purchaseRate > 0.0) prod.purchaseRate * 1.15 else prod.mrp * 0.8
                val taxable = rate * qty
                val cgst = 2.5
                val sgst = 2.5
                val amount = taxable * 1.05

                items.add(
                    SaleInvoiceItem(
                        sr = items.size + 1,
                        description = prod.name,
                        hsn = "3004",
                        mfg = prod.manufacturer.take(6),
                        qty = qty,
                        unit = prod.packaging.ifBlank { "10'S" },
                        batch = prod.batch.ifBlank { "BAT" + (100..999).random() },
                        expDt = prod.expiry.ifBlank { "12/28" },
                        mrp = prod.mrp,
                        rate = rate,
                        discountPercent = 0.0,
                        taxable = taxable,
                        cgstPercent = cgst,
                        sgstPercent = sgst,
                        amount = amount
                    )
                )
                showBarcodeScanner = false
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }

    // Voice Controlled Assistant Dialog
    if (showVoiceAssistantDialog) {
        VoiceControlledInvoiceDialog(
            inventory = inventoryMedicines,
            currentItemsCount = items.size,
            onItemsAdded = { newItems ->
                items.addAll(newItems)
                Toast.makeText(context, "Added ${newItems.size} items via voice", Toast.LENGTH_SHORT).show()
            },
            onItemRemoved = { query ->
                val removedCount = items.count { it.description.contains(query, ignoreCase = true) }
                items.removeAll { it.description.contains(query, ignoreCase = true) }
                if (removedCount > 0) {
                    Toast.makeText(context, "Removed $query from bill", Toast.LENGTH_SHORT).show()
                }
            },
            onCustomerChanged = { newCust ->
                customerName = newCust
                Toast.makeText(context, "Customer updated: $newCust", Toast.LENGTH_SHORT).show()
            },
            onPaymentModeChanged = { newMode ->
                paymentMode = newMode
                Toast.makeText(context, "Payment mode set to $newMode", Toast.LENGTH_SHORT).show()
            },
            onClearRequested = {
                items.clear()
                Toast.makeText(context, "Cleared all draft bill items", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showVoiceAssistantDialog = false }
        )
    }
}
