package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.Invoice
import com.example.data.db.SaleInvoiceItem
import com.example.data.db.CreditDebitNote
import com.example.data.db.NoteItem
import com.example.ui.MainViewModel
import com.example.util.PdfGenerator
import com.example.util.UnifiedNotePrintModel
import kotlinx.serialization.json.Json
import kotlinx.serialization.builtins.ListSerializer
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleReturnDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val saleInvoices by viewModel.invoices.collectAsStateWithLifecycle()
    val allNotes by viewModel.creditDebitNotes.collectAsStateWithLifecycle()
    val saleNotes = remember(allNotes) {
        allNotes.filter { it.noteType.startsWith("SALE") }
    }

    var selectedTab by remember { mutableStateOf(0) } // 0: New Sale Return / Credit Note, 1: Sale Notes History
    var selectedInvoice by remember { mutableStateOf<Invoice?>(null) }
    var invoiceSearchQuery by remember { mutableStateOf("") }

    // Note Type selection: SALE_CREDIT_NOTE (Standard Return) or SALE_DEBIT_NOTE (Price adjustment)
    var selectedNoteType by remember { mutableStateOf("SALE_CREDIT_NOTE") }

    // Selected Return Items state: Item description+batch -> ReturnQty, Reason
    var returnQuantities by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var returnReasons by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var generalReasonSummary by remember { mutableStateOf("Chemist Sale Return (Within 7-Day Window)") }

    // Generated & Preview State
    var previewNote by remember { mutableStateOf<UnifiedNotePrintModel?>(null) }
    var isProcessing by remember { mutableStateOf(false) }

    val sdfDate = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Surface(
                    color = Color(0xFF1E3A8A), // Deep Navy for Sales operations
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF2563EB)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.SwapHorizontalCircle,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Sale Credit Note & Sale Debit Note",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Timer,
                                        contentDescription = null,
                                        tint = Color(0xFF93C5FD),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "7-Day Policy • Bill No, Bill Date, Batch & Expiry",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF93C5FD)
                                    )
                                }
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Tab Switcher: New Sale Note vs History
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Sale Return / Note", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.HistoryEdu, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sale Notes History (${saleNotes.size})", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                }

                // Main Content
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(14.dp)
                ) {
                    if (selectedTab == 0) {
                        // TAB 0: CREATE NEW SALE CREDIT / DEBIT NOTE
                        if (selectedInvoice == null) {
                            // Step 1: Select Sale Invoice
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            "Step 1: Select Original Sale Invoice",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "Sale returns must be processed within 7 days of medicine sale billing date.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                OutlinedTextField(
                                    value = invoiceSearchQuery,
                                    onValueChange = { invoiceSearchQuery = it },
                                    modifier = Modifier.fillMaxWidth(),
                                    placeholder = { Text("Search by Bill No, Chemist Name, or Date...") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (invoiceSearchQuery.isNotEmpty()) {
                                            IconButton(onClick = { invoiceSearchQuery = "" }) {
                                                Icon(Icons.Default.Clear, contentDescription = null)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp)
                                )

                                Spacer(modifier = Modifier.height(10.dp))

                                val filteredInvoices = remember(saleInvoices, invoiceSearchQuery) {
                                    if (invoiceSearchQuery.isBlank()) {
                                        saleInvoices
                                    } else {
                                        saleInvoices.filter {
                                            it.invoiceNo.contains(invoiceSearchQuery, ignoreCase = true) ||
                                                    it.retailerName.contains(invoiceSearchQuery, ignoreCase = true)
                                        }
                                    }
                                }

                                if (filteredInvoices.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(1f),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(
                                                Icons.Default.ReceiptLong,
                                                contentDescription = null,
                                                modifier = Modifier.size(48.dp),
                                                tint = MaterialTheme.colorScheme.outline
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                "No matching sale invoices found",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.outline
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(filteredInvoices) { inv ->
                                            val daysDiff = ((System.currentTimeMillis() - inv.date) / (1000 * 60 * 60 * 24)).toInt()
                                            val isWithin7Days = daysDiff <= 7

                                            Card(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clickable {
                                                        selectedInvoice = inv
                                                        returnQuantities = emptyMap()
                                                        returnReasons = emptyMap()
                                                    },
                                                shape = RoundedCornerShape(12.dp),
                                                colors = CardDefaults.cardColors(
                                                    containerColor = if (isWithin7Days)
                                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                                    else
                                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                                ),
                                                border = if (isWithin7Days)
                                                    androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.5f))
                                                else null
                                            ) {
                                                Column(modifier = Modifier.padding(14.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Column {
                                                            Text(
                                                                "Bill No: ${inv.invoiceNo}",
                                                                fontWeight = FontWeight.Bold,
                                                                style = MaterialTheme.typography.bodyLarge
                                                            )
                                                            Text(
                                                                "Chemist: ${inv.retailerName}",
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }

                                                        // 7-Day Policy Badge
                                                        Surface(
                                                            shape = RoundedCornerShape(16.dp),
                                                            color = if (isWithin7Days) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Icon(
                                                                    if (isWithin7Days) Icons.Default.CheckCircle else Icons.Default.Warning,
                                                                    contentDescription = null,
                                                                    tint = if (isWithin7Days) Color(0xFF15803D) else Color(0xFFB91C1C),
                                                                    modifier = Modifier.size(13.dp)
                                                                )
                                                                Spacer(modifier = Modifier.width(4.dp))
                                                                Text(
                                                                    if (isWithin7Days) "Day ${daysDiff + 1} of 7 (Eligible)" else "$daysDiff days old (>7 Days)",
                                                                    fontSize = 11.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (isWithin7Days) Color(0xFF15803D) else Color(0xFFB91C1C)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.height(6.dp))

                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween
                                                    ) {
                                                        Text(
                                                            "Bill Date: ${sdfDate.format(Date(inv.date))}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Text(
                                                            "Total Amount: ₹${String.format(Locale.US, "%.2f", inv.totalAmount)}",
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = Color(0xFF1E3A8A)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Step 2: Selected Invoice - Choose Items, Batch, Expiry & Return Quantities
                            val inv = selectedInvoice!!
                            val daysDiff = ((System.currentTimeMillis() - inv.date) / (1000 * 60 * 60 * 24)).toInt()
                            val isWithin7Days = daysDiff <= 7

                            val invoiceItems = remember(inv.itemsJson) {
                                try {
                                    Json.decodeFromString(ListSerializer(SaleInvoiceItem.serializer()), inv.itemsJson)
                                } catch (e: Exception) {
                                    emptyList<SaleInvoiceItem>()
                                }
                            }

                            // Calculate Financials based on selected return items
                            val selectedItemsList: List<NoteItem> = remember(returnQuantities, returnReasons, invoiceItems) {
                                invoiceItems.mapNotNull { item ->
                                    val key = "${item.description}_${item.batch}"
                                    val qty = returnQuantities[key] ?: 0
                                    if (qty > 0) {
                                        val rate = item.rate
                                        val taxable = (qty * rate)
                                        val gstRate = item.cgstPercent + item.sgstPercent
                                        val cgst = taxable * (item.cgstPercent / 100.0)
                                        val sgst = taxable * (item.sgstPercent / 100.0)
                                        val total = taxable + cgst + sgst
                                        val reason = returnReasons[key] ?: "Chemist Return / Damage"
                                        NoteItem(
                                            medicineId = 0,
                                            name = item.description,
                                            manufacturer = item.mfg,
                                            batch = item.batch,
                                            expiry = item.expDt,
                                            qty = qty,
                                            originalQty = item.qty,
                                            rate = rate,
                                            gstRate = gstRate,
                                            taxableAmount = taxable,
                                            cgstAmount = cgst,
                                            sgstAmount = sgst,
                                            totalAmount = total,
                                            reason = reason
                                        )
                                    } else null
                                }
                            }

                            val subtotalTaxable = selectedItemsList.sumOf { it.taxableAmount }
                            val totalCgst = selectedItemsList.sumOf { it.cgstAmount }
                            val totalSgst = selectedItemsList.sumOf { it.sgstAmount }
                            val rawGrandTotal = subtotalTaxable + totalCgst + totalSgst
                            val roundedGrandTotal = Math.round(rawGrandTotal * 100.0) / 100.0
                            val roundOff = roundedGrandTotal - rawGrandTotal

                            Column(modifier = Modifier.fillMaxSize()) {
                                // Invoice Details Bar
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    "Bill No: ${inv.invoiceNo}",
                                                    fontWeight = FontWeight.Bold,
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                // 7-Day Badge
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (isWithin7Days) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                                                ) {
                                                    Text(
                                                        text = if (isWithin7Days) "Day ${daysDiff + 1} of 7 (Valid)" else "$daysDiff Days (Exceeded 7-Day Window)",
                                                        color = if (isWithin7Days) Color(0xFF15803D) else Color(0xFFB91C1C),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                "Chemist: ${inv.retailerName} | Bill Date: ${sdfDate.format(Date(inv.date))}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }

                                        TextButton(
                                            onClick = {
                                                selectedInvoice = null
                                                returnQuantities = emptyMap()
                                                returnReasons = emptyMap()
                                            }
                                        ) {
                                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Change Bill")
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Note Type Selection (Credit Note vs Debit Note)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    FilterChip(
                                        selected = selectedNoteType == "SALE_CREDIT_NOTE",
                                        onClick = { selectedNoteType = "SALE_CREDIT_NOTE" },
                                        label = { Text("Sale Credit Note (Stock Return / Refund)") },
                                        leadingIcon = {
                                            Icon(
                                                if (selectedNoteType == "SALE_CREDIT_NOTE") Icons.Default.Check else Icons.Default.AssignmentReturn,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFDCFCE7),
                                            selectedLabelColor = Color(0xFF15803D)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )

                                    FilterChip(
                                        selected = selectedNoteType == "SALE_DEBIT_NOTE",
                                        onClick = { selectedNoteType = "SALE_DEBIT_NOTE" },
                                        label = { Text("Sale Debit Note (Price Revision / Charge)") },
                                        leadingIcon = {
                                            Icon(
                                                if (selectedNoteType == "SALE_DEBIT_NOTE") Icons.Default.Check else Icons.Default.AddCard,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Color(0xFFF3E8FF),
                                            selectedLabelColor = Color(0xFF7E22CE)
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (!isWithin7Days) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Surface(
                                        color = Color(0xFFFFFBEB),
                                        shape = RoundedCornerShape(8.dp),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Info, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                "Notice: Sale billing date is $daysDiff days old (7-day standard policy exceeded).",
                                                fontSize = 11.5.sp,
                                                color = Color(0xFF92400E)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    "Items Sold in Bill (Select Return Quantity):",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                // List of Medicines with Bill No, Batch, Expiry, Billed Qty & Return Stepper
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(invoiceItems) { item ->
                                        val key = "${item.description}_${item.batch}"
                                        val currentQty = returnQuantities[key] ?: 0
                                        val currentReason = returnReasons[key] ?: "Chemist Return"

                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = CardDefaults.cardColors(
                                                containerColor = if (currentQty > 0)
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                                else
                                                    MaterialTheme.colorScheme.surface
                                            ),
                                            border = androidx.compose.foundation.BorderStroke(
                                                1.dp,
                                                if (currentQty > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                            )
                                        ) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            item.description,
                                                            fontWeight = FontWeight.Bold,
                                                            style = MaterialTheme.typography.bodyMedium
                                                        )
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                        ) {
                                                            Text(
                                                                "📦 Batch: ${item.batch}",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Text(
                                                                "⏳ Expiry: ${item.expDt}",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Text(
                                                                "Billed Qty: ${item.qty}",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                fontWeight = FontWeight.SemiBold
                                                            )
                                                        }
                                                        Text(
                                                            "Rate: ₹${item.rate} | GST: ${item.cgstPercent + item.sgstPercent}%",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }

                                                    // Quantity Stepper
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        IconButton(
                                                            onClick = {
                                                                if (currentQty > 0) {
                                                                    returnQuantities = returnQuantities + (key to currentQty - 1)
                                                                }
                                                            },
                                                            enabled = currentQty > 0,
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(Icons.Default.RemoveCircleOutline, contentDescription = null)
                                                        }

                                                        Text(
                                                            "$currentQty",
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 15.sp,
                                                            modifier = Modifier.padding(horizontal = 6.dp)
                                                        )

                                                        IconButton(
                                                            onClick = {
                                                                if (currentQty < item.qty) {
                                                                    returnQuantities = returnQuantities + (key to currentQty + 1)
                                                                }
                                                            },
                                                            enabled = currentQty < item.qty,
                                                            modifier = Modifier.size(32.dp)
                                                        ) {
                                                            Icon(Icons.Default.AddCircleOutline, contentDescription = null)
                                                        }
                                                    }
                                                }

                                                // Reason row if selected
                                                if (currentQty > 0) {
                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("Reason:", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                                        Spacer(modifier = Modifier.width(6.dp))
                                                        listOf("Chemist Return", "Damaged", "Expiry Near", "Wrong Item").forEach { r ->
                                                            Surface(
                                                                shape = RoundedCornerShape(8.dp),
                                                                color = if (currentReason == r) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                                modifier = Modifier
                                                                    .padding(end = 4.dp)
                                                                    .clickable {
                                                                        returnReasons = returnReasons + (key to r)
                                                                    }
                                                            ) {
                                                                Text(
                                                                    r,
                                                                    fontSize = 10.sp,
                                                                    color = if (currentReason == r) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                // Bottom Summary & Process Button
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                "Selected Items: ${selectedItemsList.size} (${selectedItemsList.sumOf { it.qty }} units)",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "Taxable: ₹${String.format(Locale.US, "%.2f", subtotalTaxable)} | GST: ₹${String.format(Locale.US, "%.2f", totalCgst + totalSgst)}",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                val noteTitle = if (selectedNoteType == "SALE_CREDIT_NOTE") "Net Credit Amount" else "Net Debit Amount"
                                                Text(noteTitle, style = MaterialTheme.typography.labelSmall)
                                                Text(
                                                    "₹${String.format(Locale.US, "%.2f", roundedGrandTotal)}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (selectedNoteType == "SALE_CREDIT_NOTE") Color(0xFF15803D) else Color(0xFF7E22CE)
                                                )
                                            }

                                            Button(
                                                onClick = {
                                                    if (selectedItemsList.isEmpty()) {
                                                        Toast.makeText(context, "Please select at least 1 item to return/adjust", Toast.LENGTH_SHORT).show()
                                                        return@Button
                                                    }

                                                    isProcessing = true
                                                    val noteNo = if (selectedNoteType == "SALE_CREDIT_NOTE") "SCN-${System.currentTimeMillis() % 1000000}" else "SDN-${System.currentTimeMillis() % 1000000}"
                                                    val itemsJson = Json.encodeToString(ListSerializer(NoteItem.serializer()), selectedItemsList)

                                                    val noteEntity = CreditDebitNote(
                                                        noteNo = noteNo,
                                                        noteType = selectedNoteType,
                                                        date = System.currentTimeMillis(),
                                                        originalBillNo = inv.invoiceNo,
                                                        originalBillDate = inv.date,
                                                        partyType = "RETAILER",
                                                        partyId = inv.retailerId,
                                                        partyName = inv.retailerName,
                                                        partyAddress = inv.customerAddress,
                                                        partyGstin = inv.customerGstin,
                                                        partyPhone = inv.customerPhone,
                                                        itemsJson = itemsJson,
                                                        taxableAmount = subtotalTaxable,
                                                        cgstAmount = totalCgst,
                                                        sgstAmount = totalSgst,
                                                        roundOff = roundOff,
                                                        grandTotal = roundedGrandTotal,
                                                        reason = generalReasonSummary,
                                                        daysSinceBillDate = daysDiff,
                                                        isWithin7Days = isWithin7Days,
                                                        status = "Completed"
                                                    )

                                                    viewModel.processCreditDebitNote(
                                                        note = noteEntity,
                                                        items = selectedItemsList,
                                                        onSuccess = { savedNote ->
                                                            isProcessing = false
                                                            Toast.makeText(context, "Note ${savedNote.noteNo} created successfully! Stock updated.", Toast.LENGTH_LONG).show()

                                                            // Set preview
                                                            previewNote = UnifiedNotePrintModel(
                                                                noteNo = savedNote.noteNo,
                                                                noteType = savedNote.noteType,
                                                                date = savedNote.date,
                                                                originalBillNo = savedNote.originalBillNo,
                                                                originalBillDate = savedNote.originalBillDate,
                                                                partyType = savedNote.partyType,
                                                                partyName = savedNote.partyName,
                                                                partyAddress = savedNote.partyAddress,
                                                                partyGstin = savedNote.partyGstin,
                                                                partyPhone = savedNote.partyPhone,
                                                                items = selectedItemsList,
                                                                taxableAmount = savedNote.taxableAmount,
                                                                cgstAmount = savedNote.cgstAmount,
                                                                sgstAmount = savedNote.sgstAmount,
                                                                roundOff = savedNote.roundOff,
                                                                grandTotal = savedNote.grandTotal,
                                                                reasonSummary = savedNote.reason,
                                                                daysSinceBillDate = savedNote.daysSinceBillDate,
                                                                isWithin7Days = savedNote.isWithin7Days
                                                            )

                                                            selectedInvoice = null
                                                            returnQuantities = emptyMap()
                                                            returnReasons = emptyMap()
                                                            selectedTab = 1
                                                        },
                                                        onError = { err ->
                                                            isProcessing = false
                                                            Toast.makeText(context, "Error: $err", Toast.LENGTH_LONG).show()
                                                        }
                                                    )
                                                },
                                                enabled = selectedItemsList.isNotEmpty() && !isProcessing,
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = if (selectedNoteType == "SALE_CREDIT_NOTE") Color(0xFF15803D) else Color(0xFF7E22CE)
                                                ),
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                if (isProcessing) {
                                                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                } else {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                }
                                                Text("Issue Note & Update Stock")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // TAB 1: SALE NOTES HISTORY
                        if (saleNotes.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.Description,
                                        contentDescription = null,
                                        modifier = Modifier.size(56.dp),
                                        tint = MaterialTheme.colorScheme.outline
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        "No Sale Credit / Debit Notes issued yet",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Select 'New Sale Return' to process customer returns within 7 days.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(saleNotes) { note ->
                                    val itemsList = remember(note.itemsJson) {
                                        try {
                                            Json.decodeFromString(ListSerializer(NoteItem.serializer()), note.itemsJson)
                                        } catch (e: Exception) {
                                            emptyList<NoteItem>()
                                        }
                                    }

                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            if (note.noteType == "SALE_CREDIT_NOTE") Color(0xFF15803D).copy(alpha = 0.4f) else Color(0xFF7E22CE).copy(alpha = 0.4f)
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = if (note.noteType == "SALE_CREDIT_NOTE") Color(0xFFDCFCE7) else Color(0xFFF3E8FF)
                                                    ) {
                                                        Text(
                                                            if (note.noteType == "SALE_CREDIT_NOTE") "SALE CREDIT NOTE" else "SALE DEBIT NOTE",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (note.noteType == "SALE_CREDIT_NOTE") Color(0xFF15803D) else Color(0xFF7E22CE),
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        note.noteNo,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.bodyLarge
                                                    )
                                                }

                                                // 7-Day Compliance Tag
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = if (note.isWithin7Days) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                                                ) {
                                                    Text(
                                                        if (note.isWithin7Days) "7-Day Verified (Day ${note.daysSinceBillDate + 1})" else "${note.daysSinceBillDate} Days Old",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (note.isWithin7Days) Color(0xFF15803D) else Color(0xFFB91C1C),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(6.dp))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column {
                                                    Text(
                                                        "Chemist: ${note.partyName}",
                                                        fontWeight = FontWeight.SemiBold,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        "Original Bill Ref: ${note.originalBillNo} (Date: ${sdfDate.format(Date(note.originalBillDate))})",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        "Amount: ₹${String.format(Locale.US, "%.2f", note.grandTotal)}",
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = if (note.noteType == "SALE_CREDIT_NOTE") Color(0xFF15803D) else Color(0xFF7E22CE)
                                                    )
                                                    Text(
                                                        "Issued: ${sdfDate.format(Date(note.date))}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(8.dp))

                                            // Medicines with Batch & Expiry
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Text(
                                                        "Items & Batch Breakdown:",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    itemsList.forEach { item ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 2.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                "• ${item.name} (B:${item.batch} | Exp:${item.expiry})",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Medium
                                                            )
                                                            Text(
                                                                "Qty: ${item.qty} | ₹${String.format(Locale.US, "%.2f", item.totalAmount)}",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(10.dp))

                                            // Action Buttons: Share PDF, WhatsApp, View
                                            val noteModel = UnifiedNotePrintModel(
                                                noteNo = note.noteNo,
                                                noteType = note.noteType,
                                                date = note.date,
                                                originalBillNo = note.originalBillNo,
                                                originalBillDate = note.originalBillDate,
                                                partyType = note.partyType,
                                                partyName = note.partyName,
                                                partyAddress = note.partyAddress,
                                                partyGstin = note.partyGstin,
                                                partyPhone = note.partyPhone,
                                                items = itemsList,
                                                taxableAmount = note.taxableAmount,
                                                cgstAmount = note.cgstAmount,
                                                sgstAmount = note.sgstAmount,
                                                roundOff = note.roundOff,
                                                grandTotal = note.grandTotal,
                                                reasonSummary = note.reason,
                                                daysSinceBillDate = note.daysSinceBillDate,
                                                isWithin7Days = note.isWithin7Days
                                            )

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedButton(
                                                    onClick = { previewNote = noteModel },
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Preview", fontSize = 12.sp)
                                                }

                                                Spacer(modifier = Modifier.width(6.dp))

                                                OutlinedButton(
                                                    onClick = { PdfGenerator.generateAndShareUnifiedNote(context, noteModel) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Share PDF", fontSize = 12.sp)
                                                }

                                                Spacer(modifier = Modifier.width(6.dp))

                                                Button(
                                                    onClick = { PdfGenerator.shareUnifiedNoteToWhatsApp(context, noteModel, note.partyPhone) },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                                ) {
                                                    Icon(Icons.Default.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("WhatsApp", fontSize = 12.sp, color = Color.White)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Unified Note Preview Modal
    previewNote?.let { model ->
        UnifiedNotePreviewDialog(
            model = model,
            onDismiss = { previewNote = null }
        )
    }
}
