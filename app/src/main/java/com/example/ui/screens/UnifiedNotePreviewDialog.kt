package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.NumberToWords
import com.example.util.PdfGenerator
import com.example.util.UnifiedNotePrintModel
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun UnifiedNotePreviewDialog(
    model: UnifiedNotePrintModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sdfDate = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val sdfTime = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val noteDate = Date(model.date)
    val origDate = if (model.originalBillDate > 0L) Date(model.originalBillDate) else Date(model.date)
    val totalQty = model.items.sumOf { it.qty }

    val (titleThemeColor, noteTitleName) = when (model.noteType) {
        "PURCHASE_DEBIT_NOTE" -> Color(0xFFDC2626) to "Purchase Debit Note (Supplier Return)"
        "PURCHASE_CREDIT_NOTE" -> Color(0xFF2563EB) to "Purchase Credit Note (Supplier Claim)"
        "SALE_CREDIT_NOTE" -> Color(0xFF16A34A) to "Sale Credit Note (Customer Return)"
        "SALE_DEBIT_NOTE" -> Color(0xFF9333EA) to "Sale Debit Note (Customer Charge)"
        else -> Color(0xFF4B5563) to "Credit / Debit Note"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.98f)
                .fillMaxHeight(0.96f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Surface(
                    color = titleThemeColor.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Description,
                                contentDescription = null,
                                tint = titleThemeColor
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "$noteTitleName Preview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }

                // Action Bar (Share, WhatsApp, Print)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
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
                        Button(
                            onClick = { PdfGenerator.generateAndShareUnifiedNote(context, model) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share PDF", fontSize = 12.sp)
                        }

                        Button(
                            onClick = { PdfGenerator.shareUnifiedNoteToWhatsApp(context, model, model.partyPhone) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("WhatsApp to Party", fontSize = 12.sp, color = Color.White)
                        }

                        OutlinedButton(
                            onClick = {
                                val file = PdfGenerator.generateUnifiedNotePdf(context, model)
                                if (file != null) {
                                    Toast.makeText(context, "Note PDF saved: ${file.name}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save / Print", fontSize = 12.sp)
                        }
                    }
                }

                // Rendered Document Canvas Container
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFFE2E8F0))
                        .padding(10.dp)
                ) {
                    // Document Sheet
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White, RoundedCornerShape(6.dp))
                            .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(6.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        // Title Bar in sheet
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (model.noteType) {
                                    "PURCHASE_DEBIT_NOTE" -> "DEBIT NOTE (PURCHASE RETURN)"
                                    "PURCHASE_CREDIT_NOTE" -> "CREDIT NOTE (SUPPLIER CLAIM)"
                                    "SALE_CREDIT_NOTE" -> "SALE CREDIT NOTE (CUSTOMER RETURN)"
                                    "SALE_DEBIT_NOTE" -> "SALE DEBIT NOTE (CUSTOMER REVISION)"
                                    else -> "CREDIT / DEBIT NOTE"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = titleThemeColor
                            )
                            Text(
                                if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "Retailer / Chemist Copy" else "Supplier Copy",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                        }

                        Divider(modifier = Modifier.padding(vertical = 6.dp), color = Color.LightGray)

                        // Company & Note Details
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(0.55f)) {
                                Text("M/S HEALTH CARE", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text("VILL+PO-KHANPUR, PS-PATRASAYER", fontSize = 10.sp, color = Color.DarkGray)
                                Text("BANKURA, WEST BENGAL - 722206", fontSize = 10.sp, color = Color.DarkGray)
                                Text("MOBILE : 8945840656 / 8918985594", fontSize = 10.sp, color = Color.DarkGray)
                            }
                            Column(modifier = Modifier.weight(0.45f), horizontalAlignment = Alignment.End) {
                                Text("GST NO : 19FEXPB1289N1ZG", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Text("DL.NO : WB/BNK/BIO/2026/00192", fontSize = 10.sp, color = Color.DarkGray)
                                Text("B.C.D.A. NO : BCDA/BNK/2026/884", fontSize = 10.sp, color = Color.DarkGray)
                                Text("NOTE NO : ${model.noteNo}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = titleThemeColor)
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 6.dp), color = Color.LightGray)

                        // Party & Original Bill Information (Bill No, Bill Date, 7-Day Window)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(0.55f)) {
                                val partyLabel = if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "To Retailer / Chemist:" else "To Supplier / Vendor:"
                                Text(partyLabel, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color.Gray)
                                Text(model.partyName, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                if (model.partyGstin.isNotBlank()) Text("GSTIN: ${model.partyGstin}", fontSize = 10.sp)
                                if (model.partyAddress.isNotBlank()) Text("Address: ${model.partyAddress}", fontSize = 10.sp, color = Color.DarkGray)
                            }
                            Column(modifier = Modifier.weight(0.45f), horizontalAlignment = Alignment.End) {
                                val billLabel = if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "Original Sale Inv No:" else "Original Purchase Bill No:"
                                val billDateLabel = if (model.partyType == "RETAILER" || model.noteType.startsWith("SALE")) "Original Sale Inv Date:" else "Original Purchase Bill Date:"
                                Text("$billLabel ${model.originalBillNo}", fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                Text("$billDateLabel ${sdfDate.format(origDate)}", fontSize = 10.sp, color = Color.DarkGray)
                                Text("Note Date: ${sdfDate.format(noteDate)} ${sdfTime.format(noteDate)}", fontSize = 10.sp, color = Color.DarkGray)

                                if (model.noteType.startsWith("SALE")) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (model.isWithin7Days) Color(0xFFDCFCE7) else Color(0xFFFEE2E2)
                                    ) {
                                        Text(
                                            if (model.isWithin7Days) "7-Day Return Policy: Verified (Day ${model.daysSinceBillDate + 1} of 7)" else "Policy: ${model.daysSinceBillDate} Days Old (>7 Days)",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (model.isWithin7Days) Color(0xFF15803D) else Color(0xFFB91C1C),
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Items Table (Bill No, Batch, Expiry, Qty, Rate, Taxable, GST, Total, Reason)
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF94A3B8)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                // Table Header
                                Surface(color = titleThemeColor.copy(alpha = 0.1f)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Sr", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.width(18.dp))
                                        Text("Item Description", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(1.8f))
                                        Text("Batch", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(1.1f))
                                        Text("ExpDt", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(0.9f))
                                        Text("Qty", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(0.7f), textAlign = TextAlign.End)
                                        Text("Rate", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                                        Text("Taxable", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                                        Text("GST%", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(0.7f), textAlign = TextAlign.End)
                                        Text("Total", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
                                        Text("Reason", fontWeight = FontWeight.Bold, fontSize = 9.sp, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                                    }
                                }

                                Divider(color = Color(0xFF94A3B8), thickness = 0.75.dp)

                                // Table Rows
                                model.items.forEachIndexed { i, item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${i + 1}", fontSize = 9.sp, modifier = Modifier.width(18.dp))
                                        Text(item.name, fontSize = 9.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1.8f))
                                        Text(item.batch, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1.1f))
                                        Text(item.expiry, fontSize = 8.5.sp, modifier = Modifier.weight(0.9f))
                                        Text("${item.qty}", fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.7f), textAlign = TextAlign.End)
                                        Text(String.format(Locale.US, "%.2f", item.rate), fontSize = 9.sp, modifier = Modifier.weight(0.9f), textAlign = TextAlign.End)
                                        Text(String.format(Locale.US, "%.2f", item.taxableAmount), fontSize = 9.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                                        Text("${item.gstRate}%", fontSize = 8.5.sp, modifier = Modifier.weight(0.7f), textAlign = TextAlign.End)
                                        Text(String.format(Locale.US, "%.2f", item.totalAmount), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
                                        Text(item.reason.take(14), fontSize = 8.5.sp, color = Color.DarkGray, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                                    }
                                    if (i < model.items.size - 1) {
                                        Divider(color = Color(0xFFE2E8F0), thickness = 0.5.dp)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Totals Summary Box
                        Surface(
                            color = Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(4.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Total Items: ${model.items.size} | Total Quantity: $totalQty", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text("Taxable Subtotal: ₹${String.format(Locale.US, "%.2f", model.taxableAmount)}", fontSize = 10.sp)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Round Off: ₹${String.format(Locale.US, "%+.2f", model.roundOff)}", fontSize = 10.sp)
                                    Text("CGST: ₹${String.format(Locale.US, "%.2f", model.cgstAmount)} | SGST: ₹${String.format(Locale.US, "%.2f", model.sgstAmount)}", fontSize = 10.sp)
                                }
                                Divider(modifier = Modifier.padding(vertical = 4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val amountInWords = NumberToWords.convert(model.grandTotal)
                                    Text("Words: $amountInWords", fontSize = 9.sp, color = Color.DarkGray, modifier = Modifier.weight(1f))
                                    Text(
                                        "GRAND TOTAL: ₹${String.format(Locale.US, "%.2f", model.grandTotal)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = titleThemeColor
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Signatures & Bank details
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Bank: STATE BANK OF INDIA, A/C: 38921049281, IFSC: SBIN0001824", fontSize = 8.5.sp, color = Color.Gray)
                                Text("Subject to Bankura Jurisdiction.", fontSize = 8.5.sp, color = Color.Gray)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("For M/S HEALTH CARE", fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                                Spacer(modifier = Modifier.height(16.dp))
                                Text("(Authorized Signatory)", fontSize = 8.5.sp, color = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }
}
