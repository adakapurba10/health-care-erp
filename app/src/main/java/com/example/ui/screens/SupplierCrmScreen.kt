package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.Supplier
import com.example.ui.MainViewModel
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class SupplierCrmFilter(val label: String) {
    ALL("All Suppliers"),
    OVERDUE("Overdue / Reminders Due ⚠️"),
    NEAR_LIMIT("Near Limit (>80%) 🚨"),
    OVER_LIMIT("Over Limit ⛔"),
    HIGH_OUTSTANDING("High Dues (>₹50k)"),
    ACTIVE("Active Stockists")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierCrmScreen(
    viewModel: MainViewModel,
    onNavigateBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val totalSupplierPayable by viewModel.totalSupplierPayable.collectAsStateWithLifecycle()
    val totalSupplierCreditLimit by viewModel.totalSupplierCreditLimit.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(SupplierCrmFilter.ALL) }

    // Dialog & Sheet States
    var showAddSupplierDialog by remember { mutableStateOf(false) }
    var selectedSupplierForDetails by remember { mutableStateOf<Supplier?>(null) }
    var selectedSupplierForEdit by remember { mutableStateOf<Supplier?>(null) }
    var selectedSupplierForPayment by remember { mutableStateOf<Supplier?>(null) }
    var selectedSupplierForReminder by remember { mutableStateOf<Supplier?>(null) }
    var showAutomatedReorderHub by remember { mutableStateOf(false) }
    var selectedSupplierForReorder by remember { mutableStateOf<Supplier?>(null) }
    var selectedSupplierForPurchaseHistory by remember { mutableStateOf<Supplier?>(null) }

    // Calculations
    val payableAmount = totalSupplierPayable ?: 0.0
    val totalLimit = (totalSupplierCreditLimit ?: 0.0).coerceAtLeast(1.0)
    val overallUtilization = ((payableAmount / totalLimit) * 100).coerceIn(0.0, 100.0)

    val nearLimitCount = suppliers.count { sup ->
        val limit = if (sup.creditLimit > 0) sup.creditLimit else 150000.0
        (sup.outstanding / limit) >= 0.8 && sup.outstanding > 0
    }

    val overdueCount = suppliers.count { sup ->
        // Overdue if outstanding is high and either >80% limit or reminderCount > 0
        sup.outstanding > 20000.0 || (sup.creditLimit > 0 && sup.outstanding >= sup.creditLimit)
    }

    val filteredSuppliers = remember(suppliers, searchQuery, selectedFilter) {
        suppliers.filter { sup ->
            val matchesSearch = searchQuery.isBlank() ||
                    sup.name.contains(searchQuery, ignoreCase = true) ||
                    sup.companyName.contains(searchQuery, ignoreCase = true) ||
                    sup.contactPerson.contains(searchQuery, ignoreCase = true) ||
                    sup.phone.contains(searchQuery, ignoreCase = true) ||
                    sup.gstin.contains(searchQuery, ignoreCase = true)

            if (!matchesSearch) return@filter false

            val limit = if (sup.creditLimit > 0) sup.creditLimit else 150000.0
            val util = if (limit > 0) (sup.outstanding / limit) else 0.0

            when (selectedFilter) {
                SupplierCrmFilter.ALL -> true
                SupplierCrmFilter.OVERDUE -> sup.outstanding > 25000.0 || util >= 0.85
                SupplierCrmFilter.NEAR_LIMIT -> util in 0.80..1.0
                SupplierCrmFilter.OVER_LIMIT -> util > 1.0
                SupplierCrmFilter.HIGH_OUTSTANDING -> sup.outstanding >= 50000.0
                SupplierCrmFilter.ACTIVE -> sup.status.equals("Active", ignoreCase = true)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Supplier CRM & Credit Limits",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Relationship & Payment Reminders",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = {
                        selectedSupplierForReorder = null
                        showAutomatedReorderHub = true
                    }) {
                        Icon(Icons.Default.ShoppingBag, contentDescription = "Automated Reorder Hub", tint = Color(0xFF0284C7))
                    }
                    IconButton(onClick = {
                        shareSupplierAuditSummary(context, suppliers, payableAmount, totalLimit)
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share CRM Summary")
                    }
                    IconButton(onClick = { showAddSupplierDialog = true }) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add Supplier")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSupplierDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("New Supplier") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                // Top Executive CRM KPI Card
                SupplierCrmMetricsCard(
                    totalPayable = payableAmount,
                    totalCreditLimit = totalLimit,
                    utilizationPercent = overallUtilization,
                    suppliersCount = suppliers.size,
                    nearLimitCount = nearLimitCount,
                    overdueCount = overdueCount
                )
            }

            item {
                // Automated Reorder Hub Hero Launcher Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            selectedSupplierForReorder = null
                            showAutomatedReorderHub = true
                        },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF0284C7).copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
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
                                    imageVector = Icons.Default.ShoppingBag,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "⚡ Automated Wholesaler Reorder Hub",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0369A1)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFF0284C7)
                                    ) {
                                        Text(
                                            text = "SMART PO",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Auto-link low-stock medicines to past purchase bills & send WhatsApp PO",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF0369A1).copy(alpha = 0.85f)
                                )
                            }
                        }
                        Button(
                            onClick = {
                                selectedSupplierForReorder = null
                                showAutomatedReorderHub = true
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Open Hub", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search supplier, rep, phone, GSTIN...") },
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
            }

            item {
                // Filter Chips Row
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(SupplierCrmFilter.values()) { filter ->
                        FilterChip(
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter },
                            label = { Text(filter.label) },
                            leadingIcon = if (selectedFilter == filter) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Distributors & Stockists (${filteredSuppliers.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Live Ledger Sync",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (filteredSuppliers.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                Icons.Default.Business,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.outline
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "No suppliers match your criteria",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Try resetting search query or add a new supplier",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(onClick = {
                                searchQuery = ""
                                selectedFilter = SupplierCrmFilter.ALL
                            }) {
                                Text("Reset Filters")
                            }
                        }
                    }
                }
            } else {
                items(filteredSuppliers, key = { it.id }) { supplier ->
                    SupplierCrmCard(
                        supplier = supplier,
                        onViewDetails = { selectedSupplierForDetails = supplier },
                        onEdit = { selectedSupplierForEdit = supplier },
                        onPay = { selectedSupplierForPayment = supplier },
                        onSendReminder = { selectedSupplierForReminder = supplier },
                        onViewPurchaseHistory = { selectedSupplierForPurchaseHistory = supplier },
                        onReorder = {
                            selectedSupplierForReorder = supplier
                            showAutomatedReorderHub = true
                        },
                        onCall = {
                            val phoneToCall = supplier.contactPersonPhone.ifBlank { supplier.phone }
                            if (phoneToCall.isNotBlank()) {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phoneToCall"))
                                context.startActivity(intent)
                            } else {
                                Toast.makeText(context, "No phone number available", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                }
            }
        }
    }

    // ==========================================
    // DIALOGS & BOTTOM SHEETS
    // ==========================================

    // 1. Add Supplier Dialog
    if (showAddSupplierDialog) {
        AddEditSupplierDialog(
            supplier = null,
            onDismiss = { showAddSupplierDialog = false },
            onSave = { newSupplier ->
                viewModel.addSupplier(
                    supplier = newSupplier,
                    onSuccess = {
                        Toast.makeText(context, "Supplier '${newSupplier.name}' added successfully", Toast.LENGTH_SHORT).show()
                        showAddSupplierDialog = false
                    },
                    onError = { err ->
                        Toast.makeText(context, "Error: $err", Toast.LENGTH_LONG).show()
                    }
                )
            }
        )
    }

    // 2. Edit Supplier Dialog
    selectedSupplierForEdit?.let { supplierToEdit ->
        AddEditSupplierDialog(
            supplier = supplierToEdit,
            onDismiss = { selectedSupplierForEdit = null },
            onSave = { updated ->
                viewModel.updateSupplier(
                    supplier = updated,
                    onSuccess = {
                        Toast.makeText(context, "Supplier updated", Toast.LENGTH_SHORT).show()
                        selectedSupplierForEdit = null
                    },
                    onError = { err ->
                        Toast.makeText(context, "Error: $err", Toast.LENGTH_LONG).show()
                    }
                )
            },
            onDelete = {
                viewModel.deleteSupplier(
                    supplierId = supplierToEdit.id,
                    onSuccess = {
                        Toast.makeText(context, "Supplier deleted", Toast.LENGTH_SHORT).show()
                        selectedSupplierForEdit = null
                    }
                )
            }
        )
    }

    // 3. Supplier 360° Profile Details Dialog
    selectedSupplierForDetails?.let { supplier ->
        Supplier360DetailsDialog(
            supplier = supplier,
            onDismiss = { selectedSupplierForDetails = null },
            onEdit = {
                val s = supplier
                selectedSupplierForDetails = null
                selectedSupplierForEdit = s
            },
            onPay = {
                val s = supplier
                selectedSupplierForDetails = null
                selectedSupplierForPayment = s
            },
            onSendReminder = {
                val s = supplier
                selectedSupplierForDetails = null
                selectedSupplierForReminder = s
            },
            onViewPurchaseHistory = {
                val s = supplier
                selectedSupplierForDetails = null
                selectedSupplierForPurchaseHistory = s
            },
            onReorder = {
                val s = supplier
                selectedSupplierForDetails = null
                selectedSupplierForReorder = s
                showAutomatedReorderHub = true
            }
        )
    }

    // 4. Automated Reorder Hub Dialog
    if (showAutomatedReorderHub) {
        AutomatedReorderHubDialog(
            viewModel = viewModel,
            preSelectedSupplier = selectedSupplierForReorder,
            onDismiss = {
                showAutomatedReorderHub = false
                selectedSupplierForReorder = null
            }
        )
    }

    // 5. Linked Purchase History & Procurement Catalog Dialog
    selectedSupplierForPurchaseHistory?.let { supplier ->
        SupplierPurchaseHistoryDialog(
            supplier = supplier,
            viewModel = viewModel,
            onDismiss = { selectedSupplierForPurchaseHistory = null },
            onOpenReorderWizard = { s ->
                selectedSupplierForPurchaseHistory = null
                selectedSupplierForReorder = s
                showAutomatedReorderHub = true
            }
        )
    }

    // 4. Payment Settlement Dialog
    selectedSupplierForPayment?.let { supplier ->
        SupplierPaymentSettlementDialog(
            supplier = supplier,
            onDismiss = { selectedSupplierForPayment = null },
            onConfirmPayment = { amount, mode, refNo, notes ->
                viewModel.settleSupplierPaymentDetailed(
                    supplierId = supplier.id,
                    supplierName = supplier.name,
                    amount = amount,
                    paymentMode = mode,
                    referenceNumber = refNo,
                    notes = notes,
                    onSuccess = {
                        Toast.makeText(context, "₹$amount settled for ${supplier.name}", Toast.LENGTH_SHORT).show()
                        selectedSupplierForPayment = null
                    },
                    onError = { err ->
                        Toast.makeText(context, "Payment error: $err", Toast.LENGTH_LONG).show()
                    }
                )
            }
        )
    }

    // 5. Automated Payment Reminder & Statement Generator Dialog
    selectedSupplierForReminder?.let { supplier ->
        SupplierReminderGeneratorDialog(
            supplier = supplier,
            onDismiss = { selectedSupplierForReminder = null },
            onMarkReminderSent = {
                viewModel.markSupplierReminderSent(supplier.id)
                Toast.makeText(context, "Reminder marked as sent", Toast.LENGTH_SHORT).show()
                selectedSupplierForReminder = null
            }
        )
    }
}

// ==========================================
// SUBCOMPONENTS
// ==========================================

@Composable
fun SupplierCrmMetricsCard(
    totalPayable: Double,
    totalCreditLimit: Double,
    utilizationPercent: Double,
    suppliersCount: Int,
    nearLimitCount: Int,
    overdueCount: Int
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val gaugeColor = when {
        utilizationPercent > 90.0 -> MaterialTheme.colorScheme.error
        utilizationPercent > 70.0 -> Color(0xFFE65100) // Amber Orange
        else -> Color(0xFF2E7D32) // Forest Green
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "TOTAL SUPPLIER PAYABLE",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = currencyFormat.format(totalPayable),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (totalPayable > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = gaugeColor.copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(gaugeColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${String.format(Locale.US, "%.1f", utilizationPercent)}% Used",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = gaugeColor
                        )
                    }
                }
            }

            // Credit Limit Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Negotiated Credit Line",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Max Limit: ${currencyFormat.format(totalCreditLimit)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { (utilizationPercent / 100.0).toFloat() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = gaugeColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Quick Stats Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatItem(label = "Distributors", value = "$suppliersCount", icon = Icons.Default.Business)
                StatItem(
                    label = "Near Limit",
                    value = "$nearLimitCount",
                    icon = Icons.Default.Warning,
                    color = if (nearLimitCount > 0) Color(0xFFE65100) else MaterialTheme.colorScheme.onSurface
                )
                StatItem(
                    label = "Reminders Due",
                    value = "$overdueCount",
                    icon = Icons.Default.NotificationsActive,
                    color = if (overdueCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
fun StatItem(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = color)
        Spacer(modifier = Modifier.width(4.dp))
        Column {
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SupplierCrmCard(
    supplier: Supplier,
    onViewDetails: () -> Unit,
    onEdit: () -> Unit,
    onPay: () -> Unit,
    onSendReminder: () -> Unit,
    onViewPurchaseHistory: () -> Unit,
    onReorder: () -> Unit,
    onCall: () -> Unit
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val limit = if (supplier.creditLimit > 0) supplier.creditLimit else 150000.0
    val utilRatio = (supplier.outstanding / limit).coerceIn(0.0, 2.0)
    val utilPercent = (utilRatio * 100).toInt()

    val statusColor = when {
        supplier.outstanding <= 0.0 -> Color(0xFF2E7D32)
        utilRatio >= 1.0 -> MaterialTheme.colorScheme.error
        utilRatio >= 0.8 -> Color(0xFFE65100)
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onViewDetails() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: Supplier Name & Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = supplier.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (supplier.companyName.isNotBlank() && supplier.companyName != supplier.name) {
                        Text(
                            text = supplier.companyName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = when {
                            supplier.outstanding <= 0.0 -> "Clear"
                            utilRatio >= 1.0 -> "Exceeded"
                            utilRatio >= 0.8 -> "Near Limit"
                            else -> "${supplier.creditDays}d Credit"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Key Account / Contact Person Row
            if (supplier.contactPerson.isNotBlank() || supplier.phone.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.Person,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = supplier.contactPerson.ifBlank { "Distributor Support" },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    if (supplier.phone.isNotBlank()) {
                        Text(
                            text = " • ${supplier.phone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Credit & Outstanding Section
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Outstanding Due", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = currencyFormat.format(supplier.outstanding),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (supplier.outstanding > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text("Credit Agreement", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "Limit: ${currencyFormat.format(limit)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Progress bar
                    LinearProgressIndicator(
                        progress = { (utilPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = statusColor,
                        trackColor = MaterialTheme.colorScheme.surface
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Utilization: $utilPercent%",
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                        if (supplier.cashDiscountPercent > 0.0) {
                            Text(
                                text = "🏷️ ${supplier.cashDiscountPercent}% Cash Disc",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF2E7D32),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Call Button
                FilledTonalIconButton(
                    onClick = onCall,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Call Rep", modifier = Modifier.size(16.dp))
                }

                // Inward Bills & Purchase History
                OutlinedButton(
                    onClick = onViewPurchaseHistory,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("History", fontSize = 11.sp)
                }

                // Automated Reorder PO Button
                Button(
                    onClick = onReorder,
                    modifier = Modifier.weight(1.1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                ) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("⚡ Reorder", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }

                // Pay / Settle Button
                Button(
                    onClick = onPay,
                    modifier = Modifier.weight(0.9f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Settle", fontSize = 11.sp)
                }

                // Edit Button
                IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Supplier", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

// ==========================================
// DIALOG IMPLEMENTATIONS
// ==========================================

@Composable
fun AddEditSupplierDialog(
    supplier: Supplier?,
    onDismiss: () -> Unit,
    onSave: (Supplier) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val isEdit = supplier != null

    var name by remember { mutableStateOf(supplier?.name ?: "") }
    var companyName by remember { mutableStateOf(supplier?.companyName ?: "") }
    var phone by remember { mutableStateOf(supplier?.phone ?: "") }
    var email by remember { mutableStateOf(supplier?.email ?: "") }
    var contactPerson by remember { mutableStateOf(supplier?.contactPerson ?: "") }
    var contactPersonPhone by remember { mutableStateOf(supplier?.contactPersonPhone ?: "") }
    var gstin by remember { mutableStateOf(supplier?.gstin ?: "") }
    var drugLicenseNo by remember { mutableStateOf(supplier?.drugLicenseNo ?: "") }
    var address by remember { mutableStateOf(supplier?.address ?: "") }
    var creditLimitStr by remember { mutableStateOf((supplier?.creditLimit ?: 150000.0).toString()) }
    var creditDaysStr by remember { mutableStateOf((supplier?.creditDays ?: 30).toString()) }
    var cashDiscountStr by remember { mutableStateOf((supplier?.cashDiscountPercent ?: 0.0).toString()) }
    var paymentTerms by remember { mutableStateOf(supplier?.paymentTerms ?: "Net 30 Days") }
    var bankName by remember { mutableStateOf(supplier?.bankName ?: "") }
    var bankAccountNo by remember { mutableStateOf(supplier?.bankAccountNo ?: "") }
    var bankIfsc by remember { mutableStateOf(supplier?.bankIfsc ?: "") }
    var upiId by remember { mutableStateOf(supplier?.upiId ?: "") }
    var preferredPaymentMethod by remember { mutableStateOf(supplier?.preferredPaymentMethod ?: "NEFT/RTGS") }
    var openingOutstandingStr by remember { mutableStateOf((supplier?.outstanding ?: 0.0).toString()) }
    var notes by remember { mutableStateOf(supplier?.notes ?: "") }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Basic & Contact, 1: Credit & Terms, 2: Bank & UPI

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isEdit) "Edit Supplier CRM" else "Add Supplier / Stockist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (isEdit && onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Contact") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Credit") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Bank") }
                    )
                }

                when (selectedTab) {
                    0 -> {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Supplier / Agency Name *") },
                            placeholder = { Text("e.g. LUPIN DISTRIBUTORS") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = companyName,
                            onValueChange = { companyName = it },
                            label = { Text("Official Company Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = phone,
                                onValueChange = { phone = it },
                                label = { Text("Primary Phone *") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = email,
                                onValueChange = { email = it },
                                label = { Text("Email") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = contactPerson,
                            onValueChange = { contactPerson = it },
                            label = { Text("Key Rep / Contact Person") },
                            placeholder = { Text("e.g. Subhashish Roy (Area Mgr)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = contactPersonPhone,
                            onValueChange = { contactPersonPhone = it },
                            label = { Text("Rep Direct Mobile No") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = gstin,
                                onValueChange = { gstin = it.uppercase() },
                                label = { Text("GSTIN") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = drugLicenseNo,
                                onValueChange = { drugLicenseNo = it.uppercase() },
                                label = { Text("Drug License (D.L.)") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Registered Warehouse Address") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                    1 -> {
                        OutlinedTextField(
                            value = creditLimitStr,
                            onValueChange = { creditLimitStr = it },
                            label = { Text("Negotiated Credit Limit (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            leadingIcon = { Text("₹", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = creditDaysStr,
                                onValueChange = { creditDaysStr = it },
                                label = { Text("Credit Days") },
                                placeholder = { Text("30") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = cashDiscountStr,
                                onValueChange = { cashDiscountStr = it },
                                label = { Text("Cash Disc %") },
                                placeholder = { Text("2.0") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = paymentTerms,
                            onValueChange = { paymentTerms = it },
                            label = { Text("Payment Terms Note") },
                            placeholder = { Text("e.g. Net 30 Days (2% early discount in 7d)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = openingOutstandingStr,
                            onValueChange = { openingOutstandingStr = it },
                            label = { Text("Current Outstanding Balance (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            leadingIcon = { Text("₹", fontWeight = FontWeight.Bold) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Distributor Operational Notes") },
                            placeholder = { Text("Delivery days, short-expiry return policies...") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                    2 -> {
                        OutlinedTextField(
                            value = bankName,
                            onValueChange = { bankName = it },
                            label = { Text("Bank Name & Branch") },
                            placeholder = { Text("e.g. HDFC Bank, Salt Lake Branch") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bankAccountNo,
                            onValueChange = { bankAccountNo = it },
                            label = { Text("Account Number") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = bankIfsc,
                            onValueChange = { bankIfsc = it.uppercase() },
                            label = { Text("IFSC Code") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = upiId,
                            onValueChange = { upiId = it.lowercase() },
                            label = { Text("UPI ID (VPA)") },
                            placeholder = { Text("e.g. lupinwb@hdfcbank") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = preferredPaymentMethod,
                            onValueChange = { preferredPaymentMethod = it },
                            label = { Text("Preferred Mode (NEFT/RTGS, UPI, Cheque)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    val finalSupplier = Supplier(
                        id = supplier?.id ?: 0,
                        name = name.trim(),
                        companyName = companyName.trim(),
                        phone = phone.trim(),
                        email = email.trim(),
                        contactPerson = contactPerson.trim(),
                        contactPersonPhone = contactPersonPhone.trim(),
                        gstin = gstin.trim(),
                        drugLicenseNo = drugLicenseNo.trim(),
                        address = address.trim(),
                        bankName = bankName.trim(),
                        bankAccountNo = bankAccountNo.trim(),
                        bankIfsc = bankIfsc.trim(),
                        upiId = upiId.trim(),
                        preferredPaymentMethod = preferredPaymentMethod.trim(),
                        creditLimit = creditLimitStr.toDoubleOrNull() ?: 150000.0,
                        creditDays = creditDaysStr.toIntOrNull() ?: 30,
                        cashDiscountPercent = cashDiscountStr.toDoubleOrNull() ?: 0.0,
                        paymentTerms = paymentTerms.trim(),
                        outstanding = openingOutstandingStr.toDoubleOrNull() ?: (supplier?.outstanding ?: 0.0),
                        rating = supplier?.rating ?: 5.0,
                        notes = notes.trim(),
                        status = supplier?.status ?: "Active",
                        lastPaymentDate = supplier?.lastPaymentDate ?: 0L,
                        lastPaymentAmount = supplier?.lastPaymentAmount ?: 0.0,
                        lastReminderSentDate = supplier?.lastReminderSentDate ?: 0L,
                        reminderCount = supplier?.reminderCount ?: 0
                    )
                    onSave(finalSupplier)
                }
            ) {
                Text(if (isEdit) "Save Changes" else "Create Supplier")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun Supplier360DetailsDialog(
    supplier: Supplier,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onPay: () -> Unit,
    onSendReminder: () -> Unit,
    onViewPurchaseHistory: () -> Unit = {},
    onReorder: () -> Unit = {}
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(supplier.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (supplier.companyName.isNotBlank()) {
                    Text(supplier.companyName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Financial Snapshot Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Current Due:", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                currencyFormat.format(supplier.outstanding),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (supplier.outstanding > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Credit Limit:", style = MaterialTheme.typography.bodyMedium)
                            Text(currencyFormat.format(supplier.creditLimit), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Credit Period:", style = MaterialTheme.typography.bodyMedium)
                            Text("${supplier.creditDays} Days (${supplier.paymentTerms})", style = MaterialTheme.typography.bodyMedium)
                        }
                        if (supplier.cashDiscountPercent > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Cash Discount:", style = MaterialTheme.typography.bodyMedium)
                                Text("${supplier.cashDiscountPercent}% for early payment", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF2E7D32), fontWeight = FontWeight.Bold)
                            }
                        }
                        if (supplier.lastPaymentDate > 0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Last Payment:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${currencyFormat.format(supplier.lastPaymentAmount)} on ${dateFormat.format(Date(supplier.lastPaymentDate))}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Contact & Rep Details
                DetailSection(title = "Key Representative & Contacts") {
                    DetailRow(label = "Contact Person", value = supplier.contactPerson.ifBlank { "Not specified" })
                    DetailRow(label = "Rep Mobile", value = supplier.contactPersonPhone.ifBlank { supplier.phone })
                    DetailRow(label = "Office Phone", value = supplier.phone)
                    DetailRow(label = "Email", value = supplier.email.ifBlank { "Not registered" })
                    DetailRow(label = "GSTIN", value = supplier.gstin.ifBlank { "Unregistered" })
                    DetailRow(label = "Drug License No", value = supplier.drugLicenseNo.ifBlank { "N/A" })
                    DetailRow(label = "Warehouse Address", value = supplier.address.ifBlank { "N/A" })
                }

                // Bank & Settlement Details
                DetailSection(title = "Bank Account & Settlement Details") {
                    DetailRow(label = "Bank Name", value = supplier.bankName.ifBlank { "Not provided" })
                    DetailRow(label = "Account Number", value = supplier.bankAccountNo.ifBlank { "Not provided" })
                    DetailRow(label = "IFSC Code", value = supplier.bankIfsc.ifBlank { "Not provided" })
                    DetailRow(label = "UPI VPA", value = supplier.upiId.ifBlank { "Not provided" })
                    DetailRow(label = "Preferred Mode", value = supplier.preferredPaymentMethod)
                }

                if (supplier.notes.isNotBlank()) {
                    DetailSection(title = "Distributor Agreement Notes") {
                        Text(supplier.notes, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onViewPurchaseHistory) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Inward History")
                }
                Button(
                    onClick = onReorder,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                ) {
                    Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("⚡ Reorder PO", color = Color.White, fontWeight = FontWeight.Bold)
                }
                Button(onClick = onPay) {
                    Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pay Out")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onEdit) {
                    Text("Edit")
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@Composable
fun DetailSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
        }
    }
}

@Composable
fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}

@Composable
fun SupplierPaymentSettlementDialog(
    supplier: Supplier,
    onDismiss: () -> Unit,
    onConfirmPayment: (Double, String, String, String) -> Unit
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    var amountStr by remember { mutableStateOf(supplier.outstanding.toString()) }
    var selectedMode by remember { mutableStateOf(supplier.preferredPaymentMethod.ifBlank { "NEFT/RTGS" }) }
    var referenceNumber by remember { mutableStateOf("UTR-" + SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())) }
    var notes by remember { mutableStateOf("Full Due Settlement") }

    val paymentModes = listOf("NEFT/RTGS", "UPI", "Cheque", "Cash")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Record Payment Out", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(supplier.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Current Balance Due:", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            currencyFormat.format(supplier.outstanding),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Settlement Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    leadingIcon = { Text("₹", fontWeight = FontWeight.Bold) },
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick Amount Chips
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { amountStr = supplier.outstanding.toString() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text("Full Due", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(
                        onClick = { amountStr = (supplier.outstanding / 2).toInt().toString() },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp)
                    ) {
                        Text("50% Due", style = MaterialTheme.typography.labelSmall)
                    }
                    if (supplier.cashDiscountPercent > 0.0) {
                        val discAmt = supplier.outstanding * (1.0 - supplier.cashDiscountPercent / 100.0)
                        OutlinedButton(
                            onClick = { amountStr = String.format(Locale.US, "%.2f", discAmt) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp)
                        ) {
                            Text("CD ${supplier.cashDiscountPercent}%", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Text("Payment Mode", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(paymentModes) { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode) }
                        )
                    }
                }

                OutlinedTextField(
                    value = referenceNumber,
                    onValueChange = { referenceNumber = it },
                    label = { Text("UTR / Cheque No / Ref ID") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Settlement Remarks / Voucher Note") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (supplier.bankAccountNo.isNotBlank() || supplier.upiId.isNotBlank()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Beneficiary Account Details:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            if (supplier.bankAccountNo.isNotBlank()) {
                                Text("A/C: ${supplier.bankAccountNo} | IFSC: ${supplier.bankIfsc}", style = MaterialTheme.typography.bodySmall)
                            }
                            if (supplier.upiId.isNotBlank()) {
                                Text("UPI ID: ${supplier.upiId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountStr.toDoubleOrNull() ?: 0.0
                    if (amount > 0) {
                        onConfirmPayment(amount, selectedMode, referenceNumber, notes)
                    }
                },
                enabled = (amountStr.toDoubleOrNull() ?: 0.0) > 0.0
            ) {
                Text("Confirm Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SupplierReminderGeneratorDialog(
    supplier: Supplier,
    onDismiss: () -> Unit,
    onMarkReminderSent: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))

    var reminderLanguage by remember { mutableStateOf("English") } // English, Bengali
    var reminderType by remember { mutableStateOf("Reconciliation Notice") } // Reconciliation Notice, Payment Schedule, Credit Limit Overdue

    val formattedReminderText = remember(supplier, reminderLanguage, reminderType) {
        generateSupplierReminderText(supplier, reminderLanguage, reminderType)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text("Payment Reminder / Notice", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(supplier.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Language & Type Selector
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = reminderLanguage == "English",
                        onClick = { reminderLanguage = "English" },
                        label = { Text("English") }
                    )
                    FilterChip(
                        selected = reminderLanguage == "Bengali",
                        onClick = { reminderLanguage = "Bengali" },
                        label = { Text("বাংলা (Bengali)") }
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val types = listOf("Reconciliation Notice", "Payment Schedule", "Credit Limit Overdue")
                    items(types) { t ->
                        FilterChip(
                            selected = reminderType == t,
                            onClick = { reminderType = t },
                            label = { Text(t, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                // Reminder Preview Box
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = formattedReminderText,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                    }
                }

                // Action summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total Reminders Sent: ${supplier.reminderCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (supplier.lastReminderSentDate > 0) {
                        Text(
                            text = "Last: ${SimpleDateFormat("dd/MM/yy", Locale.US).format(Date(supplier.lastReminderSentDate))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // WhatsApp Action
                Button(
                    onClick = {
                        val phone = supplier.contactPersonPhone.ifBlank { supplier.phone }.filter { it.isDigit() }
                        val formattedPhone = if (phone.length == 10) "91$phone" else phone
                        val url = "https://api.whatsapp.com/send?phone=$formattedPhone&text=${Uri.encode(formattedReminderText)}"
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                        try {
                            context.startActivity(intent)
                            onMarkReminderSent()
                        } catch (e: Exception) {
                            Toast.makeText(context, "WhatsApp not installed. Copied to clipboard.", Toast.LENGTH_SHORT).show()
                            clipboardManager.setText(AnnotatedString(formattedReminderText))
                            onMarkReminderSent()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366))
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("WhatsApp", color = Color.White)
                }

                // Copy to Clipboard
                OutlinedButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(formattedReminderText))
                        Toast.makeText(context, "Notice copied to clipboard", Toast.LENGTH_SHORT).show()
                        onMarkReminderSent()
                    }
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Copy")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

// ==========================================
// UTILITY FUNCTIONS & TEMPLATES
// ==========================================

fun generateSupplierReminderText(
    supplier: Supplier,
    language: String,
    type: String
): String {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val dueStr = currencyFormat.format(supplier.outstanding)
    val limitStr = currencyFormat.format(supplier.creditLimit)
    val dateStr = SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())

    return if (language == "Bengali") {
        """
        📋 *পেমেন্ট ও লেজার রিকনসিলিয়েশন নোটিশ*
        ────────────────────────
        🏢 *সাপ্লায়ার / স্টকিস্ট:* ${supplier.name}
        👤 *প্রতিনিধি:* ${supplier.contactPerson.ifBlank { "Area Manager" }}
        📅 *তারিখ:* $dateStr

        প্রিয় মহাশয়/মহাশয়া,
        আমাদের ফার্মাসিউটিক্যাল ডিস্ট্রিবিউশন অ্যাকাউন্ট স্টেটমেন্ট অনুযায়ী:
        • বকেয়া মোট দেনা (Outstanding Due): *$dueStr*
        • অনুমোদিত ক্রেডিট সীমা (Credit Limit): *$limitStr*
        • ক্রেডিট শর্তাবলী (Credit Terms): ${supplier.creditDays} দিন (${supplier.paymentTerms})

        আমরা অতিসত্বর ব্যাংক ট্রান্সফার (NEFT/UPI) এর মাধ্যমে পেমেন্ট ক্লিয়ার করার ব্যবস্থা নিচ্ছি। অনুগ্রহ করে আপনার অ্যাকাউন্টস লেজারের সাথে মেলানোর অনুরোধ রইল।

        ধন্যবাদান্তে,
        *Health Care Wholesale Medicals*
        📞 যোগাযোগ: 9830112233
        """.trimIndent()
    } else {
        when (type) {
            "Payment Schedule" -> """
            📄 *PAYMENT INTIMATION & SETTLEMENT ADVICE*
            ────────────────────────────────
            To: *${supplier.name}*
            Attn: ${supplier.contactPerson.ifBlank { "Accounts & Distribution Dept" }}
            Date: $dateStr

            Dear Sir/Madam,
            This is to inform you regarding our upcoming settlement schedule:
            • Current Recorded Balance: *$dueStr*
            • Agreed Credit Term: *${supplier.creditDays} Days*
            • Payment Mode: *${supplier.preferredPaymentMethod}*

            Our finance department is processing the voucher. We request you to share the updated ledger statement if there are any pending credit notes or adjustments.

            Warm Regards,
            *Health Care Wholesale Medical Agency*
            GSTIN: 19AABCC99671R1ZM
            """.trimIndent()

            "Credit Limit Overdue" -> """
            ⚠️ *CREDIT LIMIT & AGING AUDIT NOTICE*
            ────────────────────────────────
            Supplier: *${supplier.name}*
            Attn: ${supplier.contactPerson.ifBlank { "Key Account Manager" }}
            Date: $dateStr

            Dear Distributor Partner,
            Our automated wholesale audit system flagged the following credit threshold:
            • Recorded Due: *$dueStr*
            • Negotiated Credit Limit: *$limitStr*
            • Terms: *${supplier.paymentTerms}*

            We are initiating priority settlement to keep our credit line within active limits and maintain uninterrupted medicine supply.

            Regards,
            *Health Care Wholesale Medicals*
            """.trimIndent()

            else -> """
            📑 *SUPPLIER LEDGER RECONCILIATION & DUE ADVICE*
            ────────────────────────────────
            Supplier: *${supplier.name}*
            GSTIN: ${supplier.gstin.ifBlank { "N/A" }}
            Date: $dateStr

            Dear Stockist Partner,
            Please find the current balance summary as recorded in our ERP:
            • Outstanding Balance: *$dueStr*
            • Negotiated Credit Limit: *$limitStr* (${supplier.creditDays} Days)
            • Preferred Payment Method: *${supplier.preferredPaymentMethod}*

            Bank/UPI on File: ${supplier.bankName.ifBlank { supplier.upiId.ifBlank { "NEFT" } }}

            Please verify with your billing software and acknowledge.

            Sincerely,
            *Health Care Wholesale Medicals*
            """.trimIndent()
        }
    }
}

fun shareSupplierAuditSummary(
    context: Context,
    suppliers: List<Supplier>,
    totalPayable: Double,
    totalLimit: Double
) {
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))
    val dateStr = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).format(Date())

    val sb = StringBuilder()
    sb.append("📊 *HEALTH CARE - SUPPLIER CRM & CREDIT AUDIT REPORT*\n")
    sb.append("Generated On: $dateStr\n")
    sb.append("────────────────────────────────\n")
    sb.append("• Total Suppliers Tracked: ${suppliers.size}\n")
    sb.append("• Total Payable (Dues): ${currencyFormat.format(totalPayable)}\n")
    sb.append("• Total Negotiated Credit: ${currencyFormat.format(totalLimit)}\n")
    val util = if (totalLimit > 0) ((totalPayable / totalLimit) * 100) else 0.0
    sb.append("• Overall Credit Line Utilization: ${String.format(Locale.US, "%.1f", util)}%\n\n")
    sb.append("*SUPPLIER-WISE AGING & BALANCES:*\n")

    suppliers.sortedByDescending { it.outstanding }.forEachIndexed { index, sup ->
        val supLimit = if (sup.creditLimit > 0) sup.creditLimit else 150000.0
        val supUtil = if (supLimit > 0) (sup.outstanding / supLimit * 100).toInt() else 0
        sb.append("${index + 1}. *${sup.name}*\n")
        sb.append("   - Due: ${currencyFormat.format(sup.outstanding)} / Limit: ${currencyFormat.format(supLimit)} ($supUtil%)\n")
        sb.append("   - Contact: ${sup.contactPerson.ifBlank { "Support" }} (${sup.phone})\n")
        sb.append("   - Terms: ${sup.creditDays}d (${sup.paymentTerms})\n")
        if (sup.bankAccountNo.isNotBlank() || sup.upiId.isNotBlank()) {
            sb.append("   - Settlement: ${sup.bankName} ${if (sup.upiId.isNotBlank()) "| UPI: " + sup.upiId else ""}\n")
        }
        sb.append("\n")
    }

    sb.append("────────────────────────────────\n")
    sb.append("Exported from Health Care Wholesale Medical ERP")

    val sendIntent = Intent().apply {
        action = Intent.ACTION_SEND
        putExtra(Intent.EXTRA_TEXT, sb.toString())
        type = "text/plain"
    }
    val shareIntent = Intent.createChooser(sendIntent, "Share Supplier CRM Audit")
    context.startActivity(shareIntent)
}
