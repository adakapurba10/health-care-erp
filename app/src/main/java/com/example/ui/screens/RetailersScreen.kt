package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.Retailer
import com.example.ui.MainViewModel
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetailersScreen(viewModel: MainViewModel) {
    var selectedPartyTab by remember { mutableIntStateOf(0) } // 0: Advance Order Book, 1: Party Accounts & Khata, 2: Supplier CRM, 3: Retailers

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedPartyTab,
            containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp),
            edgePadding = 12.dp
        ) {
            Tab(
                selected = selectedPartyTab == 0,
                onClick = { selectedPartyTab = 0 },
                icon = { Icon(Icons.Default.ReceiptLong, contentDescription = null) },
                text = { Text("📋 Advance Order Book (অগ্রিম অর্ডার)", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = selectedPartyTab == 1,
                onClick = { selectedPartyTab = 1 },
                icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = null) },
                text = { Text("💳 Credit & Cash Khata (খাতা)", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = selectedPartyTab == 2,
                onClick = { selectedPartyTab = 2 },
                icon = { Icon(Icons.Default.Business, contentDescription = null) },
                text = { Text("🏢 Supplier CRM", fontWeight = FontWeight.Bold) }
            )
            Tab(
                selected = selectedPartyTab == 3,
                onClick = { selectedPartyTab = 3 },
                icon = { Icon(Icons.Default.Storefront, contentDescription = null) },
                text = { Text("🏪 Chemists & Retailers", fontWeight = FontWeight.Bold) }
            )
        }

        AnimatedContent(
            targetState = selectedPartyTab,
            label = "PartyTabSwitch"
        ) { tabIndex ->
            when (tabIndex) {
                0 -> {
                    AdvancePartyOrderScreen(
                        viewModel = viewModel
                    )
                }
                1 -> {
                    PartyAccountStructureScreen(
                        viewModel = viewModel,
                        onNavigateBack = null
                    )
                }
                2 -> {
                    SupplierCrmScreen(
                        viewModel = viewModel,
                        onNavigateBack = null
                    )
                }
                3 -> {
                    RetailerManagementSubView(viewModel = viewModel)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetailerManagementSubView(viewModel: MainViewModel) {
    val context = LocalContext.current
    val retailers by viewModel.retailers.collectAsStateWithLifecycle()
    val totalOutstanding by viewModel.totalOutstanding.collectAsStateWithLifecycle()
    val currencyFormat = NumberFormat.getCurrencyInstance(Locale("en", "IN"))

    var showAiOnboardingDialog by remember { mutableStateOf(false) }
    var selectedRetailerForPayment by remember { mutableStateOf<Retailer?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryFilter by remember { mutableStateOf("All") } // "All", "Govt Verified", "With Dues"

    val filteredRetailers = remember(retailers, searchQuery, selectedCategoryFilter) {
        retailers.filter { ret ->
            val matchesQuery = searchQuery.isBlank() ||
                    ret.name.contains(searchQuery, ignoreCase = true) ||
                    ret.phone.contains(searchQuery, ignoreCase = true) ||
                    ret.gstin.contains(searchQuery, ignoreCase = true) ||
                    ret.drugLicenseNo.contains(searchQuery, ignoreCase = true) ||
                    ret.address.contains(searchQuery, ignoreCase = true)

            val matchesFilter = when (selectedCategoryFilter) {
                "Govt Verified" -> ret.verificationStatus == "VERIFIED_AI" || ret.drugLicenseNo.isNotBlank()
                "With Dues" -> ret.outstanding > 0
                else -> true
            }

            matchesQuery && matchesFilter
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAiOnboardingDialog = true },
                icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                text = { Text("⚡ AI Onboard Chemist") },
                containerColor = Color(0xFF1B5E20),
                contentColor = Color.White
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 88.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                // Summary Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("M/S HEALTH CARE • RETAILER OUTSTANDING", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(
                                currencyFormat.format(totalOutstanding ?: 0.0),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Active Chemists", style = MaterialTheme.typography.labelSmall)
                            Text("${retailers.size}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Quick Actions & AI Gateway Banner
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAiOnboardingDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFE8F5E9),
                    border = BorderStroke(1.dp, Color(0xFF81C784))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF2E7D32),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "AI Government Portal Chemist Registration",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = Color(0xFF1B5E20)
                                )
                                Text(
                                    text = "Verify DL No, GSTIN & PAN across WB Drug Control & GSTN Portals",
                                    fontSize = 10.5.sp,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                        }

                        Button(
                            onClick = { showAiOnboardingDialog = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                        ) {
                            Text("+ Add Party", fontSize = 11.5.sp)
                        }
                    }
                }
            }

            // Search Bar & Filter Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search chemist, DL No, GSTIN, phone, address...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("All", "Govt Verified", "With Dues").forEach { filter ->
                            FilterChip(
                                selected = selectedCategoryFilter == filter,
                                onClick = { selectedCategoryFilter = filter },
                                label = { Text(filter, fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }

            if (filteredRetailers.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No retailers found matching search.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(filteredRetailers, key = { it.id }) { retailer ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Header Row: Shop Name & Status Badge
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = retailer.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Verified",
                                            tint = Color(0xFF2E7D32),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }

                                    if (retailer.address.isNotBlank()) {
                                        Text(
                                            text = "📍 ${retailer.address}${if (retailer.pincode.isNotBlank()) " - ${retailer.pincode}" else ""}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (retailer.outstanding > 0) MaterialTheme.colorScheme.errorContainer else Color(0xFFE8F5E9)
                                ) {
                                    Text(
                                        text = if (retailer.outstanding > 0) "Due: ${currencyFormat.format(retailer.outstanding)}" else "No Dues",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (retailer.outstanding > 0) MaterialTheme.colorScheme.error else Color(0xFF2E7D32),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            // Government Credentials Matrix
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            ) {
                                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (retailer.drugLicenseNo.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("📜 DL No:", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text(retailer.drugLicenseNo, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                                        }
                                    }

                                    if (retailer.gstin.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("🏛️ GSTIN:", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text(retailer.gstin, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                                        }
                                    } else if (retailer.panNo.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("🪪 PAN No:", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text(retailer.panNo, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                                        }
                                    }

                                    if (retailer.bcdaNo.isNotBlank()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("🏪 B.C.D.A:", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text(retailer.bcdaNo, fontSize = 10.5.sp, fontWeight = FontWeight.Normal)
                                        }
                                    }
                                }
                            }

                            // Action Buttons
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (retailer.phone.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${retailer.phone}"))
                                            context.startActivity(intent)
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Call")
                                    }
                                }

                                Button(
                                    onClick = { selectedRetailerForPayment = retailer },
                                    modifier = Modifier.weight(1.2f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Collect Payment")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAiOnboardingDialog) {
        AiRetailerOnboardingDialog(
            viewModel = viewModel,
            onDismiss = { showAiOnboardingDialog = false },
            onRegistered = { name ->
                Toast.makeText(context, "Chemist $name is ready for wholesale billing!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    selectedRetailerForPayment?.let { retailer ->
        var payAmountStr by remember { mutableStateOf(retailer.outstanding.toString()) }

        AlertDialog(
            onDismissRequest = { selectedRetailerForPayment = null },
            title = { Text("Collect Payment from ${retailer.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current Outstanding: ${currencyFormat.format(retailer.outstanding)}", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = payAmountStr,
                        onValueChange = { payAmountStr = it },
                        label = { Text("Received Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = payAmountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        viewModel.recordRetailerPayment(retailer.id, retailer.name, amt)
                        Toast.makeText(context, "Collected ₹$amt from ${retailer.name}", Toast.LENGTH_SHORT).show()
                        selectedRetailerForPayment = null
                    }
                }) {
                    Text("Record Receipt")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedRetailerForPayment = null }) { Text("Cancel") }
            }
        )
    }
}

