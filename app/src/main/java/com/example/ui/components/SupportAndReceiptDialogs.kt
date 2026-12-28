package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.net.Uri
import com.example.core.PhoneUtils
import com.example.core.SupportInfo
import com.example.data.local.TransactionEntity
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.StatusFailed
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusSuccess

fun copyText(context: Context, label: String, value: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cb.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}

fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share via"))
}

@Composable
fun CustomerSupportCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = "Customer Support",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Dr Data Customer Support",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "24/7 assistance for orders & wallet funding",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Email Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Email, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Email Support", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(SupportInfo.EMAIL, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                IconButton(
                    onClick = { copyText(context, "Email", SupportInfo.EMAIL) },
                    modifier = Modifier.testTag("copy_support_email_btn")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy email", modifier = Modifier.size(18.dp))
                }
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, SupportInfo.mailtoUri()))
                        }
                    },
                    modifier = Modifier.testTag("open_support_email_btn")
                ) {
                    Text("Email")
                }
            }

            // Phone & WhatsApp Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Call, contentDescription = null, tint = BrandPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Phone, WhatsApp & Telegram", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(SupportInfo.PHONE_DISPLAY, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
                IconButton(
                    onClick = { copyText(context, "Phone", SupportInfo.PHONE_DISPLAY) },
                    modifier = Modifier.testTag("copy_support_phone_btn")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy phone", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_DIAL, SupportInfo.telUri()))
                        }
                    },
                    modifier = Modifier.testTag("call_support_btn")
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "Call support", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }

            Button(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SupportInfo.WHATSAPP_URL)))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("whatsapp_support_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Chat on WhatsApp (${SupportInfo.PHONE_DISPLAY})")
            }

            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SupportInfo.TELEGRAM_URL)))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("telegram_support_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Chat on Telegram (${SupportInfo.PHONE_DISPLAY})")
            }
        }
    }
}

@Composable
fun CustomerSupportDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customer Support") },
        text = { CustomerSupportCard() },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun TransactionReceiptDialog(
    tx: TransactionEntity,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val statusColor = when (tx.status.uppercase()) {
        "SUCCESS" -> StatusSuccess
        "PENDING" -> StatusPending
        else -> StatusFailed
    }
    val statusIcon = when (tx.status.uppercase()) {
        "SUCCESS" -> Icons.Filled.CheckCircle
        "PENDING" -> Icons.Filled.Schedule
        else -> Icons.Filled.Error
    }
    val receiptText = buildString {
        appendLine("Dr Data Transaction Receipt")
        appendLine("Service: ${tx.title.ifBlank { "Transaction" }}")
        if (tx.provider.isNotBlank()) appendLine("Provider: ${tx.provider}")
        if (tx.recipient.isNotBlank()) appendLine("Recipient: ${tx.recipient}")
        appendLine("Amount: ${PhoneUtils.formatNaira(tx.amount)}")
        if (tx.discountOrCashback > 0) appendLine("Cashback: ${PhoneUtils.formatNaira(tx.discountOrCashback)}")
        appendLine("Status: ${tx.status.ifBlank { "UNKNOWN" }}")
        if (tx.orderId.isNotBlank()) appendLine("Order ID: ${tx.orderId}")
        if (tx.reference.isNotBlank()) appendLine("Reference: ${tx.reference}")
        if (tx.createdAt.isNotBlank()) appendLine("Date: ${tx.createdAt}")
        tx.extraFields.forEach { (label, value) ->
            if (value.isNotBlank()) appendLine("$label: $value")
        }
        if (!tx.tokenOrDetails.isNullOrBlank()) appendLine("Details: ${tx.tokenOrDetails}")
        appendLine("— ${SupportInfo.APP_VERSION}")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (tx.provider.isNotBlank()) {
                        ProviderBadge(code = tx.provider, size = 48.dp)
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(statusIcon, contentDescription = tx.status, tint = statusColor, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    tx.title.ifBlank { "Transaction" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Text(
                    PhoneUtils.formatNaira(tx.amount),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReceiptRow("Status", tx.status.ifBlank { "UNKNOWN" }, statusColor)
                if (tx.provider.isNotBlank()) ReceiptRow("Provider", tx.provider)
                if (tx.recipient.isNotBlank()) ReceiptRow("Recipient", tx.recipient)
                if (!tx.customerName.isNullOrBlank()) ReceiptRow("Customer", tx.customerName)
                if (tx.discountOrCashback > 0) {
                    ReceiptRow("Cashback", "+${PhoneUtils.formatNaira(tx.discountOrCashback)}", StatusSuccess)
                }
                if (tx.orderId.isNotBlank()) ReceiptRow("Order ID", tx.orderId)
                if (tx.reference.isNotBlank()) ReceiptRow("Reference", tx.reference)
                if (tx.createdAt.isNotBlank()) ReceiptRow("Date", tx.createdAt)
                tx.extraFields.forEach { (label, value) ->
                    if (value.isNotBlank()) ReceiptRow(label, value)
                }
                if (!tx.tokenOrDetails.isNullOrBlank()) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                            .padding(10.dp)
                    ) {
                        Column {
                            Text("Token / PIN / Details", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(tx.tokenOrDetails, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Text(
                    SupportInfo.APP_VERSION,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = { copyText(context, "Receipt", receiptText) },
                modifier = Modifier.testTag("copy_receipt_btn")
            ) {
                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy")
            }
        },
        confirmButton = {
            Button(
                onClick = { shareText(context, receiptText) },
                modifier = Modifier.testTag("share_receipt_btn")
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share")
            }
        }
    )
}

@Composable
private fun ReceiptRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            textAlign = androidx.compose.ui.text.style.TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
