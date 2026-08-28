package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.Medicine
import com.example.ui.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirestoreLowStockAlertHubDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lowStockThreshold by viewModel.lowStockThreshold.collectAsStateWithLifecycle()
    val cloudLowStockMedicines by viewModel.cloudLowStockMedicines.collectAsStateWithLifecycle()
    val localLowStockMedicines by viewModel.lowStockMedicines.collectAsStateWithLifecycle()
    val isCheckingCloudStock by viewModel.isCheckingCloudStock.collectAsStateWithLifecycle()
    val lastCloudStockCheckTime by viewModel.lastCloudStockCheckTime.collectAsStateWithLifecycle()
    val isAutoAlertEnabled by viewModel.isAutoCloudStockAlertEnabled.collectAsStateWithLifecycle()

    // Determine active display list (prefer cloud query if available, fallback to local low-stock)
    val displayList = remember(cloudLowStockMedicines, localLowStockMedicines) {
        if (cloudLowStockMedicines.isNotEmpty()) cloudLowStockMedicines else localLowStockMedicines
    }

    var selectedThreshold by remember(lowStockThreshold) { mutableStateOf(lowStockThreshold) }
    var showRestockDialogFor by remember { mutableStateOf<Medicine?>(null) }
    var restockQtyInput by remember { mutableStateOf("50") }

    // Initial check on dialog open if not done yet
    LaunchedEffect(Unit) {
        viewModel.checkFirestoreLowStock(context = context, triggerPush = false)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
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
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Cloud Low Stock & Alerts",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Automated Firestore stock query & push alerts",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Threshold & Auto-Notification Controls Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Threshold Limit: $selectedThreshold units",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Alerts trigger when stock is ≤ limit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(5, 10, 15, 25, 50).forEach { limit ->
                                    FilterChip(
                                        selected = selectedThreshold == limit,
                                        onClick = {
                                            selectedThreshold = limit
                                            viewModel.updateLowStockThreshold(limit, context)
                                        },
                                        label = { Text("$limit", fontSize = 12.sp) },
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                }
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (isAutoAlertEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = if (isAutoAlertEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Auto Push Notifications",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (isAutoAlertEnabled) "Real-time Firestore alerts active" else "Push alerts paused",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = isAutoAlertEnabled,
                                onCheckedChange = { isChecked ->
                                    viewModel.toggleAutoCloudStockAlert(isChecked, context)
                                    Toast.makeText(
                                        context,
                                        if (isChecked) "Auto Firestore stock push alerts enabled" else "Auto alerts disabled",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Action Bar: Query Firestore & Test Push Notification
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.checkFirestoreLowStock(
                                context = context,
                                triggerPush = true,
                                onComplete = { list ->
                                    Toast.makeText(
                                        context,
                                        "Firestore query complete: ${list.size} low stock products found",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            )
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        enabled = !isCheckingCloudStock
                    ) {
                        if (isCheckingCloudStock) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Querying...", fontSize = 13.sp)
                        } else {
                            Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Query Firestore", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.testPushNotification(context)
                            Toast.makeText(context, "Push notification sent to system tray!", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.SendToMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Push", fontSize = 13.sp)
                    }
                }

                // Last query status indicator
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (lastCloudStockCheckTime != null) {
                            "Last Checked: " + SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(lastCloudStockCheckTime!!))
                        } else "Real-time sync ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${displayList.size} items below threshold",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = if (displayList.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }

                // Summary Stats Card
                val outOfStockCount = displayList.count { it.stockQty == 0 }
                val totalReplenishEst = displayList.sumOf { (selectedThreshold * 2 - it.stockQty).coerceAtLeast(10) * it.purchaseRate }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (displayList.isEmpty()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                    ),
                    border = BorderStroke(1.dp, if (displayList.isEmpty()) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${displayList.size}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (displayList.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                            Text("Low Stock Items", style = MaterialTheme.typography.bodySmall)
                        }
                        Divider(
                            modifier = Modifier
                                .height(32.dp)
                                .width(1.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$outOfStockCount",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (outOfStockCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                            )
                            Text("Out of Stock", style = MaterialTheme.typography.bodySmall)
                        }
                        Divider(
                            modifier = Modifier
                                .height(32.dp)
                                .width(1.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "₹${String.format(Locale.US, "%.0f", totalReplenishEst)}",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text("Est. Reorder Cost", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Products List
                if (displayList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "All Stocks Healthy!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "No products found with stock levels ≤ $selectedThreshold units in Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayList, key = { it.id }) { med ->
                            LowStockProductAlertCard(
                                medicine = med,
                                threshold = selectedThreshold,
                                onRestockClick = {
                                    showRestockDialogFor = med
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Footer: Reorder via WhatsApp / Share & Dismiss
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (displayList.isNotEmpty()) {
                        Button(
                            onClick = {
                                val message = buildString {
                                    append("🚨 *URGENT PHARMA REORDER PO*\n")
                                    append("Wholesale Stock Depletion Alert (${SimpleDateFormat("dd-MMM-yyyy", Locale.getDefault()).format(Date())})\n\n")
                                    append("Please dispatch following critical medicines:\n\n")
                                    displayList.forEachIndexed { index, m ->
                                        val needed = (selectedThreshold * 3 - m.stockQty).coerceAtLeast(20)
                                        append("${index + 1}. *${m.name}* (Batch: ${m.batch.ifBlank { "N/A" }})\n")
                                        append("   Mfg: ${m.manufacturer} | Current Stock: ${m.stockQty} pcs | Req: *${needed} pcs*\n\n")
                                    }
                                    append("Kindly confirm stock availability and billing.")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, message)
                                    putExtra("jid", "whatsapp")
                                }
                                try {
                                    val shareIntent = Intent.createChooser(sendIntent, "Share Low Stock PO via WhatsApp")
                                    context.startActivity(shareIntent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Could not open share menu", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366))
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share Reorder PO", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }

                    FilledTonalButton(
                        onClick = onDismiss,
                        modifier = if (displayList.isNotEmpty()) Modifier.weight(0.5f) else Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }

    // Quick Restock Dialog
    if (showRestockDialogFor != null) {
        val med = showRestockDialogFor!!
        AlertDialog(
            onDismissRequest = { showRestockDialogFor = null },
            title = { Text("Restock ${med.name}", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Current Stock: ${med.stockQty} units (Batch: ${med.batch})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = restockQtyInput,
                        onValueChange = { restockQtyInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Quantity to Add") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(20, 50, 100, 200).forEach { qty ->
                            SuggestionChip(
                                onClick = { restockQtyInput = qty.toString() },
                                label = { Text("+$qty") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val addQty = restockQtyInput.toIntOrNull() ?: 0
                        if (addQty > 0) {
                            val updatedMed = med.copy(stockQty = med.stockQty + addQty)
                            viewModel.updateMedicine(updatedMed)
                            Toast.makeText(context, "Stock updated to ${updatedMed.stockQty} units!", Toast.LENGTH_SHORT).show()
                            // Re-query
                            viewModel.checkFirestoreLowStock(context, triggerPush = false)
                            showRestockDialogFor = null
                        }
                    }
                ) {
                    Text("Confirm Restock")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestockDialogFor = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun LowStockProductAlertCard(
    medicine: Medicine,
    threshold: Int,
    onRestockClick: () -> Unit
) {
    val isZero = medicine.stockQty == 0
    val isCritical = medicine.stockQty in 1..5

    val badgeColor = when {
        isZero -> MaterialTheme.colorScheme.error
        isCritical -> Color(0xFFE65100)
        else -> Color(0xFFF57F17)
    }

    val badgeText = when {
        isZero -> "OUT OF STOCK"
        isCritical -> "CRITICAL: ${medicine.stockQty} left"
        else -> "LOW: ${medicine.stockQty} left"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = medicine.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Mfg: ${medicine.manufacturer} • Batch: ${medicine.batch.ifBlank { "N/A" }} • Exp: ${medicine.expiry}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = badgeColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor
                    )
                }
            }

            if (medicine.composition.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Salt: ${medicine.composition}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text("Purchase Rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${String.format(Locale.US, "%.2f", medicine.purchaseRate)}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                    Column {
                        Text("Wholesale Rate", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("₹${String.format(Locale.US, "%.2f", medicine.wholesaleRate)}", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                    Column {
                        Text("Deficit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("-${(threshold - medicine.stockQty).coerceAtLeast(0)} units", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                    }
                }

                FilledTonalButton(
                    onClick = onRestockClick,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restock", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
