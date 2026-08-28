package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.Medicine
import com.example.service.ExpiryAlertItem
import com.example.service.ExpiryScanReport
import com.example.service.ExpiryUrgency
import com.example.ui.MainViewModel
import com.example.util.PdfGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PharmacyExpiryAlertHubDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onInitiateSupplierReturn: ((Medicine) -> Unit)? = null
) {
    val context = LocalContext.current
    val expiryThreshold by viewModel.expiryDaysThreshold.collectAsStateWithLifecycle()
    val scanReport by viewModel.expiryScanReport.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanningExpiry.collectAsStateWithLifecycle()
    val lastScanTime by viewModel.lastExpiryScanTime.collectAsStateWithLifecycle()
    val isAutoAlertEnabled by viewModel.isAutoExpiryAlertEnabled.collectAsStateWithLifecycle()
    val aiExpiryAdvice by viewModel.aiExpiryAdvice.collectAsStateWithLifecycle()
    val isGeneratingAiAdvice by viewModel.isGeneratingAiExpiryAdvice.collectAsStateWithLifecycle()

    var selectedFilterTab by remember { mutableStateOf(0) } // 0: All, 1: Expired, 2: <=30d, 3: 31-90d
    var searchQuery by remember { mutableStateOf("") }
    var useBengaliLanguage by remember { mutableStateOf(true) }
    var showAiAdviceDialog by remember { mutableStateOf(false) }
    var showDiscountAdviceDialog by remember { mutableStateOf<ExpiryAlertItem?>(null) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spokenText.isNullOrBlank()) {
            searchQuery = spokenText
            Toast.makeText(context, "Search: $spokenText", Toast.LENGTH_SHORT).show()
        }
    }

    // Run live scan if not yet done
    LaunchedEffect(Unit) {
        if (scanReport == null) {
            viewModel.runExpiryDatabaseScan(context = context, triggerPush = false)
        }
    }

    val report = scanReport
    val allAlerts = report?.alertItems ?: emptyList()

    val filteredList = remember(allAlerts, selectedFilterTab, searchQuery) {
        var list = when (selectedFilterTab) {
            1 -> allAlerts.filter { it.urgency == ExpiryUrgency.EXPIRED }
            2 -> allAlerts.filter { it.urgency == ExpiryUrgency.CRITICAL_30 }
            3 -> allAlerts.filter { it.urgency == ExpiryUrgency.EXPIRING_60 || it.urgency == ExpiryUrgency.EXPIRING_90 }
            else -> allAlerts
        }
        if (searchQuery.isNotBlank()) {
            val q = searchQuery.trim().lowercase()
            list = list.filter {
                it.medicine.name.lowercase().contains(q) ||
                it.medicine.batch.lowercase().contains(q) ||
                it.medicine.manufacturer.lowercase().contains(q) ||
                it.medicine.composition.lowercase().contains(q)
            }
        }
        list
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                // Top Header Bar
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
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.HourglassBottom,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (useBengaliLanguage) "মেয়াদোত্তীর্ণ ও ক্ষতি প্রতিরোধ হাব" else "AI Expiry & Loss Radar",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFF1B5E20)
                                ) {
                                    Text(
                                        text = "AI 3.5",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            val timeStr = if (lastScanTime > 0) {
                                SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()).format(Date(lastScanTime))
                            } else "Just now"
                            Text(
                                text = if (useBengaliLanguage) "স্বয়ংক্রিয় স্ক্যান: $timeStr • সম্পূর্ণ সুরক্ষিত" else "Auto Scanned: $timeStr • Live Stock Audit",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Language Toggle Chip
                        FilterChip(
                            selected = useBengaliLanguage,
                            onClick = { useBengaliLanguage = !useBengaliLanguage },
                            label = { Text(if (useBengaliLanguage) "বাংলা" else "ENG", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.height(30.dp)
                        )

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                                .size(34.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // AI Action Banner
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (useBengaliLanguage) "🤖 AI এক্সপায়ারি উপদেষ্টা ও অ্যাকশন প্ল্যান" else "🤖 AI Loss Prevention Copilot",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (useBengaliLanguage) "১-ক্লিকে কোম্পানির ক্রেডিট নোট দাবি ও কেমিস্ট অফার তৈরি করুন" else "1-Click auto return claims & chemist liquidation deals",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = {
                                viewModel.generateAiExpiryActionPlan(
                                    bengali = useBengaliLanguage,
                                    onComplete = {
                                        showAiAdviceDialog = true
                                    }
                                )
                            },
                            enabled = !isGeneratingAiAdvice,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            if (isGeneratingAiAdvice) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (useBengaliLanguage) "বিশ্লেষণ..." else "Analyzing...", fontSize = 11.sp)
                            } else {
                                Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (useBengaliLanguage) "AI বিশ্লেষণ" else "AI Brain", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // KPI Dashboard Cards in Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Expired Card
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedFilterTab = 1 },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedFilterTab == 1) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        ),
                        border = if (selectedFilterTab == 1) BorderStroke(1.5.dp, MaterialTheme.colorScheme.error) else null
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(if (useBengaliLanguage) "🚨 মেয়াদ শেষ" else "🚨 EXPIRED", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text(
                                text = "${report?.expiredCount ?: 0}",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(if (useBengaliLanguage) "সাপ্লায়ার ফেরত" else "Return Claim", fontSize = 9.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }

                    // Critical <=30 Days
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { selectedFilterTab = 2 },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedFilterTab == 2) Color(0xFFFFE0B2) else Color(0xFFFFF3E0)
                        ),
                        border = if (selectedFilterTab == 2) BorderStroke(1.5.dp, Color(0xFFE65100)) else null
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(if (useBengaliLanguage) "⚠️ ≤ ৩০ দিন" else "⚠️ ≤ 30 DAYS", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100))
                            Text(
                                text = "${report?.critical30Count ?: 0}",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFE65100)
                            )
                            Text(if (useBengaliLanguage) "দ্রুত ক্লিয়ারেন্স" else "Flash Sale", fontSize = 9.sp, color = Color(0xFF5D4037))
                        }
                    }

                    // Total Value at Risk
                    Card(
                        modifier = Modifier
                            .weight(1.2f)
                            .clickable { selectedFilterTab = 0 },
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selectedFilterTab == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        border = if (selectedFilterTab == 0) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(if (useBengaliLanguage) "💰 আর্থিক ঝুঁকি" else "💰 CAPITAL RISK", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "₹${String.format(Locale.US, "%.0f", report?.totalPurchaseValueAtRisk ?: 0.0)}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("${report?.totalAtRiskCount ?: 0} items at risk", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Fast Search & Voice input bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    placeholder = {
                        Text(
                            if (useBengaliLanguage) "ওষুধের নাম, ব্যাচ বা কোম্পানি দিয়ে খুঁজুন..." else "Search medicine, batch or company...",
                            fontSize = 12.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search", modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(30.dp)) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                                }
                            }
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Say medicine or batch name...")
                                    }
                                    try {
                                        voiceLauncher.launch(intent)
                                    } catch (e: Exception) {
                                        Toast.makeText(context, "Voice search not supported on device", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(Icons.Default.Mic, contentDescription = "Voice Search", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Filter Tabs (All, Expired, <=30d, 31-90d)
                ScrollableTabRow(
                    selectedTabIndex = selectedFilterTab,
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    divider = {}
                ) {
                    Tab(
                        selected = selectedFilterTab == 0,
                        onClick = { selectedFilterTab = 0 },
                        text = { Text(if (useBengaliLanguage) "সব (${allAlerts.size})" else "All (${allAlerts.size})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = selectedFilterTab == 1,
                        onClick = { selectedFilterTab = 1 },
                        text = { Text(if (useBengaliLanguage) "🚨 মেয়াদোত্তীর্ণ (${report?.expiredCount ?: 0})" else "🚨 Expired (${report?.expiredCount ?: 0})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error) }
                    )
                    Tab(
                        selected = selectedFilterTab == 2,
                        onClick = { selectedFilterTab = 2 },
                        text = { Text(if (useBengaliLanguage) "⚠️ ≤ ৩০ দিন (${report?.critical30Count ?: 0})" else "⚠️ ≤30d (${report?.critical30Count ?: 0})", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE65100)) }
                    )
                    Tab(
                        selected = selectedFilterTab == 3,
                        onClick = { selectedFilterTab = 3 },
                        text = { Text(if (useBengaliLanguage) "⏳ ৩১-৯০ দিন (${(report?.expiring60Count ?: 0) + (report?.expiring90Count ?: 0)})" else "⏳ 31-90d (${(report?.expiring60Count ?: 0) + (report?.expiring90Count ?: 0)})", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Product Alert List
                if (filteredList.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(50.dp)
                            )
                            Text(
                                text = if (useBengaliLanguage) "কোনো সমস্যাযুক্ত ওষুধ নেই!" else "No items in this category!",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (useBengaliLanguage) "আপনার সমস্ত ওষুধের শেলফ লাইফ $expiryThreshold দিনের চেয়ে বেশি এবং নিরাপদ।" else "All products have valid shelf life beyond $expiryThreshold days.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredList) { item ->
                            ExpiryProductCard(
                                item = item,
                                useBengali = useBengaliLanguage,
                                onInitiateReturn = {
                                    onInitiateSupplierReturn?.invoke(item.medicine)
                                    onDismiss()
                                },
                                onDiscountAdvice = {
                                    showDiscountAdviceDialog = item
                                },
                                onShareWhatsApp = {
                                    shareExpiryViaWhatsApp(context, item, useBengaliLanguage)
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Action Bar: Download PDF, Share WhatsApp Broadcast, Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Download Expiry PDF
                    Button(
                        onClick = {
                            if (report != null && report.alertItems.isNotEmpty()) {
                                PdfGenerator.downloadAndSaveExpiryAuditPdf(context, report, openImmediately = true)
                            } else {
                                Toast.makeText(context, "No expiry items to generate PDF", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20)),
                        modifier = Modifier.weight(1.3f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (useBengaliLanguage) "PDF ডাউনলোড" else "Download PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }

                    // Bulk Chemist WhatsApp Offer
                    OutlinedButton(
                        onClick = {
                            shareChemistClearanceOfferBroadcast(context, report, useBengaliLanguage)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.2f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, tint = Color(0xFF25D366), modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (useBengaliLanguage) "কেমিস্ট অফার" else "Chemist Blast", fontSize = 11.sp, color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold)
                    }

                    // Close
                    FilledTonalButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(0.8f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Text(if (useBengaliLanguage) "বন্ধ" else "Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // AI Strategic Action Plan Dialog Modal
    if (showAiAdviceDialog) {
        AiExpiryAdviceModal(
            advice = aiExpiryAdvice ?: "Analyzing...",
            isBengali = useBengaliLanguage,
            onDismiss = { showAiAdviceDialog = false },
            onShare = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "M/S HEALTH CARE - AI Expiry Action Blueprint")
                    putExtra(Intent.EXTRA_TEXT, aiExpiryAdvice ?: "")
                }
                context.startActivity(Intent.createChooser(intent, "Share AI Strategy"))
            }
        )
    }

    // Clearance Discount Advice Dialog
    showDiscountAdviceDialog?.let { alertItem ->
        DiscountAdviceModal(
            item = alertItem,
            useBengali = useBengaliLanguage,
            onDismiss = { showDiscountAdviceDialog = null }
        )
    }
}

@Composable
fun ExpiryProductCard(
    item: ExpiryAlertItem,
    useBengali: Boolean,
    onInitiateReturn: () -> Unit,
    onDiscountAdvice: () -> Unit,
    onShareWhatsApp: () -> Unit
) {
    val isExpired = item.urgency == ExpiryUrgency.EXPIRED

    val badgeBg = when (item.urgency) {
        ExpiryUrgency.EXPIRED -> MaterialTheme.colorScheme.error
        ExpiryUrgency.CRITICAL_30 -> Color(0xFFE65100)
        ExpiryUrgency.EXPIRING_60 -> Color(0xFFF57C00)
        ExpiryUrgency.EXPIRING_90 -> Color(0xFFFFA000)
        ExpiryUrgency.SAFE -> Color(0xFF388E3C)
    }

    val statusText = when (item.urgency) {
        ExpiryUrgency.EXPIRED -> if (useBengali) "মেয়াদ শেষ (${Math.abs(item.daysRemaining)} দিন আগে)" else "EXPIRED ${Math.abs(item.daysRemaining)}d AGO"
        ExpiryUrgency.CRITICAL_30 -> if (useBengali) "${item.daysRemaining} দিন বাকি আছে" else "EXPIRES IN ${item.daysRemaining}d"
        ExpiryUrgency.EXPIRING_60 -> if (useBengali) "${item.daysRemaining} দিন বাকি আছে" else "EXPIRES IN ${item.daysRemaining}d"
        ExpiryUrgency.EXPIRING_90 -> if (useBengali) "${item.daysRemaining} দিন বাকি আছে" else "EXPIRES IN ${item.daysRemaining}d"
        ExpiryUrgency.SAFE -> if (useBengali) "নিরাপদ (${item.daysRemaining} দিন)" else "SAFE (${item.daysRemaining}d)"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isExpired) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = if (isExpired) BorderStroke(1.2.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)) else null
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.medicine.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.medicine.manufacturer.ifBlank { "Mfr/Generic" }} • ${item.medicine.composition.ifBlank { "Standard Dosage" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = statusText,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Details grid: Batch, Expiry Date, Stock Units, Value Risk
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(if (useBengali) "ব্যাচ নং" else "Batch No", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(item.medicine.batch.ifBlank { "N/A" }, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text(if (useBengali) "মেয়াদ তারিখ" else "Exp Date", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(item.medicine.expiry, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isExpired) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                }
                Column {
                    Text(if (useBengali) "মজুদ স্টক" else "Stock Qty", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${item.medicine.stockQty} units", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (useBengali) "আর্থিক ঝুঁকি" else "Capital Risk", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("₹${String.format(Locale.US, "%.2f", item.purchaseValueAtRisk)}", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isExpired) {
                    Button(
                        onClick = onInitiateReturn,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (useBengali) "সাপ্লায়ার ফেরত" else "Return Claim", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = onDiscountAdvice,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.LocalOffer, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (useBengali) "ক্লিয়ারেন্স ডিসকাউন্ট" else "Liquidation Deal", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                IconButton(
                    onClick = onShareWhatsApp,
                    modifier = Modifier
                        .size(32.dp)
                        .background(Color(0xFF25D366).copy(alpha = 0.15f), CircleShape)
                ) {
                    Icon(Icons.Default.Send, contentDescription = "WhatsApp", tint = Color(0xFF1E7E34), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun AiExpiryAdviceModal(
    advice: String,
    isBengali: Boolean,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.85f),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                        Text(
                            text = if (isBengali) "AI এক্সপায়ারি ব্লুপ্রিন্ট ও অ্যাকশন প্ল্যান" else "AI Expiry Strategic Blueprint",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Divider()
                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = advice,
                                modifier = Modifier.padding(14.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 22.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onShare,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBengali) "শেয়ার করুন" else "Share Advice", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isBengali) "ঠিক আছে" else "Got It", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun DiscountAdviceModal(
    item: ExpiryAlertItem,
    useBengali: Boolean,
    onDismiss: () -> Unit
) {
    val recommendedDiscount = when {
        item.daysRemaining <= 15 -> 40
        item.daysRemaining <= 30 -> 25
        item.daysRemaining <= 60 -> 15
        else -> 10
    }

    val discountedWholesaleRate = item.medicine.wholesaleRate * (1.0 - (recommendedDiscount / 100.0))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(if (useBengali) "স্মার্ট ক্লিয়ারেন্স সেল ডিসকাউন্ট" else "Smart Liquidation Strategy")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${item.medicine.name} (Batch: ${item.medicine.batch})",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (useBengali)
                        "মেয়াদ শেষ হতে ${item.daysRemaining} দিন বাকি (${item.medicine.expiry})। দোকানে মোট ${item.medicine.stockQty} প্যাক স্টক আছে।"
                    else
                        "Expires in ${item.daysRemaining} days (${item.medicine.expiry}). Total ${item.medicine.stockQty} packs in stock.",
                    style = MaterialTheme.typography.bodySmall
                )
                Divider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = if (useBengali) "💡 প্রস্তাবিত দ্রুত বিক্রয় ডিসকাউন্ট: $recommendedDiscount% ছাড়" else "💡 Recommended Fast-Liquidation Discount: $recommendedDiscount% OFF",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFE65100)
                )
                Text("• Normal Wholesale Rate: ₹${String.format(Locale.US, "%.2f", item.medicine.wholesaleRate)}")
                Text("• Suggested Clearance Rate: ₹${String.format(Locale.US, "%.2f", discountedWholesaleRate)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (useBengali)
                        "• টাকা রিকভারি: মেয়াদ উত্তীর্ণের আগেই ₹${String.format(Locale.US, "%.2f", discountedWholesaleRate * item.medicine.stockQty)} আসল উদ্ধার হবে।"
                    else
                        "• Cost Recovery: Recovers ₹${String.format(Locale.US, "%.2f", discountedWholesaleRate * item.medicine.stockQty)} capital before expiration.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(if (useBengali) "বুঝেছি" else "Got It")
            }
        }
    )
}

private fun shareExpiryViaWhatsApp(context: Context, item: ExpiryAlertItem, useBengali: Boolean) {
    val message = if (useBengali) {
        """
            *🚨 জরুরী ওষুধ মেয়াদোত্তীর্ণ নোটিশ (M/S HEALTH CARE)*
            ওষুধের নাম: ${item.medicine.name}
            কোম্পানি: ${item.medicine.manufacturer}
            ব্যাচ নং: ${item.medicine.batch}
            মেয়াদ তারিখ: ${item.medicine.expiry}
            ঝুঁকিপূর্ণ স্টক: ${item.medicine.stockQty} পিস
            অবস্থা: ${if (item.urgency == ExpiryUrgency.EXPIRED) "ইতিমধ্যে মেয়াদ শেষ (${Math.abs(item.daysRemaining)} দিন আগে)" else "${item.daysRemaining} দিন বাকি আছে"}
            ক্রয় মূল্য: ₹${item.medicine.purchaseRate} (মোট দাবি: ₹${String.format(Locale.US, "%.2f", item.purchaseValueAtRisk)})
            
            *অনুরোধ:* অনুগ্রহ করে দ্রুত স্টক রিপ্লেসমেন্ট অথবা ক্রেডিট নোট প্রদানের ব্যবস্থা করুন।
            - Apurba Adak (M/S HEALTH CARE)
        """.trimIndent()
    } else {
        """
            *URGENT PHARMACY EXPIRY ALERT* ⚠️
            Company: M/S HEALTH CARE
            Product: ${item.medicine.name}
            Manufacturer: ${item.medicine.manufacturer}
            Batch No: ${item.medicine.batch}
            Expiry Date: ${item.medicine.expiry}
            Stock at Risk: ${item.medicine.stockQty} units
            Status: ${if (item.urgency == ExpiryUrgency.EXPIRED) "ALREADY EXPIRED" else "Expiring in ${item.daysRemaining} days"}
            Purchase Cost: ₹${item.medicine.purchaseRate} (Total Claim: ₹${String.format(Locale.US, "%.2f", item.purchaseValueAtRisk)})
            
            *Action Requested:* Kindly arrange stock replacement or generate Supplier Credit Note.
            - Apurba Adak (+91 6289643928)
        """.trimIndent()
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, message)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Share Expiry Alert"))
    } catch (e: Exception) {
        Toast.makeText(context, "Could not open sharing client", Toast.LENGTH_SHORT).show()
    }
}

private fun shareChemistClearanceOfferBroadcast(context: Context, report: ExpiryScanReport?, useBengali: Boolean) {
    if (report == null || report.alertItems.isEmpty()) {
        Toast.makeText(context, "No near-expiry items for clearance offer", Toast.LENGTH_SHORT).show()
        return
    }

    val nearItems = report.alertItems.filter { it.urgency != ExpiryUrgency.EXPIRED }.take(10)
    if (nearItems.isEmpty()) {
        Toast.makeText(context, "All items are already expired. Use Supplier Return instead.", Toast.LENGTH_SHORT).show()
        return
    }

    val broadcastText = buildString {
        if (useBengali) {
            append("⚡ *M/S HEALTH CARE - বিশেষ ক্লিয়ারেন্স সেল অফার!* ⚡\n")
            append("সকল সম্মানিত রিটেল কেমিস্ট ভাইদের জন্য সীমিত সময়ের বিশেষ স্টক অফার:\n\n")
            nearItems.forEachIndexed { i, itm ->
                val disc = if (itm.daysRemaining <= 30) 25 else 15
                val rate = itm.medicine.wholesaleRate * (1.0 - (disc / 100.0))
                append("${i + 1}. *${itm.medicine.name}* (Batch: ${itm.medicine.batch} | Exp: ${itm.medicine.expiry})\n")
                append("   • রেগুলার রেট: ~₹${String.format(Locale.US, "%.2f", itm.medicine.wholesaleRate)}~\n")
                append("   • *অফার রেট ($disc% OFF): ₹${String.format(Locale.US, "%.2f", rate)}*\n")
                append("   • অবশিষ্ট স্টক: ${itm.medicine.stockQty} পিস\n\n")
            }
            append("📞 অর্ডার করতে অবিলম্বে যোগাযোগ করুন: 6289643928\n")
            append("M/S HEALTH CARE, Budge Budge, Kolkata - 700138\n")
        } else {
            append("⚡ *M/S HEALTH CARE - FLASH CLEARANCE WHOLESALE DEALS* ⚡\n")
            append("Special discounted rates on high-running medicines for retail pharmacies:\n\n")
            nearItems.forEachIndexed { i, itm ->
                val disc = if (itm.daysRemaining <= 30) 25 else 15
                val rate = itm.medicine.wholesaleRate * (1.0 - (disc / 100.0))
                append("${i + 1}. *${itm.medicine.name}* (Exp: ${itm.medicine.expiry})\n")
                append("   • Regular: ~₹${String.format(Locale.US, "%.2f", itm.medicine.wholesaleRate)}~\n")
                append("   • *Deal Price ($disc% OFF): ₹${String.format(Locale.US, "%.2f", rate)}*\n")
                append("   • Available: ${itm.medicine.stockQty} packs\n\n")
            }
            append("📞 Order Now on WhatsApp: +91 6289643928\n")
            append("M/S HEALTH CARE, Budge Budge, Kolkata - 700138\n")
        }
    }

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "M/S Health Care Flash Clearance")
        putExtra(Intent.EXTRA_TEXT, broadcastText)
    }
    try {
        context.startActivity(Intent.createChooser(intent, "Broadcast Chemist Offers"))
    } catch (e: Exception) {
        Toast.makeText(context, "Could not open sharing app", Toast.LENGTH_SHORT).show()
    }
}
