package com.whatsfork.app.util

/**
 * Formats WhatsApp JIDs and phone numbers cleanly for UI display,
 * while avoiding mangling WhatsApp internal LIDs (`@lid`) or group IDs (`@g.us`).
 */
object ContactPhoneFormatter {

    /**
     * Returns true if [raw] looks like an unsaved numeric phone number or raw JID
     * rather than a human-readable contact or group name.
     */
    fun isUnformattedNumericName(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return true
        val cleaned = raw.trim().removePrefix("+").replace(Regex("[\\s()-]"), "")
        return cleaned.length >= 7 && cleaned.all { it.isDigit() }
    }

    /**
     * Extracts canonical digits from a phone string or JID (`919899658554@s.whatsapp.net` -> `919899658554`).
     */
    fun extractDigits(input: String?): String {
        if (input.isNullOrBlank()) return ""
        val beforeAt = input.substringBefore("@")
        return beforeAt.filter { it.isDigit() }
    }

    /**
     * Normalizes a phone number into lookup keys (full digits + last 10 digits)
     * so Android device contacts (`+91 98996 58554`, `09899658554`, `9899658554`)
     * reliably match WhatsApp JIDs (`919899658554@s.whatsapp.net`).
     */
    fun phoneLookupKeys(raw: String?): List<String> {
        val digits = extractDigits(raw)
        if (digits.length < 7) return emptyList()
        val keys = mutableListOf(digits)
        val noLeadingZero = digits.trimStart('0')
        if (noLeadingZero.length >= 10 && noLeadingZero != digits) {
            keys.add(noLeadingZero)
        }
        if (digits.length > 10) {
            keys.add(digits.takeLast(10))
        }
        return keys.distinct()
    }

    /**
     * Formats a raw phone number (digits or `+digits`) for clean human reading.
     * - Indian 12-digit (`91XXXXXXXXXX`) -> `+91 XXXXX XXXXX`
     * - Indian 10-digit (`XXXXXXXXXX`) -> `+91 XXXXX XXXXX`
     * - NANP 11-digit (`1XXXXXXXXXX`) -> `+1 (XXX) XXX-XXXX`
     * - Other 11–13 digit E.164 -> `+<CC> <grouped>`
     * - 14+ digit WhatsApp LIDs -> left cleanly grouped without a bogus `+`
     */
    fun formatPhoneNumber(raw: String?, isLid: Boolean = false): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return ""
        val digits = extractDigits(trimmed)
        if (digits.isEmpty()) return trimmed

        // WhatsApp internal LIDs (14-15 digits or @lid) are not E.164 phone numbers
        if (isLid || trimmed.endsWith("@lid") || digits.length >= 14) {
            return "WhatsApp User • ${digits.takeLast(4)}"
        }

        return when {
            digits.length == 12 && digits.startsWith("91") ->
                "+91 ${digits.substring(2, 7)} ${digits.substring(7, 12)}"
            digits.length == 10 && digits[0] in '6'..'9' ->
                "+91 ${digits.substring(0, 5)} ${digits.substring(5, 10)}"
            digits.length == 11 && digits.startsWith("1") ->
                "+1 (${digits.substring(1, 4)}) ${digits.substring(4, 7)}-${digits.substring(7, 11)}"
            digits.length in 11..13 -> {
                val ccLen = if (digits.length == 11) 1 else 2
                val cc = digits.substring(0, ccLen)
                val rest = digits.substring(ccLen)
                val mid = rest.length / 2
                "+$cc ${rest.substring(0, mid)} ${rest.substring(mid)}"
            }
            digits.length in 7..10 -> {
                val mid = digits.length / 2
                "${digits.substring(0, mid)} ${digits.substring(mid)}"
            }
            else -> "+$digits"
        }
    }

    /**
     * Produces the cleanest display title for a chat row or chat header:
     * preserves saved contact/group names, formats raw phone numbers nicely,
     * and prevents raw `@lid` IDs from showing as `+150324543230071`.
     */
    fun formatChatTitle(displayName: String, jid: String, phoneNumber: String = ""): String {
        val isGroup = jid.endsWith("@g.us")
        val isLid = jid.endsWith("@lid")
        val trimmed = displayName.trim()

        if (isGroup) {
            return if (trimmed.isNotEmpty() && !isUnformattedNumericName(trimmed)) trimmed else "Group chat"
        }
        if (trimmed.isNotEmpty() && !isUnformattedNumericName(trimmed)) {
            return trimmed
        }
        val phoneDigits = extractDigits(phoneNumber)
        val hasRealPhone = phoneDigits.length in 7..13 && !phoneNumber.endsWith("@lid")
        if (hasRealPhone) {
            return formatPhoneNumber(phoneNumber, isLid = false)
        }
        val candidate = trimmed.ifBlank { jid.substringBefore("@") }
        val candidateDigits = extractDigits(candidate)
        val treatAsLid = isLid && (candidate.endsWith("@lid") || candidateDigits.length >= 14)
        return formatPhoneNumber(candidate, isLid = treatAsLid)
    }
}
