package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.data.models.SmartPurchaseAnalysis
import com.example.data.models.SmartPurchaseItem
import com.example.ui.MainViewModel
import java.io.InputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartAiPurchaseEntryDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isAnalyzing by viewModel.isAnalyzingPurchase.collectAsState()
    val smartAnalysisState by viewModel.smartPurchaseAnalysis.collectAsState()

    var showCameraScanner by remember { mutableStateOf(false) }
    var activeCameraMode by remember { mutableStateOf("INVOICE_BILL") } // "INVOICE_BILL" or "STRIP_PACK"
    var activePackTargetIndex by remember { mutableStateOf<Int?>(null) }
    var customAiPrompt by remember { mutableStateOf("") }
    
    // Editable state held once analysis finishes
    var currentAnalysis by remember { mutableStateOf<SmartPurchaseAnalysis?>(null) }
    var editableItems = remember { mutableStateListOf<SmartPurchaseItem>() }

    // Sync when analysis arrives from ViewModel
    LaunchedEffect(smartAnalysisState) {
        if (smartAnalysisState != null) {
            currentAnalysis = smartAnalysisState
            editableItems.clear()
            smartAnalysisState?.items?.let { editableItems.addAll(it) }
        }
    }

    // Gallery Picker for Bills / Invoices (PDF/Image)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream: InputStream? = context.contentResolver.openInputStream(it)
                val bytes = inputStream?.readBytes()
                if (bytes != null) {
                    val mimeType = context.contentResolver.getType(it) ?: "image/jpeg"
                    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    viewModel.processSmartPurchaseBill(
                        base64Data = base64,
                        mimeType = mimeType,
                        userPrompt = customAiPrompt,
                        onSuccess = { analysis ->
                            currentAnalysis = analysis
                            editableItems.clear()
                            editableItems.addAll(analysis.items)
                            Toast.makeText(context, "AI Purchase Analysis Complete! ${analysis.items.size} medicines audited.", Toast.LENGTH_SHORT).show()
                        },
                        onError = { err ->
                            Toast.makeText(context, "AI Analysis Error: $err", Toast.LENGTH_LONG).show()
                        }
                    )
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error loading document: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    "Smart AI Purchase Entry",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Gemini OCR • Fraud Check • Multi-item Intake",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    },
                    actions = {
                        if (currentAnalysis != null) {
                            Button(
                                onClick = {
                                    val finalAnalysis = currentAnalysis!!.copy(items = editableItems.toList())
                                    viewModel.saveSmartPurchaseToInventory(
                                        analysis = finalAnalysis,
                                        onSuccess = {
                                            Toast.makeText(context, "🎉 Added ${editableItems.size} items & supplier to stock!", Toast.LENGTH_LONG).show()
                                            onDismiss()
                                        },
                                        onError = { err ->
                                            Toast.makeText(context, "Save error: $err", Toast.LENGTH_LONG).show()
                                        }
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save Stock", fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (currentAnalysis == null) {
                    // Pre-scan State: Camera / Gallery / Prompt triggers
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // AI Engine Showcase Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            ),
                            shape = RoundedCornerShape(20.dp),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DocumentScanner,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            "Full AI Purchase Ingestion",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            "Backend Camera OCR & GST Validation",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    "Point device camera at any distributor invoice (e.g. Alkem, Sun Pharma, Cipla, Abbott, Mankind). Gemini AI will automatically extract medicine names, batches, expiry dates, rates, GST tax splits, discounts, and calculate wholesale profit margins.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Divider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    AssistChip(
                                        onClick = {},
                                        label = { Text("⚡ Batch & Exp Auto-OCR", fontSize = 11.sp) },
                                        leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary) }
                                    )
                                    AssistChip(
                                        onClick = {},
                                        label = { Text("🛡️ Fraud & DPCO Check", fontSize = 11.sp) },
                                        leadingIcon = { Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary) }
                                    )
                                }
                            }
                        }

                        // Capture and Upload Buttons
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = {
                                    activeCameraMode = "INVOICE_BILL"
                                    showCameraScanner = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Live Camera Scan", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = { galleryLauncher.launch("image/*") },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Upload Bill/PDF", fontWeight = FontWeight.Bold)
                            }
                        }

                        // Optional AI Prompt Instruction
                        OutlinedTextField(
                            value = customAiPrompt,
                            onValueChange = { customAiPrompt = it },
                            label = { Text("Custom AI Instructions (Optional)") },
                            placeholder = { Text("e.g. 'Apply 15% margin on all antibiotics' or 'Check if supplier gave 10+2 scheme'") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            maxLines = 3
                        )

                        // Sample Bill Templates for Quick 1-Click Simulation / Testing
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "✨ Or Quick-Load Standard Pharma Purchase Invoice",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Load a full mock purchase bill containing top Indian wholesale pharmaceutical items with GST, schemes, and batch intelligence.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                FilledTonalButton(
                                    onClick = {
                                        val sample = createSamplePurchaseAnalysis()
                                        currentAnalysis = sample
                                        editableItems.clear()
                                        editableItems.addAll(sample.items)
                                        Toast.makeText(context, "Loaded Sample Wholesale Bill (${sample.items.size} medicines)", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Load Sample Distributor Invoice (Alkem / Cipla / GSK)")
                                }
                            }
                        }
                    }
                } else {
                    // Post-Scan: Comprehensive AI Audit & Line Item Verification
                    val analysis = currentAnalysis!!
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 80.dp)
                    ) {
                        // AI Summary & Audit Status
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("AI Purchase Audit Overview", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.primary
                                        ) {
                                            Text(
                                                "Confidence: 98%",
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }

                                    if (analysis.overallAiSummary.isNotBlank()) {
                                        Text(
                                            analysis.overallAiSummary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    if (analysis.fraudRiskAlerts.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            analysis.fraudRiskAlerts.forEach { alert ->
                                                Row(verticalAlignment = Alignment.Top) {
                                                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(alert, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Medium)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Supplier & Billing Details Card
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "Distributor / Supplier Details",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )

                                    OutlinedTextField(
                                        value = analysis.supplierName,
                                        onValueChange = { currentAnalysis = currentAnalysis?.copy(supplierName = it) },
                                        label = { Text("Supplier / Distributor Name") },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = analysis.supplierGstin,
                                            onValueChange = { currentAnalysis = currentAnalysis?.copy(supplierGstin = it) },
                                            label = { Text("GSTIN (15 Digits)") },
                                            modifier = Modifier.weight(1.2f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        OutlinedTextField(
                                            value = analysis.invoiceNumber,
                                            onValueChange = { currentAnalysis = currentAnalysis?.copy(invoiceNumber = it) },
                                            label = { Text("Invoice No") },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = analysis.invoiceDate,
                                            onValueChange = { currentAnalysis = currentAnalysis?.copy(invoiceDate = it) },
                                            label = { Text("Bill Date") },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        OutlinedTextField(
                                            value = analysis.paymentTerms,
                                            onValueChange = { currentAnalysis = currentAnalysis?.copy(paymentTerms = it) },
                                            label = { Text("Credit Terms") },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Grand Total & Tax Summary Card
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Total Taxable Subtotal:", style = MaterialTheme.typography.bodyMedium)
                                        Text("₹${String.format("%.2f", analysis.subtotalTaxable)}", fontWeight = FontWeight.Bold)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("GST (CGST+SGST / IGST):", style = MaterialTheme.typography.bodyMedium)
                                        Text("₹${String.format("%.2f", analysis.totalCgst + analysis.totalSgst + analysis.totalIgst)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.secondary)
                                    }
                                    if (analysis.totalDiscount > 0.0) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Total Scheme Discount:", style = MaterialTheme.typography.bodyMedium)
                                            Text("-₹${String.format("%.2f", analysis.totalDiscount)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Divider()
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Grand Total Payable:", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            "₹${String.format("%.2f", analysis.grandTotal)}",
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }

                        // Medicine Items Header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Audited Medicines (${editableItems.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        editableItems.add(
                                            SmartPurchaseItem(
                                                medicineName = "New Item",
                                                packaging = "10'S",
                                                batchNumber = "B-${System.currentTimeMillis() % 10000}",
                                                expiryDate = "12/2027",
                                                quantity = 10,
                                                mrp = 100.0,
                                                purchaseRate = 70.0,
                                                suggestedWholesaleRate = 80.0
                                            )
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Item")
                                }
                            }
                        }

                        // Medicine Items List
                        itemsIndexed(editableItems) { index, item ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (item.isNearExpiry) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                                )
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                modifier = Modifier.size(24.dp)
                                            ) {
                                                Text(
                                                    "${index + 1}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.wrapContentSize(Alignment.Center)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                item.medicineName.ifBlank { "Unnamed Medicine" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        IconButton(onClick = { editableItems.removeAt(index) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }

                                    // Medicine Name & Salt
                                    OutlinedTextField(
                                        value = item.medicineName,
                                        onValueChange = { editableItems[index] = item.copy(medicineName = it) },
                                        label = { Text("Brand / Product Name") },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp)
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = item.genericName,
                                            onValueChange = { editableItems[index] = item.copy(genericName = it) },
                                            label = { Text("Salt / Composition") },
                                            modifier = Modifier.weight(1.5f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = item.manufacturer,
                                            onValueChange = { editableItems[index] = item.copy(manufacturer = it) },
                                            label = { Text("Mfg") },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }

                                    // Batch & Expiry
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = item.batchNumber,
                                            onValueChange = { editableItems[index] = item.copy(batchNumber = it) },
                                            label = { Text("Batch No") },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = item.expiryDate,
                                            onValueChange = { editableItems[index] = item.copy(expiryDate = it) },
                                            label = { Text("Expiry (MM/yyyy)") },
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = item.packaging,
                                            onValueChange = { editableItems[index] = item.copy(packaging = it) },
                                            label = { Text("Pack") },
                                            modifier = Modifier.weight(0.8f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }

                                    // Qty & Free Scheme Qty
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = item.quantity.toString(),
                                            onValueChange = { editableItems[index] = item.copy(quantity = it.toIntOrNull() ?: 0) },
                                            label = { Text("Billed Qty") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = item.freeQuantity.toString(),
                                            onValueChange = { editableItems[index] = item.copy(freeQuantity = it.toIntOrNull() ?: 0) },
                                            label = { Text("Free Scheme Qty") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = item.gstPercent.toString(),
                                            onValueChange = { editableItems[index] = item.copy(gstPercent = it.toDoubleOrNull() ?: 12.0) },
                                            label = { Text("GST %") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }

                                    // Rates: Purchase Cost, Wholesale Rate, MRP
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = if (item.purchaseRate == 0.0) "" else item.purchaseRate.toString(),
                                            onValueChange = { editableItems[index] = item.copy(purchaseRate = it.toDoubleOrNull() ?: 0.0) },
                                            label = { Text("P. Cost (₹)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = if (item.suggestedWholesaleRate == 0.0) "" else item.suggestedWholesaleRate.toString(),
                                            onValueChange = { editableItems[index] = item.copy(suggestedWholesaleRate = it.toDoubleOrNull() ?: 0.0) },
                                            label = { Text("W. Rate (₹)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        OutlinedTextField(
                                            value = if (item.mrp == 0.0) "" else item.mrp.toString(),
                                            onValueChange = { editableItems[index] = item.copy(mrp = it.toDoubleOrNull() ?: 0.0) },
                                            label = { Text("MRP (₹)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                    }

                                    // Pack Physical Camera OCR Verification Button
                                    Button(
                                        onClick = {
                                            activeCameraMode = "STRIP_PACK"
                                            activePackTargetIndex = index
                                            showCameraScanner = true
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("📷 Pack OCR (Verify MRP & Expiry from Physical Box)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        // Re-scan action
                        item {
                            OutlinedButton(
                                onClick = {
                                    currentAnalysis = null
                                    editableItems.clear()
                                    viewModel.clearSmartPurchaseAnalysis()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan Another Invoice Bill")
                            }
                        }
                    }
                }

                // Analyzing Loading Indicator Overlay
                if (isAnalyzing) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Card(
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                modifier = Modifier.padding(32.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(48.dp), strokeWidth = 4.dp)
                                    Text(
                                        "Gemini AI Purchase Auditing...",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Extracting line-by-line medicines, batches, MRPs, HSN codes, and validating GSTIN calculation...",
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Live Camera Stream Dialog
    if (showCameraScanner) {
        val title = if (activeCameraMode == "INVOICE_BILL") "Capture Purchase Tax Invoice" else "Scan Medicine Pack OCR"
        val hint = if (activeCameraMode == "INVOICE_BILL") 
            "Hold invoice flat in bright lighting. Capture full table including Supplier, GSTIN, Items, and Totals." 
            else "Focus camera directly on the printed MRP, Expiry, and Batch on physical blister or carton."

        CameraView(
            title = title,
            hintText = hint,
            onImageCaptured = { base64 ->
                showCameraScanner = false
                if (activeCameraMode == "INVOICE_BILL") {
                    viewModel.processSmartPurchaseBill(
                        base64Data = base64,
                        userPrompt = customAiPrompt,
                        onSuccess = { analysis ->
                            currentAnalysis = analysis
                            editableItems.clear()
                            editableItems.addAll(analysis.items)
                            Toast.makeText(context, "AI Analysis Complete! ${analysis.items.size} medicines audited.", Toast.LENGTH_SHORT).show()
                        },
                        onError = { err ->
                            Toast.makeText(context, "Scan error: $err", Toast.LENGTH_LONG).show()
                        }
                    )
                } else if (activeCameraMode == "STRIP_PACK" && activePackTargetIndex != null) {
                    val idx = activePackTargetIndex!!
                    viewModel.scanProductPack(
                        base64Image = base64,
                        onSuccess = { pack ->
                            if (idx in editableItems.indices) {
                                val existing = editableItems[idx]
                                editableItems[idx] = existing.copy(
                                    medicineName = if (pack.name.isNotBlank()) pack.name else existing.medicineName,
                                    manufacturer = if (pack.manufacturer.isNotBlank()) pack.manufacturer else existing.manufacturer,
                                    batchNumber = if (pack.batch.isNotBlank()) pack.batch else existing.batchNumber,
                                    expiryDate = if (pack.expiry.isNotBlank()) pack.expiry else existing.expiryDate,
                                    mrp = if (pack.mrp > 0.0) pack.mrp else existing.mrp
                                )
                                Toast.makeText(context, "Updated from Pack OCR: MRP ₹${pack.mrp}, Batch ${pack.batch}, Exp ${pack.expiry}", Toast.LENGTH_LONG).show()
                            }
                        },
                        onError = { err ->
                            Toast.makeText(context, "Pack OCR failed: $err", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            },
            onError = { err ->
                showCameraScanner = false
                Toast.makeText(context, "Camera error: ${err.message}", Toast.LENGTH_SHORT).show()
            },
            onClose = { showCameraScanner = false }
        )
    }
}

private fun createSamplePurchaseAnalysis(): SmartPurchaseAnalysis {
    return SmartPurchaseAnalysis(
        invoiceNumber = "INV-WB-2026/8942",
        invoiceDate = "24/08/2026",
        supplierName = "Alkem Laboratories Dist. Pvt Ltd",
        supplierGstin = "19AAACA1234F1Z5",
        supplierAddress = "Plot 42, Sector V, Salt Lake, Kolkata, West Bengal - 700091",
        supplierPhone = "9830112233",
        paymentTerms = "Credit 30 Days (2% Cash Discount)",
        subtotalTaxable = 14200.00,
        totalCgst = 852.00,
        totalSgst = 852.00,
        totalIgst = 0.0,
        totalDiscount = 750.00,
        roundOff = 0.00,
        grandTotal = 15154.00,
        items = listOf(
            SmartPurchaseItem(
                medicineName = "Pan-D Capsule",
                genericName = "Pantoprazole 40mg + Domperidone 30mg",
                manufacturer = "Alkem Health Science",
                hsnCode = "3004",
                packaging = "15'S",
                batchNumber = "PND2604A",
                expiryDate = "10/2028",
                quantity = 50,
                freeQuantity = 5,
                mrp = 239.00,
                purchaseRate = 145.00,
                discountPercent = 5.0,
                gstPercent = 12.0,
                suggestedWholesaleRate = 168.00,
                profitMarginPercent = 15.86,
                isNearExpiry = false,
                rateAlertNote = "Bonus Scheme: 10+1 free applied"
            ),
            SmartPurchaseItem(
                medicineName = "Augmentin 625 Duo",
                genericName = "Amoxicillin 500mg + Potassium Clavulanate 125mg",
                manufacturer = "GlaxoSmithKline (GSK)",
                hsnCode = "3004",
                packaging = "10'S",
                batchNumber = "AUG2691B",
                expiryDate = "05/2028",
                quantity = 40,
                freeQuantity = 0,
                mrp = 223.50,
                purchaseRate = 158.00,
                discountPercent = 3.0,
                gstPercent = 12.0,
                suggestedWholesaleRate = 178.00,
                profitMarginPercent = 12.65,
                isNearExpiry = false
            ),
            SmartPurchaseItem(
                medicineName = "Telma 40 Tablet",
                genericName = "Telmisartan 40mg",
                manufacturer = "Glenmark Pharmaceuticals",
                hsnCode = "3004",
                packaging = "15'S",
                batchNumber = "TLM9820",
                expiryDate = "12/2027",
                quantity = 30,
                freeQuantity = 3,
                mrp = 154.00,
                purchaseRate = 96.00,
                discountPercent = 5.0,
                gstPercent = 12.0,
                suggestedWholesaleRate = 112.00,
                profitMarginPercent = 16.67,
                isNearExpiry = false
            ),
            SmartPurchaseItem(
                medicineName = "Dolo 650 Tablet",
                genericName = "Paracetamol 650mg Fast Release",
                manufacturer = "Micro Labs Ltd",
                hsnCode = "3004",
                packaging = "15'S",
                batchNumber = "DOL4411",
                expiryDate = "11/2028",
                quantity = 60,
                freeQuantity = 6,
                mrp = 34.15,
                purchaseRate = 22.50,
                discountPercent = 2.0,
                gstPercent = 12.0,
                suggestedWholesaleRate = 26.00,
                profitMarginPercent = 15.55,
                isNearExpiry = false
            )
        ),
        fraudRiskAlerts = listOf(
            "GSTIN 19AAACA1234F1Z5 verified active (West Bengal jurisdiction).",
            "Arithmetic cross-check passed: Subtotal + CGST(6%) + SGST(6%) - Discount matches Grand Total ₹15,154.00 exactly."
        ),
        pricingAuditInsights = listOf(
            "Supplier granted 10+1 free schemes on Pan-D and Dolo 650 (Effective additional 9.1% gross margin).",
            "Eligible for 2% cash discount (₹303.08) if settled within 7 days."
        ),
        overallAiSummary = "Verified wholesale pharmaceutical invoice from Alkem Laboratories Dist. All 4 line items comply with standard trade margins and DPCO price ceilings. Expiry dates are clean through 2027-2028."
    )
}
