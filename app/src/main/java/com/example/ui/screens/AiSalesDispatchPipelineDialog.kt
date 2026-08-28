package com.example.ui.screens

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.db.Invoice
import com.example.ui.MainViewModel
import com.example.util.InvoicePrintModel
import com.example.util.PdfGenerator
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiSalesDispatchPipelineDialog(
    invoice: Invoice,
    model: InvoicePrintModel,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onOpenSignaturePad: () -> Unit,
    onPreviewPdf: (InvoicePrintModel) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var currentStep by remember { mutableIntStateOf(if (model.signatureBlob != null) 3 else 1) }
    var selectedLanguage by remember { mutableStateOf("Bengali") }
    var generatedMessage by remember { mutableStateOf("") }
    var isGeneratingAiMessage by remember { mutableStateOf(false) }
    var isAutoRunningAll by remember { mutableStateOf(false) }

    // Retailer Phone number
    var retailerPhone by remember { mutableStateOf(model.customerPhone.ifBlank { "7278114988" }) }
    var currentModel by remember { mutableStateOf(model) }

    // Fetch initial AI message on open
    LaunchedEffect(selectedLanguage, currentModel.signatureBlob) {
        isGeneratingAiMessage = true
        generatedMessage = viewModel.generateAiDispatchMessage(
            invoiceNo = currentModel.invoiceNo,
            retailerName = currentModel.customerName,
            totalAmount = currentModel.grandTotal,
            itemCount = currentModel.items.size,
            language = selectedLanguage,
            receivedBy = currentModel.receivedByName
        )
        isGeneratingAiMessage = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .fillMaxHeight(0.94f)
                .padding(8.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header with AI Badge
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "AI Smart Sale & Dispatch Automation",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "একের পর এক সম্পূর্ণ অটোমেশন (Sign → PDF → WhatsApp)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }

                // Body content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Invoice Quick Summary Bar
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Invoice #${currentModel.invoiceNo}",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = currentModel.customerName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "₹${String.format(Locale.US, "%.2f", currentModel.grandTotal)}",
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "${currentModel.items.size} Medicines",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }

                    // 1-Tap Auto-Run Assistant Banner
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "1-Tap Complete AI Automation",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }

                                Button(
                                    onClick = {
                                        if (currentModel.signatureBlob == null) {
                                            onOpenSignaturePad()
                                        } else {
                                            coroutineScope.launch {
                                                isAutoRunningAll = true
                                                // Generate fresh message
                                                generatedMessage = viewModel.generateAiDispatchMessage(
                                                    invoiceNo = currentModel.invoiceNo,
                                                    retailerName = currentModel.customerName,
                                                    totalAmount = currentModel.grandTotal,
                                                    itemCount = currentModel.items.size,
                                                    language = selectedLanguage,
                                                    receivedBy = currentModel.receivedByName
                                                )
                                                // Direct dispatch to WhatsApp with signed PDF
                                                PdfGenerator.shareDirectToWhatsApp(
                                                    context = context,
                                                    model = currentModel,
                                                    customMessage = generatedMessage,
                                                    phoneNumber = retailerPhone
                                                )
                                                isAutoRunningAll = false
                                                Toast.makeText(context, "AI Dispatch launched for WhatsApp!", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        if (currentModel.signatureBlob == null) Icons.Default.Draw else Icons.Default.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (currentModel.signatureBlob == null) "Sign & Auto-Send" else "⚡ Auto-Send WhatsApp",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            Text(
                                text = "বিল যাচাইকরণ → ডিজিটাল সই গ্রহণ → ভেক্টর PDF জেনারেট → হোয়াটসঅ্যাপে প্রেরণ সম্পূর্ণ স্বয়ংক্রিয়ভাবে হবে।",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider()

                    // Step-by-Step Interactive Workflow Pipeline
                    Text(
                        text = "AUTOMATION PIPELINE STEPS (ধাপে ধাপে কাজ):",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    // Step 1: GST Bill Validation & Stock Auto-Deduct
                    StepCard(
                        stepNumber = "1",
                        title = "GST Wholesale Bill Finalized",
                        subtitle = "15-Column Line Items, 2.5%+2.5% Tax Slabs & Stock Deducted",
                        isCompleted = true,
                        isActive = false
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Gross: ₹${String.format(Locale.US, "%.2f", currentModel.grossAmount)}", fontSize = 11.sp)
                            Text("CGST+SGST: ₹${String.format(Locale.US, "%.2f", currentModel.cgstAmount + currentModel.sgstAmount)}", fontSize = 11.sp)
                            Text("Net: ₹${String.format(Locale.US, "%.2f", currentModel.grandTotal)}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Step 2: Digital Signature & Delivery Confirmation
                    val hasSignature = currentModel.signatureBlob != null && currentModel.signatureBlob!!.isNotEmpty()
                    StepCard(
                        stepNumber = "2",
                        title = "Retailer Delivery Signature (ডিজিটাল সই)",
                        subtitle = if (hasSignature) "Signed by: ${currentModel.receivedByName.ifBlank { "Chemist" }} (Saved in Room DB)" else "Signature pending from retailer / delivery agent",
                        isCompleted = hasSignature,
                        isActive = !hasSignature
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (hasSignature) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    // Signature thumbnail preview
                                    val bitmap = remember(currentModel.signatureBlob) {
                                        currentModel.signatureBlob?.let {
                                            BitmapFactory.decodeByteArray(it, 0, it.size)
                                        }
                                    }
                                    if (bitmap != null) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "Signature",
                                            modifier = Modifier
                                                .height(40.dp)
                                                .width(100.dp)
                                                .background(Color.White, RoundedCornerShape(4.dp))
                                                .border(0.5.dp, Color.Gray, RoundedCornerShape(4.dp))
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = onOpenSignaturePad,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Re-Sign", fontSize = 11.sp)
                                    }
                                }
                            } else {
                                Button(
                                    onClick = onOpenSignaturePad,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open Signature Pad for Chemist (সই করুন)", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Step 3: Signed PDF Generation
                    StepCard(
                        stepNumber = "3",
                        title = "Generate Official Landscape A4 PDF",
                        subtitle = "Bakes D.L., B.C.D.A., Bank A/C & Retailer Signature into vector document",
                        isCompleted = true,
                        isActive = false
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPreviewPdf(currentModel) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Preview Bill PDF", fontSize = 11.sp)
                            }

                            Button(
                                onClick = {
                                    PdfGenerator.downloadAndSaveGstInvoicePdf(context, currentModel, openImmediately = true)
                                },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B5E20))
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Download & Open PDF", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Step 4: AI Intelligent WhatsApp Dispatch
                    StepCard(
                        stepNumber = "4",
                        title = "AI WhatsApp Message & Document Dispatch",
                        subtitle = "Gemini AI personalized greeting with payment instructions & PDF attachment",
                        isCompleted = false,
                        isActive = true
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Language Tabs
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Language:", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                listOf("Bengali", "English", "Banglish").forEach { lang ->
                                    FilterChip(
                                        selected = selectedLanguage == lang,
                                        onClick = { selectedLanguage = lang },
                                        label = { Text(if (lang == "Bengali") "বাংলা" else lang, fontSize = 11.sp) }
                                    )
                                }
                            }

                            // Chemist Phone Input
                            OutlinedTextField(
                                value = retailerPhone,
                                onValueChange = { retailerPhone = it },
                                label = { Text("Retailer WhatsApp Phone Number") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // AI Generated Message Box
                            OutlinedTextField(
                                value = generatedMessage,
                                onValueChange = { generatedMessage = it },
                                label = { Text("AI Message Preview (Editable)") },
                                minLines = 4,
                                maxLines = 8,
                                modifier = Modifier.fillMaxWidth(),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, lineHeight = 15.sp)
                            )

                            // Direct WhatsApp Send Button
                            Button(
                                onClick = {
                                    PdfGenerator.shareDirectToWhatsApp(
                                        context = context,
                                        model = currentModel,
                                        customMessage = generatedMessage,
                                        phoneNumber = retailerPhone
                                    )
                                    Toast.makeText(context, "Opening WhatsApp for delivery confirmation...", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)) // WhatsApp Green
                            ) {
                                Icon(Icons.Default.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Send Signed PDF & Bill to WhatsApp (1-Click)",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Bottom Close Action
                Surface(
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(onClick = onDismiss) {
                            Text("Done / Close")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepCard(
    stepNumber: String,
    title: String,
    subtitle: String,
    isCompleted: Boolean,
    isActive: Boolean,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCompleted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            else if (isActive) MaterialTheme.colorScheme.surfaceVariant
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActive) 1.5.dp else 0.5.dp,
                color = if (isCompleted) MaterialTheme.colorScheme.primary else if (isActive) MaterialTheme.colorScheme.secondary else Color.LightGray,
                shape = RoundedCornerShape(12.dp)
            )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            if (isCompleted) Color(0xFF2E7D32)
                            else if (isActive) MaterialTheme.colorScheme.primary
                            else Color.Gray
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    } else {
                        Text(stepNumber, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(text = subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.outline)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}
