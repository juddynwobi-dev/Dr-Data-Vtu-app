package com.example.ui.state

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import java.io.ByteArrayInputStream
import java.io.File
import kotlin.math.roundToInt
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLockMode
import com.example.core.CablePlan
import com.example.core.DataPlan
import com.example.core.ExamProduct
import com.example.core.NetworkUtils
import com.example.core.NotificationHelper
import com.example.core.PhoneUtils
import com.example.core.PinHasher
import com.example.core.ProviderCatalog
import com.example.core.SecureStorage
import com.example.core.SecurityGuards
import com.example.core.VariableServiceRate
import com.example.core.enrichTransactionWithCatalog
import com.example.core.enrichTransactionsWithCatalog
import com.example.data.local.BeneficiaryEntity
import com.example.data.local.DrDataDatabase
import com.example.data.local.TransactionEntity
import com.example.data.local.UserProfileEntity
import com.example.data.remote.AuthSessionPayload
import com.example.data.remote.AuthUserPayload
import com.example.data.remote.ForumService
import com.example.data.remote.GatewayException
import com.example.data.remote.SupabaseService
import com.example.data.remote.TokenStore
import com.example.ui.components.ForgotPinStep
import com.example.ui.components.ForgotPinUiState
import com.example.ui.components.maskEmailAddress
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class DrDataViewModel(application: Application) : AndroidViewModel(application) {
    private val secureStorage = SecureStorage(application)
    private val _uiState = MutableStateFlow(DrDataUiState())
    val uiState: StateFlow<DrDataUiState> = _uiState.asStateFlow()

    private var dbJobs: List<Job> = emptyList()
    private var activeDb: DrDataDatabase? = null
    private var recoveryAccessToken: String? = null
    private var recoveryRefreshToken: String? = null
    private var pendingSignInSession: AuthSessionPayload? = null
    private var pendingSignInEmail: String = ""
    private var pendingSignInName: String = ""
    private var pendingSignInPhone: String = ""
    private var authEmailChangeToken: String? = null
    private var authEmailChangeOldEmail: String = ""
    private var sessionExpiryJob: Job? = null
    private val _forgotPinState = MutableStateFlow(ForgotPinUiState())
    val forgotPinState: StateFlow<ForgotPinUiState> = _forgotPinState.asStateFlow()
    private var forgotPinEmail: String = ""
    private var forgotPinFailedAttempts: Int = 0
    private var forgotPinLockedUntilMs: Long = 0L
    private var forgotPinResendAvailableAtMs: Long = 0L
    private var forgotPinOnSuccess: (() -> Unit)? = null
    @Volatile
    private var activeSessionSignedInAtMs: Long = 0L
    @Volatile
    private var backgroundedAtElapsedMs: Long = 0L
    @Volatile
    private var biometricPromptActive: Boolean = false
    private val splashFirstFrame = CompletableDeferred<Unit>()

    fun onSplashFirstFrame() {
        splashFirstFrame.complete(Unit)
    }

    init {
        viewModelScope.launch {
            val hasSessionHint = withContext(Dispatchers.IO) {
                secureStorage.hasSavedSessionHint()
            }

            if (!hasSessionHint) {
                // Fresh install or logged-out launch: never block Splash -> Sign In on Keystore init.
                _uiState.update { it.copy(isLiveBackend = SupabaseService.isLiveConfigured) }
                launch(Dispatchers.IO) {
                    secureStorage.warmUp()
                    SupabaseService.attachTokenStore(object : TokenStore {
                        override fun getAccessToken(): String? = secureStorage.getAccessToken()
                        override fun getRefreshToken(): String? = secureStorage.getRefreshToken()
                        override fun saveTokens(accessToken: String, refreshToken: String?) {
                            secureStorage.saveSessionTokens(
                                accessToken = accessToken,
                                refreshToken = refreshToken ?: secureStorage.getRefreshToken(),
                                userId = secureStorage.getLastUserId(),
                                email = secureStorage.getLastEmail()
                            )
                        }
                        override fun clearTokens() {
                            secureStorage.clearSession()
                        }
                    })
                    val darkMode = secureStorage.getDarkModeOverride()
                    val warning = SecurityGuards.detectInstrumentationRisk()
                    _uiState.update {
                        it.copy(
                            darkModeOverride = darkMode,
                            securityWarning = warning
                        )
                    }
                }
                // Wait until SplashScreen actually renders its first frame, then keep it visible for 1.8s.
                withTimeoutOrNull(2500L) { splashFirstFrame.await() }
                delay(1800L)
                if (_uiState.value.stage == AppStage.SPLASH) {
                    _uiState.update { it.copy(stage = AppStage.AUTH) }
                }
                return@launch
            }

            // Returning user with saved session hint: perform disk/Keystore/security checks off the main thread.
            val boot = withContext(Dispatchers.IO) {
                secureStorage.warmUp()
                SupabaseService.attachTokenStore(object : TokenStore {
                    override fun getAccessToken(): String? = secureStorage.getAccessToken()
                    override fun getRefreshToken(): String? = secureStorage.getRefreshToken()
                    override fun saveTokens(accessToken: String, refreshToken: String?) {
                        secureStorage.saveSessionTokens(
                            accessToken = accessToken,
                            refreshToken = refreshToken ?: secureStorage.getRefreshToken(),
                            userId = secureStorage.getLastUserId(),
                            email = secureStorage.getLastEmail()
                        )
                    }
                    override fun clearTokens() {
                        secureStorage.clearSession()
                    }
                })
                val savedUidForLock = secureStorage.getLastUserId().orEmpty()
                val loadedLockMode = secureStorage.getAppLockMode(savedUidForLock)
                var loadedFailedAttempts = secureStorage.getAppLockFailedAttempts(savedUidForLock)
                var loadedLockedUntilMs = secureStorage.getAppLockLockedUntilMs(savedUidForLock)
                if (loadedLockedUntilMs > 0L && System.currentTimeMillis() >= loadedLockedUntilMs) {
                    secureStorage.clearAppLockLockout(savedUidForLock)
                    loadedFailedAttempts = 0
                    loadedLockedUntilMs = 0L
                }
                StartupBootSnapshot(
                    isLiveBackend = SupabaseService.isLiveConfigured,
                    darkModeOverride = secureStorage.getDarkModeOverride(),
                    securityWarning = SecurityGuards.detectInstrumentationRisk(),
                    savedUid = secureStorage.getLastUserId(),
                    savedAccess = secureStorage.getAccessToken(),
                    savedSignedInAtMs = secureStorage.getSessionSignInTimestamp(),
                    appLockMode = loadedLockMode,
                    appLockFailedAttempts = loadedFailedAttempts,
                    appLockLockedUntilMs = loadedLockedUntilMs
                )
            }
            _uiState.update {
                it.copy(
                    isLiveBackend = boot.isLiveBackend,
                    darkModeOverride = boot.darkModeOverride,
                    securityWarning = boot.securityWarning
                )
            }

            // Wait until SplashScreen actually renders its first frame, then keep it visible briefly.
            withTimeoutOrNull(2500L) { splashFirstFrame.await() }
            delay(1800L)

            val savedUid = boot.savedUid
            val savedAccess = boot.savedAccess
            if (!savedUid.isNullOrBlank() && !savedAccess.isNullOrBlank()) {
                val signedInAtMs = boot.savedSignedInAtMs
                val isExpired = signedInAtMs <= 0L ||
                    (System.currentTimeMillis() - signedInAtMs) >= SecureStorage.SESSION_MAX_AGE_MS
                if (isExpired) {
                    withContext(Dispatchers.IO) { secureStorage.clearSession() }
                    activeSessionSignedInAtMs = 0L
                    _uiState.update {
                        it.copy(
                            stage = AppStage.AUTH,
                            authMode = AuthMode.LOGIN,
                            infoMessage = SESSION_EXPIRED_MESSAGE
                        )
                    }
                    return@launch
                }

                bindUserDatabase(savedUid)
                val localProfile = withContext(Dispatchers.IO) {
                    activeDb?.userProfileDao()?.getProfile(savedUid)
                }
                if (localProfile != null) {
                    val webhook = withContext(Dispatchers.IO) { secureStorage.getWebhookUrl(savedUid) }
                    _uiState.update {
                        it.copy(
                            profile = localProfile,
                            webhookUrl = webhook
                        )
                    }
                    syncLivePrices(silent = true)
                    val loaded = refreshRemoteData(savedUid)
                    if (loaded) {
                        val stillValid = (System.currentTimeMillis() - signedInAtMs) < SecureStorage.SESSION_MAX_AGE_MS
                        if (!stillValid) {
                            expireSessionToSignIn()
                        } else {
                            activeSessionSignedInAtMs = signedInAtMs
                            val hasPin = _uiState.value.hasTransactionPin
                            val shouldLockOnLaunch = hasPin && boot.appLockMode != AppLockMode.OFF
                            _uiState.update {
                                it.copy(
                                    appLockMode = boot.appLockMode,
                                    appLockFailedAttempts = boot.appLockFailedAttempts,
                                    appLockLockedUntilMs = boot.appLockLockedUntilMs,
                                    appLockError = null,
                                    appLockInfo = null,
                                    isAppLocked = shouldLockOnLaunch,
                                    stage = if (hasPin) AppStage.READY else AppStage.CREATE_PIN
                                )
                            }
                            scheduleSessionExpiryTimer(signedInAtMs)
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                stage = AppStage.AUTH,
                                errorMessage = "Could not load your account from server. Please sign in again."
                            )
                        }
                    }
                    return@launch
                }
            }
            _uiState.update { it.copy(stage = AppStage.AUTH) }
        }
    }

    private fun scheduleSessionExpiryTimer(signedInAtMs: Long) {
        sessionExpiryJob?.cancel()
        if (signedInAtMs <= 0L) return
        val elapsed = (System.currentTimeMillis() - signedInAtMs).coerceAtLeast(0L)
        val remainingMs = (SecureStorage.SESSION_MAX_AGE_MS - elapsed).coerceAtLeast(0L)
        sessionExpiryJob = viewModelScope.launch {
            if (remainingMs > 0L) {
                delay(remainingMs)
            }
            checkSessionExpiry()
        }
    }

    /** Call when the app returns to the foreground to enforce the 30-minute sign-in window. */
    fun checkSessionExpiry() {
        val stage = _uiState.value.stage
        if (stage == AppStage.SPLASH || stage == AppStage.AUTH) return
        val signedInAtMs = activeSessionSignedInAtMs
        if (signedInAtMs <= 0L || (System.currentTimeMillis() - signedInAtMs) >= SecureStorage.SESSION_MAX_AGE_MS) {
            expireSessionToSignIn()
        } else {
            scheduleSessionExpiryTimer(signedInAtMs)
        }
    }

    fun setBiometricPromptActive(active: Boolean) {
        biometricPromptActive = active
        if (!active) {
            // Ignore any background timestamp captured while the system biometric dialog was up.
            backgroundedAtElapsedMs = 0L
        }
    }

    fun onAppBackgrounded() {
        if (biometricPromptActive) return
        val current = _uiState.value
        if (current.stage != AppStage.READY) return
        if (current.appLockMode == AppLockMode.OFF || !current.hasTransactionPin) return
        if (current.isAppLocked) return
        backgroundedAtElapsedMs = SystemClock.elapsedRealtime()
    }

    fun onAppForegrounded() {
        checkSessionExpiry()
        syncExpiredAppLockout()
        val bgAt = backgroundedAtElapsedMs
        backgroundedAtElapsedMs = 0L
        if (biometricPromptActive) return
        val current = _uiState.value
        if (current.stage != AppStage.READY) return
        if (current.appLockMode == AppLockMode.OFF || !current.hasTransactionPin) return
        if (current.isAppLocked) return
        if (bgAt > 0L && (SystemClock.elapsedRealtime() - bgAt) >= SecureStorage.APP_LOCK_BACKGROUND_TIMEOUT_MS) {
            _uiState.update {
                it.copy(
                    isAppLocked = true,
                    appLockError = null,
                    appLockInfo = null
                )
            }
        }
    }

    private fun syncExpiredAppLockout() {
        val current = _uiState.value
        val uid = current.profile?.id ?: return
        if (current.appLockLockedUntilMs > 0L && System.currentTimeMillis() >= current.appLockLockedUntilMs) {
            viewModelScope.launch(Dispatchers.IO) {
                secureStorage.clearAppLockLockout(uid)
            }
            _uiState.update {
                it.copy(
                    appLockFailedAttempts = 0,
                    appLockLockedUntilMs = 0L,
                    appLockError = null
                )
            }
        }
    }

    private fun expireSessionToSignIn() {
        sessionExpiryJob?.cancel()
        sessionExpiryJob = null
        activeSessionSignedInAtMs = 0L
        recoveryAccessToken = null
        recoveryRefreshToken = null
        pendingSignInSession = null
        pendingSignInEmail = ""
        pendingSignInName = ""
        pendingSignInPhone = ""
        val staleEmailChangeToken = authEmailChangeToken
        authEmailChangeToken = null
        authEmailChangeOldEmail = ""
        signOutTempEmailChangeSession(staleEmailChangeToken)
        dbJobs.forEach { it.cancel() }
        dbJobs = emptyList()
        DrDataDatabase.closeCurrent()
        activeDb = null
        viewModelScope.launch(Dispatchers.IO) {
            secureStorage.clearSession()
        }
        _uiState.update {
            it.copy(
                isLoading = false,
                stage = AppStage.AUTH,
                authMode = AuthMode.LOGIN,
                profile = null,
                transactions = emptyList(),
                permBankName = null,
                permAccountNumber = null,
                permAccountName = null,
                vaStatus = null,
                ninVerified = false,
                permanentAccountLoaded = false,
                transactionPinHash = null,
                pinLoaded = false,
                isLoadingHistory = false,
                historyError = null,
                historyLoaded = false,
                isAppLocked = false,
                appLockError = null,
                appLockInfo = null,
                showFundSheet = false,
                showSupportDialog = false,
                activeReceipt = null,
                forumTopics = emptyList(),
                forumReports = emptyList(),
                isForumAdmin = false,
                isForumLocked = false,
                forumLockedMessage = "",
                isUpdatingForumLock = false,
                forumError = null,
                forumReportsError = null,
                forumLoadedOnce = false,
                statusBanner = null,
                errorMessage = null,
                infoMessage = SESSION_EXPIRED_MESSAGE
            )
        }
    }

    private fun bindUserDatabase(uid: String) {
        dbJobs.forEach { it.cancel() }
        val db = DrDataDatabase.getForUser(getApplication(), uid)
        activeDb = db
        dbJobs = listOf(
            viewModelScope.launch {
                db.userProfileDao().observeProfile(uid).collect { profile ->
                    if (profile != null) {
                        _uiState.update { it.copy(profile = profile) }
                    }
                }
            },
            viewModelScope.launch {
                db.beneficiaryDao().observeByCategory(uid, "PHONE").collect { list ->
                    _uiState.update { it.copy(phoneBeneficiaries = list) }
                }
            },
            viewModelScope.launch {
                db.beneficiaryDao().observeByCategory(uid, "METER").collect { list ->
                    _uiState.update { it.copy(meterBeneficiaries = list) }
                }
            },
            viewModelScope.launch {
                db.beneficiaryDao().observeByCategory(uid, "SMARTCARD").collect { list ->
                    _uiState.update { it.copy(smartcardBeneficiaries = list) }
                }
            },
            viewModelScope.launch {
                db.beneficiaryDao().observeByCategory(uid, "EXAM").collect { list ->
                    _uiState.update { it.copy(examBeneficiaries = list) }
                }
            }
        )
    }

    fun setAuthMode(mode: AuthMode) {
        if (mode != AuthMode.SIGN_IN_OTP) {
            pendingSignInSession = null
            pendingSignInEmail = ""
            pendingSignInName = ""
            pendingSignInPhone = ""
        }
        if (mode != AuthMode.CHANGE_EMAIL_OTP) {
            val staleToken = authEmailChangeToken
            authEmailChangeToken = null
            authEmailChangeOldEmail = ""
            signOutTempEmailChangeSession(staleToken)
        }
        _uiState.update {
            it.copy(
                authMode = mode,
                pendingNewEmail = if (mode == AuthMode.CHANGE_EMAIL || mode == AuthMode.CHANGE_EMAIL_OTP) it.pendingNewEmail else "",
                emailChangeRequiresBoth = if (mode == AuthMode.CHANGE_EMAIL_OTP) it.emailChangeRequiresBoth else false,
                emailChangeOldVerified = if (mode == AuthMode.CHANGE_EMAIL_OTP) it.emailChangeOldVerified else false,
                emailChangeNewVerified = if (mode == AuthMode.CHANGE_EMAIL_OTP) it.emailChangeNewVerified else false,
                errorMessage = null,
                authEmailError = null,
                infoMessage = null,
                emailChangeError = null,
                emailChangeInfo = null
            )
        }
    }

    private fun signOutTempEmailChangeSession(token: String?) {
        val clean = token?.trim().orEmpty()
        if (clean.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { SupabaseService.signOutLocal(clean) }
        }
    }

    fun clearAuthEmailError() {
        _uiState.update { if (it.authEmailError != null) it.copy(authEmailError = null) else it }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    fun toggleBalanceHidden() {
        _uiState.update { it.copy(isBalanceHidden = !it.isBalanceHidden) }
    }

    fun setDarkModeOverride(enabled: Boolean?) {
        secureStorage.setDarkModeOverride(enabled)
        _uiState.update { it.copy(darkModeOverride = enabled) }
    }

    fun setSupportDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSupportDialog = visible) }
    }

    fun setFundSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showFundSheet = visible) }
    }

    fun openReceipt(tx: TransactionEntity?) {
        _uiState.update { current ->
            current.copy(
                activeReceipt = tx?.let {
                    enrichTransactionWithCatalog(it, current.dataPlans, current.cablePlans, current.examProducts)
                }
            )
        }
    }

    fun selectTxFilter(filter: TxFilter) {
        _uiState.update { it.copy(selectedTxFilter = filter) }
    }

    fun selectForumCategory(category: String) {
        _uiState.update { it.copy(activeForumCategory = category) }
    }

    private fun requireOnline(onOffline: ((String) -> Unit)? = null): Boolean {
        if (NetworkUtils.isOnline(getApplication())) return true
        val msg = NetworkUtils.OFFLINE_MESSAGE
        if (onOffline != null) {
            onOffline(msg)
        } else {
            _uiState.update { it.copy(isLoading = false, errorMessage = msg) }
        }
        return false
    }

    private fun friendlyFailure(err: Throwable?, fallback: String): String {
        return if (NetworkUtils.isNetworkException(err)) {
            NetworkUtils.OFFLINE_MESSAGE
        } else {
            err?.message ?: fallback
        }
    }

    fun login(email: String, password: String) {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || password.length < 6) {
            _uiState.update { it.copy(errorMessage = "Enter a valid email and password (min 6 characters).") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val res = SupabaseService.signIn(cleanEmail, password)
            res.onSuccess { session ->
                val userEmail = session.user?.email?.ifBlank { null } ?: cleanEmail
                val userName = session.user?.fullName?.ifBlank { null }
                    ?: userEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
                val userPhone = session.user?.phone.orEmpty()
                SupabaseService.sendEmailOtp(userEmail)
                    .onSuccess {
                        pendingSignInSession = session
                        pendingSignInEmail = userEmail
                        pendingSignInName = userName
                        pendingSignInPhone = userPhone
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authMode = AuthMode.SIGN_IN_OTP,
                                pendingOtpEmail = userEmail,
                                pendingOtpFullName = userName,
                                pendingOtpPhone = userPhone,
                                otpCountdownNonce = it.otpCountdownNonce + 1,
                                infoMessage = "We sent a verification code to $userEmail."
                            )
                        }
                    }
                    .onFailure { err ->
                        pendingSignInSession = null
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = friendlyFailure(err, "Could not send sign-in verification code.")
                            )
                        }
                    }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = friendlyFailure(err, "Login failed.")) }
            }
        }
    }

    fun verifySignInOtp(code: String) {
        val cleanCode = code.filter(Char::isDigit)
        val email = _uiState.value.pendingOtpEmail.ifBlank { pendingSignInEmail }
        if (cleanCode.length !in 6..10) {
            _uiState.update { it.copy(errorMessage = "Enter a 6 to 10 digit code.") }
            return
        }
        if (email.isBlank()) {
            setAuthMode(AuthMode.LOGIN)
            _uiState.update { it.copy(errorMessage = "Sign-in session expired. Please sign in again.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            SupabaseService.verifyOtp(type = "email", email = email, token = cleanCode)
                .onSuccess { otpSession ->
                    val fallbackSession = pendingSignInSession
                    val access = otpSession.accessToken?.ifBlank { null }
                        ?: fallbackSession?.accessToken.orEmpty()
                    if (access.isBlank()) {
                        pendingSignInSession = null
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authMode = AuthMode.LOGIN,
                                errorMessage = "Verification succeeded, but no session was returned. Please sign in again."
                            )
                        }
                        return@onSuccess
                    }
                    val refresh = otpSession.refreshToken?.ifBlank { null } ?: fallbackSession?.refreshToken
                    val user = otpSession.user ?: fallbackSession?.user
                    val resolvedEmail = user?.email?.ifBlank { null } ?: email
                    val uid = user?.id?.ifBlank { null }
                        ?: SecureStorage.sha256Hex(resolvedEmail.lowercase()).take(16)
                    val userName = user?.fullName?.ifBlank { null }
                        ?: pendingSignInName.ifBlank { _uiState.value.pendingOtpFullName }
                        ?: resolvedEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
                    val userPhone = user?.phone?.ifBlank { null }
                        ?: pendingSignInPhone.ifBlank { _uiState.value.pendingOtpPhone }
                    pendingSignInSession = null
                    pendingSignInEmail = ""
                    pendingSignInName = ""
                    pendingSignInPhone = ""
                    secureStorage.saveSessionTokens(access, refresh, uid, resolvedEmail)
                    bindUserDatabase(uid)
                    hydrateOrCreateProfile(uid, resolvedEmail, userName, userPhone)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = friendlyFailure(err, "That code is incorrect or expired."))
                    }
                }
        }
    }

    fun resendSignInOtp() {
        val email = _uiState.value.pendingOtpEmail.ifBlank { pendingSignInEmail }
        if (email.isBlank()) return
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            SupabaseService.sendEmailOtp(email)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            otpCountdownNonce = it.otpCountdownNonce + 1,
                            infoMessage = "A new verification code has been sent to $email."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = friendlyFailure(err, "Could not resend code.")) }
                }
        }
    }

    fun signUp(fullName: String, email: String, rawPhone: String, password: String) {
        val cleanName = fullName.trim()
        val cleanEmail = email.trim()
        val normalizedPhone = PhoneUtils.normalizeNigerianPhone(rawPhone)
        when {
            cleanName.length < 2 -> {
                _uiState.update { it.copy(errorMessage = "Enter your full name.") }
                return
            }
            !cleanEmail.contains("@") -> {
                _uiState.update { it.copy(errorMessage = "Enter a valid email address.") }
                return
            }
            !PhoneUtils.isValidNigerianPhone(normalizedPhone) -> {
                _uiState.update { it.copy(errorMessage = "Enter a valid Nigerian phone number.") }
                return
            }
            password.length < 6 -> {
                _uiState.update { it.copy(errorMessage = "Password must be at least 6 characters.") }
                return
            }
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, authEmailError = null, infoMessage = null) }
            val res = SupabaseService.signUp(cleanName, normalizedPhone, cleanEmail, password)
            res.onSuccess { session ->
                val access = session.accessToken
                if (access.isNullOrBlank()) {
                    // Email confirmation required — show OTP code screen
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authMode = AuthMode.SIGN_UP_OTP,
                            pendingOtpEmail = cleanEmail,
                            pendingOtpFullName = cleanName,
                            pendingOtpPhone = normalizedPhone,
                            otpCountdownNonce = it.otpCountdownNonce + 1,
                            infoMessage = "We sent a verification code to $cleanEmail."
                        )
                    }
                } else {
                    // Even when backend returns a session immediately, require email OTP verification
                    SupabaseService.sendEmailOtp(cleanEmail)
                        .onSuccess {
                            pendingSignInSession = session
                            pendingSignInEmail = cleanEmail
                            pendingSignInName = cleanName
                            pendingSignInPhone = normalizedPhone
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    authMode = AuthMode.SIGN_IN_OTP,
                                    pendingOtpEmail = cleanEmail,
                                    pendingOtpFullName = cleanName,
                                    pendingOtpPhone = normalizedPhone,
                                    otpCountdownNonce = it.otpCountdownNonce + 1,
                                    infoMessage = "We sent a verification code to $cleanEmail."
                                )
                            }
                        }
                        .onFailure { err ->
                            _uiState.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage = friendlyFailure(err, "Account created, but we could not send a verification code.")
                                )
                            }
                        }
                }
            }.onFailure { err ->
                val msg = friendlyFailure(err, "Sign up failed.")
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authEmailError = if (msg == SupabaseService.EMAIL_ALREADY_REGISTERED_MSG) msg else null,
                        errorMessage = msg
                    )
                }
            }
        }
    }

    fun verifySignUpOtp(code: String) {
        val cleanCode = code.filter(Char::isDigit)
        val email = _uiState.value.pendingOtpEmail
        if (cleanCode.length !in 6..10) {
            _uiState.update { it.copy(errorMessage = "Enter a 6 to 10 digit code.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            SupabaseService.verifyOtp(type = "signup", email = email, token = cleanCode)
                .onSuccess { session ->
                    val access = session.accessToken.orEmpty()
                    if (access.isBlank()) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                authMode = AuthMode.LOGIN,
                                infoMessage = "Email verified! Please sign in."
                            )
                        }
                        return@onSuccess
                    }
                    val uid = session.user?.id?.ifBlank { null }
                        ?: SecureStorage.sha256Hex(email.lowercase()).take(16)
                    val userName = session.user?.fullName?.ifBlank { null }
                        ?: _uiState.value.pendingOtpFullName.ifBlank { email.substringBefore("@") }
                    val userPhone = session.user?.phone?.ifBlank { null }
                        ?: _uiState.value.pendingOtpPhone
                    secureStorage.saveSessionTokens(access, session.refreshToken, uid, email)
                    bindUserDatabase(uid)
                    hydrateOrCreateProfile(uid, email, userName, userPhone)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = friendlyFailure(err, "That code is incorrect or expired."))
                    }
                }
        }
    }

    fun resendSignUpOtp() {
        val email = _uiState.value.pendingOtpEmail
        if (email.isBlank()) return
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            SupabaseService.resendOtp(type = "signup", email = email)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            otpCountdownNonce = it.otpCountdownNonce + 1,
                            infoMessage = "A new code has been sent to $email."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = friendlyFailure(err, "Could not resend code.")) }
                }
        }
    }

    private suspend fun hydrateOrCreateProfile(
        uid: String,
        email: String,
        fullName: String,
        phone: String
    ) {
        val db = activeDb ?: DrDataDatabase.getForUser(getApplication(), uid)
        var profile = withContext(Dispatchers.IO) { db.userProfileDao().getProfile(uid) }
        if (profile == null) {
            profile = UserProfileEntity(
                id = uid,
                email = email,
                fullName = fullName.ifBlank { "Dr Data User" },
                phone = phone,
                walletBalance = if (SupabaseService.isLiveConfigured) 0.0 else 25000.0,
                cashbackBalance = if (SupabaseService.isLiveConfigured) 0.0 else 450.0,
                notificationsEnabled = true
            )
            withContext(Dispatchers.IO) {
                db.userProfileDao().upsertProfile(profile)
            }
        } else if (email.isNotBlank() && !profile.email.equals(email, ignoreCase = true)) {
            profile = profile.copy(email = email.trim(), updatedAt = System.currentTimeMillis())
            withContext(Dispatchers.IO) {
                db.userProfileDao().upsertProfile(profile)
            }
        }
        _uiState.update {
            it.copy(
                isLoading = true,
                profile = profile,
                apiKeyInfo = null,
                isLoadingApiKeyInfo = false,
                isGeneratingApiKey = false,
                apiKeyError = null,
                webhookUrl = secureStorage.getWebhookUrl(uid),
                permBankName = null,
                permAccountNumber = null,
                permAccountName = null,
                vaStatus = null,
                ninVerified = false,
                permanentAccountLoaded = false,
                transactionPinHash = null,
                pinLoaded = false,
                transactions = emptyList(),
                historyLoaded = false,
                historyError = null,
                isAppLocked = false
            )
        }
        syncLivePrices(silent = true)
        val loaded = refreshRemoteData(uid, authEmailOverride = email.trim().takeIf { it.isNotBlank() })
        if (!loaded) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    stage = AppStage.AUTH,
                    errorMessage = "Could not load your account details. Please check your connection and sign in again."
                )
            }
            return
        }
        val signedInAtMs = System.currentTimeMillis()
        activeSessionSignedInAtMs = signedInAtMs
        withContext(Dispatchers.IO) {
            secureStorage.saveSessionSignInTimestamp(signedInAtMs)
        }
        val (savedLockMode, savedAttempts, savedLockedUntil) = withContext(Dispatchers.IO) {
            val mode = secureStorage.getAppLockMode(uid)
            var attempts = secureStorage.getAppLockFailedAttempts(uid)
            var lockedUntil = secureStorage.getAppLockLockedUntilMs(uid)
            if (lockedUntil > 0L && System.currentTimeMillis() >= lockedUntil) {
                secureStorage.clearAppLockLockout(uid)
                attempts = 0
                lockedUntil = 0L
            }
            Triple(mode, attempts, lockedUntil)
        }
        val hasPin = _uiState.value.hasTransactionPin
        _uiState.update {
            it.copy(
                isLoading = false,
                stage = if (hasPin) AppStage.READY else AppStage.CREATE_PIN,
                appLockMode = savedLockMode,
                appLockFailedAttempts = savedAttempts,
                appLockLockedUntilMs = savedLockedUntil,
                appLockError = null,
                appLockInfo = null,
                isAppLocked = false
            )
        }
        backgroundedAtElapsedMs = 0L
        biometricPromptActive = false
        scheduleSessionExpiryTimer(signedInAtMs)
        pushNotification("Welcome to Dr Data", "Signed in as ${profile.fullName}.")
    }

    private suspend fun refreshRemoteData(
        uid: String,
        authEmailOverride: String? = null
    ): Boolean {
        if (!SupabaseService.isLiveConfigured) return true
        val db = activeDb ?: return false
        val authoritativeEmail = SupabaseService.getCurrentUser().getOrNull()?.email?.trim()?.takeIf { it.isNotBlank() }
            ?: authEmailOverride?.trim()?.takeIf { it.isNotBlank() }
        if (!authoritativeEmail.isNullOrBlank() && !authoritativeEmail.equals(secureStorage.getLastEmail(), ignoreCase = true)) {
            secureStorage.saveSessionTokens(
                secureStorage.getAccessToken(),
                secureStorage.getRefreshToken(),
                uid,
                authoritativeEmail
            )
        }
        var profileBank: String? = null
        var profileAcctName: String? = null
        SupabaseService.fetchMyProfile(uid).getOrNull()?.let { remote ->
            profileBank = remote.permanentAccountBank?.takeIf { it.isNotBlank() }
            profileAcctName = remote.permanentAccountName?.takeIf { it.isNotBlank() }
            val current = db.userProfileDao().getProfile(uid)
            val resolvedEmail = authoritativeEmail
                ?: current?.email.orEmpty()
            val merged = (current ?: UserProfileEntity(uid, resolvedEmail, remote.fullName ?: "", remote.phone ?: "")).copy(
                email = resolvedEmail,
                fullName = remote.fullName ?: current?.fullName.orEmpty(),
                phone = remote.phone ?: current?.phone.orEmpty(),
                avatarUrl = remote.avatarUrl?.takeIf { it.isNotBlank() },
                nin = remote.nin ?: current?.nin,
                walletBalance = remote.walletBalance,
                cashbackBalance = remote.cashbackBalance,
                updatedAt = System.currentTimeMillis()
            )
            db.userProfileDao().upsertProfile(merged)
        }
        val userRowResult = SupabaseService.fetchMyUserRow(uid)
        val remoteUser = userRowResult.getOrNull()
        if (remoteUser != null) {
            val current = db.userProfileDao().getProfile(uid)
            val resolvedEmail = authoritativeEmail
                ?: current?.email.orEmpty()
            val merged = (current ?: UserProfileEntity(uid, resolvedEmail, remoteUser.fullName ?: "", remoteUser.phone ?: "")).copy(
                email = resolvedEmail,
                fullName = remoteUser.fullName ?: current?.fullName.orEmpty(),
                phone = remoteUser.phone ?: current?.phone.orEmpty(),
                walletBalance = remoteUser.walletBalance,
                cashbackBalance = remoteUser.cashbackBalance,
                updatedAt = System.currentTimeMillis()
            )
            db.userProfileDao().upsertProfile(merged)
            val permAcct = remoteUser.permanentAccountNumber?.takeIf { acct -> acct.isNotBlank() && acct != "—" }
            var resolvedBank = remoteUser.permanentAccountBank?.takeIf { b -> b.isNotBlank() } ?: profileBank
            var resolvedName = remoteUser.permanentAccountName?.takeIf { n -> n.isNotBlank() } ?: profileAcctName
            if (permAcct != null && (resolvedBank.isNullOrBlank() || resolvedName.isNullOrBlank())) {
                val vaDetails = SupabaseService.fetchMyPermanentVirtualAccount(uid, permAcct)
                if (resolvedBank.isNullOrBlank()) resolvedBank = vaDetails?.bankName
                if (resolvedName.isNullOrBlank()) resolvedName = vaDetails?.accountName
            }
            if (permAcct != null) {
                if (!resolvedName.isNullOrBlank()) {
                    secureStorage.savePermanentAccountName(uid, permAcct, resolvedName)
                } else {
                    resolvedName = secureStorage.getPermanentAccountName(uid, permAcct)
                }
            }
            // Single source of truth: public.users controls PIN, permanent account, and read-only history.
            _uiState.update {
                it.copy(
                    transactionPinHash = remoteUser.transactionPin?.takeIf { p -> p.isNotBlank() },
                    pinLoaded = true,
                    permAccountNumber = permAcct,
                    permBankName = resolvedBank,
                    permAccountName = resolvedName,
                    vaStatus = remoteUser.vaStatus?.takeIf { s -> s.isNotBlank() },
                    ninVerified = remoteUser.ninVerified,
                    permanentAccountLoaded = true,
                    transactions = enrichTransactionsWithCatalog(
                        remoteUser.transactionHistory,
                        it.dataPlans,
                        it.cablePlans,
                        it.examProducts
                    ),
                    historyLoaded = true,
                    historyError = null,
                    isLoadingHistory = false
                )
            }
            return true
        } else if (userRowResult.isSuccess) {
            _uiState.update {
                it.copy(
                    transactionPinHash = null,
                    pinLoaded = true,
                    permAccountNumber = null,
                    permBankName = null,
                    permAccountName = null,
                    vaStatus = null,
                    ninVerified = false,
                    permanentAccountLoaded = true,
                    transactions = emptyList(),
                    historyLoaded = true,
                    historyError = null,
                    isLoadingHistory = false
                )
            }
            return true
        } else {
            val errMsg = friendlyFailure(userRowResult.exceptionOrNull(), "Could not load transaction history.")
            _uiState.update {
                it.copy(
                    permanentAccountLoaded = true,
                    historyLoaded = true,
                    historyError = errMsg,
                    isLoadingHistory = false
                )
            }
            return false
        }
    }

    fun refreshTransactionHistory() {
        val uid = _uiState.value.profile?.id ?: return
        if (!NetworkUtils.isOnline(getApplication())) {
            _uiState.update {
                it.copy(
                    isLoadingHistory = false,
                    historyLoaded = true,
                    historyError = NetworkUtils.OFFLINE_MESSAGE
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHistory = true, historyError = null) }
            SupabaseService.fetchMyTransactionHistory(uid)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            transactions = enrichTransactionsWithCatalog(
                                list,
                                it.dataPlans,
                                it.cablePlans,
                                it.examProducts
                            ),
                            isLoadingHistory = false,
                            historyLoaded = true,
                            historyError = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoadingHistory = false,
                            historyLoaded = true,
                            historyError = friendlyFailure(err, "Could not load transaction history.")
                        )
                    }
                }
        }
    }

    sealed class WalletRefreshResult {
        data class Success(val walletBalance: Double) : WalletRefreshResult()
        data object Offline : WalletRefreshResult()
        data object Failed : WalletRefreshResult()
    }

    /**
     * Fetches the authenticated user's latest wallet_balance, cashback_balance, and
     * transaction_history directly from public.users without writing them to local storage or Room cache.
     */
    suspend fun refreshWalletBalanceOnly(): WalletRefreshResult {
        val uid = _uiState.value.profile?.id ?: return WalletRefreshResult.Failed
        if (!SupabaseService.isLiveConfigured) {
            return WalletRefreshResult.Success(_uiState.value.profile?.walletBalance ?: 0.0)
        }
        if (!NetworkUtils.isOnline(getApplication())) return WalletRefreshResult.Offline
        val result = SupabaseService.fetchMyUserRow(uid)
        val err = result.exceptionOrNull()
        if (err != null) {
            return if (NetworkUtils.isNetworkException(err)) {
                WalletRefreshResult.Offline
            } else {
                WalletRefreshResult.Failed
            }
        }
        val remoteUser = result.getOrNull() ?: return WalletRefreshResult.Failed
        _uiState.update { current ->
            val updatedProfile = current.profile?.copy(
                walletBalance = remoteUser.walletBalance,
                cashbackBalance = remoteUser.cashbackBalance
            )
            current.copy(
                profile = updatedProfile,
                transactions = enrichTransactionsWithCatalog(
                    remoteUser.transactionHistory,
                    current.dataPlans,
                    current.cablePlans,
                    current.examProducts
                ),
                historyLoaded = true,
                historyError = null,
                isLoadingHistory = false
            )
        }
        return WalletRefreshResult.Success(remoteUser.walletBalance)
    }

    fun sendPasswordReset(email: String) {
        val clean = email.trim().lowercase()
        if (!clean.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Enter a valid email address.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, authEmailError = null, infoMessage = null) }
            val res = SupabaseService.requestPasswordResetOtp(clean)
            if (res.isFailure) {
                val err = res.exceptionOrNull()
                val msg = if (NetworkUtils.isNetworkException(err)) {
                    NetworkUtils.OFFLINE_MESSAGE
                } else {
                    friendlyFailure(err, "Could not send password reset code. Please try again.")
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authEmailError = if (msg == SupabaseService.EMAIL_NOT_REGISTERED_MSG) msg else null,
                        errorMessage = msg
                    )
                }
                return@launch
            }
            recoveryAccessToken = null
            recoveryRefreshToken = null
            _uiState.update {
                it.copy(
                    isLoading = false,
                    authMode = AuthMode.FORGOT_OTP,
                    pendingOtpEmail = clean,
                    otpCountdownNonce = it.otpCountdownNonce + 1,
                    infoMessage = "If that email exists, we sent a code"
                )
            }
        }
    }

    fun resendRecoveryOtp() {
        val email = _uiState.value.pendingOtpEmail.trim().lowercase()
        if (email.isBlank()) return
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val res = SupabaseService.requestPasswordResetOtp(email)
            if (res.isFailure) {
                val err = res.exceptionOrNull()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = if (NetworkUtils.isNetworkException(err)) {
                            NetworkUtils.OFFLINE_MESSAGE
                        } else {
                            friendlyFailure(err, "Could not resend password reset code. Please try again.")
                        }
                    )
                }
                return@launch
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    otpCountdownNonce = it.otpCountdownNonce + 1,
                    infoMessage = "If that email exists, we sent a code"
                )
            }
        }
    }

    fun verifyRecoveryOtp(code: String) {
        val cleanCode = code.filter(Char::isDigit)
        val email = _uiState.value.pendingOtpEmail
        if (cleanCode.length !in 6..10) {
            _uiState.update { it.copy(errorMessage = "Enter a 6 to 10 digit code.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            SupabaseService.verifyOtp(type = "recovery", email = email, token = cleanCode)
                .onSuccess { session ->
                    val access = session.accessToken
                    if (access.isNullOrBlank()) {
                        _uiState.update {
                            it.copy(isLoading = false, errorMessage = "Code verified, but no reset session was returned. Please resend the code.")
                        }
                        return@onSuccess
                    }
                    recoveryAccessToken = access
                    recoveryRefreshToken = session.refreshToken
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authMode = AuthMode.RESET_NEW_PASSWORD,
                            infoMessage = "Code verified. Choose a new password."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = friendlyFailure(err, "That code is incorrect or expired."))
                    }
                }
        }
    }

    fun completePasswordReset(newPassword: String, confirmPassword: String) {
        if (newPassword.length < 6) {
            _uiState.update { it.copy(errorMessage = "Password must be at least 6 characters.") }
            return
        }
        if (newPassword != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Passwords do not match.") }
            return
        }
        val recAccess = recoveryAccessToken
        val recRefresh = recoveryRefreshToken
        if (recAccess.isNullOrBlank()) {
            _uiState.update {
                it.copy(authMode = AuthMode.FORGOT_PASSWORD, errorMessage = "Reset session expired. Request a new code.")
            }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            SupabaseService.updatePassword(newPassword = newPassword, bearerTokenOverride = recAccess)
                .onSuccess { updatedUser ->
                    val resolvedUser: AuthUserPayload? = updatedUser
                        ?: SupabaseService.getCurrentUser(bearerTokenOverride = recAccess).getOrNull()
                    val email = resolvedUser?.email?.ifBlank { null } ?: _uiState.value.pendingOtpEmail
                    val uid = resolvedUser?.id?.ifBlank { null }
                        ?: SecureStorage.sha256Hex(email.lowercase()).take(16)
                    val fullName = resolvedUser?.fullName?.ifBlank { null }
                        ?: email.substringBefore("@").replaceFirstChar { it.uppercase() }
                    val phone = resolvedUser?.phone.orEmpty()

                    recoveryAccessToken = null
                    recoveryRefreshToken = null
                    secureStorage.saveSessionTokens(recAccess, recRefresh, uid, email)
                    bindUserDatabase(uid)
                    hydrateOrCreateProfile(uid, email, fullName, phone)
                    refreshRemoteData(uid)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isLoading = false, errorMessage = friendlyFailure(err, "Could not update password.")) }
                }
        }
    }

    fun changePasswordLoggedIn(newPassword: String, confirmPassword: String, onSuccess: () -> Unit) {
        if (newPassword.length < 6) {
            _uiState.update { it.copy(errorMessage = "Password must be at least 6 characters.") }
            return
        }
        if (newPassword != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Passwords do not match.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            SupabaseService.updatePassword(newPassword = newPassword)
                .onSuccess {
                    _uiState.update {
                        it.copy(isLoading = false, statusBanner = "Password updated successfully.")
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = friendlyFailure(err, "Could not update password."))
                    }
                }
        }
    }

    fun createPin(pin: String, confirmPin: String) {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            _uiState.update { it.copy(errorMessage = "PIN must be exactly 4 digits.") }
            return
        }
        if (pin != confirmPin) {
            _uiState.update { it.copy(errorMessage = "PIN confirmation does not match.") }
            return
        }
        val profile = _uiState.value.profile ?: return
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val hashed = PinHasher.hashPin(pin)
            SupabaseService.saveTransactionPinHash(profile.id, hashed)
                .onSuccess { savedHash ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            transactionPinHash = savedHash,
                            pinLoaded = true,
                            stage = AppStage.READY,
                            statusBanner = "4-digit Transaction PIN saved.",
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = friendlyFailure(err, "Could not save transaction PIN.")
                        )
                    }
                }
        }
    }

    fun unlockEntryPin(pin: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            _uiState.update { it.copy(errorMessage = "Enter your 4-digit PIN.") }
            return false
        }
        return if (verifyPin(pin)) {
            _uiState.update {
                it.copy(
                    stage = AppStage.READY,
                    isAppLocked = false,
                    errorMessage = null
                )
            }
            true
        } else {
            _uiState.update { it.copy(errorMessage = "Incorrect Transaction PIN. Try again.") }
            false
        }
    }

    fun changePin(oldPin: String, newPin: String, confirmPin: String, onDone: () -> Unit) {
        val profile = _uiState.value.profile ?: return
        if (!verifyPin(oldPin)) {
            _uiState.update { it.copy(errorMessage = "Current PIN is incorrect.") }
            return
        }
        if (newPin.length != 4 || !newPin.all { it.isDigit() } || newPin != confirmPin) {
            _uiState.update { it.copy(errorMessage = "New 4-digit PINs must match.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val hashed = PinHasher.hashPin(newPin)
            SupabaseService.saveTransactionPinHash(profile.id, hashed)
                .onSuccess { savedHash ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            transactionPinHash = savedHash,
                            pinLoaded = true,
                            infoMessage = "Transaction PIN updated.",
                            errorMessage = null
                        )
                    }
                    onDone()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = friendlyFailure(err, "Could not update transaction PIN.")
                        )
                    }
                }
        }
    }

    fun verifyPin(pin: String): Boolean {
        return PinHasher.verifyPin(pin, _uiState.value.transactionPinHash)
    }

    fun createPinForAppLock(
        pin: String,
        confirmPin: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (pin.length != 4 || !pin.all { it.isDigit() }) {
            onError("PIN must be exactly 4 digits.")
            return
        }
        if (pin != confirmPin) {
            onError("PIN confirmation does not match.")
            return
        }
        val profile = _uiState.value.profile
        if (profile == null) {
            onError("Session expired. Please sign in again.")
            return
        }
        if (!NetworkUtils.isOnline(getApplication())) {
            onError(NetworkUtils.OFFLINE_MESSAGE)
            return
        }
        viewModelScope.launch {
            val hashed = PinHasher.hashPin(pin)
            SupabaseService.saveTransactionPinHash(profile.id, hashed)
                .onSuccess { savedHash ->
                    _uiState.update {
                        it.copy(
                            transactionPinHash = savedHash,
                            pinLoaded = true,
                            infoMessage = "4-digit Transaction PIN saved.",
                            errorMessage = null
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    onError(friendlyFailure(err, "Could not save transaction PIN."))
                }
        }
    }

    fun setAppLockMode(mode: AppLockMode) {
        val uid = _uiState.value.profile?.id ?: return
        viewModelScope.launch(Dispatchers.IO) {
            secureStorage.setAppLockMode(uid, mode)
        }
        _uiState.update {
            it.copy(
                appLockMode = mode,
                isAppLocked = if (mode == AppLockMode.OFF) false else it.isAppLocked,
                appLockError = null,
                appLockInfo = null,
                infoMessage = when (mode) {
                    AppLockMode.OFF -> "App Lock turned off."
                    AppLockMode.PIN -> "App Lock set to PIN."
                    AppLockMode.BIOMETRIC -> "App Lock set to Fingerprint / Face."
                }
            )
        }
    }

    fun clearAppLockMessages() {
        _uiState.update { it.copy(appLockError = null, appLockInfo = null) }
    }

    fun verifyPinWithLockout(pin: String): Boolean {
        val current = _uiState.value
        val uid = current.profile?.id ?: return false
        val now = System.currentTimeMillis()
        var attempts = current.appLockFailedAttempts
        var lockedUntil = current.appLockLockedUntilMs

        if (lockedUntil > 0L && now >= lockedUntil) {
            attempts = 0
            lockedUntil = 0L
            viewModelScope.launch(Dispatchers.IO) { secureStorage.clearAppLockLockout(uid) }
        }
        if (lockedUntil > now) {
            _uiState.update {
                it.copy(
                    appLockFailedAttempts = attempts,
                    appLockLockedUntilMs = lockedUntil,
                    appLockError = null
                )
            }
            return false
        }
        if (verifyPin(pin)) {
            viewModelScope.launch(Dispatchers.IO) { secureStorage.clearAppLockLockout(uid) }
            _uiState.update {
                it.copy(
                    appLockFailedAttempts = 0,
                    appLockLockedUntilMs = 0L,
                    appLockError = null
                )
            }
            return true
        }
        val nextAttempts = attempts + 1
        return if (nextAttempts >= SecureStorage.APP_LOCK_MAX_ATTEMPTS) {
            val nextLockedUntil = now + SecureStorage.APP_LOCK_LOCKOUT_MS
            viewModelScope.launch(Dispatchers.IO) {
                secureStorage.saveAppLockLockout(uid, nextAttempts, nextLockedUntil)
            }
            _uiState.update {
                it.copy(
                    appLockFailedAttempts = nextAttempts,
                    appLockLockedUntilMs = nextLockedUntil,
                    appLockError = null,
                    appLockInfo = null
                )
            }
            false
        } else {
            val remaining = SecureStorage.APP_LOCK_MAX_ATTEMPTS - nextAttempts
            viewModelScope.launch(Dispatchers.IO) {
                secureStorage.saveAppLockLockout(uid, nextAttempts, 0L)
            }
            _uiState.update {
                it.copy(
                    appLockFailedAttempts = nextAttempts,
                    appLockLockedUntilMs = 0L,
                    appLockError = "Incorrect PIN. $remaining attempt${if (remaining == 1) "" else "s"} remaining.",
                    appLockInfo = null
                )
            }
            false
        }
    }

    fun lockAppNow() {
        val current = _uiState.value
        if (current.appLockMode == AppLockMode.OFF) {
            _uiState.update { it.copy(errorMessage = "Turn on App Lock first") }
            return
        }
        if (!current.hasTransactionPin) {
            _uiState.update { it.copy(errorMessage = "Create a 4-digit PIN first to lock the app.") }
            return
        }
        backgroundedAtElapsedMs = 0L
        _uiState.update {
            it.copy(
                isAppLocked = true,
                appLockError = null,
                appLockInfo = null
            )
        }
    }

    fun unlockWithPin(pin: String): Boolean {
        return if (verifyPinWithLockout(pin)) {
            backgroundedAtElapsedMs = 0L
            _uiState.update {
                it.copy(
                    isAppLocked = false,
                    appLockError = null,
                    appLockInfo = null,
                    errorMessage = null
                )
            }
            true
        } else {
            false
        }
    }

    fun unlockWithBiometric() {
        val current = _uiState.value
        val now = System.currentTimeMillis()
        if (current.appLockLockedUntilMs > now) return
        backgroundedAtElapsedMs = 0L
        _uiState.update {
            it.copy(
                isAppLocked = false,
                appLockError = null,
                appLockInfo = null,
                errorMessage = null
            )
        }
    }

    fun openForgotPin(onSuccess: () -> Unit = {}) {
        forgotPinOnSuccess = onSuccess
        forgotPinEmail = ""
        val now = System.currentTimeMillis()
        if (forgotPinLockedUntilMs > 0L && now >= forgotPinLockedUntilMs) {
            forgotPinLockedUntilMs = 0L
            forgotPinFailedAttempts = 0
        }
        _forgotPinState.value = ForgotPinUiState(
            isVisible = true,
            step = ForgotPinStep.SEND_CODE,
            maskedEmail = "",
            isLoadingEmail = true,
            isBusy = false,
            errorMessage = null,
            infoMessage = null,
            resendAvailableAtMs = forgotPinResendAvailableAtMs,
            lockedUntilMs = forgotPinLockedUntilMs,
            failedAttempts = forgotPinFailedAttempts,
            codeVerifiedForReset = false
        )
        viewModelScope.launch {
            if (!NetworkUtils.isOnline(getApplication())) {
                _forgotPinState.update {
                    it.copy(
                        isLoadingEmail = false,
                        errorMessage = "You appear to be offline. Connect to the internet and try again."
                    )
                }
                return@launch
            }
            SupabaseService.getCurrentUser()
                .onSuccess { authUser ->
                    val email = authUser.email?.trim().orEmpty()
                    if (email.isBlank()) {
                        _forgotPinState.update {
                            it.copy(
                                isLoadingEmail = false,
                                errorMessage = "No email address found on your account. Please sign in again."
                            )
                        }
                    } else {
                        forgotPinEmail = email
                        _forgotPinState.update {
                            it.copy(
                                isLoadingEmail = false,
                                maskedEmail = maskEmailAddress(email),
                                errorMessage = null
                            )
                        }
                    }
                }
                .onFailure { err ->
                    _forgotPinState.update {
                        it.copy(
                            isLoadingEmail = false,
                            errorMessage = friendlyFailure(err, "Could not load your account email.")
                        )
                    }
                }
        }
    }

    fun dismissForgotPin() {
        forgotPinEmail = ""
        forgotPinOnSuccess = null
        _forgotPinState.value = ForgotPinUiState(
            isVisible = false,
            resendAvailableAtMs = forgotPinResendAvailableAtMs,
            lockedUntilMs = forgotPinLockedUntilMs,
            failedAttempts = forgotPinFailedAttempts,
            codeVerifiedForReset = false
        )
    }

    fun clearForgotPinError() {
        _forgotPinState.update { if (it.errorMessage != null) it.copy(errorMessage = null) else it }
    }

    fun sendForgotPinCode() {
        val now = System.currentTimeMillis()
        if (forgotPinLockedUntilMs > now) {
            _forgotPinState.update { it.copy(lockedUntilMs = forgotPinLockedUntilMs) }
            return
        }
        if (forgotPinResendAvailableAtMs > now) {
            _forgotPinState.update { it.copy(resendAvailableAtMs = forgotPinResendAvailableAtMs) }
            return
        }
        val email = forgotPinEmail.trim()
        if (email.isBlank()) {
            _forgotPinState.update { it.copy(errorMessage = "Account email is unavailable. Close and try again.") }
            return
        }
        if (!NetworkUtils.isOnline(getApplication())) {
            _forgotPinState.update { it.copy(errorMessage = "You appear to be offline. Connect to the internet and try again.") }
            return
        }
        viewModelScope.launch {
            _forgotPinState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            SupabaseService.sendEmailOtp(email)
                .onSuccess {
                    val cooldownUntil = System.currentTimeMillis() + 60_000L
                    forgotPinResendAvailableAtMs = cooldownUntil
                    _forgotPinState.update {
                        it.copy(
                            isBusy = false,
                            step = ForgotPinStep.VERIFY_CODE,
                            resendAvailableAtMs = cooldownUntil,
                            infoMessage = "Verification code sent to ${it.maskedEmail}.",
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _forgotPinState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = friendlyFailure(err, "Could not send verification code. Please try again.")
                        )
                    }
                }
        }
    }

    fun resendForgotPinCode() {
        sendForgotPinCode()
    }

    fun verifyForgotPinCode(rawCode: String) {
        val now = System.currentTimeMillis()
        if (forgotPinLockedUntilMs > now) {
            _forgotPinState.update { it.copy(lockedUntilMs = forgotPinLockedUntilMs, errorMessage = null) }
            return
        } else if (forgotPinLockedUntilMs > 0L) {
            forgotPinLockedUntilMs = 0L
            forgotPinFailedAttempts = 0
        }
        val cleanCode = rawCode.filter(Char::isDigit)
        if (cleanCode.length < 6) {
            _forgotPinState.update { it.copy(errorMessage = "Enter the full verification code.") }
            return
        }
        val email = forgotPinEmail.trim()
        if (email.isBlank()) {
            _forgotPinState.update { it.copy(errorMessage = "Account email is unavailable. Close and try again.") }
            return
        }
        if (!NetworkUtils.isOnline(getApplication())) {
            _forgotPinState.update { it.copy(errorMessage = "You appear to be offline. Connect to the internet and try again.") }
            return
        }
        viewModelScope.launch {
            _forgotPinState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            // Verify with type "email" and deliberately discard returned session tokens
            // so the user's active session and screen remain completely untouched.
            SupabaseService.verifyOtp(type = "email", email = email, token = cleanCode)
                .onSuccess {
                    if (!_forgotPinState.value.isVisible) return@onSuccess
                    forgotPinFailedAttempts = 0
                    forgotPinLockedUntilMs = 0L
                    _forgotPinState.update {
                        it.copy(
                            isBusy = false,
                            step = ForgotPinStep.SET_NEW_PIN,
                            codeVerifiedForReset = true,
                            failedAttempts = 0,
                            lockedUntilMs = 0L,
                            errorMessage = null,
                            infoMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    val gwErr = err as? GatewayException
                    val isWrongCodeError = gwErr != null && gwErr.statusCode in setOf(400, 401, 403, 422)
                    if (isWrongCodeError) {
                        forgotPinFailedAttempts += 1
                        if (forgotPinFailedAttempts >= 5) {
                            val lockUntil = System.currentTimeMillis() + 15 * 60_000L
                            forgotPinLockedUntilMs = lockUntil
                            _forgotPinState.update {
                                it.copy(
                                    isBusy = false,
                                    failedAttempts = forgotPinFailedAttempts,
                                    lockedUntilMs = lockUntil,
                                    errorMessage = null,
                                    infoMessage = null
                                )
                            }
                        } else {
                            _forgotPinState.update {
                                it.copy(
                                    isBusy = false,
                                    failedAttempts = forgotPinFailedAttempts,
                                    errorMessage = "Incorrect code",
                                    infoMessage = null
                                )
                            }
                        }
                    } else {
                        _forgotPinState.update {
                            it.copy(
                                isBusy = false,
                                errorMessage = friendlyFailure(err, "Could not verify code. Please try again.")
                            )
                        }
                    }
                }
        }
    }

    fun saveResetTransactionPin(newPin: String, confirmPin: String) {
        val currentForgot = _forgotPinState.value
        if (!currentForgot.isVisible || !currentForgot.codeVerifiedForReset || currentForgot.step != ForgotPinStep.SET_NEW_PIN) {
            _forgotPinState.update {
                it.copy(errorMessage = "Verify the email code before setting a new PIN.")
            }
            return
        }
        if (newPin.length != 4 || !newPin.all(Char::isDigit)) {
            _forgotPinState.update { it.copy(errorMessage = "New PIN must be exactly 4 digits.") }
            return
        }
        if (newPin != confirmPin) {
            _forgotPinState.update { it.copy(errorMessage = "PIN confirmation does not match.") }
            return
        }
        val profile = _uiState.value.profile
        if (profile == null) {
            _forgotPinState.update { it.copy(errorMessage = "Session expired. Please sign in again.") }
            return
        }
        if (!NetworkUtils.isOnline(getApplication())) {
            _forgotPinState.update { it.copy(errorMessage = "You appear to be offline. Connect to the internet and try again.") }
            return
        }
        viewModelScope.launch {
            _forgotPinState.update { it.copy(isBusy = true, errorMessage = null, infoMessage = null) }
            val hashed = PinHasher.hashPin(newPin)
            SupabaseService.saveTransactionPinHash(profile.id, hashed)
                .onSuccess { savedHash ->
                    val onSuccess = forgotPinOnSuccess
                    forgotPinOnSuccess = null
                    forgotPinEmail = ""
                    forgotPinFailedAttempts = 0
                    forgotPinLockedUntilMs = 0L
                    _forgotPinState.value = ForgotPinUiState(
                        isVisible = false,
                        resendAvailableAtMs = forgotPinResendAvailableAtMs,
                        lockedUntilMs = 0L,
                        failedAttempts = 0,
                        codeVerifiedForReset = false
                    )
                    viewModelScope.launch(Dispatchers.IO) {
                        secureStorage.clearAppLockLockout(profile.id)
                    }
                    _uiState.update {
                        it.copy(
                            transactionPinHash = savedHash,
                            pinLoaded = true,
                            appLockFailedAttempts = 0,
                            appLockLockedUntilMs = 0L,
                            appLockError = null,
                            appLockInfo = "PIN reset successfully",
                            infoMessage = "PIN reset successfully",
                            errorMessage = null
                        )
                    }
                    onSuccess?.invoke()
                }
                .onFailure { err ->
                    _forgotPinState.update {
                        it.copy(
                            isBusy = false,
                            errorMessage = friendlyFailure(err, "Could not save new Transaction PIN.")
                        )
                    }
                }
        }
    }

    fun syncLivePrices(silent: Boolean = false) {
        if (!NetworkUtils.isOnline(getApplication())) {
            _uiState.update {
                it.copy(
                    isSyncingPrices = false,
                    pricesLoadedOnce = true,
                    dataPlans = emptyList(),
                    cablePlans = emptyList(),
                    examProducts = emptyList(),
                    airtimeRates = emptyList(),
                    electricityRates = emptyList(),
                    priceSyncError = NetworkUtils.OFFLINE_MESSAGE,
                    lastPriceSyncLabel = "Offline — tap retry",
                    errorMessage = if (silent) it.errorMessage else NetworkUtils.OFFLINE_MESSAGE
                )
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSyncingPrices = true,
                    priceSyncError = null,
                    lastPriceSyncLabel = "Loading live prices..."
                )
            }
            SupabaseService.fetchLiveVtuPrices().onSuccess { rows ->
                val mappedData = rows
                    .filter { it.serviceType.equals("data", true) && it.price != null && !it.plan.isNullOrBlank() }
                    .map { row ->
                        val netSource = row.network.ifBlank { row.serviceId }
                        val net = ProviderCatalog.normalizeNetworkCode(netSource)
                        val cat = ProviderCatalog.inferDataCategory(row.serviceId, row.category.ifBlank { null })
                        DataPlan(
                            id = row.id,
                            serviceId = row.serviceId,
                            plan = row.plan!!,
                            network = net,
                            category = cat,
                            sizeLabel = row.sizeLabel.ifBlank { row.name ?: row.plan },
                            validity = row.validity.ifBlank { "Live plan" },
                            price = row.price!!,
                            cashbackPercent = row.cashbackPercent ?: 0.0
                        )
                    }

                val mappedCable = rows
                    .filter {
                        (it.serviceType.equals("cable", true) || it.serviceType.equals("cable_tv", true)) &&
                            it.price != null && !it.plan.isNullOrBlank()
                    }
                    .map { row ->
                        val prov = ProviderCatalog.normalizeCableProvider(row.network.ifBlank { row.serviceId })
                        CablePlan(
                            id = row.id,
                            serviceId = row.serviceId,
                            plan = row.plan!!,
                            provider = prov,
                            name = row.name ?: row.sizeLabel.ifBlank { row.plan },
                            price = row.price!!,
                            cashbackPercent = row.cashbackPercent ?: 0.0
                        )
                    }

                val mappedExams = rows
                    .filter {
                        it.serviceType.equals("education", true) &&
                            it.price != null
                    }
                    .map { row ->
                        val code = ProviderCatalog.normalizeExamCode(row.serviceId.ifBlank { row.network.ifBlank { row.plan.orEmpty() } })
                        val planCode = row.plan?.takeIf { it.isNotBlank() } ?: row.serviceId
                        ExamProduct(
                            id = row.id,
                            serviceId = row.serviceId,
                            plan = planCode,
                            code = code,
                            name = row.name ?: row.sizeLabel.ifBlank { code },
                            description = row.description.ifBlank { "Instant exam PIN" },
                            price = row.price!!,
                            cashbackPercent = row.cashbackPercent ?: 0.0
                        )
                    }

                val mappedAirtime = rows
                    .filter { it.serviceType.equals("airtime", true) }
                    .map { row ->
                        VariableServiceRate(
                            id = row.id,
                            serviceType = "airtime",
                            serviceId = row.serviceId.trim(),
                            provider = row.network.ifBlank { row.serviceId }.trim(),
                            cashbackPercent = row.cashbackPercent,
                            minAmount = row.minAmount
                        )
                    }

                val mappedElectricity = rows
                    .filter { it.serviceType.equals("electricity", true) }
                    .map { row ->
                        VariableServiceRate(
                            id = row.id,
                            serviceType = "electricity",
                            serviceId = row.serviceId.trim(),
                            provider = if (row.network.isNotBlank() || row.serviceId.isNotBlank()) {
                                ProviderCatalog.normalizeDiscoCode(row.network.ifBlank { row.serviceId })
                            } else "",
                            cashbackPercent = row.cashbackPercent,
                            minAmount = row.minAmount
                        )
                    }

                val totalPlans = mappedData.size + mappedCable.size + mappedExams.size
                val ts = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                _uiState.update {
                    it.copy(
                        isSyncingPrices = false,
                        pricesLoadedOnce = true,
                        priceSyncError = null,
                        dataPlans = mappedData,
                        cablePlans = mappedCable,
                        examProducts = mappedExams,
                        airtimeRates = mappedAirtime,
                        electricityRates = mappedElectricity,
                        transactions = enrichTransactionsWithCatalog(
                            it.transactions,
                            mappedData,
                            mappedCable,
                            mappedExams
                        ),
                        activeReceipt = it.activeReceipt?.let { rx ->
                            enrichTransactionWithCatalog(rx, mappedData, mappedCable, mappedExams)
                        },
                        lastPriceSyncLabel = "Live prices updated $ts ($totalPlans plans)"
                    )
                }
            }.onFailure { err ->
                val isNetErr = NetworkUtils.isNetworkException(err) || !NetworkUtils.isOnline(getApplication())
                val msg = if (isNetErr) NetworkUtils.OFFLINE_MESSAGE else friendlyFailure(err, "Could not load live prices. Please retry.")
                _uiState.update {
                    it.copy(
                        isSyncingPrices = false,
                        pricesLoadedOnce = true,
                        dataPlans = emptyList(),
                        cablePlans = emptyList(),
                        examProducts = emptyList(),
                        airtimeRates = emptyList(),
                        electricityRates = emptyList(),
                        priceSyncError = msg,
                        lastPriceSyncLabel = if (isNetErr) "No network connection" else "Failed to load live prices",
                        errorMessage = if (silent) it.errorMessage else msg
                    )
                }
            }
        }
    }

    private fun normalizeVtuNetwork(raw: String): String = when (raw.trim().lowercase()) {
        "mtn" -> "mtn"
        "airtel" -> "airtel"
        "glo" -> "glo"
        "9mobile", "etisalat" -> "9mobile"
        else -> raw.trim().lowercase()
    }

    private fun normalizeDiscoServiceId(raw: String): String {
        val clean = raw.trim().lowercase()
        if (clean.contains("-electric")) return clean
        return when (clean) {
            "ikedc", "ikeja" -> "ikeja-electric"
            "ekedc", "eko" -> "eko-electric"
            "aedc", "abuja" -> "abuja-electric"
            "ibedc", "ibadan" -> "ibadan-electric"
            "eedc", "enugu" -> "enugu-electric"
            "phed", "port harcourt", "portharcourt" -> "portharcourt-electric"
            "kedco", "kano" -> "kano-electric"
            "kaedco", "kaduna" -> "kaduna-electric"
            "jed", "jos" -> "jos-electric"
            "bedc", "benin" -> "benin-electric"
            else -> clean
        }
    }

    suspend fun verifyMeter(disco: String, serviceId: String?, meterNumber: String): Result<String> {
        if (!SupabaseService.isLiveConfigured) {
            return Result.success("$disco Customer (${meterNumber.takeLast(4)})")
        }
        if (!NetworkUtils.isOnline(getApplication())) {
            return Result.failure(IllegalStateException(NetworkUtils.OFFLINE_MESSAGE))
        }
        val sid = normalizeDiscoServiceId(serviceId?.takeIf { it.isNotBlank() } ?: disco)
        return SupabaseService.verifyVtuCustomer(
            service = "electricity_verify",
            serviceId = sid,
            customerId = meterNumber
        )
    }

    suspend fun verifySmartcard(provider: String, smartcard: String): Result<String> {
        if (!SupabaseService.isLiveConfigured) {
            return Result.success("$provider Subscriber (${smartcard.takeLast(4)})")
        }
        if (!NetworkUtils.isOnline(getApplication())) {
            return Result.failure(IllegalStateException(NetworkUtils.OFFLINE_MESSAGE))
        }
        return SupabaseService.verifyVtuCustomer(
            service = "cable_verify",
            serviceId = provider.trim().lowercase(),
            customerId = smartcard
        )
    }

    fun executePurchase(
        serviceType: String,
        provider: String,
        recipient: String,
        amount: Double,
        title: String,
        serviceId: String? = null,
        planCode: String? = null,
        quantity: Int? = null,
        meterType: String? = null,
        customerName: String? = null,
        cashbackRate: Double = 0.0,
        onComplete: () -> Unit = {}
    ) {
        val profile = _uiState.value.profile ?: return
        val normalizedType = serviceType.lowercase()
        val mappedService = when (normalizedType) {
            "airtime" -> "airtime"
            "data" -> "data"
            "cable", "cable_tv" -> "cable"
            "electricity" -> "electricity"
            "education", "exam_pin" -> "exam_pin"
            else -> ""
        }
        if (mappedService.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Something went wrong, please try again") }
            return
        }
        if (amount <= 0.0) {
            _uiState.update { it.copy(errorMessage = "Enter a valid amount.") }
            return
        }
        if (normalizedType == "airtime") {
            val minAmt = _uiState.value.airtimeRateFor(provider)?.minAmount
            if (minAmt != null && amount < minAmt) {
                _uiState.update {
                    it.copy(errorMessage = "Minimum airtime amount for $provider is ${PhoneUtils.formatNaira(minAmt)}.")
                }
                return
            }
        }
        if (normalizedType == "electricity" && amount < 500.0) {
            _uiState.update { it.copy(errorMessage = "Minimum electricity amount is ₦500.") }
            return
        }
        if (profile.walletBalance < amount) {
            _uiState.update { it.copy(errorMessage = "Insufficient wallet balance. Fund your wallet first.") }
            return
        }

        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isPurchasingVtu = true, errorMessage = null) }
            try {
            val reference = "DRD-${System.currentTimeMillis()}-${(100..999).random()}"
            val cashbackPreview = ProviderCatalog.calculateCashbackFloor(amount, cashbackRate * 100.0)
            val tokenOrDetails = when (serviceType.uppercase()) {
                "ELECTRICITY" -> "Electricity token delivered via Dr Data"
                "EDUCATION" -> "Exam PIN delivered via Dr Data"
                "CABLE_TV" -> "Bouquet renewed for smartcard $recipient"
                else -> "Delivered instantly via Dr Data"
            }

            if (SupabaseService.isLiveConfigured) {
                val payload = buildJsonObject {
                    put("service", mappedService)
                    when (mappedService) {
                        "airtime" -> {
                            put("network", normalizeVtuNetwork(provider))
                            put("phone", recipient.trim())
                            if (amount % 1.0 == 0.0) put("amount", amount.toLong()) else put("amount", amount)
                        }
                        "data" -> {
                            val cleanSid = serviceId?.trim()?.lowercase().orEmpty()
                            if (cleanSid.isNotBlank()) {
                                put("service_id", cleanSid)
                            } else {
                                put("network", normalizeVtuNetwork(provider))
                            }
                            put("plan_id", planCode?.trim().orEmpty())
                            put("phone", recipient.trim())
                        }
                        "cable" -> {
                            val cleanSid = serviceId?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                                ?: provider.trim().lowercase()
                            put("service_id", cleanSid)
                            put("plan_id", planCode?.trim().orEmpty())
                            put("customer_id", recipient.trim())
                        }
                        "electricity" -> {
                            val cleanSid = normalizeDiscoServiceId(serviceId?.takeIf { it.isNotBlank() } ?: provider)
                            val cleanMeterType = meterType?.trim()?.lowercase()
                                ?.takeIf { it == "prepaid" || it == "postpaid" }
                                ?: "prepaid"
                            put("service_id", cleanSid)
                            put("customer_id", recipient.trim())
                            put("meter_type", cleanMeterType)
                            if (amount % 1.0 == 0.0) put("amount", amount.toLong()) else put("amount", amount)
                        }
                        "exam_pin" -> {
                            val cleanSid = serviceId?.trim()?.lowercase()?.takeIf { it.isNotBlank() }
                                ?: provider.trim().lowercase()
                            val cleanPhone = if (recipient.all(Char::isDigit) && recipient.length >= 10) {
                                recipient.trim()
                            } else {
                                profile.phone.trim().ifBlank { recipient.trim() }
                            }
                            put("service_id", cleanSid)
                            put("quantity", (quantity ?: 1).coerceAtLeast(1))
                            put("phone", cleanPhone)
                        }
                    }
                    put("client_reference", reference)
                }
                val serviceCheck = (payload["service"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim().orEmpty()
                if (serviceCheck.isBlank()) {
                    _uiState.update {
                        it.copy(isLoading = false, isPurchasingVtu = false, errorMessage = "Something went wrong, please try again")
                    }
                    return@launch
                }
                val edgeResult = SupabaseService.invokeVtuEdgeFunction(payload)
                if (edgeResult.isFailure) {
                    val failureMsg = friendlyFailure(
                        edgeResult.exceptionOrNull(),
                        "Purchase failed. Please try again later."
                    ).replace(Regex("\\bundefined\\b", RegexOption.IGNORE_CASE), "").trim().let { msg ->
                        when {
                            msg.isBlank() -> "Purchase failed. Please try again later."
                            NetworkUtils.isNetworkException(edgeResult.exceptionOrNull()) -> msg
                            msg.lowercase().startsWith("purchase failed") -> msg
                            msg.equals("Something went wrong, please try again", true) -> msg
                            else -> "Purchase failed: $msg"
                        }
                    }
                    val rawFailedExtras = buildList {
                        if (!planCode.isNullOrBlank()) add("Plan" to planCode)
                        if (quantity != null && quantity > 0) add("Quantity" to quantity.toString())
                        if (!meterType.isNullOrBlank()) add("Meter Type" to meterType.replaceFirstChar { it.uppercase() })
                    }
                    val failedTx = enrichTransactionWithCatalog(
                        TransactionEntity(
                            id = UUID.randomUUID().toString(),
                            userId = profile.id,
                            reference = reference,
                            serviceType = serviceType,
                            provider = provider,
                            recipient = recipient,
                            amount = amount,
                            discountOrCashback = 0.0,
                            status = "FAILED",
                            timestamp = System.currentTimeMillis(),
                            tokenOrDetails = failureMsg,
                            customerName = customerName,
                            title = "$title Failed",
                            createdAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date()),
                            extraFields = rawFailedExtras
                        ),
                        _uiState.value.dataPlans,
                        _uiState.value.cablePlans,
                        _uiState.value.examProducts
                    )
                    refreshRemoteData(profile.id)
                    val latestProfile = withContext(Dispatchers.IO) {
                        activeDb?.userProfileDao()?.getProfile(profile.id)
                    } ?: profile
                    pushNotification(
                        title = "Purchase Failed",
                        body = "$title for $recipient could not be completed. Ref: $reference"
                    )
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isPurchasingVtu = false,
                            profile = latestProfile,
                            errorMessage = failureMsg,
                            statusBanner = "Purchase failed",
                            activeReceipt = failedTx
                        )
                    }
                    return@launch
                }
            } else {
                delay(500)
            }

            // Never add cashback to the balance locally — the server credits cashback and
            // refreshRemoteData pulls the authoritative balance from users.wallet_balance.
            val rawLocalExtras = buildList {
                if (!planCode.isNullOrBlank()) add("Plan" to planCode)
                if (quantity != null && quantity > 0) add("Quantity" to quantity.toString())
                if (!meterType.isNullOrBlank()) add("Meter Type" to meterType.replaceFirstChar { it.uppercase() })
            }
            val tx = enrichTransactionWithCatalog(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    userId = profile.id,
                    reference = reference,
                    serviceType = serviceType,
                    provider = provider,
                    recipient = recipient,
                    amount = amount,
                    discountOrCashback = cashbackPreview,
                    status = "SUCCESS",
                    timestamp = System.currentTimeMillis(),
                    tokenOrDetails = tokenOrDetails,
                    customerName = customerName,
                    title = title,
                    createdAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date()),
                    extraFields = rawLocalExtras
                ),
                _uiState.value.dataPlans,
                _uiState.value.cablePlans,
                _uiState.value.examProducts
            )
            val beneficiaryCategory = when (serviceType) {
                "AIRTIME", "DATA" -> "PHONE"
                "ELECTRICITY" -> "METER"
                "CABLE_TV" -> "SMARTCARD"
                "EDUCATION" -> "EXAM"
                else -> null
            }

            withContext(Dispatchers.IO) {
                if (beneficiaryCategory != null && recipient.isNotBlank()) {
                    activeDb?.beneficiaryDao()?.upsert(
                        BeneficiaryEntity(
                            id = "${beneficiaryCategory}_${provider}_${recipient}",
                            userId = profile.id,
                            category = beneficiaryCategory,
                            provider = provider,
                            identifier = recipient,
                            label = customerName?.ifBlank { recipient } ?: "$provider • $recipient",
                            lastUsedAt = System.currentTimeMillis()
                        )
                    )
                }
            }

            if (SupabaseService.isLiveConfigured) {
                // Reload balance and read-only transaction_history from public.users after every successful purchase.
                refreshRemoteData(profile.id)
            }
            val latestProfile = withContext(Dispatchers.IO) {
                activeDb?.userProfileDao()?.getProfile(profile.id)
            } ?: profile

            pushNotification(
                title = "$title Successful",
                body = "${PhoneUtils.formatNaira(amount)} sent to $recipient. Ref: $reference"
            )
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isPurchasingVtu = false,
                    profile = latestProfile,
                    activeReceipt = tx,
                    dailyApiCalls = it.dailyApiCalls + 1,
                    statusBanner = "$title completed successfully."
                )
            }
            onComplete()
            } finally {
                _uiState.update { it.copy(isPurchasingVtu = false, isLoading = false) }
            }
        }
    }

    fun createPermanentAccount(ninInput: String? = null) {
        val profile = _uiState.value.profile ?: return
        val cleanNin = ninInput?.filter(Char::isDigit).orEmpty()
        if (cleanNin.isNotEmpty() && cleanNin.length != 11) {
            _uiState.update {
                it.copy(
                    permanentAccountError = "NIN must be exactly 11 digits.",
                    errorMessage = "NIN must be exactly 11 digits."
                )
            }
            return
        }
        if (!requireOnline { msg ->
                _uiState.update {
                    it.copy(
                        isCreatingPermanentAccount = false,
                        permanentAccountError = msg,
                        errorMessage = msg
                    )
                }
            }
        ) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCreatingPermanentAccount = true,
                    permanentAccountError = null,
                    errorMessage = null
                )
            }
            val res = SupabaseService.invokeCreatePermanentAccount(
                email = profile.email,
                fullName = profile.fullName,
                phone = profile.phone,
                nin = cleanNin.ifBlank { null }
            )
            res.onFailure { err ->
                val msg = friendlyFailure(err, "Could not create permanent account.")
                _uiState.update {
                    it.copy(
                        isCreatingPermanentAccount = false,
                        permanentAccountError = msg,
                        errorMessage = msg
                    )
                }
            }.onSuccess { raw ->
                val parsed = SupabaseService.parseVirtualAccountResponse(
                    raw = raw,
                    fallbackName = "Dr Data / ${profile.fullName}",
                    isDynamic = false
                )
                // Always re-read public.users as the single source of truth (never set local flags).
                refreshRemoteData(profile.id)
                val latestState = _uiState.value
                val acctNum = latestState.permAccountNumber?.takeIf { it.isNotBlank() }
                    ?: parsed.accountNumber.takeIf { it.isNotBlank() }
                if (!acctNum.isNullOrBlank() && parsed.hasExplicitAccountName && parsed.accountName.isNotBlank()) {
                    withContext(Dispatchers.IO) {
                        secureStorage.savePermanentAccountName(profile.id, acctNum, parsed.accountName)
                    }
                }
                if (!acctNum.isNullOrBlank() && latestState.hasActivePermanentAccount) {
                    val bankLabel = latestState.permBankName?.takeIf { it.isNotBlank() }
                        ?: parsed.bankName.ifBlank { "Dedicated Virtual Account" }
                    val nameLabel = latestState.permAccountName?.takeIf { it.isNotBlank() }
                        ?: parsed.accountName.ifBlank { "Dr Data / ${profile.fullName}" }
                    pushNotification(
                        "Permanent Account Ready",
                        "Your dedicated account $acctNum ($bankLabel) is ready."
                    )
                    _uiState.update {
                        it.copy(
                            isCreatingPermanentAccount = false,
                            permanentAccountError = null,
                            permBankName = bankLabel,
                            permAccountName = nameLabel,
                            statusBanner = "Permanent account $acctNum created."
                        )
                    }
                } else if (!acctNum.isNullOrBlank()) {
                    _uiState.update {
                        it.copy(
                            isCreatingPermanentAccount = false,
                            permanentAccountError = null,
                            statusBanner = "Account request submitted. Refreshing status from server."
                        )
                    }
                } else {
                    val msg = parsed.errorMessage ?: "Server did not return a permanent account number."
                    _uiState.update {
                        it.copy(
                            isCreatingPermanentAccount = false,
                            permanentAccountError = msg,
                            errorMessage = msg
                        )
                    }
                }
            }
        }
    }

    fun generateDynamicAccount(amount: Double) {
        val profile = _uiState.value.profile ?: return
        if (amount < 100.0) {
            val msg = "Enter at least ₦100 to generate a dynamic funding account."
            _uiState.update { it.copy(dynamicAccountError = msg, errorMessage = msg) }
            return
        }
        if (profile.email.isBlank()) {
            val msg = "Your profile email is missing. Please sign in again."
            _uiState.update { it.copy(dynamicAccountError = msg, errorMessage = msg) }
            return
        }
        if (!requireOnline { msg ->
                _uiState.update {
                    it.copy(
                        isCreatingDynamicAccount = false,
                        dynamicAccountError = msg,
                        errorMessage = msg
                    )
                }
            }
        ) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isCreatingDynamicAccount = true,
                    dynamicAccountError = null,
                    errorMessage = null
                )
            }
            val res = SupabaseService.invokeCreateDynamicAccount(
                email = profile.email,
                amount = amount,
                name = profile.fullName,
                phone = profile.phone
            )
            res.onFailure { err ->
                val msg = friendlyFailure(err, "Could not create dynamic account.")
                _uiState.update {
                    it.copy(
                        isCreatingDynamicAccount = false,
                        dynamicAccountError = msg,
                        errorMessage = msg
                    )
                }
            }.onSuccess { raw ->
                val parsed = SupabaseService.parseVirtualAccountResponse(
                    raw = raw,
                    fallbackName = "Wallet topup",
                    isDynamic = true
                )
                if (parsed.accountNumber.isNotBlank()) {
                    val updated = profile.copy(
                        dynamicBankName = "Flutterwave MFB",
                        dynamicAccountNumber = parsed.accountNumber,
                        dynamicAccountName = "Wallet topup",
                        dynamicExpiresAt = parsed.expiresAt ?: "Expires in 30 minutes",
                        updatedAt = System.currentTimeMillis()
                    )
                    withContext(Dispatchers.IO) { activeDb?.userProfileDao()?.upsertProfile(updated) }
                    pushNotification(
                        "Dynamic Account Ready",
                        "Transfer ${PhoneUtils.formatNaira(amount)} to ${parsed.accountNumber} (Flutterwave MFB)."
                    )
                    _uiState.update {
                        it.copy(
                            isCreatingDynamicAccount = false,
                            dynamicAccountError = null,
                            profile = updated,
                            statusBanner = "One-time account ${parsed.accountNumber} generated."
                        )
                    }
                } else {
                    val msg = parsed.errorMessage ?: "Server did not return a dynamic account number."
                    _uiState.update {
                        it.copy(
                            isCreatingDynamicAccount = false,
                            dynamicAccountError = msg,
                            errorMessage = msg
                        )
                    }
                }
            }
        }
    }

    fun creditWalletPreview(amount: Double, source: String) {
        val profile = _uiState.value.profile ?: return
        if (amount <= 0) return
        viewModelScope.launch {
            val reference = "FND-${System.currentTimeMillis()}"
            val updated = profile.copy(
                walletBalance = profile.walletBalance + amount,
                updatedAt = System.currentTimeMillis()
            )
            val tx = TransactionEntity(
                id = UUID.randomUUID().toString(),
                userId = profile.id,
                reference = reference,
                serviceType = "WALLET_FUNDING",
                provider = source,
                recipient = _uiState.value.permAccountNumber ?: profile.email,
                amount = amount,
                status = "SUCCESS",
                timestamp = System.currentTimeMillis(),
                tokenOrDetails = "Wallet funding confirmed",
                title = "Wallet Funding",
                createdAt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date())
            )
            withContext(Dispatchers.IO) {
                activeDb?.userProfileDao()?.upsertProfile(updated)
            }
            pushNotification("Wallet Credited", "${PhoneUtils.formatNaira(amount)} added via $source.")
            _uiState.update {
                it.copy(
                    profile = updated,
                    showFundSheet = false,
                    activeReceipt = tx,
                    statusBanner = "Wallet credited with ${PhoneUtils.formatNaira(amount)}."
                )
            }
        }
    }

    fun updatePreference(
        biometricEnabled: Boolean? = null,
        appLockEnabled: Boolean? = null,
        notificationsEnabled: Boolean? = null
    ) {
        val profile = _uiState.value.profile ?: return
        val updated = profile.copy(
            biometricEnabled = biometricEnabled ?: profile.biometricEnabled,
            appLockEnabled = appLockEnabled ?: profile.appLockEnabled,
            notificationsEnabled = notificationsEnabled ?: profile.notificationsEnabled,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) {
            activeDb?.userProfileDao()?.upsertProfile(updated)
        }
        _uiState.update { it.copy(profile = updated) }
    }

    fun reportCameraError(message: String) {
        _uiState.update { it.copy(errorMessage = message, statusBanner = message) }
    }

    fun updateAvatarFromCameraUri(uri: Uri) {
        updateAvatarFromUri(uri, compressIfCamera = true)
    }

    fun updateAvatarFromUri(uri: Uri, compressIfCamera: Boolean = false) {
        val profile = _uiState.value.profile ?: return
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val resolver = getApplication<Application>().contentResolver
            val mimeType = if (compressIfCamera) {
                "image/jpeg"
            } else {
                resolver.getType(uri)?.trim()?.lowercase()
            }
            if (!compressIfCamera &&
                !mimeType.isNullOrBlank() &&
                mimeType !in setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
            ) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = "Please choose a JPG, PNG, or WEBP image.")
                }
                return@launch
            }

            val prepareOutcome = withContext(Dispatchers.IO) {
                try {
                    val maxAllowed = SupabaseService.AVATAR_MAX_BYTES
                    val stream = resolver.openInputStream(uri)
                        ?: return@withContext Triple<ByteArray?, SupabaseService.AvatarUploadSpec?, String?>(
                            null,
                            null,
                            "Could not open the selected image. Please try another file."
                        )
                    val rawBytes = stream.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(16 * 1024)
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxAllowed) {
                                return@withContext Triple<ByteArray?, SupabaseService.AvatarUploadSpec?, String?>(
                                    null,
                                    null,
                                    "Please choose a photo under 20 MB."
                                )
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray()
                    }
                    if (rawBytes.isEmpty()) {
                        return@withContext Triple<ByteArray?, SupabaseService.AvatarUploadSpec?, String?>(
                            null,
                            null,
                            "Could not read the selected image. Please try another file."
                        )
                    }

                    val spec = SupabaseService.resolveAvatarSpec(mimeType, rawBytes)
                        ?: return@withContext Triple<ByteArray?, SupabaseService.AvatarUploadSpec?, String?>(
                            null,
                            null,
                            "Please choose a JPG, PNG, or WEBP image."
                        )

                    val resized = resizeAvatarIfNeeded(rawBytes, spec)
                    if (resized.first == null) {
                        Triple(null, null, resized.second ?: "Could not process the selected image. Please try again.")
                    } else {
                        Triple(resized.first, spec, null)
                    }
                } catch (_: Throwable) {
                    Triple(null, null, "Unable to read the selected image. Please try again.")
                } finally {
                    if (compressIfCamera) {
                        runCatching {
                            val name = uri.lastPathSegment
                            if (!name.isNullOrBlank()) {
                                val f = File(File(getApplication<Application>().cacheDir, "avatars"), name)
                                if (f.exists()) f.delete()
                            }
                        }
                    }
                }
            }

            val uploadBytes = prepareOutcome.first
            val spec = prepareOutcome.second
            if (uploadBytes == null || spec == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = prepareOutcome.third ?: "Unable to read the selected image."
                    )
                }
                return@launch
            }

            val isUpdate = !profile.avatarUrl.isNullOrBlank()
            val uploadResult = SupabaseService.uploadAvatar(profile.id, uploadBytes, spec)
            if (uploadResult.isFailure) {
                val errMsg = uploadResult.exceptionOrNull()?.message
                    ?: "Could not upload profile picture. Please try again."
                _uiState.update { it.copy(isLoading = false, errorMessage = errMsg) }
                return@launch
            }

            val savedUrl = uploadResult.getOrThrow()
            val updated = profile.copy(avatarUrl = savedUrl, updatedAt = System.currentTimeMillis())
            withContext(Dispatchers.IO) { activeDb?.userProfileDao()?.upsertProfile(updated) }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    profile = updated,
                    infoMessage = if (isUpdate) "Profile picture updated." else "Profile picture added.",
                    statusBanner = if (isUpdate) "Profile picture updated." else "Profile picture added."
                )
            }
        }
    }

    /**
     * Resizes any avatar wider or taller than 1024 px down to 1024 px on its longest side,
     * preserving EXIF orientation (for JPEG) and keeping the original format at ~85% quality.
     */
    private fun resizeAvatarIfNeeded(
        raw: ByteArray,
        spec: SupabaseService.AvatarUploadSpec
    ): Pair<ByteArray?, String?> {
        val maxEdge = 1024
        val quality = 85

        val orientation = if (spec.ext == "jpg") {
            runCatching {
                ExifInterface(ByteArrayInputStream(raw)).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } else {
            ExifInterface.ORIENTATION_NORMAL
        }
        val needsRotation = orientation != ExifInterface.ORIENTATION_NORMAL &&
            orientation != ExifInterface.ORIENTATION_UNDEFINED

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return Pair(null, "Could not process the selected image. Please try another file.")
        }

        val needsResize = maxOf(bounds.outWidth, bounds.outHeight) > maxEdge
        if (!needsResize && !needsRotation) {
            return Pair(raw, null)
        }

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) {
            sample *= 2
        }

        val decoded = BitmapFactory.decodeByteArray(
            raw,
            0,
            raw.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return Pair(null, "Could not process the selected image. Please try another file.")

        var currentBitmap = if (needsRotation) {
            val matrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> preScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> preScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        postRotate(90f)
                        postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        postRotate(270f)
                        postScale(-1f, 1f)
                    }
                }
            }
            if (!matrix.isIdentity) {
                val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
                if (rotated !== decoded) decoded.recycle()
                rotated
            } else {
                decoded
            }
        } else {
            decoded
        }

        val maxDim = maxOf(currentBitmap.width, currentBitmap.height)
        if (maxDim > maxEdge) {
            val scale = maxEdge.toFloat() / maxDim.toFloat()
            val targetW = (currentBitmap.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (currentBitmap.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(currentBitmap, targetW, targetH, true)
            if (scaled !== currentBitmap) currentBitmap.recycle()
            currentBitmap = scaled
        }

        val compressFormat = when (spec.ext) {
            "png" -> Bitmap.CompressFormat.PNG
            "webp" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.JPEG
        }
        val compressQuality = if (spec.ext == "png") 100 else quality

        val out = ByteArrayOutputStream()
        val ok = currentBitmap.compress(compressFormat, compressQuality, out)
        currentBitmap.recycle()
        if (!ok) {
            return Pair(null, "Could not process the selected image. Please try again.")
        }
        val encoded = out.toByteArray()
        if (encoded.isEmpty()) {
            return Pair(null, "Could not process the selected image. Please try again.")
        }
        if (encoded.size > SupabaseService.AVATAR_MAX_BYTES) {
            return Pair(null, "Please choose a photo under 20 MB.")
        }
        return Pair(encoded, null)
    }

    fun removeAvatar() {
        val profile = _uiState.value.profile ?: return
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            val removeResult = SupabaseService.removeAvatar(profile.id)
            if (removeResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = removeResult.exceptionOrNull()?.message ?: "Could not remove profile picture."
                    )
                }
                return@launch
            }
            withContext(Dispatchers.IO) {
                getApplication<Application>().filesDir.listFiles { _, name ->
                    name.startsWith("avatar_${profile.id}")
                }?.forEach { it.delete() }
            }
            val updated = profile.copy(avatarUrl = null, updatedAt = System.currentTimeMillis())
            withContext(Dispatchers.IO) { activeDb?.userProfileDao()?.upsertProfile(updated) }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    profile = updated,
                    infoMessage = "Profile picture removed.",
                    statusBanner = "Profile picture removed."
                )
            }
        }
    }

    fun startAuthEmailChange(currentEmail: String, password: String, newEmail: String) {
        val cleanOld = currentEmail.trim().lowercase()
        val cleanNew = newEmail.trim().lowercase()
        if (!cleanOld.contains("@")) {
            _uiState.update { it.copy(authEmailError = "Enter your current email address.", errorMessage = "Enter your current email address.") }
            return
        }
        if (password.length < 6) {
            _uiState.update { it.copy(errorMessage = "Enter your password (min 6 characters) to confirm it's you.") }
            return
        }
        if (!cleanNew.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Enter a valid new email address.") }
            return
        }
        if (cleanNew == cleanOld) {
            _uiState.update { it.copy(errorMessage = "New email address must be different from your current email.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, authEmailError = null, infoMessage = null) }
            val exists = SupabaseService.checkEmailRegistered(cleanOld)
            if (exists == false) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        authEmailError = SupabaseService.EMAIL_NOT_REGISTERED_MSG,
                        errorMessage = SupabaseService.EMAIL_NOT_REGISTERED_MSG
                    )
                }
                return@launch
            }
            val signInRes = SupabaseService.signIn(cleanOld, password)
            if (signInRes.isFailure) {
                val err = signInRes.exceptionOrNull()
                val raw = err?.message.orEmpty()
                val lower = raw.lowercase()
                val status = (err as? GatewayException)?.statusCode
                val msg = when {
                    NetworkUtils.isNetworkException(err) -> NetworkUtils.OFFLINE_MESSAGE
                    status == 429 || lower.contains("rate") -> "Too many attempts. Please wait a moment and try again."
                    status in listOf(400, 401) || lower.contains("invalid") || lower.contains("credential") || lower.contains("password") ->
                        "Current email or password is incorrect."
                    else -> friendlyFailure(err, "Current email or password is incorrect.")
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = msg
                    )
                }
                return@launch
            }
            val tempToken = signInRes.getOrThrow().accessToken.orEmpty()
            if (tempToken.isBlank()) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Could not verify your account. Please try again.") }
                return@launch
            }
            SupabaseService.requestEmailChange(cleanNew, bearerTokenOverride = tempToken)
                .onSuccess {
                    // Replace and sign out any earlier temp session before storing the new in-memory one.
                    val previousToken = authEmailChangeToken
                    if (!previousToken.isNullOrBlank() && previousToken != tempToken) {
                        signOutTempEmailChangeSession(previousToken)
                    }
                    authEmailChangeToken = tempToken
                    authEmailChangeOldEmail = cleanOld
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            authMode = AuthMode.CHANGE_EMAIL_OTP,
                            pendingOtpEmail = cleanOld,
                            pendingNewEmail = cleanNew,
                            emailChangeRequiresBoth = true,
                            emailChangeOldVerified = false,
                            emailChangeNewVerified = false,
                            otpCountdownNonce = it.otpCountdownNonce + 1,
                            infoMessage = "Enter the verification codes sent to both $cleanOld and $cleanNew."
                        )
                    }
                }
                .onFailure { err ->
                    // Always sign out the temporary session if starting the email change fails.
                    signOutTempEmailChangeSession(tempToken)
                    val rawMsg = friendlyFailure(err, "Could not start email change.")
                    val lower = rawMsg.lowercase()
                    val status = (err as? GatewayException)?.statusCode
                    val isAlready = status == 409 ||
                        lower.contains("already") ||
                        lower.contains("registered") ||
                        lower.contains("exists") ||
                        lower.contains("in use") ||
                        lower.contains("duplicate") ||
                        lower.contains("taken")
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = if (isAlready) {
                                "That email address is already in use. Please enter a different email."
                            } else {
                                rawMsg
                            }
                        )
                    }
                }
        }
    }

    fun verifyAuthEmailChangeOtp(newEmailCode: String, oldEmailCode: String = "") {
        val state = _uiState.value
        val oldEmail = authEmailChangeOldEmail.ifBlank { state.pendingOtpEmail }
        val newEmail = state.pendingNewEmail
        val cleanNew = newEmailCode.filter(Char::isDigit)
        val cleanOld = oldEmailCode.filter(Char::isDigit)

        if (!state.emailChangeOldVerified && cleanOld.length !in 6..10) {
            _uiState.update { it.copy(errorMessage = "Enter the 6–10 digit code sent to $oldEmail.") }
            return
        }
        if (!state.emailChangeNewVerified && cleanNew.length !in 6..10) {
            _uiState.update { it.copy(errorMessage = "Enter the 6–10 digit code sent to $newEmail.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            var oldDone = state.emailChangeOldVerified
            var newDone = state.emailChangeNewVerified

            if (!oldDone) {
                val rOld = SupabaseService.verifyOtp(type = "email_change", email = oldEmail, token = cleanOld)
                if (rOld.isFailure) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailChangeOldVerified = false,
                            emailChangeNewVerified = newDone,
                            errorMessage = "Code for $oldEmail: ${friendlyFailure(rOld.exceptionOrNull(), "That code is incorrect or expired.")}"
                        )
                    }
                    return@launch
                }
                oldDone = true
            }

            if (!newDone) {
                val rNew = SupabaseService.verifyOtp(type = "email_change", email = newEmail, token = cleanNew)
                if (rNew.isFailure) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailChangeOldVerified = oldDone,
                            emailChangeNewVerified = false,
                            errorMessage = "Code for $newEmail: ${friendlyFailure(rNew.exceptionOrNull(), "That code is incorrect or expired.")}"
                        )
                    }
                    return@launch
                }
                newDone = true
            }

            val token = authEmailChangeToken
            val refreshedEmail = if (!token.isNullOrBlank()) {
                SupabaseService.getCurrentUser(bearerTokenOverride = token)
                    .getOrNull()
                    ?.email
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
            } else null

            if (refreshedEmail == null || !refreshedEmail.equals(newEmail, ignoreCase = true)) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        emailChangeOldVerified = oldDone,
                        emailChangeNewVerified = newDone,
                        errorMessage = if (refreshedEmail != null) {
                            "Email change is not confirmed yet (account still shows $refreshedEmail). Make sure both codes are verified or resend the codes."
                        } else {
                            "Could not confirm your updated email yet. Please check your connection and try again."
                        }
                    )
                }
                return@launch
            }

            authEmailChangeToken = null
            authEmailChangeOldEmail = ""
            signOutTempEmailChangeSession(token)

            _uiState.update {
                it.copy(
                    isLoading = false,
                    authMode = AuthMode.LOGIN,
                    pendingOtpEmail = refreshedEmail,
                    pendingNewEmail = "",
                    emailChangeRequiresBoth = false,
                    emailChangeOldVerified = false,
                    emailChangeNewVerified = false,
                    infoMessage = "Email updated to $refreshedEmail. Sign in with your new email."
                )
            }
        }
    }

    fun resendAuthEmailChangeOtp() {
        val state = _uiState.value
        val oldEmail = authEmailChangeOldEmail.ifBlank { state.pendingOtpEmail }
        val newEmail = state.pendingNewEmail
        val tempToken = authEmailChangeToken
        if (newEmail.isBlank() || !requireOnline()) return
        if (tempToken.isNullOrBlank()) {
            _uiState.update {
                it.copy(errorMessage = "Your temporary session expired. Go back and enter your password again.")
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            SupabaseService.requestEmailChange(newEmail, bearerTokenOverride = tempToken)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailChangeRequiresBoth = true,
                            emailChangeOldVerified = false,
                            emailChangeNewVerified = false,
                            otpCountdownNonce = it.otpCountdownNonce + 1,
                            infoMessage = "New verification codes were sent to both $oldEmail and $newEmail."
                        )
                    }
                }
                .onFailure { err ->
                    val rawMsg = friendlyFailure(err, "Could not resend codes.")
                    val lower = rawMsg.lowercase()
                    val status = (err as? GatewayException)?.statusCode
                    val msg = when {
                        status == 401 -> "Your temporary session expired. Go back and enter your password again."
                        status == 429 || lower.contains("rate") -> "Too many requests. Please wait a moment before resending codes."
                        status == 409 || lower.contains("already") || lower.contains("registered") || lower.contains("exists") || lower.contains("in use") ->
                            "That email address is already in use. Please enter a different email."
                        else -> rawMsg
                    }
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = msg)
                    }
                }
        }
    }

    fun startEmailChange(newEmail: String) {
        val clean = newEmail.trim()
        val currentEmail = _uiState.value.profile?.email.orEmpty()
        if (!clean.contains("@")) {
            _uiState.update { it.copy(emailChangeError = "Enter a valid email address.") }
            return
        }
        if (clean.equals(currentEmail, ignoreCase = true)) {
            _uiState.update { it.copy(emailChangeError = "Enter a different email address.") }
            return
        }
        if (!requireOnline { msg ->
                _uiState.update { it.copy(isLoading = false, emailChangeError = msg, errorMessage = msg) }
            }
        ) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, emailChangeError = null, emailChangeInfo = null) }
            SupabaseService.requestEmailChange(clean)
                .onSuccess { respUser ->
                    val msg = respUser?.emailChangeMessage.orEmpty().lowercase()
                    val requiresBoth = msg.contains("both") || msg.contains("each") || msg.contains("two")
                    // Keep showing the OLD email until confirmed!
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailChangeModalOpen = true,
                            pendingNewEmail = clean,
                            emailChangeRequiresBoth = requiresBoth,
                            emailChangeOldVerified = false,
                            emailChangeNewVerified = false,
                            emailChangeCountdownNonce = it.emailChangeCountdownNonce + 1,
                            emailChangeInfo = if (requiresBoth) {
                                "Enter the codes sent to both $currentEmail and $clean."
                            } else {
                                "Enter the verification code sent to $clean."
                            }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, emailChangeError = friendlyFailure(err, "Could not start email change."))
                    }
                }
        }
    }

    fun setEmailChangeRequiresBoth(both: Boolean) {
        _uiState.update { it.copy(emailChangeRequiresBoth = both, emailChangeError = null) }
    }

    fun verifyEmailChangeOtp(newEmailCode: String, oldEmailCode: String = "") {
        val state = _uiState.value
        val profile = state.profile ?: return
        val newEmail = state.pendingNewEmail
        val oldEmail = profile.email
        val cleanNewCode = newEmailCode.filter(Char::isDigit)
        val cleanOldCode = oldEmailCode.filter(Char::isDigit)

        if (state.emailChangeRequiresBoth) {
            if (!state.emailChangeOldVerified && cleanOldCode.length !in 6..10) {
                _uiState.update { it.copy(emailChangeError = "Enter the 6–10 digit code sent to $oldEmail.") }
                return
            }
            if (!state.emailChangeNewVerified && cleanNewCode.length !in 6..10) {
                _uiState.update { it.copy(emailChangeError = "Enter the 6–10 digit code sent to $newEmail.") }
                return
            }
        } else if (cleanNewCode.length !in 6..10) {
            _uiState.update { it.copy(emailChangeError = "Enter a 6 to 10 digit code.") }
            return
        }

        if (!requireOnline { msg ->
                _uiState.update { it.copy(isLoading = false, emailChangeError = msg) }
            }
        ) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, emailChangeError = null, emailChangeInfo = null) }

            var oldDone = state.emailChangeOldVerified
            var newDone = state.emailChangeNewVerified

            if (state.emailChangeRequiresBoth && !oldDone) {
                val rOld = SupabaseService.verifyOtp(type = "email_change", email = oldEmail, token = cleanOldCode)
                if (rOld.isFailure) {
                    val err = rOld.exceptionOrNull()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailChangeError = if (NetworkUtils.isNetworkException(err)) {
                                NetworkUtils.OFFLINE_MESSAGE
                            } else {
                                "Old email code: ${err?.message ?: "Incorrect or expired code."}"
                            }
                        )
                    }
                    return@launch
                }
                oldDone = true
            }

            if (!newDone) {
                val rNew = SupabaseService.verifyOtp(type = "email_change", email = newEmail, token = cleanNewCode)
                if (rNew.isFailure) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailChangeOldVerified = oldDone,
                            emailChangeError = friendlyFailure(rNew.exceptionOrNull(), "Incorrect or expired code.")
                        )
                    }
                    return@launch
                }
                newDone = true
            }

            // Refresh displayed email directly from GET /auth/v1/user
            val refreshedUser = SupabaseService.getCurrentUser().getOrNull()
            val confirmedEmail = refreshedUser?.email?.ifBlank { null } ?: newEmail
            val updated = profile.copy(email = confirmedEmail, updatedAt = System.currentTimeMillis())
            withContext(Dispatchers.IO) { activeDb?.userProfileDao()?.upsertProfile(updated) }
            secureStorage.saveSessionTokens(
                secureStorage.getAccessToken(),
                secureStorage.getRefreshToken(),
                profile.id,
                confirmedEmail
            )
            _uiState.update {
                it.copy(
                    isLoading = false,
                    profile = updated,
                    emailChangeModalOpen = false,
                    pendingNewEmail = "",
                    emailChangeRequiresBoth = false,
                    emailChangeOldVerified = false,
                    emailChangeNewVerified = false,
                    emailChangeError = null,
                    emailChangeInfo = null,
                    statusBanner = "Email updated to $confirmedEmail."
                )
            }
        }
    }

    fun resendEmailChangeOtp() {
        val newEmail = _uiState.value.pendingNewEmail
        if (newEmail.isBlank()) return
        if (!requireOnline { msg ->
                _uiState.update { it.copy(isLoading = false, emailChangeError = msg) }
            }
        ) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, emailChangeError = null, emailChangeInfo = null) }
            SupabaseService.resendOtp(type = "email_change", email = newEmail)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            emailChangeCountdownNonce = it.emailChangeCountdownNonce + 1,
                            emailChangeInfo = "A new confirmation code was sent."
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isLoading = false, emailChangeError = friendlyFailure(err, "Could not resend code."))
                    }
                }
        }
    }

    fun dismissEmailChangeOtp() {
        _uiState.update {
            it.copy(
                emailChangeModalOpen = false,
                pendingNewEmail = "",
                emailChangeRequiresBoth = false,
                emailChangeOldVerified = false,
                emailChangeNewVerified = false,
                emailChangeError = null,
                emailChangeInfo = null
            )
        }
    }

    fun verifyNin(nin: String) {
        val clean = nin.filter { it.isDigit() }
        if (clean.length != 11) {
            _uiState.update { it.copy(errorMessage = "NIN must be 11 digits.") }
            return
        }
        val profile = _uiState.value.profile ?: return
        viewModelScope.launch {
            val hash = SecureStorage.sha256Hex(clean)
            val updated = profile.copy(
                nin = clean.take(3) + "*****" + clean.takeLast(3),
                ninHash = hash,
                updatedAt = System.currentTimeMillis()
            )
            withContext(Dispatchers.IO) { activeDb?.userProfileDao()?.upsertProfile(updated) }
            // Keep ninVerified strictly from public.users (do not set locally).
            _uiState.update { it.copy(profile = updated, statusBanner = "NIN saved securely with SHA-256 hash.") }
        }
    }

    suspend fun fetchApiKeyInfoSuspend(): Result<SupabaseService.ApiKeyInfo?> {
        if (!isOnlineNow()) {
            val msg = NetworkUtils.OFFLINE_MESSAGE
            _uiState.update { it.copy(isLoadingApiKeyInfo = false, apiKeyError = msg) }
            return Result.failure(IllegalStateException(msg))
        }
        _uiState.update { it.copy(isLoadingApiKeyInfo = true, apiKeyError = null) }
        val result = SupabaseService.getMyApiKeyInfo()
        result.onSuccess { info ->
            _uiState.update {
                it.copy(
                    isLoadingApiKeyInfo = false,
                    apiKeyInfo = info,
                    apiKeyError = null
                )
            }
        }.onFailure { err ->
            val msg = friendlyFailure(err, "Could not load API key status.")
            _uiState.update { it.copy(isLoadingApiKeyInfo = false, apiKeyError = msg) }
        }
        return result
    }

    suspend fun revealApiKeySuspend(): Result<SupabaseService.RevealApiKeyResult> {
        if (!isOnlineNow()) {
            val msg = NetworkUtils.OFFLINE_MESSAGE
            _uiState.update { it.copy(apiKeyError = msg) }
            return Result.failure(IllegalStateException(msg))
        }
        val result = SupabaseService.revealApiKey()
        result.onFailure { err ->
            val msg = friendlyFailure(err, "Could not load API key.")
            _uiState.update { it.copy(apiKeyError = msg) }
        }
        return result
    }

    private fun isOnlineNow(): Boolean = NetworkUtils.isOnline(getApplication())

    fun generateApiKey(onCompleted: () -> Unit) {
        if (_uiState.value.profile == null) return
        if (!requireOnline { msg ->
                _uiState.update { it.copy(isGeneratingApiKey = false, apiKeyError = msg, errorMessage = msg) }
            }) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGeneratingApiKey = true, apiKeyError = null, errorMessage = null) }
            val result = SupabaseService.invokeGenerateApiKey()
            if (result.isFailure) {
                val msg = friendlyFailure(result.exceptionOrNull(), "Could not generate API key.")
                _uiState.update {
                    it.copy(
                        isGeneratingApiKey = false,
                        apiKeyError = msg,
                        errorMessage = msg
                    )
                }
                return@launch
            }
            val raw = result.getOrNull().orEmpty()
            val newKey = SupabaseService.parseApiKeyResponse(raw)
            if (newKey.isNullOrBlank()) {
                val msg = "Server did not return an API key. Please try again."
                _uiState.update {
                    it.copy(
                        isGeneratingApiKey = false,
                        apiKeyError = msg,
                        errorMessage = msg
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(isGeneratingApiKey = false, apiKeyError = null) }
            onCompleted()
        }
    }

    fun showInfoMessage(message: String) {
        _uiState.update { it.copy(infoMessage = message) }
    }

    fun saveWebhookUrl(url: String) {
        val clean = url.trim()
        if (clean.isNotEmpty() && !clean.startsWith("https://")) {
            _uiState.update { it.copy(errorMessage = "Webhook URL must start with https://") }
            return
        }
        val uid = _uiState.value.profile?.id ?: return
        secureStorage.saveWebhookUrl(uid, clean)
        _uiState.update { it.copy(webhookUrl = clean, statusBanner = "Webhook URL saved.") }
    }

    fun loadForum() {
        val currentUid = _uiState.value.profile?.id.orEmpty()
        if (currentUid.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoadingForum = false,
                    forumTopics = emptyList(),
                    isForumAdmin = false,
                    isForumLocked = false,
                    forumLockedMessage = "",
                    isUpdatingForumLock = false,
                    forumError = "Please sign in to access the Community Forum."
                )
            }
            return
        }
        if (!requireOnline { msg ->
                _uiState.update { it.copy(isLoadingForum = false, forumError = msg, forumLoadedOnce = true) }
            }
        ) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingForum = true, forumError = null) }
            val isAdmin = ForumService.checkIsAdmin(currentUid)
            val settingsRes = ForumService.fetchForumSettings()
            val lockSettings = settingsRes.getOrNull()
            if (lockSettings != null) {
                _uiState.update {
                    it.copy(
                        isForumAdmin = isAdmin,
                        isForumLocked = lockSettings.isLocked,
                        forumLockedMessage = if (lockSettings.isLocked) lockSettings.lockedMessage else ""
                    )
                }
            }
            val postsRes = ForumService.fetchPosts()
            if (postsRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoadingForum = false,
                        isForumAdmin = isAdmin,
                        isForumLocked = lockSettings?.isLocked ?: it.isForumLocked,
                        forumLockedMessage = lockSettings?.let { s -> if (s.isLocked) s.lockedMessage else "" } ?: it.forumLockedMessage,
                        forumError = postsRes.exceptionOrNull()?.message ?: "Could not load forum posts.",
                        forumLoadedOnce = true
                    )
                }
                return@launch
            }
            val repliesRes = ForumService.fetchReplies()
            if (repliesRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoadingForum = false,
                        isForumAdmin = isAdmin,
                        isForumLocked = lockSettings?.isLocked ?: it.isForumLocked,
                        forumLockedMessage = lockSettings?.let { s -> if (s.isLocked) s.lockedMessage else "" } ?: it.forumLockedMessage,
                        forumError = repliesRes.exceptionOrNull()?.message ?: "Could not load replies.",
                        forumLoadedOnce = true
                    )
                }
                return@launch
            }
            val likesRes = ForumService.fetchLikes()
            if (likesRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoadingForum = false,
                        isForumAdmin = isAdmin,
                        isForumLocked = lockSettings?.isLocked ?: it.isForumLocked,
                        forumLockedMessage = lockSettings?.let { s -> if (s.isLocked) s.lockedMessage else "" } ?: it.forumLockedMessage,
                        forumError = likesRes.exceptionOrNull()?.message ?: "Could not load likes.",
                        forumLoadedOnce = true
                    )
                }
                return@launch
            }

            val repliesByPost = repliesRes.getOrThrow().groupBy { it.postId }.mapValues { (_, list) ->
                list.map { r ->
                    ForumReply(
                        id = r.id,
                        postId = r.postId,
                        userId = r.userId,
                        author = r.authorName,
                        body = r.body,
                        createdAt = ForumService.formatTimestamp(r.createdAtIso),
                        isEdited = !r.updatedAtIso.isNullOrBlank() && r.updatedAtIso != r.createdAtIso
                    )
                }
            }
            val likesByPost = likesRes.getOrThrow().groupBy { it.postId }

            val topics = postsRes.getOrThrow().map { p ->
                val postLikes = likesByPost[p.id].orEmpty()
                ForumTopic(
                    id = p.id,
                    userId = p.userId,
                    title = p.title,
                    category = p.category,
                    author = p.authorName,
                    body = p.body,
                    likes = postLikes.size,
                    likedByMe = postLikes.any { it.userId == currentUid },
                    isPinned = p.isPinned,
                    createdAt = ForumService.formatTimestamp(p.createdAtIso),
                    isEdited = !p.updatedAtIso.isNullOrBlank() && p.updatedAtIso != p.createdAtIso,
                    replies = repliesByPost[p.id].orEmpty()
                )
            }

            _uiState.update {
                it.copy(
                    isLoadingForum = false,
                    isForumAdmin = isAdmin,
                    isForumLocked = lockSettings?.isLocked ?: it.isForumLocked,
                    forumLockedMessage = lockSettings?.let { s -> if (s.isLocked) s.lockedMessage else "" } ?: it.forumLockedMessage,
                    forumTopics = topics,
                    forumError = null,
                    forumLoadedOnce = true
                )
            }
            if (isAdmin) {
                loadForumReports()
            }
        }
    }

    private fun refreshForumLockSettings() {
        if (!requireOnline()) return
        viewModelScope.launch {
            val res = ForumService.fetchForumSettings()
            res.onSuccess { settings ->
                _uiState.update {
                    it.copy(
                        isForumLocked = settings.isLocked,
                        forumLockedMessage = if (settings.isLocked) settings.lockedMessage else ""
                    )
                }
            }
        }
    }

    private fun handleForumMutationError(msg: String, updateForumError: Boolean = false) {
        _uiState.update {
            it.copy(
                errorMessage = msg,
                forumError = if (updateForumError) msg else it.forumError
            )
        }
        if (ForumService.isForumLockedError(msg)) {
            refreshForumLockSettings()
        }
    }

    fun setForumLocked(isLocked: Boolean, lockedMessage: String, onDone: (Boolean) -> Unit = {}) {
        if (!_uiState.value.isForumAdmin) {
            _uiState.update { it.copy(errorMessage = "Only an admin can change the forum lock.") }
            onDone(false)
            return
        }
        val cleanMessage = if (isLocked) lockedMessage.trim().take(ForumLimits.LOCKED_MESSAGE_MAX) else ""
        if (!requireOnline()) {
            onDone(false)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingForumLock = true, errorMessage = null) }
            val res = ForumService.updateForumSettings(isLocked, cleanMessage)
            _uiState.update { it.copy(isUpdatingForumLock = false) }
            res.onSuccess { updated ->
                _uiState.update {
                    it.copy(
                        isForumLocked = updated.isLocked,
                        forumLockedMessage = if (updated.isLocked) updated.lockedMessage else "",
                        statusBanner = if (updated.isLocked) "Forum locked." else "Forum unlocked."
                    )
                }
                onDone(true)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(errorMessage = err.message ?: "Could not update forum lock status.")
                }
                onDone(false)
            }
        }
    }

    fun toggleForumLike(topicId: String) {
        val currentUid = _uiState.value.profile?.id.orEmpty()
        if (currentUid.isBlank()) return
        val topic = _uiState.value.forumTopics.firstOrNull { it.id == topicId } ?: return
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true) }
            val res = if (topic.likedByMe) {
                ForumService.removeLike(topicId, currentUid)
            } else {
                ForumService.addLike(topicId)
            }
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                _uiState.update { it.copy(errorMessage = res.exceptionOrNull()?.message ?: "Could not update like.") }
                return@launch
            }
            loadForum()
        }
    }

    fun createForumTopic(title: String, category: String, body: String) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.length !in ForumLimits.TITLE_MIN..ForumLimits.TITLE_MAX) {
            _uiState.update { it.copy(errorMessage = "Title must be ${ForumLimits.TITLE_MIN}–${ForumLimits.TITLE_MAX} characters.") }
            return
        }
        if (cleanBody.length !in ForumLimits.BODY_MIN..ForumLimits.BODY_MAX) {
            _uiState.update { it.copy(errorMessage = "Message must be ${ForumLimits.BODY_MIN}–${ForumLimits.BODY_MAX} characters.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true, errorMessage = null) }
            val res = ForumService.createPost(cleanTitle, category, cleanBody)
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.message ?: "Could not publish post."
                handleForumMutationError(msg, updateForumError = !ForumService.isForumLockedError(msg))
                return@launch
            }
            _uiState.update { it.copy(statusBanner = "Topic posted to Community Forum.") }
            loadForum()
        }
    }

    fun updateForumTopic(postId: String, title: String, category: String, body: String) {
        val cleanTitle = title.trim()
        val cleanBody = body.trim()
        if (cleanTitle.length !in ForumLimits.TITLE_MIN..ForumLimits.TITLE_MAX) {
            _uiState.update { it.copy(errorMessage = "Title must be ${ForumLimits.TITLE_MIN}–${ForumLimits.TITLE_MAX} characters.") }
            return
        }
        if (cleanBody.length !in ForumLimits.BODY_MIN..ForumLimits.BODY_MAX) {
            _uiState.update { it.copy(errorMessage = "Message must be ${ForumLimits.BODY_MIN}–${ForumLimits.BODY_MAX} characters.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true, errorMessage = null) }
            val res = ForumService.updatePost(postId, cleanTitle, category, cleanBody)
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.message ?: "Could not update post."
                handleForumMutationError(msg)
                return@launch
            }
            _uiState.update { it.copy(statusBanner = "Post updated.") }
            loadForum()
        }
    }

    fun deleteForumTopic(postId: String) {
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true, errorMessage = null) }
            val res = ForumService.deletePost(postId)
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                _uiState.update { it.copy(errorMessage = res.exceptionOrNull()?.message ?: "Could not delete post.") }
                return@launch
            }
            _uiState.update { it.copy(statusBanner = "Post deleted.") }
            loadForum()
        }
    }

    fun toggleForumPin(postId: String, pinned: Boolean) {
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true, errorMessage = null) }
            val res = ForumService.setPostPinned(postId, pinned)
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                _uiState.update { it.copy(errorMessage = res.exceptionOrNull()?.message ?: "Only an admin can pin or unpin posts.") }
                return@launch
            }
            _uiState.update { it.copy(statusBanner = if (pinned) "Post pinned." else "Post unpinned.") }
            loadForum()
        }
    }

    fun addForumReply(topicId: String, text: String) {
        val clean = text.trim()
        if (clean.length !in ForumLimits.REPLY_MIN..ForumLimits.REPLY_MAX) {
            _uiState.update { it.copy(errorMessage = "Reply must be ${ForumLimits.REPLY_MIN}–${ForumLimits.REPLY_MAX} characters.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true, errorMessage = null) }
            val res = ForumService.createReply(topicId, clean)
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.message ?: "Could not post reply."
                handleForumMutationError(msg)
                return@launch
            }
            loadForum()
        }
    }

    fun updateForumReply(replyId: String, text: String) {
        val clean = text.trim()
        if (clean.length !in ForumLimits.REPLY_MIN..ForumLimits.REPLY_MAX) {
            _uiState.update { it.copy(errorMessage = "Reply must be ${ForumLimits.REPLY_MIN}–${ForumLimits.REPLY_MAX} characters.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true, errorMessage = null) }
            val res = ForumService.updateReply(replyId, clean)
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                val msg = res.exceptionOrNull()?.message ?: "Could not update reply."
                handleForumMutationError(msg)
                return@launch
            }
            _uiState.update { it.copy(statusBanner = "Reply updated.") }
            loadForum()
        }
    }

    fun deleteForumReply(replyId: String) {
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true, errorMessage = null) }
            val res = ForumService.deleteReply(replyId)
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                _uiState.update { it.copy(errorMessage = res.exceptionOrNull()?.message ?: "Could not delete reply.") }
                return@launch
            }
            _uiState.update { it.copy(statusBanner = "Reply deleted.") }
            loadForum()
        }
    }

    fun reportForumContent(targetType: String, postId: String, replyId: String?, reason: String) {
        val clean = reason.trim()
        if (clean.length !in ForumLimits.REPORT_MIN..ForumLimits.REPORT_MAX) {
            _uiState.update { it.copy(errorMessage = "Reason must be ${ForumLimits.REPORT_MIN}–${ForumLimits.REPORT_MAX} characters.") }
            return
        }
        if (!requireOnline()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingForum = true, errorMessage = null) }
            val res = ForumService.submitReport(targetType, postId, replyId, clean)
            _uiState.update { it.copy(isSubmittingForum = false) }
            if (res.isFailure) {
                _uiState.update { it.copy(errorMessage = res.exceptionOrNull()?.message ?: "Could not submit report.") }
                return@launch
            }
            _uiState.update { it.copy(statusBanner = "Report submitted for admin review.") }
            if (_uiState.value.isForumAdmin) {
                loadForumReports()
            }
        }
    }

    fun loadForumReports() {
        if (!requireOnline { msg ->
                _uiState.update { it.copy(isLoadingForumReports = false, forumReportsError = msg) }
            }
        ) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingForumReports = true, forumReportsError = null) }
            val res = ForumService.fetchReports()
            if (res.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoadingForumReports = false,
                        forumReportsError = res.exceptionOrNull()?.message ?: "Could not load reports."
                    )
                }
                return@launch
            }
            val mapped = res.getOrThrow().map { r ->
                ForumReport(
                    id = r.id,
                    targetType = r.targetType,
                    postId = r.postId,
                    replyId = r.replyId,
                    reason = r.reason,
                    status = r.status,
                    createdAt = ForumService.formatTimestamp(r.createdAtIso)
                )
            }
            _uiState.update {
                it.copy(
                    isLoadingForumReports = false,
                    forumReports = mapped,
                    forumReportsError = null
                )
            }
        }
    }

    fun updateForumReportStatus(reportId: String, status: String) {
        if (!requireOnline()) return
        viewModelScope.launch {
            val res = ForumService.updateReportStatus(reportId, status)
            if (res.isFailure) {
                _uiState.update { it.copy(errorMessage = res.exceptionOrNull()?.message ?: "Could not update report.") }
                return@launch
            }
            loadForumReports()
        }
    }

    fun markAllNotificationsRead() {
        _uiState.update { state ->
            state.copy(notifications = state.notifications.map { it.copy(isRead = true) })
        }
    }

    fun clearNotifications() {
        _uiState.update { it.copy(notifications = emptyList()) }
    }

    private fun pushNotification(title: String, body: String) {
        val notif = AppNotification(
            id = UUID.randomUUID().toString(),
            title = title,
            body = body
        )
        _uiState.update { state ->
            state.copy(notifications = listOf(notif) + state.notifications.take(49))
        }
        if (_uiState.value.profile?.notificationsEnabled != false) {
            NotificationHelper.showTransactionNotification(getApplication(), title, body)
        }
    }

    fun logout() {
        sessionExpiryJob?.cancel()
        sessionExpiryJob = null
        activeSessionSignedInAtMs = 0L
        backgroundedAtElapsedMs = 0L
        biometricPromptActive = false
        viewModelScope.launch {
            SupabaseService.signOut()
            recoveryAccessToken = null
            recoveryRefreshToken = null
            secureStorage.clearSession()
            dbJobs.forEach { it.cancel() }
            dbJobs = emptyList()
            DrDataDatabase.closeCurrent()
            activeDb = null
            _uiState.update {
                it.copy(
                    stage = AppStage.AUTH,
                    authMode = AuthMode.LOGIN,
                    profile = null,
                    transactions = emptyList(),
                    permBankName = null,
                    permAccountNumber = null,
                    permAccountName = null,
                    vaStatus = null,
                    ninVerified = false,
                    permanentAccountLoaded = false,
                    transactionPinHash = null,
                    pinLoaded = false,
                    isLoadingHistory = false,
                    historyError = null,
                    historyLoaded = false,
                    isAppLocked = false,
                    appLockError = null,
                    appLockInfo = null,
                    activeReceipt = null,
                    forumTopics = emptyList(),
                    forumReports = emptyList(),
                    isForumAdmin = false,
                    isForumLocked = false,
                    forumLockedMessage = "",
                    isUpdatingForumLock = false,
                    forumError = null,
                    forumReportsError = null,
                    forumLoadedOnce = false,
                    statusBanner = null,
                    errorMessage = null
                )
            }
        }
    }

    fun deleteAccount() {
        val profile = _uiState.value.profile ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = SupabaseService.deleteUserAccount()
            if (result.isFailure) {
                val msg = result.exceptionOrNull()?.message ?: "Could not delete account."
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = msg
                    )
                }
                return@launch
            }
            sessionExpiryJob?.cancel()
            sessionExpiryJob = null
            activeSessionSignedInAtMs = 0L
            backgroundedAtElapsedMs = 0L
            biometricPromptActive = false
            secureStorage.clearSession()
            secureStorage.setAppLockMode(profile.id, AppLockMode.OFF)
            secureStorage.clearAppLockLockout(profile.id)
            withContext(Dispatchers.IO) {
                activeDb?.userProfileDao()?.clearAll()
            }
            dbJobs.forEach { it.cancel() }
            DrDataDatabase.closeCurrent()
            activeDb = null
            _uiState.update {
                it.copy(
                    isLoading = false,
                    stage = AppStage.AUTH,
                    authMode = AuthMode.LOGIN,
                    profile = null,
                    transactions = emptyList(),
                    permBankName = null,
                    permAccountNumber = null,
                    permAccountName = null,
                    vaStatus = null,
                    ninVerified = false,
                    permanentAccountLoaded = false,
                    transactionPinHash = null,
                    pinLoaded = false,
                    isLoadingHistory = false,
                    historyError = null,
                    historyLoaded = false,
                    forumTopics = emptyList(),
                    forumReports = emptyList(),
                    isForumAdmin = false,
                    isForumLocked = false,
                    forumLockedMessage = "",
                    isUpdatingForumLock = false,
                    forumError = null,
                    forumReportsError = null,
                    forumLoadedOnce = false,
                    errorMessage = null,
                    infoMessage = "Account deleted successfully."
                )
            }
        }
    }
}

private const val SESSION_EXPIRED_MESSAGE = "Your session expired after 30 minutes. Please sign in again."

private data class StartupBootSnapshot(
    val isLiveBackend: Boolean,
    val darkModeOverride: Boolean?,
    val securityWarning: String?,
    val savedUid: String?,
    val savedAccess: String?,
    val savedSignedInAtMs: Long,
    val appLockMode: AppLockMode,
    val appLockFailedAttempts: Int,
    val appLockLockedUntilMs: Long
)

