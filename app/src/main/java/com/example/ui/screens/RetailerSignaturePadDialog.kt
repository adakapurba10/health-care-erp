package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DrawnStroke(
    val path: Path,
    val color: Color,
    val strokeWidth: Float,
    val points: List<Offset> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RetailerSignaturePadDialog(
    invoiceNo: String,
    retailerName: String,
    totalAmount: Double,
    initialReceiverName: String = "",
    onDismiss: () -> Unit,
    onSignatureConfirmed: (signatureBlob: ByteArray, receivedByName: String) -> Unit
) {
    val context = LocalContext.current
    var receiverName by remember { mutableStateOf(if (initialReceiverName.isNotBlank()) initialReceiverName else retailerName) }
    val strokes = remember { mutableStateListOf<DrawnStroke>() }
    var currentPath by remember { mutableStateOf<Path?>(null) }
    var currentPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    
    var selectedInkColor by remember { mutableStateOf(Color(0xFF0D47A1)) } // Deep Royal Blue
    var strokeWidth by remember { mutableFloatStateOf(6f) }
    val timeStamp = remember { SimpleDateFormat("dd/MM/yyyy hh:mm a", Locale.getDefault()).format(Date()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f)
                .padding(8.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Draw,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Retailer Delivery Confirmation",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Bill #$invoiceNo • ₹${String.format(Locale.US, "%.2f", totalAmount)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Receiver Name & Details Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        OutlinedTextField(
                            value = receiverName,
                            onValueChange = { receiverName = it },
                            label = { Text("Received By (Chemist / Store Manager Name)") },
                            placeholder = { Text("e.g. Subir Das (Pharmacist)") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Store: $retailerName",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Date: $timeStamp",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Toolbar for Pen & Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Color picks
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Ink:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0D47A1))
                                .border(
                                    width = if (selectedInkColor == Color(0xFF0D47A1)) 2.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .pointerInput(Unit) {
                                    detectDragGestures { _, _ -> }
                                }
                        ) {
                            IconButton(onClick = { selectedInkColor = Color(0xFF0D47A1) }) { }
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1E1E1E))
                                .border(
                                    width = if (selectedInkColor == Color(0xFF1E1E1E)) 2.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            IconButton(onClick = { selectedInkColor = Color(0xFF1E1E1E) }) { }
                        }
                    }

                    // Stroke / Undo / Clear Buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (strokes.isNotEmpty()) {
                                    strokes.removeAt(strokes.lastIndex)
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            enabled = strokes.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Undo, contentDescription = "Undo", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Undo", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                strokes.clear()
                                currentPath = null
                                currentPoints = emptyList()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            enabled = strokes.isNotEmpty() || currentPath != null
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Clear", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear", fontSize = 12.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Drawing Canvas Pad
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFFAFAFA))
                        .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(selectedInkColor, strokeWidth) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val p = Path().apply { moveTo(offset.x, offset.y) }
                                        currentPath = p
                                        currentPoints = listOf(offset)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val pos = change.position
                                        currentPath?.lineTo(pos.x, pos.y)
                                        currentPoints = currentPoints + pos
                                    },
                                    onDragEnd = {
                                        currentPath?.let { p ->
                                            strokes.add(
                                                DrawnStroke(
                                                    path = p,
                                                    color = selectedInkColor,
                                                    strokeWidth = strokeWidth,
                                                    points = currentPoints
                                                )
                                            )
                                        }
                                        currentPath = null
                                        currentPoints = emptyList()
                                    },
                                    onDragCancel = {
                                        currentPath = null
                                        currentPoints = emptyList()
                                    }
                                )
                            }
                    ) {
                        // Background guideline for signing
                        val baselineY = size.height * 0.78f
                        drawLine(
                            color = Color(0xFFD0D7DE),
                            start = Offset(24f, baselineY),
                            end = Offset(size.width - 24f, baselineY),
                            strokeWidth = 2f
                        )

                        // Render existing strokes
                        strokes.forEach { stroke ->
                            drawPath(
                                path = stroke.path,
                                color = stroke.color,
                                style = Stroke(
                                    width = stroke.strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }

                        // Render current active stroke
                        currentPath?.let { p ->
                            drawPath(
                                path = p,
                                color = selectedInkColor,
                                style = Stroke(
                                    width = strokeWidth,
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                    }

                    // Watermark / Instructions at Bottom
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "✍️ Sign above the line with finger or stylus",
                            fontSize = 11.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "Goods received in full and intact packaging.",
                            fontSize = 10.sp,
                            color = Color.LightGray
                        )
                    }

                    if (strokes.isEmpty() && currentPath == null) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "TOUCH & SIGN HERE\n(রিটেইলার / কেমিস্টের ডিজিটাল সই)",
                                color = Color.LightGray,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Bottom Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            if (strokes.isEmpty()) {
                                Toast.makeText(context, "Please provide a signature first", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            val blob = generateSignatureBitmapBytes(strokes)
                            if (blob != null) {
                                onSignatureConfirmed(blob, receiverName.ifBlank { retailerName })
                                Toast.makeText(context, "Signature saved successfully!", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Failed to capture signature image", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1.5f),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save & Confirm Delivery", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Converts drawn stroke points into a clean high-resolution anti-aliased bitmap byte array (PNG blob)
 */
fun generateSignatureBitmapBytes(strokes: List<DrawnStroke>, width: Int = 600, height: Int = 300): ByteArray? {
    if (strokes.isEmpty()) return null
    try {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = AndroidCanvas(bitmap)
        canvas.drawColor(AndroidColor.TRANSPARENT)

        // Find bounding box to center the signature cleanly
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE

        strokes.forEach { stroke ->
            stroke.points.forEach { pt ->
                if (pt.x < minX) minX = pt.x
                if (pt.y < minY) minY = pt.y
                if (pt.x > maxX) maxX = pt.x
                if (pt.y > maxY) maxY = pt.y
            }
        }

        val strokePaint = AndroidPaint().apply {
            isAntiAlias = true
            isDither = true
            style = AndroidPaint.Style.STROKE
            strokeJoin = AndroidPaint.Join.ROUND
            strokeCap = AndroidPaint.Cap.ROUND
        }

        strokes.forEach { stroke ->
            strokePaint.color = stroke.color.toArgb()
            strokePaint.strokeWidth = stroke.strokeWidth * 1.2f
            val androidPath = android.graphics.Path()
            stroke.points.forEachIndexed { index, pt ->
                if (index == 0) androidPath.moveTo(pt.x, pt.y)
                else androidPath.lineTo(pt.x, pt.y)
            }
            canvas.drawPath(androidPath, strokePaint)
        }

        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        return stream.toByteArray()
    } catch (e: Exception) {
        e.printStackTrace()
        return null
    }
}
