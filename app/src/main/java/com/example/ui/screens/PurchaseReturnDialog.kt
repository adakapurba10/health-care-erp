package com.example.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.data.db.PurchaseInvoice
import com.example.data.db.PurchaseItem
import com.example.data.db.PurchaseReturn
import com.example.data.db.PurchaseReturnItem
import com.example.ui.MainViewModel
import com.example.util.CreditNotePrintModel
import com.example.util.PdfGenerator
import kotlinx.serialization.json.Json
import kotlinx.serialization.builtins.ListSerializer
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseReturnDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val purchaseInvoices by viewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val pastCreditNotes by viewModel.purchaseReturns.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(0) } // 0: New Return, 1: Credit Notes History
    var selectedInvoice by remember { mutableStateOf<PurchaseInvoice?>(null) }
    var invoiceSearchQuery by remember { mutableStateOf("") }

    // Selected Return Items state: Item name+batch -> ReturnQty, Reason
    var returnQuantities by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var returnReasons by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var generalReasonSummary by remember { mutableStateOf("Damaged / Expired / Slow Moving Goods Return") }

    // After generation state
    var generatedCreditNote by remember { mutableStateOf<CreditNotePrintModel?>(null) }
    var previewCreditNote by remember { mutableStateOf<CreditNotePrintModel?>(null) }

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
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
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
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.AssignmentReturn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onError
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Purchase Return & Credit Note",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    "Auto Stock Deduction & Supplier Credit Adjustment",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Tab Switcher: New Return vs Credit Notes History
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("New Purchase Return", fontWeight = FontWeight.SemiBold)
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
                                Text("Credit Notes (${pastCreditNotes.size})", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    )
                }

                // Tab 0: New Return Flow
                if (selectedTab == 0) {
                    if (generatedCreditNote != null) {
                        // Success View with instant PDF and WhatsApp share
                        CreditNoteSuccessView(
                            model = generatedCreditNote!!,
                            context = context,
                            onPreviewPdf = { previewCreditNote = generatedCreditNote },
                            onNewReturn = {
                                generatedCreditNote = null
                                selectedInvoice = null
                                returnQuantities = emptyMap()
                                returnReasons = emptyMap()
                            },
                            onClose = onDismiss
                        )
                    } else if (selectedInvoice == null) {
                        // STEP 1: Search and Select Purchase Invoice
                        InvoiceSelectionStep(
                            invoices = purchaseInvoices,
                            searchQuery = invoiceSearchQuery,
                            onSearchQueryChange = { invoiceSearchQuery = it },
                            onSelectInvoice = { inv ->
                                selectedInvoice = inv
                                // Parse items and reset selection
                                returnQuantities = emptyMap()
                                returnReasons = emptyMap()
                            }
                        )
                    } else {
                        // STEP 2: Select Items, Qty, Reasons, & Confirm
                        ItemReturnStep(
                            invoice = selectedInvoice!!,
                            returnQuantities = returnQuantities,
                            returnReasons = returnReasons,
                            generalReasonSummary = generalReasonSummary,
                            onReasonSummaryChange = { generalReasonSummary = it },
                            onQuantityChange = { key, qty ->
                                val map = returnQuantities.toMutableMap()
                                if (qty <= 0) map.remove(key) else map[key] = qty
                                returnQuantities = map
                            },
                            onItemReasonChange = { key, reason ->
                                val map = returnReasons.toMutableMap()
                                map[key] = reason
                                returnReasons = map
                            },
                            onBackToInvoices = {
                                selectedInvoice = null
                                returnQuantities = emptyMap()
                                returnReasons = emptyMap()
                            },
                            onConfirmReturn = { selectedReturnItems ->
                                viewModel.processPurchaseReturn(
                                    originalInvoice = selectedInvoice,
                                    supplierId = selectedInvoice?.supplierId ?: 0,
                                    supplierName = selectedInvoice?.supplierName ?: "Supplier",
                                    supplierGstin = selectedInvoice?.supplierGstin ?: "",
                                    supplierPhone = selectedInvoice?.supplierPhone ?: "",
                                    selectedItems = selectedReturnItems,
                                    reasonSummary = generalReasonSummary,
                                    onSuccess = { printModel ->
                                        generatedCreditNote = printModel
                                        Toast.makeText(context, "Credit Note ${printModel.creditNoteNo} Generated & Stock Deducted!", Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                        )
                    }
                } else {
                    // Tab 1: Past Credit Notes History List
                    CreditNotesHistoryStep(
                        creditNotes = pastCreditNotes,
                        context = context,
                        onViewCreditNote = { cn ->
                            // Rebuild CreditNotePrintModel from entity
                            try {
                                val items: List<PurchaseReturnItem> = Json.decodeFromString(
                                    ListSerializer(PurchaseReturnItem.serializer()),
                                    cn.itemsJson
                                )
                                previewCreditNote = CreditNotePrintModel(
                                    creditNoteNo = cn.creditNoteNo,
                                    date = cn.date,
                                    originalInvoiceNo = cn.originalPurchaseBillNo,
                                    originalInvoiceDate = cn.originalPurchaseDate,
                                    supplierName = cn.supplierName,
                                    supplierGstin = cn.supplierGstin,
                                    supplierPhone = cn.supplierPhone,
                                    items = items,
                                    taxableAmount = cn.taxableAmount,
                                    cgstAmount = cn.cgstAmount,
                                    sgstAmount = cn.sgstAmount,
                                    roundOff = cn.roundOff,
                                    grandTotalCredit = cn.grandTotalCredit,
                                    reasonSummary = cn.reason
                                )
                            } catch (e: Exception) {
                                Toast.makeText(context, "Error loading credit note details", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }

    // PDF Preview Dialog
    previewCreditNote?.let { model ->
        CreditNotePreviewDialog(
            model = model,
            onDismiss = { previewCreditNote = null }
        )
    }
}

@Composable
private fun InvoiceSelectionStep(
    invoices: List<PurchaseInvoice>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectInvoice: (PurchaseInvoice) -> Unit
) {
    val filteredInvoices = remember(invoices, searchQuery) {
        invoices.filter { inv ->
            inv.purchaseBillNo.contains(searchQuery, ignoreCase = true) ||
                    inv.supplierName.contains(searchQuery, ignoreCase = true) ||
                    inv.supplierGstin.contains(searchQuery, ignoreCase = true) ||
                    inv.itemsJson.contains(searchQuery, ignoreCase = true)
        }
    }

    val sdf = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            "Step 1: Select Past Purchase Invoice",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            "Choose an invoice to pick items for return and auto-deduct Room inventory stock:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search by Bill No, Supplier, or Medicine Name...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                    }
                }
            },
            shape = RoundedCornerShape(12.dp),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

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
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "No purchase invoices found",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Scan or upload a purchase bill first to track invoice returns.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredInvoices) { inv ->
                    val itemsCount = remember(inv.itemsJson) {
                        try {
                            val list: List<PurchaseItem> = Json.decodeFromString(
                                ListSerializer(PurchaseItem.serializer()),
                                inv.itemsJson
                            )
                            list.size
                        } catch (e: Exception) {
                            0
                        }
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectInvoice(inv) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        ),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            inv.purchaseBillNo,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        sdf.format(Date(inv.date)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Surface(
                                    color = if (inv.status.contains("Returned", ignoreCase = true)) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        inv.status,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (inv.status.contains("Returned", ignoreCase = true)) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                inv.supplierName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (inv.supplierGstin.isNotBlank()) {
                                Text(
                                    "GSTIN: ${inv.supplierGstin}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "📦 $itemsCount Items in Bill",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Bill Total: ₹${String.format(Locale.US, "%.2f", inv.totalAmount)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemReturnStep(
    invoice: PurchaseInvoice,
    returnQuantities: Map<String, Int>,
    returnReasons: Map<String, String>,
    generalReasonSummary: String,
    onReasonSummaryChange: (String) -> Unit,
    onQuantityChange: (String, Int) -> Unit,
    onItemReasonChange: (String, String) -> Unit,
    onBackToInvoices: () -> Unit,
    onConfirmReturn: (List<PurchaseReturnItem>) -> Unit
) {
    val itemsList = remember(invoice.itemsJson) {
        try {
            val list: List<PurchaseItem> = Json.decodeFromString(
                ListSerializer(PurchaseItem.serializer()),
                invoice.itemsJson
            )
            list
        } catch (e: Exception) {
            emptyList()
        }
    }

    val reasonsList = listOf(
        "Near Expiry / Expired",
        "Damaged / Broken Seal",
        "Slow Moving Stock",
        "Wrong Batch / Item Sent",
        "Batch Quality Recall",
        "Excess Supply / Order Mistake"
    )

    // Calculate selected items for return
    val selectedReturnItems = remember(itemsList, returnQuantities, returnReasons) {
        itemsList.mapNotNull { item ->
            val key = "${item.name}_${item.batch}"
            val qty = returnQuantities[key] ?: 0
            if (qty > 0) {
                val reason = returnReasons[key] ?: "Damaged / Expired Return"
                val taxable = (item.purchaseRate * qty)
                val halfGst = (item.gstRate / 2.0)
                val cgst = taxable * (halfGst / 100.0)
                val sgst = taxable * (halfGst / 100.0)
                val total = taxable + cgst + sgst
                PurchaseReturnItem(
                    name = item.name,
                    manufacturer = item.manufacturer,
                    batch = item.batch,
                    expiry = item.expiry,
                    purchasedQty = item.qty,
                    returnQty = qty,
                    rate = item.purchaseRate,
                    taxableAmount = taxable,
                    gstRate = item.gstRate,
                    cgstAmount = cgst,
                    sgstAmount = sgst,
                    totalCreditAmount = total,
                    reason = reason
                )
            } else null
        }
    }

    val totalReturnTaxable = selectedReturnItems.sumOf { it.taxableAmount }
    val totalReturnCgst = selectedReturnItems.sumOf { it.cgstAmount }
    val totalReturnSgst = selectedReturnItems.sumOf { it.sgstAmount }
    val totalReturnCredit = totalReturnTaxable + totalReturnCgst + totalReturnSgst

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Step Header with back button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackToInvoices) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column {
                Text(
                    "Step 2: Select Items & Return Qty",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "Invoice: ${invoice.purchaseBillNo} • ${invoice.supplierName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Return items list
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(itemsList) { item ->
                val key = "${item.name}_${item.batch}"
                val currentQty = returnQuantities[key] ?: 0
                val currentReason = returnReasons[key] ?: "Near Expiry / Expired"
                var expandedReasonDropdown by remember { mutableStateOf(false) }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (currentQty > 0) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    border = if (currentQty > 0) CardDefaults.outlinedCardBorder().copy(width = 1.5.dp) else null
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text("Mfg: ${item.manufacturer} | Batch: ${item.batch} | Exp: ${item.expiry}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("Purchased: ${item.qty} units @ ₹${item.purchaseRate} (GST: ${item.gstRate}%)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                            }

                            // Stepper Controls
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = { if (currentQty > 0) onQuantityChange(key, currentQty - 1) },
                                    enabled = currentQty > 0
                                ) {
                                    Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease")
                                }
                                Surface(
                                    color = if (currentQty > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        "$currentQty",
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        fontWeight = FontWeight.Bold,
                                        color = if (currentQty > 0) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { if (currentQty < item.qty) onQuantityChange(key, currentQty + 1) },
                                    enabled = currentQty < item.qty
                                ) {
                                    Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase")
                                }
                                TextButton(
                                    onClick = { onQuantityChange(key, item.qty) },
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Text("ALL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (currentQty > 0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Reason selector
                                Box {
                                    AssistChip(
                                        onClick = { expandedReasonDropdown = true },
                                        label = { Text("Reason: $currentReason", fontSize = 11.sp) },
                                        trailingIcon = { Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    )
                                    DropdownMenu(
                                        expanded = expandedReasonDropdown,
                                        onDismissRequest = { expandedReasonDropdown = false }
                                    ) {
                                        reasonsList.forEach { reasonOption ->
                                            DropdownMenuItem(
                                                text = { Text(reasonOption, fontSize = 12.sp) },
                                                onClick = {
                                                    onItemReasonChange(key, reasonOption)
                                                    expandedReasonDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }

                                val creditForItem = (item.purchaseRate * currentQty) * (1 + item.gstRate / 100.0)
                                Text(
                                    "Credit: ₹${String.format(Locale.US, "%.2f", creditForItem)}",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Financial Summary and Confirmation Footer
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Items Returned: ${selectedReturnItems.size} (${selectedReturnItems.sumOf { it.returnQty }} units)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Taxable: ₹${String.format(Locale.US, "%.2f", totalReturnTaxable)}", style = MaterialTheme.typography.bodyMedium)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("GST Credit (CGST+SGST): ₹${String.format(Locale.US, "%.2f", totalReturnCgst + totalReturnSgst)}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Total Credit: ₹${String.format(Locale.US, "%.2f", totalReturnCredit)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { onConfirmReturn(selectedReturnItems) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = selectedReturnItems.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Confirm Return & Generate Credit Note",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun CreditNoteSuccessView(
    model: CreditNotePrintModel,
    context: Context,
    onPreviewPdf: () -> Unit,
    onNewReturn: () -> Unit,
    onClose: () -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            "Credit Note Generated Successfully!",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Stock levels have been automatically adjusted in Room Database.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Credit Note Summary Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Credit Note No:", fontWeight = FontWeight.SemiBold)
                    Text(model.creditNoteNo, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Original Bill Ref:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(model.originalInvoiceNo, fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Supplier:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(model.supplierName, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Total Returned Items:", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${model.items.size} (${model.items.sumOf { it.returnQty }} units)", fontWeight = FontWeight.Medium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Divider()
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Net Credit Amount:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "₹${String.format(Locale.US, "%.2f", model.grandTotalCredit)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Action Buttons
        Button(
            onClick = { PdfGenerator.generateAndShareCreditNote(context, model) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Share, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Share Credit Note PDF Document", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = { PdfGenerator.shareCreditNoteToWhatsApp(context, model) },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Send, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Send to Supplier on WhatsApp", fontWeight = FontWeight.Bold, color = Color.White)
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = onPreviewPdf,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Preview / Print Credit Note")
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TextButton(
                onClick = onNewReturn,
                modifier = Modifier.weight(1f)
            ) {
                Text("Process Another Return")
            }
            TextButton(
                onClick = onClose,
                modifier = Modifier.weight(1f)
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
private fun CreditNotesHistoryStep(
    creditNotes: List<PurchaseReturn>,
    context: Context,
    onViewCreditNote: (PurchaseReturn) -> Unit
) {
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Generated Credit Notes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            val totalCreditValue = creditNotes.sumOf { it.grandTotalCredit }
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    "Total: ₹${String.format(Locale.US, "%.2f", totalCreditValue)}",
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (creditNotes.isEmpty()) {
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
                        modifier = Modifier.size(56.dp),
                        tint = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No Credit Notes recorded yet", fontWeight = FontWeight.SemiBold)
                    Text("Processed purchase returns will show up here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(creditNotes) { cn ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onViewCreditNote(cn) },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        border = CardDefaults.outlinedCardBorder()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        cn.creditNoteNo,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                Text(
                                    sdf.format(Date(cn.date)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                cn.supplierName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Original Ref: ${cn.originalPurchaseBillNo} • Reason: ${cn.reason}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Taxable: ₹${String.format(Locale.US, "%.2f", cn.taxableAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Credit Total: ₹${String.format(Locale.US, "%.2f", cn.grandTotalCredit)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { onViewCreditNote(cn) }
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("View PDF & Share")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
