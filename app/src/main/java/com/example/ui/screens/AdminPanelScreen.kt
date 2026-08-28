package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.auth.AuthManager
import com.example.data.auth.UserRole
import com.example.data.db.SalaryPayment
import com.example.data.db.StaffMember
import com.example.ui.MainViewModel
import com.example.util.BillProfitSummary
import com.example.util.DailyProfitSummary
import com.example.util.MonthlyProfitSummary
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    viewModel: MainViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val activeSession by AuthManager.activeSession.collectAsStateWithLifecycle()
    val staffMembers by viewModel.staffMembers.collectAsStateWithLifecycle()
    val salaryPayments by viewModel.salaryPayments.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val medicines by viewModel.medicines.collectAsStateWithLifecycle()

    // PIN Authentication Gate State
    var isUnlocked by remember {
        mutableStateOf(activeSession?.role == UserRole.SUPER_ADMIN)
    }
    var enteredPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var isPinVisible by remember { mutableStateOf(false) }

    // Navigation Tab within Admin Panel
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Profit & Margins, 1: Staff & Payroll, 2: Delivery Charges, 3: Security Settings

    // Profit Hub States
    var profitTimeMode by remember { mutableStateOf("PER_DAY") } // "PER_DAY", "PER_BILL", "PER_MONTH"
    var selectedMonthYear by remember {
        val cal = Calendar.getInstance()
        val m = String.format(Locale.US, "%02d", cal.get(Calendar.MONTH) + 1)
        val y = cal.get(Calendar.YEAR)
        mutableStateOf("$m/$y") // e.g. "08/2026"
    }
    var billSearchQuery by remember { mutableStateOf("") }
    var expandedBillId by remember { mutableStateOf<Int?>(null) }

    // Staff Dialog States
    var showAddEditStaffDialog by remember { mutableStateOf(false) }
    var staffToEdit by remember { mutableStateOf<StaffMember?>(null) }
    var showPaySalaryDialog by remember { mutableStateOf<StaffMember?>(null) }
    var showSalarySlipDialog by remember { mutableStateOf<SalaryPayment?>(null) }

    // Delivery Config States
    var deliveryConfig by remember { mutableStateOf(AuthManager.getDeliveryConfig(context)) }

    // Security Settings State
    var staffSecurity by remember { mutableStateOf(AuthManager.getStaffSecuritySettings(context)) }
    var showChangeMasterPinDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("👑 Admin Control Panel", fontWeight = FontWeight.Bold)
                        if (isUnlocked) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color(0xFF1B5E20)
                            ) {
                                Text(
                                    "MASTER UNLOCKED",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isUnlocked) {
                        IconButton(onClick = {
                            isUnlocked = false
                            enteredPin = ""
                            Toast.makeText(context, "Admin Panel Locked", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.Lock, contentDescription = "Lock Panel", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (!isUnlocked) {
                // PIN Authentication Lock Screen
                AdminPinLockScreen(
                    enteredPin = enteredPin,
                    isPinVisible = isPinVisible,
                    pinError = pinError,
                    onPinChange = {
                        enteredPin = it
                        pinError = null
                    },
                    onToggleVisibility = { isPinVisible = !isPinVisible },
                    onUnlock = {
                        if (AuthManager.validateAdminPin(context, enteredPin)) {
                            isUnlocked = true
                            pinError = null
                            Toast.makeText(context, "Welcome Admin! Master Access Granted.", Toast.LENGTH_SHORT).show()
                        } else {
                            pinError = "Incorrect Admin Password/PIN. Default is 9999"
                        }
                    },
                    onBiometricUnlock = {
                        val result = AuthManager.loginWithBiometric(context)
                        if (result.isSuccess) {
                            isUnlocked = true
                            Toast.makeText(context, "Biometric Verified", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            } else {
                // Main Admin Panel Content
                Column(modifier = Modifier.fillMaxSize()) {
                    // Modern Tab Bar
                    ScrollableTabRow(
                        selectedTabIndex = selectedTab,
                        edgePadding = 12.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("📊 Margins & Profit", fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) },
                            icon = { Icon(Icons.Default.TrendingUp, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("👥 Staff & Salary", fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) },
                            icon = { Icon(Icons.Default.Badge, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("🚚 Delivery Config", fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal) },
                            icon = { Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            text = { Text("🔐 Master Security", fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Normal) },
                            icon = { Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(18.dp)) }
                        )
                    }

                    when (selectedTab) {
                        0 -> ProfitAnalyticsHub(
                            viewModel = viewModel,
                            profitTimeMode = profitTimeMode,
                            onTimeModeChange = { profitTimeMode = it },
                            selectedMonthYear = selectedMonthYear,
                            onMonthYearChange = { selectedMonthYear = it },
                            billSearchQuery = billSearchQuery,
                            onBillSearchChange = { billSearchQuery = it },
                            expandedBillId = expandedBillId,
                            onToggleBillExpand = { id -> expandedBillId = if (expandedBillId == id) null else id }
                        )
                        1 -> StaffPayrollHub(
                            staffMembers = staffMembers,
                            salaryPayments = salaryPayments,
                            onAddStaff = {
                                staffToEdit = null
                                showAddEditStaffDialog = true
                            },
                            onEditStaff = { staff ->
                                staffToEdit = staff
                                showAddEditStaffDialog = true
                            },
                            onDeleteStaff = { staffId ->
                                viewModel.deleteStaffMember(staffId)
                                Toast.makeText(context, "Staff profile removed", Toast.LENGTH_SHORT).show()
                            },
                            onUpdateAttendance = { staffId, days ->
                                viewModel.updateStaffAttendance(staffId, days)
                            },
                            onOpenPaySalary = { staff ->
                                showPaySalaryDialog = staff
                            },
                            onViewSalarySlip = { payment ->
                                showSalarySlipDialog = payment
                            }
                        )
                        2 -> DeliveryConfigHub(
                            config = deliveryConfig,
                            staffMembers = staffMembers,
                            invoices = invoices,
                            onSaveConfig = { updated ->
                                deliveryConfig = updated
                                AuthManager.saveDeliveryConfig(context, updated)
                                Toast.makeText(context, "Delivery charge rules saved successfully", Toast.LENGTH_SHORT).show()
                            }
                        )
                        3 -> MasterSecurityHub(
                            staffSecurity = staffSecurity,
                            onSaveSecurity = { updated ->
                                staffSecurity = updated
                                AuthManager.saveStaffSecuritySettings(context, updated)
                                Toast.makeText(context, "Security permissions updated", Toast.LENGTH_SHORT).show()
                            },
                            onChangePinClick = { showChangeMasterPinDialog = true }
                        )
                    }
                }
            }
        }
    }

    // Add / Edit Staff Dialog
    if (showAddEditStaffDialog) {
        AddEditStaffDialog(
            staff = staffToEdit,
            onDismiss = { showAddEditStaffDialog = false },
            onSave = { staffData ->
                viewModel.addStaffMember(staffData) {
                    Toast.makeText(context, if (staffToEdit == null) "Staff Member Created" else "Staff Updated", Toast.LENGTH_SHORT).show()
                }
                showAddEditStaffDialog = false
            }
        )
    }

    // Pay Salary & Generate Voucher Dialog
    if (showPaySalaryDialog != null) {
        PaySalaryDialog(
            staff = showPaySalaryDialog!!,
            onDismiss = { showPaySalaryDialog = null },
            onPaymentRecorded = { payment ->
                viewModel.addSalaryPayment(payment) {
                    Toast.makeText(context, "Salary Paid: ₹${payment.netPaidAmount} to ${payment.staffName}", Toast.LENGTH_SHORT).show()
                }
                showPaySalaryDialog = null
                showSalarySlipDialog = payment
            }
        )
    }

    // View & Share Salary Slip Dialog
    if (showSalarySlipDialog != null) {
        SalarySlipDialog(
            payment = showSalarySlipDialog!!,
            onDismiss = { showSalarySlipDialog = null }
        )
    }

    // Change Master PIN Dialog
    if (showChangeMasterPinDialog) {
        ChangeMasterPinDialog(
            onDismiss = { showChangeMasterPinDialog = false },
            onSavePin = { oldPin, newPin ->
                if (AuthManager.validateAdminPin(context, oldPin)) {
                    if (AuthManager.setAdminPin(context, newPin)) {
                        Toast.makeText(context, "Master Admin PIN updated to $newPin", Toast.LENGTH_SHORT).show()
                        showChangeMasterPinDialog = false
                    } else {
                        Toast.makeText(context, "PIN must be at least 4 digits", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Current Admin PIN is incorrect", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

// -------------------------------------------------------------
// 1. PIN LOCK GATEKEEPER
// -------------------------------------------------------------

@Composable
fun AdminPinLockScreen(
    enteredPin: String,
    isPinVisible: Boolean,
    pinError: String?,
    onPinChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onUnlock: () -> Unit,
    onBiometricUnlock: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(80.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(20.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Master Admin Authorization",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Enter Store Admin Password or PIN to view Profit Margins, Staff Salaries, and System Controls",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = enteredPin,
            onValueChange = onPinChange,
            label = { Text("Admin PIN (Default: 9999)") },
            placeholder = { Text("Enter 4-digit PIN") },
            singleLine = true,
            visualTransformation = if (isPinVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            trailingIcon = {
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        imageVector = if (isPinVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Toggle PIN Visibility"
                    )
                }
            },
            isError = pinError != null,
            modifier = Modifier.width(280.dp)
        )

        if (pinError != null) {
            Text(
                text = pinError,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onUnlock,
            modifier = Modifier
                .width(280.dp)
                .height(48.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Unlock Admin Panel", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onBiometricUnlock,
            modifier = Modifier
                .width(280.dp)
                .height(48.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Default.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Biometric / Fast Unlock", fontWeight = FontWeight.SemiBold)
        }
    }
}

// -------------------------------------------------------------
// 2. PROFIT & MARGIN ANALYTICS HUB (PER-DAY, PER-BILL, PER-MONTH)
// -------------------------------------------------------------

@Composable
fun ProfitAnalyticsHub(
    viewModel: MainViewModel,
    profitTimeMode: String,
    onTimeModeChange: (String) -> Unit,
    selectedMonthYear: String,
    onMonthYearChange: (String) -> Unit,
    billSearchQuery: String,
    onBillSearchChange: (String) -> Unit,
    expandedBillId: Int?,
    onToggleBillExpand: (Int) -> Unit
) {
    val context = LocalContext.current
    val dailyProfit = viewModel.calculateDailyProfit()
    val monthlyProfit = viewModel.calculateMonthlyProfit(selectedMonthYear)
    val allInvoices by viewModel.invoices.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Mode Selector: Per-Day, Per-Bill, Per-Month
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FilterChip(
                        selected = profitTimeMode == "PER_DAY",
                        onClick = { onTimeModeChange("PER_DAY") },
                        label = { Text("📅 Per-Day (আজকের লাভ)", fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Default.Today, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = profitTimeMode == "PER_BILL",
                        onClick = { onTimeModeChange("PER_BILL") },
                        label = { Text("🧾 Per-Bill (প্রতি বিল)", fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                    FilterChip(
                        selected = profitTimeMode == "PER_MONTH",
                        onClick = { onTimeModeChange("PER_MONTH") },
                        label = { Text("📈 Per-Month (মাসিক)", fontWeight = FontWeight.Bold) },
                        leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }

        // ==========================================
        // VIEW A: PER-DAY (TODAY'S PROFIT & MARGIN)
        // ==========================================
        if (profitTimeMode == "PER_DAY") {
            item {
                Text(
                    text = "Daily Wholesale Financial Performance (${dailyProfit.dateFormatted})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                // Top Highlight Net Profit Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF064E3B)),
                    border = BorderStroke(1.5.dp, Color(0xFF10B981))
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("NET OPERATING PROFIT (আজকের নিট লাভ)", color = Color(0xFFA7F3D0), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "₹${String.format(Locale.US, "%.2f", dailyProfit.netOperatingProfit)}",
                                    fontSize = 28.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFF10B981)
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", dailyProfit.netProfitMarginPercent)}% Margin",
                                    color = Color.White,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = Color(0xFF10B981).copy(alpha = 0.4f), thickness = 1.dp)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Gross Profit:", color = Color(0xFFA7F3D0), fontSize = 11.sp)
                                Text("₹${String.format(Locale.US, "%.2f", dailyProfit.grossProfit)} (${String.format(Locale.US, "%.1f", dailyProfit.grossMarginPercent)}%)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Column {
                                Text("Delivery Charges:", color = Color(0xFFA7F3D0), fontSize = 11.sp)
                                Text("+₹${String.format(Locale.US, "%.2f", dailyProfit.totalDeliveryCharges)}", color = Color(0xFF6EE7B7), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Column {
                                Text("Daily Staff Cost:", color = Color(0xFFA7F3D0), fontSize = 11.sp)
                                Text("-₹${String.format(Locale.US, "%.2f", dailyProfit.amortizedDailyStaffSalary)}", color = Color(0xFFFCA5A5), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiStatCard(
                        title = "Total Sales Turnover",
                        value = "₹${String.format(Locale.US, "%.2f", dailyProfit.totalRevenue)}",
                        subtitle = "${dailyProfit.totalBillsCount} Invoices",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    KpiStatCard(
                        title = "Landed Cost (COGS)",
                        value = "₹${String.format(Locale.US, "%.2f", dailyProfit.totalCostOfGoods)}",
                        subtitle = "Purchase Cost",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Text(
                    text = "Today's Invoices & Itemized Margins (${dailyProfit.bills.size} Bills)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            if (dailyProfit.bills.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Text(
                            "No sales bills generated today yet. Create a new bill to track live profit!",
                            modifier = Modifier.padding(20.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(dailyProfit.bills) { bill ->
                    BillProfitCard(
                        bill = bill,
                        isExpanded = expandedBillId == bill.invoiceId,
                        onToggleExpand = { onToggleBillExpand(bill.invoiceId) }
                    )
                }
            }
        }

        // ==========================================
        // VIEW B: PER-BILL (ALL INVOICES PROFIT TABLE)
        // ==========================================
        if (profitTimeMode == "PER_BILL") {
            item {
                OutlinedTextField(
                    value = billSearchQuery,
                    onValueChange = onBillSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search by Invoice No, Retailer, or Staff...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }

            val allBillSummaries = allInvoices.map { viewModel.calculateBillProfit(it) }
            val filteredBills = allBillSummaries.filter {
                it.invoiceNo.contains(billSearchQuery, ignoreCase = true) ||
                it.retailerName.contains(billSearchQuery, ignoreCase = true) ||
                it.billedBy.contains(billSearchQuery, ignoreCase = true)
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filtered ${filteredBills.size} Invoices",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Total Profit: ₹${String.format(Locale.US, "%.2f", filteredBills.sumOf { it.netProfit })}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1B5E20)
                    )
                }
            }

            items(filteredBills) { bill ->
                BillProfitCard(
                    bill = bill,
                    isExpanded = expandedBillId == bill.invoiceId,
                    onToggleExpand = { onToggleBillExpand(bill.invoiceId) }
                )
            }
        }

        // ==========================================
        // VIEW C: PER-MONTH (MONTHLY P&L STATEMENT)
        // ==========================================
        if (profitTimeMode == "PER_MONTH") {
            item {
                // Month Selector
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Select Month:", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("08/2026", "07/2026", "06/2026").forEach { mKey ->
                                FilterChip(
                                    selected = selectedMonthYear == mKey,
                                    onClick = { onMonthYearChange(mKey) },
                                    label = { Text(mKey, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                // Executive Monthly P&L Statement Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "📑 P&L Financial Statement (${monthlyProfit.monthFormatted})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (monthlyProfit.netBottomLineProfit >= 0) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", monthlyProfit.netProfitMarginPercent)}% NET",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }

                        HorizontalDivider(thickness = 1.dp)

                        FinancialStatementRow(title = "1. Gross Sales Revenue (মোট বিক্রি)", amount = monthlyProfit.totalRevenue, isPositive = true)
                        FinancialStatementRow(title = "2. GST Tax Collected (GST কর)", amount = monthlyProfit.totalGstCollected, isPositive = false, isNeutral = true)
                        FinancialStatementRow(title = "3. Cost of Goods Sold / COGS (ক্রয় খরচ)", amount = -monthlyProfit.totalCostOfGoods, isPositive = false)
                        
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        FinancialStatementRow(
                            title = "= GROSS PROFIT MARGIN (গ্রস মার্জিন)",
                            amount = monthlyProfit.grossProfit,
                            isPositive = true,
                            isBold = true,
                            badge = "${String.format(Locale.US, "%.1f", monthlyProfit.grossMarginPercent)}%"
                        )

                        FinancialStatementRow(title = "4. Delivery Charges Collected (ডেলিভারি ফি)", amount = monthlyProfit.totalDeliveryCharges, isPositive = true)
                        FinancialStatementRow(title = "5. Staff Salaries & Payroll (স্টাফ বেতন)", amount = -monthlyProfit.totalStaffSalaries, isPositive = false)

                        HorizontalDivider(thickness = 1.5.dp, color = MaterialTheme.colorScheme.primary)

                        // Final Bottom Line Net Profit
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("NET BOTTOM LINE PROFIT", fontWeight = FontWeight.Black, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                                Text("নিট লাভ (সকল খরচ বাদে)", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "₹${String.format(Locale.US, "%.2f", monthlyProfit.netBottomLineProfit)}",
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Black,
                                color = if (monthlyProfit.netBottomLineProfit >= 0) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                            )
                        }
                    }
                }
            }

            item {
                // Share & Export Monthly Report
                Button(
                    onClick = {
                        val shareText = """
                            📊 M/S HEALTH CARE - MONTHLY FINANCIAL STATEMENT
                            Period: ${monthlyProfit.monthFormatted}
                            -------------------------------------------
                            Total Turnover: ₹${String.format(Locale.US, "%.2f", monthlyProfit.totalRevenue)}
                            Cost of Goods: ₹${String.format(Locale.US, "%.2f", monthlyProfit.totalCostOfGoods)}
                            Gross Profit: ₹${String.format(Locale.US, "%.2f", monthlyProfit.grossProfit)} (${String.format(Locale.US, "%.1f", monthlyProfit.grossMarginPercent)}%)
                            Delivery Charges: +₹${String.format(Locale.US, "%.2f", monthlyProfit.totalDeliveryCharges)}
                            Staff Payroll: -₹${String.format(Locale.US, "%.2f", monthlyProfit.totalStaffSalaries)}
                            -------------------------------------------
                            NET PROFIT: ₹${String.format(Locale.US, "%.2f", monthlyProfit.netBottomLineProfit)} (${String.format(Locale.US, "%.1f", monthlyProfit.netProfitMarginPercent)}%)
                        """.trimIndent()

                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, shareText)
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Monthly P&L"))
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share / Export Monthly P&L Statement", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun FinancialStatementRow(
    title: String,
    amount: Double,
    isPositive: Boolean,
    isNeutral: Boolean = false,
    isBold: Boolean = false,
    badge: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = title,
                fontSize = if (isBold) 13.sp else 12.sp,
                fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFF1B5E20)
                ) {
                    Text(badge, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                }
            }
        }
        Text(
            text = "${if (amount > 0 && isPositive && !isNeutral) "+" else ""}₹${String.format(Locale.US, "%.2f", Math.abs(amount))}",
            fontSize = if (isBold) 14.sp else 12.sp,
            fontWeight = if (isBold) FontWeight.Black else FontWeight.SemiBold,
            color = if (isNeutral) MaterialTheme.colorScheme.onSurfaceVariant else if (amount >= 0) Color(0xFF1B5E20) else Color(0xFFB71C1C)
        )
    }
}

@Composable
fun KpiStatCard(
    title: String,
    value: String,
    subtitle: String,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.Black)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun BillProfitCard(
    bill: BillProfitSummary,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggleExpand() },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            bill.invoiceNo,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (bill.deliveryCharge > 0.0) {
                        Surface(
                            color = Color(0xFFE0F2FE),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                "🚚 +₹${bill.deliveryCharge}",
                                color = Color(0xFF0369A1),
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(bill.dateFormatted, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Text(bill.retailerName, fontWeight = FontWeight.Bold, fontSize = 14.sp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Bill: ₹${String.format(Locale.US, "%.2f", bill.totalAmount)} | Cost: ₹${String.format(Locale.US, "%.2f", bill.totalCostOfGoods)}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Billed by: ${bill.billedBy}", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (bill.netProfit >= 0) Color(0xFFE8F5E9) else Color(0xFFFFEBEE),
                    border = BorderStroke(1.dp, if (bill.netProfit >= 0) Color(0xFF2E7D32) else Color(0xFFC62828))
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            "Profit: ₹${String.format(Locale.US, "%.2f", bill.netProfit)}",
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = if (bill.netProfit >= 0) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                        )
                        Text(
                            "${String.format(Locale.US, "%.1f", bill.marginPercent)}% Margin",
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (bill.netProfit >= 0) Color(0xFF2E7D32) else Color(0xFFC62828)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("📦 Itemized Profit Contribution:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    bill.itemProfits.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.medicineName, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("Qty: ${item.qty} | Rate: ₹${item.sellingRate} | Cost: ₹${item.purchaseRate}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "₹${String.format(Locale.US, "%.2f", item.itemProfit)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (item.itemProfit >= 0) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                                )
                                Text("${String.format(Locale.US, "%.1f", item.marginPercent)}%", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 3. STAFF & PAYROLL MANAGEMENT HUB
// -------------------------------------------------------------

@Composable
fun StaffPayrollHub(
    staffMembers: List<StaffMember>,
    salaryPayments: List<SalaryPayment>,
    onAddStaff: () -> Unit,
    onEditStaff: (StaffMember) -> Unit,
    onDeleteStaff: (Int) -> Unit,
    onUpdateAttendance: (Int, Int) -> Unit,
    onOpenPaySalary: (StaffMember) -> Unit,
    onViewSalarySlip: (SalaryPayment) -> Unit
) {
    val totalMonthlyPayroll = staffMembers.filter { it.active }.sumOf {
        if (it.salaryType == "DAILY") it.dailyWage * it.workingDaysThisMonth else it.monthlySalary
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            // Staff Summary Header Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("👥 Store Staff & Payroll", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${staffMembers.size} Staff Members • Monthly Payroll: ₹${String.format(Locale.US, "%.0f", totalMonthlyPayroll)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = onAddStaff,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Staff", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text(
                "Active Staff Members & Attendance",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (staffMembers.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("No staff members configured. Tap 'Add Staff' above.", modifier = Modifier.padding(20.dp))
                }
            }
        } else {
            items(staffMembers) { staff ->
                StaffCard(
                    staff = staff,
                    onEdit = { onEditStaff(staff) },
                    onDelete = { onDeleteStaff(staff.id) },
                    onUpdateAttendance = { days -> onUpdateAttendance(staff.id, days) },
                    onPaySalary = { onOpenPaySalary(staff) }
                )
            }
        }

        item {
            Text(
                "Salary Disbursal History (${salaryPayments.size} Records)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 10.dp)
            )
        }

        items(salaryPayments) { payment ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onViewSalarySlip(payment) },
                shape = RoundedCornerShape(10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(payment.staffName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(
                            "Month: ${payment.monthYear} • Mode: ${payment.paymentMode} • ${SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(payment.paymentDate))}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "₹${String.format(Locale.US, "%.2f", payment.netPaidAmount)}",
                            fontWeight = FontWeight.Black,
                            fontSize = 14.sp,
                            color = Color(0xFF1B5E20)
                        )
                        IconButton(onClick = { onViewSalarySlip(payment) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Receipt, contentDescription = "View Slip", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StaffCard(
    staff: StaffMember,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onUpdateAttendance: (Int) -> Unit,
    onPaySalary: () -> Unit
) {
    var showPin by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = when (staff.role) {
                            "ADMIN" -> Color(0xFFF59E0B)
                            "PHARMACIST" -> Color(0xFF3B82F6)
                            "BILLING_CASHIER" -> Color(0xFF10B981)
                            "DELIVERY_EXECUTIVE" -> Color(0xFF8B5CF6)
                            else -> MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = staff.name.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }
                    }

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(staff.name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(staff.staffCode, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                            }
                        }
                        Text(
                            "Role: ${staff.role.replace("_", " ")} • Ph: ${staff.phone.ifBlank { "N/A" }}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Salary & Attendance Controls Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (staff.salaryType == "DAILY") "Daily Rate: ₹${staff.dailyWage}/day" else "Monthly: ₹${staff.monthlySalary}/mo",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "PIN: ${if (showPin) staff.pin else "••••"}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        IconButton(onClick = { showPin = !showPin }, modifier = Modifier.size(20.dp)) {
                            Icon(
                                if (showPin) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }

                // Attendance stepper
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Days:", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilledTonalIconButton(
                        onClick = { if (staff.workingDaysThisMonth > 0) onUpdateAttendance(staff.workingDaysThisMonth - 1) },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Text("-", fontWeight = FontWeight.Black)
                    }
                    Text("${staff.workingDaysThisMonth}", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    FilledTonalIconButton(
                        onClick = { onUpdateAttendance(staff.workingDaysThisMonth + 1) },
                        modifier = Modifier.size(26.dp)
                    ) {
                        Text("+", fontWeight = FontWeight.Black)
                    }
                }

                Button(
                    onClick = onPaySalary,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Pay Salary", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 4. DELIVERY CHARGES CONFIGURATION HUB
// -------------------------------------------------------------

@Composable
fun DeliveryConfigHub(
    config: AuthManager.DeliveryConfig,
    staffMembers: List<StaffMember>,
    invoices: List<com.example.data.db.Invoice>,
    onSaveConfig: (AuthManager.DeliveryConfig) -> Unit
) {
    var isEnabled by remember { mutableStateOf(config.isEnabled) }
    var defaultChargeText by remember { mutableStateOf(config.defaultCharge.toString()) }
    var freeThresholdText by remember { mutableStateOf(config.freeDeliveryThreshold.toString()) }

    val deliveryStaff = staffMembers.filter { it.role == "DELIVERY_EXECUTIVE" || it.role == "STAFF" }
    val totalDeliveryIncome = invoices.sumOf { it.deliveryCharge }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0369A1)),
                border = BorderStroke(1.dp, Color(0xFF38BDF8))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🚚 Automated Delivery Fee Configuration", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                    Text(
                        "Total Delivery Revenue Collected: ₹${String.format(Locale.US, "%.2f", totalDeliveryIncome)}",
                        color = Color(0xFFE0F2FE),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Enable Delivery Charge Engine", fontWeight = FontWeight.Bold)
                            Text("Auto-apply fee on GST sale bills", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = isEnabled, onCheckedChange = { isEnabled = it })
                    }

                    OutlinedTextField(
                        value = defaultChargeText,
                        onValueChange = { defaultChargeText = it },
                        label = { Text("Default Delivery Fee per Bill (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = freeThresholdText,
                        onValueChange = { freeThresholdText = it },
                        label = { Text("Free Delivery Threshold (₹ - Zero fee above this)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Button(
                        onClick = {
                            val fee = defaultChargeText.toDoubleOrNull() ?: 40.0
                            val threshold = freeThresholdText.toDoubleOrNull() ?: 3000.0
                            onSaveConfig(
                                AuthManager.DeliveryConfig(
                                    defaultCharge = fee,
                                    freeDeliveryThreshold = threshold,
                                    isEnabled = isEnabled
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save Delivery Rules", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text(
                "Active Delivery Boys / Fleet (${deliveryStaff.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        items(deliveryStaff) { staff ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(staff.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Phone: ${staff.phone} • Code: ${staff.staffCode}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFE0F2FE)) {
                        Text("ACTIVE RUNNER", color = Color(0xFF0369A1), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// 5. MASTER SECURITY & ACCESS CONTROL HUB
// -------------------------------------------------------------

@Composable
fun MasterSecurityHub(
    staffSecurity: AuthManager.StaffSecuritySettings,
    onSaveSecurity: (AuthManager.StaffSecuritySettings) -> Unit,
    onChangePinClick: () -> Unit
) {
    var hideCost by remember { mutableStateOf(staffSecurity.hidePurchaseCostFromStaff) }
    var requireLossPin by remember { mutableStateOf(staffSecurity.requireAdminPinForLossOverride) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("🔐 Master Admin PIN & Password", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "The Master PIN protects Profit Margins, Cost Prices, and Admin configurations from staff access.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onChangePinClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Password, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Change Admin Master PIN", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("🛡️ Staff Permission Matrix", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hide Purchase Cost from Staff", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Staff will only see MRP and Wholesale Rate", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = hideCost, onCheckedChange = {
                            hideCost = it
                            onSaveSecurity(staffSecurity.copy(hidePurchaseCostFromStaff = it))
                        })
                    }

                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Require Admin PIN for Loss Override", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Strict Zero-Loss billing lock cannot be bypassed by staff", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = requireLossPin, onCheckedChange = {
                            requireLossPin = it
                            onSaveSecurity(staffSecurity.copy(requireAdminPinForLossOverride = it))
                        })
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// DIALOGS: ADD/EDIT STAFF, PAY SALARY, SALARY SLIP, CHANGE PIN
// -------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditStaffDialog(
    staff: StaffMember?,
    onDismiss: () -> Unit,
    onSave: (StaffMember) -> Unit
) {
    var name by remember { mutableStateOf(staff?.name ?: "") }
    var staffCode by remember { mutableStateOf(staff?.staffCode ?: "STF-${(100..999).random()}") }
    var phone by remember { mutableStateOf(staff?.phone ?: "") }
    var role by remember { mutableStateOf(staff?.role ?: "STAFF") }
    var pin by remember { mutableStateOf(staff?.pin ?: "1234") }
    var salaryType by remember { mutableStateOf(staff?.salaryType ?: "MONTHLY") }
    var monthlySalaryText by remember { mutableStateOf(staff?.monthlySalary?.toString() ?: "16000.0") }
    var dailyWageText by remember { mutableStateOf(staff?.dailyWage?.toString() ?: "550.0") }
    var incentivePercentText by remember { mutableStateOf(staff?.incentivePercent?.toString() ?: "0.5") }
    var address by remember { mutableStateOf(staff?.address ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (staff == null) "➕ Add New Staff" else "✏️ Edit Staff Member", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Staff Full Name *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = staffCode,
                            onValueChange = { staffCode = it },
                            label = { Text("Code (e.g. STF-101)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { pin = it },
                            label = { Text("4-Digit PIN") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile Number") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                }
                item {
                    Text("Role Assignment:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("ADMIN", "PHARMACIST", "BILLING_CASHIER", "DELIVERY_EXECUTIVE", "STAFF").forEach { r ->
                            FilterChip(
                                selected = role == r,
                                onClick = { role = r },
                                label = { Text(r.take(5), fontSize = 10.sp) }
                            )
                        }
                    }
                }
                item {
                    Text("Salary Payment Type:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = salaryType == "MONTHLY",
                            onClick = { salaryType = "MONTHLY" },
                            label = { Text("Monthly Base Salary") }
                        )
                        FilterChip(
                            selected = salaryType == "DAILY",
                            onClick = { salaryType = "DAILY" },
                            label = { Text("Daily Wage Rate") }
                        )
                    }
                }
                item {
                    if (salaryType == "MONTHLY") {
                        OutlinedTextField(
                            value = monthlySalaryText,
                            onValueChange = { monthlySalaryText = it },
                            label = { Text("Monthly Salary (₹)") },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    } else {
                        OutlinedTextField(
                            value = dailyWageText,
                            onValueChange = { dailyWageText = it },
                            label = { Text("Daily Wage Rate (₹/day)") },
                            modifier = Modifier.fillMaxWidth(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = incentivePercentText,
                        onValueChange = { incentivePercentText = it },
                        label = { Text("Sales Commission / Incentive (%)") },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                item {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Address / Notes") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) return@Button
                    val monthly = monthlySalaryText.toDoubleOrNull() ?: 16000.0
                    val daily = dailyWageText.toDoubleOrNull() ?: 550.0
                    val incentive = incentivePercentText.toDoubleOrNull() ?: 0.5

                    onSave(
                        StaffMember(
                            id = staff?.id ?: 0,
                            staffCode = staffCode,
                            name = name.trim(),
                            phone = phone.trim(),
                            role = role,
                            pin = pin.ifBlank { "1234" },
                            monthlySalary = monthly,
                            dailyWage = daily,
                            salaryType = salaryType,
                            incentivePercent = incentive,
                            address = address,
                            workingDaysThisMonth = staff?.workingDaysThisMonth ?: 26,
                            active = true
                        )
                    )
                }
            ) {
                Text("Save Profile", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PaySalaryDialog(
    staff: StaffMember,
    onDismiss: () -> Unit,
    onPaymentRecorded: (SalaryPayment) -> Unit
) {
    val cal = Calendar.getInstance()
    val monthYearKey = String.format(Locale.US, "%02d/%d", cal.get(Calendar.MONTH) + 1, cal.get(Calendar.YEAR))

    val calculatedBase = if (staff.salaryType == "DAILY") {
        staff.dailyWage * staff.workingDaysThisMonth
    } else {
        (staff.monthlySalary / 30.0) * staff.workingDaysThisMonth
    }

    var baseAmountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", calculatedBase)) }
    var bonusText by remember { mutableStateOf("0.0") }
    var deductionsText by remember { mutableStateOf("0.0") }
    var paymentMode by remember { mutableStateOf("BANK_TRANSFER") } // CASH, UPI, BANK_TRANSFER
    var remarks by remember { mutableStateOf("Salary for $monthYearKey (${staff.workingDaysThisMonth} days)") }

    val base = baseAmountText.toDoubleOrNull() ?: calculatedBase
    val bonus = bonusText.toDoubleOrNull() ?: 0.0
    val deductions = deductionsText.toDoubleOrNull() ?: 0.0
    val netPay = (base + bonus - deductions).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("💸 Pay Staff Salary (${staff.name})", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Attendance: ${staff.workingDaysThisMonth} Days • Rate: ${if (staff.salaryType == "DAILY") "₹${staff.dailyWage}/d" else "₹${staff.monthlySalary}/mo"}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = baseAmountText,
                    onValueChange = { baseAmountText = it },
                    label = { Text("Base Salary Amount (₹)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bonusText,
                        onValueChange = { bonusText = it },
                        label = { Text("Incentive/Bonus (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = deductionsText,
                        onValueChange = { deductionsText = it },
                        label = { Text("Deductions/Advance (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text("Payment Mode:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("BANK_TRANSFER", "UPI", "CASH").forEach { mode ->
                        FilterChip(
                            selected = paymentMode == mode,
                            onClick = { paymentMode = mode },
                            label = { Text(mode.replace("_", " "), fontSize = 10.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = remarks,
                    onValueChange = { remarks = it },
                    label = { Text("Remarks / Reference") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFE8F5E9),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("NET PAYABLE AMOUNT:", fontWeight = FontWeight.Black, fontSize = 12.sp, color = Color(0xFF1B5E20))
                        Text("₹${String.format(Locale.US, "%.2f", netPay)}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = Color(0xFF1B5E20))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onPaymentRecorded(
                        SalaryPayment(
                            staffId = staff.id,
                            staffName = staff.name,
                            monthYear = monthYearKey,
                            baseAmount = base,
                            bonusIncentive = bonus,
                            deductions = deductions,
                            netPaidAmount = netPay,
                            paymentDate = System.currentTimeMillis(),
                            paymentMode = paymentMode,
                            remarks = remarks,
                            status = "PAID"
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
            ) {
                Text("Disburse & Generate Slip", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SalarySlipDialog(
    payment: SalaryPayment,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(payment.paymentDate))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🧾 Official Salary Payment Voucher", fontWeight = FontWeight.Bold) },
        text = {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("M/S HEALTH CARE WHOLESALE PHARMACY", fontWeight = FontWeight.Black, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                    Text("Kolkata, West Bengal • Staff Payroll Voucher", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()

                    Text("Staff Name: ${payment.staffName}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Month / Period: ${payment.monthYear}", fontSize = 12.sp)
                    Text("Disbursal Date: $dateStr", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Payment Mode: ${payment.paymentMode}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)

                    HorizontalDivider(thickness = 0.5.dp)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Base Salary:", fontSize = 12.sp)
                        Text("₹${String.format(Locale.US, "%.2f", payment.baseAmount)}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (payment.bonusIncentive > 0.0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Bonus & Sales Incentive:", fontSize = 12.sp)
                            Text("+₹${String.format(Locale.US, "%.2f", payment.bonusIncentive)}", fontSize = 12.sp, color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold)
                        }
                    }
                    if (payment.deductions > 0.0) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Deductions / Advance:", fontSize = 12.sp)
                            Text("-₹${String.format(Locale.US, "%.2f", payment.deductions)}", fontSize = 12.sp, color = Color(0xFFB71C1C), fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.primary)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("NET PAID AMOUNT:", fontWeight = FontWeight.Black, fontSize = 14.sp)
                        Text("₹${String.format(Locale.US, "%.2f", payment.netPaidAmount)}", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color(0xFF1B5E20))
                    }

                    if (payment.remarks.isNotBlank()) {
                        Text("Remarks: ${payment.remarks}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val shareText = """
                        🧾 SALARY VOUCHER - M/S HEALTH CARE
                        Staff: ${payment.staffName}
                        Month: ${payment.monthYear}
                        Base: ₹${String.format(Locale.US, "%.2f", payment.baseAmount)}
                        Bonus: +₹${String.format(Locale.US, "%.2f", payment.bonusIncentive)}
                        Deductions: -₹${String.format(Locale.US, "%.2f", payment.deductions)}
                        ------------------------------------
                        NET DISBURSED: ₹${String.format(Locale.US, "%.2f", payment.netPaidAmount)}
                        Mode: ${payment.paymentMode}
                        Date: $dateStr
                    """.trimIndent()

                    val intent = Intent().apply {
                        action = Intent.ACTION_SEND
                        putExtra(Intent.EXTRA_TEXT, shareText)
                        type = "text/plain"
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Salary Voucher"))
                }
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share Voucher", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ChangeMasterPinDialog(
    onDismiss: () -> Unit,
    onSavePin: (String, String) -> Unit
) {
    var oldPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🔑 Change Master Admin PIN", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = oldPin,
                    onValueChange = {
                        oldPin = it
                        errorMsg = null
                    },
                    label = { Text("Current Admin PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = newPin,
                    onValueChange = {
                        newPin = it
                        errorMsg = null
                    },
                    label = { Text("New 4-Digit PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = {
                        confirmPin = it
                        errorMsg = null
                    },
                    label = { Text("Confirm New PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newPin.length < 4) {
                        errorMsg = "New PIN must be at least 4 digits"
                        return@Button
                    }
                    if (newPin != confirmPin) {
                        errorMsg = "New PIN and Confirm PIN do not match"
                        return@Button
                    }
                    onSavePin(oldPin, newPin)
                }
            ) {
                Text("Update PIN", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
