package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import com.example.data.partyorder.PartyOrder
import com.example.data.partyorder.PartyOrderItem
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun PartyOrderDispatchSlipDialog(
    order: PartyOrder,
    onDismiss: () -> Unit,
    onExecuteToBill: () -> Unit = {}
) {
    val context = LocalContext.current
    val sdf = SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.US)
    val orderDateFormatted = sdf.format(Date(order.orderDate))
    val deliveryDateFormatted = sdf.format(Date(order.deliveryTargetDate))

    val items: List<PartyOrderItem> = try {
        Json { ignoreUnknownKeys = true }.decodeFromString(
            ListSerializer(PartyOrderItem.serializer()),
            order.itemsJson
        )
    } catch (e: Exception) {
        emptyList()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header action bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Party Order Challan & Slip",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Divider(modifier = Modifier.padding(vertical = 8.dp))

                // Printable / Viewable Challan Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFFFCFDFA), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(8.dp))
                        .padding(14.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Distributor Header
                        Text(
                            "M/S HEALTH CARE",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0F766E),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Wholesale Pharmaceutical Distributor & C&F Stockist",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF475569),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Budge Budge, Kolkata, WB - 700137 | D.L. No: WB-20B-7891 / 21B-7892 | GSTIN: 19AAACH1234F1Z8",
                            fontSize = 9.sp,
                            color = Color(0xFF64748B),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "ADVANCE PARTY ORDER BOOKING & PACKING CHALLAN",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .background(Color(0xFFE0F2FE), RoundedCornerShape(4.dp))
                                .padding(vertical = 4.dp)
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Order & Party Details Grid
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1.2f)) {
                                Text("PARTY / CHEMIST DETAILS:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                                Text(order.retailerName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                if (order.retailerAddress.isNotBlank()) {
                                    Text(order.retailerAddress, fontSize = 10.sp, color = Color(0xFF334155))
                                }
                                if (order.retailerPhone.isNotBlank()) {
                                    Text("Phone: ${order.retailerPhone}", fontSize = 10.sp, color = Color(0xFF334155))
                                }
                                if (order.retailerGstin.isNotBlank()) {
                                    Text("GSTIN: ${order.retailerGstin}", fontSize = 10.sp, color = Color(0xFF0F766E), fontWeight = FontWeight.SemiBold)
                                }
                                if (order.retailerBcdaNo.isNotBlank()) {
                                    Text("BCDA Reg: ${order.retailerBcdaNo}", fontSize = 10.sp, color = Color(0xFF475569))
                                }
                            }
                            Column(modifier = Modifier.weight(0.9f)) {
                                Text("ORDER METRICS:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                                Text("Order No: ${order.orderNo}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
                                Text("Booked: $orderDateFormatted", fontSize = 10.sp, color = Color(0xFF334155))
                                Text("Slot: ${order.deliveryTimeSlot}", fontSize = 10.sp, color = Color(0xFFD97706), fontWeight = FontWeight.Bold)
                                Text("Priority: ${order.priority}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (order.priority == "URGENT") Color(0xFFDC2626) else Color(0xFF2563EB))
                                Text("Source: ${order.bookingSource}", fontSize = 9.sp, color = Color(0xFF64748B))
                                Text("Route: ${order.routeArea}", fontSize = 10.sp, color = Color(0xFF0D9488), fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Items Table Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0F766E))
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#", modifier = Modifier.weight(0.3f), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Medicine Description", modifier = Modifier.weight(1.8f), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Batch/Exp", modifier = Modifier.weight(1.0f), fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("Qty+Free", modifier = Modifier.weight(0.9f), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                            Text("Rate (₹)", modifier = Modifier.weight(0.8f), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.End)
                            Text("Total (₹)", modifier = Modifier.weight(0.9f), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.End)
                        }

                        // Item Rows
                        items.forEachIndexed { idx, item ->
                            val rowBg = if (idx % 2 == 0) Color(0xFFFFFFFF) else Color(0xFFF8FAFC)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${idx + 1}", modifier = Modifier.weight(0.3f), fontSize = 10.sp, color = Color(0xFF475569))
                                Column(modifier = Modifier.weight(1.8f)) {
                                    Text(item.name, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                    if (item.genericName.isNotBlank()) {
                                        Text(item.genericName, fontSize = 9.sp, color = Color(0xFF64748B))
                                    }
                                }
                                Column(modifier = Modifier.weight(1.0f)) {
                                    Text(item.batch.ifBlank { "ALLOC-AUTO" }, fontSize = 9.sp, fontWeight = FontWeight.Medium, color = Color(0xFF334155))
                                    Text(item.expiry.ifBlank { "12/28" }, fontSize = 8.sp, color = Color(0xFF64748B))
                                }
                                Text(
                                    if (item.freeQty > 0) "${item.orderedQty}+${item.freeQty}" else "${item.orderedQty}",
                                    modifier = Modifier.weight(0.9f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F766E),
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    String.format(Locale.US, "%.2f", item.rate),
                                    modifier = Modifier.weight(0.8f),
                                    fontSize = 10.sp,
                                    color = Color(0xFF334155),
                                    textAlign = TextAlign.End
                                )
                                Text(
                                    String.format(Locale.US, "%.2f", item.totalAmount),
                                    modifier = Modifier.weight(0.9f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF0F172A),
                                    textAlign = TextAlign.End
                                )
                            }
                            Divider(color = Color(0xFFE2E8F0), thickness = 0.5.dp)
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Financial Totals Section
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1.1f)) {
                                if (order.notes.isNotBlank()) {
                                    Text("SPECIAL INSTRUCTIONS:", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64748B))
                                    Text(order.notes, fontSize = 10.sp, color = Color(0xFF334155), fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("BOOKED BY: ${order.salesRepName}", fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF475569))
                                if (order.status == "EXECUTED" && order.executedInvoiceNo.isNotBlank()) {
                                    Text("EXECUTED TAX INVOICE NO: ${order.executedInvoiceNo}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .weight(0.9f)
                                    .background(Color(0xFFF1F5F9), RoundedCornerShape(6.dp))
                                    .padding(8.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Taxable Subtotal:", fontSize = 10.sp, color = Color(0xFF475569))
                                    Text("₹${String.format(Locale.US, "%.2f", order.subtotalTaxable)}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Total GST (SGST+CGST):", fontSize = 10.sp, color = Color(0xFF475569))
                                    Text("₹${String.format(Locale.US, "%.2f", order.totalGst)}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                                if (order.discountAmount > 0) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("Discount Applied:", fontSize = 10.sp, color = Color(0xFF16A34A))
                                        Text("-₹${String.format(Locale.US, "%.2f", order.discountAmount)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))
                                    }
                                }
                                Divider(modifier = Modifier.padding(vertical = 4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Grand Total:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                    Text("₹${String.format(Locale.US, "%.2f", order.grandTotal)}", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFF0F766E))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Advance Deposit (${order.advancePaymentMode}):", fontSize = 10.sp, color = Color(0xFF2563EB), fontWeight = FontWeight.Medium)
                                    Text("₹${String.format(Locale.US, "%.2f", order.advancePaidAmount)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Balance Collection Due:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                                    Text("₹${String.format(Locale.US, "%.2f", order.balanceDue)}", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFFDC2626))
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Signatures Footer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Divider(modifier = Modifier.width(110.dp), color = Color(0xFF94A3B8))
                                Text("Prepared / Packed By", fontSize = 9.sp, color = Color(0xFF64748B))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Divider(modifier = Modifier.width(110.dp), color = Color(0xFF94A3B8))
                                Text("Delivery Driver / Van", fontSize = 9.sp, color = Color(0xFF64748B))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Divider(modifier = Modifier.width(120.dp), color = Color(0xFF94A3B8))
                                Text("Chemist Receiver Signature & Stamp", fontSize = 9.sp, color = Color(0xFF64748B))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // WhatsApp Share
                    OutlinedButton(
                        onClick = {
                            sharePartyOrderOnWhatsApp(context, order, items)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp Slip", fontSize = 12.sp)
                    }

                    // Print / Share Challan
                    OutlinedButton(
                        onClick = {
                            shareChallanText(context, order, items)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share / Print", fontSize = 12.sp)
                    }

                    // 1-Tap Execute to Bill (if not yet executed)
                    if (order.status != "EXECUTED") {
                        Button(
                            onClick = {
                                onExecuteToBill()
                                onDismiss()
                            },
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("⚡ 1-Tap GST Bill", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

private fun sharePartyOrderOnWhatsApp(context: Context, order: PartyOrder, items: List<PartyOrderItem>) {
    val itemsSummary = items.joinToString("\n") { item ->
        "• *${item.name}* | Qty: ${item.orderedQty}${if (item.freeQty > 0) "+${item.freeQty} Free" else ""} | Rate: ₹${item.rate} = ₹${String.format(Locale.US, "%.2f", item.totalAmount)}"
    }

    val message = """
        *M/S HEALTH CARE - ADVANCE PARTY ORDER CONFIRMATION*
        📍 Budge Budge, Kolkata - 700137
        ------------------------------------------
        📋 *Order No:* ${order.orderNo}
        🏥 *Party Name:* ${order.retailerName}
        ⏰ *Delivery Slot:* ${order.deliveryTimeSlot}
        ⚡ *Priority:* ${order.priority}
        📍 *Route Area:* ${order.routeArea}
        
        *ORDERED MEDICINES:*
        $itemsSummary
        ------------------------------------------
        💰 *Grand Total:* ₹${String.format(Locale.US, "%.2f", order.grandTotal)}
        💵 *Advance Paid:* ₹${String.format(Locale.US, "%.2f", order.advancePaidAmount)} (${order.advancePaymentMode})
        🔴 *Balance Due on Delivery:* ₹${String.format(Locale.US, "%.2f", order.balanceDue)}
        
        📝 *Notes:* ${order.notes.ifBlank { "Dispatched via Delivery Van" }}
        _Thank you for ordering with M/S HEALTH CARE Budge Budge._
    """.trimIndent()

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
        if (order.retailerPhone.isNotBlank()) {
            val cleanPhone = order.retailerPhone.replace(Regex("[^0-9]"), "")
            val fullPhone = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
            `package` = "com.whatsapp"
            putExtra("jid", "$fullPhone@s.whatsapp.net")
        }
    }

    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        val genericIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        context.startActivity(Intent.createChooser(genericIntent, "Share Order Confirmation"))
    }
}

private fun shareChallanText(context: Context, order: PartyOrder, items: List<PartyOrderItem>) {
    val itemsSummary = items.joinToString("\n") { item ->
        "${item.name} | Batch: ${item.batch.ifBlank { "ALLOC" }} | Qty: ${item.orderedQty}+${item.freeQty} | Rate: ₹${item.rate} | Amount: ₹${String.format(Locale.US, "%.2f", item.totalAmount)}"
    }

    val challanText = """
        ==================================================
                   M/S HEALTH CARE (BUDGE BUDGE)
           ADVANCE PARTY ORDER BOOKING & PACKING CHALLAN
        ==================================================
        Order No: ${order.orderNo}
        Date: ${SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(order.orderDate))}
        Party Name: ${order.retailerName}
        Phone: ${order.retailerPhone}
        Delivery Slot: ${order.deliveryTimeSlot}
        Route Area: ${order.routeArea}
        --------------------------------------------------
        ITEMS:
        $itemsSummary
        --------------------------------------------------
        Taxable Subtotal: ₹${String.format(Locale.US, "%.2f", order.subtotalTaxable)}
        Total GST: ₹${String.format(Locale.US, "%.2f", order.totalGst)}
        Grand Total: ₹${String.format(Locale.US, "%.2f", order.grandTotal)}
        Advance Received: ₹${String.format(Locale.US, "%.2f", order.advancePaidAmount)} (${order.advancePaymentMode})
        Balance Collection Due: ₹${String.format(Locale.US, "%.2f", order.balanceDue)}
        
        Receiver Stamp & Signature: ______________________
        ==================================================
    """.trimIndent()

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, challanText)
    }
    context.startActivity(Intent.createChooser(intent, "Print / Share Delivery Challan"))
}
