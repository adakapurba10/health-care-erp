package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.MainViewModel

@Composable
fun SearchScreen(viewModel: MainViewModel) {
    val medicines by viewModel.medicines.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var showBarcodeScanner by remember { mutableStateOf(false) }

    val filteredMedicines = remember(searchQuery, medicines) {
        if (searchQuery.isBlank()) {
            medicines
        } else {
            val q = searchQuery.trim()
            medicines.filter {
                it.name.contains(q, ignoreCase = true) ||
                it.manufacturer.contains(q, ignoreCase = true) ||
                it.batch.contains(q, ignoreCase = true) ||
                it.barcode.contains(q, ignoreCase = true) ||
                it.composition.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
            }
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search by name, barcode, salt, batch...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    IconButton(onClick = { showBarcodeScanner = true }) {
                        Icon(
                            Icons.Default.QrCodeScanner,
                            contentDescription = "Scan Barcode",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large
            )
            
            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredMedicines) { medicine ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = medicine.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (medicine.barcode.isNotBlank()) {
                                Text(
                                    text = "Barcode: ${medicine.barcode}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (medicine.composition.isNotBlank()) {
                                Text(
                                    text = "Composition: ${medicine.composition}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(text = "Mfg: ${medicine.manufacturer} | Batch: ${medicine.batch}", style = MaterialTheme.typography.bodyMedium)
                            Text(text = "Expiry: ${medicine.expiry} | MRP: ₹${medicine.mrp}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = "Stock: ${medicine.stockQty}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(text = "W.Rate: ₹${medicine.wholesaleRate}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                if (filteredMedicines.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No medicines matched '$searchQuery'.", style = MaterialTheme.typography.bodyLarge)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { showBarcodeScanner = true }) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Scan Barcode to Add / Lookup")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBarcodeScanner) {
        UniversalBarcodeScannerDialog(
            viewModel = viewModel,
            title = "Search by Barcode / Pack",
            onProductSelected = { prod ->
                searchQuery = prod.barcode.ifBlank { prod.name }
                showBarcodeScanner = false
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }
}
