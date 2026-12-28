package com.example.core

import com.example.data.local.TransactionEntity

private val PLAN_KEYS = setOf(
    "plan", "plan id", "plan code", "plan name",
    "bundle", "bundle name", "package", "package name",
    "bouquet", "bouquet name", "variation", "variation code",
    "product", "product code", "product name", "exam", "tariff"
)

private val METER_TYPE_KEYS = setOf("meter type", "metertype")

private val SERVICE_ID_KEYS = setOf("service id", "serviceid")

private fun normalizeKey(raw: String): String =
    raw.lowercase().replace('_', ' ').replace('-', ' ').replace(Regex("\\s+"), " ").trim()

private fun isPureCode(value: String): Boolean {
    val clean = value.trim()
    return clean.isNotEmpty() && (clean.all(Char::isDigit) || Regex("^[A-Za-z0-9_-]{1,12}$").matches(clean) && clean.any(Char::isDigit))
}

private fun formatDataPlanLabel(plan: DataPlan): String {
    val size = plan.sizeLabel.trim()
    val validity = plan.validity.trim()
        .replace(Regex("^validity\\s*:\\s*", RegexOption.IGNORE_CASE), "")
        .trim()
    return when {
        size.isBlank() && validity.isNotBlank() && !validity.equals("Live plan", true) -> validity
        size.isBlank() -> plan.plan
        validity.isBlank() || validity.equals("Live plan", true) -> size
        size.contains(validity, ignoreCase = true) -> size
        else -> "$size - $validity"
    }
}

private fun formatDataPlanDetail(plan: DataPlan): String {
    val base = formatDataPlanLabel(plan)
    val cat = plan.category.trim()
    return if (cat.isNotBlank() && !base.contains(cat, ignoreCase = true)) {
        "$base ($cat)"
    } else {
        base
    }
}

private fun matchesNetwork(planNetwork: String, planServiceId: String, txProvider: String, txServiceId: String): Boolean {
    if (txServiceId.isNotBlank() && planServiceId.equals(txServiceId, ignoreCase = true)) return true
    if (txProvider.isBlank()) return true
    val normTx = ProviderCatalog.normalizeNetworkCode(txProvider)
    val normPlan = ProviderCatalog.normalizeNetworkCode(planNetwork.ifBlank { planServiceId })
    return normTx.equals(normPlan, ignoreCase = true) ||
        planServiceId.contains(normTx, ignoreCase = true)
}

private fun matchesCableProvider(planProvider: String, planServiceId: String, txProvider: String, txServiceId: String): Boolean {
    if (txServiceId.isNotBlank() && planServiceId.equals(txServiceId, ignoreCase = true)) return true
    if (txProvider.isBlank()) return true
    val normTx = ProviderCatalog.normalizeCableProvider(txProvider)
    val normPlan = ProviderCatalog.normalizeCableProvider(planProvider.ifBlank { planServiceId })
    return normTx.equals(normPlan, ignoreCase = true)
}

private fun matchesExamProvider(product: ExamProduct, txProvider: String, txServiceId: String): Boolean {
    if (txServiceId.isNotBlank() && product.serviceId.equals(txServiceId, ignoreCase = true)) return true
    if (txProvider.isBlank()) return true
    val normTx = ProviderCatalog.normalizeExamCode(txProvider)
    val normPlan = ProviderCatalog.normalizeExamCode(product.code.ifBlank { product.serviceId })
    return normTx.equals(normPlan, ignoreCase = true)
}

private fun isGenericTitle(title: String, provider: String, serviceType: String): Boolean {
    val t = title.removeSuffix(" Failed").removeSuffix(" failed").trim()
    if (t.isBlank()) return true
    val normT = t.lowercase().replace('_', ' ').replace(Regex("\\s+"), " ").trim()
    val normSvc = serviceType.lowercase().replace('_', ' ').replace(Regex("\\s+"), " ").trim()
    val normProv = provider.lowercase().replace('_', ' ').replace(Regex("\\s+"), " ").trim()
    if (normT in setOf("transaction", "vtu", "data", "airtime", "cable", "cable tv", "education", "exam", "exam pin", "electricity", "power", normSvc)) {
        return true
    }
    if (normProv.isNotBlank()) {
        val allowed = setOf(
            normProv,
            "$normProv data",
            "$normProv airtime",
            "$normProv cable",
            "$normProv cable tv",
            "$normProv tv",
            "$normProv education",
            "$normProv exam",
            "$normProv exam pin",
            "$normProv electricity",
            "$normProv power",
            "$normProv $normSvc"
        )
        if (normT in allowed) return true
    }
    return false
}

private fun displayProviderLabel(provider: String, serviceType: String): String {
    val clean = provider.trim()
    if (clean.isBlank()) return ""
    return when (serviceType.uppercase()) {
        "DATA", "AIRTIME" -> {
            when (ProviderCatalog.normalizeNetworkCode(clean)) {
                "GLO" -> "Glo"
                else -> ProviderCatalog.normalizeNetworkCode(clean)
            }
        }
        "CABLE_TV" -> ProviderCatalog.normalizeCableProvider(clean)
        "EDUCATION" -> ProviderCatalog.normalizeExamCode(clean)
        "ELECTRICITY" -> ProviderCatalog.normalizeDiscoCode(clean)
        else -> clean
    }
}

/**
 * Enriches a transaction from public.users.transaction_history using the live VTU catalog so
 * bare numeric plan IDs (like "491") and generic titles (like "Glo DATA") display readable
 * plan names (like "Glo 750 MB - 1 Day") across Home, History, and Receipt views.
 */
fun enrichTransactionWithCatalog(
    tx: TransactionEntity,
    dataPlans: List<DataPlan>,
    cablePlans: List<CablePlan>,
    examProducts: List<ExamProduct>
): TransactionEntity {
    val svc = tx.serviceType.uppercase()
    if (svc == "WALLET_FUNDING") return tx

    val planEntryIndex = tx.extraFields.indexOfFirst { (k, v) ->
        normalizeKey(k) in PLAN_KEYS && v.isNotBlank()
    }
    val rawPlanValue = if (planEntryIndex >= 0) tx.extraFields[planEntryIndex].second.trim() else ""
    val txServiceId = tx.extraFields.firstOrNull { (k, _) ->
        normalizeKey(k) in SERVICE_ID_KEYS
    }?.second?.trim().orEmpty()
    val meterType = tx.extraFields.firstOrNull { (k, _) ->
        normalizeKey(k) in METER_TYPE_KEYS
    }?.second?.trim().orEmpty()

    val candidateCode = rawPlanValue.ifBlank {
        tx.tokenOrDetails?.trim()?.takeIf { isPureCode(it) }.orEmpty()
    }

    var resolvedShortPlan: String? = null
    var resolvedDetailPlan: String? = null

    when (svc) {
        "DATA" -> {
            val matched = if (candidateCode.isNotBlank()) {
                dataPlans.firstOrNull {
                    it.plan.equals(candidateCode, true) && matchesNetwork(it.network, it.serviceId, tx.provider, txServiceId)
                } ?: dataPlans.firstOrNull {
                    it.id.equals(candidateCode, true) && matchesNetwork(it.network, it.serviceId, tx.provider, txServiceId)
                } ?: dataPlans.firstOrNull {
                    it.plan.equals(candidateCode, true) && kotlin.math.abs(it.price - tx.amount) < 0.01
                } ?: dataPlans.filter { it.plan.equals(candidateCode, true) }.singleOrNull()
            } else if (tx.amount > 0.0 && tx.provider.isNotBlank()) {
                dataPlans.filter {
                    matchesNetwork(it.network, it.serviceId, tx.provider, txServiceId) &&
                        kotlin.math.abs(it.price - tx.amount) < 0.01
                }.singleOrNull()
            } else null

            if (matched != null) {
                resolvedShortPlan = formatDataPlanLabel(matched)
                resolvedDetailPlan = formatDataPlanDetail(matched)
            } else if (rawPlanValue.isNotBlank() && !isPureCode(rawPlanValue)) {
                resolvedShortPlan = rawPlanValue
                resolvedDetailPlan = rawPlanValue
            }
        }
        "CABLE_TV" -> {
            val matched = if (candidateCode.isNotBlank()) {
                cablePlans.firstOrNull {
                    it.plan.equals(candidateCode, true) && matchesCableProvider(it.provider, it.serviceId, tx.provider, txServiceId)
                } ?: cablePlans.firstOrNull {
                    it.id.equals(candidateCode, true) && matchesCableProvider(it.provider, it.serviceId, tx.provider, txServiceId)
                } ?: cablePlans.filter { it.plan.equals(candidateCode, true) }.singleOrNull()
            } else if (tx.amount > 0.0 && tx.provider.isNotBlank()) {
                cablePlans.filter {
                    matchesCableProvider(it.provider, it.serviceId, tx.provider, txServiceId) &&
                        kotlin.math.abs(it.price - tx.amount) < 0.01
                }.singleOrNull()
            } else null

            if (matched != null) {
                resolvedShortPlan = matched.name.trim()
                resolvedDetailPlan = matched.name.trim()
            } else if (rawPlanValue.isNotBlank() && !isPureCode(rawPlanValue)) {
                resolvedShortPlan = rawPlanValue
                resolvedDetailPlan = rawPlanValue
            }
        }
        "EDUCATION" -> {
            val matched = if (candidateCode.isNotBlank()) {
                examProducts.firstOrNull {
                    (it.plan.equals(candidateCode, true) || it.code.equals(candidateCode, true) || it.id.equals(candidateCode, true)) &&
                        matchesExamProvider(it, tx.provider, txServiceId)
                } ?: examProducts.filter {
                    it.plan.equals(candidateCode, true) || it.code.equals(candidateCode, true)
                }.singleOrNull()
            } else if (tx.provider.isNotBlank()) {
                examProducts.filter { matchesExamProvider(it, tx.provider, txServiceId) }.singleOrNull()
            } else null

            if (matched != null) {
                resolvedShortPlan = matched.name.trim()
                resolvedDetailPlan = matched.name.trim()
            } else if (rawPlanValue.isNotBlank() && !isPureCode(rawPlanValue)) {
                resolvedShortPlan = rawPlanValue
                resolvedDetailPlan = rawPlanValue
            }
        }
        "ELECTRICITY" -> {
            if (meterType.isNotBlank()) {
                val formatted = meterType.replaceFirstChar { it.uppercase() }
                resolvedShortPlan = formatted
                resolvedDetailPlan = formatted
            }
        }
    }

    val failedSuffix = if (tx.title.endsWith(" Failed", ignoreCase = true)) " Failed" else ""
    val provLabel = displayProviderLabel(tx.provider, svc)
    val newTitle = if (isGenericTitle(tx.title, tx.provider, svc)) {
        val candidateTitle = when {
            !resolvedShortPlan.isNullOrBlank() -> {
                if (provLabel.isNotBlank() && !resolvedShortPlan.contains(provLabel, ignoreCase = true)) {
                    "$provLabel $resolvedShortPlan"
                } else {
                    resolvedShortPlan
                }
            }
            svc == "AIRTIME" && provLabel.isNotBlank() -> "$provLabel Airtime"
            svc == "ELECTRICITY" && provLabel.isNotBlank() -> "$provLabel Electricity"
            svc == "DATA" && provLabel.isNotBlank() -> "$provLabel Data"
            svc == "CABLE_TV" && provLabel.isNotBlank() -> "$provLabel Cable TV"
            svc == "EDUCATION" && provLabel.isNotBlank() -> "$provLabel Exam PIN"
            else -> tx.title.ifBlank { "Transaction" }
        }
        "$candidateTitle$failedSuffix"
    } else {
        tx.title
    }

    val newExtraFields = if (!resolvedDetailPlan.isNullOrBlank()) {
        val updated = tx.extraFields.toMutableList()
        val existingIdx = updated.indexOfFirst { (k, _) -> normalizeKey(k) in PLAN_KEYS }
        if (existingIdx >= 0) {
            updated[existingIdx] = "Plan" to resolvedDetailPlan
            // Remove duplicate plan/plan id rows if the backend included both.
            var i = updated.lastIndex
            while (i > existingIdx) {
                if (normalizeKey(updated[i].first) in PLAN_KEYS) {
                    updated.removeAt(i)
                }
                i--
            }
        } else if (svc in setOf("DATA", "CABLE_TV", "EDUCATION")) {
            updated.add(0, "Plan" to resolvedDetailPlan)
        }
        updated
    } else {
        tx.extraFields
    }

    val newTokenOrDetails = when {
        !resolvedDetailPlan.isNullOrBlank() &&
            tx.tokenOrDetails != null &&
            rawPlanValue.isNotBlank() &&
            tx.tokenOrDetails.trim().equals(rawPlanValue, ignoreCase = true) -> resolvedDetailPlan
        else -> tx.tokenOrDetails
    }

    return if (newTitle == tx.title && newExtraFields == tx.extraFields && newTokenOrDetails == tx.tokenOrDetails) {
        tx
    } else {
        tx.copy(
            title = newTitle,
            extraFields = newExtraFields,
            tokenOrDetails = newTokenOrDetails
        )
    }
}

fun enrichTransactionsWithCatalog(
    transactions: List<TransactionEntity>,
    dataPlans: List<DataPlan>,
    cablePlans: List<CablePlan>,
    examProducts: List<ExamProduct>
): List<TransactionEntity> {
    if (transactions.isEmpty()) return transactions
    return transactions.map { enrichTransactionWithCatalog(it, dataPlans, cablePlans, examProducts) }
}
