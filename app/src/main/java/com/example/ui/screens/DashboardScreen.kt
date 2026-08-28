package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.MainViewModel
import java.util.Locale

import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.io.OutputStreamWriter
import java.io.InputStreamReader

import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.foundation.isSystemInDarkTheme
import com.example.data.auth.AuthManager
import com.example.ui.components.EnterpriseBrandHeader
import com.example.ui.components.EnterpriseKpiCard
import com.example.ui.components.EnterpriseErpQuickActionBar
import com.example.ui.theme.*

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onNavigateToLogin: (() -> Unit)? = null,
    onNavigateToAdmin: (() -> Unit)? = null
) {
    val totalSales by viewModel.totalSales.collectAsStateWithLifecycle()
    val totalOutstanding by viewModel.totalOutstanding.collectAsStateWithLifecycle()
    val stockValue by viewModel.stockValue.collectAsStateWithLifecycle()
    val lowStockMedicines by viewModel.lowStockMedicines.collectAsStateWithLifecycle()
    val cloudLowStockMedicines by viewModel.cloudLowStockMedicines.collectAsStateWithLifecycle()
    val activeStockAlertBanner by viewModel.activeStockAlertBanner.collectAsStateWithLifecycle()
    val isCheckingCloudStock by viewModel.isCheckingCloudStock.collectAsStateWithLifecycle()
    val nearExpiryMedicines by viewModel.nearExpiryMedicines.collectAsStateWithLifecycle()
    val lowStockThreshold by viewModel.lowStockThreshold.collectAsStateWithLifecycle()
    val expiryDaysThreshold by viewModel.expiryDaysThreshold.collectAsStateWithLifecycle()
    val expiryScanReport by viewModel.expiryScanReport.collectAsStateWithLifecycle()
    val activeExpiryAlertBanner by viewModel.activeExpiryAlertBanner.collectAsStateWithLifecycle()
    val isScanningExpiry by viewModel.isScanningExpiry.collectAsStateWithLifecycle()
    
    val isDarkModeState by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val isSystemDark = isSystemInDarkTheme()
    val isDark = isDarkModeState ?: isSystemDark

    val isCloudSyncing by viewModel.isCloudSyncing.collectAsStateWithLifecycle()
    val syncSettings by viewModel.syncSettings.collectAsStateWithLifecycle()
    val isTriggeringWorkManagerSync by viewModel.isTriggeringWorkManagerSync.collectAsStateWithLifecycle()
    val currentUser by com.example.data.auth.AuthManager.currentUser.collectAsStateWithLifecycle()
    val activeSession by com.example.data.auth.AuthManager.activeSession.collectAsStateWithLifecycle()

    var thresholdInput by remember(lowStockThreshold) { mutableStateOf(lowStockThreshold.toString()) }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showDedicatedBarcodePurchaseScanner by remember { mutableStateOf(false) }
    var showBatchQrScanner by remember { mutableStateOf(false) }
    var showSmartPurchaseEntry by remember { mutableStateOf(false) }
    var showLowStockAlertHub by remember { mutableStateOf(false) }
    var showExpiryHubDialog by remember { mutableStateOf(false) }
    var showBackgroundSyncDialog by remember { mutableStateOf(false) }
    var showGstReportHub by remember { mutableStateOf(false) }
    var showPurchaseReturnDialog by remember { mutableStateOf(false) }
    var showSaleReturnDialog by remember { mutableStateOf(false) }
    var showCreateInvoiceDialog by remember { mutableStateOf(false) }
    var showSupplierCrmHub by remember { mutableStateOf(false) }
    var showPartyAccountHub by remember { mutableStateOf(false) }
    var showAdvanceOrderBookHub by remember { mutableStateOf(false) }
    var showIndianBankQrQuickDialog by remember { mutableStateOf(false) }
    var showAdminPanelDialog by remember { mutableStateOf(false) }
    var showPrivacyPolicyDialog by remember { mutableStateOf(false) }
    var previewInvoiceModel by remember { mutableStateOf<com.example.util.InvoicePrintModel?>(null) }
    val context = LocalContext.current

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let {
            viewModel.getBackupJson(
                onSuccess = { jsonString ->
                    try {
                        context.contentResolver.openOutputStream(it)?.use { out ->
                            OutputStreamWriter(out).use { writer ->
                                writer.write(jsonString)
                            }
                        }
                        Toast.makeText(context, "Backup exported successfully", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                },
                onError = { error ->
                    Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try {
                val jsonString = context.contentResolver.openInputStream(it)?.use { input ->
                    InputStreamReader(input).readText()
                }
                if (jsonString != null) {
                    viewModel.restoreBackup(
                        jsonStr = jsonString,
                        onSuccess = {
                            Toast.makeText(context, "Backup imported successfully", Toast.LENGTH_SHORT).show()
                        },
                        onError = { error ->
                            Toast.makeText(context, error, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Import failed: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            EnterpriseBrandHeader(
                title = "M/S HEALTH CARE",
                subtitle = "Pharmaceutical Distribution & Medical Wholesale ERP",
                routeInfo = "Achipur • Budge Budge • 24 Pgs (S) • WB",
                actions = {
                    IconButton(onClick = { viewModel.toggleDarkMode(!isDark) }) {
                        Icon(
                            imageVector = if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Toggle Theme",
                            tint = Color.White
                        )
                    }
                    if (onNavigateToLogin != null) {
                        IconButton(
                            onClick = {
                                AuthManager.signOut()
                                onNavigateToLogin()
                            }
                        ) {
                            Icon(
                                imageVector = if (currentUser != null || activeSession != null) Icons.Default.Logout else Icons.Default.Login,
                                contentDescription = if (currentUser != null || activeSession != null) "Sign Out" else "Sign In",
                                tint = Color.White
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { showPrivacyPolicyDialog = true },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.White.copy(alpha = 0.2f), contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Policy", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = { exportLauncher.launch("HealthcareBackup.json") },
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = Color.White.copy(alpha = 0.2f), contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("Backup", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        item {
            // Enterprise ERP Quick Action Command Center
            EnterpriseErpQuickActionBar(
                onNewSale = { showCreateInvoiceDialog = true },
                onNewPurchase = { showSmartPurchaseEntry = true },
                onOrderBook = { showAdvanceOrderBookHub = true },
                onSaleReturn = { showSaleReturnDialog = true },
                onPurchaseReturn = { showPurchaseReturnDialog = true },
                onBatchScanner = { showBatchQrScanner = true },
                onPartyAccounts = { showPartyAccountHub = true },
                onSupplierCrm = { showSupplierCrmHub = true },
                onGstReports = { showGstReportHub = true },
                onCloudSync = { showBackgroundSyncDialog = true }
            )
        }

        item {
            // Primary Financial & Operations Metrics (Enterprise 2x2 Grid)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnterpriseKpiCard(
                        title = "TODAY'S SALE",
                        value = "₹${String.format(Locale.US, "%.2f", totalSales ?: 0.0)}",
                        subtitle = "Wholesale & Counter Billing",
                        badgeText = "LIVE",
                        icon = Icons.Default.TrendingUp,
                        accentColor = BrandPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = { showCreateInvoiceDialog = true }
                    )

                    EnterpriseKpiCard(
                        title = "TOTAL OUTSTANDING",
                        value = "₹${String.format(Locale.US, "%.2f", totalOutstanding ?: 0.0)}",
                        subtitle = "Party Credit Receivables",
                        badgeText = "DUE",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = Color(0xFFD97706),
                        modifier = Modifier.weight(1f),
                        onClick = { showPartyAccountHub = true }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EnterpriseKpiCard(
                        title = "WAREHOUSE STOCK",
                        value = "₹${String.format(Locale.US, "%.2f", stockValue ?: 0.0)}",
                        subtitle = "Total Inventory Valuation",
                        badgeText = "FEFO",
                        icon = Icons.Default.Inventory2,
                        accentColor = Color(0xFF0284C7),
                        modifier = Modifier.weight(1f),
                        onClick = { showDedicatedBarcodePurchaseScanner = true }
                    )

                    EnterpriseKpiCard(
                        title = "EXPIRY & LOW STOCK",
                        value = "${cloudLowStockMedicines.size.coerceAtLeast(lowStockMedicines.size)} Alert Items",
                        subtitle = "Risk Mitigation & Alerts",
                        badgeText = if ((expiryScanReport?.expiredCount ?: 0) > 0) "CRITICAL" else "MONITOR",
                        icon = Icons.Default.WarningAmber,
                        accentColor = StatusError,
                        modifier = Modifier.weight(1f),
                        onClick = { showExpiryHubDialog = true }
                    )
                }
            }
        }
        item {
            // Master Admin, Profit Margin & Staff Payroll Control Hub
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        if (onNavigateToAdmin != null) onNavigateToAdmin() else showAdminPanelDialog = true
                    },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1B4B)), // Dark Indigo
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF6366F1))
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
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = Color(0xFF4F46E5),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Panel",
                                tint = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "👑 Admin & Profit Analytics Hub",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                                    color = Color(0xFFE11D48)
                                ) {
                                    Text(
                                        "PIN SECURED",
                                        color = Color.White,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Per-Day / Per-Month / Per-Bill Profit • Staff Salaries • Delivery Rules • Loss Protection",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFC7D2FE)
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (onNavigateToAdmin != null) onNavigateToAdmin() else showAdminPanelDialog = true
                        },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Open", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
        item {
            // Dismissible / Interactive Cloud Low Stock Alert Banner
            if (activeStockAlertBanner != null || cloudLowStockMedicines.isNotEmpty() || lowStockMedicines.isNotEmpty()) {
                val alertCount = if (cloudLowStockMedicines.isNotEmpty()) cloudLowStockMedicines.size else lowStockMedicines.size
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLowStockAlertHub = true },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onError,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "⚠️ Wholesale Low Stock Alert!",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = "$alertCount products below threshold ($lowStockThreshold units) in Firestore",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Button(
                            onClick = { showLowStockAlertHub = true },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Alert Hub", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        item {
            // High-Visibility Pharmacy Expiry & Near-Expiry Warning Alert Banner
            val report = expiryScanReport
            val hasExpiryRisk = (report != null && report.totalAtRiskCount > 0) || nearExpiryMedicines.isNotEmpty() || activeExpiryAlertBanner != null
            if (hasExpiryRisk) {
                val expiredCount = report?.expiredCount ?: 0
                val nearExpCount = (report?.totalAtRiskCount ?: 0) - expiredCount
                val riskValue = report?.totalPurchaseValueAtRisk ?: 0.0

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showExpiryHubDialog = true },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (expiredCount > 0) MaterialTheme.colorScheme.errorContainer else Color(0xFFFFF3E0)
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.5.dp,
                        if (expiredCount > 0) MaterialTheme.colorScheme.error else Color(0xFFE65100)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = if (expiredCount > 0) MaterialTheme.colorScheme.error else Color(0xFFE65100),
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.HourglassBottom,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (expiredCount > 0) "🚨 Expiry Warning: $expiredCount Expired, $nearExpCount Near Expiry" else "⚠️ Expiry Warning: $nearExpCount Batches Near Expiry ($expiryDaysThreshold d)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (expiredCount > 0) MaterialTheme.colorScheme.onErrorContainer else Color(0xFFE65100)
                                )
                                Text(
                                    text = "Capital at Risk: ₹${String.format(Locale.US, "%.2f", riskValue)} • Tap for Supplier Return & Liquidation",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (expiredCount > 0) MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f) else Color(0xFF5D4037)
                                )
                            }
                        }
                        Button(
                            onClick = { showExpiryHubDialog = true },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (expiredCount > 0) MaterialTheme.colorScheme.error else Color(0xFFE65100)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Review", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }
        }
        item {
            // Dedicated Expiry Warning Scanner & Risk Audit Feature Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showExpiryHubDialog = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "🤖 AI Expiry & Loss Radar (মেয়াদোত্তীর্ণ হাব)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                                    color = Color(0xFF1B5E20)
                                ) {
                                    Text("AI READY", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                }
                            }
                            Text(
                                text = "Gemini AI Brain • 1-Tap Supplier Return Claims • Flash Chemist Deals",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = { showExpiryHubDialog = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("AI Hub", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            // Advance Party Order Book & AI Pipeline Card
            val partyOrdersList by viewModel.partyOrders.collectAsStateWithLifecycle()
            val pendingOrdersCount = partyOrdersList.count { it.status == "BOOKED" || it.status == "ALLOCATED" || it.status == "OUT_FOR_DELIVERY" }
            val pendingOrderValue = partyOrdersList.filter { it.status != "CANCELLED" && it.status != "EXECUTED" }.sumOf { it.grandTotal }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvanceOrderBookHub = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF0F766E).copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = Color(0xFF0F766E),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "📋 Advance Party Order Book",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F766E)
                                )
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                                    color = Color(0xFF16A34A)
                                ) {
                                    Text(
                                        "⚡ 1-TAP EXECUTION",
                                        color = Color.White,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = if (pendingOrdersCount > 0) "$pendingOrdersCount Orders Active (Pipeline: ₹${String.format(Locale.US, "%.0f", pendingOrderValue)})" else "Voice Dictation • Chemist Slip OCR • WhatsApp AI Booking",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF334155)
                            )
                        }
                    }
                    Button(
                        onClick = { showAdvanceOrderBookHub = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Open Book", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showBatchQrScanner = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF0284C7).copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = Color(0xFF0284C7),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "⚡ Continuous Batch QR Scanner",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0369A1)
                                )
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                                    color = Color(0xFF0284C7)
                                ) {
                                    Text(
                                        text = "SUCCESSION",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Continuous QR scan loop • Batch details & expiry rapid update",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = { showBatchQrScanner = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                    ) {
                        Icon(Icons.Default.FilterFrames, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Batch QR", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showGstReportHub = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF2E7D32).copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = Color(0xFF2E7D32),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "🇮🇳 Monthly GST Tax Returns & Audit",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1B5E20)
                                )
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                                    color = Color(0xFF1B5E20)
                                ) {
                                    Text(
                                        text = "GSTR-1 & 3B",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "GST Offline Tool JSON • 1-Click Portal Sync • CA Audit PDF & CSV",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF2E7D32).copy(alpha = 0.85f)
                            )
                        }
                    }
                    Button(
                        onClick = { showGstReportHub = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("GST Hub", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showLowStockAlertHub = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "🔔 Automated Low Stock & Push Alerts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Queries Firestore • Auto Push Alerts • Supplier Reorder PO",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showLowStockAlertHub = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                    ) {
                        Text("Configure", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showBackgroundSyncDialog = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.3f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudSync,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiary,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "☁️ WorkManager Cloud Sync",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Surface(
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
                                        color = if (syncSettings.isPeriodicEnabled) Color(0xFF2E7D32) else Color(0xFF757575)
                                    ) {
                                        Text(
                                            text = if (syncSettings.isPeriodicEnabled) "AUTO ${syncSettings.intervalMinutes}m" else "OFF",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (syncSettings.isIdleSyncEnabled) "Periodic + Device Idle Sync Active" else "Periodic Auto-Sync to Firestore",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }

                        if (isCloudSyncing || isTriggeringWorkManagerSync) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { showBackgroundSyncDialog = true },
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer)
                                ) {
                                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Config", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                FilledTonalButton(
                                    onClick = {
                                        viewModel.triggerWorkManagerSyncNow(context) { success, msg ->
                                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sync Now", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    if (syncSettings.lastSyncTimestamp > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Last sync: ${syncSettings.lastSyncSummary}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f)
                        )
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                onClick = { showSmartPurchaseEntry = true }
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
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "⚡ Smart AI Purchase Entry",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = "Live Camera Scan • Multi-Item OCR • GST & Schemes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Button(
                        onClick = { showSmartPurchaseEntry = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                    ) {
                        Text("Open", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDedicatedBarcodePurchaseScanner = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF2E7D32).copy(alpha = 0.5f))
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
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = Color(0xFF2E7D32),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "📷 Barcode Direct Purchase Inward",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1B5E20)
                                )
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
                                    color = Color(0xFF2E7D32)
                                ) {
                                    Text(
                                        text = "DIRECT INWARD",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "কোম্পানি বারকোড স্ক্যান করে সরাসরি পারচেজ ও স্টক এন্ট্রি",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF2E7D32).copy(alpha = 0.85f)
                            )
                        }
                    }
                    Button(
                        onClick = { showDedicatedBarcodePurchaseScanner = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                    ) {
                        Text("Scan Inward", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSupplierCrmHub = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEDE7F6)),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF673AB7).copy(alpha = 0.5f))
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
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = Color(0xFF673AB7),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Business,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "🏢 Supplier CRM & Credit Lines",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF311B92)
                                )
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                                    color = Color(0xFF673AB7)
                                ) {
                                    Text(
                                        text = "AUTO DUE REMINDERS",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Distributor Contacts • Automated PO Reordering • Purchase History & Credit Ledger",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF4527A0).copy(alpha = 0.85f)
                            )
                        }
                    }
                    Button(
                        onClick = { showSupplierCrmHub = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF512DA8))
                    ) {
                        Text("CRM Hub", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPartyAccountHub = true },
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF2E7D32).copy(alpha = 0.5f))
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
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = Color(0xFF0D3B66),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color(0xFFF4D06F),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "💳 Party Credit & Cash Accounts (খাতা)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0D3B66)
                                )
                                Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                                    color = Color(0xFF2E7D32)
                                ) {
                                    Text(
                                        text = "INDIAN BANK QR",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Party-wise Ledger • AI Audit & Reminders • 7435557693@indianbk (HEALTH CARE)",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF1B5E20)
                            )
                        }
                    }
                    Button(
                        onClick = { showPartyAccountHub = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D3B66))
                    ) {
                        Text("Accounts", color = Color(0xFFF4D06F), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                border = androidx.compose.foundation.BorderStroke(1.2.dp, Color(0xFF3B82F6).copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = androidx.compose.foundation.shape.CircleShape,
                                color = Color(0xFF1E3A8A),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AssignmentReturn,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Credit Note & Debit Note Hub",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E3A8A)
                                    )
                                    Surface(
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                                        color = Color(0xFF16A34A)
                                    ) {
                                        Text(
                                            text = "7-DAY POLICY",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Bill No, Date, Batch & Expiry • Purchase & Sale Notes • WhatsApp PDF",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF1E40AF)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showSaleReturnDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A8A))
                        ) {
                            Icon(Icons.Default.SwapHorizontalCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sale Note (7-Day)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { showPurchaseReturnDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFDC2626))
                        ) {
                            Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Purchase Note", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                onClick = { showBarcodeScanner = true }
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
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "📷 Universal AI Barcode Scanner",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "Scan any product barcode/pack for 100% full auto-details",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Button(
                        onClick = { showBarcodeScanner = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                    ) {
                        Text("Scan", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                onClick = { showCreateInvoiceDialog = true }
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
                            shape = androidx.compose.foundation.shape.CircleShape,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "🧾 M/S HEALTH CARE GST Invoicing",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Create & Print authentic GST Wholesale Sale bills",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                    Button(
                        onClick = { showCreateInvoiceDialog = true },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)
                    ) {
                        Text("New Bill", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DashboardCard(title = "Today's Sales", value = "₹${String.format("%.2f", totalSales ?: 0.0)}", modifier = Modifier.weight(1f))
                DashboardCard(title = "Today's Purchase", value = "₹0.00", modifier = Modifier.weight(1f)) // Placeholder
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DashboardCard(title = "Outstanding", value = "₹${String.format("%.2f", totalOutstanding ?: 0.0)}", modifier = Modifier.weight(1f))
                DashboardCard(title = "Stock Value", value = "₹${String.format("%.2f", stockValue ?: 0.0)}", modifier = Modifier.weight(1f))
            }
        }
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Stock & Expiry Alerts", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Firestore Low Stock & Expiry Tracking", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(
                    onClick = { showLowStockAlertHub = true },
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Alert Hub", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = "Warning", tint = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "${lowStockMedicines.size} items are below threshold.",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        
        items(lowStockMedicines) { med ->
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = med.name, fontWeight = FontWeight.SemiBold)
                    Text(text = "Stock: ${med.stockQty}", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = "Warning", tint = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = "${nearExpiryMedicines.size} items are near expiry (30 days).",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        
        items(nearExpiryMedicines) { med ->
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = med.name, fontWeight = FontWeight.SemiBold)
                    Text(text = "Exp: ${med.expiry}", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showSmartPurchaseEntry) {
        SmartAiPurchaseEntryDialog(
            viewModel = viewModel,
            onDismiss = { showSmartPurchaseEntry = false }
        )
    }

    if (showLowStockAlertHub) {
        FirestoreLowStockAlertHubDialog(
            viewModel = viewModel,
            onDismiss = { showLowStockAlertHub = false }
        )
    }

    if (showExpiryHubDialog) {
        PharmacyExpiryAlertHubDialog(
            viewModel = viewModel,
            onDismiss = { showExpiryHubDialog = false },
            onInitiateSupplierReturn = { medicine ->
                showExpiryHubDialog = false
                showPurchaseReturnDialog = true
            }
        )
    }

    if (showPurchaseReturnDialog) {
        PurchaseReturnDialog(
            viewModel = viewModel,
            onDismiss = { showPurchaseReturnDialog = false }
        )
    }

    if (showSaleReturnDialog) {
        SaleReturnDialog(
            viewModel = viewModel,
            onDismiss = { showSaleReturnDialog = false }
        )
    }

    if (showBackgroundSyncDialog) {
        BackgroundCloudSyncManagerDialog(
            viewModel = viewModel,
            onDismiss = { showBackgroundSyncDialog = false }
        )
    }

    if (showGstReportHub) {
        MonthlyGstReportHubDialog(
            viewModel = viewModel,
            onDismiss = { showGstReportHub = false }
        )
    }

    if (showBarcodeScanner) {
        UniversalBarcodeScannerDialog(
            viewModel = viewModel,
            title = "AI Barcode & Product Scanner",
            onDismiss = { showBarcodeScanner = false }
        )
    }

    if (showDedicatedBarcodePurchaseScanner) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showDedicatedBarcodePurchaseScanner = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            DedicatedBarcodeScannerScreen(
                viewModel = viewModel,
                onNavigateBack = { showDedicatedBarcodePurchaseScanner = false }
            )
        }
    }

    if (showSupplierCrmHub) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showSupplierCrmHub = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            SupplierCrmScreen(
                viewModel = viewModel,
                onNavigateBack = { showSupplierCrmHub = false }
            )
        }
    }

    if (showPartyAccountHub) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showPartyAccountHub = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            PartyAccountStructureScreen(
                viewModel = viewModel,
                onNavigateBack = { showPartyAccountHub = false }
            )
        }
    }

    if (showAdvanceOrderBookHub) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showAdvanceOrderBookHub = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AdvancePartyOrderScreen(
                viewModel = viewModel
            )
        }
    }

    if (showIndianBankQrQuickDialog) {
        com.example.ui.components.IndianBankQrPaymentDialog(
            partyName = "HEALTH CARE Direct Collection",
            initialAmount = 0.0,
            onDismiss = { showIndianBankQrQuickDialog = false }
        )
    }

    if (showBatchQrScanner) {
        BatchQrMedicineScannerDialog(
            viewModel = viewModel,
            onDismiss = { showBatchQrScanner = false }
        )
    }

    if (showAdminPanelDialog) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showAdminPanelDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
        ) {
            AdminPanelScreen(
                viewModel = viewModel,
                onNavigateBack = { showAdminPanelDialog = false }
            )
        }
    }

    if (showCreateInvoiceDialog) {
        CreateGstInvoiceDialog(
            viewModel = viewModel,
            onDismiss = { showCreateInvoiceDialog = false },
            onInvoiceCreated = { model ->
                showCreateInvoiceDialog = false
                previewInvoiceModel = model
            }
        )
    }

    if (showPrivacyPolicyDialog) {
        PrivacyPolicyDialog(
            onDismiss = { showPrivacyPolicyDialog = false }
        )
    }

    previewInvoiceModel?.let { model ->
        GstInvoicePreviewDialog(
            model = model,
            onDismiss = { previewInvoiceModel = null }
        )
    }
}

@Composable
fun DashboardCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
