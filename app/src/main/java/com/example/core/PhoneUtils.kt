package com.example.core

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.Manifest
import androidx.core.content.ContextCompat
import com.example.R

object PhoneUtils {
    private val MTN_5 = listOf("07025", "07026")
    private val MTN_4 = listOf(
        "0703", "0704", "0706", "0707",
        "0803", "0806", "0810", "0813", "0814", "0816",
        "0903", "0906", "0913", "0916"
    )
    private val AIRTEL_4 = listOf(
        "0701", "0708", "0802", "0808", "0812",
        "0901", "0902", "0904", "0907", "0911", "0912"
    )
    private val GLO_4 = listOf(
        "0705", "0805", "0807", "0811", "0815", "0905", "0915"
    )
    private val NINE_MOBILE_4 = listOf(
        "0809", "0817", "0818", "0908", "0909"
    )

    fun normalizeNigerianPhone(raw: String): String {
        val stripped = raw.trim().replace(Regex("[\\s\\-()]"), "")
        if (stripped.isEmpty()) return ""

        var digits = when {
            stripped.startsWith("+2340") -> "0" + stripped.substring(5)
            stripped.startsWith("+234") -> "0" + stripped.substring(4)
            stripped.startsWith("002340") -> "0" + stripped.substring(6)
            stripped.startsWith("00234") -> "0" + stripped.substring(5)
            stripped.startsWith("2340") -> "0" + stripped.substring(4)
            stripped.startsWith("234") -> "0" + stripped.substring(3)
            else -> stripped
        }.filter { it.isDigit() }

        if (digits.length == 10 && digits[0] in listOf('7', '8', '9')) {
            digits = "0$digits"
        }
        return if (digits.length > 11) digits.take(11) else digits
    }

    fun detectNetworkFromPhone(raw: String): String? {
        val normalized = normalizeNigerianPhone(raw)
        if (normalized.length < 4) return null

        // Always check 5-digit prefixes before 4-digit prefixes
        if (normalized.length >= 5) {
            val prefix5 = normalized.substring(0, 5)
            if (prefix5 in MTN_5) return "MTN"
        }

        val prefix4 = normalized.substring(0, 4)
        return when {
            prefix4 in MTN_4 -> "MTN"
            prefix4 in AIRTEL_4 -> "Airtel"
            prefix4 in GLO_4 -> "GLO"
            prefix4 in NINE_MOBILE_4 -> "9mobile"
            else -> null
        }
    }

    fun isValidNigerianPhone(raw: String): Boolean {
        val n = normalizeNigerianPhone(raw)
        return n.length == 11 && n.startsWith("0") && n[1] in listOf('7', '8', '9')
    }

    fun formatNaira(amount: Double): String {
        val rounded = String.format(java.util.Locale.US, "%,.2f", amount)
        return "₦$rounded"
    }

    fun formatNairaInt(amount: Int): String {
        return "₦${String.format(java.util.Locale.US, "%,d", amount)}"
    }
}

object SupportInfo {
    const val EMAIL = "juddynwobi@gmail.com"
    const val EMAIL_SUBJECT = "Dr Data App Support Request"
    const val PHONE_DISPLAY = "07025070367"
    const val PHONE_INTL = "+2347025070367"
    const val WHATSAPP_URL =
        "https://wa.me/2347025070367?text=Hello%20Dr%20Data%20Support%2C%20I%20need%20assistance."
    const val TELEGRAM_URL = "https://t.me/+2347025070367"
    const val APP_VERSION = "Dr Data • Version 19.0.0"

    fun mailtoUri(): Uri = Uri.parse(
        "mailto:$EMAIL?subject=${Uri.encode(EMAIL_SUBJECT)}"
    )

    fun telUri(): Uri = Uri.parse("tel:$PHONE_INTL")
}

object NotificationHelper {
    private const val TAG = "DrDataNotif"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                context.getString(R.string.notif_channel_id),
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun showTransactionNotification(context: Context, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        try {
            val notification = NotificationCompat.Builder(
                context,
                context.getString(R.string.notif_channel_id)
            )
                .setSmallIcon(R.drawable.dr_data_launcher_icon)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(
                (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
                notification
            )
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission missing", e)
        }
    }
}
