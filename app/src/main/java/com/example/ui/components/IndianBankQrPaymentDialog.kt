package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.QrCodeGenerator
import java.text.NumberFormat
import java.util.Locale

@Composable
fun IndianBankQrPaymentDialog(
    partyName: String = "HEALTH CARE Customer",
    partyPhone: String = "",
    initialAmount: Double = 0.0,
    invoiceNo: String = "",
    vpa: String = QrCodeGenerator.DEFAULT_UPI_VPA,
    payeeName: String = QrCodeGenerator.DEFAULT_PAYEE_NAME,
    onDismiss: () -> Unit,
    onPaymentConfirmed: ((amount: Double, paymentMode: String, refNo: String) -> Unit)? = null
) {
    val context = LocalContext.current
    var amountStr by remember { mutableStateOf(if (initialAmount > 0) String.format(Locale.US, "%.2f", initialAmount) else "") }
    var referenceNumber by remember { mutableStateOf("") }
    var selectedPaymentMode by remember { mutableStateOf("UPI") } // UPI, CASH, NEFT/RTGS, CHEQUE
    var showRecordConfirmation by remember { mutableStateOf(false) }

    val currentAmount = amountStr.toDoubleOrNull() ?: 0.0
    val currencyFormat = remember { NumberFormat.getCurrencyInstance(Locale("en", "IN")) }

    val upiUri = remember(vpa, payeeName, currentAmount, invoiceNo, partyName) {
        val note = if (invoiceNo.isNotBlank()) "Invoice $invoiceNo Payment - $partyName" else "Medical Bill Payment - $partyName"
        QrCodeGenerator.createUpiUri(
            vpa = vpa,
            payeeName = payeeName,
            amount = if (currentAmount > 0) currentAmount else null,
            transactionNote = note
        )
    }

    val qrBitmap = remember(upiUri) {
        QrCodeGenerator.generateQrImageBitmap(upiUri, sizePx = 640)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .shadow(16.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Indian Bank Official Style Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0D3B66)) // Indian Bank Deep Navy
                        .padding(horizontal = 20.dp, vertical = 16.dp)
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
                                color = Color(0xFFF4D06F), // Gold accent
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = Color(0xFF0D3B66),
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "ইন্ডিয়ান ব্যাংক • Indian Bank",
                                    color = Color(0xFFF4D06F),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Indian Bank QR Code",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .background(Color.White.copy(alpha = 0.2f), CircleShape)
                                .size(32.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Payee Information Banner
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8F9FA)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE0E0E0))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Name: $payeeName",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF1E293B)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Pay Directly to: $vpa",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF0284C7)
                                )
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("UPI VPA", vpa)
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "UPI ID copied: $vpa", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = "Copy VPA",
                                        tint = Color(0xFF0284C7),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (partyName.isNotBlank() && partyName != "HEALTH CARE Customer") {
                                Text(
                                    text = "Party: $partyName ${if (invoiceNo.isNotBlank()) "• Bill: #$invoiceNo" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // QR Code Frame
                    Box(
                        modifier = Modifier
                            .size(260.dp)
                            .shadow(8.dp, RoundedCornerShape(20.dp))
                            .background(Color.White, RoundedCornerShape(20.dp))
                            .border(2.dp, Color(0xFF0D3B66).copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (qrBitmap != null) {
                            Image(
                                bitmap = qrBitmap,
                                contentDescription = "Indian Bank UPI QR Code",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        } else {
                            CircularProgressIndicator(color = Color(0xFF0D3B66))
                        }
                    }

                    // Supported Apps Banner (Matches Image Exactly)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF1F5F9))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Scan and Pay Using",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF475569)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UpiAppBadge(name = "IndOASIS", bg = Color(0xFF0D3B66), textColor = Color(0xFFF4D06F))
                                UpiAppBadge(name = "BHIM", bg = Color(0xFF00796B), textColor = Color.White)
                                UpiAppBadge(name = "Paytm", bg = Color(0xFF00B9F1), textColor = Color.White)
                                UpiAppBadge(name = "PhonePe", bg = Color(0xFF5F259F), textColor = Color.White)
                                UpiAppBadge(name = "GPay", bg = Color(0xFF4285F4), textColor = Color.White)
                            }
                        }
                    }

                    // Amount Input & Quick Chips
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = amountStr,
                            onValueChange = { amountStr = it },
                            label = { Text("Payment Amount (₹)") },
                            prefix = { Text("₹ ", fontWeight = FontWeight.Bold, color = Color(0xFF0D3B66)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (initialAmount > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SuggestionChip(
                                    onClick = { amountStr = String.format(Locale.US, "%.2f", initialAmount) },
                                    label = { Text("Full Due: ${currencyFormat.format(initialAmount)}") },
                                    modifier = Modifier.weight(1f)
                                )
                                SuggestionChip(
                                    onClick = { amountStr = String.format(Locale.US, "%.2f", initialAmount / 2.0) },
                                    label = { Text("50% Part: ${currencyFormat.format(initialAmount / 2.0)}") },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Primary Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // 1-Click Launch UPI App Intent
                        Button(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiUri))
                                    context.startActivity(Intent.createChooser(intent, "Pay via Indian Bank UPI"))
                                } catch (e: Exception) {
                                    Toast.makeText(context, "No UPI app found on device", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D3B66))
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open UPI App", fontWeight = FontWeight.Bold)
                        }

                        // Share via WhatsApp / SMS
                        OutlinedButton(
                            onClick = {
                                val shareText = buildString {
                                    append("🏥 *M/S HEALTH CARE* - Payment Request\n")
                                    if (partyName.isNotBlank()) append("Party: $partyName\n")
                                    if (currentAmount > 0) append("Amount: ₹${String.format(Locale.US, "%.2f", currentAmount)}\n")
                                    append("Pay to UPI ID: $vpa\n")
                                    append("Pay Link: $upiUri\n")
                                    append("Supported Apps: IndOASIS, PhonePe, Google Pay, Paytm, BHIM")
                                }
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share Payment Request"))
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share QR / Link")
                        }
                    }

                    // Direct Ledger Reconciliation Button
                    if (onPaymentConfirmed != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        
                        Button(
                            onClick = { showRecordConfirmation = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)) // Forest Green
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Record Instant Settlement (খাতা জমা)", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    if (showRecordConfirmation && onPaymentConfirmed != null) {
        AlertDialog(
            onDismissRequest = { showRecordConfirmation = false },
            title = { Text("Confirm Payment Settlement", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Record ₹${String.format(Locale.US, "%.2f", currentAmount)} against $partyName?")
                    
                    OutlinedTextField(
                        value = referenceNumber,
                        onValueChange = { referenceNumber = it },
                        label = { Text("UPI Ref / UTR / Cheque No (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("UPI", "CASH", "NEFT", "CHEQUE").forEach { mode ->
                            FilterChip(
                                selected = selectedPaymentMode == mode,
                                onClick = { selectedPaymentMode = mode },
                                label = { Text(mode, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRecordConfirmation = false
                        onPaymentConfirmed(currentAmount, selectedPaymentMode, referenceNumber)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32))
                ) {
                    Text("Confirm & Update Ledger")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecordConfirmation = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun UpiAppBadge(name: String, bg: Color, textColor: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg,
        shadowElevation = 1.dp
    ) {
        Text(
            text = name,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
