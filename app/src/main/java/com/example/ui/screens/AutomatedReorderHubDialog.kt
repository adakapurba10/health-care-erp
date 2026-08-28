package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.Medicine
import com.example.data.db.PurchaseInvoice
import com.example.data.db.PurchaseItem
import com.example.data.db.Supplier
import com.example.data.models.DirectPurchaseInwardData
import com.example.data.reorder.*
import com.example.ui.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomatedReorderHubDialog(
    viewModel: MainViewModel,
    preSelectedSupplier: Supplier? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    val allMedicines by viewModel.medicines.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchaseInvoices by viewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val lowStockThreshold by viewModel.lowStockThreshold.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedMultiplier by remember { mutableIntStateOf(4) } // Target stock multiplier (e.g. 4x threshold)
    var selectedUrgencyFilter by remember { mutableStateOf<ReorderUrgency?>(null) }
    var selectedSupplierFilter by remember { mutableStateOf<Supplier?>(preSelectedSupplier) }

    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    // Generate initial grouped recommendations
    val rawReorderGroups = remember(allMedicines, suppliers, purchaseInvoices, lowStockThreshold, selectedMultiplier) {
        SupplierReorderEngine.generateReorderRecommendations(
            medicines = allMedicines,
            suppliers = suppliers,
            purchaseInvoices = purchaseInvoices,
            lowStockThreshold = lowStockThreshold,
            targetMultiplier = selectedMultiplier
        )
    }

    // Mutable state of editable reorder groups
    var editableReorderGroups by remember(rawReorderGroups) {
        mutableStateOf(rawReorderGroups)
    }

    // Filter groups
    val filteredGroups = remember(editableReorderGroups, searchQuery, selectedUrgencyFilter, selectedSupplierFilter) {
        editableReorderGroups.filter { group ->
            val matchesSupplierFilter = selectedSupplierFilter == null || group.supplier.id == selectedSupplierFilter?.id || group.supplier.name.equals(selectedSupplierFilter?.name, ignoreCase = true)
            val matchesSearch = searchQuery.isBlank() ||
                    group.supplier.name.contains(searchQuery, ignoreCase = true) ||
                    group.items.any { it.name.contains(searchQuery, ignoreCase = true) || it.manufacturer.contains(searchQuery, ignoreCase = true) }

            matchesSupplierFilter && matchesSearch
        }.map { group ->
            if (selectedUrgencyFilter == null) group
            else group.copy(items = group.items.filter { it.urgency == selectedUrgencyFilter })
        }.filter { it.items.isNotEmpty() }
    }

    val totalLowStockSkus = remember(filteredGroups) { filteredGroups.sumOf { it.items.size } }
    val totalEstimatedReorderValue = remember(filteredGroups) { filteredGroups.sumOf { it.grandTotalEstimated } }
    val totalSuggestedUnits = remember(filteredGroups) { filteredGroups.sumOf { g -> g.items.sumOf { it.suggestedOrderQty } } }

    var showAddCustomMedicineDialog by remember { mutableStateOf<Supplier?>(null) }
    var viewingPurchaseOrderPreview by remember { mutableStateOf<PurchaseOrder?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 10.dp, horizontal = 6.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header Bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceColorAtElevation(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "⚡ Automated Reorder Center",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFF0284C7)
                                    ) {
                                        Text(
                                            text = "WHOLESALER LINKED",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Auto-mapped to suppliers from purchase bills & mfg agencies",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(onClick = {
                            if (filteredGroups.isNotEmpty()) {
                                shareCombinedReorderSummary(context, filteredGroups, totalEstimatedReorderValue)
                            } else {
                                Toast.makeText(context, "No reorder items to share", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Share Reorders")
                        }
                    }
                }

                // Global Stats Banner
                Surface(
                    color = Color(0xFF0284C7).copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Replenishment Requirement", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0369A1), fontWeight = FontWeight.Bold)
                            Text(
                                text = "$totalLowStockSkus SKU(s) • $totalSuggestedUnits Units",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0369A1)
                            )
                            Text(
                                text = "Across ${filteredGroups.size} Wholesalers (Threshold: $lowStockThreshold)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("Est. Procurement Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = currencyFormat.format(totalEstimatedReorderValue),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0284C7)
                            )
                            Text(
                                text = "Incl. Historical GST Rates",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Controls & Filter Bar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Search field
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Filter medicine, manufacturer, wholesaler...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Target Stock Multipliers & Urgency Chips
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            Text(
                                text = "Buffer Target:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 10.dp, end = 4.dp)
                            )
                        }
                        listOf(2 to "2x (Quick)", 4 to "4x (Standard)", 6 to "6x (Bulk)").forEach { (multiplier, label) ->
                            item {
                                FilterChip(
                                    selected = selectedMultiplier == multiplier,
                                    onClick = { selectedMultiplier = multiplier },
                                    label = { Text(label, fontSize = 11.sp) }
                                )
                            }
                        }

                        item {
                            FilterChip(
                                selected = selectedUrgencyFilter == ReorderUrgency.CRITICAL_ZERO_STOCK,
                                onClick = {
                                    selectedUrgencyFilter = if (selectedUrgencyFilter == ReorderUrgency.CRITICAL_ZERO_STOCK) null else ReorderUrgency.CRITICAL_ZERO_STOCK
                                },
                                label = { Text("🚨 Out of Stock (0)", fontSize = 11.sp) }
                            )
                        }

                        if (selectedSupplierFilter != null) {
                            item {
                                InputChip(
                                    selected = true,
                                    onClick = { selectedSupplierFilter = null },
                                    label = { Text("Wholesaler: ${selectedSupplierFilter?.name?.take(15)}...", fontSize = 11.sp) },
                                    trailingIcon = { Icon(Icons.Default.Close, contentDescription = "Remove Filter", modifier = Modifier.size(14.dp)) }
                                )
                            }
                        }
                    }
                }

                // Wholesaler Reorder Group Cards
                if (filteredGroups.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(56.dp), tint = Color(0xFF2E7D32))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("All Inventory Sufficient!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("No medicines currently meet the low-stock reorder condition.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(filteredGroups, key = { it.supplier.name }) { group ->
                            WholesalerReorderCard(
                                group = group,
                                currencyFormat = currencyFormat,
                                onUpdateItemQty = { medicineId, newQty ->
                                    val updatedGroups = editableReorderGroups.map { g ->
                                        if (g.supplier.name == group.supplier.name) {
                                            val updatedItems = g.items.map { item ->
                                                if (item.medicineId == medicineId) item.copy(suggestedOrderQty = newQty.coerceAtLeast(1))
                                                else item
                                            }
                                            val newTaxable = updatedItems.sumOf { it.estimatedTaxableSubtotal }
                                            val newGst = updatedItems.sumOf { it.estimatedGstAmount }
                                            g.copy(
                                                items = updatedItems,
                                                totalEstimatedTaxable = newTaxable,
                                                totalEstimatedGst = newGst,
                                                grandTotalEstimated = newTaxable + newGst
                                            )
                                        } else g
                                    }
                                    editableReorderGroups = updatedGroups
                                },
                                onUpdateItemRate = { medicineId, newRate ->
                                    val updatedGroups = editableReorderGroups.map { g ->
                                        if (g.supplier.name == group.supplier.name) {
                                            val updatedItems = g.items.map { item ->
                                                if (item.medicineId == medicineId) item.copy(lastPurchaseRate = newRate.coerceAtLeast(0.1))
                                                else item
                                            }
                                            val newTaxable = updatedItems.sumOf { it.estimatedTaxableSubtotal }
                                            val newGst = updatedItems.sumOf { it.estimatedGstAmount }
                                            g.copy(
                                                items = updatedItems,
                                                totalEstimatedTaxable = newTaxable,
                                                totalEstimatedGst = newGst,
                                                grandTotalEstimated = newTaxable + newGst
                                            )
                                        } else g
                                    }
                                    editableReorderGroups = updatedGroups
                                },
                                onRemoveItem = { medicineId ->
                                    val updatedGroups = editableReorderGroups.map { g ->
                                        if (g.supplier.name == group.supplier.name) {
                                            val updatedItems = g.items.filter { it.medicineId != medicineId }
                                            val newTaxable = updatedItems.sumOf { it.estimatedTaxableSubtotal }
                                            val newGst = updatedItems.sumOf { it.estimatedGstAmount }
                                            g.copy(
                                                items = updatedItems,
                                                totalEstimatedTaxable = newTaxable,
                                                totalEstimatedGst = newGst,
                                                grandTotalEstimated = newTaxable + newGst
                                            )
                                        } else g
                                    }.filter { it.items.isNotEmpty() }
                                    editableReorderGroups = updatedGroups
                                },
                                onAddMoreMedicines = {
                                    showAddCustomMedicineDialog = group.supplier
                                },
                                onPreviewPo = {
                                    val po = buildPurchaseOrderFromGroup(group)
                                    viewingPurchaseOrderPreview = po
                                },
                                onDirectWhatsAppOrder = {
                                    val po = buildPurchaseOrderFromGroup(group)
                                    dispatchWhatsAppPurchaseOrder(context, po, group.supplier)
                                },
                                onDirectEmailOrder = {
                                    val po = buildPurchaseOrderFromGroup(group)
                                    dispatchEmailPurchaseOrder(context, po, group.supplier)
                                },
                                onCallWholesaler = {
                                    val phone = group.supplier.contactPersonPhone.ifBlank { group.supplier.phone }
                                    if (phone.isNotBlank()) {
                                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                                    } else {
                                        Toast.makeText(context, "No phone number available for ${group.supplier.name}", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onDirectInwardPurchaseBill = {
                                    convertGroupToInwardPurchaseBill(context, viewModel, group) {
                                        // Remove this group from list upon conversion
                                        editableReorderGroups = editableReorderGroups.filter { it.supplier.name != group.supplier.name }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Dialog to add extra medicine from catalog to this supplier's PO
    showAddCustomMedicineDialog?.let { supplier ->
        val supplierProcured = remember(purchaseInvoices, allMedicines, supplier) {
            val pastInvoices = purchaseInvoices.filter {
                (supplier.id > 0 && it.supplierId == supplier.id) || it.supplierName.equals(supplier.name, ignoreCase = true)
            }
            SupplierReorderEngine.extractProcuredMedicines(pastInvoices, supplier.id, supplier.name, allMedicines)
        }

        AddCatalogMedicineToReorderDialog(
            supplier = supplier,
            procuredMedicines = supplierProcured,
            allMedicines = allMedicines,
            onDismiss = { showAddCustomMedicineDialog = null },
            onAddMedicine = { med, qty, rate ->
                val newItem = ReorderRecommendationItem(
                    medicineId = med.id,
                    name = med.name,
                    manufacturer = med.manufacturer,
                    composition = med.composition,
                    currentStock = med.stockQty,
                    threshold = lowStockThreshold,
                    suggestedOrderQty = qty,
                    lastPurchaseRate = rate,
                    mrp = med.mrp,
                    gstRate = med.gstRate,
                    matchedSupplierId = supplier.id,
                    matchedSupplierName = supplier.name,
                    matchedSupplierPhone = supplier.contactPersonPhone.ifBlank { supplier.phone },
                    matchedSupplierEmail = supplier.email,
                    urgency = ReorderUrgency.STANDARD_REORDER,
                    matchSource = "Manual Wholesaler Addition"
                )

                val updatedGroups = editableReorderGroups.map { g ->
                    if (g.supplier.name == supplier.name) {
                        val updatedItems = g.items + newItem
                        val newTaxable = updatedItems.sumOf { it.estimatedTaxableSubtotal }
                        val newGst = updatedItems.sumOf { it.estimatedGstAmount }
                        g.copy(
                            items = updatedItems,
                            totalEstimatedTaxable = newTaxable,
                            totalEstimatedGst = newGst,
                            grandTotalEstimated = newTaxable + newGst
                        )
                    } else g
                }
                editableReorderGroups = updatedGroups
                showAddCustomMedicineDialog = null
                Toast.makeText(context, "Added '${med.name}' to ${supplier.name} reorder", Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Purchase Order Preview & Final Dispatch Sheet
    viewingPurchaseOrderPreview?.let { po ->
        PurchaseOrderPreviewSheet(
            po = po,
            onDismiss = { viewingPurchaseOrderPreview = null },
            onSendWhatsApp = {
                val supplier = suppliers.firstOrNull { it.id == po.supplierId || it.name == po.supplierName }
                    ?: Supplier(name = po.supplierName, phone = po.supplierPhone)
                dispatchWhatsAppPurchaseOrder(context, po, supplier)
            },
            onSendEmail = {
                val supplier = suppliers.firstOrNull { it.id == po.supplierId || it.name == po.supplierName }
                    ?: Supplier(name = po.supplierName, phone = po.supplierPhone, email = po.supplierEmail)
                dispatchEmailPurchaseOrder(context, po, supplier)
            },
            onCopySlip = {
                val slip = SupplierReorderEngine.formatWhatsAppPurchaseOrderMessage(po)
                clipboardManager.setText(AnnotatedString(slip))
                Toast.makeText(context, "Purchase Order copied to clipboard", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun WholesalerReorderCard(
    group: SupplierReorderGroup,
    currencyFormat: NumberFormat,
    onUpdateItemQty: (Int, Int) -> Unit,
    onUpdateItemRate: (Int, Double) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onAddMoreMedicines: () -> Unit,
    onPreviewPo: () -> Unit,
    onDirectWhatsAppOrder: () -> Unit,
    onDirectEmailOrder: () -> Unit,
    onCallWholesaler: () -> Unit,
    onDirectInwardPurchaseBill: () -> Unit
) {
    var isExpanded by remember { mutableStateOf(true) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.2.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Supplier Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF0284C7),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            Icons.Default.Business,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.padding(9.dp)
                        )
                    }
                    Column {
                        Text(
                            text = group.supplier.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (group.supplier.contactPerson.isNotBlank()) {
                                Text(
                                    text = "Rep: ${group.supplier.contactPerson}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            val phone = group.supplier.contactPersonPhone.ifBlank { group.supplier.phone }
                            if (phone.isNotBlank()) {
                                Text(
                                    text = "• $phone",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                IconButton(onClick = { isExpanded = !isExpanded }) {
                    Icon(
                        if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = "Expand/Collapse"
                    )
                }
            }

            // Financial & Dues Ribbon
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Due: ${currencyFormat.format(group.supplier.outstanding)} | Limit: ${currencyFormat.format(group.supplier.creditLimit)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (group.isOverCreditLimit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${group.items.size} SKU(s) • Est: ${currencyFormat.format(group.grandTotalEstimated)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0284C7)
                    )
                }
            }

            // Item rows
            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 10.dp)) {
                    group.items.forEach { item ->
                        ReorderItemRow(
                            item = item,
                            currencyFormat = currencyFormat,
                            onUpdateQty = { qty -> onUpdateItemQty(item.medicineId, qty) },
                            onUpdateRate = { rate -> onUpdateItemRate(item.medicineId, rate) },
                            onRemove = { onRemoveItem(item.medicineId) }
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }

                    // Add Extra item button
                    TextButton(
                        onClick = onAddMoreMedicines,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Item from Wholesaler Catalog", fontSize = 12.sp)
                    }

                    // Action Buttons Ribbon
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Call
                        IconButton(
                            onClick = onCallWholesaler,
                            modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp))
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = "Call", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        // WhatsApp Dispatch (Primary action)
                        Button(
                            onClick = onDirectWhatsAppOrder,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("WhatsApp PO", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }

                        // Email Dispatch
                        OutlinedButton(
                            onClick = onDirectEmailOrder,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.9f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Email PO", fontSize = 11.sp)
                        }

                        // Inward Purchase Bill 1-Tap Conversion
                        Button(
                            onClick = onDirectInwardPurchaseBill,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.DownloadDone, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Inward Bill", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReorderItemRow(
    item: ReorderRecommendationItem,
    currencyFormat: NumberFormat,
    onUpdateQty: (Int) -> Unit,
    onUpdateRate: (Double) -> Unit,
    onRemove: () -> Unit
) {
    var qtyText by remember(item.suggestedOrderQty) { mutableStateOf(item.suggestedOrderQty.toString()) }
    var rateText by remember(item.lastPurchaseRate) { mutableStateOf(String.format(Locale.US, "%.2f", item.lastPurchaseRate)) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Column: Medicine Details
        Column(modifier = Modifier.weight(1.3f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (item.urgency == ReorderUrgency.CRITICAL_ZERO_STOCK) {
                    Surface(shape = RoundedCornerShape(3.dp), color = MaterialTheme.colorScheme.error) {
                        Text("0 STOCK", color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp))
                    }
                }
            }
            Text(
                text = "${item.manufacturer} • Stock: ${item.currentStock} units",
                style = MaterialTheme.typography.labelSmall,
                color = if (item.currentStock <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Source: ${item.matchSource}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 10.sp
            )
        }

        // Right Column: Qty Stepper, Rate, Total
        Row(
            modifier = Modifier.weight(1.7f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            // Stepper
            IconButton(
                onClick = { onUpdateQty((item.suggestedOrderQty - 5).coerceAtLeast(1)) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease", modifier = Modifier.size(18.dp))
            }

            OutlinedTextField(
                value = qtyText,
                onValueChange = {
                    qtyText = it
                    val parsed = it.toIntOrNull()
                    if (parsed != null && parsed > 0) onUpdateQty(parsed)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(52.dp),
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            )

            IconButton(
                onClick = { onUpdateQty(item.suggestedOrderQty + 10) },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase", modifier = Modifier.size(18.dp))
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Subtotal
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = currencyFormat.format(item.estimatedGrandTotal),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0284C7)
                )
                Text(
                    text = "@ ${currencyFormat.format(item.lastPurchaseRate)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(26.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Remove", tint = MaterialTheme.colorScheme.outline, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun AddCatalogMedicineToReorderDialog(
    supplier: Supplier,
    procuredMedicines: List<ProcuredMedicineSummary>,
    allMedicines: List<Medicine>,
    onDismiss: () -> Unit,
    onAddMedicine: (Medicine, Int, Double) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }

    val catalogList = remember(procuredMedicines, allMedicines, searchQuery) {
        val baseList = if (procuredMedicines.isNotEmpty()) {
            allMedicines.filter { med ->
                procuredMedicines.any { it.name.equals(med.name, ignoreCase = true) }
            }.ifEmpty { allMedicines }
        } else {
            allMedicines
        }

        if (searchQuery.isBlank()) baseList
        else baseList.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                    it.manufacturer.contains(searchQuery, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Add Medicine to Reorder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Supplier: ${supplier.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search medicine name...") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(catalogList) { med ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val suggestedQty = 20
                                    val rate = if (med.purchaseRate > 0) med.purchaseRate else med.mrp * 0.70
                                    onAddMedicine(med, suggestedQty, rate)
                                },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(med.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    Text("${med.manufacturer} • Stock: ${med.stockQty}", style = MaterialTheme.typography.labelSmall)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(currencyFormat.format(med.purchaseRate), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text("Tap to Add", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0284C7))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun PurchaseOrderPreviewSheet(
    po: PurchaseOrder,
    onDismiss: () -> Unit,
    onSendWhatsApp: () -> Unit,
    onSendEmail: () -> Unit,
    onCopySlip: () -> Unit
) {
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Purchase Order Preview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Text(po.id, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                    }
                }
                Text("Wholesaler: ${po.supplierName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 350.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Date: ${dateFormat.format(Date(po.date))}", style = MaterialTheme.typography.bodySmall)
                        Text("Items: ${po.items.size} SKU(s) • ${po.items.sumOf { it.orderQty }} Units", style = MaterialTheme.typography.bodySmall)
                        Text("Grand Total: ${currencyFormat.format(po.grandTotalEstimated)}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Item Breakdown:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyColumn(modifier = Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(po.items) { item ->
                        Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.name} (${item.orderQty} units)", style = MaterialTheme.typography.bodySmall)
                            Text(currencyFormat.format(item.totalAmount), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onSendWhatsApp, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366))) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WhatsApp")
                }
                OutlinedButton(onClick = onSendEmail) {
                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Email")
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onCopySlip) { Text("Copy Text") }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}

// Helpers
private fun buildPurchaseOrderFromGroup(group: SupplierReorderGroup): PurchaseOrder {
    val poId = "PO-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date()) + "-" + (10..99).random()
    val poItems = group.items.map { item ->
        PurchaseOrderItem(
            medicineId = item.medicineId,
            name = item.name,
            manufacturer = item.manufacturer,
            composition = item.composition,
            currentStock = item.currentStock,
            orderQty = item.suggestedOrderQty,
            unitRate = item.lastPurchaseRate,
            gstRate = item.gstRate,
            mrp = item.mrp
        )
    }

    return PurchaseOrder(
        id = poId,
        supplierId = group.supplier.id,
        supplierName = group.supplier.name,
        supplierPhone = group.supplier.phone,
        supplierEmail = group.supplier.email,
        supplierGstin = group.supplier.gstin,
        contactPerson = group.supplier.contactPerson,
        contactPersonPhone = group.supplier.contactPersonPhone,
        date = System.currentTimeMillis(),
        items = poItems,
        totalEstimatedTaxable = group.totalEstimatedTaxable,
        totalEstimatedGst = group.totalEstimatedGst,
        grandTotalEstimated = group.grandTotalEstimated
    )
}

private fun dispatchWhatsAppPurchaseOrder(context: Context, po: PurchaseOrder, supplier: Supplier) {
    val rawPhone = supplier.contactPersonPhone.ifBlank { supplier.phone }.filter { it.isDigit() }
    val formattedMsg = SupplierReorderEngine.formatWhatsAppPurchaseOrderMessage(po)

    if (rawPhone.isNotBlank()) {
        try {
            val phoneFormatted = if (rawPhone.length == 10) "91$rawPhone" else rawPhone
            val uri = Uri.parse("whatsapp://send?phone=$phoneFormatted&text=${Uri.encode(formattedMsg)}")
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: Exception) {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, formattedMsg)
            }
            context.startActivity(Intent.createChooser(intent, "Share Purchase Order"))
        }
    } else {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, formattedMsg)
        }
        context.startActivity(Intent.createChooser(intent, "Share Purchase Order"))
    }
}

private fun dispatchEmailPurchaseOrder(context: Context, po: PurchaseOrder, supplier: Supplier) {
    val emailText = SupplierReorderEngine.formatEmailPurchaseOrderText(po)
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:")
        if (supplier.email.isNotBlank()) {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(supplier.email))
        }
        putExtra(Intent.EXTRA_SUBJECT, "URGENT PURCHASE ORDER: ${po.id} - Health Care Pharmacy")
        putExtra(Intent.EXTRA_TEXT, emailText)
    }
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "No email app found", Toast.LENGTH_SHORT).show()
    }
}

private fun shareCombinedReorderSummary(
    context: Context,
    groups: List<SupplierReorderGroup>,
    totalValue: Double
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val sb = StringBuilder()
    sb.append("📋 *HEALTH CARE PHARMACY - AUTOMATED REORDER SUMMARY*\n")
    sb.append("━━━━━━━━━━━━━━━━━━━━\n")
    sb.append("📊 *Total Wholesalers:* ${groups.size}\n")
    sb.append("📦 *Total SKU Replenishments:* ${groups.sumOf { it.items.size }}\n")
    sb.append("💰 *Est. Total Value:* ${currencyFormat.format(totalValue)}\n")
    sb.append("━━━━━━━━━━━━━━━━━━━━\n\n")

    groups.forEachIndexed { idx, g ->
        sb.append("${idx + 1}. *${g.supplier.name}* (${g.items.size} SKUs - ${currencyFormat.format(g.grandTotalEstimated)})\n")
        g.items.forEach { item ->
            sb.append("   • ${item.name}: ${item.suggestedOrderQty} units @ ${currencyFormat.format(item.lastPurchaseRate)}\n")
        }
        sb.append("\n")
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Pharmacy Reorder Plan")
        putExtra(Intent.EXTRA_TEXT, sb.toString())
    }
    context.startActivity(Intent.createChooser(intent, "Share Reorder Plan"))
}

private fun convertGroupToInwardPurchaseBill(
    context: Context,
    viewModel: MainViewModel,
    group: SupplierReorderGroup,
    onSuccess: () -> Unit
) {
    val billNo = "PUR-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val purchaseItems = group.items.map { item ->
        PurchaseItem(
            name = item.name,
            manufacturer = item.manufacturer,
            batch = "B-" + (1000..9999).random(),
            expiry = "12/2028",
            qty = item.suggestedOrderQty,
            purchaseRate = item.lastPurchaseRate,
            mrp = item.mrp,
            gstRate = item.gstRate
        )
    }

    val jsonStr = Json.encodeToString(ListSerializer(PurchaseItem.serializer()), purchaseItems)
    val invoice = PurchaseInvoice(
        purchaseBillNo = billNo,
        supplierId = group.supplier.id,
        supplierName = group.supplier.name,
        supplierGstin = group.supplier.gstin,
        supplierPhone = group.supplier.phone,
        date = System.currentTimeMillis(),
        totalAmount = group.grandTotalEstimated,
        totalGst = group.totalEstimatedGst,
        itemsJson = jsonStr,
        status = "Received"
    )

    // Save purchase invoice and update stock
    viewModel.saveDirectCompanyPurchaseInward(
        inward = DirectPurchaseInwardData(
            supplierId = group.supplier.id,
            supplierName = group.supplier.name,
            supplierGstin = group.supplier.gstin,
            supplierBillNo = billNo,
            medicineName = group.items.first().name,
            manufacturer = group.items.first().manufacturer,
            category = "Tablets",
            batchNumber = "B-" + (1000..9999).random(),
            expiryDate = "12/2028",
            purchaseQuantity = group.items.sumOf { it.suggestedOrderQty },
            freeQuantity = 0,
            purchaseRate = group.items.first().lastPurchaseRate,
            wholesaleRate = group.items.first().lastPurchaseRate * 1.15,
            mrp = group.items.first().mrp,
            gstRate = group.items.first().gstRate,
            paymentMode = "CREDIT"
        ),
        onSuccess = { _ ->
            Toast.makeText(context, "✅ Purchase Bill $billNo created for ${group.supplier.name}!", Toast.LENGTH_LONG).show()
            onSuccess()
        },
        onError = { err: String ->
            Toast.makeText(context, "Error creating purchase bill: $err", Toast.LENGTH_LONG).show()
        }
    )
}
