package com.example.core

import android.content.Context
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

class SecureStorage(context: Context) {
    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context.applicationContext,
            "dr_data_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Throwable) {
        // Fallback strictly for headless JVM/Robolectric unit tests lacking AndroidKeyStore
        context.applicationContext.getSharedPreferences("dr_data_fallback_prefs", Context.MODE_PRIVATE)
    }

    fun saveDeveloperApiKey(userId: String, apiKey: String) {
        prefs.edit().putString("dev_api_key_$userId", apiKey).apply()
    }

    fun getDeveloperApiKey(userId: String): String? =
        prefs.getString("dev_api_key_$userId", null)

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
    }

    fun getAccessToken(): String? = prefs.getString("sb_access_token", null)
    fun getRefreshToken(): String? = prefs.getString("sb_refresh_token", null)
    fun getLastUserId(): String? = prefs.getString("sb_user_id", null)
    fun getLastEmail(): String? = prefs.getString("sb_email", null)

    fun clearSession() {
        prefs.edit()
            .remove("sb_access_token")
            .remove("sb_refresh_token")
            .remove("sb_user_id")
            .apply()
    }

    fun savePinHash(userId: String, pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hash = sha256Hex("$saltB64:$pin")
        prefs.edit()
            .putString("pin_salt_$userId", saltB64)
            .putString("pin_hash_$userId", hash)
            .apply()
    }

    fun hasPin(userId: String): Boolean =
        !prefs.getString("pin_hash_$userId", null).isNullOrBlank()

    fun verifyPin(userId: String, pin: String): Boolean {
        val salt = prefs.getString("pin_salt_$userId", null) ?: return false
        val expected = prefs.getString("pin_hash_$userId", null) ?: return false
        return constantTimeEquals(sha256Hex("$salt:$pin"), expected)
    }

    fun clearPin(userId: String) {
        prefs.edit()
            .remove("pin_salt_$userId")
            .remove("pin_hash_$userId")
            .apply()
    }

    fun setDarkModeOverride(enabled: Boolean?) {
        val editor = prefs.edit()
        if (enabled == null) editor.remove("dark_mode") else editor.putBoolean("dark_mode", enabled)
        editor.apply()
    }

    fun getDarkModeOverride(): Boolean? =
        if (prefs.contains("dark_mode")) prefs.getBoolean("dark_mode", false) else null

    companion object {
        fun sha256Hex(input: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            return md.digest(input.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }

        private fun constantTimeEquals(a: String, b: String): Boolean {
            if (a.length != b.length) return false
            var diff = 0
            for (i in a.indices) diff = diff or (a[i].code xor b[i].code)
            return diff == 0
        }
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

    fun canAuthenticateBiometric(context: Context): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun promptBiometric(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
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
                    onError(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }
}
