package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.models.*
import com.example.ui.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationDialog(
    initialInvoice: ParsedInvoice,
    viewModel: MainViewModel,
    onConfirm: (ParsedInvoice) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var supplierName by remember { mutableStateOf(initialInvoice.supplierName) }
    var supplierGstin by remember { mutableStateOf(initialInvoice.supplierGstin) }
    var totalAmount by remember { mutableStateOf(initialInvoice.totalAmount.toString()) }
    
    val medicines = remember { mutableStateListOf(*initialInvoice.medicines.toTypedArray()) }
    val packScannedIndices = remember { mutableStateMapOf<Int, Boolean>() }

    var scanningMedicineIndex by remember { mutableStateOf<Int?>(null) }
    var isScanningPackLocal by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Verify Purchase Bill") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Discard")
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                val verified = ParsedInvoice(
                                    supplierName = supplierName,
                                    supplierGstin = supplierGstin,
                                    totalAmount = totalAmount.toDoubleOrNull() ?: 0.0,
                                    totalGst = initialInvoice.totalGst,
                                    medicines = medicines.toList()
                                )
                                onConfirm(verified)
                            },
                            enabled = !isScanningPackLocal
                        ) {
                            Text("Confirm & Save", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    "Supplier & Invoice Summary",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OutlinedTextField(
                                    value = supplierName,
                                    onValueChange = { supplierName = it },
                                    label = { Text("Supplier Name") },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = supplierGstin,
                                        onValueChange = { supplierGstin = it },
                                        label = { Text("GSTIN") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = totalAmount,
                                        onValueChange = { totalAmount = it },
                                        label = { Text("Bill Total (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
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
                                "Medicines (${medicines.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Scan pack if Bill has wrong MRP/Exp",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }

                    itemsIndexed(medicines) { index, medicine ->
                        val isScanned = packScannedIndices[index] == true
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isScanned)
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                else
                                    MaterialTheme.colorScheme.surface
                            ),
                            border = if (isScanned)
                                androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            else
                                androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Item #${index + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (isScanned) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primary,
                                            shape = RoundedCornerShape(16.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    "Pack OCR Verified",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = medicine.name,
                                    onValueChange = { medicines[index] = medicine.copy(name = it) },
                                    label = { Text("Medicine Name") },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = medicine.manufacturer,
                                    onValueChange = { medicines[index] = medicine.copy(manufacturer = it) },
                                    label = { Text("Manufacturer") },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = medicine.batch,
                                        onValueChange = { medicines[index] = medicine.copy(batch = it) },
                                        label = { Text("Batch No") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = medicine.expiry,
                                        onValueChange = { medicines[index] = medicine.copy(expiry = it) },
                                        label = { Text("Expiry (MM/yyyy)") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = if (medicine.mrp == 0.0) "" else medicine.mrp.toString(),
                                        onValueChange = { medicines[index] = medicine.copy(mrp = it.toDoubleOrNull() ?: 0.0) },
                                        label = { Text("Printed MRP (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = if (medicine.purchaseRate == 0.0) "" else medicine.purchaseRate.toString(),
                                        onValueChange = { medicines[index] = medicine.copy(purchaseRate = it.toDoubleOrNull() ?: 0.0) },
                                        label = { Text("P.Rate (₹)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = if (medicine.qty == 0) "" else medicine.qty.toString(),
                                        onValueChange = { medicines[index] = medicine.copy(qty = it.toIntOrNull() ?: 0) },
                                        label = { Text("Qty") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Button(
                                    onClick = {
                                        scanningMedicineIndex = index
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isScanned)
                                            MaterialTheme.colorScheme.secondary
                                        else
                                            MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (isScanned)
                                            MaterialTheme.colorScheme.onSecondary
                                        else
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                ) {
                                    Icon(
                                        if (isScanned) Icons.Default.DocumentScanner else Icons.Default.PhotoCamera,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        if (isScanned)
                                            "Re-scan Physical Pack (MRP / Batch / Exp)"
                                        else
                                            "📷 Scan Physical Pack to Fix MRP/Batch/Exp",
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                if (isScanningPackLocal) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    CircularProgressIndicator()
                                    Text(
                                        "Scanning Physical Medicine Pack...",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        "Extracting real printed MRP, Expiry, Batch & Name via Gemini OCR...",
                                        style = MaterialTheme.typography.bodySmall,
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

    scanningMedicineIndex?.let { targetIndex ->
        val currentMed = medicines.getOrNull(targetIndex)
        CameraView(
            title = "Scan Pack: ${currentMed?.name?.ifBlank { "Item #${targetIndex + 1}" }}",
            hintText = "Point camera at the physical medicine strip/box.\nEnsure MRP, Expiry date, and Batch No. are in focus.",
            onImageCaptured = { base64 ->
                scanningMedicineIndex = null
                isScanningPackLocal = true
                viewModel.scanProductPack(
                    base64Image = base64,
                    onSuccess = { packInfo ->
                        isScanningPackLocal = false
                        val existing = medicines[targetIndex]
                        medicines[targetIndex] = existing.copy(
                            name = if (packInfo.name.isNotBlank()) packInfo.name else existing.name,
                            manufacturer = if (packInfo.manufacturer.isNotBlank()) packInfo.manufacturer else existing.manufacturer,
                            batch = if (packInfo.batch.isNotBlank()) packInfo.batch else existing.batch,
                            expiry = if (packInfo.expiry.isNotBlank()) packInfo.expiry else existing.expiry,
                            mrp = if (packInfo.mrp > 0.0) packInfo.mrp else existing.mrp
                        )
                        packScannedIndices[targetIndex] = true
                        Toast.makeText(
                            context,
                            "Pack Scanned! MRP: ₹${packInfo.mrp}, Batch: ${packInfo.batch}, Exp: ${packInfo.expiry}",
                            Toast.LENGTH_LONG
                        ).show()
                    },
                    onError = { error ->
                        isScanningPackLocal = false
                        Toast.makeText(context, "Scan error: $error", Toast.LENGTH_SHORT).show()
                    }
                )
            },
            onError = {
                scanningMedicineIndex = null
                Toast.makeText(context, "Camera error: ${it.message}", Toast.LENGTH_SHORT).show()
            },
            onClose = {
                scanningMedicineIndex = null
            }
        )
    }
}
