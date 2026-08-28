package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import com.example.data.reorder.ProcuredMedicineSummary
import com.example.data.reorder.PurchaseOrder
import com.example.data.reorder.PurchaseOrderItem
import com.example.data.reorder.SupplierReorderEngine
import com.example.ui.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierPurchaseHistoryDialog(
    supplier: Supplier,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onOpenReorderWizard: (Supplier) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val purchaseInvoices by viewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val allMedicines by viewModel.medicines.collectAsStateWithLifecycle()
    val lowStockThreshold by viewModel.lowStockThreshold.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Inward Bills, 1: Procured Catalog, 2: Low-Stock Reorders
    var searchQuery by remember { mutableStateOf("") }
    var expandedBillId by remember { mutableIntStateOf(-1) }

    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }
    val json = remember { Json { ignoreUnknownKeys = true } }

    // Filter matching purchase invoices for this supplier
    val supplierInvoices = remember(purchaseInvoices, supplier) {
        purchaseInvoices.filter { inv ->
            (supplier.id > 0 && inv.supplierId == supplier.id) ||
                    inv.supplierName.equals(supplier.name, ignoreCase = true) ||
                    inv.supplierName.contains(supplier.name, ignoreCase = true) ||
                    supplier.name.contains(inv.supplierName, ignoreCase = true)
        }.sortedByDescending { it.date }
    }

    // Extract all procured medicines
    val procuredMedicines = remember(supplierInvoices, allMedicines, supplier) {
        SupplierReorderEngine.extractProcuredMedicines(supplierInvoices, supplier.id, supplier.name, allMedicines)
    }

    // Identify which medicines from this supplier are currently low on stock
    val lowStockFromThisSupplier = remember(procuredMedicines, allMedicines, lowStockThreshold) {
        val lowStockMedNames = allMedicines.filter { it.stockQty <= lowStockThreshold }.map { it.name.lowercase().trim() }.toSet()
        procuredMedicines.filter { it.name.lowercase().trim() in lowStockMedNames || it.currentStockQty <= lowStockThreshold }
    }

    val totalPurchasedAmount = remember(supplierInvoices) { supplierInvoices.sumOf { it.totalAmount } }
    val totalGstClaimed = remember(supplierInvoices) { supplierInvoices.sumOf { it.totalGst } }
    val totalItemsProcuredCount = remember(procuredMedicines) { procuredMedicines.sumOf { it.totalUnitsPurchased } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top App Bar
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
                                Text(
                                    text = supplier.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Purchase History & Procurement",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (supplier.gstin.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = supplier.gstin,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row {
                            IconButton(onClick = {
                                shareSupplierStatement(context, supplier, supplierInvoices, procuredMedicines, totalPurchasedAmount)
                            }) {
                                Icon(Icons.Default.Share, contentDescription = "Share Statement")
                            }
                        }
                    }
                }

                // Summary KPI Ribbon
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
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
                            Text("Lifetime Purchases", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                currencyFormat.format(totalPurchasedAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("${supplierInvoices.size} Invoices • $totalItemsProcuredCount Units", style = MaterialTheme.typography.labelSmall)
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("Current Due Balance", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                currencyFormat.format(supplier.outstanding),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (supplier.outstanding > 0) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                            )
                            Text("Credit Limit: ${currencyFormat.format(supplier.creditLimit)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Quick Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Call Rep Button
                    val repPhone = supplier.contactPersonPhone.ifBlank { supplier.phone }
                    Button(
                        onClick = {
                            if (repPhone.isNotBlank()) {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$repPhone")))
                            } else {
                                Toast.makeText(context, "No phone number available", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (supplier.contactPerson.isNotBlank()) supplier.contactPerson.split(" ").first() else "Call Rep",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1
                        )
                    }

                    // WhatsApp Button
                    Button(
                        onClick = {
                            val targetPhone = repPhone.filter { it.isDigit() }
                            if (targetPhone.isNotBlank()) {
                                try {
                                    val formattedPhone = if (targetPhone.length == 10) "91$targetPhone" else targetPhone
                                    val uri = Uri.parse("whatsapp://send?phone=$formattedPhone&text=Hello%20${Uri.encode(supplier.name)}%2C%20regarding%20orders%20and%20supplies%20for%20Health%20Care%20Pharmacy.")
                                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                } catch (e: Exception) {
                                    Toast.makeText(context, "WhatsApp not installed: +$targetPhone", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                Toast.makeText(context, "No contact number configured", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("WhatsApp", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    // Smart Reorder Wizard Button
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenReorderWizard(supplier)
                        },
                        modifier = Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("⚡ Reorder PO", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }

                // Search Bar for Invoices / Medicines
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    placeholder = { Text("Search inward bill, medicine, batch...") },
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

                // Sub-tabs
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("📥 Inward Bills (${supplierInvoices.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("💊 Catalog (${procuredMedicines.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("⚡ Low Stock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                if (lowStockFromThisSupplier.isNotEmpty()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.error
                                    ) {
                                        Text(
                                            "${lowStockFromThisSupplier.size}",
                                            color = Color.White,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                        }
                    )
                }

                // Tab Content
                when (selectedTab) {
                    0 -> {
                        // Inward Purchase Invoices List
                        val filteredInvoices = remember(supplierInvoices, searchQuery) {
                            if (searchQuery.isBlank()) supplierInvoices
                            else supplierInvoices.filter { inv ->
                                inv.purchaseBillNo.contains(searchQuery, ignoreCase = true) ||
                                        inv.itemsJson.contains(searchQuery, ignoreCase = true)
                            }
                        }

                        if (filteredInvoices.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(54.dp), tint = MaterialTheme.colorScheme.outline)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text("No Purchase Bills Found", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("Record a new purchase bill from this wholesaler.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                items(filteredInvoices, key = { it.id }) { invoice ->
                                    val isExpanded = expandedBillId == invoice.id
                                    val itemsList: List<PurchaseItem> = remember(invoice.itemsJson) {
                                        try {
                                            if (invoice.itemsJson.isNotBlank()) json.decodeFromString(ListSerializer(PurchaseItem.serializer()), invoice.itemsJson)
                                            else emptyList()
                                        } catch (e: Exception) {
                                            emptyList()
                                        }
                                    }

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { expandedBillId = if (isExpanded) -1 else invoice.id },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                        border = if (isExpanded) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                        Text(
                                                            text = invoice.purchaseBillNo,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                        Surface(
                                                            shape = RoundedCornerShape(4.dp),
                                                            color = Color(0xFF2E7D32).copy(alpha = 0.15f)
                                                        ) {
                                                            Text(
                                                                text = invoice.status,
                                                                color = Color(0xFF2E7D32),
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = dateFormat.format(Date(invoice.date)),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = currencyFormat.format(invoice.totalAmount),
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Text(
                                                        text = "${itemsList.size} items • GST: ${currencyFormat.format(invoice.totalGst)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            // Expanded items breakdown
                                            AnimatedVisibility(visible = isExpanded) {
                                                Column(modifier = Modifier.padding(top = 10.dp)) {
                                                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                                                    Text(
                                                        "Procured Items in this Bill:",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    itemsList.forEach { item ->
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .padding(vertical = 4.dp),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Column(modifier = Modifier.weight(1f)) {
                                                                Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                                                                Text(
                                                                    "Batch: ${item.batch.ifBlank { "N/A" }} | Exp: ${item.expiry.ifBlank { "N/A" }} | Mfg: ${item.manufacturer}",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            Column(horizontalAlignment = Alignment.End) {
                                                                Text("${item.qty} units @ ${currencyFormat.format(item.purchaseRate)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                                Text("Total: ${currencyFormat.format(item.qty * item.purchaseRate)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

                    1 -> {
                        // Procured Medicines Catalog
                        val filteredCatalog = remember(procuredMedicines, searchQuery) {
                            if (searchQuery.isBlank()) procuredMedicines
                            else procuredMedicines.filter {
                                it.name.contains(searchQuery, ignoreCase = true) ||
                                        it.manufacturer.contains(searchQuery, ignoreCase = true) ||
                                        it.composition.contains(searchQuery, ignoreCase = true)
                            }
                        }

                        if (filteredCatalog.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("No medicine catalog records found.", style = MaterialTheme.typography.bodyMedium)
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                items(filteredCatalog) { med ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(med.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "Mfg: ${med.manufacturer.ifBlank { "N/A" }} • Last Batch: ${med.lastBatch}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                    ) {
                                                        Text(
                                                            "Last Rate: ${currencyFormat.format(med.lastPurchaseRate)}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            fontWeight = FontWeight.Bold,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(4.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant
                                                    ) {
                                                        Text(
                                                            "Total Procured: ${med.totalUnitsPurchased} Units",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    "Stock: ${med.currentStockQty}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (med.currentStockQty <= lowStockThreshold) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Button(
                                                    onClick = {
                                                        onDismiss()
                                                        onOpenReorderWizard(supplier)
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                                                ) {
                                                    Text("Reorder", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Low Stock Reorder Items for this supplier
                        if (lowStockFromThisSupplier.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color(0xFF2E7D32))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("Stock Healthy!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("No items supplied by ${supplier.name} are currently low on stock.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 12.dp)
                            ) {
                                item {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column {
                                                Text(
                                                    "⚠️ ${lowStockFromThisSupplier.size} Products Need Replenishment",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                                Text("Items supplied in past bills now below $lowStockThreshold units.", style = MaterialTheme.typography.bodySmall)
                                            }
                                            Button(
                                                onClick = {
                                                    onDismiss()
                                                    onOpenReorderWizard(supplier)
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                            ) {
                                                Text("Order All", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }

                                items(lowStockFromThisSupplier) { med ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(med.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text("Mfg: ${med.manufacturer} • Last Rate: ${currencyFormat.format(med.lastPurchaseRate)}", style = MaterialTheme.typography.bodySmall)
                                                Text("Current Stock: ${med.currentStockQty} units", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                            }

                                            Button(
                                                onClick = {
                                                    onDismiss()
                                                    onOpenReorderWizard(supplier)
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                                            ) {
                                                Text("Reorder PO", fontSize = 11.sp, fontWeight = FontWeight.Bold)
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

private fun shareSupplierStatement(
    context: Context,
    supplier: Supplier,
    invoices: List<PurchaseInvoice>,
    medicines: List<ProcuredMedicineSummary>,
    totalPurchased: Double
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

    val sb = StringBuilder()
    sb.append("📋 *WHOLESALER PROCUREMENT STATEMENT - HEALTH CARE*\n")
    sb.append("━━━━━━━━━━━━━━━━━━━━\n")
    sb.append("🏢 *Supplier:* ${supplier.name}\n")
    if (supplier.companyName.isNotBlank()) sb.append("📌 *Trade Name:* ${supplier.companyName}\n")
    sb.append("📞 *Phone:* ${supplier.phone}\n")
    if (supplier.gstin.isNotBlank()) sb.append("🧾 *GSTIN:* ${supplier.gstin}\n")
    if (supplier.drugLicenseNo.isNotBlank()) sb.append("🏥 *DL No:* ${supplier.drugLicenseNo}\n")
    sb.append("━━━━━━━━━━━━━━━━━━━━\n\n")

    sb.append("📊 *FINANCIAL SUMMARY:*\n")
    sb.append("• Lifetime Purchases: ${currencyFormat.format(totalPurchased)}\n")
    sb.append("• Total Inward Invoices: ${invoices.size}\n")
    sb.append("• Current Outstanding Due: ${currencyFormat.format(supplier.outstanding)}\n")
    sb.append("• Credit Limit: ${currencyFormat.format(supplier.creditLimit)} (${supplier.creditDays} Days)\n\n")

    sb.append("📥 *RECENT INWARD INVOICES:*\n")
    invoices.take(10).forEachIndexed { idx, inv ->
        sb.append("${idx + 1}. *${inv.purchaseBillNo}* (${dateFormat.format(Date(inv.date))}) - ${currencyFormat.format(inv.totalAmount)} [Status: ${inv.status}]\n")
    }

    sb.append("\n💊 *TOP SUPPLIED MEDICINES:*\n")
    medicines.take(8).forEachIndexed { idx, med ->
        sb.append("${idx + 1}. *${med.name}* (${med.manufacturer}) - Total ${med.totalUnitsPurchased} Units @ ${currencyFormat.format(med.lastPurchaseRate)}\n")
    }

    sb.append("\n⚡ Generated by Health Care Pharmacy System.")

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Procurement Statement - ${supplier.name}")
        putExtra(Intent.EXTRA_TEXT, sb.toString())
    }
    context.startActivity(Intent.createChooser(intent, "Share Wholesaler Statement"))
}
