package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.PhoneUtils
import com.example.core.ProviderCatalog
import com.example.data.local.TransactionEntity
import com.example.ui.components.copyText
import com.example.ui.state.DrDataUiState
import com.example.ui.state.TxFilter

@Composable
fun DynamicAccountScreen(
    state: DrDataUiState,
    onBack: () -> Unit,
    onGenerate: (Double) -> Unit,
    onCreditPreview: (Double, String) -> Unit
) {
    val context = LocalContext.current
    val profile = state.profile
    var amountText by remember { mutableStateOf("5000") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SubScreenHeader("Dynamic Account", "Generate a one-time funding bank account", onBack) }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit) },
                        label = { Text("Funding Amount (₦)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("dynamic_amount_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = { onGenerate(amountText.toDoubleOrNull() ?: 0.0) },
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("generate_dynamic_btn"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Generate One-Time Account")
                    }
                }
            }
        }

        if (!profile?.dynamicAccountNumber.isNullOrBlank()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            profile?.dynamicBankName.orEmpty(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                profile?.dynamicAccountNumber.orEmpty(),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    copyText(context, "Dynamic Account", profile?.dynamicAccountNumber.orEmpty())
                                },
                                modifier = Modifier.testTag("copy_dynamic_acct_btn")
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy account number")
                            }
                        }
                        Text(
                            "${profile?.dynamicAccountName.orEmpty()} • ${profile?.dynamicExpiresAt ?: "30 mins"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (!state.isLiveBackend) {
                            TextButton(
                                onClick = { onCreditPreview(amountText.toDoubleOrNull() ?: 5000.0, "Dynamic Account") }
                            ) {
                                Text("Mark Transfer Sent (Preview Credit)")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Quick Launch Banking App", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Tap any bank below to complete your transfer quickly.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(ProviderCatalog.nigerianBanks.chunked(2)) { rowBanks ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowBanks.forEach { bank ->
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clickable {
                                val launch = context.packageManager.getLaunchIntentForPackage(bank.packageName)
                                if (launch != null) {
                                    context.startActivity(launch)
                                } else {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(bank.playStoreFallback)))
                                    }
                                }
                            }
                            .testTag("launch_bank_${bank.shortCode.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(bank.brandColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(bank.shortCode, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(bank.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1)
                            Icon(Icons.Filled.OpenInNew, contentDescription = "Open ${bank.name}", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                if (rowBanks.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun HistoryScreen(
    state: DrDataUiState,
    onSelectFilter: (TxFilter) -> Unit,
    onOpenReceipt: (TransactionEntity) -> Unit,
    onDeleteTx: (String) -> Unit,
    onClearAll: () -> Unit
) {
    var pendingDeleteId by remember { mutableStateOf<String?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Transactions", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("${state.filteredTransactions.size} records", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (state.transactions.isNotEmpty()) {
                IconButton(
                    onClick = { confirmClearAll = true },
                    modifier = Modifier.testTag("history_clear_all_btn")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear all transactions")
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        val totalInflow = remember(state.transactions) {
            state.transactions.filter { it.serviceType.equals("WALLET_FUNDING", true) }.sumOf { it.amount }
        }
        val totalSpend = remember(state.transactions) {
            state.transactions.filterNot { it.serviceType.equals("WALLET_FUNDING", true) }.sumOf { it.amount }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Total Funded", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(
                        PhoneUtils.formatNaira(totalInflow),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Total Spent", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        PhoneUtils.formatNaira(totalSpend),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TxFilter.entries) { filter ->
                FilterChip(
                    selected = state.selectedTxFilter == filter,
                    onClick = { onSelectFilter(filter) },
                    label = { Text(filter.label) },
                    modifier = Modifier.testTag("history_filter_${filter.key.lowercase()}")
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        if (state.filteredTransactions.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    "No transactions match \"${state.selectedTxFilter.label}\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.filteredTransactions, key = { it.id }) { tx ->
                    TransactionRowCard(
                        tx = tx,
                        onClick = { onOpenReceipt(tx) },
                        trailing = {
                            IconButton(
                                onClick = { pendingDeleteId = tx.id },
                                modifier = Modifier.testTag("delete_tx_${tx.id}")
                            ) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete transaction",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    )
                }
            }
        }
    }

    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Delete Transaction?") },
            text = { Text("Remove this receipt from your device history?") },
            dismissButton = { TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTx(id)
                        pendingDeleteId = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Clear All History?") },
            text = { Text("This deletes all local transaction records for this account.") },
            dismissButton = { TextButton(onClick = { confirmClearAll = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAll()
                        confirmClearAll = false
                    }
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

@Composable
fun NotificationsScreen(
    state: DrDataUiState,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearAll: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SubScreenHeader(
                title = "Notifications",
                subtitle = "${state.unreadNotificationsCount} unread alerts",
                onBack = onBack,
                trailing = {
                    Row {
                        IconButton(onClick = onMarkAllRead) {
                            Icon(Icons.Filled.DoneAll, contentDescription = "Mark all read")
                        }
                        IconButton(onClick = onClearAll) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear notifications")
                        }
                    }
                }
            )
        }

        if (state.notifications.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.NotificationsNone, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("You're all caught up", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text("Order alerts and funding updates appear here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(state.notifications, key = { it.id }) { n ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (n.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(n.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
