package com.example.ui.screens

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.db.Medicine
import com.example.data.partyorder.PartyOrder
import com.example.data.partyorder.PartyOrderItem
import com.example.ui.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*

// Data class for Consolidated Medicine Demand Aggregation
data class AggregatedMedicineDemand(
    val medicineName: String,
    val genericName: String,
    val manufacturer: String,
    val totalOrderedQty: Int,
    val totalFreeQty: Int,
    val totalDemandedQty: Int,
    val currentWarehouseStock: Int,
    val shortageQty: Int,
    val isShortage: Boolean,
    val estimatedTotalValue: Double,
    val orderingRetailers: List<RetailerOrderShare>
)

data class RetailerOrderShare(
    val retailerId: Int,
    val retailerName: String,
    val retailerPhone: String,
    val orderNo: String,
    val orderedQty: Int,
    val freeQty: Int,
    val rate: Double,
    val routeArea: String,
    val status: String,
    val orderDate: Long
)

// Date Range Filter Enum
enum class OrderDateFilter(val label: String) {
    ALL_TIME("সকল তারিখ (All)"),
    TODAY("আজ (Today)"),
    YESTERDAY("গতকাল (Yesterday)"),
    LAST_7_DAYS("গত ৭ দিন (7 Days)"),
    THIS_MONTH("চলতি মাস (This Month)"),
    CUSTOM("নির্দিষ্ট তারিখ (Custom)")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdvancePartyOrderScreen(
    viewModel: MainViewModel,
    onNavigateToInvoice: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val partyOrders by viewModel.partyOrders.collectAsState()
    val medicines by viewModel.medicines.collectAsState()
    val isProcessing by viewModel.isProcessingPartyOrder.collectAsState()

    // Screen Modes: 0 -> Individual Retailers (দোকানদার ভিত্তিক), 1 -> Medicine Demand Summary (মেডিসিন সামারি)
    var activeViewMode by remember { mutableStateOf(0) }

    // Date Filter State
    var selectedDateFilter by remember { mutableStateOf(OrderDateFilter.ALL_TIME) }
    var customSelectedCalendar by remember { mutableStateOf<Calendar?>(null) }
    val sdfDateOnly = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusTab by remember { mutableStateOf(0) } // 0: All, 1: Booked, 2: Allocated, 3: Out for Delivery, 4: Executed, 5: Cancelled
    var selectedRouteFilter by remember { mutableStateOf("All Routes") }
    var urgentFilterOnly by remember { mutableStateOf(false) }
    var shortageFilterOnly by remember { mutableStateOf(false) }

    var showAiBookingDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var viewingSlipOrder by remember { mutableStateOf<PartyOrder?>(null) }
    var orderToCancel by remember { mutableStateOf<PartyOrder?>(null) }

    // Camera & Gallery Scanner for Paper Slips
    var showPaperScanSourceDialog by remember { mutableStateOf(false) }
    var isScanningPaper by remember { mutableStateOf(false) }

    val cameraPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        bitmap?.let {
            isScanningPaper = true
            val outputStream = ByteArrayOutputStream()
            it.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
            val base64 = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
            viewModel.parsePartyOrderFromImage(
                base64Image = base64,
                mimeType = "image/jpeg",
                onSuccess = {
                    isScanningPaper = false
                    showAiBookingDialog = true
                    Toast.makeText(context, "✅ কাগজের অর্ডার সফলভাবে স্ক্যান করা হয়েছে!", Toast.LENGTH_SHORT).show()
                },
                onError = { err ->
                    isScanningPaper = false
                    Toast.makeText(context, "OCR Error: $err", Toast.LENGTH_LONG).show()
                }
            )
        }
    }

    val galleryImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                isScanningPaper = true
                val inputStream: InputStream? = context.contentResolver.openInputStream(it)
                val bytes = inputStream?.readBytes()
                if (bytes != null) {
                    val mimeType = context.contentResolver.getType(it) ?: "image/jpeg"
                    val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    viewModel.parsePartyOrderFromImage(
                        base64Image = base64,
                        mimeType = mimeType,
                        onSuccess = {
                            isScanningPaper = false
                            showAiBookingDialog = true
                            Toast.makeText(context, "✅ কাগজের অর্ডারের ছবি পড়া হয়েছে!", Toast.LENGTH_SHORT).show()
                        },
                        onError = { err ->
                            isScanningPaper = false
                            Toast.makeText(context, "OCR Error: $err", Toast.LENGTH_LONG).show()
                        }
                    )
                } else {
                    isScanningPaper = false
                }
            } catch (e: Exception) {
                isScanningPaper = false
                Toast.makeText(context, "Error loading image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Helper to test if an order matches the selected Date Filter
    fun matchesDate(orderDate: Long): Boolean {
        val orderCal = Calendar.getInstance().apply { timeInMillis = orderDate }
        val nowCal = Calendar.getInstance()

        return when (selectedDateFilter) {
            OrderDateFilter.ALL_TIME -> true
            OrderDateFilter.TODAY -> {
                orderCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                orderCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
            }
            OrderDateFilter.YESTERDAY -> {
                val yestCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                orderCal.get(Calendar.YEAR) == yestCal.get(Calendar.YEAR) &&
                orderCal.get(Calendar.DAY_OF_YEAR) == yestCal.get(Calendar.DAY_OF_YEAR)
            }
            OrderDateFilter.LAST_7_DAYS -> {
                val sevenDaysAgo = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -7) }
                orderDate >= sevenDaysAgo.timeInMillis
            }
            OrderDateFilter.THIS_MONTH -> {
                orderCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
                orderCal.get(Calendar.MONTH) == nowCal.get(Calendar.MONTH)
            }
            OrderDateFilter.CUSTOM -> {
                val custom = customSelectedCalendar ?: return true
                orderCal.get(Calendar.YEAR) == custom.get(Calendar.YEAR) &&
                orderCal.get(Calendar.DAY_OF_YEAR) == custom.get(Calendar.DAY_OF_YEAR)
            }
        }
    }

    // Date-Filtered Retailer Orders
    val filteredOrders = remember(partyOrders, searchQuery, selectedStatusTab, selectedRouteFilter, urgentFilterOnly, selectedDateFilter, customSelectedCalendar) {
        partyOrders.filter { order ->
            val matchesDateFilter = matchesDate(order.orderDate)

            val matchesTab = when (selectedStatusTab) {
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
                order.routeArea.contains(searchQuery, ignoreCase = true) ||
                order.itemsJson.contains(searchQuery, ignoreCase = true)

            matchesDateFilter && matchesTab && matchesRoute && matchesUrgent && matchesSearch
        }
    }

    // Consolidated Medicine Demand Summary Calculation (Filtered by Date & Status)
    val aggregatedMedicineDemands = remember(partyOrders, medicines, searchQuery, shortageFilterOnly, selectedDateFilter, customSelectedCalendar) {
        val activeOrders = partyOrders.filter {
            it.status != "CANCELLED" && it.status != "EXECUTED" && matchesDate(it.orderDate)
        }
        val map = mutableMapOf<String, MutableList<Pair<PartyOrder, PartyOrderItem>>>()

        activeOrders.forEach { order ->
            try {
                val items: List<PartyOrderItem> = Json { ignoreUnknownKeys = true }.decodeFromString(
                    ListSerializer(PartyOrderItem.serializer()),
                    order.itemsJson
                )
                items.forEach { item ->
                    val key = item.name.trim().lowercase()
                    if (key.isNotBlank()) {
                        map.getOrPut(key) { mutableListOf() }.add(order to item)
                    }
                }
            } catch (e: Exception) {
                // Ignore parse failures
            }
        }

        map.map { (key, orderItemPairs) ->
            val firstItem = orderItemPairs.first().second
            val totalOrdered = orderItemPairs.sumOf { it.second.orderedQty }
            val totalFree = orderItemPairs.sumOf { it.second.freeQty }
            val totalNeeded = totalOrdered + totalFree

            // Lookup warehouse stock
            val matchedMed = medicines.firstOrNull { it.name.trim().equals(firstItem.name.trim(), ignoreCase = true) }
            val currentStock = matchedMed?.stockQty ?: firstItem.availableStockQty
            val shortage = maxOf(0, totalNeeded - currentStock)
            val isShort = shortage > 0

            val retailerShares = orderItemPairs.map { (order, item) ->
                RetailerOrderShare(
                    retailerId = order.retailerId,
                    retailerName = order.retailerName,
                    retailerPhone = order.retailerPhone,
                    orderNo = order.orderNo,
                    orderedQty = item.orderedQty,
                    freeQty = item.freeQty,
                    rate = item.rate,
                    routeArea = order.routeArea,
                    status = order.status,
                    orderDate = order.orderDate
                )
            }

            AggregatedMedicineDemand(
                medicineName = firstItem.name,
                genericName = firstItem.genericName.ifBlank { matchedMed?.composition ?: "" },
                manufacturer = firstItem.manufacturer.ifBlank { matchedMed?.manufacturer ?: "Pharma Corp" },
                totalOrderedQty = totalOrdered,
                totalFreeQty = totalFree,
                totalDemandedQty = totalNeeded,
                currentWarehouseStock = currentStock,
                shortageQty = shortage,
                isShortage = isShort,
                estimatedTotalValue = orderItemPairs.sumOf { it.second.totalAmount },
                orderingRetailers = retailerShares
            )
        }.filter { summary ->
            val matchesSearch = searchQuery.isBlank() ||
                summary.medicineName.contains(searchQuery, ignoreCase = true) ||
                summary.genericName.contains(searchQuery, ignoreCase = true) ||
                summary.manufacturer.contains(searchQuery, ignoreCase = true) ||
                summary.orderingRetailers.any { it.retailerName.contains(searchQuery, ignoreCase = true) }

            val matchesShortage = !shortageFilterOnly || summary.isShortage
            matchesSearch && matchesShortage
        }.sortedWith(compareByDescending<AggregatedMedicineDemand> { it.isShortage }.thenByDescending { it.totalDemandedQty })
    }

    // Pipeline Analytics Totals for Selected Date
    val pendingDispatchValue = filteredOrders.filter { it.status == "BOOKED" || it.status == "ALLOCATED" || it.status == "OUT_FOR_DELIVERY" }.sumOf { it.grandTotal }
    val totalActiveDemandedUnits = aggregatedMedicineDemands.sumOf { it.totalDemandedQty }
    val totalShortageItemsCount = aggregatedMedicineDemands.count { it.isShortage }

    val statusTabs = listOf(
        "All (${filteredOrders.size})",
        "📝 Booked (${filteredOrders.count { it.status == "BOOKED" }})",
        "📦 Packed (${filteredOrders.count { it.status == "ALLOCATED" }})",
        "🚚 Dispatch (${filteredOrders.count { it.status == "OUT_FOR_DELIVERY" }})",
        "✅ Invoiced (${filteredOrders.count { it.status == "EXECUTED" }})",
        "❌ Cancelled (${filteredOrders.count { it.status == "CANCELLED" }})"
    )

    Scaffold(
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Quick Scan Handwritten Paper Button
                FloatingActionButton(
                    onClick = { showPaperScanSourceDialog = true },
                    containerColor = Color(0xFFD97706),
                    contentColor = Color.White,
                    shape = CircleShape
                ) {
                    Icon(Icons.Default.PhotoCamera, contentDescription = "Scan Handwritten Paper Order")
                }

                // AI Advance Order FAB
                ExtendedFloatingActionButton(
                    onClick = { showAiBookingDialog = true },
                    containerColor = Color(0xFF0F766E),
                    contentColor = Color.White,
                    icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                    text = { Text("AI Advance Order", fontWeight = FontWeight.Bold) }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp, vertical = 6.dp)
        ) {
            // Header Hero Banner
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F766E)),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(4.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MenuBook, contentDescription = null, tint = Color(0xFFCCFBF1), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Wholesale Order Book",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text(
                                "M/S HEALTH CARE • Pharma Demand & Retailer Dispatch",
                                fontSize = 11.sp,
                                color = Color(0xFFCCFBF1)
                            )
                        }

                        // Top Action Icons: [📸 Scan Paper] and [📤 Export Hub]
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            // 📸 Scan Paper Button
                            IconButton(
                                onClick = { showPaperScanSourceDialog = true }
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFF59E0B),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.DocumentScanner, contentDescription = "Scan Paper Order", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }

                            // 📤 Date-wise Export Hub Button
                            IconButton(
                                onClick = { showExportDialog = true }
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.25f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.FileDownload, contentDescription = "Export Order Summary", tint = Color.White, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // KPI Metrics Row (Filtered by Selected Date)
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
                                Text("Demand Units", fontSize = 9.sp, color = Color(0xFFE6FFFA))
                                Text("$totalActiveDemandedUnits Strips", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF86EFAC))
                            }
                        }

                        if (totalShortageItemsCount > 0) {
                            Surface(
                                modifier = Modifier.weight(0.95f),
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFDC2626).copy(alpha = 0.85f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    Text("⚠️ Shortage", fontSize = 9.sp, color = Color.White)
                                    Text("$totalShortageItemsCount Items", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 📅 DATE SELECTION FILTER BAR
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.DateRange, contentDescription = null, tint = Color(0xFF0F766E), modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("তারিখ নির্বাচন (Date Filter):", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                        }

                        // Current Active Date Badge
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF0F766E).copy(alpha = 0.12f)
                        ) {
                            Text(
                                when (selectedDateFilter) {
                                    OrderDateFilter.CUSTOM -> customSelectedCalendar?.let { sdfDateOnly.format(it.time) } ?: "Custom"
                                    else -> selectedDateFilter.label
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F766E),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Date Filter Chips
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        items(OrderDateFilter.values()) { filter ->
                            val isSelected = selectedDateFilter == filter
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    if (filter == OrderDateFilter.CUSTOM) {
                                        val now = Calendar.getInstance()
                                        DatePickerDialog(
                                            context,
                                            { _, year, month, dayOfMonth ->
                                                customSelectedCalendar = Calendar.getInstance().apply {
                                                    set(year, month, dayOfMonth)
                                                }
                                                selectedDateFilter = OrderDateFilter.CUSTOM
                                            },
                                            now.get(Calendar.YEAR),
                                            now.get(Calendar.MONTH),
                                            now.get(Calendar.DAY_OF_MONTH)
                                        ).show()
                                    } else {
                                        selectedDateFilter = filter
                                    }
                                },
                                label = {
                                    Text(
                                        filter.label,
                                        fontSize = 10.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFCCFBF1),
                                    selectedLabelColor = Color(0xFF0F766E)
                                )
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Dual View Mode Toggle: [ Individual Retailer Wise ] vs [ Total Medicine Summary ]
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFF1F5F9),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Mode 0: Retailer Wise
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (activeViewMode == 0) Color.White else Color.Transparent,
                        shadowElevation = if (activeViewMode == 0) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { activeViewMode = 0 }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Storefront,
                                contentDescription = null,
                                tint = if (activeViewMode == 0) Color(0xFF0F766E) else Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "🏪 দোকানদার ভিত্তিক (${filteredOrders.size})",
                                fontSize = 12.sp,
                                fontWeight = if (activeViewMode == 0) FontWeight.Bold else FontWeight.Medium,
                                color = if (activeViewMode == 0) Color(0xFF0F766E) else Color(0xFF64748B)
                            )
                        }
                    }

                    // Mode 1: Total Medicine Summary
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (activeViewMode == 1) Color.White else Color.Transparent,
                        shadowElevation = if (activeViewMode == 1) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { activeViewMode = 1 }
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Medication,
                                contentDescription = null,
                                tint = if (activeViewMode == 1) Color(0xFF0F766E) else Color(0xFF64748B),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "📊 মেডিসিন সামারি (${aggregatedMedicineDemands.size})",
                                fontSize = 12.sp,
                                fontWeight = if (activeViewMode == 1) FontWeight.Bold else FontWeight.Medium,
                                color = if (activeViewMode == 1) Color(0xFF0F766E) else Color(0xFF64748B)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        if (activeViewMode == 0) "Search Shop Name, Party ID, Phone, Medicine..."
                        else "Search Medicine Name, Company, Composition...",
                        fontSize = 12.sp
                    )
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF0F766E),
                    unfocusedBorderColor = Color(0xFFCBD5E1)
                )
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Loading / Scanning Paper Indicator
            if (isScanningPaper || isProcessing) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                    border = BorderStroke(1.dp, Color(0xFFFDE68A))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFFD97706))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("🤖 AI Vision: কাগজের অর্ডার প্রসেস হচ্ছে...", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                            Text("হাতে লেখা ওষুধের নাম, কোয়ান্টিটি ও দোকানদার শনাক্ত করা হচ্ছে...", fontSize = 10.sp, color = Color(0xFFB45309))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            // MODE 0: INDIVIDUAL RETAILER VIEW
            if (activeViewMode == 0) {
                // Status Tabs Scrollable Row
                ScrollableTabRow(
                    selectedTabIndex = selectedStatusTab,
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    divider = {}
                ) {
                    statusTabs.forEachIndexed { index, label ->
                        Tab(
                            selected = selectedStatusTab == index,
                            onClick = { selectedStatusTab = index },
                            text = {
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selectedStatusTab == index) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedStatusTab == index) Color(0xFF0F766E) else Color(0xFF64748B)
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Route & Urgent Filters Row
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = urgentFilterOnly,
                            onClick = { urgentFilterOnly = !urgentFilterOnly },
                            label = { Text("⚡ Urgent Only", fontSize = 10.sp) },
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

                Spacer(modifier = Modifier.height(6.dp))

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
                                "No Advance Party Orders found for selected date.",
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF64748B),
                                fontSize = 14.sp
                            )
                            Text(
                                "Tap '📸 Scan Paper' or 'AI Advance Order' to book orders.",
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
                            RetailerPartyOrderCard(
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
                                onCancelOrder = { orderToCancel = order },
                                onCallRetailer = { phone ->
                                    if (phone.isNotBlank()) {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                        context.startActivity(intent)
                                    }
                                },
                                onWhatsAppRetailer = { orderObj ->
                                    if (orderObj.retailerPhone.isNotBlank()) {
                                        val cleanPhone = orderObj.retailerPhone.replace("+", "").replace(" ", "").trim()
                                        val finalPhone = if (cleanPhone.length == 10) "91$cleanPhone" else cleanPhone
                                        val msg = "নমস্কার ${orderObj.retailerName},\nM/S HEALTH CARE (বাজে বাজে) থেকে আপনার অর্ডার ${orderObj.orderNo} নথিভুক্ত হয়েছে। মোট প্রদেয় মূল্য: ₹${String.format(Locale.US, "%.2f", orderObj.grandTotal)}। ডেলিভারি টাইম: ${orderObj.deliveryTimeSlot}।"
                                        val url = "https://api.whatsapp.com/send?phone=$finalPhone&text=${Uri.encode(msg)}"
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                        try {
                                            context.startActivity(intent)
                                        } catch (e: Exception) {
                                            Toast.makeText(context, "WhatsApp app not installed", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                }
                            )
                        }
                    }
                }
            } else {
                // MODE 1: TOTAL CONSOLIDATED MEDICINE DEMAND SUMMARY
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "মোট চাহিদা সামারি (${aggregatedMedicineDemands.size} প্রকারের ওষুধ)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F766E)
                    )

                    FilterChip(
                        selected = shortageFilterOnly,
                        onClick = { shortageFilterOnly = !shortageFilterOnly },
                        label = { Text("⚠️ Shortage Only ($totalShortageItemsCount)", fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color(0xFFFEE2E2),
                            selectedLabelColor = Color(0xFFDC2626)
                        )
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (aggregatedMedicineDemands.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(48.dp), tint = Color(0xFFCBD5E1))
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("No medicine demands in active orders for selected date.", fontWeight = FontWeight.Medium, color = Color(0xFF64748B), fontSize = 14.sp)
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(aggregatedMedicineDemands, key = { it.medicineName }) { medSummary ->
                            ConsolidatedMedicineDemandCard(
                                summary = medSummary,
                                onCallRetailer = { phone ->
                                    if (phone.isNotBlank()) {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                        context.startActivity(intent)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // 📸 Paper Scan Source Picker Dialog (Camera vs Gallery)
    if (showPaperScanSourceDialog) {
        AlertDialog(
            onDismissRequest = { showPaperScanSourceDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = Color(0xFFD97706))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("কাগজে লেখা অর্ডারের ছবি স্ক্যান", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "দোকানদার কাগজে লিখে পাঠানো স্লিপ বা মেমো সরাসরি ক্যামেরা দিয়ে ছবি তুলুন অথবা গ্যালারি থেকে সিলেক্ট করুন। AI স্বয়ংক্রিয়ভাবে পড়ে অর্ডার সামারিতে যোগ করে দেবে।",
                        fontSize = 12.sp,
                        color = Color(0xFF475569)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Camera Option
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    showPaperScanSourceDialog = false
                                    cameraPhotoLauncher.launch(null)
                                },
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF3C7)),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(32.dp))
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("ক্যামেরা দিয়ে তুলুন", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF92400E))
                                Text("Take Camera Photo", fontSize = 9.sp, color = Color(0xFFB45309))
                            }
                        }

                        // Gallery Option
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    showPaperScanSourceDialog = false
                                    galleryImageLauncher.launch("image/*")
                                },
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2FE)),
                            border = BorderStroke(1.dp, Color(0xFF0284C7)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(32.dp))
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("গ্যালারি থেকে নিন", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0369A1))
                                Text("Pick from Gallery", fontSize = 9.sp, color = Color(0xFF0284C7))
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPaperScanSourceDialog = false }) {
                    Text("বাতিল (Close)")
                }
            }
        )
    }

    // 📤 Date-wise Export Hub Dialog
    if (showExportDialog) {
        OrderBookExportHubDialog(
            dateFilterName = when (selectedDateFilter) {
                OrderDateFilter.CUSTOM -> customSelectedCalendar?.let { sdfDateOnly.format(it.time) } ?: "Custom Date"
                else -> selectedDateFilter.label
            },
            medicineDemands = aggregatedMedicineDemands,
            retailerOrders = filteredOrders,
            onDismiss = { showExportDialog = false }
        )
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
                            Toast.makeText(context, "💾 Order ${newOrder.orderNo} saved to Order Book & Medicine Summary updated!", Toast.LENGTH_SHORT).show()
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

// =========================================================================
// 1. INDIVIDUAL RETAILER ORDER CARD (দোকানদার ভিত্তিক বিস্তারিত কার্ড)
// =========================================================================
@Composable
private fun RetailerPartyOrderCard(
    order: PartyOrder,
    onExecuteToBill: () -> Unit,
    onUpdateStatus: (String) -> Unit,
    onViewSlip: () -> Unit,
    onCancelOrder: () -> Unit,
    onCallRetailer: (String) -> Unit,
    onWhatsAppRetailer: (PartyOrder) -> Unit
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
        border = BorderStroke(
            1.dp,
            if (order.priority == "URGENT" && order.status != "EXECUTED") Color(0xFFFCA5A5) else Color(0xFFE2E8F0)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Top Row: Retailer Unique Party Code & Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Unique Party ID Tag
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF0F766E).copy(alpha = 0.12f)
                    ) {
                        Text(
                            "ID: #${if (order.retailerId > 0) "RET-${order.retailerId}" else "P-${order.id}"}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0F766E),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Text(
                        order.orderNo,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF334155)
                    )

                    Spacer(modifier = Modifier.width(4.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFFF1F5F9)
                    ) {
                        Text(
                            order.routeArea,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF475569),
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

            // Retailer Shop Name & Direct Action Buttons (Call / WhatsApp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        order.retailerName,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (order.retailerPhone.isNotBlank()) {
                        Text(
                            "📱 Phone: ${order.retailerPhone} ${if (order.retailerBcdaNo.isNotBlank()) "• BCDA: ${order.retailerBcdaNo}" else ""}",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }

                // Call & WhatsApp Direct Actions
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (order.retailerPhone.isNotBlank()) {
                        IconButton(
                            onClick = { onCallRetailer(order.retailerPhone) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0284C7).copy(alpha = 0.12f),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Call, contentDescription = "Call", tint = Color(0xFF0284C7), modifier = Modifier.size(15.dp))
                                }
                            }
                        }

                        IconButton(
                            onClick = { onWhatsAppRetailer(order) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF16A34A).copy(alpha = 0.12f),
                                modifier = Modifier.size(28.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "WhatsApp", tint = Color(0xFF16A34A), modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Time Slot Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Schedule, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Slot: ${order.deliveryTimeSlot}", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFD97706))
                }
                Text("Booked: $orderDateStr", fontSize = 9.sp, color = Color(0xFF94A3B8))
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color(0xFFF1F5F9))
            Spacer(modifier = Modifier.height(8.dp))

            // Ordered Medicines Item List
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items.take(4).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "💊 ${item.name}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF334155),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.isSubstituteApplied) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("(Sub)", fontSize = 9.sp, color = Color(0xFF16A34A), fontWeight = FontWeight.Bold)
                            }
                        }

                        Text(
                            "Qty: ${item.orderedQty}${if (item.freeQty > 0) "+${item.freeQty}" else ""} @ ₹${item.rate} = ₹${String.format(Locale.US, "%.1f", item.totalAmount)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F766E)
                        )
                    }
                }

                if (items.size > 4) {
                    Text(
                        "+ ${items.size - 4} more medicines in this order...",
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

            // Financial Summary Row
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
                    Text("Balance Due: ₹${String.format(Locale.US, "%.2f", order.balanceDue)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (order.balanceDue > 0) Color(0xFFDC2626) else Color(0xFF16A34A))
                    Text("Items: ${items.size} Lines", fontSize = 10.sp, color = Color(0xFF64748B))
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onViewSlip,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Challan Slip", fontSize = 11.sp)
                }

                if (order.status != "EXECUTED" && order.status != "CANCELLED") {
                    Button(
                        onClick = onExecuteToBill,
                        modifier = Modifier.weight(1.3f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Execute GST Bill", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                } else if (order.status == "EXECUTED") {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFDCFCE7),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Text(
                            "✅ Inv #${order.executedInvoiceNo}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF16A34A),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }

                // Status Change Menu or Cancel
                if (order.status != "EXECUTED" && order.status != "CANCELLED") {
                    IconButton(
                        onClick = onCancelOrder,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel Order", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// =========================================================================
// 2. CONSOLIDATED MEDICINE DEMAND CARD (একত্রিত মোট ওষুধের চাহিদা কার্ড)
// =========================================================================
@Composable
private fun ConsolidatedMedicineDemandCard(
    summary: AggregatedMedicineDemand,
    onCallRetailer: (String) -> Unit
) {
    var expandedRetailers by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp),
        border = BorderStroke(
            1.dp,
            if (summary.isShortage) Color(0xFFFCA5A5) else Color(0xFFE2E8F0)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Top Row: Medicine Name & Total Demanded Units
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        summary.medicineName,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        color = Color(0xFF0F172A)
                    )
                    if (summary.genericName.isNotBlank() || summary.manufacturer.isNotBlank()) {
                        Text(
                            "${summary.genericName} • ${summary.manufacturer}",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Total Demand Strip Badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF0F766E).copy(alpha = 0.12f)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text("মোট চাহিদা", fontSize = 9.sp, color = Color(0xFF0F766E))
                        Text(
                            "${summary.totalDemandedQty} Strips",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0F766E)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Stock Breakdown Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Retail Orders: ${summary.totalOrderedQty} + Free: ${summary.totalFreeQty}", fontSize = 10.sp, color = Color(0xFF475569))
                    Text("Warehouse Stock: ${summary.currentWarehouseStock} Strips", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (summary.isShortage) Color(0xFFDC2626) else Color(0xFF16A34A))
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (summary.isShortage) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFFEE2E2)
                        ) {
                            Text(
                                "⚠️ ঘাটতি: ${summary.shortageQty} Strips",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFDC2626),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = Color(0xFFDCFCE7)
                        ) {
                            Text(
                                "✅ পর্যাপ্ত স্টক আছে",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF16A34A),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text("Est Value: ₹${String.format(Locale.US, "%.1f", summary.estimatedTotalValue)}", fontSize = 10.sp, color = Color(0xFF64748B))
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Expandable Retailers Breakdown Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expandedRetailers = !expandedRetailers }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Storefront,
                        contentDescription = null,
                        tint = Color(0xFF0F766E),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "দোকানদার ভিত্তিক তালিকা (${summary.orderingRetailers.size} টি দোকান)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F766E)
                    )
                }

                Icon(
                    if (expandedRetailers) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = Color(0xFF0F766E),
                    modifier = Modifier.size(18.dp)
                )
            }

            // Expanded List of Retailers
            AnimatedVisibility(visible = expandedRetailers) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    HorizontalDivider(color = Color(0xFFF1F5F9))

                    summary.orderingRetailers.forEach { share ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF1F5F9).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        share.retailerName,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1E293B)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        "(ID: #${share.retailerId})",
                                        fontSize = 9.sp,
                                        color = Color(0xFF64748B)
                                    )
                                }
                                Text(
                                    "${share.routeArea} • ${share.orderNo} • 📱 ${share.retailerPhone}",
                                    fontSize = 9.sp,
                                    color = Color(0xFF64748B)
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        "${share.orderedQty}${if (share.freeQty > 0) "+${share.freeQty}" else ""} Strips",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF0F766E)
                                    )
                                    Text("@ ₹${share.rate}", fontSize = 9.sp, color = Color(0xFF64748B))
                                }

                                if (share.retailerPhone.isNotBlank()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    IconButton(
                                        onClick = { onCallRetailer(share.retailerPhone) },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = "Call", tint = Color(0xFF0284C7), modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// 3. ORDER BOOK EXPORT HUB DIALOG (তারিখ ভিত্তিক মোট ও আলাদা এক্সপোর্ট হাব)
// =========================================================================
@Composable
private fun OrderBookExportHubDialog(
    dateFilterName: String,
    medicineDemands: List<AggregatedMedicineDemand>,
    retailerOrders: List<PartyOrder>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var exportTab by remember { mutableStateOf(0) } // 0: Medicine Summary, 1: Retailer Orders, 2: Full Detailed Breakdown

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Dialog Title
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "📤 Order Book Export Hub",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F766E)
                        )
                        Text(
                            "তারিখ: $dateFilterName • M/S HEALTH CARE",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tabs: [1. মেডিসিন মোট সামারি] | [2. দোকানদার অর্ডার তালিকা]
                TabRow(selectedTabIndex = exportTab) {
                    Tab(
                        selected = exportTab == 0,
                        onClick = { exportTab = 0 },
                        text = { Text("📊 মেডিসিন সামারি (${medicineDemands.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = exportTab == 1,
                        onClick = { exportTab = 1 },
                        text = { Text("🏪 দোকানদার তালিকা (${retailerOrders.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Tab Content Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    if (exportTab == 0) {
                        // Medicine Demand Summary Preview
                        if (medicineDemands.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No medicine demand records for $dateFilterName", color = Color.Gray, fontSize = 12.sp)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(medicineDemands) { med ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(med.medicineName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                                            Text("Stock: ${med.currentWarehouseStock} | ${if (med.isShortage) "⚠️ Shortage: ${med.shortageQty}" else "✅ OK"}", fontSize = 9.sp, color = if (med.isShortage) Color(0xFFDC2626) else Color(0xFF16A34A))
                                        }
                                        Text("${med.totalDemandedQty} Strips (${med.orderingRetailers.size} Shops)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F766E))
                                    }
                                    HorizontalDivider(color = Color(0xFFF1F5F9))
                                }
                            }
                        }
                    } else {
                        // Retailer Orders Preview
                        if (retailerOrders.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("No retailer orders found for $dateFilterName", color = Color.Gray, fontSize = 12.sp)
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(retailerOrders) { order ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(order.retailerName, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                                            Text("ID: #${order.retailerId} • 📱 ${order.retailerPhone} • ${order.routeArea}", fontSize = 9.sp, color = Color(0xFF64748B))
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("₹${String.format(Locale.US, "%.0f", order.grandTotal)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F766E))
                                            Text(order.status, fontSize = 9.sp, color = Color(0xFF64748B))
                                        }
                                    }
                                    HorizontalDivider(color = Color(0xFFF1F5F9))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Export Action Buttons: WhatsApp & CSV / Share Sheet
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // WhatsApp Share
                    Button(
                        onClick = {
                            val textToSend = if (exportTab == 0) {
                                buildString {
                                    appendLine("📋 *M/S HEALTH CARE - CONSOLIDATED MEDICINE DEMAND*")
                                    appendLine("📅 তারিখ (Date Filter): *$dateFilterName*")
                                    appendLine("━━━━━━━━━━━━━━━━━━━━━━━━")
                                    medicineDemands.forEachIndexed { idx, med ->
                                        appendLine("${idx + 1}. *${med.medicineName}*")
                                        appendLine("   📦 মোট চাহিদা: *${med.totalDemandedQty} Strips* (${med.totalOrderedQty} + Free ${med.totalFreeQty})")
                                        appendLine("   🏬 স্টক: ${med.currentWarehouseStock} | ${if (med.isShortage) "⚠️ ঘাটতি: ${med.shortageQty}" else "✅ পর্যাপ্ত"}")
                                        appendLine("   🏪 দোকানদার সংখ্যা: ${med.orderingRetailers.size} টি দোকান")
                                    }
                                    appendLine("━━━━━━━━━━━━━━━━━━━━━━━━")
                                    appendLine("মোট আইটেম: ${medicineDemands.size} | মোট ইউনিট: ${medicineDemands.sumOf { it.totalDemandedQty }} Strips")
                                }
                            } else {
                                buildString {
                                    appendLine("🏪 *M/S HEALTH CARE - RETAILER PARTY ORDER REGISTER*")
                                    appendLine("📅 তারিখ (Date Filter): *$dateFilterName*")
                                    appendLine("━━━━━━━━━━━━━━━━━━━━━━━━")
                                    retailerOrders.forEachIndexed { idx, order ->
                                        appendLine("${idx + 1}. *${order.retailerName}* (ID: #${order.retailerId})")
                                        appendLine("   📱 Phone: ${order.retailerPhone} | রুট: ${order.routeArea}")
                                        appendLine("   💰 অর্ডার মূল্য: ₹${String.format(Locale.US, "%.2f", order.grandTotal)} | অগ্রিম: ₹${order.advancePaidAmount}")
                                        appendLine("   🚚 স্লট: ${order.deliveryTimeSlot} | স্ট্যাটাস: ${order.status}")
                                        appendLine("   ---")
                                    }
                                    appendLine("━━━━━━━━━━━━━━━━━━━━━━━━")
                                    appendLine("মোট অর্ডার: ${retailerOrders.size} টি | মোট পাইপলাইন: ₹${String.format(Locale.US, "%.2f", retailerOrders.sumOf { it.grandTotal })}")
                                }
                            }

                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, textToSend)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Order Book Summary via WhatsApp"))
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("WhatsApp Share", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    // CSV / Text Share
                    Button(
                        onClick = {
                            val csvContent = if (exportTab == 0) {
                                buildString {
                                    appendLine("SL,Medicine Name,Generic Composition,Manufacturer,Total Demanded Strips,Free Scheme,Current Stock,Shortage Qty,Est Value,Ordering Retailers Count")
                                    medicineDemands.forEachIndexed { idx, med ->
                                        appendLine("${idx + 1},\"${med.medicineName}\",\"${med.genericName}\",\"${med.manufacturer}\",${med.totalDemandedQty},${med.totalFreeQty},${med.currentWarehouseStock},${med.shortageQty},${med.estimatedTotalValue},${med.orderingRetailers.size}")
                                    }
                                }
                            } else {
                                buildString {
                                    appendLine("SL,Order No,Retailer ID,Retailer Name,Phone,Route Area,Order Date,Delivery Slot,Priority,Grand Total,Advance Paid,Balance Due,Status")
                                    val sdf = SimpleDateFormat("dd-MM-yyyy", Locale.US)
                                    retailerOrders.forEachIndexed { idx, order ->
                                        appendLine("${idx + 1},${order.orderNo},${order.retailerId},\"${order.retailerName}\",${order.retailerPhone},\"${order.routeArea}\",\"${sdf.format(Date(order.orderDate))}\",\"${order.deliveryTimeSlot}\",${order.priority},${order.grandTotal},${order.advancePaidAmount},${order.balanceDue},${order.status}")
                                    }
                                }
                            }

                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TEXT, csvContent)
                                putExtra(Intent.EXTRA_SUBJECT, "M/S HEALTH CARE Export - $dateFilterName")
                                type = "text/csv"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Export CSV File"))
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Export CSV / Sheet", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
