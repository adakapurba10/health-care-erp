package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.db.Medicine
import com.example.data.db.SaleInvoiceItem
import com.example.util.VoiceBillingEngine
import com.example.util.VoiceCommandResult
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceControlledInvoiceDialog(
    inventory: List<Medicine>,
    currentItemsCount: Int,
    onItemsAdded: (List<SaleInvoiceItem>) -> Unit,
    onItemRemoved: (String) -> Unit,
    onCustomerChanged: (String) -> Unit,
    onPaymentModeChanged: (String) -> Unit,
    onClearRequested: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val voiceEngine = remember { VoiceBillingEngine(context) }

    val isListening by voiceEngine.isListening.collectAsState()
    val rmsDb by voiceEngine.rmsDb.collectAsState()
    val recognizedLiveText by voiceEngine.recognizedText.collectAsState()
    val lastError by voiceEngine.lastError.collectAsState()

    var spokenTranscript by remember { mutableStateOf("") }
    var parsedFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var newlyParsedItems by remember { mutableStateOf<List<SaleInvoiceItem>>(emptyList()) }
    var autoApplyImmediately by remember { mutableStateOf(true) }

    // Fallback Intent Launcher if SpeechRecognizer service is unavailable
    val fallbackSpeechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: ""
            if (text.isNotBlank()) {
                spokenTranscript = text
                handleVoiceParsing(
                    text = text,
                    inventory = inventory,
                    currentItemsCount = currentItemsCount,
                    autoApply = autoApplyImmediately,
                    onItemsAdded = onItemsAdded,
                    onItemRemoved = onItemRemoved,
                    onCustomerChanged = onCustomerChanged,
                    onPaymentModeChanged = onPaymentModeChanged,
                    onClearRequested = onClearRequested,
                    onFeedback = { msg, items ->
                        parsedFeedbackMessage = msg
                        newlyParsedItems = items
                    }
                )
            }
        }
    }

    // Permission Launcher
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        if (isGranted) {
            startListeningWithEngine(
                voiceEngine = voiceEngine,
                fallbackLauncher = fallbackSpeechLauncher,
                inventory = inventory,
                currentItemsCount = currentItemsCount,
                autoApply = autoApplyImmediately,
                onTranscript = { spokenTranscript = it },
                onFeedback = { msg, items ->
                    parsedFeedbackMessage = msg
                    newlyParsedItems = items
                },
                onItemsAdded = onItemsAdded,
                onItemRemoved = onItemRemoved,
                onCustomerChanged = onCustomerChanged,
                onPaymentModeChanged = onPaymentModeChanged,
                onClearRequested = onClearRequested
            )
        } else {
            Toast.makeText(context, "Microphone permission is required for voice billing", Toast.LENGTH_SHORT).show()
        }
    }

    // Auto-start listening on launch
    LaunchedEffect(Unit) {
        val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            startListeningWithEngine(
                voiceEngine = voiceEngine,
                fallbackLauncher = fallbackSpeechLauncher,
                inventory = inventory,
                currentItemsCount = currentItemsCount,
                autoApply = autoApplyImmediately,
                onTranscript = { spokenTranscript = it },
                onFeedback = { msg, items ->
                    parsedFeedbackMessage = msg
                    newlyParsedItems = items
                },
                onItemsAdded = onItemsAdded,
                onItemRemoved = onItemRemoved,
                onCustomerChanged = onCustomerChanged,
                onPaymentModeChanged = onPaymentModeChanged,
                onClearRequested = onClearRequested
            )
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceEngine.stopListening()
        }
    }

    // Pulsing audio animation
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.25f + (rmsDb * 0.04f).coerceAtMost(0.4f) else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening) 600 else 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.90f)
                .padding(6.dp)
                .shadow(12.dp, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Voice Billing Assistant",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "Speak product name & quantity to add instantly",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            voiceEngine.stopListening()
                            onDismiss()
                        }
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Microphone Audio Visualizer Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    if (isListening) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = if (isListening) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(vertical = 20.dp, horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Pulsing Mic Circle
                        Box(
                            modifier = Modifier
                                .size(90.dp)
                                .scale(if (isListening) pulseScale else 1f)
                                .clip(CircleShape)
                                .background(
                                    if (isListening) {
                                        Brush.radialGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                            )
                                        )
                                    } else {
                                        Brush.radialGradient(
                                            colors = listOf(
                                                MaterialTheme.colorScheme.secondaryContainer,
                                                MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        )
                                    }
                                )
                                .clickable {
                                    val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (!hasPermission) {
                                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        if (isListening) {
                                            voiceEngine.stopListening()
                                        } else {
                                            startListeningWithEngine(
                                                voiceEngine = voiceEngine,
                                                fallbackLauncher = fallbackSpeechLauncher,
                                                inventory = inventory,
                                                currentItemsCount = currentItemsCount,
                                                autoApply = autoApplyImmediately,
                                                onTranscript = { spokenTranscript = it },
                                                onFeedback = { msg, items ->
                                                    parsedFeedbackMessage = msg
                                                    newlyParsedItems = items
                                                },
                                                onItemsAdded = onItemsAdded,
                                                onItemRemoved = onItemRemoved,
                                                onCustomerChanged = onCustomerChanged,
                                                onPaymentModeChanged = onPaymentModeChanged,
                                                onClearRequested = onClearRequested
                                            )
                                        }
                                    }
                                }
                                .testTag("voice_assistant_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Default.GraphicEq else Icons.Default.Mic,
                                contentDescription = "Toggle Mic",
                                tint = if (isListening) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(46.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Status text
                        Text(
                            text = if (isListening) "🎙️ Listening... Speak now" else "Tap Mic to Start Dictating",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = if (isListening) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )

                        // Real-time spoken transcript
                        val currentText = if (recognizedLiveText.isNotBlank()) recognizedLiveText else spokenTranscript
                        if (currentText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = CardDefaults.outlinedCardBorder()
                            ) {
                                Text(
                                    text = "\"$currentText\"",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }

                        if (lastError != null && !isListening) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = lastError!!,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Parse Confirmation / Feedback
                if (parsedFeedbackMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFDCFCE7),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = parsedFeedbackMessage!!,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF15803D)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Quick Suggestion Voice Prompts
                Text(
                    text = "Quick Voice Commands & Examples:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(6.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val promptSamples = listOf(
                        "20 Paracip 650, 10 Clobeta GM",
                        "5 Ascodex LS and 20 Acemiz S",
                        "10 Acemiz Plus, 10 Mupicip",
                        "15 Oflotas OZ TAB",
                        "Customer Apollo Chemist",
                        "Payment UPI",
                        "Remove Clobeta",
                        "Clear all items"
                    )

                    items(promptSamples) { prompt ->
                        SuggestionChip(
                            onClick = {
                                spokenTranscript = prompt
                                handleVoiceParsing(
                                    text = prompt,
                                    inventory = inventory,
                                    currentItemsCount = currentItemsCount,
                                    autoApply = autoApplyImmediately,
                                    onItemsAdded = onItemsAdded,
                                    onItemRemoved = onItemRemoved,
                                    onCustomerChanged = onCustomerChanged,
                                    onPaymentModeChanged = onPaymentModeChanged,
                                    onClearRequested = onClearRequested,
                                    onFeedback = { msg, items ->
                                        parsedFeedbackMessage = msg
                                        newlyParsedItems = items
                                    }
                                )
                            },
                            label = {
                                Text(prompt, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                            },
                            icon = {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Newly Added Items List
                if (newlyParsedItems.isNotEmpty()) {
                    Text(
                        text = "Parsed Products (${newlyParsedItems.size}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Start)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(newlyParsedItems) { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = CardDefaults.outlinedCardBorder()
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
                                            text = item.description,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = "${item.mfg} • Batch: ${item.batch} • Exp: ${item.expDt}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Column(horizontalAlignment = Alignment.End) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "Qty: ${item.qty} ${item.unit}",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Text(
                                            text = "₹${String.format(Locale.US, "%.2f", item.amount)}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            voiceEngine.stopListening()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Done / Close")
                    }

                    Button(
                        onClick = {
                            startListeningWithEngine(
                                voiceEngine = voiceEngine,
                                fallbackLauncher = fallbackSpeechLauncher,
                                inventory = inventory,
                                currentItemsCount = currentItemsCount,
                                autoApply = autoApplyImmediately,
                                onTranscript = { spokenTranscript = it },
                                onFeedback = { msg, items ->
                                    parsedFeedbackMessage = msg
                                    newlyParsedItems = items
                                },
                                onItemsAdded = onItemsAdded,
                                onItemRemoved = onItemRemoved,
                                onCustomerChanged = onCustomerChanged,
                                onPaymentModeChanged = onPaymentModeChanged,
                                onClearRequested = onClearRequested
                            )
                        },
                        modifier = Modifier.weight(1.5f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isListening) "Dictating..." else "Speak Next Item")
                    }
                }
            }
        }
    }
}

private fun startListeningWithEngine(
    voiceEngine: VoiceBillingEngine,
    fallbackLauncher: androidx.activity.result.ActivityResultLauncher<Intent>,
    inventory: List<Medicine>,
    currentItemsCount: Int,
    autoApply: Boolean,
    onTranscript: (String) -> Unit,
    onFeedback: (String, List<SaleInvoiceItem>) -> Unit,
    onItemsAdded: (List<SaleInvoiceItem>) -> Unit,
    onItemRemoved: (String) -> Unit,
    onCustomerChanged: (String) -> Unit,
    onPaymentModeChanged: (String) -> Unit,
    onClearRequested: () -> Unit
) {
    if (voiceEngine.isSpeechRecognitionAvailable()) {
        voiceEngine.startListening(
            onResult = { text ->
                onTranscript(text)
                handleVoiceParsing(
                    text = text,
                    inventory = inventory,
                    currentItemsCount = currentItemsCount,
                    autoApply = autoApply,
                    onItemsAdded = onItemsAdded,
                    onItemRemoved = onItemRemoved,
                    onCustomerChanged = onCustomerChanged,
                    onPaymentModeChanged = onPaymentModeChanged,
                    onClearRequested = onClearRequested,
                    onFeedback = onFeedback
                )
            },
            onError = { _ ->
                // Fallback to Google Recognizer Intent
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak medicine names & quantity (e.g. 20 Paracip, 10 Clobeta)")
                }
                try {
                    fallbackLauncher.launch(intent)
                } catch (e: Exception) {
                    onFeedback("Speech recognition not supported on device", emptyList())
                }
            }
        )
    } else {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak medicine names & quantity (e.g. 20 Paracip, 10 Clobeta)")
        }
        try {
            fallbackLauncher.launch(intent)
        } catch (e: Exception) {
            onFeedback("Speech recognition not supported", emptyList())
        }
    }
}

private fun handleVoiceParsing(
    text: String,
    inventory: List<Medicine>,
    currentItemsCount: Int,
    autoApply: Boolean,
    onItemsAdded: (List<SaleInvoiceItem>) -> Unit,
    onItemRemoved: (String) -> Unit,
    onCustomerChanged: (String) -> Unit,
    onPaymentModeChanged: (String) -> Unit,
    onClearRequested: () -> Unit,
    onFeedback: (String, List<SaleInvoiceItem>) -> Unit
) {
    val result = VoiceBillingEngine.parseVoiceInput(text, inventory, currentItemsCount)
    when (result) {
        is VoiceCommandResult.AddItems -> {
            onFeedback(result.message, result.items)
            if (autoApply) {
                onItemsAdded(result.items)
            }
        }
        is VoiceCommandResult.RemoveItem -> {
            val query = result.matchedItemName ?: result.query
            onFeedback("Removed: $query", emptyList())
            onItemRemoved(query)
        }
        is VoiceCommandResult.SetCustomer -> {
            onFeedback("Customer set to: ${result.customerName}", emptyList())
            onCustomerChanged(result.customerName)
        }
        is VoiceCommandResult.SetPaymentMode -> {
            onFeedback("Payment mode set to: ${result.mode}", emptyList())
            onPaymentModeChanged(result.mode)
        }
        is VoiceCommandResult.ClearAll -> {
            onFeedback("Cleared all draft items", emptyList())
            onClearRequested()
        }
        is VoiceCommandResult.Unrecognized -> {
            onFeedback("Could not recognize: \"${result.rawText}\"", emptyList())
        }
    }
}
