package com.example.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.db.SaleInvoiceItem
import com.example.util.InvoicePrintModel
import com.example.util.NumberToWords
import com.example.util.PdfGenerator
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun GstInvoicePreviewDialog(
    model: InvoicePrintModel,
    onDismiss: () -> Unit,
    onOpenSignaturePad: (() -> Unit)? = null,
    onOpenAiAutomation: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val sdfDate = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    val sdfTime = SimpleDateFormat("hh:mm a", Locale.getDefault())
    val dateObj = Date(model.date)
    val totalProductQty = model.items.sumOf { it.qty }

    val signatureBitmap = remember(model.signatureBlob) {
        model.signatureBlob?.let {
            try {
                BitmapFactory.decodeByteArray(it, 0, it.size)
            } catch (e: Exception) {
                null
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.92f)
                .padding(8.dp),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Action Toolbar
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "GST Invoice #${model.invoiceNo}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            // Download PDF Button
                            Button(
                                onClick = {
                                    PdfGenerator.downloadAndSaveGstInvoicePdf(context, model, openImmediately = true)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = "Download PDF", tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Download PDF", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }

                            // AI Automation Button
                            if (onOpenAiAutomation != null) {
                                FilledTonalButton(
                                    onClick = onOpenAiAutomation,
                                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("AI Dispatch", fontSize = 11.sp, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                                }
                            }

                            // WhatsApp Share Button
                            IconButton(
                                onClick = {
                                    PdfGenerator.shareDirectToWhatsApp(context, model)
                                }
                            ) {
                                Icon(Icons.Default.Send, contentDescription = "WhatsApp Share", tint = Color(0xFF25D366))
                            }

                            // Share PDF Button
                            FilledTonalButton(
                                onClick = {
                                    PdfGenerator.generateAndShareGstInvoice(context, model)
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Share", fontSize = 11.sp)
                            }

                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, contentDescription = "Close")
                            }
                        }
                    }
                }

                // Invoice Body (Paper Visualizer)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFFF0F2F5))
                        .padding(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White, shape = RoundedCornerShape(4.dp))
                            .border(1.dp, Color(0xFF9E9E9E), shape = RoundedCornerShape(4.dp))
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        // 1. Title Banner
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "GST INVOICE",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = Color.Black,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "Original Buyer's Copy",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color.DarkGray,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        HorizontalDivider(thickness = 1.dp, color = Color.Black, modifier = Modifier.padding(vertical = 4.dp))

                        // 2. Company & Invoice Meta Two-Column Section
                        Row(modifier = Modifier.fillMaxWidth()) {
                            // Left Column (Supplier & Customer)
                            Column(modifier = Modifier.weight(1.3f)) {
                                Text(
                                    text = PdfGenerator.COMPANY_NAME,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = Color.Black
                                )
                                Text(
                                    text = PdfGenerator.COMPANY_ADDRESS,
                                    fontSize = 9.sp,
                                    color = Color(0xFF212121),
                                    lineHeight = 11.sp
                                )
                                Text(
                                    text = "MOBILE : ${PdfGenerator.COMPANY_MOBILE}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.Black
                                )

                                Spacer(modifier = Modifier.height(6.dp))
                                HorizontalDivider(thickness = 0.5.dp, color = Color.Gray)
                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = "Customer Name: ${model.customerName}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = Color.Black
                                )
                                if (model.doctorName.isNotBlank()) {
                                    Text(
                                        text = "Dr. Name: ${model.doctorName}",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFF1B5E20)
                                    )
                                }
                                Text(
                                    text = "Address: ${model.customerAddress.ifBlank { "GOURANGATALA BUDGE BUDGE" }}",
                                    fontSize = 9.5.sp,
                                    color = Color.DarkGray
                                )
                                Text(
                                    text = "Mobile: ${model.customerPhone.ifBlank { "N/A" }}",
                                    fontSize = 9.5.sp,
                                    color = Color.DarkGray
                                )
                                if (model.customerGstin.isNotBlank()) {
                                    Text(
                                        text = "GST No: ${model.customerGstin}",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.Black
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Right Column (GST, DL, Inv No, Date, Mode)
                            Column(modifier = Modifier.weight(0.9f)) {
                                Text(
                                    text = "GST NO : ${PdfGenerator.COMPANY_GST}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = Color.Black
                                )
                                Text(
                                    text = "DL NO : ${PdfGenerator.COMPANY_DL}",
                                    fontSize = 8.5.sp,
                                    color = Color(0xFF333333)
                                )
                                Text(
                                    text = "B.C.D.A. NO : ${PdfGenerator.COMPANY_BCDA}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    color = Color(0xFF1E293B)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(text = "MODE : ${model.paymentMode}", fontWeight = FontWeight.Bold, fontSize = 9.5.sp, color = Color.Black)
                                    Text(text = "Cust BCDA: ${model.customerBcdaNo.ifBlank { PdfGenerator.COMPANY_BCDA }}", fontSize = 8.5.sp, color = Color.Black)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "INV. NO. : ${model.invoiceNo}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    color = Color.Black
                                )
                                Text(
                                    text = "Date : ${sdfDate.format(dateObj)}   Time : ${sdfTime.format(dateObj)}",
                                    fontSize = 9.5.sp,
                                    color = Color.DarkGray
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        HorizontalDivider(thickness = 1.dp, color = Color.Black)

                        // 3. Grid Table (Horizontal Scrollable for exact 15 columns)
                        Box(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            Column(modifier = Modifier.width(760.dp)) {
                                // Header Row
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFE8ECEF))
                                        .border(0.5.dp, Color.Black)
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    GridCellText("Sr.", 28.dp, FontWeight.Bold)
                                    GridCellText("Description", 150.dp, FontWeight.Bold)
                                    GridCellText("HSN", 42.dp, FontWeight.Bold)
                                    GridCellText("MFG", 44.dp, FontWeight.Bold)
                                    GridCellText("Qty", 32.dp, FontWeight.Bold)
                                    GridCellText("Unit", 44.dp, FontWeight.Bold)
                                    GridCellText("Batch", 62.dp, FontWeight.Bold)
                                    GridCellText("ExpDt", 44.dp, FontWeight.Bold)
                                    GridCellText("MRP", 46.dp, FontWeight.Bold)
                                    GridCellText("Rate", 46.dp, FontWeight.Bold)
                                    GridCellText("Disc", 34.dp, FontWeight.Bold)
                                    GridCellText("Taxable", 54.dp, FontWeight.Bold)
                                    GridCellText("CGST%", 42.dp, FontWeight.Bold)
                                    GridCellText("SGST%", 42.dp, FontWeight.Bold)
                                    GridCellText("Amount", 58.dp, FontWeight.Bold)
                                }

                                // Item Rows
                                model.items.forEachIndexed { index, item ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(0.5.dp, Color.LightGray)
                                            .padding(vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        GridCellText("${index + 1}", 28.dp)
                                        GridCellText(item.description, 150.dp, FontWeight.SemiBold)
                                        GridCellText(item.hsn.ifBlank { "3004" }, 42.dp)
                                        GridCellText(item.mfg.ifBlank { "GEN" }, 44.dp)
                                        GridCellText("${item.qty}", 32.dp, FontWeight.Bold)
                                        GridCellText(item.unit, 44.dp)
                                        GridCellText(item.batch, 62.dp)
                                        GridCellText(item.expDt, 44.dp)
                                        GridCellText(String.format(Locale.US, "%.2f", item.mrp), 46.dp)
                                        GridCellText(String.format(Locale.US, "%.2f", item.rate), 46.dp)
                                        GridCellText(String.format(Locale.US, "%.2f", item.discountPercent), 34.dp)
                                        GridCellText(String.format(Locale.US, "%.2f", item.taxable), 54.dp)
                                        GridCellText(String.format(Locale.US, "%.2f", item.cgstPercent), 42.dp)
                                        GridCellText(String.format(Locale.US, "%.2f", item.sgstPercent), 42.dp)
                                        GridCellText(String.format(Locale.US, "%.2f", item.amount), 58.dp, FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(thickness = 1.dp, color = Color.Black)

                        // 4. Financial Summary Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFFAFAFA))
                                .border(0.5.dp, Color.DarkGray)
                                .padding(6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SummaryItemBox("GROSS AMOUNT", String.format(Locale.US, "%.2f", model.grossAmount))
                            SummaryItemBox("LESS DISCOUNT", String.format(Locale.US, "%.2f", model.discountAmount))
                            SummaryItemBox("ADD CGST", String.format(Locale.US, "%.2f", model.cgstAmount))
                            SummaryItemBox("ADD SGST", String.format(Locale.US, "%.2f", model.sgstAmount))
                            SummaryItemBox("OTHER ADJ.", "0.00")
                            SummaryItemBox("R/OFF AMT.", String.format(Locale.US, "%.2f", model.roundOff))

                            Column(horizontalAlignment = Alignment.End) {
                                Text(text = "G.Total(Rs.)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                Text(
                                    text = String.format(Locale.US, "%.2f", model.grandTotal),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF1B5E20)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Product Quantity & Number of Items
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(text = "NUMBER OF ITEMS: ${model.items.size}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(text = "PRODUCT QUANTITY: $totalProductQty", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // 5. Tax Breakdown Table & Amount in Words
                        var previewTaxable0 = 0.0
                        var previewCgst0 = 0.0
                        var previewSgst0 = 0.0

                        var previewTaxable5 = 0.0
                        var previewCgst5 = 0.0
                        var previewSgst5 = 0.0

                        var previewTaxable12 = 0.0
                        var previewCgst12 = 0.0
                        var previewSgst12 = 0.0

                        var previewTaxable18 = 0.0
                        var previewCgst18 = 0.0
                        var previewSgst18 = 0.0

                        for (item in model.items) {
                            val totalGstPct = item.cgstPercent + item.sgstPercent
                            val itemTaxable = if (item.taxable > 0.0) item.taxable else (item.rate * item.qty) * (1.0 - (item.discountPercent / 100.0))
                            val itemCgst = itemTaxable * (item.cgstPercent / 100.0)
                            val itemSgst = itemTaxable * (item.sgstPercent / 100.0)

                            when {
                                totalGstPct <= 0.1 -> {
                                    previewTaxable0 += itemTaxable
                                    previewCgst0 += itemCgst
                                    previewSgst0 += itemSgst
                                }
                                totalGstPct in 4.0..6.0 -> {
                                    previewTaxable5 += itemTaxable
                                    previewCgst5 += itemCgst
                                    previewSgst5 += itemSgst
                                }
                                totalGstPct in 10.0..14.0 -> {
                                    previewTaxable12 += itemTaxable
                                    previewCgst12 += itemCgst
                                    previewSgst12 += itemSgst
                                }
                                totalGstPct in 16.0..20.0 -> {
                                    previewTaxable18 += itemTaxable
                                    previewCgst18 += itemCgst
                                    previewSgst18 += itemSgst
                                }
                                else -> {
                                    previewTaxable5 += itemTaxable
                                    previewCgst5 += itemCgst
                                    previewSgst5 += itemSgst
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Tax Slabs Table
                            Column(
                                modifier = Modifier
                                    .border(0.5.dp, Color.Black)
                                    .background(Color(0xFFF7F9FA))
                                    .padding(4.dp)
                            ) {
                                Row {
                                    TaxCell("TAXABLE GST", 75.dp, FontWeight.Bold)
                                    TaxCell("0%", 40.dp, FontWeight.Bold)
                                    TaxCell("5%", 55.dp, FontWeight.Bold)
                                    TaxCell("12%", 50.dp, FontWeight.Bold)
                                    TaxCell("18%", 50.dp, FontWeight.Bold)
                                }
                                HorizontalDivider(thickness = 0.5.dp, color = Color.Gray)
                                Row {
                                    TaxCell("TAXABLE", 75.dp)
                                    TaxCell(if (previewTaxable0 > 0) String.format(Locale.US, "%.2f", previewTaxable0) else "0.00", 40.dp)
                                    TaxCell(if (previewTaxable5 > 0) String.format(Locale.US, "%.2f", previewTaxable5) else "0.00", 55.dp)
                                    TaxCell(if (previewTaxable12 > 0) String.format(Locale.US, "%.2f", previewTaxable12) else "0.00", 50.dp)
                                    TaxCell(if (previewTaxable18 > 0) String.format(Locale.US, "%.2f", previewTaxable18) else "0.00", 50.dp)
                                }
                                Row {
                                    TaxCell("CGST", 75.dp)
                                    TaxCell(if (previewCgst0 > 0) String.format(Locale.US, "%.2f", previewCgst0) else "0.00", 40.dp)
                                    TaxCell(if (previewCgst5 > 0) String.format(Locale.US, "%.2f", previewCgst5) else "0.00", 55.dp)
                                    TaxCell(if (previewCgst12 > 0) String.format(Locale.US, "%.2f", previewCgst12) else "0.00", 50.dp)
                                    TaxCell(if (previewCgst18 > 0) String.format(Locale.US, "%.2f", previewCgst18) else "0.00", 50.dp)
                                }
                                Row {
                                    TaxCell("SGST", 75.dp)
                                    TaxCell(if (previewSgst0 > 0) String.format(Locale.US, "%.2f", previewSgst0) else "0.00", 40.dp)
                                    TaxCell(if (previewSgst5 > 0) String.format(Locale.US, "%.2f", previewSgst5) else "0.00", 55.dp)
                                    TaxCell(if (previewSgst12 > 0) String.format(Locale.US, "%.2f", previewSgst12) else "0.00", 50.dp)
                                    TaxCell(if (previewSgst18 > 0) String.format(Locale.US, "%.2f", previewSgst18) else "0.00", 50.dp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Amount In Words
                        Text(
                            text = NumberToWords.convert(model.grandTotal),
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.Black
                        )

                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(thickness = 0.5.dp, color = Color.Gray)
                        Spacer(modifier = Modifier.height(4.dp))

                        // 6. Bank Details, Retailer Signature Confirmation & Signatory
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column(modifier = Modifier.weight(1.1f)) {
                                Text(
                                    text = PdfGenerator.COMPANY_BANK,
                                    fontSize = 8.5.sp,
                                    color = Color.Black
                                )
                                Text(
                                    text = PdfGenerator.COMPANY_JURISDICTION,
                                    fontSize = 8.5.sp,
                                    color = Color.DarkGray
                                )
                            }

                            // Retailer Delivery Signature Confirmation
                            Column(
                                modifier = Modifier
                                    .weight(0.9f)
                                    .padding(horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "RETAILER DELIVERY SIGN",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 8.5.sp,
                                    color = Color(0xFF1B5E20)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                if (signatureBitmap != null) {
                                    Image(
                                        bitmap = signatureBitmap.asImageBitmap(),
                                        contentDescription = "Retailer Signature",
                                        modifier = Modifier
                                            .height(34.dp)
                                            .width(90.dp)
                                            .border(0.5.dp, Color.LightGray, RoundedCornerShape(2.dp))
                                            .padding(1.dp)
                                    )
                                    Text(
                                        text = "Recd: ${model.receivedByName.ifBlank { model.customerName }}",
                                        fontSize = 7.5.sp,
                                        color = Color.DarkGray,
                                        maxLines = 1
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .height(34.dp)
                                            .fillMaxWidth(0.9f)
                                            .border(0.5.dp, Color.Gray, RoundedCornerShape(2.dp))
                                            .clickable { onOpenSignaturePad?.invoke() },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (onOpenSignaturePad != null) "✍️ Tap to Sign" else "Receiver Signature",
                                            fontSize = 8.sp,
                                            color = if (onOpenSignaturePad != null) MaterialTheme.colorScheme.primary else Color.Gray,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(0.8f)) {
                                Text(
                                    text = "For ${PdfGenerator.COMPANY_NAME}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp,
                                    color = Color.Black
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                                Text(
                                    text = "(Authorized Signatory)",
                                    fontSize = 8.5.sp,
                                    color = Color.DarkGray
                                )
                            }
                        }
                    }
                }

                // Bottom Action Bar
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                PdfGenerator.downloadAndSaveGstInvoicePdf(context, model, openImmediately = true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Download & Open PDF", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                        }

                        OutlinedButton(
                            onClick = {
                                PdfGenerator.shareDirectToWhatsApp(context, model)
                            },
                            modifier = Modifier.weight(1.1f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = null, tint = Color(0xFF25D366), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("WhatsApp PDF", fontSize = 12.sp, color = Color(0xFF1B5E20), fontWeight = FontWeight.SemiBold)
                        }

                        if (onOpenSignaturePad != null) {
                            OutlinedButton(
                                onClick = onOpenSignaturePad,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Sign Bill", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridCellText(text: String, width: androidx.compose.ui.unit.Dp, weight: FontWeight = FontWeight.Normal) {
    Text(
        text = text,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 2.dp),
        fontSize = 8.5.sp,
        fontWeight = weight,
        color = Color.Black,
        textAlign = TextAlign.Start,
        maxLines = 1
    )
}

@Composable
private fun SummaryItemBox(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        Text(text = value, fontSize = 9.sp, color = Color(0xFF212121))
    }
}

@Composable
private fun TaxCell(text: String, width: androidx.compose.ui.unit.Dp, weight: FontWeight = FontWeight.Normal) {
    Text(
        text = text,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 2.dp, vertical = 1.dp),
        fontSize = 7.5.sp,
        fontWeight = weight,
        color = Color.Black,
        textAlign = TextAlign.Start,
        maxLines = 1
    )
}
