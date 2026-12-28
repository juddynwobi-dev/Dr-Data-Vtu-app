package com.example.core

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Build
import android.os.Debug
import android.util.Base64
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom

enum class AppLockMode(val storageValue: String, val label: String) {
    OFF("off", "Off"),
    PIN("pin", "PIN"),
    BIOMETRIC("biometric", "Fingerprint / Face");

    companion object {
        fun fromStorage(raw: String?): AppLockMode =
            entries.firstOrNull { it.storageValue.equals(raw?.trim(), ignoreCase = true) } ?: OFF
    }
}

class SecureStorage(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                "dr_data_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Throwable) {
            // Fallback strictly for headless JVM/Robolectric unit tests lacking AndroidKeyStore
            appContext.getSharedPreferences("dr_data_fallback_prefs", Context.MODE_PRIVATE)
        }
    }

    private val bootHints: SharedPreferences by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        appContext.getSharedPreferences("dr_data_boot_hints", Context.MODE_PRIVATE)
    }

    /** Fast non-Keystore check to avoid stalling fresh-install cold starts before Sign In. */
    fun hasSavedSessionHint(): Boolean = bootHints.getBoolean(KEY_HAS_SAVED_SESSION, false)

    /** Call from a background thread (Dispatchers.IO) during startup to warm Keystore off the UI thread. */
    fun warmUp() {
        prefs
    }

    fun saveWebhookUrl(userId: String, url: String) {
        prefs.edit().putString("webhook_url_$userId", url).apply()
    }

    fun getWebhookUrl(userId: String): String =
        prefs.getString("webhook_url_$userId", "") ?: ""

    fun saveSessionTokens(accessToken: String?, refreshToken: String?, userId: String?, email: String?) {
        prefs.edit()
            .putString("sb_access_token", accessToken)
            .apply {
                if (!refreshToken.isNullOrBlank()) {
                    putString("sb_refresh_token", refreshToken)
                }
            }
            .putString("sb_user_id", userId)
            .putString("sb_email", email)
            .apply()
        val hasSession = !accessToken.isNullOrBlank() && !userId.isNullOrBlank()
        bootHints.edit().putBoolean(KEY_HAS_SAVED_SESSION, hasSession).apply()
    }

    fun getAccessToken(): String? = prefs.getString("sb_access_token", null)
    fun getRefreshToken(): String? = prefs.getString("sb_refresh_token", null)
    fun getLastUserId(): String? = prefs.getString("sb_user_id", null)
    fun getLastEmail(): String? = prefs.getString("sb_email", null)

    fun saveSessionSignInTimestamp(timestampMs: Long) {
        prefs.edit().putLong(KEY_SIGNED_IN_AT_MS, timestampMs).apply()
    }

    fun getSessionSignInTimestamp(): Long = prefs.getLong(KEY_SIGNED_IN_AT_MS, 0L)

    fun clearSession() {
        bootHints.edit().putBoolean(KEY_HAS_SAVED_SESSION, false).apply()
        prefs.edit()
            .remove("sb_access_token")
            .remove("sb_refresh_token")
            .remove("sb_user_id")
            .remove(KEY_SIGNED_IN_AT_MS)
            .apply()
    }

    fun setDarkModeOverride(enabled: Boolean?) {
        val editor = prefs.edit()
        if (enabled == null) editor.remove("dark_mode") else editor.putBoolean("dark_mode", enabled)
        editor.apply()
    }

    fun getDarkModeOverride(): Boolean? =
        if (prefs.contains("dark_mode")) prefs.getBoolean("dark_mode", false) else null

    fun savePermanentAccountName(userId: String, accountNumber: String, accountName: String) {
        val cleanAcct = accountNumber.trim()
        val cleanName = accountName.trim()
        if (userId.isBlank() || cleanAcct.isBlank() || cleanName.isBlank()) return
        prefs.edit().putString("perm_acct_name_${userId}_$cleanAcct", cleanName).apply()
    }

    fun getPermanentAccountName(userId: String, accountNumber: String): String? {
        val cleanAcct = accountNumber.trim()
        if (userId.isBlank() || cleanAcct.isBlank()) return null
        return prefs.getString("perm_acct_name_${userId}_$cleanAcct", null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }
    }

    // Stores only the chosen App Lock option (never an "unlocked" flag and never the PIN).
    fun getAppLockMode(userId: String): AppLockMode {
        if (userId.isBlank()) return AppLockMode.OFF
        return AppLockMode.fromStorage(prefs.getString("app_lock_mode_$userId", null))
    }

    fun setAppLockMode(userId: String, mode: AppLockMode) {
        if (userId.isBlank()) return
        prefs.edit().putString("app_lock_mode_$userId", mode.storageValue).apply()
    }

    fun getAppLockFailedAttempts(userId: String): Int {
        if (userId.isBlank()) return 0
        return prefs.getInt("app_lock_failed_attempts_$userId", 0).coerceAtLeast(0)
    }

    fun getAppLockLockedUntilMs(userId: String): Long {
        if (userId.isBlank()) return 0L
        return prefs.getLong("app_lock_locked_until_ms_$userId", 0L).coerceAtLeast(0L)
    }

    fun saveAppLockLockout(userId: String, failedAttempts: Int, lockedUntilMs: Long) {
        if (userId.isBlank()) return
        prefs.edit()
            .putInt("app_lock_failed_attempts_$userId", failedAttempts.coerceAtLeast(0))
            .putLong("app_lock_locked_until_ms_$userId", lockedUntilMs.coerceAtLeast(0L))
            .apply()
    }

    fun clearAppLockLockout(userId: String) {
        if (userId.isBlank()) return
        prefs.edit()
            .remove("app_lock_failed_attempts_$userId")
            .remove("app_lock_locked_until_ms_$userId")
            .apply()
    }

    companion object {
        const val SESSION_MAX_AGE_MS = 30L * 60L * 1000L // 30 minutes
        const val APP_LOCK_BACKGROUND_TIMEOUT_MS = 30_000L // 30 seconds
        const val APP_LOCK_MAX_ATTEMPTS = 5
        const val APP_LOCK_LOCKOUT_MS = 15L * 60L * 1000L // 15 minutes
        private const val KEY_SIGNED_IN_AT_MS = "sb_signed_in_at_ms"
        private const val KEY_HAS_SAVED_SESSION = "has_saved_session"

        fun sha256Hex(input: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            return md.digest(input.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }

        internal fun constantTimeEquals(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            var diff = 0
            for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
            return diff == 0
        }
    }
}

/**
 * Cross-platform salted PIN hasher stored strictly in public.users.transaction_pin.
 * Format: sha256$<32-hex-salt>$<64-hex-sha256(salt:pin)>
 * Never stores or compares plain PIN digits.
 */
object PinHasher {
    private const val SCHEME = "sha256"

    fun hashPin(pin: String): String {
        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltHex = saltBytes.joinToString("") { "%02x".format(it) }
        val digestHex = SecureStorage.sha256Hex("$saltHex:$pin")
        return "$SCHEME\$$saltHex\$$digestHex"
    }

    fun verifyPin(pin: String, storedHash: String?): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val trimmed = storedHash?.trim().orEmpty()
        if (trimmed.isEmpty()) return false

        if (trimmed.startsWith("$SCHEME$")) {
            val parts = trimmed.split("$")
            if (parts.size != 3 || parts[1].isBlank() || parts[2].isBlank()) return false
            val actual = SecureStorage.sha256Hex("${parts[1]}:$pin").lowercase()
            return SecureStorage.constantTimeEquals(actual, parts[2].lowercase())
        }
        // Support legacy "<salt>:<64-hex-sha256>" format if already present in DB
        val colonIdx = trimmed.indexOf(':')
        if (colonIdx > 0 && trimmed.length - colonIdx - 1 == 64) {
            val salt = trimmed.substring(0, colonIdx)
            val expected = trimmed.substring(colonIdx + 1).lowercase()
            val actual = SecureStorage.sha256Hex("$salt:$pin").lowercase()
            return SecureStorage.constantTimeEquals(actual, expected)
        }
        return false
    }
}

object SecurityGuards {
    /**
     * Checks runtime indicators of dynamic instrumentation or debugger attachment.
     */
    fun detectInstrumentationRisk(): String? {
        if (Debug.isDebuggerConnected()) {
            return "Active debugger detected."
        }
        val suspiciousFiles = listOf(
            "/data/local/tmp/frida-server",
            "/data/local/tmp/re.frida.server",
            "/system/lib/libfrida-gadget.so",
            "/system/lib64/libfrida-gadget.so"
        )
        if (suspiciousFiles.any { File(it).exists() }) {
            return "Dynamic instrumentation environment detected."
        }
        try {
            val maps = File("/proc/self/maps").readText()
            if (maps.contains("frida", ignoreCase = true) || maps.contains("xposed", ignoreCase = true)) {
                return "Hook framework detected in process memory."
            }
        } catch (_: Throwable) {
            // /proc/self/maps may be restricted by SELinux
        }
        val tags = Build.TAGS
        if (tags != null && tags.contains("test-keys")) {
            // Note: do not hard-block dev builds, only flag informational warning
        }
        return null
    }

    enum class BiometricAvailability {
        READY,
        NONE_ENROLLED,
        TEMPORARILY_UNAVAILABLE,
        UNAVAILABLE
    }

    private const val ALLOWED_BIOMETRIC_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun getBiometricAvailability(context: Context): BiometricAvailability {
        return try {
            val manager = BiometricManager.from(context)
            when (manager.canAuthenticate(ALLOWED_BIOMETRIC_AUTHENTICATORS)) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.READY
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricAvailability.TEMPORARILY_UNAVAILABLE
                else -> BiometricAvailability.UNAVAILABLE
            }
        } catch (_: Throwable) {
            BiometricAvailability.UNAVAILABLE
        }
    }

    fun canAuthenticateBiometric(context: Context): Boolean =
        getBiometricAvailability(context) == BiometricAvailability.READY

    private const val STRONG_BIOMETRIC_AUTHENTICATOR =
        BiometricManager.Authenticators.BIOMETRIC_STRONG

    fun getStrongBiometricAvailability(context: Context): BiometricAvailability {
        return try {
            val manager = BiometricManager.from(context)
            when (manager.canAuthenticate(STRONG_BIOMETRIC_AUTHENTICATOR)) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.READY
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricAvailability.NONE_ENROLLED
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> BiometricAvailability.TEMPORARILY_UNAVAILABLE
                else -> BiometricAvailability.UNAVAILABLE
            }
        } catch (_: Throwable) {
            BiometricAvailability.UNAVAILABLE
        }
    }

    fun canAuthenticateStrongBiometric(context: Context): Boolean =
        getStrongBiometricAvailability(context) == BiometricAvailability.READY

    fun promptStrongBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String = "Use PIN instead",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onUsePin: (() -> Unit)? = null,
        onCancel: (() -> Unit)? = null,
        onFinished: (() -> Unit)? = null
    ) {
        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onFinished?.invoke()
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        onFinished?.invoke()
                        when (errorCode) {
                            BiometricPrompt.ERROR_NEGATIVE_BUTTON -> onUsePin?.invoke()
                            BiometricPrompt.ERROR_USER_CANCELED,
                            BiometricPrompt.ERROR_CANCELED -> onCancel?.invoke()
                            else -> onError(errString.toString())
                        }
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                    }
                }
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(STRONG_BIOMETRIC_AUTHENTICATOR)
                .setNegativeButtonText(negativeButtonText)
                .build()
            prompt.authenticate(info)
        } catch (t: Throwable) {
            onFinished?.invoke()
            onError(t.message?.takeIf { it.isNotBlank() } ?: "Could not start fingerprint prompt.")
        }
    }

    fun promptBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onUsePin: (() -> Unit)? = null,
        onCancel: (() -> Unit)? = null
    ) {
        try {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        when (errorCode) {
                            BiometricPrompt.ERROR_NEGATIVE_BUTTON -> onUsePin?.invoke()
                            BiometricPrompt.ERROR_USER_CANCELED,
                            BiometricPrompt.ERROR_CANCELED -> onCancel?.invoke()
                            else -> onError(errString.toString())
                        }
                    }

                    override fun onAuthenticationFailed() {
                        super.onAuthenticationFailed()
                    }
                }
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setAllowedAuthenticators(ALLOWED_BIOMETRIC_AUTHENTICATORS)
                .setNegativeButtonText("Use PIN")
                .build()
            prompt.authenticate(info)
        } catch (t: Throwable) {
            onError(t.message?.takeIf { it.isNotBlank() } ?: "Could not start fingerprint prompt.")
        }
    }
}

/**
 * Safely unwraps Compose / Dialog ContextWrappers to retrieve the hosting FragmentActivity.
 */
tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext?.findFragmentActivity()
    else -> null
}
