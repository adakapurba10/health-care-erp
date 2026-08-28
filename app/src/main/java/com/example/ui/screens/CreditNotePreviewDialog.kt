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
import com.example.data.db.PurchaseReturnItem
import com.example.util.CreditNotePrintModel
import com.example.util.NumberToWords
import com.example.util.PdfGenerator
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun CreditNotePreviewDialog(
    model: CreditNotePrintModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sdfDate = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }
    val sdfTime = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
    val noteDate = Date(model.date)
    val origDate = if (model.originalInvoiceDate > 0L) Date(model.originalInvoiceDate) else Date(model.date)
    val totalReturnQty = model.items.sumOf { it.returnQty }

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
                    color = MaterialTheme.colorScheme.errorContainer,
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
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Credit Note / Debit Note Preview",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onErrorContainer)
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
                            onClick = { PdfGenerator.generateAndShareCreditNote(context, model) },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Share PDF", fontSize = 12.sp)
                        }

                        Button(
                            onClick = { PdfGenerator.shareCreditNoteToWhatsApp(context, model) },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("WhatsApp to Vendor", fontSize = 12.sp, color = Color.White)
                        }

                        OutlinedButton(
                            onClick = {
                                val file = PdfGenerator.generateCreditNotePdf(context, model)
                                if (file != null) {
                                    Toast.makeText(context, "Credit Note PDF saved: ${file.name}", Toast.LENGTH_SHORT).show()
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
                            .border(1.dp, Color.LightGray, RoundedCornerShape(6.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        // Title Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "DEBIT NOTE / CREDIT NOTE",
                                fontWeight = FontWeight.Black,
                                fontSize = 14.sp,
                                color = Color(0xFFB42318),
                                fontFamily = FontFamily.Monospace
                            )
                            Surface(
                                color = Color(0xFFFEE2E2),
                                shape = RoundedCornerShape(4.dp)
                            ) {
                                Text(
                                    "PURCHASE RETURN",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF991B1B)
                                )
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 6.dp), color = Color.Black, thickness = 1.dp)

                        // Company & Supplier Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(PdfGenerator.COMPANY_NAME, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.Black)
                                Text(PdfGenerator.COMPANY_ADDRESS, fontSize = 8.5.sp, color = Color.DarkGray, lineHeight = 11.sp)
                                Text("MOBILE : ${PdfGenerator.COMPANY_MOBILE}", fontSize = 8.5.sp, color = Color.DarkGray)
                                Text("GST NO : ${PdfGenerator.COMPANY_GST}", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                Text("DL.NO : ${PdfGenerator.COMPANY_DL}", fontSize = 8.sp, color = Color.DarkGray)
                                Text("B.C.D.A. NO : ${PdfGenerator.COMPANY_BCDA}", fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1E293B))
                            }
                            Column(
                                modifier = Modifier.weight(0.9f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("NOTE NO: ${model.creditNoteNo}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFFB42318))
                                Text("NOTE DATE: ${sdfDate.format(noteDate)} ${sdfTime.format(noteDate)}", fontSize = 9.sp, color = Color.DarkGray)
                                Text("ORIGINAL BILL: ${model.originalInvoiceNo}", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                Text("BILL DATE: ${sdfDate.format(origDate)}", fontSize = 9.sp, color = Color.DarkGray)
                            }
                        }

                        Divider(modifier = Modifier.padding(vertical = 6.dp), color = Color.Gray, thickness = 0.5.dp)

                        // Supplier Box
                        Surface(
                            color = Color(0xFFF8FAFC),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(4.dp),
                            border = androidx.compose.foundation.BorderStroke(0.5.dp, Color.LightGray)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("TO SUPPLIER / VENDOR:", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                Text(model.supplierName, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                if (model.supplierGstin.isNotBlank()) {
                                    Text("GSTIN: ${model.supplierGstin}", fontSize = 9.sp, color = Color.DarkGray)
                                }
                                Text("ADDRESS: ${model.supplierAddress} | PHONE: ${model.supplierPhone.ifBlank { "N/A" }}", fontSize = 9.sp, color = Color.DarkGray)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Items Table
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, Color.Black)
                        ) {
                            // Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFFFEF3F2))
                                    .padding(vertical = 4.dp, horizontal = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("#", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.3f))
                                Text("Medicine Description", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(2.0f))
                                Text("Batch", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.9f))
                                Text("Exp", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.7f))
                                Text("Qty", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                Text("Rate", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                                Text("GST%", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                                Text("Credit (₹)", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.0f), textAlign = TextAlign.End)
                            }

                            Divider(color = Color.Black, thickness = 0.5.dp)

                            // Rows
                            model.items.forEachIndexed { idx, item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${idx + 1}", fontSize = 8.sp, modifier = Modifier.weight(0.3f))
                                    Column(modifier = Modifier.weight(2.0f)) {
                                        Text(item.name, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                        Text("Reason: ${item.reason}", fontSize = 7.5.sp, color = Color.DarkGray)
                                    }
                                    Text(item.batch, fontSize = 8.sp, modifier = Modifier.weight(0.9f))
                                    Text(item.expiry, fontSize = 8.sp, modifier = Modifier.weight(0.7f))
                                    Text("${item.returnQty}", fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.5f), textAlign = TextAlign.End)
                                    Text(String.format(Locale.US, "%.2f", item.rate), fontSize = 8.sp, modifier = Modifier.weight(0.8f), textAlign = TextAlign.End)
                                    Text("${item.gstRate}%", fontSize = 8.sp, modifier = Modifier.weight(0.6f), textAlign = TextAlign.End)
                                    Text(String.format(Locale.US, "%.2f", item.totalCreditAmount), fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.0f), textAlign = TextAlign.End, color = Color(0xFFB42318))
                                }
                                if (idx < model.items.size - 1) {
                                    Divider(color = Color(0xFFE2E8F0), thickness = 0.5.dp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Summary Calculations Box
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, Color.Black)
                                .background(Color(0xFFFAFAFA))
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1.2f)) {
                                Text("Total Returned Items: ${model.items.size} ($totalReturnQty units)", fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text("Taxable Amount: ₹${String.format(Locale.US, "%.2f", model.taxableAmount)}", fontSize = 8.5.sp, color = Color.DarkGray)
                                Text("CGST Credit: ₹${String.format(Locale.US, "%.2f", model.cgstAmount)} | SGST Credit: ₹${String.format(Locale.US, "%.2f", model.sgstAmount)}", fontSize = 8.5.sp, color = Color.DarkGray)
                                Text("Round Off: ₹${String.format(Locale.US, "%.2f", model.roundOff)}", fontSize = 8.5.sp, color = Color.DarkGray)
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text("TOTAL CREDIT ADJUSTMENT", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = Color.Gray)
                                Text(
                                    String.format(Locale.US, "₹%.2f", model.grandTotalCredit),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFB42318)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "In Words: ${NumberToWords.convert(model.grandTotalCredit)}",
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Footer Authorization
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text("Supplier Acknowledgement", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(20.dp))
                                Text("(Signature & Stamp with Date)", fontSize = 7.5.sp, color = Color.DarkGray)
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text("For M/S HEALTH CARE", fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(modifier = Modifier.height(20.dp))
                                Text("(Authorized Signatory)", fontSize = 7.5.sp, color = Color.DarkGray)
                            }
                        }
                    }
                }
            }
        }
    }
}
