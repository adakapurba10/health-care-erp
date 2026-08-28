package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.Medicine
import com.example.data.models.*
import com.example.ui.MainViewModel
import com.example.ui.components.EnterpriseBrandHeader
import com.example.ui.components.EnterpriseKpiCard
import com.example.ui.theme.*
import java.io.ByteArrayOutputStream
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(viewModel: MainViewModel) {
    val medicines by viewModel.medicines.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessingBill.collectAsStateWithLifecycle()
    val pendingInvoice by viewModel.pendingInvoice.collectAsStateWithLifecycle()
    
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedMedicineForEdit by remember { mutableStateOf<Medicine?>(null) }
    var showUniversalBarcodeScanner by remember { mutableStateOf(false) }
    var showDedicatedBarcodePurchaseScanner by remember { mutableStateOf(false) }
    var showBatchQrScanner by remember { mutableStateOf(false) }
    var showSmartPurchaseEntry by remember { mutableStateOf(false) }
    var showInvoiceCamera by remember { mutableStateOf(false) }
    var showPackCameraForAdd by remember { mutableStateOf(false) }
    var showPackCameraForEdit by remember { mutableStateOf(false) }
    var isPackScanningDialog by remember { mutableStateOf(false) }
    var showPurchaseReturnDialog by remember { mutableStateOf(false) }
    var showSaleReturnDialog by remember { mutableStateOf(false) }
    var showFirestoreLowStockHub by remember { mutableStateOf(false) }
    var showExpiryAlertHub by remember { mutableStateOf(false) }
    var showAutomatedReorderHub by remember { mutableStateOf(false) }
    val cloudLowStockMedicines by viewModel.cloudLowStockMedicines.collectAsStateWithLifecycle()
    val lowStockThreshold by viewModel.lowStockThreshold.collectAsStateWithLifecycle()
    val expiryScanReport by viewModel.expiryScanReport.collectAsStateWithLifecycle()
    
    var medicineSearchQuery by remember { mutableStateOf("") }
    var isSyncingMasterCatalog by remember { mutableStateOf(false) }

    val filteredMedicines = remember(medicines, medicineSearchQuery) {
        if (medicineSearchQuery.isBlank()) medicines
        else medicines.filter {
            it.name.contains(medicineSearchQuery, ignoreCase = true) ||
            it.manufacturer.contains(medicineSearchQuery, ignoreCase = true) ||
            it.composition.contains(medicineSearchQuery, ignoreCase = true) ||
            it.batch.contains(medicineSearchQuery, ignoreCase = true)
        }
    }
    
    val context = LocalContext.current
    val speechRecognizerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                viewModel.processDictatedStock(spokenText) {
                    Toast.makeText(context, "Stock Added via Voice", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    
    val pickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            val mimeType = context.contentResolver.getType(it) ?: "application/pdf"
            val inputStream: InputStream? = context.contentResolver.openInputStream(it)
            
            if (mimeType.startsWith("image/")) {
                val bitmap = BitmapFactory.decodeStream(inputStream)
                if (bitmap != null) {
                    val outputStream = ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
                    val base64Image = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                    viewModel.uploadPurchaseBill(base64Image, "image/jpeg")
                }
            } else {
                val bytes = inputStream?.readBytes() ?: return@let
                val base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP)
                viewModel.uploadPurchaseBill(base64Data, "application/pdf")
            }
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add Medicine")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                EnterpriseBrandHeader(
                    title = "WAREHOUSE INVENTORY (FEFO)",
                    subtitle = "M/S HEALTH CARE Medicine Stock & Batch Control",
                    routeInfo = "Achipur • Budge Budge • 24 Pgs (S)",
                    actions = {
                        Button(
                            onClick = { showSmartPurchaseEntry = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("AI Purchase", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        Button(
                            onClick = { showDedicatedBarcodePurchaseScanner = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Barcode Inward", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                )
            }

            // Summary Metric Cards
            item {
                val totalStockUnits = medicines.sumOf { it.stockQty }
                val totalValuation = medicines.sumOf { (it.stockQty * it.purchaseRate) }
                val lowCount = cloudLowStockMedicines.size.coerceAtLeast(medicines.count { it.stockQty <= lowStockThreshold })

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EnterpriseKpiCard(
                        title = "TOTAL ITEMS",
                        value = "${medicines.size} Meds",
                        subtitle = "$totalStockUnits Units in Stock",
                        badgeText = "FEFO",
                        icon = Icons.Default.Inventory2,
                        accentColor = BrandPrimary,
                        modifier = Modifier.weight(1f)
                    )

                    EnterpriseKpiCard(
                        title = "STOCK VALUE",
                        value = "₹${String.format(java.util.Locale.US, "%.2f", totalValuation)}",
                        subtitle = "Purchase Valuation",
                        badgeText = "VALUATION",
                        icon = Icons.Default.AccountBalanceWallet,
                        accentColor = Color(0xFF0284C7),
                        modifier = Modifier.weight(1f)
                    )

                    EnterpriseKpiCard(
                        title = "LOW STOCK",
                        value = "$lowCount Items",
                        subtitle = "Reorder Needed",
                        badgeText = if (lowCount > 0) "ALERT" else "OK",
                        icon = Icons.Default.WarningAmber,
                        accentColor = if (lowCount > 0) StatusError else StatusSuccess,
                        modifier = Modifier.weight(1f),
                        onClick = { showFirestoreLowStockHub = true }
                    )
                }
            }

            item {
                // Smart AI Purchase Entry Hero Card & Action
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showSmartPurchaseEntry = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(42.dp)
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
                                    text = "Camera OCR • Multi-Item • Batch & Schemes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = { showSmartPurchaseEntry = true },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Open", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Dedicated Medicine Company Barcode Direct Purchase Inward Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showDedicatedBarcodePurchaseScanner = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF2E7D32).copy(alpha = 0.5f))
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
                                shape = CircleShape,
                                color = Color(0xFF2E7D32),
                                modifier = Modifier.size(42.dp)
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
                                        text = "📷 Barcode Direct Purchase Entry",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1B5E20)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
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
                                    text = "Scan Medicine Company Barcode • Auto-Fill Details • Instant Stock Inward",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF2E7D32).copy(alpha = 0.85f)
                                )
                            }
                        }
                        Button(
                            onClick = { showDedicatedBarcodePurchaseScanner = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                        ) {
                            Text("Scan Now", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // BATCH PROCESSING TOOL: MULTI-QR SUCCESSION SCANNER (BATCH & EXPIRY UPDATER)
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showBatchQrScanner = true },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF0284C7).copy(alpha = 0.6f))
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
                                shape = CircleShape,
                                color = Color(0xFF0284C7),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterFrames,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "⚡ Batch QR Medicine Scanner",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0369A1)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFF0284C7)
                                    ) {
                                        Text(
                                            text = "SUCCESSION",
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Scan multiple medicine QR codes in succession • Bulk update Batch & Expiry",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF0369A1).copy(alpha = 0.85f)
                                )
                            }
                        }
                        Button(
                            onClick = { showBatchQrScanner = true },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                        ) {
                            Text("Open Batch", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { showUniversalBarcodeScanner = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("📷 Scan Barcode / Pack (AI Full Details)", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showInvoiceCamera = true },
                        modifier = Modifier.weight(1f),
                        enabled = !isProcessing
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isProcessing) "Parsing..." else "Scan Bill")
                    }
                    Button(
                        onClick = { pickerLauncher.launch("*/*") },
                        modifier = Modifier.weight(1f),
                        enabled = !isProcessing
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Doc/Img")
                    }
                    IconButton(
                        onClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Dictate Stock Entry...")
                            }
                            speechRecognizerLauncher.launch(intent)
                        },
                        colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        enabled = !isProcessing
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Dictate Stock")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                // Purchase Return, Sale Return, Expiry Hub & Cloud Low Stock Alert Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { showPurchaseReturnDialog = true },
                        modifier = Modifier.weight(0.9f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Pur Note", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    OutlinedButton(
                        onClick = { showSaleReturnDialog = true },
                        modifier = Modifier.weight(0.9f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF1E3A8A)),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.SwapHorizontalCircle, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Sale Note", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }

                    val atRiskCount = expiryScanReport?.totalAtRiskCount ?: 0
                    Button(
                        onClick = { showExpiryAlertHub = true },
                        modifier = Modifier.weight(1.1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (atRiskCount > 0) Color(0xFFD32F2F) else MaterialTheme.colorScheme.tertiary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.HourglassBottom, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            if (atRiskCount > 0) "Expiry ($atRiskCount)" else "Expiry Hub",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }

                    Button(
                        onClick = { showFirestoreLowStockHub = true },
                        modifier = Modifier.weight(1.1f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            if (cloudLowStockMedicines.isNotEmpty()) "Stock (${cloudLowStockMedicines.size})" else "Stock Alert",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Wholesaler Reorder Hub Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAutomatedReorderHub = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF0F9FF)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(22.dp))
                            Column {
                                Text("⚡ Wholesaler Auto-Reorder Hub", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0369A1))
                                Text("Link low stock to purchase bills & send WhatsApp PO", fontSize = 11.sp, color = Color(0xFF0369A1).copy(alpha = 0.8f))
                            }
                        }
                        Button(
                            onClick = { showAutomatedReorderHub = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Reorder", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Master Pharmaceutical Database Sync Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.4f))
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
                            Icon(Icons.Default.MedicalServices, contentDescription = null, tint = Color(0xFF2563EB), modifier = Modifier.size(26.dp))
                            Column {
                                Text(
                                    text = "📚 Inbuilt Pharma Master (120+ PDF & India Catalog)",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = Color(0xFF1E40AF)
                                )
                                Text(
                                    text = "Ready-made MRP, Wholesale rate, Batch, Expiry & GST for fast billing without typing",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF1E40AF).copy(alpha = 0.8f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = {
                                isSyncingMasterCatalog = true
                                viewModel.seedAllMasterMedicinesIntoStock { count ->
                                    isSyncingMasterCatalog = false
                                    Toast.makeText(context, "Added $count new master medicines to live inventory! ✅", Toast.LENGTH_LONG).show()
                                }
                            },
                            enabled = !isSyncingMasterCatalog,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.DownloadDone, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isSyncingMasterCatalog) "Syncing..." else "Inbuild All", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Live Search Field
                OutlinedTextField(
                    value = medicineSearchQuery,
                    onValueChange = { medicineSearchQuery = it },
                    placeholder = { Text("Search medicine name, salt, manufacturer, batch...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (medicineSearchQuery.isNotBlank()) {
                            IconButton(onClick = { medicineSearchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))
            }

            items(filteredMedicines) { medicine ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedMedicineForEdit = medicine }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(text = medicine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { selectedMedicineForEdit = medicine }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit Medicine", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (medicine.barcode.isNotBlank()) {
                            Text(text = "Barcode / EAN: ${medicine.barcode}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                        if (medicine.composition.isNotBlank()) {
                            Text(text = "Salt: ${medicine.composition}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(text = "Mfg: ${medicine.manufacturer} | Batch: ${medicine.batch}", style = MaterialTheme.typography.bodyMedium)
                        Text(text = "Expiry: ${medicine.expiry} | MRP: ₹${medicine.mrp}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(text = "Stock: ${medicine.stockQty}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(text = "W.Rate: ₹${medicine.wholesaleRate}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (filteredMedicines.isEmpty()) {
                item {
                    Text(
                        if (medicineSearchQuery.isBlank()) "No medicines found. Tap '+' or 'Inbuild All' to load stock."
                        else "No medicines matching '$medicineSearchQuery'. Tap 'Inbuild All' or '+' to add.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var manufacturer by remember { mutableStateOf("") }
        var batch by remember { mutableStateOf("") }
        var expiry by remember { mutableStateOf("") }
        var mrp by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("") }
        var rate by remember { mutableStateOf("") }
        var composition by remember { mutableStateOf("") }

        val masterSuggestions = remember(name) {
            if (name.length >= 2) {
                com.example.data.models.MasterMedicineCatalog.searchMasterMedicines(name).take(4)
            } else emptyList()
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Medicine to Stock") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showPackCameraForAdd = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("📷 Scan Pack (Auto-Fill MRP/Exp/Batch)")
                    }

                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name") }, modifier = Modifier.fillMaxWidth())

                    // Master Catalog Auto-Suggestions
                    if (masterSuggestions.isNotEmpty()) {
                        Text("⚡ Suggested from Master Database:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            masterSuggestions.take(2).forEach { suggestion ->
                                SuggestionChip(
                                    onClick = {
                                        name = suggestion.name
                                        manufacturer = suggestion.manufacturer
                                        batch = suggestion.defaultBatch.ifBlank { "BAT" + (100..999).random() }
                                        expiry = suggestion.defaultExpiry
                                        mrp = suggestion.standardMrp.toString()
                                        rate = suggestion.wholesaleRate.toString()
                                        composition = suggestion.genericName
                                        if (qty.isBlank()) qty = "50"
                                    },
                                    label = { Text(suggestion.name, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(value = manufacturer, onValueChange = { manufacturer = it }, label = { Text("Manufacturer") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch No") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = expiry, onValueChange = { expiry = it }, label = { Text("Expiry (MM/yyyy)") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = mrp, onValueChange = { mrp = it }, label = { Text("MRP (₹)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = rate, onValueChange = { rate = it }, label = { Text("W. Rate (₹)") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Stock Quantity") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val rateVal = rate.toDoubleOrNull() ?: 0.0
                    val mrpVal = mrp.toDoubleOrNull() ?: (rateVal * 1.2)
                    viewModel.addMedicine(
                        name = name.ifBlank { "Unnamed Medicine" },
                        manufacturer = manufacturer,
                        batch = batch,
                        expiry = expiry.ifBlank { "12/2027" },
                        purchaseRate = rateVal,
                        wholesaleRate = rateVal,
                        mrp = mrpVal,
                        stockQty = qty.toIntOrNull() ?: 0
                    )
                    showAddDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )

        if (showPackCameraForAdd) {
            CameraView(
                title = "Scan Medicine Strip / Box",
                hintText = "Point camera at the printed pack details (MRP, EXP, Batch No.)",
                onImageCaptured = { base64 ->
                    showPackCameraForAdd = false
                    isPackScanningDialog = true
                    viewModel.scanProductPack(
                        base64Image = base64,
                        onSuccess = { pack ->
                            isPackScanningDialog = false
                            if (pack.name.isNotBlank()) name = pack.name
                            if (pack.manufacturer.isNotBlank()) manufacturer = pack.manufacturer
                            if (pack.batch.isNotBlank()) batch = pack.batch
                            if (pack.expiry.isNotBlank()) expiry = pack.expiry
                            if (pack.mrp > 0.0) {
                                mrp = pack.mrp.toString()
                                if (rate.isBlank()) {
                                    rate = String.format("%.2f", pack.mrp * 0.8)
                                }
                            }
                            Toast.makeText(context, "Scanned: MRP ₹${pack.mrp}, Batch ${pack.batch}, Exp ${pack.expiry}", Toast.LENGTH_SHORT).show()
                        },
                        onError = { err ->
                            isPackScanningDialog = false
                            Toast.makeText(context, "Scan error: $err", Toast.LENGTH_SHORT).show()
                        }
                    )
                },
                onError = {
                    showPackCameraForAdd = false
                    Toast.makeText(context, "Camera error: ${it.message}", Toast.LENGTH_SHORT).show()
                },
                onClose = { showPackCameraForAdd = false }
            )
        }
    }

    selectedMedicineForEdit?.let { med ->
        var editName by remember { mutableStateOf(med.name) }
        var editManufacturer by remember { mutableStateOf(med.manufacturer) }
        var editBatch by remember { mutableStateOf(med.batch) }
        var editExpiry by remember { mutableStateOf(med.expiry) }
        var editMrp by remember { mutableStateOf(med.mrp.toString()) }
        var editRate by remember { mutableStateOf(med.wholesaleRate.toString()) }
        var editQty by remember { mutableStateOf(med.stockQty.toString()) }

        AlertDialog(
            onDismissRequest = { selectedMedicineForEdit = null },
            title = { Text("Edit / Correct Medicine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { showPackCameraForEdit = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("📷 Scan Pack to Fix MRP / Exp / Batch")
                    }

                    OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Product Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editManufacturer, onValueChange = { editManufacturer = it }, label = { Text("Manufacturer") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = editBatch, onValueChange = { editBatch = it }, label = { Text("Batch No") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = editExpiry, onValueChange = { editExpiry = it }, label = { Text("Expiry (MM/yyyy)") }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = editMrp, onValueChange = { editMrp = it }, label = { Text("MRP (₹)") }, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = editRate, onValueChange = { editRate = it }, label = { Text("W. Rate (₹)") }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = editQty, onValueChange = { editQty = it }, label = { Text("Stock Quantity") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val updated = med.copy(
                        name = editName,
                        manufacturer = editManufacturer,
                        batch = editBatch,
                        expiry = editExpiry,
                        mrp = editMrp.toDoubleOrNull() ?: med.mrp,
                        wholesaleRate = editRate.toDoubleOrNull() ?: med.wholesaleRate,
                        stockQty = editQty.toIntOrNull() ?: med.stockQty
                    )
                    viewModel.updateMedicine(updated)
                    selectedMedicineForEdit = null
                    Toast.makeText(context, "Medicine updated!", Toast.LENGTH_SHORT).show()
                }) {
                    Text("Update")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedMedicineForEdit = null }) { Text("Cancel") }
            }
        )

        if (showPackCameraForEdit) {
            CameraView(
                title = "Scan Pack: $editName",
                hintText = "Point camera at medicine packaging (MRP, Expiry & Batch)",
                onImageCaptured = { base64 ->
                    showPackCameraForEdit = false
                    isPackScanningDialog = true
                    viewModel.scanProductPack(
                        base64Image = base64,
                        onSuccess = { pack ->
                            isPackScanningDialog = false
                            if (pack.name.isNotBlank()) editName = pack.name
                            if (pack.manufacturer.isNotBlank()) editManufacturer = pack.manufacturer
                            if (pack.batch.isNotBlank()) editBatch = pack.batch
                            if (pack.expiry.isNotBlank()) editExpiry = pack.expiry
                            if (pack.mrp > 0.0) editMrp = pack.mrp.toString()
                            Toast.makeText(context, "Updated from Pack: MRP ₹${pack.mrp}, Batch ${pack.batch}, Exp ${pack.expiry}", Toast.LENGTH_LONG).show()
                        },
                        onError = { err ->
                            isPackScanningDialog = false
                            Toast.makeText(context, "Scan error: $err", Toast.LENGTH_SHORT).show()
                        }
                    )
                },
                onError = {
                    showPackCameraForEdit = false
                    Toast.makeText(context, "Camera error: ${it.message}", Toast.LENGTH_SHORT).show()
                },
                onClose = { showPackCameraForEdit = false }
            )
        }
    }

    if (showInvoiceCamera) {
        CameraView(
            title = "Capture Purchase Bill",
            hintText = "Hold invoice flat in good lighting to scan all items",
            onImageCaptured = { base64 ->
                viewModel.uploadPurchaseBill(base64)
            },
            onError = { e ->
                Toast.makeText(context, "Camera error: ${e.message}", Toast.LENGTH_SHORT).show()
            },
            onClose = { showInvoiceCamera = false }
        )
    }

    pendingInvoice?.let { invoice ->
        VerificationDialog(
            initialInvoice = invoice,
            viewModel = viewModel,
            onConfirm = { verifiedInvoice ->
                viewModel.confirmPurchaseBill(verifiedInvoice)
                Toast.makeText(context, "Purchase bill confirmed and stock added!", Toast.LENGTH_SHORT).show()
            },
            onDismiss = {
                viewModel.discardPurchaseBill()
            }
        )
    }

    if (showUniversalBarcodeScanner) {
        UniversalBarcodeScannerDialog(
            viewModel = viewModel,
            title = "Inventory Barcode Scanner",
            onDismiss = { showUniversalBarcodeScanner = false }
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

    if (showSmartPurchaseEntry) {
        SmartAiPurchaseEntryDialog(
            viewModel = viewModel,
            onDismiss = { showSmartPurchaseEntry = false }
        )
    }

    if (showFirestoreLowStockHub) {
        FirestoreLowStockAlertHubDialog(
            viewModel = viewModel,
            onDismiss = { showFirestoreLowStockHub = false }
        )
    }

    if (showBatchQrScanner) {
        BatchQrMedicineScannerDialog(
            viewModel = viewModel,
            onDismiss = { showBatchQrScanner = false }
        )
    }

    if (showExpiryAlertHub) {
        PharmacyExpiryAlertHubDialog(
            viewModel = viewModel,
            onDismiss = { showExpiryAlertHub = false },
            onInitiateSupplierReturn = { medicine ->
                showExpiryAlertHub = false
                showPurchaseReturnDialog = true
            }
        )
    }

    if (showAutomatedReorderHub) {
        AutomatedReorderHubDialog(
            viewModel = viewModel,
            onDismiss = { showAutomatedReorderHub = false }
        )
    }
}
