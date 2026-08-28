package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.db.Medicine
import com.example.data.db.Retailer
import com.example.data.partyorder.AiParsedPartyItem
import com.example.data.partyorder.AiParsedPartyOrder
import com.example.data.partyorder.PartyOrder
import com.example.data.partyorder.PartyOrderItem
import com.example.ui.MainViewModel
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAdvanceOrderBookingDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onOrderCreated: (PartyOrder, Boolean) -> Unit // (order, executeDirectly)
) {
    val context = LocalContext.current
    val retailers by viewModel.retailers.collectAsState()
    val medicines by viewModel.medicines.collectAsState()
    val isProcessing by viewModel.isProcessingPartyOrder.collectAsState()

    var activeInputTab by remember { mutableStateOf(0) } // 0: AI Voice, 1: AI Image OCR, 2: AI WhatsApp/Text, 3: Manual Builder
    var naturalTextInput by remember { mutableStateOf("") }
    var voiceTranscript by remember { mutableStateOf("") }

    // Draft Order State
    var selectedRetailer by remember { mutableStateOf<Retailer?>(retailers.firstOrNull()) }
    var customPartyName by remember { mutableStateOf("") }
    var partyPhone by remember { mutableStateOf("") }
    var partyAddress by remember { mutableStateOf("") }
    var partyGstin by remember { mutableStateOf("") }
    var partyBcdaNo by remember { mutableStateOf("") }
    var routeArea by remember { mutableStateOf("Budge Budge") }
    var deliveryTimeSlot by remember { mutableStateOf("Morning (10:00 AM - 1:00 PM)") }
    var priority by remember { mutableStateOf("REGULAR") }
    var bookingSource by remember { mutableStateOf("AI_VOICE") }
    var advanceAmountText by remember { mutableStateOf("0") }
    var advancePaymentMode by remember { mutableStateOf("NONE") }
    var advancePaymentRef by remember { mutableStateOf("") }
    var specialNotes by remember { mutableStateOf("") }
    var salesRepName by remember { mutableStateOf("Field Sales Rep") }

    var draftItems by remember { mutableStateOf(listOf<PartyOrderItem>()) }
    var aiConfidenceScore by remember { mutableStateOf(1.0) }
    var aiSummaryMessage by remember { mutableStateOf("") }

    // Speech recognition launcher
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: ""
            if (spokenText.isNotBlank()) {
                voiceTranscript = spokenText
                bookingSource = "AI_VOICE"
                viewModel.parsePartyOrderFromVoiceOrText(
                    inputQuery = spokenText,
                    onSuccess = { parsed ->
                        applyAiParsedOrder(
                            parsed = parsed,
                            allRetailers = retailers,
                            allMedicines = medicines,
                            onRetailerSelected = { selectedRetailer = it },
                            onCustomParty = { name, phone, addr ->
                                customPartyName = name
                                partyPhone = phone
                                partyAddress = addr
                            },
                            onSlotPriority = { slot, prio, notes, rep ->
                                deliveryTimeSlot = slot
                                priority = prio
                                specialNotes = notes
                                salesRepName = rep
                            },
                            onAdvance = { amt, mode, ref ->
                                advanceAmountText = amt.toInt().toString()
                                advancePaymentMode = mode
                                advancePaymentRef = ref
                            },
                            onItems = { draftItems = it },
                            onSummary = { score, summary ->
                                aiConfidenceScore = score
                                aiSummaryMessage = summary
                            }
                        )
                    },
                    onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                )
            }
        }
    }

    // Image Picker / Camera Launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val bitmap = if (Build.VERSION.SDK_INT < 28) {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(context.contentResolver, it)
                } else {
                    val source = ImageDecoder.createSource(context.contentResolver, it)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        decoder.isMutableRequired = true
                    }
                }
                val outputStream = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
                val base64 = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
                bookingSource = "AI_OCR_PRESCRIPTION"
                viewModel.parsePartyOrderFromImage(
                    base64Image = base64,
                    mimeType = "image/jpeg",
                    onSuccess = { parsed ->
                        applyAiParsedOrder(
                            parsed = parsed,
                            allRetailers = retailers,
                            allMedicines = medicines,
                            onRetailerSelected = { selectedRetailer = it },
                            onCustomParty = { name, phone, addr ->
                                customPartyName = name
                                partyPhone = phone
                                partyAddress = addr
                            },
                            onSlotPriority = { slot, prio, notes, rep ->
                                deliveryTimeSlot = slot
                                priority = prio
                                specialNotes = notes
                                salesRepName = rep
                            },
                            onAdvance = { amt, mode, ref ->
                                advanceAmountText = amt.toInt().toString()
                                advancePaymentMode = mode
                                advancePaymentRef = ref
                            },
                            onItems = { draftItems = it },
                            onSummary = { score, summary ->
                                aiConfidenceScore = score
                                aiSummaryMessage = summary
                            }
                        )
                    },
                    onError = { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                )
            } catch (e: Exception) {
                Toast.makeText(context, "Failed to load image: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Calculations
    val taxableSubtotal = draftItems.sumOf { it.taxableAmount }
    val totalGst = draftItems.sumOf { it.cgstAmount + it.sgstAmount }
    val totalDiscount = draftItems.sumOf { (it.rate * it.orderedQty) * (it.discountPercent / 100.0) }
    val rawGrandTotal = draftItems.sumOf { it.totalAmount }
    val grandTotal = kotlin.math.round(rawGrandTotal * 100.0) / 100.0
    val roundOff = kotlin.math.round((grandTotal - rawGrandTotal) * 100.0) / 100.0
    val advancePaid = advanceAmountText.toDoubleOrNull() ?: 0.0
    val balanceDue = (grandTotal - advancePaid).coerceAtLeast(0.0)

    // Manual Add Item Dialog State
    var showAddItemSheet by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f)
                .padding(8.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFF0F766E).copy(alpha = 0.12f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF0F766E),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                "AI Advance Party Order Hub",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "অর্ডার বুকিং, স্টক রূপান্তর ও 1-ট্যাপ বিলিং",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Input Modes Tabs
                TabRow(
                    selectedTabIndex = activeInputTab,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.clip(RoundedCornerShape(10.dp))
                ) {
                    Tab(
                        selected = activeInputTab == 0,
                        onClick = { activeInputTab = 0 },
                        text = { Text("🎙️ AI Voice", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = activeInputTab == 1,
                        onClick = { activeInputTab = 1 },
                        text = { Text("📷 AI Slip OCR", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = activeInputTab == 2,
                        onClick = { activeInputTab = 2 },
                        text = { Text("💬 WhatsApp Text", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    )
                    Tab(
                        selected = activeInputTab == 3,
                        onClick = { activeInputTab = 3 },
                        text = { Text("✏️ Manual Item", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Input Mode Content Panels
                when (activeInputTab) {
                    0 -> {
                        // AI Voice Dictation Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "🎙️ Smart Voice Dictation (বাংলা / English)",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = Color(0xFF166534)
                                        )
                                        Text(
                                            "Speak party name, medicine list, quantities, delivery time, and advance.",
                                            fontSize = 11.sp,
                                            color = Color(0xFF15803D)
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-IN")
                                                putExtra(RecognizerIntent.EXTRA_PROMPT, "অর্ডার বা ওষুধের নাম বলুন (বাংলা/English)...")
                                            }
                                            try {
                                                speechLauncher.launch(intent)
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Voice input not supported on this device", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A)),
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Speak Now", fontSize = 12.sp)
                                    }
                                }

                                if (voiceTranscript.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        "Heard: \"$voiceTranscript\"",
                                        fontSize = 11.sp,
                                        color = Color(0xFF1E293B),
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                // Quick Presets for Demo / Rapid Testing
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    AssistChip(
                                        onClick = {
                                            val samplePrompt = "Roy Medical Budge Budge er jonno 30 box Augmentin 625, 40 strip Pan-D kal sokal 11 tay delivery chai, advance 2500 taka UPI te peyechi"
                                            voiceTranscript = samplePrompt
                                            bookingSource = "AI_VOICE"
                                            viewModel.parsePartyOrderFromVoiceOrText(
                                                inputQuery = samplePrompt,
                                                onSuccess = { parsed ->
                                                    applyAiParsedOrder(
                                                        parsed = parsed,
                                                        allRetailers = retailers,
                                                        allMedicines = medicines,
                                                        onRetailerSelected = { selectedRetailer = it },
                                                        onCustomParty = { name, phone, addr ->
                                                            customPartyName = name
                                                            partyPhone = phone
                                                            partyAddress = addr
                                                        },
                                                        onSlotPriority = { slot, prio, notes, rep ->
                                                            deliveryTimeSlot = slot
                                                            priority = prio
                                                            specialNotes = notes
                                                            salesRepName = rep
                                                        },
                                                        onAdvance = { amt, mode, ref ->
                                                            advanceAmountText = amt.toInt().toString()
                                                            advancePaymentMode = mode
                                                            advancePaymentRef = ref
                                                        },
                                                        onItems = { draftItems = it },
                                                        onSummary = { score, summary ->
                                                            aiConfidenceScore = score
                                                            aiSummaryMessage = summary
                                                        }
                                                    )
                                                },
                                                onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                            )
                                        },
                                        label = { Text("⚡ Test: Roy Medical Order", fontSize = 10.sp) }
                                    )

                                    AssistChip(
                                        onClick = {
                                            val samplePrompt = "Alexter Pharmacy Achipur order 50 strip Telma 40, 20 bottle Benadryl urgent delivery today evening, advance 1000 cash"
                                            voiceTranscript = samplePrompt
                                            bookingSource = "AI_VOICE"
                                            viewModel.parsePartyOrderFromVoiceOrText(
                                                inputQuery = samplePrompt,
                                                onSuccess = { parsed ->
                                                    applyAiParsedOrder(
                                                        parsed = parsed,
                                                        allRetailers = retailers,
                                                        allMedicines = medicines,
                                                        onRetailerSelected = { selectedRetailer = it },
                                                        onCustomParty = { name, phone, addr ->
                                                            customPartyName = name
                                                            partyPhone = phone
                                                            partyAddress = addr
                                                        },
                                                        onSlotPriority = { slot, prio, notes, rep ->
                                                            deliveryTimeSlot = slot
                                                            priority = prio
                                                            specialNotes = notes
                                                            salesRepName = rep
                                                        },
                                                        onAdvance = { amt, mode, ref ->
                                                            advanceAmountText = amt.toInt().toString()
                                                            advancePaymentMode = mode
                                                            advancePaymentRef = ref
                                                        },
                                                        onItems = { draftItems = it },
                                                        onSummary = { score, summary ->
                                                            aiConfidenceScore = score
                                                            aiSummaryMessage = summary
                                                        }
                                                    )
                                                },
                                                onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                            )
                                        },
                                        label = { Text("⚡ Test: Alexter Urgent", fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        // AI Image OCR Requisition Pad Card
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "📷 AI Prescription & Requisition Slip Reader",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = Color(0xFF1E40AF)
                                    )
                                    Text(
                                        "Upload handwritten chemist requisition slip, WhatsApp screenshot, or doctor note.",
                                        fontSize = 11.sp,
                                        color = Color(0xFF2563EB)
                                    )
                                }
                                Button(
                                    onClick = { imagePickerLauncher.launch("image/*") },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Pick Slip Photo", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    2 -> {
                        // WhatsApp Text / Field Rep Paste
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFFAF5FF)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                OutlinedTextField(
                                    value = naturalTextInput,
                                    onValueChange = { naturalTextInput = it },
                                    label = { Text("Paste WhatsApp Order or Type Notes") },
                                    placeholder = { Text("e.g. Roy Medical: 30 Augmentin 625, 20 Dolo 650, deliver tomorrow morning slot") },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(80.dp),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Button(
                                    onClick = {
                                        bookingSource = "WHATSAPP"
                                        viewModel.parsePartyOrderFromVoiceOrText(
                                            inputQuery = naturalTextInput,
                                            onSuccess = { parsed ->
                                                applyAiParsedOrder(
                                                    parsed = parsed,
                                                    allRetailers = retailers,
                                                    allMedicines = medicines,
                                                    onRetailerSelected = { selectedRetailer = it },
                                                    onCustomParty = { name, phone, addr ->
                                                        customPartyName = name
                                                        partyPhone = phone
                                                        partyAddress = addr
                                                    },
                                                    onSlotPriority = { slot, prio, notes, rep ->
                                                        deliveryTimeSlot = slot
                                                        priority = prio
                                                        specialNotes = notes
                                                        salesRepName = rep
                                                    },
                                                    onAdvance = { amt, mode, ref ->
                                                        advanceAmountText = amt.toInt().toString()
                                                        advancePaymentMode = mode
                                                        advancePaymentRef = ref
                                                    },
                                                    onItems = { draftItems = it },
                                                    onSummary = { score, summary ->
                                                        aiConfidenceScore = score
                                                        aiSummaryMessage = summary
                                                    }
                                                )
                                            },
                                            onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                                        )
                                    },
                                    modifier = Modifier.align(Alignment.End),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("✨ AI Parse Text", fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    3 -> {
                        // Manual Add Button Card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF1F5F9), RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Add medicines manually from the pharmacy inventory catalog.",
                                fontSize = 11.sp,
                                color = Color(0xFF475569)
                            )
                            Button(
                                onClick = { showAddItemSheet = true },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Medicine", fontSize = 12.sp)
                            }
                        }
                    }
                }

                // AI Processing Loading Banner
                if (isProcessing) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = Color(0xFF0F766E)
                    )
                    Text(
                        "AI is matching party details, verifying inventory stock & checking composition substitutes...",
                        fontSize = 11.sp,
                        color = Color(0xFF0F766E),
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (aiSummaryMessage.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                aiSummaryMessage,
                                fontSize = 11.sp,
                                color = Color(0xFF15803D),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Scrollable Form & Items Editor
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    // Party Details Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "1. PARTY & DELIVERY DISPATCH PROFILE",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFF0F766E)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            // Retailer Dropdown Selector
                            var retailerDropdownExpanded by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = selectedRetailer?.name ?: customPartyName.ifBlank { "Select Registered Party" },
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Chemist / Retailer Name") },
                                    trailingIcon = {
                                        IconButton(onClick = { retailerDropdownExpanded = !retailerDropdownExpanded }) {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                DropdownMenu(
                                    expanded = retailerDropdownExpanded,
                                    onDismissRequest = { retailerDropdownExpanded = false }
                                ) {
                                    retailers.forEach { r ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(r.name, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                                    Text("${r.address} | Due: ₹${r.outstanding}", fontSize = 10.sp, color = Color.Gray)
                                                }
                                            },
                                            onClick = {
                                                selectedRetailer = r
                                                partyPhone = r.phone
                                                partyAddress = r.address
                                                partyGstin = r.gstin
                                                partyBcdaNo = r.bcdaNo
                                                retailerDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Delivery Slot & Priority Selection Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Time Slot
                                var slotExpanded by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = deliveryTimeSlot,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Delivery Slot") },
                                        trailingIcon = {
                                            IconButton(onClick = { slotExpanded = !slotExpanded }) {
                                                Icon(Icons.Default.AccessTime, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    DropdownMenu(
                                        expanded = slotExpanded,
                                        onDismissRequest = { slotExpanded = false }
                                    ) {
                                        listOf(
                                            "Morning (10:00 AM - 1:00 PM)",
                                            "Afternoon (2:00 PM - 5:00 PM)",
                                            "Evening (6:00 PM - 9:00 PM)",
                                            "Urgent STAT Delivery"
                                        ).forEach { slot ->
                                            DropdownMenuItem(
                                                text = { Text(slot, fontSize = 12.sp) },
                                                onClick = {
                                                    deliveryTimeSlot = slot
                                                    slotExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                // Priority
                                var priorityExpanded by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = priority,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Priority") },
                                        trailingIcon = {
                                            IconButton(onClick = { priorityExpanded = !priorityExpanded }) {
                                                Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    DropdownMenu(
                                        expanded = priorityExpanded,
                                        onDismissRequest = { priorityExpanded = false }
                                    ) {
                                        listOf("URGENT", "REGULAR", "BULK_DEAL", "SCHEDULED").forEach { p ->
                                            DropdownMenuItem(
                                                text = { Text(p, fontSize = 12.sp) },
                                                onClick = {
                                                    priority = p
                                                    priorityExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Route Area Selector
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Budge Budge", "Achipur", "Maheshtala", "Pujali", "Batanagar").forEach { area ->
                                    FilterChip(
                                        selected = routeArea == area,
                                        onClick = { routeArea = area },
                                        label = { Text(area, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Ordered Items List
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "2. ORDERED MEDICINE ITEMS (${draftItems.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color(0xFF0F766E)
                        )
                        TextButton(onClick = { showAddItemSheet = true }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Line Item", fontSize = 11.sp)
                        }
                    }

                    if (draftItems.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No medicines added yet.\nUse AI Voice, Slip Photo, WhatsApp text, or click 'Add Line Item'.",
                                textAlign = TextAlign.Center,
                                color = Color(0xFF94A3B8),
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        draftItems.forEachIndexed { idx, item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (item.isStockShortage) Color(0xFFFEF2F2) else Color(0xFFFFFFFF)
                                ),
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    if (item.isStockShortage) Color(0xFFFCA5A5) else Color(0xFFE2E8F0)
                                )
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    "${idx + 1}. ${item.name}",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = Color(0xFF0F172A)
                                                )
                                                if (item.isSubstituteApplied) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        color = Color(0xFFDCFCE7),
                                                        shape = RoundedCornerShape(4.dp)
                                                    ) {
                                                        Text("AI Substitute", fontSize = 9.sp, color = Color(0xFF166534), modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                                    }
                                                }
                                            }
                                            if (item.genericName.isNotBlank()) {
                                                Text(item.genericName, fontSize = 10.sp, color = Color(0xFF64748B))
                                            }
                                        }

                                        IconButton(
                                            onClick = {
                                                draftItems = draftItems.filterIndexed { i, _ -> i != idx }
                                            },
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    // Stock and Quantities Row
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Quantity + Free
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text("Qty: ", fontSize = 11.sp, color = Color(0xFF64748B))
                                            Text("${item.orderedQty}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF0F172A))
                                            if (item.freeQty > 0) {
                                                Text(" + ${item.freeQty} Free", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF16A34A))
                                            }
                                            Text(" (${item.unit})", fontSize = 10.sp, color = Color(0xFF94A3B8))
                                        }

                                        // Rate & MRP
                                        Text(
                                            "Rate: ₹${String.format(Locale.US, "%.2f", item.rate)} | Total: ₹${String.format(Locale.US, "%.2f", item.totalAmount)}",
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 11.sp,
                                            color = Color(0xFF0F766E)
                                        )
                                    }

                                    // Stock availability & AI Substitute Suggestion
                                    if (item.isStockShortage) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFFFFE4E6), RoundedCornerShape(6.dp))
                                                .padding(6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    "⚠️ Stock Shortage! Available: ${item.availableStockQty} in inventory",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF991B1B)
                                                )
                                                if (item.aiSuggestedSubstitute.isNotBlank()) {
                                                    Text(
                                                        "💡 AI Suggestion: ${item.aiSuggestedSubstitute} (In-Stock: ${item.aiSubstituteAvailableQty}, ₹${item.aiSubstituteRate})",
                                                        fontSize = 10.sp,
                                                        color = Color(0xFFB91C1C)
                                                    )
                                                }
                                            }

                                            if (item.aiSuggestedSubstitute.isNotBlank()) {
                                                Button(
                                                    onClick = {
                                                        // 1-Tap Swap with AI substitute
                                                        draftItems = draftItems.mapIndexed { i, oldItem ->
                                                            if (i == idx) {
                                                                val subRate = if (oldItem.aiSubstituteRate > 0) oldItem.aiSubstituteRate else oldItem.rate
                                                                val subTotal = (subRate * oldItem.orderedQty) * (1.0 - oldItem.discountPercent / 100.0) * (1.0 + oldItem.gstPercent / 100.0)
                                                                oldItem.copy(
                                                                    name = oldItem.aiSuggestedSubstitute,
                                                                    rate = subRate,
                                                                    totalAmount = subTotal,
                                                                    isStockShortage = false,
                                                                    isSubstituteApplied = true,
                                                                    availableStockQty = oldItem.aiSubstituteAvailableQty
                                                                )
                                                            } else oldItem
                                                        }
                                                    },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                                    shape = RoundedCornerShape(6.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text("⚡ 1-Tap Swap", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Advance Payment & Billing Totals Card
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "3. ADVANCE PAYMENT & SETTLEMENT TERMS",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = Color(0xFF0F766E)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = advanceAmountText,
                                    onValueChange = { advanceAmountText = it },
                                    label = { Text("Advance Received (₹)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(8.dp)
                                )

                                var modeExpanded by remember { mutableStateOf(false) }
                                Box(modifier = Modifier.weight(1f)) {
                                    OutlinedTextField(
                                        value = advancePaymentMode,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Payment Mode") },
                                        trailingIcon = {
                                            IconButton(onClick = { modeExpanded = !modeExpanded }) {
                                                Icon(Icons.Default.Payment, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    DropdownMenu(
                                        expanded = modeExpanded,
                                        onDismissRequest = { modeExpanded = false }
                                    ) {
                                        listOf("NONE", "CASH", "UPI", "CHEQUE", "BANK_TRANSFER").forEach { m ->
                                            DropdownMenuItem(
                                                text = { Text(m, fontSize = 12.sp) },
                                                onClick = {
                                                    advancePaymentMode = m
                                                    modeExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            if (advancePaymentMode != "NONE" && advancePaymentMode != "CASH") {
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = advancePaymentRef,
                                    onValueChange = { advancePaymentRef = it },
                                    label = { Text("UPI UTR / Cheque No / Reference") },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = specialNotes,
                                onValueChange = { specialNotes = it },
                                label = { Text("Delivery Instructions / Packing Notes") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(8.dp)
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                            Divider()
                            Spacer(modifier = Modifier.height(8.dp))

                            // Totals Breakdown
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Subtotal (Taxable):", fontSize = 11.sp, color = Color(0xFF64748B))
                                Text("₹${String.format(Locale.US, "%.2f", taxableSubtotal)}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total GST (12% Avg):", fontSize = 11.sp, color = Color(0xFF64748B))
                                Text("₹${String.format(Locale.US, "%.2f", totalGst)}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Grand Total:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                Text("₹${String.format(Locale.US, "%.2f", grandTotal)}", fontSize = 14.sp, fontWeight = FontWeight.Black, color = Color(0xFF0F766E))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Advance Paid:", fontSize = 11.sp, color = Color(0xFF2563EB), fontWeight = FontWeight.Medium)
                                Text("₹${String.format(Locale.US, "%.2f", advancePaid)}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB))
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Balance Collection Due:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                                Text("₹${String.format(Locale.US, "%.2f", balanceDue)}", fontSize = 13.sp, fontWeight = FontWeight.Black, color = Color(0xFFDC2626))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Save to Order Book (অপেক্ষমান অর্ডার হিসেবে জমা)
                    OutlinedButton(
                        onClick = {
                            if (draftItems.isEmpty()) {
                                Toast.makeText(context, "Please add at least one medicine item", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            val orderNo = "APO-${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())}-${(100..999).random()}"
                            val itemsJson = Json.encodeToString(ListSerializer(PartyOrderItem.serializer()), draftItems)
                            val partyOrder = PartyOrder(
                                orderNo = orderNo,
                                retailerId = selectedRetailer?.id ?: 0,
                                retailerName = selectedRetailer?.name ?: customPartyName.ifBlank { "Direct Chemist Counter" },
                                retailerPhone = selectedRetailer?.phone ?: partyPhone,
                                retailerGstin = selectedRetailer?.gstin ?: partyGstin,
                                retailerAddress = selectedRetailer?.address ?: partyAddress,
                                retailerBcdaNo = selectedRetailer?.bcdaNo ?: partyBcdaNo,
                                orderDate = System.currentTimeMillis(),
                                deliveryTargetDate = System.currentTimeMillis() + 86400000L,
                                deliveryTimeSlot = deliveryTimeSlot,
                                priority = priority,
                                bookingSource = bookingSource,
                                status = "BOOKED",
                                itemsJson = itemsJson,
                                subtotalTaxable = taxableSubtotal,
                                totalGst = totalGst,
                                discountAmount = totalDiscount,
                                roundOff = roundOff,
                                grandTotal = grandTotal,
                                advancePaidAmount = advancePaid,
                                advancePaymentMode = advancePaymentMode,
                                advancePaymentRef = advancePaymentRef,
                                balanceDue = balanceDue,
                                notes = specialNotes,
                                salesRepName = salesRepName,
                                routeArea = routeArea
                            )
                            onOrderCreated(partyOrder, false)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.BookmarkBorder, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save to Order Book", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }

                    // Save & 1-Tap Execute to GST Tax Invoice
                    Button(
                        onClick = {
                            if (draftItems.isEmpty()) {
                                Toast.makeText(context, "Please add at least one medicine item", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val orderNo = "APO-${SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())}-${(100..999).random()}"
                            val itemsJson = Json.encodeToString(ListSerializer(PartyOrderItem.serializer()), draftItems)
                            val partyOrder = PartyOrder(
                                orderNo = orderNo,
                                retailerId = selectedRetailer?.id ?: 0,
                                retailerName = selectedRetailer?.name ?: customPartyName.ifBlank { "Direct Chemist Counter" },
                                retailerPhone = selectedRetailer?.phone ?: partyPhone,
                                retailerGstin = selectedRetailer?.gstin ?: partyGstin,
                                retailerAddress = selectedRetailer?.address ?: partyAddress,
                                retailerBcdaNo = selectedRetailer?.bcdaNo ?: partyBcdaNo,
                                orderDate = System.currentTimeMillis(),
                                deliveryTargetDate = System.currentTimeMillis(),
                                deliveryTimeSlot = deliveryTimeSlot,
                                priority = priority,
                                bookingSource = bookingSource,
                                status = "BOOKED",
                                itemsJson = itemsJson,
                                subtotalTaxable = taxableSubtotal,
                                totalGst = totalGst,
                                discountAmount = totalDiscount,
                                roundOff = roundOff,
                                grandTotal = grandTotal,
                                advancePaidAmount = advancePaid,
                                advancePaymentMode = advancePaymentMode,
                                advancePaymentRef = advancePaymentRef,
                                balanceDue = balanceDue,
                                notes = specialNotes,
                                salesRepName = salesRepName,
                                routeArea = routeArea
                            )
                            onOrderCreated(partyOrder, true)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1.2f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E))
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("⚡ 1-Tap Execute Bill", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Manual Add Item Dialog Sheet
    if (showAddItemSheet) {
        ManualAddItemSheet(
            allMedicines = medicines,
            onDismiss = { showAddItemSheet = false },
            onItemAdded = { newItem ->
                draftItems = draftItems + newItem
                showAddItemSheet = false
            }
        )
    }
}

@Composable
private fun ManualAddItemSheet(
    allMedicines: List<Medicine>,
    onDismiss: () -> Unit,
    onItemAdded: (PartyOrderItem) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedMed by remember { mutableStateOf<Medicine?>(null) }
    var quantityText by remember { mutableStateOf("10") }
    var freeQtyText by remember { mutableStateOf("0") }
    var rateText by remember { mutableStateOf("") }
    var discountText by remember { mutableStateOf("0") }

    val filteredMedicines = remember(searchQuery, allMedicines) {
        if (searchQuery.isBlank()) allMedicines.take(15)
        else allMedicines.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
            it.manufacturer.contains(searchQuery, ignoreCase = true) ||
            it.composition.contains(searchQuery, ignoreCase = true)
        }.take(20)
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    "Add Medicine to Party Order",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search Medicine / Composition") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                ) {
                    itemsIndexed(filteredMedicines) { _, med ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clickable {
                                    selectedMed = med
                                    rateText = med.wholesaleRate.toString()
                                },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedMed?.id == med.id) Color(0xFFCCFBF1) else Color(0xFFF8FAFC)
                            ),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(med.name, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    Text("${med.manufacturer} | Stock: ${med.stockQty} | MRP: ₹${med.mrp}", fontSize = 10.sp, color = Color(0xFF64748B))
                                }
                                Text("₹${med.wholesaleRate}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF0F766E))
                            }
                        }
                    }
                }

                if (selectedMed != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { quantityText = it },
                            label = { Text("Ordered Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        OutlinedTextField(
                            value = freeQtyText,
                            onValueChange = { freeQtyText = it },
                            label = { Text("Free Scheme") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = rateText,
                            onValueChange = { rateText = it },
                            label = { Text("Rate (₹)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { discountText = it },
                            label = { Text("Disc %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val med = selectedMed ?: return@Button
                            val qty = quantityText.toIntOrNull() ?: 1
                            val free = freeQtyText.toIntOrNull() ?: 0
                            val rawRate = rateText.toDoubleOrNull() ?: (if (med.wholesaleRate > 0) med.wholesaleRate else med.purchaseRate * 1.15)
                            val disc = discountText.toDoubleOrNull() ?: 0.0
                            val cost = if (med.purchaseRate > 0) med.purchaseRate else (med.mrp * 0.70)
                            val netRate = rawRate * (1.0 - disc / 100.0)
                            val rate = if (netRate < cost) Math.ceil(cost * 1.05 * 100.0) / 100.0 else rawRate
                            val taxable = (rate * qty) * (1.0 - disc / 100.0)
                            val gst = taxable * (med.gstRate / 100.0)
                            val total = taxable + gst

                            onItemAdded(
                                PartyOrderItem(
                                    medicineId = med.id,
                                    name = med.name,
                                    genericName = med.composition,
                                    manufacturer = med.manufacturer,
                                    batch = med.batch,
                                    expiry = med.expiry,
                                    orderedQty = qty,
                                    freeQty = free,
                                    unit = "10'S",
                                    mrp = med.mrp,
                                    rate = rate,
                                    discountPercent = disc,
                                    gstPercent = med.gstRate,
                                    taxableAmount = taxable,
                                    cgstAmount = gst / 2.0,
                                    sgstAmount = gst / 2.0,
                                    totalAmount = total,
                                    availableStockQty = med.stockQty,
                                    isStockShortage = med.stockQty < (qty + free)
                                )
                            )
                        },
                        enabled = selectedMed != null,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F766E)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Add Item")
                    }
                }
            }
        }
    }
}

private fun applyAiParsedOrder(
    parsed: AiParsedPartyOrder,
    allRetailers: List<Retailer>,
    allMedicines: List<Medicine>,
    onRetailerSelected: (Retailer?) -> Unit,
    onCustomParty: (String, String, String) -> Unit,
    onSlotPriority: (String, String, String, String) -> Unit,
    onAdvance: (Double, String, String) -> Unit,
    onItems: (List<PartyOrderItem>) -> Unit,
    onSummary: (Double, String) -> Unit
) {
    // 1. Match Retailer
    val matched = allRetailers.firstOrNull { r ->
        r.name.contains(parsed.retailerName, ignoreCase = true) ||
        parsed.retailerName.contains(r.name, ignoreCase = true) ||
        (r.phone.isNotBlank() && parsed.retailerPhone.isNotBlank() && r.phone.contains(parsed.retailerPhone))
    }
    if (matched != null) {
        onRetailerSelected(matched)
    } else {
        onRetailerSelected(null)
        onCustomParty(parsed.retailerName, parsed.retailerPhone, parsed.retailerAddress)
    }

    // 2. Slot & Priority
    onSlotPriority(
        parsed.deliveryTimeSlot.ifBlank { "Morning (10:00 AM - 1:00 PM)" },
        parsed.priority.ifBlank { "REGULAR" },
        parsed.specialNotes,
        parsed.salesRepName.ifBlank { "Field Sales Rep" }
    )

    // 3. Advance Payment
    onAdvance(
        parsed.advancePaidAmount,
        parsed.advancePaymentMode.ifBlank { if (parsed.advancePaidAmount > 0) "UPI" else "NONE" },
        parsed.advancePaymentRef
    )

    // 4. Map Line Items & Stock Availability
    val mappedItems = parsed.items.map { aiItem ->
        val matchedMed = allMedicines.firstOrNull { m ->
            m.id == aiItem.matchedMedicineId ||
            m.name.contains(aiItem.medicineName, ignoreCase = true) ||
            aiItem.medicineName.contains(m.name, ignoreCase = true)
        }

        val rate = if (aiItem.estimatedRate > 0) aiItem.estimatedRate else matchedMed?.wholesaleRate ?: 100.0
        val mrp = if (aiItem.estimatedMrp > 0) aiItem.estimatedMrp else matchedMed?.mrp ?: (rate * 1.25)
        val gstPercent = if (aiItem.gstPercent > 0) aiItem.gstPercent else matchedMed?.gstRate ?: 12.0
        val availableStock = matchedMed?.stockQty ?: aiItem.availableStock
        val isShortage = availableStock < (aiItem.quantity + aiItem.freeQuantity)
        val taxable = (rate * aiItem.quantity) * (1.0 - aiItem.discountPercent / 100.0)
        val totalGst = taxable * (gstPercent / 100.0)
        val total = taxable + totalGst

        PartyOrderItem(
            medicineId = matchedMed?.id ?: 0,
            name = matchedMed?.name ?: aiItem.medicineName,
            genericName = matchedMed?.composition ?: aiItem.genericName,
            manufacturer = matchedMed?.manufacturer ?: aiItem.manufacturer,
            batch = matchedMed?.batch ?: "",
            expiry = matchedMed?.expiry ?: "",
            orderedQty = aiItem.quantity.coerceAtLeast(1),
            freeQty = aiItem.freeQuantity,
            unit = aiItem.unit.ifBlank { "10'S" },
            mrp = mrp,
            rate = rate,
            discountPercent = aiItem.discountPercent,
            gstPercent = gstPercent,
            taxableAmount = taxable,
            cgstAmount = totalGst / 2.0,
            sgstAmount = totalGst / 2.0,
            totalAmount = total,
            availableStockQty = availableStock,
            isStockShortage = isShortage,
            aiSuggestedSubstitute = aiItem.substituteSuggestion,
            aiSubstituteAvailableQty = aiItem.substituteAvailableQty,
            aiSubstituteRate = aiItem.substituteRate
        )
    }

    onItems(mappedItems)
    onSummary(parsed.aiConfidenceScore, parsed.aiSummary.ifBlank { "AI successfully structured ${mappedItems.size} party order items." })
}
