package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

/**
 * Enterprise ERP Quick Action Bar
 * Supports fast 1-click access to all critical medical wholesale operations
 */
@Composable
fun EnterpriseErpQuickActionBar(
    onNewSale: () -> Unit,
    onNewPurchase: () -> Unit,
    onOrderBook: () -> Unit,
    onSaleReturn: () -> Unit,
    onPurchaseReturn: () -> Unit,
    onBatchScanner: () -> Unit,
    onPartyAccounts: () -> Unit,
    onSupplierCrm: () -> Unit,
    onGstReports: () -> Unit,
    onCloudSync: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = StatusWarning,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "QUICK ACTION COMMAND CENTER",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 0.5.sp
                    )
                }

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = BrandPrimary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "ERP WORKFLOW",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = BrandPrimary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Fast Horizontal Scrolling Quick Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ErpActionChip(
                    title = "+ New Sale (বিল)",
                    icon = Icons.Default.ReceiptLong,
                    bg = BrandPrimary,
                    fg = Color.White,
                    onClick = onNewSale
                )

                ErpActionChip(
                    title = "📋 Order Book (অর্ডার)",
                    icon = Icons.Default.Assignment,
                    bg = Color(0xFF0D9488),
                    fg = Color.White,
                    onClick = onOrderBook
                )

                ErpActionChip(
                    title = "+ Smart Purchase (ক্রয়)",
                    icon = Icons.Default.AutoAwesome,
                    bg = Color(0xFF4F46E5),
                    fg = Color.White,
                    onClick = onNewPurchase
                )

                ErpActionChip(
                    title = "📷 Batch QR (স্ক্যান)",
                    icon = Icons.Default.QrCodeScanner,
                    bg = Color(0xFF0284C7),
                    fg = Color.White,
                    onClick = onBatchScanner
                )

                ErpActionChip(
                    title = "💳 Party Accounts (খাতা)",
                    icon = Icons.Default.AccountBalanceWallet,
                    bg = Color(0xFF0D3B66),
                    fg = Color.White,
                    onClick = onPartyAccounts
                )

                ErpActionChip(
                    title = "🏢 Supplier CRM (পার্টি)",
                    icon = Icons.Default.Business,
                    bg = Color(0xFF673AB7),
                    fg = Color.White,
                    onClick = onSupplierCrm
                )

                ErpActionChip(
                    title = "🇮🇳 GST Returns (ট্যাক্স)",
                    icon = Icons.Default.AccountBalance,
                    bg = Color(0xFF15803D),
                    fg = Color.White,
                    onClick = onGstReports
                )

                ErpActionChip(
                    title = "🔄 Sale Return (Cr Note)",
                    icon = Icons.Default.SwapHorizontalCircle,
                    bg = Color(0xFF1E3A8A),
                    fg = Color.White,
                    onClick = onSaleReturn
                )

                ErpActionChip(
                    title = "↩️ Purchase Return",
                    icon = Icons.Default.AssignmentReturn,
                    bg = Color(0xFFB91C1C),
                    fg = Color.White,
                    onClick = onPurchaseReturn
                )

                ErpActionChip(
                    title = "☁️ Cloud Sync",
                    icon = Icons.Default.CloudSync,
                    bg = Color(0xFF334155),
                    fg = Color.White,
                    onClick = onCloudSync
                )
            }
        }
    }
}

@Composable
private fun ErpActionChip(
    title: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = fg
        ),
        shape = RoundedCornerShape(8.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = fg
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}
