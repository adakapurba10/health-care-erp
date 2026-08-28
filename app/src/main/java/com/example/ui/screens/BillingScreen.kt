package com.example.ui.screens

import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.example.data.db.Invoice
import com.example.data.db.SaleInvoiceItem
import com.example.ui.MainViewModel
import com.example.util.InvoicePrintModel
import com.example.util.PdfGenerator
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillingScreen(viewModel: MainViewModel) {
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val medicines by viewModel.medicines.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessingBill.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") } // "All", "Signed", "Paid", "Due", "Cash"

    var showCreateInvoiceDialog by remember { mutableStateOf(false) }
    var showVoiceAssistantForBilling by remember { mutableStateOf(false) }
    var showBarcodeScannerForBilling by remember { mutableStateOf(false) }
    var previewInvoiceModel by remember { mutableStateOf<InvoicePrintModel?>(null) }
    var activeInvoiceForPad by remember { mutableStateOf<Invoice?>(null) }
    var activeInvoiceForAiAutomation by remember { mutableStateOf<Pair<Invoice, InvoicePrintModel>?>(null) }
    var showPurchaseReturnDialog by remember { mutableStateOf(false) }
    var showSaleReturnDialog by remember { mutableStateOf(false) }
    var showGstReportHub by remember { mutableStateOf(false) }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                viewModel.processDictatedSale(spokenText) {
                    Toast.makeText(context, "Sale Entry Processed via Voice", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val filteredInvoices = invoices.filter { invoice ->
        val matchesQuery = invoice.retailerName.contains(searchQuery, ignoreCase = true) ||
                invoice.invoiceNo.contains(searchQuery, ignoreCase = true) ||
                invoice.customerPhone.contains(searchQuery, ignoreCase = true)

        val matchesFilter = when (selectedFilter) {
            "Signed" -> invoice.signatureBlob != null && invoice.signatureBlob.isNotEmpty()
            "Paid" -> invoice.status.equals("Paid", ignoreCase = true)
            "Due" -> invoice.status.equals("Due", ignoreCase = true) || invoice.paymentMode.equals("CREDIT", ignoreCase = true)
            "Cash" -> invoice.paymentMode.equals("CASH", ignoreCase = true)
            else -> true
        }
        matchesQuery && matchesFilter
    }

    val totalSalesAmount = invoices.sumOf { it.totalAmount }
    val totalSignedDeliveries = invoices.count { it.signatureBlob != null && it.signatureBlob.isNotEmpty() }
    val totalDueSales = invoices.filter { it.status.equals("Due", ignoreCase = true) || it.paymentMode.equals("CREDIT", ignoreCase = true) }.sumOf { it.totalAmount }

    Scaffold(
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isProcessing) {
                    CircularProgressIndicator(modifier = Modifier.padding(16.dp))
                } else {
                    // Voice Sale entry
                    FloatingActionButton(
                        onClick = { showVoiceAssistantForBilling = true },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice Billing Assistant")
                    }

                    // Create GST Invoice
                    ExtendedFloatingActionButton(
                        onClick = { showCreateInvoiceDialog = true },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        icon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                        text = { Text("New GST Bill", fontWeight = FontWeight.Bold) }
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Screen Header Banner
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "GST Sale Bills",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black
                        )
                        Text(
                            text = "M/S HEALTH CARE Wholesale Invoicing & Dispatch",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = { showSaleReturnDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E3A8A)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.SwapHorizontalCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sale Cr/Dr Note", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        Button(
                            onClick = { showGstReportHub = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.AccountBalance, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("GST Returns", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }

                        FilledTonalButton(
                            onClick = { showPurchaseReturnDialog = true },
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.AssignmentReturn, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Purchase Note", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                        }

                        FilledTonalIconButton(onClick = { showCreateInvoiceDialog = true }) {
                            Icon(Icons.Default.Add, contentDescription = "New Bill")
                        }
                    }
                }
            }

            // Summary Metric Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Total Billing", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                text = "₹${String.format(Locale.US, "%.2f", totalSalesAmount)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text("${invoices.size} Invoices", fontSize = 10.sp, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Signed & Recd", fontSize = 11.sp, color = Color(0xFF1B5E20))
                            Text(
                                text = "$totalSignedDeliveries Bills",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF2E7D32)
                            )
                            Text("Confirmed", fontSize = 10.sp, color = Color(0xFF388E3C))
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Credit Due", fontSize = 11.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                            Text(
                                text = "₹${String.format(Locale.US, "%.2f", totalDueSales)}",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text("Outstanding", fontSize = 10.sp, color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f))
                        }
                    }
                }
            }

            // Search Bar & Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search by Chemist Name, Bill No, or Phone...") },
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("All", "Signed", "Paid", "Due", "Cash").forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter, fontSize = 11.sp) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    // Voice Billing Quick Launcher Banner
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showVoiceAssistantForBilling = true },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Voice Invoicing: Tap to speak medicines & quantities",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = "Start Mic",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // List of Invoices
            if (filteredInvoices.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("No GST Invoices Found", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("Tap 'New GST Bill' to generate your first authentic wholesale invoice.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(onClick = { showCreateInvoiceDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create Invoice Now")
                            }
                        }
                    }
                }
            } else {
                items(filteredInvoices) { invoice ->
                    InvoiceItemCard(
                        invoice = invoice,
                        onViewExactInvoice = { model ->
                            previewInvoiceModel = model
                        },
                        onDownloadPdf = { model ->
                            PdfGenerator.downloadAndSaveGstInvoicePdf(context, model, openImmediately = true)
                        },
                        onOpenSignaturePad = {
                            activeInvoiceForPad = invoice
                        },
                        onOpenAiAutomation = { model ->
                            activeInvoiceForAiAutomation = Pair(invoice, model)
                        },
                        onSharePdf = { model ->
                            PdfGenerator.generateAndShareGstInvoice(context, model)
                        },
                        onShareWhatsApp = { model ->
                            PdfGenerator.shareDirectToWhatsApp(context, model)
                        }
                    )
                }
            }
        }
    }

    // Interactive GST Sale Bill Creator Dialog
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

    // Exact Paper GST Invoice Preview Dialog
    previewInvoiceModel?.let { model ->
        val matchingInvoice = invoices.firstOrNull { it.invoiceNo == model.invoiceNo }
        GstInvoicePreviewDialog(
            model = model,
            onDismiss = { previewInvoiceModel = null },
            onOpenSignaturePad = {
                activeInvoiceForPad = matchingInvoice
            },
            onOpenAiAutomation = {
                matchingInvoice?.let { inv ->
                    activeInvoiceForAiAutomation = Pair(inv, model)
                }
            }
        )
    }

    // Retailer Signature Pad Dialog (storing blob in Room DB)
    activeInvoiceForPad?.let { invoice ->
        RetailerSignaturePadDialog(
            invoiceNo = if (invoice.invoiceNo.isNotBlank()) invoice.invoiceNo else "WH-${invoice.id + 300}",
            retailerName = invoice.retailerName,
            totalAmount = invoice.totalAmount,
            initialReceiverName = invoice.receivedByName,
            onDismiss = { activeInvoiceForPad = null },
            onSignatureConfirmed = { signatureBlob, receivedByName ->
                val invNo = if (invoice.invoiceNo.isNotBlank()) invoice.invoiceNo else "WH-${invoice.id + 300}"
                viewModel.saveDeliverySignature(
                    invoiceId = invoice.id,
                    invoiceNo = invNo,
                    signatureBlob = signatureBlob,
                    receivedByName = receivedByName
                ) {
                    activeInvoiceForPad = null
                    // Update current preview if active
                    previewInvoiceModel?.let { prev ->
                        if (prev.invoiceNo == invNo) {
                            previewInvoiceModel = prev.copy(signatureBlob = signatureBlob, receivedByName = receivedByName)
                        }
                    }
                    Toast.makeText(context, "Delivery signature saved for $invNo!", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // AI Sales & Delivery Dispatch Pipeline Automation Dialog
    activeInvoiceForAiAutomation?.let { (invoice, model) ->
        AiSalesDispatchPipelineDialog(
            invoice = invoice,
            model = model,
            viewModel = viewModel,
            onDismiss = { activeInvoiceForAiAutomation = null },
            onOpenSignaturePad = {
                activeInvoiceForPad = invoice
            },
            onPreviewPdf = { m ->
                previewInvoiceModel = m
            }
        )
    }

    // Barcode scanner to start bill
    if (showBarcodeScannerForBilling) {
        UniversalBarcodeScannerDialog(
            viewModel = viewModel,
            title = "Scan Product to Generate Bill",
            onProductSelected = { prod ->
                showBarcodeScannerForBilling = false
                showCreateInvoiceDialog = true
            },
            onDismiss = { showBarcodeScannerForBilling = false }
        )
    }

    if (showSaleReturnDialog) {
        SaleReturnDialog(
            viewModel = viewModel,
            onDismiss = { showSaleReturnDialog = false }
        )
    }

    if (showPurchaseReturnDialog) {
        PurchaseReturnDialog(
            viewModel = viewModel,
            onDismiss = { showPurchaseReturnDialog = false }
        )
    }

    if (showGstReportHub) {
        MonthlyGstReportHubDialog(
            viewModel = viewModel,
            onDismiss = { showGstReportHub = false }
        )
    }

    // Voice Controlled Invoicing Dialog for Staff
    if (showVoiceAssistantForBilling) {
        VoiceControlledInvoiceDialog(
            inventory = medicines,
            currentItemsCount = 0,
            onItemsAdded = { newItems ->
                if (newItems.isNotEmpty()) {
                    val gross = newItems.sumOf { it.taxable }
                    val cgst = newItems.sumOf { it.taxable * (it.cgstPercent / 100.0) }
                    val sgst = newItems.sumOf { it.taxable * (it.sgstPercent / 100.0) }
                    val total = Math.round(gross + cgst + sgst).toDouble()
                    val invNo = "WH-VOC-${(100..999).random()}"

                    viewModel.addDetailedGstInvoice(
                        invoiceNo = invNo,
                        retailerName = "GETWELL CHEMIST AND DRUGGIST PVT LTD",
                        customerAddress = "63 RASH BEHARI AVENUE KOLKATA",
                        customerPhone = "7278114988",
                        customerGstin = "19AABCC99671R1ZM",
                        customerBcdaNo = "24S/4648",
                        paymentMode = "CASH",
                        items = newItems,
                        grossAmount = gross,
                        discountAmount = 0.0,
                        cgstAmount = cgst,
                        sgstAmount = sgst,
                        roundOff = 0.0,
                        grandTotal = total
                    )
                    Toast.makeText(context, "Created Voice Draft Bill $invNo with ${newItems.size} items", Toast.LENGTH_LONG).show()
                }
                showVoiceAssistantForBilling = false
            },
            onItemRemoved = { _ -> },
            onCustomerChanged = { _ -> },
            onPaymentModeChanged = { _ -> },
            onClearRequested = { },
            onDismiss = { showVoiceAssistantForBilling = false }
        )
    }
}

@Composable
private fun InvoiceItemCard(
    invoice: Invoice,
    onViewExactInvoice: (InvoicePrintModel) -> Unit,
    onDownloadPdf: (InvoicePrintModel) -> Unit,
    onOpenSignaturePad: () -> Unit,
    onOpenAiAutomation: (InvoicePrintModel) -> Unit,
    onSharePdf: (InvoicePrintModel) -> Unit,
    onShareWhatsApp: (InvoicePrintModel) -> Unit
) {
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
    val dateStr = sdf.format(Date(invoice.date))
    val isSigned = invoice.signatureBlob != null && invoice.signatureBlob.isNotEmpty()

    val parsedItems = remember(invoice.itemsJson) {
        if (invoice.itemsJson.isNotBlank()) {
            try {
                Json { ignoreUnknownKeys = true }.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(SaleInvoiceItem.serializer()),
                    invoice.itemsJson
                )
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    val printModel = InvoicePrintModel(
        invoiceNo = if (invoice.invoiceNo.isNotBlank()) invoice.invoiceNo else "WH-${invoice.id + 300}",
        date = invoice.date,
        paymentMode = invoice.paymentMode.ifBlank { "CASH" },
        customerName = invoice.retailerName,
        customerAddress = invoice.customerAddress.ifBlank { "KOLKATA" },
        customerPhone = invoice.customerPhone.ifBlank { "7278114988" },
        customerGstin = invoice.customerGstin.ifBlank { "19AABCC99671R1ZM" },
        customerBcdaNo = invoice.customerBcdaNo.ifBlank { "24S/4648" },
        items = if (parsedItems.isNotEmpty()) parsedItems else listOf(
            SaleInvoiceItem(sr = 1, description = "Assorted Medicines", hsn = "3004", mfg = "GEN", qty = 1, unit = "10'S", batch = "AT003026", expDt = "12/27", mrp = invoice.totalAmount, rate = invoice.totalAmount - invoice.totalGst, discountPercent = 0.0, taxable = invoice.totalAmount - invoice.totalGst, cgstPercent = 2.5, sgstPercent = 2.5, amount = invoice.totalAmount)
        ),
        grossAmount = if (invoice.grossAmount > 0.0) invoice.grossAmount else invoice.totalAmount - invoice.totalGst,
        discountAmount = invoice.discountAmount,
        cgstAmount = if (invoice.cgstAmount > 0.0) invoice.cgstAmount else invoice.totalGst / 2.0,
        sgstAmount = if (invoice.sgstAmount > 0.0) invoice.sgstAmount else invoice.totalGst / 2.0,
        roundOff = invoice.roundOff,
        grandTotal = invoice.totalAmount,
        signatureBlob = invoice.signatureBlob,
        receivedByName = invoice.receivedByName,
        deliveredAt = invoice.deliveredAt
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onViewExactInvoice(printModel) },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            // Header Row: Invoice No & Status Badges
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
                            text = printModel.invoiceNo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        color = if (invoice.paymentMode.equals("CREDIT", ignoreCase = true)) Color(0xFFFFF3E0) else Color(0xFFE8F5E9),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = invoice.paymentMode.ifBlank { "CASH" },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (invoice.paymentMode.equals("CREDIT", ignoreCase = true)) Color(0xFFE65100) else Color(0xFF2E7D32)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    if (isSigned) {
                        Surface(
                            color = Color(0xFFE8F5E9),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "Signed",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                        }
                    }
                }

                Text(text = dateStr, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Customer Name & GSTIN
            Text(
                text = invoice.retailerName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (invoice.customerGstin.isNotBlank() || invoice.customerPhone.isNotBlank()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(text = "GSTIN: ${invoice.customerGstin.ifBlank { "N/A" }}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(text = "Ph: ${invoice.customerPhone.ifBlank { "N/A" }}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (isSigned && invoice.receivedByName.isNotBlank()) {
                Text(
                    text = "✍️ Received by: ${invoice.receivedByName}",
                    fontSize = 11.sp,
                    color = Color(0xFF1B5E20),
                    fontWeight = FontWeight.Medium
                )
            }

            // Items count or preview medicines
            if (parsedItems.isNotEmpty()) {
                Text(
                    text = "${parsedItems.size} Items (${parsedItems.sumOf { it.qty }} Units): ${parsedItems.take(3).joinToString(", ") { it.description }}${if (parsedItems.size > 3) "..." else ""}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 2.dp))

            // Financial Summary & Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Gross: ₹${String.format(Locale.US, "%.2f", printModel.grossAmount)} | GST: ₹${String.format(Locale.US, "%.2f", printModel.cgstAmount + printModel.sgstAmount)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "₹${String.format(Locale.US, "%.2f", invoice.totalAmount)}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Signature Pad Button
                    IconButton(
                        onClick = onOpenSignaturePad,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Draw,
                            contentDescription = "Signature Pad",
                            tint = if (isSigned) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Direct Download PDF Button
                    IconButton(
                        onClick = { onDownloadPdf(printModel) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Download PDF",
                            tint = Color(0xFF1B5E20),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // AI Automation Button
                    FilledTonalButton(
                        onClick = { onOpenAiAutomation(printModel) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("AI Auto", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    // Direct WhatsApp Share
                    IconButton(
                        onClick = { onShareWhatsApp(printModel) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = "WhatsApp", tint = Color(0xFF25D366), modifier = Modifier.size(20.dp))
                    }

                    // View Exact GST Bill
                    FilledTonalButton(
                        onClick = { onViewExactInvoice(printModel) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("View", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
