package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.partyorder.PartyOrder
import com.example.data.partyorder.PartyOrderItem
import com.example.data.partyorder.PartyOrderStatus
import com.example.ui.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancePartyOrderScreen(
    viewModel: MainViewModel,
    onNavigateToInvoice: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val partyOrders by viewModel.partyOrders.collectAsState()
    val isProcessing by viewModel.isProcessingPartyOrder.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedTab by remember { mutableStateOf(0) } // 0: All, 1: Booked, 2: Allocated, 3: Out for Delivery, 4: Executed, 5: Cancelled
    var selectedRouteFilter by remember { mutableStateOf("All Routes") }
    var urgentFilterOnly by remember { mutableStateOf(false) }

    var showAiBookingDialog by remember { mutableStateOf(false) }
    var viewingSlipOrder by remember { mutableStateOf<PartyOrder?>(null) }
    var orderToCancel by remember { mutableStateOf<PartyOrder?>(null) }

    val statusTabs = listOf(
        "All (${partyOrders.size})",
        "📝 Booked (${partyOrders.count { it.status == "BOOKED" }})",
        "📦 Packed (${partyOrders.count { it.status == "ALLOCATED" }})",
        "🚚 Dispatch (${partyOrders.count { it.status == "OUT_FOR_DELIVERY" }})",
        "✅ Invoiced (${partyOrders.count { it.status == "EXECUTED" }})",
        "❌ Cancelled (${partyOrders.count { it.status == "CANCELLED" }})"
    )

    // Filter Logic
    val filteredOrders = remember(partyOrders, searchQuery, selectedTab, selectedRouteFilter, urgentFilterOnly) {
        partyOrders.filter { order ->
            val matchesTab = when (selectedTab) {
                1 -> order.status == "BOOKED"
                2 -> order.status == "ALLOCATED"
                3 -> order.status == "OUT_FOR_DELIVERY"
                4 -> order.status == "EXECUTED"
                5 -> order.status == "CANCELLED"
                else -> true
            }

            val matchesRoute = selectedRouteFilter == "All Routes" || order.routeArea.equals(selectedRouteFilter, ignoreCase = true)
            val matchesUrgent = !urgentFilterOnly || order.priority == "URGENT"

            val matchesSearch = searchQuery.isBlank() ||
                order.orderNo.contains(searchQuery, ignoreCase = true) ||
                order.retailerName.contains(searchQuery, ignoreCase = true) ||
                order.retailerPhone.contains(searchQuery, ignoreCase = true) ||
                order.itemsJson.contains(searchQuery, ignoreCase = true)

            matchesTab && matchesRoute && matchesUrgent && matchesSearch
        }
    }

    // Pipeline Analytics Totals
    val totalPipelineValue = partyOrders.filter { it.status != "CANCELLED" }.sumOf { it.grandTotal }
    val pendingDispatchValue = partyOrders.filter { it.status == "BOOKED" || it.status == "ALLOCATED" || it.status == "OUT_FOR_DELIVERY" }.sumOf { it.grandTotal }
    val executedRevenue = partyOrders.filter { it.status == "EXECUTED" }.sumOf { it.grandTotal }
    val urgentCount = partyOrders.count { it.priority == "URGENT" && it.status != "EXECUTED" && it.status != "CANCELLED" }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAiBookingDialog = true },
                containerColor = Color(0xFF0F766E),
                contentColor = Color.White,
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                text = { Text("AI Advance Order", fontWeight = FontWeight.Bold) }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Header Banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F766E)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "Advance Party Order Book",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                "M/S HEALTH CARE • Budge Budge, Kolkata",
                                fontSize = 11.sp,
                                color = Color(0xFFCCFBF1)
                            )
                        }

                        Button(
                            onClick = { showAiBookingDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF0F766E), modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("New Order", color = Color(0xFF0F766E), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // KPI Metrics Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.15f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("Active Pipeline", fontSize = 9.sp, color = Color(0xFFE6FFFA))
                                Text("₹${String.format(Locale.US, "%.0f", pendingDispatchValue)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }

                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.15f)
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("Executed Bills", fontSize = 9.sp, color = Color(0xFFE6FFFA))
                                Text("₹${String.format(Locale.US, "%.0f", executedRevenue)}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF86EFAC))
                            }
                        }

                        if (urgentCount > 0) {
                            Surface(
                                modifier = Modifier.weight(0.9f),
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFDC2626).copy(alpha = 0.85f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("⚡ Urgent STAT", fontSize = 9.sp, color = Color.White)
                                    Text("$urgentCount Pending", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search Party, Order No, Phone or Medicine...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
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

            Spacer(modifier = Modifier.height(8.dp))

            // Status Tabs Scrollable Row
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 0.dp,
                containerColor = Color.Transparent,
                divider = {}
            ) {
                statusTabs.forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                label,
                                fontSize = 11.sp,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == index) Color(0xFF0F766E) else Color(0xFF64748B)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Route & Urgent Filters Row
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = urgentFilterOnly,
                        onClick = { urgentFilterOnly = !urgentFilterOnly },
                        label = { Text("⚡ Urgent STAT Only", fontSize = 10.sp) },
                        leadingIcon = {
                            if (urgentFilterOnly) Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp))
                        }
                    )
                }
                items(listOf("All Routes", "Budge Budge", "Achipur", "Maheshtala", "Pujali", "Batanagar")) { route ->
                    FilterChip(
                        selected = selectedRouteFilter == route,
                        onClick = { selectedRouteFilter = route },
                        label = { Text(route, fontSize = 10.sp) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Orders List
            if (filteredOrders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = Color(0xFFCBD5E1)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "No Advance Party Orders found.",
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF64748B),
                            fontSize = 14.sp
                        )
                        Text(
                            "Tap 'AI Advance Order' below or speak to book party orders.",
                            color = Color(0xFF94A3B8),
                            fontSize = 11.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredOrders, key = { it.id }) { order ->
                        PartyOrderCard(
                            order = order,
                            onExecuteToBill = {
                                viewModel.executePartyOrderToGstInvoice(
                                    order = order,
                                    onSuccess = { invoice ->
                                        Toast.makeText(context, "✅ Order ${order.orderNo} executed! Tax Invoice: ${invoice.invoiceNo}", Toast.LENGTH_LONG).show()
                                        onNavigateToInvoice(invoice.invoiceNo)
                                    },
                                    onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                                )
                            },
                            onUpdateStatus = { newStatus ->
                                viewModel.updatePartyOrderStatus(order.id, newStatus)
                            },
                            onViewSlip = { viewingSlipOrder = order },
                            onCancelOrder = { orderToCancel = order }
                        )
                    }
                }
            }
        }
    }

    // AI Order Booking Dialog
    if (showAiBookingDialog) {
        AiAdvanceOrderBookingDialog(
            viewModel = viewModel,
            onDismiss = { showAiBookingDialog = false },
            onOrderCreated = { newOrder, executeDirectly ->
                if (executeDirectly) {
                    viewModel.savePartyOrder(
                        order = newOrder,
                        onSuccess = {
                            viewModel.executePartyOrderToGstInvoice(
                                order = newOrder,
                                onSuccess = { invoice ->
                                    Toast.makeText(context, "⚡ Order created & executed into Tax Invoice ${invoice.invoiceNo}!", Toast.LENGTH_LONG).show()
                                    onNavigateToInvoice(invoice.invoiceNo)
                                },
                                onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                            )
                        },
                        onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                    )
                } else {
                    viewModel.savePartyOrder(
                        order = newOrder,
                        onSuccess = {
                            Toast.makeText(context, "💾 Order ${newOrder.orderNo} saved to Order Book!", Toast.LENGTH_SHORT).show()
                        },
                        onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                    )
                }
            }
        )
    }

    // Viewing Slip Challan Dialog
    viewingSlipOrder?.let { order ->
        PartyOrderDispatchSlipDialog(
            order = order,
            onDismiss = { viewingSlipOrder = null },
            onExecuteToBill = {
                viewingSlipOrder = null
                viewModel.executePartyOrderToGstInvoice(
                    order = order,
                    onSuccess = { invoice ->
                        Toast.makeText(context, "✅ Executed to Tax Invoice ${invoice.invoiceNo}", Toast.LENGTH_LONG).show()
                        onNavigateToInvoice(invoice.invoiceNo)
                    },
                    onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                )
            }
        )
    }

    // Cancel Order Confirmation
    orderToCancel?.let { order ->
        AlertDialog(
            onDismissRequest = { orderToCancel = null },
            title = { Text("Cancel Order ${order.orderNo}?") },
            text = { Text("Are you sure you want to mark this advance party order as cancelled?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updatePartyOrderStatus(order.id, "CANCELLED")
                        orderToCancel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Cancel Order")
                }
            },
            dismissButton = {
                TextButton(onClick = { orderToCancel = null }) {
                    Text("Go Back")
                }
            }
        )
    }
}

@Composable
private fun PartyOrderCard(
    order: PartyOrder,
    onExecuteToBill: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onViewSlip: () -> Unit,
    onCancelOrder: () -> Unit
) {
    val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
    val orderDateStr = sdf.format(Date(order.orderDate))

    val items: List<PartyOrderItem> = try {
        Json { ignoreUnknownKeys = true }.decodeFromString(
            ListSerializer(PartyOrderItem.serializer()),
            order.itemsJson
        )
    } catch (e: Exception) {
        emptyList()
    }

    val (statusColor, statusLabel) = when (order.status) {
        "BOOKED" -> Color(0xFF0284C7) to "📝 Booked (অপেক্ষমান)"
        "ALLOCATED" -> Color(0xFF7C3AED) to "📦 Packed & Ready"
        "OUT_FOR_DELIVERY" -> Color(0xFFD97706) to "🚚 Out for Delivery"
        "EXECUTED" -> Color(0xFF16A34A) to "✅ Invoiced & Settled"
        else -> Color(0xFFDC2626) to "❌ Cancelled"
    }

    val hasShortage = items.any { it.isStockShortage }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(3.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (order.priority == "URGENT" && order.status != "EXECUTED") Color(0xFFFCA5A5) else Color(0xFFE2E8F0)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Row: Order No & Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        order.orderNo,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color(0xFF0F172A)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Text(
                            order.routeArea,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F766E),
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    if (order.priority == "URGENT") {
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFFEE2E2)
                        ) {
                            Text(
                                "⚡ URGENT",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = statusColor.copy(alpha = 0.12f)
                ) {
                    Text(
                        statusLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Party Name & Delivery Slot
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        order.retailerName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (order.retailerPhone.isNotBlank()) {
                        Text("📞 ${order.retailerPhone}", fontSize = 11.sp, color = Color(0xFF64748B))
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "⏰ ${order.deliveryTimeSlot}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFD97706)
                    )
                    Text("Booked: $orderDateStr", fontSize = 9.sp, color = Color(0xFF94A3B8))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Divider(color = Color(0xFFF1F5F9))
            Spacer(modifier = Modifier.height(8.dp))

            // Item Pills Summary
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items.take(3).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "• ${item.name}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF334155),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.isSubstituteApplied) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("(Substituted)", fontSize = 9.sp, color = Color(0xFF16A34A))
                            }
                        }

                        Text(
                            "Qty: ${item.orderedQty}${if (item.freeQty > 0) "+${item.freeQty}" else ""} @ ₹${item.rate}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0F766E)
                        )
                    }
                }

                if (items.size > 3) {
                    Text(
                        "+ ${items.size - 3} more medicines...",
                        fontSize = 10.sp,
                        color = Color(0xFF94A3B8),
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            if (hasShortage && order.status != "EXECUTED") {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFEF2F2), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "Stock shortage on items! AI substitutes available in Challan.",
                        fontSize = 10.sp,
                        color = Color(0xFFB91C1C),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Financial Breakdown Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Grand Total: ₹${String.format(Locale.US, "%.2f", order.grandTotal)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Text("Advance: ₹${String.format(Locale.US, "%.2f", order.advancePaidAmount)} (${order.advancePaymentMode})", fontSize = 10.sp, color = Color(0xFF2563EB))
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("Balance Due", fontSize = 9.sp, color = Color(0xFF64748B))
                    Text(
                        "₹${String.format(Locale.US, "%.2f", order.balanceDue)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = if (order.balanceDue > 0) Color(0xFFDC2626) else Color(0xFF16A34A)
                    )
                }
            }

            if (order.status == "EXECUTED" && order.executedInvoiceNo.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "📄 Tax Invoice: ${order.executedInvoiceNo}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF16A34A)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // View Slip / Challan
                OutlinedButton(
                    onClick = onViewSlip,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Challan Slip", fontSize = 11.sp)
                }

                // Workflow Stage Button
                when (order.status) {
                    "BOOKED" -> {
                        Button(
                            onClick = { onUpdateStatus("ALLOCATED") },
                            modifier = Modifier.weight(1.1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pack Order", fontSize = 11.sp)
                        }
                    }
                    "ALLOCATED" -> {
                        Button(
                            onClick = { onUpdateStatus("OUT_FOR_DELIVERY") },
                            modifier = Modifier.weight(1.1f),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Dispatch Van", fontSize = 11.sp)
                        }
                    }
                    else -> {}
                }

                // 1-Tap Execute Bill Button (for non-executed orders)
                if (order.status != "EXECUTED" && order.status != "CANCELLED") {
                    Button(
                        onClick = onExecuteToBill,
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("⚡ 1-Tap Bill", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
