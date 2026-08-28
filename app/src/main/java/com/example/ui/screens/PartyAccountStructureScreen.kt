package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiPartyAuditResult
import com.example.data.model.LedgerEntryItem
import com.example.data.model.PartyAccountProfile
import com.example.data.model.PartyCategory
import com.example.ui.MainViewModel
import com.example.ui.components.IndianBankQrPaymentDialog
import com.example.util.PartyAccountEngine
import com.example.util.QrCodeGenerator
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyAccountStructureScreen(
    viewModel: MainViewModel,
    onNavigateBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH) }

    val retailers by viewModel.retailers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val purchaseInvoices by viewModel.purchaseInvoices.collectAsStateWithLifecycle()
    val purchaseReturns by viewModel.purchaseReturns.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()

    var selectedPartyTab by remember { mutableIntStateOf(0) } // 0: Retailers (Receivables), 1: Suppliers (Payables)
    var selectedFilter by remember { mutableStateOf("All") } // "All", "With Dues", "Credit Heavy", "Settled"
    var searchQuery by remember { mutableStateOf("") }

    // Dialog States
    var showAiOnboardingDialog by remember { mutableStateOf(false) }
    var partyForIndianBankQr by remember { mutableStateOf<PartyAccountProfile?>(null) }
    var partyForLedgerView by remember { mutableStateOf<PartyAccountProfile?>(null) }
    var partyForAiAudit by remember { mutableStateOf<PartyAccountProfile?>(null) }
    var aiAuditResult by remember { mutableStateOf<AiPartyAuditResult?>(null) }
    var isAiAuditing by remember { mutableStateOf(false) }
    var partyForDirectSettlement by remember { mutableStateOf<PartyAccountProfile?>(null) }

    // Build Profiles
    val retailerProfiles = remember(retailers, invoices, transactions) {
        retailers.map { PartyAccountEngine.buildRetailerAccountProfile(it, invoices, transactions) }
    }

    val supplierProfiles = remember(suppliers, purchaseInvoices, purchaseReturns, transactions) {
        suppliers.map { PartyAccountEngine.buildSupplierAccountProfile(it, purchaseInvoices, purchaseReturns, transactions) }
    }

    val activeProfiles = if (selectedPartyTab == 0) retailerProfiles else supplierProfiles

    val filteredProfiles = remember(activeProfiles, searchQuery, selectedFilter) {
        activeProfiles.filter { profile ->
            val matchesQuery = profile.name.contains(searchQuery, ignoreCase = true) ||
                    profile.phone.contains(searchQuery, ignoreCase = true) ||
                    profile.gstin.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedFilter) {
                "With Dues" -> profile.currentDueBalance > 0
                "Credit Heavy" -> profile.creditUtilizationPercent >= 50.0 || (profile.aging.days31to60 + profile.aging.overdueAbove60Days) > 0
                "Settled" -> profile.currentDueBalance == 0.0
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    val totalDuesInTab = activeProfiles.sumOf { it.currentDueBalance }
    val totalCreditInTab = activeProfiles.sumOf { it.totalCreditAmount }
    val totalCashInTab = activeProfiles.sumOf { it.totalCashAmount }
    val totalSettledInTab = activeProfiles.sumOf { it.totalPaymentsAmount }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Party Credit & Cash Account Structure",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = "খাতা ও লেজার হিসাব • Automatic AI & Indian Bank UPI",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            partyForIndianBankQr = PartyAccountProfile(
                                partyId = 0,
                                name = "HEALTH CARE Walk-in / Counter Collection",
                                category = PartyCategory.RETAILER,
                                phone = "",
                                gstin = "",
                                currentDueBalance = 0.0
                            )
                        }
                    ) {
                        Icon(
                            Icons.Default.QrCode2,
                            contentDescription = "Open Indian Bank QR",
                            tint = Color(0xFF0D3B66)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (selectedPartyTab == 0) {
                ExtendedFloatingActionButton(
                    onClick = { showAiOnboardingDialog = true },
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                    text = { Text("⚡ AI Onboard Party") },
                    containerColor = Color(0xFF1B5E20),
                    contentColor = Color.White
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 90.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(2.dp))
                // Indian Bank QR Feature Banner
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            partyForIndianBankQr = PartyAccountProfile(
                                partyId = 0,
                                name = "HEALTH CARE Direct UPI Billing",
                                category = PartyCategory.RETAILER,
                                phone = "",
                                gstin = "",
                                currentDueBalance = 0.0
                            )
                        },
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFF0D3B66)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFFF4D06F),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = null,
                                    tint = Color(0xFF0D3B66),
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Indian Bank QR Code",
                                        color = Color(0xFFF4D06F),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFF00796B)
                                    ) {
                                        Text(
                                            text = "0% CHARGES",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Pay Directly to: ${QrCodeGenerator.DEFAULT_UPI_VPA}",
                                    color = Color.White.copy(alpha = 0.9f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Supported: IndOASIS • PhonePe • GPay • Paytm • BHIM",
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 10.sp
                                )
                            }
                        }

                        Button(
                            onClick = {
                                partyForIndianBankQr = PartyAccountProfile(
                                    partyId = 0,
                                    name = "HEALTH CARE Direct UPI Billing",
                                    category = PartyCategory.RETAILER,
                                    phone = "",
                                    gstin = "",
                                    currentDueBalance = 0.0
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF4D06F)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Show QR", color = Color(0xFF0D3B66), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Party Category Switch Tabs
            item {
                TabRow(
                    selectedTabIndex = selectedPartyTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)),
                    divider = {}
                ) {
                    Tab(
                        selected = selectedPartyTab == 0,
                        onClick = { selectedPartyTab = 0 },
                        text = {
                            Text(
                                text = "🏪 Retail Chemists (${retailerProfiles.size})",
                                fontWeight = if (selectedPartyTab == 0) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                    Tab(
                        selected = selectedPartyTab == 1,
                        onClick = { selectedPartyTab = 1 },
                        text = {
                            Text(
                                text = "🏢 Stockists & Suppliers (${supplierProfiles.size})",
                                fontWeight = if (selectedPartyTab == 1) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    )
                }
            }

            // High-Level Account Aggregate Cards
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (selectedPartyTab == 0) "TOTAL RETAILER RECEIVABLES (বাকি)" else "TOTAL WHOLESALE PAYABLES (দেনা)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (selectedPartyTab == 0) Color(0xFFC62828) else Color(0xFFE65100)
                                )
                                Text(
                                    text = currencyFormat.format(totalDuesInTab),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Black,
                                    color = if (selectedPartyTab == 0) Color(0xFFC62828) else Color(0xFFE65100)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedPartyTab == 0) Color(0xFFFFEBEE) else Color(0xFFFFF3E0)
                            ) {
                                Text(
                                    text = if (selectedPartyTab == 0) "Dues to Collect" else "Dues to Settle",
                                    color = if (selectedPartyTab == 0) Color(0xFFC62828) else Color(0xFFE65100),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AccountKpiCell(label = "Total Credit", value = currencyFormat.format(totalCreditInTab), color = Color(0xFF1565C0))
                            AccountKpiCell(label = "Total Cash", value = currencyFormat.format(totalCashInTab), color = Color(0xFF2E7D32))
                            AccountKpiCell(label = "Settled Receipts", value = currencyFormat.format(totalSettledInTab), color = Color(0xFF6A1B9A))
                        }
                    }
                }
            }

            // Search & Filter Row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search party by name, phone, GSTIN...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("All", "With Dues", "Credit Heavy", "Settled").forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter, fontSize = 12.sp) }
                            )
                        }
                    }
                }
            }

            // Party List
            if (filteredProfiles.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No party account records found matching filters.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(filteredProfiles, key = { "${it.category}-${it.partyId}" }) { profile ->
                    PartyAccountCard(
                        profile = profile,
                        currencyFormat = currencyFormat,
                        onOpenIndianBankQr = { partyForIndianBankQr = profile },
                        onViewLedger = { partyForLedgerView = profile },
                        onAiAudit = {
                            partyForAiAudit = profile
                            isAiAuditing = true
                            coroutineScope.launch {
                                val result = PartyAccountEngine.generateAiPartyAudit(profile)
                                aiAuditResult = result
                                isAiAuditing = false
                            }
                        },
                        onSettlePayment = { partyForDirectSettlement = profile }
                    )
                }
            }
        }
    }

    // Indian Bank QR Code Dialog
    partyForIndianBankQr?.let { profile ->
        IndianBankQrPaymentDialog(
            partyName = profile.name,
            partyPhone = profile.phone,
            initialAmount = profile.currentDueBalance,
            invoiceNo = if (profile.ledgerEntries.isNotEmpty()) profile.ledgerEntries.first().referenceNo else "",
            onDismiss = { partyForIndianBankQr = null },
            onPaymentConfirmed = { amount, mode, refNo ->
                if (profile.category == PartyCategory.RETAILER) {
                    viewModel.recordRetailerPayment(profile.partyId, profile.name, amount)
                    Toast.makeText(context, "₹$amount recorded for ${profile.name} via $mode", Toast.LENGTH_LONG).show()
                } else {
                    viewModel.settleSupplierPaymentDetailed(
                        supplierId = profile.partyId,
                        supplierName = profile.name,
                        amount = amount,
                        paymentMode = mode,
                        referenceNumber = refNo,
                        notes = "Indian Bank UPI Settlement",
                        onSuccess = {
                            Toast.makeText(context, "Supplier payment ₹$amount settled", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            }
        )
    }

    // Party Ledger View Dialog
    partyForLedgerView?.let { profile ->
        PartyLedgerDetailsDialog(
            profile = profile,
            currencyFormat = currencyFormat,
            dateFormat = dateFormat,
            onDismiss = { partyForLedgerView = null },
            onPayWithQr = {
                val p = partyForLedgerView
                partyForLedgerView = null
                partyForIndianBankQr = p
            }
        )
    }

    // AI Account Audit & Dues Statement Dialog
    partyForAiAudit?.let { profile ->
        AiPartyAuditDialog(
            profile = profile,
            auditResult = aiAuditResult,
            isLoading = isAiAuditing,
            currencyFormat = currencyFormat,
            onDismiss = {
                partyForAiAudit = null
                aiAuditResult = null
            },
            onShareWhatsApp = { message ->
                try {
                    val uri = Uri.parse("https://api.whatsapp.com/send?phone=${if (profile.phone.startsWith("91")) profile.phone else "91${profile.phone}"}&text=${Uri.encode(message)}")
                    val intent = Intent(Intent.ACTION_VIEW, uri)
                    context.startActivity(intent)
                } catch (e: Exception) {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Share Statement via WhatsApp"))
                }
            }
        )
    }

    // Direct Settlement Dialog
    partyForDirectSettlement?.let { profile ->
        DirectPaymentSettlementModal(
            profile = profile,
            currencyFormat = currencyFormat,
            onDismiss = { partyForDirectSettlement = null },
            onConfirmSettlement = { amount, mode, ref, notes ->
                if (profile.category == PartyCategory.RETAILER) {
                    viewModel.recordRetailerPayment(profile.partyId, profile.name, amount)
                    Toast.makeText(context, "Payment In ₹$amount recorded for ${profile.name}", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.settleSupplierPaymentDetailed(
                        supplierId = profile.partyId,
                        supplierName = profile.name,
                        amount = amount,
                        paymentMode = mode,
                        referenceNumber = ref,
                        notes = notes,
                        onSuccess = {
                            Toast.makeText(context, "Payment Out ₹$amount settled for ${profile.name}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                partyForDirectSettlement = null
            }
        )
    }

    if (showAiOnboardingDialog) {
        AiRetailerOnboardingDialog(
            viewModel = viewModel,
            onDismiss = { showAiOnboardingDialog = false },
            onRegistered = { name ->
                Toast.makeText(context, "Party '$name' added to accounts!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun PartyAccountCard(
    profile: PartyAccountProfile,
    currencyFormat: NumberFormat,
    onOpenIndianBankQr: () -> Unit,
    onViewLedger: () -> Unit,
    onAiAudit: () -> Unit,
    onSettlePayment: () -> Unit
) {
    val context = LocalContext.current
    var isExpanded by remember { mutableStateOf(false) }

    val statusColor = when {
        profile.currentDueBalance == 0.0 -> Color(0xFF2E7D32) // Green
        profile.aging.overdueAbove60Days > 0 -> Color(0xFFB71C1C) // Deep Red
        profile.creditUtilizationPercent >= 80.0 -> Color(0xFFE65100) // Orange
        else -> Color(0xFFC2185B) // Pinkish Red
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Header: Name, Category, Due Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "📞 ${if (profile.phone.isNotBlank()) profile.phone else "No Phone"} • GSTIN: ${if (profile.gstin.isNotBlank()) profile.gstin else "Unregistered"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = if (profile.currentDueBalance > 0) "Due: ${currencyFormat.format(profile.currentDueBalance)}" else "All Settled",
                        color = statusColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Credit vs Cash Breakdown Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total Credit", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(currencyFormat.format(profile.totalCreditAmount), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1565C0))
                }
                Column {
                    Text("Total Cash", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(currencyFormat.format(profile.totalCashAmount), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                }
                Column {
                    Text("Total Settled", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(currencyFormat.format(profile.totalPaymentsAmount), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF6A1B9A))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Limit Used", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${String.format(Locale.US, "%.0f", profile.creditUtilizationPercent)}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = statusColor)
                }
            }

            // Credit Limit Progress Bar
            if (profile.creditLimit > 0) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LinearProgressIndicator(
                        progress = { (profile.creditUtilizationPercent / 100f).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = statusColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            // Aging Summary Breakdown
            if (profile.currentDueBalance > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AgingPill(title = "0-15d", amount = profile.aging.current0to15Days, isOverdue = false, modifier = Modifier.weight(1f))
                    AgingPill(title = "16-30d", amount = profile.aging.days16to30, isOverdue = false, modifier = Modifier.weight(1f))
                    AgingPill(title = "31-60d", amount = profile.aging.days31to60, isOverdue = true, modifier = Modifier.weight(1f))
                    AgingPill(title = ">60d", amount = profile.aging.overdueAbove60Days, isOverdue = true, modifier = Modifier.weight(1f))
                }
            }

            // Action Buttons Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Indian Bank QR Button
                Button(
                    onClick = onOpenIndianBankQr,
                    modifier = Modifier.weight(1.2f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D3B66)),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, tint = Color(0xFFF4D06F), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Indian Bank QR", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                // AI Account Audit Button
                OutlinedButton(
                    onClick = onAiAudit,
                    modifier = Modifier.weight(0.9f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF673AB7), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("AI Audit", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF673AB7))
                }

                // Itemized Ledger Button
                OutlinedButton(
                    onClick = onViewLedger,
                    modifier = Modifier.weight(0.9f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("খাতা Ledger", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun AgingPill(
    title: String,
    amount: Double,
    isOverdue: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = if (amount > 0) {
            if (isOverdue) Color(0xFFFFEBEE) else Color(0xFFE8F5E9)
        } else Color(0xFFF5F5F5)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 9.sp,
                color = Color.DarkGray,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (amount > 0) "₹${String.format(Locale.US, "%.0f", amount)}" else "₹0",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (amount > 0) {
                    if (isOverdue) Color(0xFFC62828) else Color(0xFF2E7D32)
                } else Color.Gray
            )
        }
    }
}

@Composable
fun AccountKpiCell(label: String, value: String, color: Color) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
fun PartyLedgerDetailsDialog(
    profile: PartyAccountProfile,
    currencyFormat: NumberFormat,
    dateFormat: SimpleDateFormat,
    onDismiss: () -> Unit,
    onPayWithQr: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(20.dp)),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1E293B))
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Party Ledger & Statement (খাতা)",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "${profile.name} • Net Due: ${currencyFormat.format(profile.currentDueBalance)}",
                                color = Color(0xFFF4D06F),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        // Summary Table Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Date & Ref", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
                            Text("Mode / Type", fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("Debit", fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                            Text("Credit", fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.9f))
                            Text("Balance", fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                        }
                    }

                    if (profile.ledgerEntries.isEmpty()) {
                        item {
                            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                Text("No ledger transactions recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        items(profile.ledgerEntries) { entry ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1.2f)) {
                                        Text(entry.referenceNo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Text(SimpleDateFormat("dd/MM/yy", Locale.ENGLISH).format(Date(entry.date)), fontSize = 9.sp, color = Color.Gray)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.paymentMode, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (entry.paymentMode == "CASH") Color(0xFF2E7D32) else Color(0xFF1565C0))
                                        Text(entry.type, fontSize = 8.sp, color = Color.DarkGray, maxLines = 1)
                                    }
                                    Text(
                                        text = if (entry.debitAmount > 0) "₹${String.format(Locale.US, "%.0f", entry.debitAmount)}" else "-",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (entry.debitAmount > 0) Color(0xFFC62828) else Color.Gray,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    Text(
                                        text = if (entry.creditAmount > 0) "₹${String.format(Locale.US, "%.0f", entry.creditAmount)}" else "-",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (entry.creditAmount > 0) Color(0xFF2E7D32) else Color.Gray,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                    Text(
                                        text = "₹${String.format(Locale.US, "%.0f", entry.runningBalance)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Footer Bottom Actions
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onPayWithQr,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D3B66))
                        ) {
                            Icon(Icons.Default.QrCode2, contentDescription = null, tint = Color(0xFFF4D06F))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Indian Bank QR")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiPartyAuditDialog(
    profile: PartyAccountProfile,
    auditResult: AiPartyAuditResult?,
    isLoading: Boolean,
    currencyFormat: NumberFormat,
    onDismiss: () -> Unit,
    onShareWhatsApp: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedLanguageTab by remember { mutableIntStateOf(0) } // 0: English, 1: Bengali (বাংলা)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(22.dp)),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF4A148C), Color(0xFF673AB7))
                            )
                        )
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFFFFD54F))
                            Column {
                                Text("AI Account Intelligence & Audit", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${profile.name} • M/S HEALTH CARE", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(color = Color(0xFF673AB7))
                            Text("AI is auditing party transactions, credit turnover & risk...", fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else if (auditResult != null) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Score & Grade Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEDE7F6))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("CREDIT HEALTH GRADE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4A148C))
                                    Text(auditResult.healthGrade, fontSize = 18.sp, fontWeight = FontWeight.Black, color = Color(0xFF311B92))
                                    Text("Avg Turnaround: ${auditResult.averagePaymentTurnaroundDays} Days", fontSize = 11.sp, color = Color(0xFF4A148C))
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF673AB7),
                                    modifier = Modifier.size(54.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${auditResult.creditRiskScore}/100", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        // Executive Summary
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Executive AI Insight", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(auditResult.executiveSummary, style = MaterialTheme.typography.bodyMedium)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("💡 Recommendation: ${auditResult.recommendedAction}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color(0xFF2E7D32))
                            }
                        }

                        // Bilingual Statement Switcher
                        TabRow(
                            selectedTabIndex = selectedLanguageTab,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.clip(RoundedCornerShape(10.dp)),
                            divider = {}
                        ) {
                            Tab(
                                selected = selectedLanguageTab == 0,
                                onClick = { selectedLanguageTab = 0 },
                                text = { Text("English Due Notice", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            )
                            Tab(
                                selected = selectedLanguageTab == 1,
                                onClick = { selectedLanguageTab = 1 },
                                text = { Text("বাংলা খাতা নোটিশ", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                            )
                        }

                        // Message Preview Box
                        val activeMessage = if (selectedLanguageTab == 0) auditResult.englishStatementNotice else auditResult.bengaliStatementNotice

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FA)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCFD8DC))
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("WhatsApp & SMS Ready Statement", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF37474F))
                                    IconButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Statement Notice", activeMessage))
                                            Toast.makeText(context, "Copied statement notice", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(
                                    text = activeMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF263238),
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        // WhatsApp Dispatch Button
                        Button(
                            onClick = { onShareWhatsApp(activeMessage) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)) // WhatsApp Green
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Dispatch Notice via WhatsApp", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DirectPaymentSettlementModal(
    profile: PartyAccountProfile,
    currencyFormat: NumberFormat,
    onDismiss: () -> Unit,
    onConfirmSettlement: (amount: Double, mode: String, ref: String, notes: String) -> Unit
) {
    var amountStr by remember { mutableStateOf(if (profile.currentDueBalance > 0) String.format(Locale.US, "%.2f", profile.currentDueBalance) else "") }
    var selectedMode by remember { mutableStateOf("UPI") }
    var refNumber by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (profile.category == PartyCategory.RETAILER) "Collect Payment (খাতা জমা)" else "Settle Supplier Due (পেমেন্ট পরিশোধ)",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Party: ${profile.name} • Due: ${currencyFormat.format(profile.currentDueBalance)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = amountStr,
                    onValueChange = { amountStr = it },
                    label = { Text("Settlement Amount (₹) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Payment Mode", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("UPI", "CASH", "NEFT", "CHEQUE").forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = refNumber,
                    onValueChange = { refNumber = it },
                    label = { Text("UTR / Cheque / Ref No") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Remarks (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        onConfirmSettlement(amt, selectedMode, refNumber, notes)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
            ) {
                Text("Confirm Settlement")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
