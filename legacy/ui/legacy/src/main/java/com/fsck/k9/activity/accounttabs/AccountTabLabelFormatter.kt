package com.fsck.k9.activity.accounttabs

import java.util.Locale

internal object AccountTabLabelFormatter {

    private val knownDomainLabels = mapOf(
        "qq.com" to "QQ",
        "vip.qq.com" to "QQ",
        "foxmail.com" to "Foxmail",
        "gmail.com" to "Gmail",
        "googlemail.com" to "Gmail",
        "163.com" to "163",
        "126.com" to "126",
        "yeah.net" to "Yeah",
        "outlook.com" to "Outlook",
        "outlook.cn" to "Outlook",
        "hotmail.com" to "Outlook",
        "live.com" to "Outlook",
        "msn.com" to "Outlook",
        "icloud.com" to "iCloud",
        "me.com" to "iCloud",
        "mac.com" to "iCloud",
        "yahoo.com" to "Yahoo",
        "yahoo.co.jp" to "Yahoo",
        "yahoo.co.uk" to "Yahoo",
        "ymail.com" to "Yahoo",
        "proton.me" to "Proton",
        "protonmail.com" to "Proton",
        "pm.me" to "Proton",
        "sina.com" to "Sina",
        "sina.cn" to "Sina",
        "sohu.com" to "Sohu",
        "aliyun.com" to "Aliyun",
        "139.com" to "139",
        "189.cn" to "189",
        "fastmail.com" to "Fastmail",
        "feishu.cn" to "Feishu",
        "larksuite.com" to "Lark",
    )

    fun formatLabels(
        accounts: List<AccountTabSource>,
        fallbackLabel: String = DEFAULT_FALLBACK_LABEL,
    ): Map<String, String> {
        if (accounts.isEmpty()) return emptyMap()

        val baseLabels = accounts.associate { account ->
            account.uuid to resolveBaseLabel(account, fallbackLabel)
        }

        val groupedByNormalizedBase = accounts.groupBy { account ->
            baseLabels.getValue(account.uuid).lowercase(Locale.ROOT)
        }

        val resolved = LinkedHashMap<String, String>(accounts.size)
        for (group in groupedByNormalizedBase.values) {
            if (group.size == 1) {
                val single = group.first()
                resolved[single.uuid] = baseLabels.getValue(single.uuid)
            } else {
                disambiguateGroup(group, baseLabels, resolved)
            }
        }
        return resolved
    }

    private fun resolveBaseLabel(account: AccountTabSource, fallbackLabel: String): String {
        val email = account.email.trim()
        val customName = account.customName?.trim()
        if (!customName.isNullOrEmpty() && !customName.equals(email, ignoreCase = true)) {
            return customName
        }

        val atIndex = email.lastIndexOf('@')
        if (atIndex <= 0 || atIndex == email.lastIndex) {
            return email.ifEmpty { fallbackLabel }
        }

        val localPart = email.substring(0, atIndex)
        val domain = email.substring(atIndex + 1).lowercase(Locale.ROOT)

        knownDomainLabels[domain]?.let { return it }

        val domainSegments = domain.split('.').filter { it.isNotEmpty() }
        val primarySegment = when {
            domainSegments.size >= 3 && domainSegments.first() in IGNORED_SUBDOMAINS -> domainSegments[1]
            domainSegments.isNotEmpty() -> domainSegments.first()
            else -> ""
        }

        return if (primarySegment.isNotEmpty()) {
            primarySegment.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
            }
        } else {
            localPart.ifEmpty { fallbackLabel }
        }
    }

    private fun disambiguateGroup(
        group: List<AccountTabSource>,
        baseLabels: Map<String, String>,
        output: MutableMap<String, String>,
    ) {
        val locals = group.associate { it.uuid to extractLocalPart(it.email) }

        val shortCandidates = group.associate { account ->
            val base = baseLabels.getValue(account.uuid)
            val local = locals.getValue(account.uuid)
            val suffix = formatShortLocalSuffix(local, useTail = false)
            account.uuid to combineLabel(base, suffix)
        }
        if (areAllUnique(shortCandidates.values)) {
            output.putAll(shortCandidates)
            return
        }

        val tailCandidates = group.associate { account ->
            val base = baseLabels.getValue(account.uuid)
            val local = locals.getValue(account.uuid)
            val suffix = formatShortLocalSuffix(local, useTail = true)
            account.uuid to combineLabel(base, suffix)
        }
        if (areAllUnique(tailCandidates.values)) {
            output.putAll(tailCandidates)
            return
        }

        val fullLocalCandidates = group.associate { account ->
            val base = baseLabels.getValue(account.uuid)
            val local = locals.getValue(account.uuid)
            account.uuid to combineLabel(base, local)
        }
        if (areAllUnique(fullLocalCandidates.values)) {
            output.putAll(fullLocalCandidates)
            return
        }

        val emailCandidates = group.associate { account ->
            val email = account.email.trim()
            account.uuid to email.ifEmpty { baseLabels.getValue(account.uuid) }
        }
        if (areAllUnique(emailCandidates.values)) {
            output.putAll(emailCandidates)
            return
        }

        val duplicateCounts = HashMap<String, Int>()
        for (account in group) {
            val base = emailCandidates.getValue(account.uuid)
            val key = base.lowercase(Locale.ROOT)
            val occurrence = (duplicateCounts[key] ?: 0) + 1
            duplicateCounts[key] = occurrence
            output[account.uuid] = if (occurrence == 1) base else "$base ($occurrence)"
        }
    }

    private fun extractLocalPart(email: String): String {
        val trimmed = email.trim()
        val atIndex = trimmed.lastIndexOf('@')
        return if (atIndex > 0) trimmed.substring(0, atIndex) else trimmed
    }

    private fun formatShortLocalSuffix(localPart: String, useTail: Boolean): String {
        if (localPart.isEmpty()) return ""
        val isAllDigits = localPart.all { it in '0'..'9' }
        return when {
            isAllDigits && localPart.length > NUMERIC_SUFFIX_LENGTH -> {
                if (useTail) localPart.takeLast(NUMERIC_SUFFIX_LENGTH) else localPart.take(NUMERIC_SUFFIX_LENGTH)
            }
            localPart.length > MAX_LOCAL_SUFFIX_LENGTH -> {
                if (useTail) localPart.takeLast(MAX_LOCAL_SUFFIX_LENGTH) else localPart.take(MAX_LOCAL_SUFFIX_LENGTH)
            }
            else -> localPart
        }
    }

    private fun combineLabel(base: String, suffix: String): String {
        return if (suffix.isEmpty() || base.equals(suffix, ignoreCase = true)) {
            base
        } else {
            "$base·$suffix"
        }
    }

    private fun areAllUnique(labels: Collection<String>): Boolean {
        val seen = HashSet<String>(labels.size)
        for (label in labels) {
            if (!seen.add(label.lowercase(Locale.ROOT))) {
                return false
            }
        }
        return true
    }

    private const val DEFAULT_FALLBACK_LABEL = "Mail"
    private const val NUMERIC_SUFFIX_LENGTH = 4
    private const val MAX_LOCAL_SUFFIX_LENGTH = 8
    private val IGNORED_SUBDOMAINS = setOf("mail", "vip", "mx", "webmail", "imap")
}
