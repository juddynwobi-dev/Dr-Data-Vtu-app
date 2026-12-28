package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.PhoneUtils
import com.example.core.SupportInfo
import com.example.data.local.TransactionEntity
import com.example.ui.components.ProviderBadge
import com.example.ui.components.copyText
import com.example.ui.state.DrDataUiState
import com.example.ui.state.DrDataViewModel
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.BrandDark
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusFailed
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    state: DrDataUiState,
    onToggleBalance: () -> Unit,
    onRefreshWallet: suspend () -> DrDataViewModel.WalletRefreshResult,
    onDismissBanner: () -> Unit,
    onOpenFundSheet: () -> Unit,
    onDismissFundSheet: () -> Unit,
    onCreditWalletPreview: (Double, String) -> Unit,
    onNavigateAirtime: () -> Unit,
    onNavigateData: () -> Unit,
    onNavigateBills: (Int) -> Unit,
    onNavigateDynamicAccount: () -> Unit,
    onNavigateForum: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateSecurity: () -> Unit,
    onOpenReceipt: (TransactionEntity) -> Unit,
    onCreatePermanentAccount: (String?) -> Unit,
    onRemoveAvatar: () -> Unit,
    onUpdatePreference: (biometric: Boolean?, appLock: Boolean?, notifications: Boolean?) -> Unit,
    onLockAppNow: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = state.profile
    var showCreatePermDialog by remember { mutableStateOf(false) }
    var ninInput by remember { mutableStateOf("") }
    var isRefreshingWallet by remember { mutableStateOf(false) }
    var refreshToast by remember { mutableStateOf<Pair<Long, String>?>(null) }
    val firstName = profile?.fullName?.trim()?.substringBefore(" ")?.ifBlank { "there" } ?: "there"
    val initials = (profile?.fullName?.trim()?.split(Regex("\\s+"))?.take(2)?.mapNotNull { it.firstOrNull()?.uppercaseChar() }?.joinToString("")?.ifBlank { "DD" } ?: "DD")
    var avatarLoadFailed by remember(profile?.avatarUrl) { mutableStateOf(false) }

    LaunchedEffect(refreshToast?.first) {
        if (refreshToast != null) {
            delay(2800L)
            refreshToast = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Top Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onNavigateSecurity() }
                            .testTag("home_profile_avatar_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(com.example.ui.components.avatarInitialsBrush())
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!profile?.avatarUrl.isNullOrBlank() && !avatarLoadFailed) {
                                AsyncImage(
                                    model = profile?.avatarUrl,
                                    contentDescription = "Open profile and security",
                                    contentScale = ContentScale.Crop,
                                    onError = { avatarLoadFailed = true },
                                    onSuccess = { avatarLoadFailed = false },
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                            } else {
                                Text(
                                    text = initials,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(17.dp)
                                .align(Alignment.BottomEnd)
                                .clip(CircleShape)
                                .background(com.example.ui.theme.AvatarEmerald)
                                .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(10.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Good day, $firstName",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(StatusSuccess)
                            )
                            Text(
                                text = "Dr Data Wallet",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                    tonalElevation = 1.dp
                ) {
                    IconButton(
                        onClick = onNavigateNotifications,
                        modifier = Modifier.testTag("home_notifications_btn")
                    ) {
                        BadgedBox(
                            badge = {
                                if (state.unreadNotificationsCount > 0) {
                                    Badge { Text(state.unreadNotificationsCount.toString()) }
                                }
                            }
                        ) {
                            Icon(
                                Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // In-app Notification Banner
        item {
            AnimatedVisibility(visible = state.statusBanner != null) {
                state.statusBanner?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissBanner) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        // Security notice if any
        state.securityWarning?.let { warning ->
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = "Security notice: $warning",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    )
                }
            }
        }

        // Metal Midnight Blue-Violet Wallet Hero Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.28f), AccentGold.copy(alpha = 0.35f), Color.Transparent)
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
            ) {
                Image(
                    painter = painterResource(R.drawable.wallet_hero_bg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.16f),
                                    Color.Black.copy(alpha = 0.42f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "TOTAL BALANCE",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f),
                                letterSpacing = 1.2.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (state.isBalanceHidden) "₦ •••••••" else PhoneUtils.formatNaira(profile?.walletBalance ?: 0.0),
                                fontSize = 33.sp,
                                lineHeight = 38.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val refreshRotation = if (isRefreshingWallet) {
                            val infiniteTransition = rememberInfiniteTransition(label = "wallet_refresh_spin")
                            infiniteTransition.animateFloat(
                                initialValue = 0f,
                                targetValue = 360f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(durationMillis = 750, easing = LinearEasing),
                                    repeatMode = RepeatMode.Restart
                                ),
                                label = "wallet_refresh_angle"
                            ).value
                        } else {
                            0f
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                IconButton(
                                    onClick = onToggleBalance,
                                    modifier = Modifier.testTag("toggle_balance_btn")
                                ) {
                                    Icon(
                                        imageVector = if (state.isBalanceHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                        contentDescription = "Toggle balance visibility",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (isRefreshingWallet) return@IconButton
                                    isRefreshingWallet = true
                                    scope.launch {
                                        val startMs = SystemClock.elapsedRealtime()
                                        val outcome = runCatching { onRefreshWallet() }
                                            .getOrDefault(DrDataViewModel.WalletRefreshResult.Failed)
                                        val elapsed = SystemClock.elapsedRealtime() - startMs
                                        if (elapsed < 600L) {
                                            delay(600L - elapsed)
                                        }
                                        isRefreshingWallet = false
                                        val message = when (outcome) {
                                            is DrDataViewModel.WalletRefreshResult.Success ->
                                                "Balance refreshed: ${PhoneUtils.formatNaira(outcome.walletBalance)}"
                                            DrDataViewModel.WalletRefreshResult.Offline ->
                                                "No network connection. Please turn your data on and try again."
                                            DrDataViewModel.WalletRefreshResult.Failed ->
                                                "Couldn't refresh. Check your connection and try again."
                                        }
                                        refreshToast = SystemClock.elapsedRealtime() to message
                                    }
                                },
                                enabled = !isRefreshingWallet,
                                modifier = Modifier.testTag("refresh_wallet_balance_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh wallet balance",
                                    tint = Color.White,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .rotate(refreshRotation)
                                )
                            }
                        }
                    }

                    // Cashback + Copy Account Pill Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = AccentGold.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(1.dp, AccentGold.copy(alpha = 0.48f))
                        ) {
                            Text(
                                text = "Cashback ${if (state.isBalanceHidden) "••••" else PhoneUtils.formatNaira(profile?.cashbackBalance ?: 0.0)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFEF3C7),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        if (state.hasActivePermanentAccount) {
                            val activeAcct = state.permAccountNumber.orEmpty()
                            Surface(
                                color = Color.White.copy(alpha = 0.13f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .clickable {
                                        copyText(context, "Account Number", activeAcct)
                                    }
                                    .testTag("copy_perm_account_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = activeAcct,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        Icons.Filled.ContentCopy,
                                        contentDescription = "Copy account number",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Dual Hero CTAs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenFundSheet,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = BrandDark
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("fund_wallet_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Fund Wallet", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clickable { onNavigateDynamicAccount() }
                                .testTag("hero_dynamic_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Dynamic Acct", color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }

        // Primary 4-Column Service Dock
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PrimaryServiceTile(
                    label = "Airtime",
                    icon = Icons.Filled.PhoneAndroid,
                    accent = BrandPrimary,
                    tag = "qa_airtime",
                    onClick = onNavigateAirtime,
                    modifier = Modifier.weight(1f)
                )
                PrimaryServiceTile(
                    label = "Data",
                    icon = Icons.Filled.Wifi,
                    accent = AccentCyan,
                    tag = "qa_data",
                    onClick = onNavigateData,
                    modifier = Modifier.weight(1f)
                )
                PrimaryServiceTile(
                    label = "Electricity",
                    icon = Icons.Filled.Bolt,
                    accent = AccentGold,
                    tag = "qa_electricity",
                    onClick = { onNavigateBills(0) },
                    modifier = Modifier.weight(1f)
                )
                PrimaryServiceTile(
                    label = "Cable TV",
                    icon = Icons.Filled.Tv,
                    accent = AccentPurple,
                    tag = "qa_cable",
                    onClick = { onNavigateBills(1) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // More Utilities Carousel
        item {
            Text(
                "More Services",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    UtilityPillChip("Education PINs", Icons.Filled.School, Color(0xFF1E3A8A), "qa_education") { onNavigateBills(2) }
                }
                item {
                    UtilityPillChip("Dynamic Account", Icons.Filled.AccountBalance, Color(0xFF0F766E), "qa_dynamic", onNavigateDynamicAccount)
                }
                item {
                    UtilityPillChip("Dev Forum", Icons.Filled.Forum, Color(0xFF4338CA), "qa_forum", onNavigateForum)
                }
                item {
                    UtilityPillChip("Alerts", Icons.Filled.Notifications, Color(0xFFBE185D), "qa_notifications", onNavigateNotifications)
                }
            }
        }

        // Dedicated Bank Account Stub
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val bankLabel = state.permBankName?.takeIf { it.isNotBlank() } ?: "Permanent Virtual Account"
                        val statusSuffix = if (state.hasActivePermanentAccount && !state.vaStatus.isNullOrBlank()) {
                            " • ${state.vaStatus.trim().replaceFirstChar { it.uppercase() }}"
                        } else {
                            ""
                        }
                        Text(
                            bankLabel + statusSuffix,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = when {
                                state.hasActivePermanentAccount -> state.permAccountNumber.orEmpty()
                                !state.permanentAccountLoaded -> "Checking account..."
                                else -> "Not created yet"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (state.hasActivePermanentAccount && !state.permAccountName.isNullOrBlank()) {
                            Text(
                                text = "Acct Name: ${state.permAccountName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusSuccess,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (!state.permanentAccountError.isNullOrBlank()) {
                            Text(
                                text = state.permanentAccountError,
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusFailed
                            )
                        }
                    }
                    if (state.hasActivePermanentAccount) {
                        OutlinedButton(
                            onClick = { copyText(context, "Account Number", state.permAccountNumber.orEmpty()) },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    } else if (state.permanentAccountLoaded) {
                        Button(
                            onClick = { showCreatePermDialog = true },
                            enabled = !state.isCreatingPermanentAccount,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("create_perm_account_btn")
                        ) {
                            if (state.isCreatingPermanentAccount) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text("Create", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Grouped Recent Activity Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = onNavigateHistory) {
                    Text("See all")
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
                }
            }
            Spacer(Modifier.height(4.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
            ) {
                if (state.transactions.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("No activity yet", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Instant receipts for airtime, data, power & cable TV will show up here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Column {
                        state.transactions.take(5).forEachIndexed { index, tx ->
                            GroupedTransactionItem(tx = tx, onClick = { onOpenReceipt(tx) })
                            if (index < minOf(state.transactions.size, 5) - 1) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sleek Compact Support Strip
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Need help? 24/7 Support", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${SupportInfo.PHONE_DISPLAY} • WhatsApp & Telegram",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SupportInfo.TELEGRAM_URL)))
                            }
                        },
                        modifier = Modifier.testTag("home_telegram_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Chat on Telegram",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SupportInfo.WHATSAPP_URL)))
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("home_whatsapp_btn")
                    ) {
                        Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Chat", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        item {
            Text(
                SupportInfo.APP_VERSION,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )
        }
    }

    AnimatedVisibility(
        visible = refreshToast != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, bottom = 96.dp)
    ) {
        refreshToast?.let { (_, msg) ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xEB1B2228),
                shadowElevation = 10.dp,
                modifier = Modifier.testTag("wallet_refresh_toast")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.dr_data_launcher_icon),
                        contentDescription = "Dr Data Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
    }

    if (state.showFundSheet) {
        FundWalletBottomSheet(
            permBank = state.permBankName ?: "Permanent Virtual Account",
            permAcct = when {
                state.hasActivePermanentAccount -> state.permAccountNumber.orEmpty()
                !state.permanentAccountLoaded -> "Checking account..."
                else -> "Not created yet"
            },
            permAcctName = state.permAccountName?.takeIf { it.isNotBlank() },
            hasPermAcct = state.hasActivePermanentAccount,
            isCreatingPerm = state.isCreatingPermanentAccount,
            onDismiss = onDismissFundSheet,
            onCopyAcct = {
                if (state.hasActivePermanentAccount) {
                    copyText(context, "Account Number", state.permAccountNumber.orEmpty())
                }
            },
            onCreatePerm = {
                onDismissFundSheet()
                showCreatePermDialog = true
            },
            onOpenDynamic = {
                onDismissFundSheet()
                onNavigateDynamicAccount()
            },
            onInstantTopUpPreview = { amt -> onCreditWalletPreview(amt, "Instant Transfer") }
        )
    }

    if (showCreatePermDialog) {
        LaunchedEffect(state.hasActivePermanentAccount) {
            if (state.hasActivePermanentAccount) {
                showCreatePermDialog = false
            }
        }
        AlertDialog(
            onDismissRequest = {
                if (!state.isCreatingPermanentAccount) showCreatePermDialog = false
            },
            title = { Text("Create Permanent Account") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Create a dedicated virtual bank account linked to your Dr Data wallet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = ninInput,
                        onValueChange = { ninInput = it.filter(Char::isDigit).take(11) },
                        label = { Text("NIN (Optional, 11 digits)") },
                        placeholder = { Text("Only if required by your bank") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("perm_nin_input"),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        )
                    )
                    if (!state.permanentAccountError.isNullOrBlank()) {
                        Text(
                            state.permanentAccountError,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusFailed
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreatePermanentAccount(ninInput.ifBlank { null })
                    },
                    enabled = !state.isCreatingPermanentAccount,
                    modifier = Modifier.testTag("confirm_create_perm_btn")
                ) {
                    if (state.isCreatingPermanentAccount) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Creating...")
                    } else {
                        Text("Create Account")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreatePermDialog = false },
                    enabled = !state.isCreatingPermanentAccount
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PrimaryServiceTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .testTag(tag),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun UtilityPillChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .testTag(tag),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun GroupedTransactionItem(
    tx: TransactionEntity,
    onClick: () -> Unit
) {
    val isFunding = tx.serviceType.equals("WALLET_FUNDING", ignoreCase = true)
    val statusColor = when (tx.status.uppercase()) {
        "SUCCESS" -> StatusSuccess
        "PENDING" -> StatusPending
        else -> StatusFailed
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProviderBadge(code = tx.provider, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tx.title.ifBlank { "Transaction" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = listOf(tx.recipient, tx.createdAt.ifBlank { tx.orderId.ifBlank { tx.reference } })
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = (if (isFunding) "+" else "-") + PhoneUtils.formatNaira(tx.amount),
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isFunding) StatusSuccess else MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(statusColor))
                Text(
                    text = tx.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val isFunding = tx.serviceType.equals("WALLET_FUNDING", ignoreCase = true)
    val statusColor = when (tx.status.uppercase()) {
        "SUCCESS" -> StatusSuccess
        "PENDING" -> StatusPending
        else -> StatusFailed
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProviderBadge(code = tx.provider, size = 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(tx.title.ifBlank { "Transaction" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val planHint = tx.extraFields.firstOrNull { (k, v) ->
                    k.equals("Plan", ignoreCase = true) && v.isNotBlank()
                }?.second?.takeIf { planText ->
                    !tx.title.contains(planText.substringBefore(" ("), ignoreCase = true)
                }
                val subtitle = listOfNotNull(
                    planHint,
                    tx.recipient.takeIf { it.isNotBlank() },
                    tx.createdAt.ifBlank { tx.orderId.ifBlank { tx.reference } }.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = (if (isFunding) "+" else "-") + PhoneUtils.formatNaira(tx.amount),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isFunding) StatusSuccess else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = tx.status,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold
                )
            }
            trailing?.invoke()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FundWalletBottomSheet(
    permBank: String,
    permAcct: String,
    permAcctName: String?,
    hasPermAcct: Boolean,
    isCreatingPerm: Boolean,
    onDismiss: () -> Unit,
    onCopyAcct: () -> Unit,
    onCreatePerm: () -> Unit,
    onOpenDynamic: () -> Unit,
    onInstantTopUpPreview: (Double) -> Unit
) {
    var amountText by remember { mutableStateOf("5000") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Fund Dr Data Wallet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(permBank, style = MaterialTheme.typography.labelSmall)
                        Text(
                            permAcct,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (hasPermAcct && !permAcctName.isNullOrBlank()) {
                            Text(
                                "Acct Name: $permAcctName",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusSuccess,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (hasPermAcct) {
                        IconButton(onClick = onCopyAcct) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy account number")
                        }
                    } else {
                        Button(
                            onClick = onCreatePerm,
                            enabled = !isCreatingPerm,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("sheet_create_perm_btn")
                        ) {
                            Text("Create")
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onOpenDynamic,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Filled.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate One-Time Dynamic Account")
            }
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter(Char::isDigit) },
                label = { Text("Quick Credit Amount (₦)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            )
            Button(
                onClick = { onInstantTopUpPreview(amountText.toDoubleOrNull() ?: 5000.0) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Confirm Transfer Received")
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
