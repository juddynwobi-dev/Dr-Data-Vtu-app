package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.components.CustomerSupportDialog
import com.example.ui.components.ForgotPinDialog
import com.example.ui.components.LocalForgotPinLauncher
import com.example.ui.components.TransactionReceiptDialog
import com.example.ui.components.VtuPurchaseLoadingOverlay
import com.example.ui.screens.AirtimeScreen
import com.example.ui.screens.AppLockOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillsScreen
import com.example.ui.screens.CreatePinScreen
import com.example.ui.screens.DataBundlesScreen
import com.example.ui.screens.DevForumScreen
import com.example.ui.screens.DynamicAccountScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SecurityProfileScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.state.AppStage
import com.example.ui.state.DrDataViewModel
import com.example.ui.theme.DrDataTheme
import kotlinx.serialization.Serializable

@Serializable data object RouteHome
@Serializable data object RouteDevForum
@Serializable data object RouteHistory
@Serializable data object RouteSecurity
@Serializable data object RouteAirtime
@Serializable data object RouteData
@Serializable data class RouteBills(val tab: Int = 0)
@Serializable data object RouteDynamicAccount
@Serializable data object RouteNotifications

class MainActivity : FragmentActivity() {
    private val viewModel: DrDataViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        }
        // Keep FLAG_SECURE enabled in release builds to block screenshots/recents capture,
        // while allowing debug/streaming preview emulators to render the UI.
        if (!BuildConfig.DEBUG) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = state.darkModeOverride ?: isSystemInDarkTheme()

            DrDataTheme(darkTheme = darkTheme) {
                DrDataRoot(viewModel = viewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onAppForegrounded()
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkSessionExpiry()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onAppBackgrounded()
    }
}

@Composable
private fun DrDataRoot(viewModel: DrDataViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val forgotPinState by viewModel.forgotPinState.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* graceful no-op if denied */ }

    LaunchedEffect(state.stage) {
        if (state.stage == AppStage.READY && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(state.errorMessage, state.infoMessage, state.stage, state.isAppLocked) {
        if (state.stage == AppStage.READY && !state.isAppLocked) {
            val msg = state.errorMessage ?: state.infoMessage
            if (!msg.isNullOrBlank()) {
                snackbarHost.showSnackbar(msg)
                viewModel.clearMessages()
            }
        }
    }

    CompositionLocalProvider(LocalForgotPinLauncher provides viewModel::openForgotPin) {
    Box(modifier = Modifier.fillMaxSize()) {
        when (state.stage) {
            AppStage.SPLASH -> SplashScreen(onSplashShown = viewModel::onSplashFirstFrame)
            AppStage.AUTH -> AuthScreen(
                state = state,
                onModeChange = viewModel::setAuthMode,
                onLogin = viewModel::login,
                onVerifySignInOtp = viewModel::verifySignInOtp,
                onResendSignInOtp = viewModel::resendSignInOtp,
                onSignUp = viewModel::signUp,
                onVerifySignUpOtp = viewModel::verifySignUpOtp,
                onResendSignUpOtp = viewModel::resendSignUpOtp,
                onForgotPassword = viewModel::sendPasswordReset,
                onVerifyRecoveryOtp = viewModel::verifyRecoveryOtp,
                onResendRecoveryOtp = viewModel::resendRecoveryOtp,
                onCompletePasswordReset = viewModel::completePasswordReset,
                onStartAuthEmailChange = viewModel::startAuthEmailChange,
                onVerifyAuthEmailChangeOtp = viewModel::verifyAuthEmailChangeOtp,
                onResendAuthEmailChangeOtp = viewModel::resendAuthEmailChangeOtp,
                onEmailEdited = viewModel::clearAuthEmailError
            )
            AppStage.CREATE_PIN -> CreatePinScreen(
                isLoading = state.isLoading,
                errorMessage = state.errorMessage,
                onCreatePin = viewModel::createPin
            )
            AppStage.ENTER_PIN -> com.example.ui.screens.EnterPinScreen(
                userName = state.profile?.fullName?.ifBlank { "User" } ?: "User",
                errorMessage = state.errorMessage,
                infoMessage = state.infoMessage,
                onEnterPin = viewModel::unlockEntryPin,
                onLogout = viewModel::logout
            )
            AppStage.READY -> if (state.isAppLocked) {
                AppLockOverlay(
                    userName = state.profile?.fullName ?: "User",
                    appLockMode = state.appLockMode,
                    lockedUntilMs = state.appLockLockedUntilMs,
                    errorMessage = state.appLockError,
                    infoMessage = state.appLockInfo,
                    onBiometricPromptActive = viewModel::setBiometricPromptActive,
                    onUnlockPin = viewModel::unlockWithPin,
                    onUnlockBiometric = viewModel::unlockWithBiometric,
                    onClearMessages = viewModel::clearAppLockMessages,
                    onLogout = viewModel::logout
                )
            } else {
                val navController = rememberNavController()
                val backStack by navController.currentBackStackEntryAsState()
                val dest = backStack?.destination

                val onHome = dest?.hasRoute<RouteHome>() == true
                val onForum = dest?.hasRoute<RouteDevForum>() == true
                val onHistory = dest?.hasRoute<RouteHistory>() == true
                val onSecurity = dest?.hasRoute<RouteSecurity>() == true
                val showBottomBar = onHome || onForum || onHistory || onSecurity
                val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

                Box(modifier = Modifier.fillMaxSize()) {
                    Scaffold(
                        snackbarHost = {
                            SnackbarHost(
                                snackbarHost,
                                modifier = Modifier
                                    .then(if (isImeVisible) Modifier.imePadding() else Modifier.navigationBarsPadding())
                                    .padding(bottom = if (showBottomBar && !isImeVisible) 96.dp else 12.dp)
                            )
                        },
                        contentWindowInsets = WindowInsets.statusBars
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = RouteHome,
                            modifier = Modifier
                                .padding(innerPadding)
                                .padding(top = 4.dp)
                                .imePadding()
                                .fillMaxSize()
                        ) {
                            composable<RouteHome> {
                                HomeDashboardScreen(
                                    state = state,
                                    onToggleBalance = viewModel::toggleBalanceHidden,
                                    onRefreshWallet = viewModel::refreshWalletBalanceOnly,
                                    onDismissBanner = viewModel::dismissBanner,
                                    onOpenFundSheet = { viewModel.setFundSheetVisible(true) },
                                    onDismissFundSheet = { viewModel.setFundSheetVisible(false) },
                                    onCreditWalletPreview = viewModel::creditWalletPreview,
                                    onNavigateAirtime = { navController.navigate(RouteAirtime) },
                                    onNavigateData = { navController.navigate(RouteData) },
                                    onNavigateBills = { tab -> navController.navigate(RouteBills(tab)) },
                                    onNavigateDynamicAccount = { navController.navigate(RouteDynamicAccount) },
                                    onNavigateForum = { navController.navigate(RouteDevForum) },
                                    onNavigateNotifications = { navController.navigate(RouteNotifications) },
                                    onNavigateHistory = { navController.navigate(RouteHistory) },
                                    onNavigateSecurity = {
                                        navController.navigate(RouteSecurity) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    onOpenReceipt = viewModel::openReceipt,
                                    onCreatePermanentAccount = viewModel::createPermanentAccount,
                                    onRemoveAvatar = viewModel::removeAvatar,
                                    onUpdatePreference = viewModel::updatePreference,
                                    onLockAppNow = viewModel::lockAppNow,
                                    onLogout = viewModel::logout
                                )
                            }
                            composable<RouteAirtime> {
                                AirtimeScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onRefreshPrices = { viewModel.syncLivePrices(silent = false) },
                                    verifyPin = viewModel::verifyPin,
                                    onPurchase = { provider, serviceId, phone, amount, cashbackRate ->
                                        viewModel.executePurchase(
                                            serviceType = "AIRTIME",
                                            provider = provider,
                                            recipient = phone,
                                            amount = amount,
                                            title = "$provider Airtime",
                                            serviceId = serviceId,
                                            cashbackRate = cashbackRate
                                        )
                                    }
                                )
                            }
                            composable<RouteData> {
                                DataBundlesScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onRefreshPrices = { viewModel.syncLivePrices(silent = false) },
                                    verifyPin = viewModel::verifyPin,
                                    onPurchase = { plan, phone ->
                                        viewModel.executePurchase(
                                            serviceType = "DATA",
                                            provider = plan.network,
                                            recipient = phone,
                                            amount = plan.price,
                                            title = "${plan.network} ${plan.sizeLabel}",
                                            serviceId = plan.serviceId,
                                            planCode = plan.plan,
                                            cashbackRate = plan.cashbackPercent / 100.0
                                        )
                                    }
                                )
                            }
                            composable<RouteBills> { entry ->
                                val args = entry.toRoute<RouteBills>()
                                BillsScreen(
                                    initialTab = args.tab,
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onRefreshPrices = { viewModel.syncLivePrices(silent = false) },
                                    verifyPin = viewModel::verifyPin,
                                    onVerifyMeter = viewModel::verifyMeter,
                                    onVerifySmartcard = viewModel::verifySmartcard,
                                    onPayElectricity = { disco, serviceId, meter, meterType, amount, customerName, cashbackRate ->
                                        viewModel.executePurchase(
                                            serviceType = "ELECTRICITY",
                                            provider = disco,
                                            recipient = meter,
                                            amount = amount,
                                            title = "$disco $meterType",
                                            serviceId = serviceId,
                                            meterType = meterType,
                                            customerName = customerName,
                                            cashbackRate = cashbackRate
                                        )
                                    },
                                    onPayCable = { plan, smartcard, customerName ->
                                        viewModel.executePurchase(
                                            serviceType = "CABLE_TV",
                                            provider = plan.provider,
                                            recipient = smartcard,
                                            amount = plan.price,
                                            title = plan.name,
                                            serviceId = plan.serviceId,
                                            planCode = plan.plan,
                                            customerName = customerName,
                                            cashbackRate = plan.cashbackPercent / 100.0
                                        )
                                    },
                                    onPayEducation = { exam, qty, profileCode ->
                                        viewModel.executePurchase(
                                            serviceType = "EDUCATION",
                                            provider = exam.code,
                                            recipient = profileCode,
                                            amount = exam.price * qty,
                                            title = "${exam.code} Exam PIN (x$qty)",
                                            serviceId = exam.serviceId,
                                            planCode = exam.plan,
                                            quantity = qty,
                                            cashbackRate = exam.cashbackPercent / 100.0
                                        )
                                    }
                                )
                            }
                            composable<RouteDynamicAccount> {
                                DynamicAccountScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onGenerate = viewModel::generateDynamicAccount,
                                    onCreatePermanentAccount = viewModel::createPermanentAccount,
                                    onCreditPreview = viewModel::creditWalletPreview
                                )
                            }
                            composable<RouteHistory> {
                                HistoryScreen(
                                    state = state,
                                    onSelectFilter = viewModel::selectTxFilter,
                                    onOpenReceipt = viewModel::openReceipt,
                                    onRefreshHistory = viewModel::refreshTransactionHistory
                                )
                            }
                            composable<RouteNotifications> {
                                NotificationsScreen(
                                    state = state,
                                    onBack = { navController.popBackStack() },
                                    onMarkAllRead = viewModel::markAllNotificationsRead,
                                    onClearAll = viewModel::clearNotifications
                                )
                            }
                            composable<RouteDevForum> {
                                DevForumScreen(
                                    state = state,
                                    onFetchApiKeyInfo = viewModel::fetchApiKeyInfoSuspend,
                                    onRevealApiKey = viewModel::revealApiKeySuspend,
                                    onGenerateApiKey = viewModel::generateApiKey,
                                    onShowMessage = viewModel::showInfoMessage,
                                    onSaveWebhook = viewModel::saveWebhookUrl,
                                    onSelectCategory = viewModel::selectForumCategory,
                                    onLoadForum = viewModel::loadForum,
                                    onToggleLike = viewModel::toggleForumLike,
                                    onCreateTopic = viewModel::createForumTopic,
                                    onUpdateTopic = viewModel::updateForumTopic,
                                    onDeleteTopic = viewModel::deleteForumTopic,
                                    onTogglePin = viewModel::toggleForumPin,
                                    onAddReply = viewModel::addForumReply,
                                    onUpdateReply = viewModel::updateForumReply,
                                    onDeleteReply = viewModel::deleteForumReply,
                                    onReportContent = viewModel::reportForumContent,
                                    onLoadReports = viewModel::loadForumReports,
                                    onUpdateReportStatus = viewModel::updateForumReportStatus,
                                    onSetForumLocked = viewModel::setForumLocked
                                )
                            }
                            composable<RouteSecurity> {
                                SecurityProfileScreen(
                                    state = state,
                                    onBack = {
                                        if (!navController.popBackStack()) {
                                            navController.navigate(RouteHome) {
                                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    },
                                    onCreatePermanentAccount = viewModel::createPermanentAccount,
                                    onUpdatePreference = viewModel::updatePreference,
                                    onToggleDarkMode = viewModel::setDarkModeOverride,
                                    onLockAppNow = viewModel::lockAppNow,
                                    onSetAppLockMode = viewModel::setAppLockMode,
                                    onCreatePinForAppLock = viewModel::createPinForAppLock,
                                    onVerifyPinWithLockout = viewModel::verifyPinWithLockout,
                                    onBiometricPromptActive = viewModel::setBiometricPromptActive,
                                    onClearAppLockMessages = viewModel::clearAppLockMessages,
                                    onUpdateAvatarUri = viewModel::updateAvatarFromUri,
                                    onUpdateAvatarCameraUri = viewModel::updateAvatarFromCameraUri,
                                    onCameraError = viewModel::reportCameraError,
                                    onRemoveAvatar = viewModel::removeAvatar,
                                    onVerifyNin = viewModel::verifyNin,
                                    onChangePin = viewModel::changePin,
                                    onChangePassword = viewModel::changePasswordLoggedIn,
                                    onStartEmailChange = viewModel::startEmailChange,
                                    onSetEmailChangeBoth = viewModel::setEmailChangeRequiresBoth,
                                    onVerifyEmailChangeOtp = viewModel::verifyEmailChangeOtp,
                                    onResendEmailChangeOtp = viewModel::resendEmailChangeOtp,
                                    onDismissEmailChangeOtp = viewModel::dismissEmailChangeOtp,
                                    onDeleteAccount = viewModel::deleteAccount,
                                    onLogout = viewModel::logout
                                )
                            }
                        }
                    }

                    // Modern Floating Pill Bottom Navigation Dock
                    if (showBottomBar && !isImeVisible) {
                        val navigateTab: (Any) -> Unit = { route ->
                            navController.navigate(route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                        FloatingPillBottomBar(
                            items = listOf(
                                BottomNavItem("Home", Icons.Filled.Home, Icons.Outlined.Home, onHome, "nav_home") { navigateTab(RouteHome) },
                                BottomNavItem("Forum", Icons.Filled.Forum, Icons.Outlined.Forum, onForum, "nav_forum") { navigateTab(RouteDevForum) },
                                BottomNavItem("History", Icons.Filled.History, Icons.Outlined.History, onHistory, "nav_history") { navigateTab(RouteHistory) },
                                BottomNavItem("Security", Icons.Filled.Security, Icons.Outlined.Security, onSecurity, "nav_security") { navigateTab(RouteSecurity) }
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }

        if (!state.isAppLocked) {
            if (state.showSupportDialog) {
                CustomerSupportDialog(onDismiss = { viewModel.setSupportDialogVisible(false) })
            }

            VtuPurchaseLoadingOverlay(visible = state.isPurchasingVtu)

            state.activeReceipt?.let { tx ->
                TransactionReceiptDialog(tx = tx, onDismiss = { viewModel.openReceipt(null) })
            }
        }

        ForgotPinDialog(
            state = forgotPinState,
            onSendCode = viewModel::sendForgotPinCode,
            onVerifyCode = viewModel::verifyForgotPinCode,
            onResendCode = viewModel::resendForgotPinCode,
            onSaveNewPin = viewModel::saveResetTransactionPin,
            onClearError = viewModel::clearForgotPinError,
            onDismiss = viewModel::dismissForgotPin
        )
    }
    }
}

private data class BottomNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val selected: Boolean,
    val tag: String,
    val onClick: () -> Unit
)

@Composable
private fun FloatingPillBottomBar(
    items: List<BottomNavItem>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(alpha = 0.14f), spotColor = Color.Black.copy(alpha = 0.18f)),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val bg = if (item.selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                val fg = if (item.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(bg)
                        .clickable { item.onClick() }
                        .testTag(item.tag),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (item.selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = fg,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (item.selected) FontWeight.Bold else FontWeight.Medium,
                            color = fg,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
