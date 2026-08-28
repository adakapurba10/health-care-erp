package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.models.DirectPurchaseInwardData
import com.example.data.models.DirectPurchaseInwardReceipt
import com.example.ui.MainViewModel
import com.example.util.CameraHelper
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DedicatedBarcodeScannerScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val activeInwardProduct by viewModel.activeScannedInwardProduct.collectAsStateWithLifecycle()
    val isResolving by viewModel.isResolvingInward.collectAsStateWithLifecycle()
    val consignmentItems by viewModel.consignmentBatchItems.collectAsStateWithLifecycle()
    val recentInwards by viewModel.recentPurchaseInwards.collectAsStateWithLifecycle()
    val lastReceipt by viewModel.lastCompletedInwardReceipt.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle(emptyList())

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
            if (!granted) {
                Toast.makeText(context, "Camera permission is required to scan medicine barcodes", Toast.LENGTH_SHORT).show()
            }
        }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Camera & UI Controls State
    var isTorchOn by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableStateOf(0f) } // 0f = 1x, 0.5f = 2x
    var lensFacing by remember { mutableStateOf(CameraSelector.LENS_FACING_BACK) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val imageCapture = remember { ImageCapture.Builder().build() }
    val previewView = remember { PreviewView(context) }

    // Search and Input State
    var barcodeQueryText by remember { mutableStateOf("") }
    var showConsignmentSheet by remember { mutableStateOf(false) }
    var showRecentInwardsSheet by remember { mutableStateOf(false) }
    var showSuccessReceiptDialog by remember { mutableStateOf(false) }
    var showAddNewSupplierDialog by remember { mutableStateOf(false) }
    var isManualBarcodeFocused by remember { mutableStateOf(false) }

    // When lastReceipt is set, automatically trigger success dialog
    LaunchedEffect(lastReceipt) {
        if (lastReceipt != null) {
            showSuccessReceiptDialog = true
        }
    }

    // Bind Camera Lifecycle
    LaunchedEffect(hasCameraPermission, lensFacing) {
        if (hasCameraPermission) {
            try {
                val cameraProvider = CameraHelper.getCameraProvider(context)
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val cameraSelector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageCapture
                )
                boundCamera = camera
                camera.cameraControl.enableTorch(isTorchOn)
                camera.cameraControl.setLinearZoom(zoomRatio)
            } catch (e: Exception) {
                Toast.makeText(context, "Camera binding error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Torch Toggle
    fun toggleTorch() {
        val newState = !isTorchOn
        isTorchOn = newState
        boundCamera?.cameraControl?.enableTorch(newState)
    }

    // Zoom Toggle (Cycles 1x -> 2x -> 3x -> 1x)
    fun cycleZoom() {
        val nextZoom = when (zoomRatio) {
            0f -> 0.4f
            0.4f -> 0.8f
            else -> 0f
        }
        zoomRatio = nextZoom
        boundCamera?.cameraControl?.setLinearZoom(nextZoom)
    }

    // Capture & Resolve Barcode from Viewfinder
    fun captureAndScanBarcode() {
        imageCapture.takePicture(
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, null)
                        val rotatedBitmap = if (image.imageInfo.rotationDegrees != 0) {
                            val matrix = Matrix().apply {
                                postRotate(image.imageInfo.rotationDegrees.toFloat())
                            }
                            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                        } else {
                            bitmap
                        }
                        val stream = ByteArrayOutputStream()
                        rotatedBitmap.compress(Bitmap.CompressFormat.JPEG, 80, stream)
                        val base64Image = Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)

                        viewModel.resolveCompanyBarcodeFromImage(
                            base64Image = base64Image,
                            onResult = {
                                Toast.makeText(context, "Medicine resolved: ${it.medicineName}", Toast.LENGTH_SHORT).show()
                            },
                            onError = { err ->
                                Toast.makeText(context, "Scan error: $err", Toast.LENGTH_LONG).show()
                            }
                        )
                    } catch (e: Exception) {
                        Toast.makeText(context, "Processing failed: ${e.message}", Toast.LENGTH_SHORT).show()
                    } finally {
                        image.close()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    Toast.makeText(context, "Capture failed: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Barcode Purchase Inward",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "কোম্পানি বারকোড ডিরেক্ট পারচেজ এন্ট্রি",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("barcode_scanner_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    // Flashlight / Torch
                    IconButton(
                        onClick = { toggleTorch() },
                        modifier = Modifier.testTag("barcode_torch_button")
                    ) {
                        Icon(
                            if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Torch",
                            tint = if (isTorchOn) Color(0xFFFFD54F) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    // Zoom
                    IconButton(
                        onClick = { cycleZoom() },
                        modifier = Modifier.testTag("barcode_zoom_button")
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = when (zoomRatio) {
                                        0.4f -> "2x"
                                        0.8f -> "3x"
                                        else -> "1x"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    // Consignment Cart Badge
                    IconButton(
                        onClick = { showConsignmentSheet = true },
                        modifier = Modifier.testTag("consignment_cart_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (consignmentItems.isNotEmpty()) {
                                    Badge(containerColor = MaterialTheme.colorScheme.error) {
                                        Text("${consignmentItems.size}")
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.ShoppingCart, contentDescription = "Consignment Batch")
                        }
                    }
                    // Recent Inward History
                    IconButton(
                        onClick = { showRecentInwardsSheet = true },
                        modifier = Modifier.testTag("recent_inwards_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "Recent Inwards")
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
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Top Camera Viewfinder Section (Fixed Height with Laser Overlay)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (activeInwardProduct == null) 0.55f else 0.38f)
                        .background(Color.Black)
                ) {
                    if (hasCameraPermission) {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Barcode Reticle & Laser Scan HUD Overlay
                        BarcodeReticleOverlay(
                            isResolving = isResolving,
                            onCaptureClick = { captureAndScanBarcode() }
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "No Camera",
                                    tint = Color.White,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Camera Permission Required",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp
                                )
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Text("Grant Camera Access")
                                }
                            }
                        }
                    }
                }

                // Quick Pharma Barcode Chips Row (Popular Indian Medicine Brands)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚡ Quick Scan:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val sampleMedicines = listOf(
                            Triple("Dolo 650", "8901117001402", "Micro Labs"),
                            Triple("Augmentin 625", "8901236014231", "GSK"),
                            Triple("Pan-D Cap", "8902080001010", "Alkem"),
                            Triple("Telma 40", "8901234509876", "Glenmark"),
                            Triple("Azithral 500", "8901234567890", "Alembic"),
                            Triple("Monocef 1g", "8902345678901", "Aristo"),
                            Triple("Clavam 625", "8903456789012", "Alkem"),
                            Triple("Shelcal 500", "8904567890123", "Torrent"),
                            Triple("Pantocid DSR", "8905678901234", "Sun Pharma"),
                            Triple("Amlokind-AT", "8906789012345", "Mankind")
                        )
                        sampleMedicines.forEach { (name, code, comp) ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    barcodeQueryText = code
                                    viewModel.resolveCompanyBarcodeForPurchaseEntry(
                                        barcodeQuery = code,
                                        onResult = {
                                            Toast.makeText(context, "Fetched $name ($comp)", Toast.LENGTH_SHORT).show()
                                        },
                                        onError = { err ->
                                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                },
                                label = { Text("$name ($comp)") },
                                leadingIcon = {
                                    Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        }
                    }
                }

                // Manual Barcode / SKU / Product Name Search Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = barcodeQueryText,
                            onValueChange = { barcodeQueryText = it },
                            placeholder = { Text("Scan/Type Barcode (e.g. 8902080001010) or Name...") },
                            leadingIcon = {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                            },
                            trailingIcon = {
                                if (barcodeQueryText.isNotBlank()) {
                                    IconButton(onClick = { barcodeQueryText = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_barcode_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                            ),
                            shape = RoundedCornerShape(12.dp)
                        )
                        Button(
                            onClick = {
                                if (barcodeQueryText.isNotBlank()) {
                                    viewModel.resolveCompanyBarcodeForPurchaseEntry(
                                        barcodeQuery = barcodeQueryText,
                                        onResult = {
                                            Toast.makeText(context, "Found ${it.medicineName}", Toast.LENGTH_SHORT).show()
                                        },
                                        onError = { err ->
                                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                } else {
                                    Toast.makeText(context, "Please enter a barcode or medicine name", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isResolving && barcodeQueryText.isNotBlank(),
                            modifier = Modifier
                                .height(56.dp)
                                .testTag("lookup_barcode_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isResolving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Default.Search, contentDescription = "Lookup")
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Fetch")
                            }
                        }
                    }
                }

                Divider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Bottom Content Area (Either Pre-filled Purchase Inward Form or Empty State)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(if (activeInwardProduct == null) 0.45f else 0.62f)
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    if (isResolving) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(48.dp),
                                    strokeWidth = 4.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Fetching Medicine & Formulation Details...",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Querying Local Database & AI Pharmaceutical Master Catalog",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else if (activeInwardProduct != null) {
                        DirectPurchaseInwardForm(
                            initialData = activeInwardProduct!!,
                            availableSuppliers = suppliers.map { it.name },
                            onSaveDirectInward = { updatedInward ->
                                viewModel.saveDirectCompanyPurchaseInward(
                                    inward = updatedInward,
                                    onSuccess = { receipt ->
                                        Toast.makeText(context, "✅ Direct Purchase Inward Recorded! Bill #${receipt.purchaseBillNo}", Toast.LENGTH_LONG).show()
                                    },
                                    onError = { err ->
                                        Toast.makeText(context, "Error saving: $err", Toast.LENGTH_LONG).show()
                                    }
                                )
                            },
                            onAddToConsignment = { updatedInward ->
                                viewModel.addConsignmentItem(updatedInward)
                                viewModel.clearActiveScannedInwardProduct()
                                Toast.makeText(context, "📦 Added to Consignment Delivery Batch (${consignmentItems.size + 1} items)", Toast.LENGTH_SHORT).show()
                            },
                            onDismiss = {
                                viewModel.clearActiveScannedInwardProduct()
                            },
                            onAddNewSupplierClick = {
                                showAddNewSupplierDialog = true
                            }
                        )
                    } else {
                        // Empty State Guide
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    Icons.Default.QrCodeScanner,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Ready to Scan Medicine Consignment",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Text(
                                                text = "Point camera at any pharmaceutical company barcode (EAN-13, GS1, 1D/2D) on medicine boxes, strips, or vials to instantly fetch pricing, composition, and log direct purchase inward.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            item {
                                Card(
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "✨ Automated Features:",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        FeatureItem(
                                            icon = Icons.Default.Inventory2,
                                            title = "Local DB Stock Matching",
                                            desc = "Automatically detects existing stock, last purchase cost, and batch history."
                                        )
                                        FeatureItem(
                                            icon = Icons.Default.AutoAwesome,
                                            title = "AI Pharmaceutical Master",
                                            desc = "Auto-resolves company name, generic salts, HSN 3004, GST rate slab, and DPCO PTR."
                                        )
                                        FeatureItem(
                                            icon = Icons.Default.Bolt,
                                            title = "1-Tap Direct Purchase Inward",
                                            desc = "Generates Purchase Invoice, updates stock quantity, and records supplier ledger in 1 click."
                                        )
                                        FeatureItem(
                                            icon = Icons.Default.LibraryAdd,
                                            title = "Consignment Batch Inward",
                                            desc = "Scan 20+ boxes from an incoming delivery truck consecutively and commit them under one master invoice."
                                        )
                                    }
                                }
                            }

                            if (recentInwards.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "📋 Recent Inward Entries Today (${recentInwards.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp)
                                    )
                                }
                                items(recentInwards.take(3)) { receipt ->
                                    InwardReceiptCard(
                                        receipt = receipt,
                                        onClick = {
                                            viewModel.saveDirectCompanyPurchaseInward(
                                                inward = receipt.items.firstOrNull() ?: DirectPurchaseInwardData(),
                                                onSuccess = { showSuccessReceiptDialog = true },
                                                onError = {}
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Consignment Batch Modal Sheet
    if (showConsignmentSheet) {
        ConsignmentBatchSheet(
            items = consignmentItems,
            availableSuppliers = suppliers.map { it.name },
            onDismiss = { showConsignmentSheet = false },
            onRemoveItem = { index -> viewModel.removeConsignmentItem(index) },
            onClearBatch = { viewModel.clearConsignmentBatch() },
            onCommitBatch = { supplierName, billNo, gstin, paymentMode ->
                viewModel.commitConsignmentBatch(
                    supplierName = supplierName,
                    supplierBillNo = billNo,
                    supplierGstin = gstin,
                    paymentMode = paymentMode,
                    onSuccess = { receipt ->
                        showConsignmentSheet = false
                        Toast.makeText(context, "🎉 Master Consignment Inward Complete! (${receipt.totalItemsCount} items, ₹${String.format(Locale.US, "%.2f", receipt.grandTotal)})", Toast.LENGTH_LONG).show()
                    },
                    onError = { err ->
                        Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                    }
                )
            }
        )
    }

    // Recent Inwards Full Modal Sheet
    if (showRecentInwardsSheet) {
        RecentInwardsSheet(
            receipts = recentInwards,
            onDismiss = { showRecentInwardsSheet = false }
        )
    }

    // Success Purchase Inward Slip Dialog
    if (showSuccessReceiptDialog && lastReceipt != null) {
        PurchaseInwardSlipDialog(
            receipt = lastReceipt!!,
            onDismiss = {
                showSuccessReceiptDialog = false
            },
            onScanNext = {
                showSuccessReceiptDialog = false
                viewModel.clearActiveScannedInwardProduct()
            }
        )
    }

    // Add New Supplier Dialog
    if (showAddNewSupplierDialog) {
        AddNewSupplierDialog(
            onDismiss = { showAddNewSupplierDialog = false },
            onAddSupplier = { name, phone, gstin ->
                viewModel.addSupplier(name, phone, 0.0)
                showAddNewSupplierDialog = false
                Toast.makeText(context, "Supplier '$name' Added", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

/**
 * Visual Laser Scanning Reticle Overlay with Animated Glow Beam
 */
@Composable
fun BarcodeReticleOverlay(
    isResolving: Boolean,
    onCaptureClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "laser_animation")
    val laserPosition by infiniteTransition.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_sweep"
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        // Semi-transparent darkened background mask around reticle
        Box(
            modifier = Modifier
                .width(280.dp)
                .height(180.dp)
                .border(2.dp, Color(0xFF00E676), RoundedCornerShape(16.dp))
                .clip(RoundedCornerShape(16.dp))
        ) {
            // Target Corner Accents
            Box(modifier = Modifier.fillMaxSize()) {
                // Animated Laser Line
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.02f)
                        .align(Alignment.TopCenter)
                        .offset(y = (180 * laserPosition).dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color(0xFF00E676),
                                    Color(0xFF69F0AE),
                                    Color(0xFF00E676),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
        }

        // Top Status Badge in Viewfinder
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, Color(0xFF00E676).copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(Color(0xFF00E676), CircleShape)
                    )
                    Text(
                        text = if (isResolving) "ANALYZING MEDICINE..." else "ALIGN BARCODE IN FRAME",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        // Bottom Capture Button
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp)
        ) {
            FloatingActionButton(
                onClick = onCaptureClick,
                containerColor = Color(0xFF00E676),
                contentColor = Color.Black,
                shape = CircleShape,
                modifier = Modifier
                    .size(64.dp)
                    .testTag("barcode_capture_fab")
            ) {
                if (isResolving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        color = Color.Black,
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = "Capture Barcode",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }
}

/**
 * Direct Company Purchase Inward Entry Form Composable
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectPurchaseInwardForm(
    initialData: DirectPurchaseInwardData,
    availableSuppliers: List<String>,
    onSaveDirectInward: (DirectPurchaseInwardData) -> Unit,
    onAddToConsignment: (DirectPurchaseInwardData) -> Unit,
    onDismiss: () -> Unit,
    onAddNewSupplierClick: () -> Unit
) {
    // Form fields state initialized with scanned product data
    var medName by remember(initialData) { mutableStateOf(initialData.medicineName) }
    var genericComp by remember(initialData) { mutableStateOf(initialData.genericComposition) }
    var manufacturer by remember(initialData) { mutableStateOf(initialData.manufacturer) }
    var barcodeNum by remember(initialData) { mutableStateOf(initialData.barcode) }
    var category by remember(initialData) { mutableStateOf(initialData.category) }
    var hsnCode by remember(initialData) { mutableStateOf(initialData.hsnCode) }
    var packaging by remember(initialData) { mutableStateOf(initialData.packaging) }

    var selectedSupplier by remember(initialData) {
        mutableStateOf(initialData.supplierName.ifBlank { availableSuppliers.firstOrNull() ?: "Main Pharma Distributor" })
    }
    var supplierBillNo by remember(initialData) { mutableStateOf(initialData.supplierBillNo) }
    var batchNumber by remember(initialData) { mutableStateOf(initialData.batchNumber) }
    var expiryDate by remember(initialData) { mutableStateOf(initialData.expiryDate) }

    var purchaseQtyStr by remember(initialData) { mutableStateOf(initialData.purchaseQuantity.toString()) }
    var freeQtyStr by remember(initialData) { mutableStateOf(initialData.freeQuantity.toString()) }
    var purchaseRateStr by remember(initialData) {
        mutableStateOf(String.format(Locale.US, "%.2f", initialData.purchaseRate))
    }
    var discountPercentStr by remember(initialData) {
        mutableStateOf(String.format(Locale.US, "%.1f", initialData.discountPercent))
    }
    var gstRate by remember(initialData) { mutableStateOf(initialData.gstRate) }
    var mrpStr by remember(initialData) {
        mutableStateOf(String.format(Locale.US, "%.2f", initialData.mrp))
    }
    var wholesaleRateStr by remember(initialData) {
        mutableStateOf(String.format(Locale.US, "%.2f", initialData.wholesaleRate))
    }
    var paymentMode by remember(initialData) { mutableStateOf(initialData.paymentMode) }

    var supplierDropdownExpanded by remember { mutableStateOf(false) }

    // Computations
    val parsedQty = purchaseQtyStr.toIntOrNull() ?: 1
    val parsedFree = freeQtyStr.toIntOrNull() ?: 0
    val totalPhysicalUnits = parsedQty + parsedFree
    val parsedPurchaseRate = purchaseRateStr.toDoubleOrNull() ?: 0.0
    val parsedDiscount = discountPercentStr.toDoubleOrNull() ?: 0.0
    val parsedMrp = mrpStr.toDoubleOrNull() ?: 0.0
    val parsedWholesaleRate = wholesaleRateStr.toDoubleOrNull() ?: 0.0

    val netRatePerUnit = parsedPurchaseRate * (1.0 - (parsedDiscount.coerceIn(0.0, 100.0) / 100.0))
    val taxableSubtotal = parsedQty * netRatePerUnit
    val halfGstRate = gstRate / 200.0
    val cgst = taxableSubtotal * halfGstRate
    val sgst = taxableSubtotal * halfGstRate
    val grandTotal = taxableSubtotal + cgst + sgst
    val effectiveCostPerUnit = if (totalPhysicalUnits > 0) grandTotal / totalPhysicalUnits else netRatePerUnit
    val marginPercent = if (parsedWholesaleRate > 0 && effectiveCostPerUnit > 0) {
        ((parsedWholesaleRate - effectiveCostPerUnit) / parsedWholesaleRate) * 100.0
    } else 15.0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Status Badge Header (DB Matched vs AI Catalog)
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (initialData.isDatabaseMatched) Color(0xFFE8F5E9) else Color(0xFFEDE7F6),
                border = BorderStroke(
                    1.dp,
                    if (initialData.isDatabaseMatched) Color(0xFF81C784) else Color(0xFFB39DDB)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        if (initialData.isDatabaseMatched) Icons.Default.CheckCircle else Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (initialData.isDatabaseMatched) Color(0xFF2E7D32) else Color(0xFF512DA8)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (initialData.isDatabaseMatched)
                                "✅ Found in Local Inventory (Current Stock: ${initialData.currentStockBeforeInward} units)"
                            else
                                "✨ Auto-Resolved from Medicine Company Master",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (initialData.isDatabaseMatched) Color(0xFF1B5E20) else Color(0xFF311B92)
                        )
                        Text(
                            text = if (initialData.isDatabaseMatched)
                                "Barcode matched! Direct inward will update existing stock & ledger."
                            else
                                "New product formulation recognized. Will create new stock & purchase invoice.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }
        }

        // Medicine Identification Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "💊 Medicine & Company Details",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    OutlinedTextField(
                        value = medName,
                        onValueChange = { medName = it },
                        label = { Text("Medicine / Brand Name *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("inward_med_name_input")
                    )

                    OutlinedTextField(
                        value = genericComp,
                        onValueChange = { genericComp = it },
                        label = { Text("Generic Salt Composition") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manufacturer,
                            onValueChange = { manufacturer = it },
                            label = { Text("Pharma Company / Mfr") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text("Category") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = barcodeNum,
                            onValueChange = { barcodeNum = it },
                            label = { Text("Barcode (EAN-13)") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = packaging,
                            onValueChange = { packaging = it },
                            label = { Text("Pack Unit") },
                            singleLine = true,
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
            }
        }

        // Supplier & Inward Bill Information Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🏢 Supplier & Inward Bill No",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = onAddNewSupplierClick) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Supplier")
                        }
                    }

                    // Supplier Selection Box
                    ExposedDropdownMenuBox(
                        expanded = supplierDropdownExpanded,
                        onExpandedChange = { supplierDropdownExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedSupplier,
                            onValueChange = { selectedSupplier = it },
                            label = { Text("Select / Type Supplier Name *") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = supplierDropdownExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = supplierDropdownExpanded,
                            onDismissRequest = { supplierDropdownExpanded = false }
                        ) {
                            val combinedSuppliers = (availableSuppliers + listOf(
                                "M/S HEALTH CARE (Direct Depot)",
                                "Bengal Drug House Kolkata",
                                "Alkem Laboratories Depot",
                                "Micro Labs Wholesalers",
                                "Apollo Pharma Distributors"
                            )).distinct()
                            combinedSuppliers.forEach { sup ->
                                DropdownMenuItem(
                                    text = { Text(sup) },
                                    onClick = {
                                        selectedSupplier = sup
                                        supplierDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = supplierBillNo,
                            onValueChange = { supplierBillNo = it },
                            label = { Text("Supplier Invoice / Bill No") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = paymentMode,
                            onValueChange = { paymentMode = it },
                            label = { Text("Terms (CREDIT/CASH)") },
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }
        }

        // Batch, Expiry & Quantities Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "📦 Batch, Expiry & Physical Quantities",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = batchNumber,
                            onValueChange = { batchNumber = it },
                            label = { Text("Batch No (B.No) *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("inward_batch_input")
                        )
                        OutlinedTextField(
                            value = expiryDate,
                            onValueChange = { expiryDate = it },
                            label = { Text("Expiry (MM/YYYY) *") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("inward_expiry_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = purchaseQtyStr,
                            onValueChange = { purchaseQtyStr = it },
                            label = { Text("Billed Qty *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("inward_qty_input")
                        )
                        OutlinedTextField(
                            value = freeQtyStr,
                            onValueChange = { freeQtyStr = it },
                            label = { Text("Scheme Free Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Stock to be Added:",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$totalPhysicalUnits Units ($parsedQty Billed + $parsedFree Free)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }
            }
        }

        // Pricing, Rates & GST Slab Card
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "💰 Pricing, Rates & GST Taxation",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = purchaseRateStr,
                            onValueChange = { purchaseRateStr = it },
                            label = { Text("PTR / Purchase Rate (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("inward_rate_input")
                        )
                        OutlinedTextField(
                            value = discountPercentStr,
                            onValueChange = { discountPercentStr = it },
                            label = { Text("Trade Disc %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(0.9f)
                        )
                    }

                    // GST Slab Selector
                    Column {
                        Text(
                            text = "GST Rate Slab:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(0.0, 5.0, 12.0, 18.0).forEach { rate ->
                                FilterChip(
                                    selected = gstRate == rate,
                                    onClick = { gstRate = rate },
                                    label = { Text("${rate.toInt()}% GST") },
                                    modifier = Modifier.weight(1f),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = mrpStr,
                            onValueChange = { mrpStr = it },
                            label = { Text("MRP (₹) *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = wholesaleRateStr,
                            onValueChange = { wholesaleRateStr = it },
                            label = { Text("Wholesale Rate (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Live Financials & Margin Summary Banner
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Taxable Subtotal:", style = MaterialTheme.typography.bodySmall)
                        Text("₹${String.format(Locale.US, "%.2f", taxableSubtotal)}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("GST (CGST + SGST @ ${gstRate.toInt()}%):", style = MaterialTheme.typography.bodySmall)
                        Text("₹${String.format(Locale.US, "%.2f", cgst + sgst)}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    }
                    Divider(modifier = Modifier.padding(vertical = 4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Total Purchase Inward Amount:", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "₹${String.format(Locale.US, "%.2f", grandTotal)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Effective Cost / Unit (after Free goods):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${String.format(Locale.US, "%.2f", effectiveCostPerUnit)}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Estimated Gross Profit Margin:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${String.format(Locale.US, "%.1f", marginPercent)}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (marginPercent >= 10.0) Color(0xFF2E7D32) else if (marginPercent >= 0.0) Color(0xFFE65100) else Color(0xFFC62828)
                        )
                    }

                    if (marginPercent < 0.0) {
                        Surface(
                            color = Color(0xFFFFEBEE),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, Color(0xFFC62828)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.Dangerous, contentDescription = null, tint = Color(0xFFC62828), modifier = Modifier.size(16.dp))
                                Text(
                                    "🚨 LOSS WARNING: Wholesale rate ₹$parsedWholesaleRate is less than unit cost ₹${String.format(Locale.US, "%.2f", effectiveCostPerUnit)}! Selling will incur a loss.",
                                    color = Color(0xFFC62828),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Action Buttons Row
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1-Click Direct Inward & Save to Stock
                Button(
                    onClick = {
                        val buildInward = initialData.copy(
                            medicineName = medName,
                            genericComposition = genericComp,
                            manufacturer = manufacturer,
                            barcode = barcodeNum,
                            category = category,
                            hsnCode = hsnCode,
                            packaging = packaging,
                            supplierName = selectedSupplier,
                            supplierBillNo = supplierBillNo,
                            batchNumber = batchNumber,
                            expiryDate = expiryDate,
                            purchaseQuantity = parsedQty,
                            freeQuantity = parsedFree,
                            purchaseRate = parsedPurchaseRate,
                            discountPercent = parsedDiscount,
                            gstRate = gstRate,
                            mrp = parsedMrp,
                            wholesaleRate = parsedWholesaleRate,
                            paymentMode = paymentMode
                        )
                        onSaveDirectInward(buildInward)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_direct_purchase_inward_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "⚡ Save & Direct Stock Inward",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val buildInward = initialData.copy(
                                medicineName = medName,
                                genericComposition = genericComp,
                                manufacturer = manufacturer,
                                barcode = barcodeNum,
                                category = category,
                                hsnCode = hsnCode,
                                packaging = packaging,
                                supplierName = selectedSupplier,
                                supplierBillNo = supplierBillNo,
                                batchNumber = batchNumber,
                                expiryDate = expiryDate,
                                purchaseQuantity = parsedQty,
                                freeQuantity = parsedFree,
                                purchaseRate = parsedPurchaseRate,
                                discountPercent = parsedDiscount,
                                gstRate = gstRate,
                                mrp = parsedMrp,
                                wholesaleRate = parsedWholesaleRate,
                                paymentMode = paymentMode
                            )
                            onAddToConsignment(buildInward)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add to Consignment", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(0.6f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel")
                    }
                }
            }
        }
    }
}

/**
 * Animated Purchase Inward Slip Dialog (Receipt Preview)
 */
@Composable
fun PurchaseInwardSlipDialog(
    receipt: DirectPurchaseInwardReceipt,
    onDismiss: () -> Unit,
    onScanNext: () -> Unit
) {
    val context = LocalContext.current
    val item = receipt.items.firstOrNull() ?: DirectPurchaseInwardData()

    val formattedDate = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US).format(Date(receipt.date))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFE8F5E9),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color(0xFF2E7D32))
                    }
                }
                Column {
                    Text(
                        text = "Purchase Inward Recorded!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Bill #${receipt.purchaseBillNo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Medicine: ${item.medicineName}", fontWeight = FontWeight.Bold)
                        Text("Company: ${item.manufacturer}", style = MaterialTheme.typography.bodySmall)
                        Text("Batch: ${item.batchNumber} | Expiry: ${item.expiryDate}", style = MaterialTheme.typography.bodySmall)
                        Text("Quantity Inward: ${item.purchaseQuantity} Billed + ${item.freeQuantity} Free (${receipt.totalPhysicalUnits} Total Units)", fontWeight = FontWeight.SemiBold, color = Color(0xFF2E7D32))
                        Text("Supplier: ${receipt.supplierName}", style = MaterialTheme.typography.bodySmall)
                        Text("Date: $formattedDate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Divider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Grand Total Billed:", fontWeight = FontWeight.Bold)
                            Text(
                                "₹${String.format(Locale.US, "%.2f", receipt.grandTotal)}",
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onScanNext,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                modifier = Modifier.testTag("inward_scan_next_button")
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Scan Next Medicine")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = {
                        val shareText = buildString {
                            appendLine("📦 M/S HEALTH CARE - PURCHASE INWARD SLIP")
                            appendLine("━━━━━━━━━━━━━━━━━━━")
                            appendLine("📄 Bill No: ${receipt.purchaseBillNo}")
                            appendLine("💊 Product: ${item.medicineName} (${item.manufacturer})")
                            appendLine("📦 Inward Qty: ${receipt.totalPhysicalUnits} units (Batch: ${item.batchNumber}, Exp: ${item.expiryDate})")
                            appendLine("🏢 Supplier: ${receipt.supplierName}")
                            appendLine("💰 Total Purchase Cost: ₹${String.format(Locale.US, "%.2f", receipt.grandTotal)}")
                            appendLine("━━━━━━━━━━━━━━━━━━━")
                            appendLine("Verified & Stock Updated in System.")
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share Purchase Inward Slip"))
                    }
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Share")
                }
                TextButton(onClick = onDismiss) {
                    Text("Done")
                }
            }
        }
    )
}

/**
 * Consignment Batch Delivery Sheet Composable
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConsignmentBatchSheet(
    items: List<DirectPurchaseInwardData>,
    availableSuppliers: List<String>,
    onDismiss: () -> Unit,
    onRemoveItem: (Int) -> Unit,
    onClearBatch: () -> Unit,
    onCommitBatch: (supplierName: String, billNo: String, gstin: String, paymentMode: String) -> Unit
) {
    var supplierName by remember { mutableStateOf(availableSuppliers.firstOrNull() ?: "Medicine Consignment Agency") }
    var billNo by remember { mutableStateOf("PUR-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())) }
    var gstin by remember { mutableStateOf("") }
    var paymentMode by remember { mutableStateOf("CREDIT") }

    val totalItemsCount = items.size
    val totalPhysicalUnits = items.sumOf { it.purchaseQuantity + it.freeQuantity }
    val totalValuation = items.sumOf { item ->
        val netRate = item.purchaseRate * (1.0 - (item.discountPercent / 100.0))
        val taxable = item.purchaseQuantity * netRate
        val gst = taxable * (item.gstRate / 100.0)
        taxable + gst
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "📦 Consignment Batch Inward",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$totalItemsCount scanned lines | $totalPhysicalUnits total units",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (items.isNotEmpty()) {
                    TextButton(onClick = onClearBatch) {
                        Text("Clear All", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No items added to consignment batch yet. Scan barcodes and click 'Add to Consignment'.")
                }
            } else {
                OutlinedTextField(
                    value = supplierName,
                    onValueChange = { supplierName = it },
                    label = { Text("Supplier / Consignment Distributor *") },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = billNo,
                        onValueChange = { billNo = it },
                        label = { Text("Invoice / Challan No") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paymentMode,
                        onValueChange = { paymentMode = it },
                        label = { Text("Terms (CREDIT/CASH)") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Scanned Line Items:",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                items.forEachIndexed { index, item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.medicineName, fontWeight = FontWeight.Bold)
                                Text(
                                    "${item.manufacturer} | Batch: ${item.batchNumber} | Exp: ${item.expiryDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Qty: ${item.purchaseQuantity} + ${item.freeQuantity} Free | PTR: ₹${item.purchaseRate}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            IconButton(onClick = { onRemoveItem(index) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Consignment Grand Total:", fontWeight = FontWeight.Bold)
                        Text(
                            "₹${String.format(Locale.US, "%.2f", totalValuation)}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Button(
                    onClick = {
                        onCommitBatch(supplierName, billNo, gstin, paymentMode)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("commit_consignment_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) {
                    Icon(Icons.Default.DoneAll, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Commit All ${items.size} Items to Inventory",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Recent Inwards Modal Sheet Composable
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentInwardsSheet(
    receipts: List<DirectPurchaseInwardReceipt>,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "📋 Barcode Purchase Inward History",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (receipts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No purchase inwards logged in this session yet.")
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(receipts) { receipt ->
                        InwardReceiptCard(receipt = receipt, onClick = {})
                    }
                }
            }
        }
    }
}

@Composable
fun InwardReceiptCard(
    receipt: DirectPurchaseInwardReceipt,
    onClick: () -> Unit
) {
    val firstItem = receipt.items.firstOrNull()
    val dateStr = SimpleDateFormat("dd/MM/yy hh:mm a", Locale.US).format(Date(receipt.date))

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = firstItem?.medicineName ?: "Medicine Inward",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "₹${String.format(Locale.US, "%.2f", receipt.grandTotal)}",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(
                text = "Supplier: ${receipt.supplierName} | Bill #${receipt.purchaseBillNo}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Inward: ${receipt.totalPhysicalUnits} units (Batch: ${firstItem?.batchNumber ?: "N/A"})",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF2E7D32),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun FeatureItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    desc: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
            Text(desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun AddNewSupplierDialog(
    onDismiss: () -> Unit,
    onAddSupplier: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var gstin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Medicine Supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Supplier Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it },
                    label = { Text("Supplier GSTIN") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onAddSupplier(name, phone, gstin)
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Add Supplier")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
