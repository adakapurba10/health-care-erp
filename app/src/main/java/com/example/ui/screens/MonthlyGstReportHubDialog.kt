package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.gst.MonthlyGstReport
import com.example.ui.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyGstReportHubDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val selectedMonth by viewModel.gstSelectedMonth.collectAsStateWithLifecycle()
    val selectedYear by viewModel.gstSelectedYear.collectAsStateWithLifecycle()
    val gstReport by viewModel.gstReport.collectAsStateWithLifecycle()
    val isLoading by viewModel.isGeneratingGstReport.collectAsStateWithLifecycle()
    val errorMessage by viewModel.gstErrorMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0: GSTR-1, 1: GSTR-3B, 2: Purchases & ITC, 3: JSON Preview

    LaunchedEffect(selectedMonth, selectedYear) {
        viewModel.loadMonthlyGstReport(selectedMonth, selectedYear, fetchFromCloudFirst = true)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f)
                .clip(RoundedCornerShape(24.dp)),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Monthly GST Tax Returns & Audit",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF1B5E20)
                                ) {
                                    Text(
                                        text = "GSTR-1 & 3B",
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "M/S HEALTH CARE • GSTIN: 19CPZPA8994P1ZC (WB - 19)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                viewModel.loadMonthlyGstReport(selectedMonth, selectedYear, fetchFromCloudFirst = true) {
                                    Toast.makeText(context, "GST data synced from Firestore cloud & local DB!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh from Cloud", tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Month / Year Selector Bar
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tax Filing Return Period:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            // Year Selector Chips
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(2025, 2026, 2027).forEach { y ->
                                    FilterChip(
                                        selected = selectedYear == y,
                                        onClick = { viewModel.setGstPeriod(selectedMonth, y) },
                                        label = { Text("$y", fontSize = 11.sp, fontWeight = if (selectedYear == y) FontWeight.Bold else FontWeight.Normal) },
                                        modifier = Modifier.height(30.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        // Scrollable Months Row
                        val monthNames = listOf(
                            1 to "Jan", 2 to "Feb", 3 to "Mar", 4 to "Apr",
                            5 to "May", 6 to "Jun", 7 to "Jul", 8 to "Aug",
                            9 to "Sep", 10 to "Oct", 11 to "Nov", 12 to "Dec"
                        )

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(monthNames) { (m, name) ->
                                val isSelected = selectedMonth == m
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier.clickable { viewModel.setGstPeriod(m, selectedYear) }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = name,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.sp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = String.format(Locale.US, "%02d%d", m, selectedYear % 100),
                                            fontSize = 9.sp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Aggregating Firestore & Room DB tax records...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                } else if (gstReport == null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errorMessage ?: "No GST records found for the selected period",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    val report = gstReport!!

                    // Executive 4-Card Summary Banner
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GstSummaryMetricCard(
                            modifier = Modifier.weight(1f),
                            title = "Outward Sales",
                            value = "₹${formatCurrency(report.totalSalesGrandTotal)}",
                            subtext = "${report.totalSalesCount} Invoices",
                            containerColor = Color(0xFFE8F5E9),
                            textColor = Color(0xFF2E7D32)
                        )

                        GstSummaryMetricCard(
                            modifier = Modifier.weight(1f),
                            title = "Output Tax (GST)",
                            value = "₹${formatCurrency(report.totalSalesGst)}",
                            subtext = "CGST+SGST",
                            containerColor = Color(0xFFE3F2FD),
                            textColor = Color(0xFF1565C0)
                        )

                        GstSummaryMetricCard(
                            modifier = Modifier.weight(1f),
                            title = "Eligible ITC",
                            value = "₹${formatCurrency(report.itcSummary.totalNetItc)}",
                            subtext = "${report.totalPurchaseCount} Purchases",
                            containerColor = Color(0xFFFFF3E0),
                            textColor = Color(0xFFE65100)
                        )

                        GstSummaryMetricCard(
                            modifier = Modifier.weight(1f),
                            title = "Net Tax to Pay",
                            value = "₹${formatCurrency(report.taxPayment.totalNetPayableTax)}",
                            subtext = "Cash Liability",
                            containerColor = if (report.taxPayment.totalNetPayableTax > 0) Color(0xFFFFEBEE) else Color(0xFFE8F5E9),
                            textColor = if (report.taxPayment.totalNetPayableTax > 0) Color(0xFFC62828) else Color(0xFF2E7D32)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Primary Action Export Bar
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "⚡ Instant Export & GST Portal Sync",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Ready to download or import into GST Offline Tool (v3.x)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                // GST Portal JSON Export Button
                                Button(
                                    onClick = { viewModel.exportGstr1PortalJson(context) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Portal JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                // Copy JSON
                                FilledTonalButton(
                                    onClick = { viewModel.copyGstr1JsonClipboard(context) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                // PDF Export
                                OutlinedButton(
                                    onClick = { viewModel.exportGstReportPdf(context) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFC62828))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Audit PDF", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                // CSV Export
                                OutlinedButton(
                                    onClick = { viewModel.exportGstReportCsv(context) },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFF2E7D32))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("CSV", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Navigation Tabs
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clip(RoundedCornerShape(10.dp))
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("GSTR-1 Outward", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("GSTR-3B Summary", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            text = { Text("Purchases & ITC", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            text = { Text("Portal JSON Preview", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Tab Content
                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                            0 -> Gstr1TabContent(report)
                            1 -> Gstr3bTabContent(report)
                            2 -> InwardItcTabContent(report)
                            3 -> JsonPreviewTabContent(report, context, viewModel)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Dismiss Action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Close GST Hub")
                    }
                }
            }
        }
    }
}

@Composable
private fun GstSummaryMetricCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subtext: String,
    containerColor: Color,
    textColor: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = Color.DarkGray
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtext,
                fontSize = 9.sp,
                color = Color.Gray
            )
        }
    }
}

@Composable
private fun Gstr1TabContent(report: MonthlyGstReport) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section 1: HSN Summary Table 12
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "📊 Table 12: HSN Summary of Outward Supplies",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "HSN 3004 Medicaments",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    report.gstr1Payload.hsn.data.forEach { hsn ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "HSN: ${hsn.hsn_sc} (${hsn.desc})",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "${hsn.rt}% GST",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Quantity: ${hsn.qty} ${hsn.uqc}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Taxable: ₹${formatCurrency(hsn.txval)}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("CGST (2.5%): ₹${formatCurrency(hsn.camt)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                    Text("SGST (2.5%): ₹${formatCurrency(hsn.samt)}", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary)
                                    Text("Total Value: ₹${formatCurrency(hsn.valAmount)}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: B2B Registered Sales (Table 4A)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🏢 Table 4A: B2B Registered Buyer Invoices (${report.b2bCount} Invoices)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (report.gstr1Payload.b2b.isEmpty()) {
                        Text(
                            text = "No B2B invoices with registered buyer GSTIN in this tax period. All sales are categorized under Table 7 (B2CS).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        report.gstr1Payload.b2b.forEach { group ->
                            group.inv.forEach { inv ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${inv.inum} • ${inv.idt}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = "₹${formatCurrency(inv.valAmount)}",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontSize = 12.sp
                                            )
                                        }
                                        Text(
                                            text = "Buyer: ${group.receiverName} (${group.ctin})",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 3: B2CS Retail (Table 7)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "🛒 Table 7: B2CS (Unregistered Retail Chemists / Customers)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (report.gstr1Payload.b2cs.isEmpty()) {
                        Text(
                            text = "No B2CS sales in this period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        report.gstr1Payload.b2cs.forEach { b2cs ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${b2cs.rt}% GST (Intra-State West Bengal - 19)",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = "Taxable: ₹${formatCurrency(b2cs.txval)}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Tax: ₹${formatCurrency(b2cs.camt + b2cs.samt)}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "CGST: ₹${formatCurrency(b2cs.camt)} | SGST: ₹${formatCurrency(b2cs.samt)}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Gstr3bTabContent(report: MonthlyGstReport) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Table 3.1 Outward Liability
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "3.1 Details of Outward Supplies and inward supplies liable to reverse charge",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Gstr3bRowItem(
                        label = "(a) Outward taxable supplies",
                        taxable = report.outwardSupplies.taxableValue,
                        cgst = report.outwardSupplies.cgst,
                        sgst = report.outwardSupplies.sgst,
                        igst = report.outwardSupplies.igst
                    )
                }
            }
        }

        // Table 4 Eligible ITC
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "4. Eligible Input Tax Credit (ITC)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Gstr3bRowItem(
                        label = "(A)(5) All other ITC (Purchases)",
                        taxable = report.itcSummary.purchaseTaxable,
                        cgst = report.itcSummary.availableCgst,
                        sgst = report.itcSummary.availableSgst,
                        igst = report.itcSummary.availableIgst
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Gstr3bRowItem(
                        label = "(B)(2) ITC Reversed (Returns / Debit Notes)",
                        taxable = report.totalReturnTaxable,
                        cgst = report.itcSummary.reversedCgst,
                        sgst = report.itcSummary.reversedSgst,
                        igst = 0.0,
                        isNegative = true
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Gstr3bRowItem(
                        label = "(C) Net ITC Available (A - B)",
                        taxable = null,
                        cgst = report.itcSummary.netItcCgst,
                        sgst = report.itcSummary.netItcSgst,
                        igst = report.itcSummary.netItcIgst,
                        isBold = true,
                        highlightColor = Color(0xFF2E7D32)
                    )
                }
            }
        }

        // Table 6.1 Tax Payment Set-off & Cash Payable
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "6.1 Payment of Tax (ITC Set-off & Net Cash Liability)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Gstr3bRowItem(
                        label = "Tax Paid through ITC (Set-off)",
                        taxable = null,
                        cgst = report.taxPayment.itcSetoffCgst,
                        sgst = report.taxPayment.itcSetoffSgst,
                        igst = report.taxPayment.itcSetoffIgst
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Gstr3bRowItem(
                        label = "Net Tax Payable in Cash",
                        taxable = null,
                        cgst = report.taxPayment.netPayableCgst,
                        sgst = report.taxPayment.netPayableSgst,
                        igst = report.taxPayment.netPayableIgst,
                        isBold = true,
                        highlightColor = if (report.taxPayment.totalNetPayableTax > 0) Color(0xFFC62828) else Color(0xFF2E7D32)
                    )
                }
            }
        }
    }
}

@Composable
private fun Gstr3bRowItem(
    label: String,
    taxable: Double?,
    cgst: Double,
    sgst: Double,
    igst: Double,
    isBold: Boolean = false,
    isNegative: Boolean = false,
    highlightColor: Color? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = highlightColor ?: MaterialTheme.colorScheme.onSurface
                )
                if (taxable != null) {
                    Text(
                        text = "Taxable: ₹${formatCurrency(taxable)}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "CGST: ${if (isNegative) "-" else ""}₹${formatCurrency(cgst)}",
                    fontSize = 10.sp,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                    color = highlightColor ?: MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "SGST: ${if (isNegative) "-" else ""}₹${formatCurrency(sgst)}",
                    fontSize = 10.sp,
                    fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
                    color = highlightColor ?: MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Total Tax: ${if (isNegative) "-" else ""}₹${formatCurrency(cgst + sgst + igst)}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = highlightColor ?: MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun InwardItcTabContent(report: MonthlyGstReport) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text(
                text = "📥 Inward Purchase Invoices & Claimed ITC (${report.purchaseInvoices.size} Invoices)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (report.purchaseInvoices.isEmpty()) {
            item {
                Text(
                    text = "No purchase invoices recorded for this month.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(report.purchaseInvoices) { pur ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bill #${pur.purchaseBillNo} • ${SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date(pur.date))}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Supplier: ${pur.supplierName} (${pur.supplierGstin.ifBlank { "Unregistered" }})",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "₹${formatCurrency(pur.totalAmount)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "ITC: ₹${formatCurrency(pur.totalGst)}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF2E7D32)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "🔄 Purchase Returns / Credit Notes (${report.purchaseReturns.size} Returns)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (report.purchaseReturns.isEmpty()) {
            item {
                Text(
                    text = "No purchase returns recorded for this month.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(report.purchaseReturns) { ret ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFFFEBEE).copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CN #${ret.creditNoteNo} • Original Bill: ${ret.originalPurchaseBillNo}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Text(
                                text = "Supplier: ${ret.supplierName} • Reason: ${ret.reason}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "-₹${formatCurrency(ret.grandTotalCredit)}",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFFC62828)
                            )
                            Text(
                                text = "ITC Reversed: -₹${formatCurrency(ret.cgstAmount + ret.sgstAmount)}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFC62828)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JsonPreviewTabContent(
    report: MonthlyGstReport,
    context: android.content.Context,
    viewModel: MainViewModel
) {
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "GST Portal & Offline Tool JSON Payload",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Schema matches GSTN Offline Utility v3.x specification",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(
                onClick = { viewModel.copyGstr1JsonClipboard(context) },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Copy JSON", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E))
        ) {
            LazyColumn(modifier = Modifier.padding(10.dp)) {
                item {
                    Text(
                        text = formatJsonPreview(report.rawJsonString),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        color = Color(0xFF4EC9B0),
                        lineHeight = 14.sp
                    )
                }
            }
        }
    }
}

private fun formatCurrency(amount: Double): String {
    return String.format(Locale.US, "%.2f", amount)
}

private fun formatJsonPreview(json: String): String {
    return try {
        val indent = 2
        var indentLevel = 0
        val sb = StringBuilder()
        var inQuotes = false
        for (char in json) {
            when (char) {
                '"' -> {
                    inQuotes = !inQuotes
                    sb.append(char)
                }
                '{', '[' -> {
                    sb.append(char)
                    if (!inQuotes) {
                        sb.append("\n")
                        indentLevel++
                        sb.append(" ".repeat(indentLevel * indent))
                    }
                }
                '}', ']' -> {
                    if (!inQuotes) {
                        sb.append("\n")
                        indentLevel--
                        sb.append(" ".repeat(indentLevel * indent))
                    }
                    sb.append(char)
                }
                ',' -> {
                    sb.append(char)
                    if (!inQuotes) {
                        sb.append("\n")
                        sb.append(" ".repeat(indentLevel * indent))
                    }
                }
                ':' -> {
                    sb.append(char)
                    if (!inQuotes) {
                        sb.append(" ")
                    }
                }
                else -> sb.append(char)
            }
        }
        sb.toString()
    } catch (e: Exception) {
        json
    }
}
