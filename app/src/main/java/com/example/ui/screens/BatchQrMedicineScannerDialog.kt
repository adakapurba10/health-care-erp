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
import android.net.Uri
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.models.BatchCommitStrategy
import com.example.data.models.BatchProcessingSummary
import com.example.data.models.BatchScannedMedicineItem
import com.example.data.models.BatchUpdateStatus
import com.example.ui.MainViewModel
import com.example.util.CameraHelper
import com.example.util.PharmaQrParser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchQrMedicineScannerDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val batchItems by viewModel.batchScannedItems.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isBatchProcessing.collectAsStateWithLifecycle()
    val autoCommit by viewModel.autoCommitOnScan.collectAsStateWithLifecycle()
    val lastSummary by viewModel.lastBatchSummary.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Continuous Camera, 1 = Barcode Gun / Text, 2 = Gallery Multi-Photo, 3 = Demo Presets
    var commitStrategy by remember { mutableStateOf(BatchCommitStrategy.UPDATE_EXISTING_RECORD) }
    var itemToEdit by remember { mutableStateOf<BatchScannedMedicineItem?>(null) }
    var showSummaryDialog by remember { mutableStateOf(false) }
    var lastScannedFeedback by remember { mutableStateOf<String?>(null) }

    // Camera & Permissions
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            hasCameraPermission = granted
            if (!granted) {
                Toast.makeText(context, "Camera permission required for QR scanning", Toast.LENGTH_SHORT).show()
            }
        }
    )

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // Camera control states
    var isTorchOn by remember { mutableStateOf(false) }
    var cameraSelector by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }
    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    var cameraControl: androidx.camera.core.CameraControl? by remember { mutableStateOf(null) }
    var isCapturing by remember { mutableStateOf(false) }

    // Rapid hardware / text input state
    var rapidInputText by remember { mutableStateOf("") }
    var multiLineInputText by remember { mutableStateOf("") }

    // Multi-photo gallery picker
    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                Toast.makeText(context, "Processing ${uris.size} medicine packaging photos...", Toast.LENGTH_SHORT).show()
                for (uri in uris) {
                    try {
                        val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                        val bitmap = BitmapFactory.decodeStream(inputStream)
                        if (bitmap != null) {
                            // Try local QR decode first
                            val qrResult = PharmaQrParser.decodeFromBitmap(bitmap)
                            if (qrResult != null && qrResult.isNotBlank()) {
                                viewModel.processScannedQrPayload(qrResult)
                            } else {
                                // Fallback to Gemini AI OCR
                                val outputStream = ByteArrayOutputStream()
                                bitmap.compress(Bitmap.CompressFormat.JPEG, 80, outputStream)
                                val base64 = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                                viewModel.scanBatchPackagingPhoto(base64)
                            }
                        }
                    } catch (e: Exception) {
                        // Continue to next photo
                    }
                }
            }
        }
    }

    // Realistic Demo QR Presets for rapid 1-click test simulation
    val demoPresets = listOf(
        Pair("Augmentin 625 Duo (GS1 2D)", "(01)08901030009821(17)281231(10)AG-9820(21)77123"),
        Pair("Dolo 650mg (Pharma KV)", "MED=Dolo 650;BATCH=DL2027A;EXP=09/27;MRP=34.50;RATE=22.00;QTY=25;MFG=Micro Labs"),
        Pair("Pan-D Capsule (GS1 2D)", "(01)08901234567890(17)271031(10)PD-7721(21)99812"),
        Pair("Azithromycin 500 (JSON)", "{\"name\":\"Azithral 500\",\"batch\":\"AZ-554\",\"expiry\":\"04/28\",\"mrp\":119.50,\"purchaseRate\":78.00,\"qty\":40,\"manufacturer\":\"Alembic\"}"),
        Pair("Telma 40 (Pharma KV)", "MED:Telma 40 | BATCH:TL-4402 | EXP:11/2027 | MRP:145.00 | RATE:98.00 | QTY:30 | MFG:Glenmark"),
        Pair("Montair-LC (GS1 2D)", "(01)08901112223334(17)280630(10)MLC-8901(21)44551")
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .testTag("batch_qr_scanner_dialog"),
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF0284C7),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.padding(8.dp)
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Batch QR Scanner",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFF16A34A)
                                        ) {
                                            Text(
                                                text = "SUCCESSION MODE",
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Scan multiple medicine QR codes rapidly to update batch & expiry",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Controls bar: Auto-Commit Toggle + Queue Status
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (autoCommit) Icons.Default.Bolt else Icons.Default.FactCheck,
                                    contentDescription = null,
                                    tint = if (autoCommit) Color(0xFFD97706) else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (autoCommit) "Auto-Commit (Instant Save)" else "Batch Review Queue",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Switch(
                                checked = autoCommit,
                                onCheckedChange = { viewModel.toggleAutoCommit(it) },
                                thumbContent = {
                                    Icon(
                                        imageVector = if (autoCommit) Icons.Default.Check else Icons.Default.List,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Input Mode Tabs
                        TabRow(
                            selectedTabIndex = selectedTab,
                            containerColor = Color.Transparent,
                            divider = {}
                        ) {
                            Tab(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                text = { Text("📹 Camera", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            )
                            Tab(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                text = { Text("⌨️ Gun / Text", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            )
                            Tab(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                text = { Text("🖼️ Multi-Photos", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            )
                            Tab(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                text = { Text("🧪 Presets", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Strategy Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Update Mode:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilterChip(
                                    selected = commitStrategy == BatchCommitStrategy.UPDATE_EXISTING_RECORD,
                                    onClick = { commitStrategy = BatchCommitStrategy.UPDATE_EXISTING_RECORD },
                                    label = { Text("Update & Add Stock", fontSize = 11.sp) }
                                )
                                FilterChip(
                                    selected = commitStrategy == BatchCommitStrategy.REPLACE_STOCK_WITH_VERIFIED,
                                    onClick = { commitStrategy = BatchCommitStrategy.REPLACE_STOCK_WITH_VERIFIED },
                                    label = { Text("Exact Physical Count", fontSize = 11.sp) }
                                )
                            }
                        }

                        // Main Commit Button & Clear Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (batchItems.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { viewModel.clearBatchScanQueue() },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(Icons.Default.DeleteSweep, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Clear (${batchItems.size})")
                                }
                            }

                            Button(
                                onClick = {
                                    viewModel.commitAllBatchScannedItems(
                                        strategy = commitStrategy,
                                        onSuccess = { summary ->
                                            showSummaryDialog = true
                                            Toast.makeText(
                                                context,
                                                "✅ Applied updates to ${summary.totalUpdated} medicines (${summary.totalQuantityAdjusted} units)!",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        },
                                        onError = { err ->
                                            Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                enabled = batchItems.isNotEmpty() && !isProcessing,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                            ) {
                                if (isProcessing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Applying Updates...")
                                } else {
                                    Icon(Icons.Default.CloudDone, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (batchItems.isEmpty()) "Scan Medicines to Begin" else "Apply Updates (${batchItems.size} Items)",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                // Top Live Scanning View Area (Tab-dependent)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .background(Color.Black)
                ) {
                    when (selectedTab) {
                        0 -> {
                            // CONTINUOUS CAMERA VIEW
                            if (hasCameraPermission) {
                                ContinuousCameraScanView(
                                    isTorchOn = isTorchOn,
                                    cameraSelector = cameraSelector,
                                    isCapturing = isCapturing,
                                    onCaptureReady = { capture, control ->
                                        imageCapture = capture
                                        cameraControl = control
                                    },
                                    onQrCodeDecoded = { qrText ->
                                        lastScannedFeedback = qrText
                                        viewModel.processScannedQrPayload(
                                            payload = qrText,
                                            onSuccess = { item ->
                                                Toast.makeText(
                                                    context,
                                                    "⚡ Scanned: ${item.medicineName.ifBlank { item.scannedBatchNumber }} (Batch: ${item.scannedBatchNumber}, Exp: ${item.scannedExpiryDate})",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        )
                                    }
                                )

                                // Camera Controls Overlay
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            isTorchOn = !isTorchOn
                                            cameraControl?.enableTorch(isTorchOn)
                                        },
                                        colors = IconButtonDefaults.iconButtonColors(
                                            containerColor = if (isTorchOn) Color(0xFFFBBF24) else Color.Black.copy(alpha = 0.6f)
                                        )
                                    ) {
                                        Icon(
                                            imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                            contentDescription = "Torch",
                                            tint = if (isTorchOn) Color.Black else Color.White
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                                                CameraSelector.DEFAULT_FRONT_CAMERA
                                            } else {
                                                CameraSelector.DEFAULT_BACK_CAMERA
                                            }
                                        },
                                        colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.6f))
                                    ) {
                                        Icon(Icons.Default.FlipCameraAndroid, contentDescription = "Flip Camera", tint = Color.White)
                                    }
                                }

                                // Quick Snap Shutter Button for packaging that needs high-res OCR
                                FloatingActionButton(
                                    onClick = {
                                        imageCapture?.let { capture ->
                                            isCapturing = true
                                            CameraHelper.takePicture(
                                                imageCapture = capture,
                                                context = context,
                                                onImageCaptured = { base64Image ->
                                                    isCapturing = false
                                                    // Try ZXing decode from bitmap first
                                                    val decodedBytes = Base64.decode(base64Image, Base64.DEFAULT)
                                                    val bitmap = BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
                                                    val qr = PharmaQrParser.decodeFromBitmap(bitmap)
                                                    if (qr != null && qr.isNotBlank()) {
                                                        viewModel.processScannedQrPayload(qr)
                                                    } else {
                                                        // Fallback to Gemini AI OCR
                                                        viewModel.scanBatchPackagingPhoto(base64Image)
                                                    }
                                                },
                                                onError = {
                                                    isCapturing = false
                                                    Toast.makeText(context, "Capture failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 12.dp)
                                        .size(52.dp),
                                    containerColor = Color(0xFF0284C7),
                                    contentColor = Color.White,
                                    shape = CircleShape
                                ) {
                                    if (isCapturing) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
                                    } else {
                                        Icon(Icons.Default.CameraAlt, contentDescription = "Snap & Scan")
                                    }
                                }
                            } else {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.VideocamOff, contentDescription = null, tint = Color.White, modifier = Modifier.size(40.dp))
                                        Text("Camera permission required", color = Color.White, fontWeight = FontWeight.Bold)
                                        Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                                            Text("Grant Permission")
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            // HARDWARE SCANNER / RAPID TEXT INPUT
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(16.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "⌨️ USB / Bluetooth Laser Gun or Fast Code Entry",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                OutlinedTextField(
                                    value = rapidInputText,
                                    onValueChange = { rapidInputText = it },
                                    label = { Text("Scan / Type QR Payload & press Enter") },
                                    placeholder = { Text("e.g. (01)08901030009821(17)281231(10)B9921") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("rapid_batch_input_field"),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Ascii,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            if (rapidInputText.isNotBlank()) {
                                                viewModel.processScannedQrPayload(rapidInputText)
                                                rapidInputText = ""
                                            }
                                        }
                                    ),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                if (rapidInputText.isNotBlank()) {
                                                    viewModel.processScannedQrPayload(rapidInputText)
                                                    rapidInputText = ""
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.AddCircle, contentDescription = "Add", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            val clip = clipboard.primaryClip
                                            if (clip != null && clip.itemCount > 0) {
                                                val pasted = clip.getItemAt(0).text.toString()
                                                if (pasted.isNotBlank()) {
                                                    viewModel.processMultiLineOrPastedPayloads(
                                                        pasted,
                                                        onSuccess = { count ->
                                                            Toast.makeText(context, "Added $count items from clipboard!", Toast.LENGTH_SHORT).show()
                                                        }
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Paste All")
                                    }

                                    Button(
                                        onClick = {
                                            if (rapidInputText.isNotBlank()) {
                                                viewModel.processScannedQrPayload(rapidInputText)
                                                rapidInputText = ""
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Add Item")
                                    }
                                }
                            }
                        }

                        2 -> {
                            // MULTI-PHOTO GALLERY PICKER
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Collections,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Batch Upload Packaging Photos",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Select 5-20 medicine box/strip photos at once for AI batch analysis",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = { multiPhotoPicker.launch("image/*") },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Pick Multiple Photos from Gallery")
                                }
                            }
                        }

                        3 -> {
                            // RAPID TEST PRESETS FOR SUCCESSIVE SIMULATION
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(12.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "⚡ 1-Tap Successive QR Simulators",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Tap any preset below in succession to simulate rapid continuous barcode/QR scanning:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                demoPresets.forEach { (label, payload) ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                viewModel.processScannedQrPayload(
                                                    payload = payload,
                                                    onSuccess = { item ->
                                                        Toast.makeText(
                                                            context,
                                                            "⚡ Added: ${item.medicineName} (${item.scannedBatchNumber})",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                )
                                            },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(text = label, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                Text(
                                                    text = payload,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = MaterialTheme.colorScheme.outline
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = {
                                                    viewModel.processScannedQrPayload(payload)
                                                },
                                                shape = RoundedCornerShape(6.dp),
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text("Scan +", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Scanned Items Queue Header & Metrics
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Scanned Queue (${batchItems.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            if (batchItems.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF16A34A).copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, Color(0xFF16A34A))
                                ) {
                                    val matchedCount = batchItems.count { it.isDatabaseMatched }
                                    Text(
                                        text = "$matchedCount / ${batchItems.size} Matched in DB",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF16A34A),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        if (batchItems.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val reportText = buildString {
                                        append("🏥 HEALTH CARE - Batch QR Scan Update Log\n")
                                        append("📅 Date: ${SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())}\n")
                                        append("📦 Total Scanned: ${batchItems.size} Items\n\n")
                                        batchItems.forEachIndexed { i, item ->
                                            append("${i + 1}. ${item.medicineName}\n")
                                            append("   - Batch: ${item.scannedBatchNumber}\n")
                                            append("   - Expiry: ${item.scannedExpiryDate} (${item.expiryAlertLabel})\n")
                                            append("   - Qty Update: +${item.quantityToUpdate} units\n")
                                            append("   - MRP: ₹${item.mrp} | Rate: ₹${item.purchaseRate}\n\n")
                                        }
                                    }
                                    val sendIntent = Intent().apply {
                                        action = Intent.ACTION_SEND
                                        putExtra(Intent.EXTRA_TEXT, reportText)
                                        type = "text/plain"
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Batch Scan Log"))
                                }
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Share Log", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                // Scanned Items List
                if (batchItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.QrCodeScanner,
                                    contentDescription = null,
                                    modifier = Modifier.padding(16.dp),
                                    tint = MaterialTheme.colorScheme.outline
                                )
                            }
                            Text(
                                text = "No Medicine QR Codes Scanned Yet",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Point camera at medicine strips or 2D QR boxes in succession. Each scanned item will appear here live.",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(batchItems, key = { it.id }) { item ->
                            BatchScannedItemCard(
                                item = item,
                                onEditClick = { itemToEdit = item },
                                onQuantityChange = { newQty ->
                                    viewModel.updateBatchScannedItem(item.copy(quantityToUpdate = newQty))
                                },
                                onDeleteClick = { viewModel.removeBatchScannedItem(item.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Edit Item Dialog
    itemToEdit?.let { item ->
        EditBatchScannedItemDialog(
            item = item,
            onDismiss = { itemToEdit = null },
            onSave = { updatedItem ->
                viewModel.updateBatchScannedItem(updatedItem)
                itemToEdit = null
            }
        )
    }

    // Summary Dialog
    if (showSummaryDialog && lastSummary != null) {
        BatchSummaryReportDialog(
            summary = lastSummary!!,
            items = batchItems,
            onDismiss = { showSummaryDialog = false }
        )
    }
}

@Composable
fun BatchScannedItemCard(
    item: BatchScannedMedicineItem,
    onEditClick: () -> Unit,
    onQuantityChange: (Int) -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEditClick() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (item.status) {
                BatchUpdateStatus.COMMITTED, BatchUpdateStatus.AUTO_APPLIED -> Color(0xFFF0FDF4)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = 1.dp,
            color = when (item.status) {
                BatchUpdateStatus.COMMITTED, BatchUpdateStatus.AUTO_APPLIED -> Color(0xFF16A34A)
                else -> MaterialTheme.colorScheme.outlineVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (item.isDatabaseMatched) Color(0xFF16A34A).copy(alpha = 0.15f) else Color(0xFF0284C7).copy(alpha = 0.15f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (item.isDatabaseMatched) Icons.Default.Inventory2 else Icons.Default.AddBox,
                            contentDescription = null,
                            tint = if (item.isDatabaseMatched) Color(0xFF16A34A) else Color(0xFF0284C7),
                            modifier = Modifier.padding(6.dp)
                        )
                    }
                    Column {
                        Text(
                            text = item.medicineName.ifBlank { "Scanned Pharma Item" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (item.manufacturer.isNotBlank()) {
                            Text(
                                text = item.manufacturer,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (item.isNearExpiryOrExpired) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFDC2626)
                        ) {
                            Text(
                                text = item.expiryAlertLabel,
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Batch & Expiry Comparison / Update Grid
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Batch Info
                Column {
                    Text("Batch No.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = item.scannedBatchNumber,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp
                    )
                }

                // Expiry Info
                Column {
                    Text("Expiry Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = item.scannedExpiryDate,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (item.isNearExpiryOrExpired) Color(0xFFDC2626) else Color(0xFF16A34A),
                        fontSize = 13.sp
                    )
                }

                // Current Inventory Comparison
                if (item.isDatabaseMatched && item.existingInventoryBatch.isNotBlank()) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Current In Stock", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        Text(
                            text = "${item.existingInventoryStock} units (B:${item.existingInventoryBatch})",
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Pricing & Quantity Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (item.mrp > 0) {
                        Text(
                            text = "MRP: ₹${String.format(Locale.US, "%.2f", item.mrp)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (item.purchaseRate > 0) {
                        Text(
                            text = "Rate: ₹${String.format(Locale.US, "%.2f", item.purchaseRate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                // Quantity Adjuster
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Qty:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    IconButton(
                        onClick = { if (item.quantityToUpdate > 1) onQuantityChange(item.quantityToUpdate - 1) },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Default.RemoveCircleOutline, contentDescription = "-1", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = "${item.quantityToUpdate}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    IconButton(
                        onClick = { onQuantityChange(item.quantityToUpdate + 1) },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = "+1", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ContinuousCameraScanView(
    isTorchOn: Boolean,
    cameraSelector: CameraSelector,
    isCapturing: Boolean,
    onCaptureReady: (ImageCapture, androidx.camera.core.CameraControl) -> Unit,
    onQrCodeDecoded: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var lastScannedCode by remember { mutableStateOf("") }
    var lastScanTime by remember { mutableLongStateOf(0L) }

    // Animated scan line effect
    val infiniteTransition = rememberInfiniteTransition(label = "scan_laser")
    val laserOffset by infiniteTransition.animateFloat(
        initialValue = 0.1f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_pos"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                    val imageCapture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()

                    val imageAnalysis = androidx.camera.core.ImageAnalysis.Builder()
                        .setBackpressureStrategy(androidx.camera.core.ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    imageAnalysis.setAnalyzer(ContextCompat.getMainExecutor(ctx)) { imageProxy ->
                        try {
                            val now = System.currentTimeMillis()
                            // Scan throttle: 1.5 seconds cooldown for identical QR code
                            val buffer = imageProxy.planes[0].buffer
                            val data = ByteArray(buffer.remaining())
                            buffer.get(data)

                            // Fast luminance decode from Y plane buffer
                            val width = imageProxy.width
                            val height = imageProxy.height
                            val source = com.google.zxing.PlanarYUVLuminanceSource(
                                data, width, height, 0, 0, width, height, false
                            )
                            val binaryBitmap = com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source))
                            val reader = com.google.zxing.MultiFormatReader()
                            val hints = mapOf(
                                com.google.zxing.DecodeHintType.TRY_HARDER to true,
                                com.google.zxing.DecodeHintType.POSSIBLE_FORMATS to listOf(
                                    com.google.zxing.BarcodeFormat.QR_CODE,
                                    com.google.zxing.BarcodeFormat.DATA_MATRIX,
                                    com.google.zxing.BarcodeFormat.CODE_128,
                                    com.google.zxing.BarcodeFormat.EAN_13,
                                    com.google.zxing.BarcodeFormat.EAN_8
                                )
                            )
                            val result = reader.decode(binaryBitmap, hints)
                            val text = result?.text?.trim()
                            if (!text.isNullOrBlank()) {
                                if (text != lastScannedCode || (now - lastScanTime) > 1800) {
                                    lastScannedCode = text
                                    lastScanTime = now
                                    onQrCodeDecoded(text)
                                }
                            }
                        } catch (e: Exception) {
                            // Not found in this frame - normal behavior
                        } finally {
                            imageProxy.close()
                        }
                    }

                    try {
                        cameraProvider.unbindAll()
                        val camera = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview,
                            imageCapture,
                            imageAnalysis
                        )
                        onCaptureReady(imageCapture, camera.cameraControl)
                    } catch (e: Exception) {
                        // Error binding camera
                    }
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        // Viewfinder Target Frame Overlay
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(200.dp)
                .border(BorderStroke(2.dp, Color(0xFF0284C7)), RoundedCornerShape(16.dp))
        ) {
            // Animated Laser Scan Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.02f)
                    .align(Alignment.TopCenter)
                    .offset(y = (200 * laserOffset).dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color(0xFF38BDF8), Color(0xFF0284C7), Color.Transparent)
                        )
                    )
            )
        }

        // Live guidance hint
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.Black.copy(alpha = 0.65f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp)
        ) {
            Text(
                text = "⚡ Continuous succession scanning active",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun EditBatchScannedItemDialog(
    item: BatchScannedMedicineItem,
    onDismiss: () -> Unit,
    onSave: (BatchScannedMedicineItem) -> Unit
) {
    var name by remember { mutableStateOf(item.medicineName) }
    var manufacturer by remember { mutableStateOf(item.manufacturer) }
    var batch by remember { mutableStateOf(item.scannedBatchNumber) }
    var expiry by remember { mutableStateOf(item.scannedExpiryDate) }
    var mrpStr by remember { mutableStateOf(if (item.mrp > 0) item.mrp.toString() else "") }
    var rateStr by remember { mutableStateOf(if (item.purchaseRate > 0) item.purchaseRate.toString() else "") }
    var qtyStr by remember { mutableStateOf(item.quantityToUpdate.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Batch Details", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Medicine Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = manufacturer,
                    onValueChange = { manufacturer = it },
                    label = { Text("Manufacturer") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = batch,
                        onValueChange = { batch = it },
                        label = { Text("Batch No.") },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = expiry,
                        onValueChange = { expiry = it },
                        label = { Text("Expiry (MM/yyyy)") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text("Qty Update") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = mrpStr,
                        onValueChange = { mrpStr = it },
                        label = { Text("MRP (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = rateStr,
                    onValueChange = { rateStr = it },
                    label = { Text("Purchase Rate (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val normalizedExp = PharmaQrParser.normalizeExpiryDate(expiry)
                    val (isRisk, alertLabel) = PharmaQrParser.evaluateExpiryRisk(normalizedExp)
                    val updated = item.copy(
                        medicineName = name,
                        manufacturer = manufacturer,
                        scannedBatchNumber = batch,
                        scannedExpiryDate = normalizedExp,
                        quantityToUpdate = qtyStr.toIntOrNull() ?: item.quantityToUpdate,
                        mrp = mrpStr.toDoubleOrNull() ?: item.mrp,
                        purchaseRate = rateStr.toDoubleOrNull() ?: item.purchaseRate,
                        isNearExpiryOrExpired = isRisk,
                        expiryAlertLabel = alertLabel
                    )
                    onSave(updated)
                }
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BatchSummaryReportDialog(
    summary: BatchProcessingSummary,
    items: List<BatchScannedMedicineItem>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF16A34A))
                Text("Batch Updates Applied", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Inventory database has been updated with the scanned batch details and expiry dates.",
                    style = MaterialTheme.typography.bodySmall
                )

                // Stats Cards Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                        border = BorderStroke(1.dp, Color(0xFF16A34A).copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Updated", style = MaterialTheme.typography.labelSmall, color = Color(0xFF16A34A))
                            Text("${summary.totalUpdated} Meds", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                        border = BorderStroke(1.dp, Color(0xFF0284C7).copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Units Added", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0284C7))
                            Text("+${summary.totalQuantityAdjusted} Pcs", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }

                if (summary.expiredCount > 0 || summary.nearExpiryCount > 0) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
                        border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(20.dp))
                            Text(
                                text = "Expiry Alerts: ${summary.expiredCount} Expired, ${summary.nearExpiryCount} Near Expiry",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}
