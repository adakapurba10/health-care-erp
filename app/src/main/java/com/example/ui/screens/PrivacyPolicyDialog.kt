package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandPrimaryVariant
import com.example.ui.theme.StatusSuccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Header
                Surface(
                    color = BrandPrimary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Privacy Policy",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = "M/S HEALTH CARE ERP",
                                    fontSize = 11.sp,
                                    color = Color(0xFFCCFBF1)
                                )
                            }
                        }

                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Policy Body Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    PolicySection(
                        title = "1. Introduction",
                        content = "Welcome to M/S HEALTH CARE Medical Wholesale ERP ('we', 'our', or 'us'). We are committed to protecting the privacy and security of our users. This software is designed exclusively for pharmaceutical stockists, distributors, and registered chemists to manage wholesale inventory, GST billing, and supplier transactions."
                    )

                    PolicySection(
                        title = "2. Data Collection & Firebase Cloud Services",
                        content = "Our application utilizes Google Firebase (Project: healthcare-7ac7c) for secure cloud database storage and authentication:\n• Authentication: User email, Google credentials, and session tokens are used strictly for identity verification.\n• Business Data: Chemist details (Drug License, GSTIN, Store Name), medicine inventory, batch details, expiry dates, purchase records, and GST tax invoice records are stored securely in Firestore."
                    )

                    PolicySection(
                        title = "3. Permissions & Device Access",
                        content = "• Camera: Used solely for scanning medicine package barcodes, QR codes, and capturing physical purchase order slips/invoices.\n• Audio / Microphone: Used strictly when the operator activates voice-assisted fast item searching or voice invoice dictation.\n• Notifications: Used for sending alerts regarding expired medicines, low warehouse inventory, and scheduled cloud backups."
                    )

                    PolicySection(
                        title = "4. Data Security & Storage",
                        content = "We implement enterprise-grade encryption and access controls. Your pharmacy and customer transaction records are private and never sold, leased, or distributed to third-party marketing companies."
                    )

                    PolicySection(
                        title = "5. User Rights & Data Deletion",
                        content = "Authorized administrators have the full right to export complete backup data in JSON format, perform manual cloud synchronizations, or request complete account deletion by contacting support."
                    )

                    PolicySection(
                        title = "6. Developer & Support Contact",
                        content = "For privacy queries, bug reports, or legal inquiries, contact:\n• Entity: M/S HEALTH CARE (Wholesale Medicine Distributor)\n• Address: 28 No. Mujibar Rahaman Road, Achipur, Budge Budge, Kolkata - 700138, West Bengal, India\n• Official Support Email: adakapurba10@gmail.com"
                    )

                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Compliant with Google Play Developer Policies & India IT Act 2000.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Footer Buttons
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                    data = Uri.parse("mailto:adakapurba10@gmail.com?subject=Privacy%20Inquiry%20-%20MS%20HEALTH%20CARE")
                                }
                                try {
                                    context.startActivity(emailIntent)
                                } catch (e: Exception) {
                                    // ignore
                                }
                            }
                        ) {
                            Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Contact Email", fontSize = 12.sp)
                        }

                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary)
                        ) {
                            Text("I Understand & Accept", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PolicySection(
    title: String,
    content: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = content,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
