package com.example.core

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.AccentCyan
import com.example.ui.theme.AccentGold
import com.example.ui.theme.AccentPurple
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.BrandSecondary
import com.example.ui.theme.Telecom9Mobile
import com.example.ui.theme.TelecomAirtel
import com.example.ui.theme.TelecomGlo
import com.example.ui.theme.TelecomMtn
import java.math.BigDecimal
import java.math.RoundingMode

data class ProviderBadgeInfo(
    val code: String,
    val name: String,
    val shortLabel: String,
    val bgColor: Color,
    val fgColor: Color,
    @DrawableRes val logoRes: Int? = null
)

data class DataPlan(
    val id: String,
    val serviceId: String,
    val plan: String,
    val network: String,
    val category: String,
    val sizeLabel: String,
    val validity: String,
    val price: Double,
    val cashbackPercent: Double = 0.0
)

data class CablePlan(
    val id: String,
    val serviceId: String,
    val plan: String,
    val provider: String,
    val name: String,
    val price: Double,
    val cashbackPercent: Double = 0.0
)

data class ExamProduct(
    val id: String,
    val serviceId: String,
    val plan: String,
    val code: String,
    val name: String,
    val description: String,
    val price: Double,
    val cashbackPercent: Double = 0.0
)

data class VariableServiceRate(
    val id: String,
    val serviceType: String,
    val serviceId: String,
    val provider: String,
    val cashbackPercent: Double? = null,
    val minAmount: Double? = null
)

data class BankAppInfo(
    val name: String,
    val packageName: String,
    val shortCode: String,
    val brandColor: Color,
    val playStoreFallback: String,
    @DrawableRes val logoRes: Int? = null
)

object ProviderCatalog {
    val telecoms = listOf(
        ProviderBadgeInfo("MTN", "MTN Nigeria", "MTN", TelecomMtn, Color(0xFF1A1A1A), R.drawable.ic_provider_mtn),
        ProviderBadgeInfo("Airtel", "Airtel Nigeria", "airtel", TelecomAirtel, Color.White, R.drawable.ic_provider_airtel),
        ProviderBadgeInfo("GLO", "Globacom", "GLO", TelecomGlo, Color.White, R.drawable.ic_provider_glo),
        ProviderBadgeInfo("9mobile", "9mobile", "9mob", Telecom9Mobile, Color.White, R.drawable.ic_provider_9mobile)
    )

    val discos = listOf(
        ProviderBadgeInfo("AEDC", "Abuja Electric (AEDC)", "AEDC", Color(0xFF005B96), Color.White, R.drawable.ic_provider_aedc),
        ProviderBadgeInfo("BEDC", "Benin Electric (BEDC)", "BEDC", Color(0xFF1D4ED8), Color.White, R.drawable.ic_provider_bedc),
        ProviderBadgeInfo("EEDC", "Enugu Electric (EEDC)", "EEDC", Color(0xFF0D9488), Color.White, R.drawable.ic_provider_eedc),
        ProviderBadgeInfo("EKEDC", "Eko Electric (EKEDC)", "EKEDC", Color(0xFFE11D48), Color.White, R.drawable.ic_provider_ekedc),
        ProviderBadgeInfo("IBEDC", "Ibadan Electric (IBEDC)", "IBEDC", Color(0xFF7C3AED), Color.White, R.drawable.ic_provider_ibedc),
        ProviderBadgeInfo("IKEDC", "Ikeja Electric (IKEDC)", "IKEDC", Color(0xFFEA580C), Color.White, R.drawable.ic_provider_ikedc),
        ProviderBadgeInfo("JED", "Jos Electric (JED)", "JED", Color(0xFF047857), Color.White, R.drawable.ic_provider_jed),
        ProviderBadgeInfo("KAEDCO", "Kaduna Electric (KAEDCO)", "KAED", Color(0xFFB45309), Color.White, R.drawable.ic_provider_kaedco),
        ProviderBadgeInfo("KEDCO", "Kano Electric (KEDCO)", "KEDCO", Color(0xFF4338CA), Color.White, R.drawable.ic_provider_kedco),
        ProviderBadgeInfo("PHED", "Port Harcourt Electric (PHED)", "PHED", Color(0xFF0F766E), Color.White, R.drawable.ic_provider_phed)
    )

    val cableProviders = listOf(
        ProviderBadgeInfo("DStv", "DStv", "DStv", Color(0xFF0066B3), Color.White, R.drawable.ic_provider_dstv),
        ProviderBadgeInfo("GOtv", "GOtv", "GOtv", Color(0xFF00A859), Color.White, R.drawable.ic_provider_gotv),
        ProviderBadgeInfo("Showmax", "Showmax", "SHOW", Color(0xFFE50914), Color.White, R.drawable.ic_provider_showmax),
        ProviderBadgeInfo("StarTimes", "StarTimes", "STAR", Color(0xFFFF6600), Color.White, R.drawable.ic_provider_startimes)
    )

    val examProviders = listOf(
        ProviderBadgeInfo("WAEC", "WAEC Result Checker", "WAEC", Color(0xFF1E3A8A), Color.White, R.drawable.ic_provider_waec),
        ProviderBadgeInfo("NECO", "NECO Token", "NECO", Color(0xFF065F46), Color.White, R.drawable.ic_provider_neco),
        ProviderBadgeInfo("JAMB", "JAMB e-PIN", "JAMB", Color(0xFF991B1B), Color.White, R.drawable.ic_provider_jamb),
        ProviderBadgeInfo("NABTEB", "NABTEB PIN", "NAB", Color(0xFF5B21B6), Color.White, R.drawable.ic_provider_nabteb)
    )

    val nigerianBanks = listOf(
        BankAppInfo("OPay", "team.opay.pay", "OP", Color(0xFF00B875), "https://play.google.com/store/apps/details?id=team.opay.pay", R.drawable.ic_bank_opay),
        BankAppInfo("PalmPay", "com.transsnet.palmpay", "PP", Color(0xFF6B21A8), "https://play.google.com/store/apps/details?id=com.transsnet.palmpay", R.drawable.ic_bank_palmpay),
        BankAppInfo("Kuda", "com.kudabank.app", "KD", Color(0xFF40196D), "https://play.google.com/store/apps/details?id=com.kudabank.app", R.drawable.ic_bank_kuda),
        BankAppInfo("Moniepoint", "com.moniepoint.personal", "MP", Color(0xFF0369A1), "https://play.google.com/store/apps/details?id=com.moniepoint.personal", R.drawable.ic_bank_moniepoint),
        BankAppInfo("GTWorld", "com.gtbank.gtworldv1", "GT", Color(0xFFD9480F), "https://play.google.com/store/apps/details?id=com.gtbank.gtworldv1", R.drawable.ic_bank_gtworld),
        BankAppInfo("Zenith", "com.zenithbank.eazymoney", "ZB", Color(0xFFC92A2A), "https://play.google.com/store/apps/details?id=com.zenithbank.eazymoney", R.drawable.ic_bank_zenith),
        BankAppInfo("Access", "com.accessbank.nextgen", "AC", Color(0xFFF59E0B), "https://play.google.com/store/apps/details?id=com.accessbank.nextgen", R.drawable.ic_bank_access),
        BankAppInfo("FirstMobile", "com.firstbank.firstmobile", "FB", Color(0xFF003366), "https://play.google.com/store/apps/details?id=com.firstbank.firstmobile", R.drawable.ic_bank_firstbank),
        BankAppInfo("UBA", "com.uba.vericash", "UB", Color(0xFFB91C1C), "https://play.google.com/store/apps/details?id=com.uba.vericash", R.drawable.ic_bank_uba),
        BankAppInfo("Stanbic IBTC", "com.stanbicibtc.mobilebanking", "SB", Color(0xFF0033A1), "https://play.google.com/store/apps/details?id=com.stanbicibtc.mobilebanking", R.drawable.ic_bank_stanbic)
    )

    fun normalizeNetworkCode(raw: String): String {
        val v = raw.trim().lowercase()
        return when {
            v.contains("mtn") -> "MTN"
            v.contains("airtel") -> "Airtel"
            v.contains("glo") -> "GLO"
            v.contains("9mobile") || v.contains("etisalat") || v.contains("9mob") -> "9mobile"
            else -> raw.trim()
        }
    }

    /** Exact public.vtu_prices service_id for airtime rows (9mobile uses '9mobile', never 'etisalat'). */
    fun airtimeServiceId(network: String): String = when (network.trim().lowercase()) {
        "mtn" -> "mtn"
        "airtel" -> "airtel"
        "glo" -> "glo"
        "9mobile" -> "9mobile"
        else -> network.trim().lowercase()
    }

    /** Round cashback DOWN to the nearest kobo (2 decimal places), matching server behavior. */
    fun calculateCashbackFloor(amount: Double, cashbackPercent: Double): Double {
        if (!amount.isFinite() || !cashbackPercent.isFinite() || amount <= 0.0 || cashbackPercent <= 0.0) {
            return 0.0
        }
        return BigDecimal.valueOf(amount)
            .multiply(BigDecimal.valueOf(cashbackPercent))
            .divide(BigDecimal.valueOf(100), 2, RoundingMode.DOWN)
            .toDouble()
    }

    fun normalizeCableProvider(raw: String): String {
        val v = raw.trim().lowercase()
        return when {
            v.contains("dstv") -> "DStv"
            v.contains("gotv") -> "GOtv"
            v.contains("showmax") -> "Showmax"
            v.contains("startimes") || v.contains("star") -> "StarTimes"
            else -> raw.trim()
        }
    }

    fun normalizeExamCode(raw: String): String {
        val v = raw.trim().lowercase()
        return when {
            v.contains("waec") -> "WAEC"
            v.contains("neco") -> "NECO"
            v.contains("nabteb") -> "NABTEB"
            v.contains("jamb") -> "JAMB"
            else -> raw.trim().uppercase()
        }
    }

    fun normalizeDiscoCode(raw: String): String {
        val v = raw.trim().lowercase()
        return when {
            v.contains("aedc") || v.contains("abuja") -> "AEDC"
            v.contains("bedc") || v.contains("benin") -> "BEDC"
            v.contains("eedc") || v.contains("enugu") -> "EEDC"
            v.contains("ekedc") || v.contains("eko") -> "EKEDC"
            v.contains("ibedc") || v.contains("ibadan") -> "IBEDC"
            v.contains("ikedc") || v.contains("ikeja") -> "IKEDC"
            v.contains("kaedco") || v.contains("kaduna") -> "KAEDCO"
            v.contains("kedco") || v.contains("kano") -> "KEDCO"
            v.contains("phed") || v.contains("port") -> "PHED"
            v.contains("jed") || v.contains("jos") -> "JED"
            else -> raw.trim().uppercase()
        }
    }

    fun inferDataCategory(serviceId: String, rawCategory: String?): String {
        val cat = rawCategory?.trim().orEmpty()
        val combined = "$cat $serviceId".lowercase()
        return when {
            combined.contains("sme") -> "SME Data"
            combined.contains("corporate") || Regex("""\bcg\b|[_-]cg|\bc\.g\b""").containsMatchIn(combined) -> "Corporate"
            combined.contains("gift") || combined.contains("direct") -> "Gifting"
            cat.lowercase().contains("daily/weekly") || cat.lowercase().contains("daily & weekly") -> "Daily/Weekly"
            cat.lowercase() == "daily" -> "Daily"
            cat.lowercase() == "weekly" -> "Weekly"
            cat.lowercase().contains("month") -> "Monthly"
            cat.isNotBlank() -> cat
            else -> "Gifting"
        }
    }

    private fun isMonthlyValidity(validity: String): Boolean {
        val v = validity.trim().lowercase()
        if (v.isBlank()) return false
        if (v.contains("month") || v.contains("year") || v.contains("365")) return true
        val daysMatch = Regex("""(\d+)\s*day""").find(v)
        val days = daysMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        return days != null && days >= 28
    }

    private fun isDailyOrWeeklyValidity(validity: String): Boolean {
        val v = validity.trim().lowercase()
        if (v.isBlank()) return false
        if (v.contains("month") || v.contains("year") || v.contains("365")) return false
        if (v.contains("week") || v.contains("24 hr") || v.contains("48 hr") || v.contains("hr")) return true
        val daysMatch = Regex("""(\d+)\s*day""").find(v)
        val days = daysMatch?.groupValues?.getOrNull(1)?.toIntOrNull()
        return days != null && days in 1..21
    }

    fun dataPackageTabsFor(network: String, plans: List<DataPlan>): List<String> {
        val is9mobile = network.equals("9mobile", ignoreCase = true)
        val tabs = if (is9mobile) {
            mutableListOf("SME Data", "Corporate", "Gifting", "Monthly", "Daily")
        } else {
            mutableListOf("SME Data", "Corporate", "Gifting", "Monthly", "Daily/Weekly")
        }
        plans.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().forEach { cat ->
            val covered = tabs.any { it.equals(cat, true) } ||
                (cat.equals("SME", true)) ||
                (cat.equals("CG", true) || cat.equals("Corporate Gifting", true)) ||
                (cat.equals("Direct", true)) ||
                (!is9mobile && (cat.equals("Daily", true) || cat.equals("Weekly", true)))
            if (!covered) tabs.add(cat)
        }
        return tabs
    }

    fun filterDataPlansByTab(network: String, tab: String, plans: List<DataPlan>): List<DataPlan> {
        val t = tab.trim().lowercase()
        val is9mobile = network.equals("9mobile", ignoreCase = true)
        if (t == "corporate") {
            val corporatePlans = plans.filter { plan ->
                val cat = plan.category.trim().lowercase()
                cat == "corporate" || cat == "cg" || cat.contains("corporate")
            }
            if (corporatePlans.isNotEmpty()) return corporatePlans
            // Fall back to the network's live SME Data plans (same plans, prices, service_id, and plan code).
            return plans.filter { plan ->
                val cat = plan.category.trim().lowercase()
                cat == "sme data" || cat == "sme" || cat.contains("sme")
            }
        }
        return plans.filter { plan ->
            val cat = plan.category.trim().lowercase()
            when (t) {
                "sme data", "sme" -> cat == "sme data" || cat == "sme" || cat.contains("sme")
                "gifting" -> cat == "gifting" || cat == "direct" || cat.contains("gift")
                "monthly" -> cat == "monthly" || isMonthlyValidity(plan.validity)
                "daily/weekly" -> cat == "daily/weekly" || cat == "daily" || cat == "weekly" || isDailyOrWeeklyValidity(plan.validity)
                // 9mobile Daily stays strictly matched to explicit Daily rows so missing rows show "No data plans available".
                "daily" -> if (is9mobile) cat == "daily" else (cat == "daily" || isDailyOrWeeklyValidity(plan.validity))
                else -> cat == t
            }
        }
    }

    fun networkAccentColor(code: String): Color = when (code.trim().lowercase()) {
        "mtn" -> TelecomMtn
        "airtel" -> TelecomAirtel
        "glo" -> TelecomGlo
        "9mobile" -> Telecom9Mobile
        else -> BrandPrimary
    }

    fun badgeFor(code: String): ProviderBadgeInfo {
        val all = telecoms + discos + cableProviders + examProviders
        return all.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: ProviderBadgeInfo(code, code, code.take(4).uppercase(), BrandPrimary, Color.White)
    }

    fun accentForService(serviceType: String): Color = when (serviceType.uppercase()) {
        "AIRTIME" -> BrandPrimary
        "DATA" -> AccentCyan
        "ELECTRICITY" -> AccentGold
        "CABLE_TV" -> AccentPurple
        "EDUCATION" -> Color(0xFF1E3A8A)
        "WALLET_FUNDING" -> BrandSecondary
        else -> BrandPrimary
    }
}
