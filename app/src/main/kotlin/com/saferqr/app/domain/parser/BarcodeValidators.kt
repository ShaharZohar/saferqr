package com.saferqr.app.domain.parser

/**
 * GS1 GTIN check-digit validator and EAN-13 country prefix helper.
 * Initial draft assisted by local Ollama (qwen2.5:7b) and verified for right-to-left GS1 weighting.
 */
object BarcodeValidators {
    private val validGtinLengths = setOf(8, 12, 13, 14)

    fun isValidGtinCheckDigit(code: String): Boolean {
        if (code.length !in validGtinLengths || !code.all { it.isDigit() }) return false

        val checkDigit = code.last().digitToInt()
        val payload = code.dropLast(1)

        // GS1 modulo-10 weights alternate 3, 1, 3, 1... moving right-to-left from check digit
        var sum = 0
        for (i in payload.indices) {
            val digitFromRight = payload[payload.lastIndex - i].digitToInt()
            val weight = if (i % 2 == 0) 3 else 1
            sum += digitFromRight * weight
        }

        val expected = (10 - (sum % 10)) % 10
        return expected == checkDigit
    }

    fun gs1CountryHint(ean13: String): String? {
        if (ean13.length != 13 || !ean13.all { it.isDigit() }) return null
        val prefix = ean13.substring(0, 3).toIntOrNull() ?: return null
        return when (prefix) {
            in 0..139 -> "US / Canada"
            in 300..379 -> "France"
            in 400..440 -> "Germany"
            in 450..459, in 490..499 -> "Japan"
            in 460..469 -> "Russia"
            in 500..509 -> "United Kingdom"
            in 690..699 -> "China"
            729 -> "Israel"
            in 800..839 -> "Italy"
            in 840..849 -> "Spain"
            in 870..879 -> "Netherlands"
            880 -> "South Korea"
            in 930..939 -> "Australia"
            978, 979 -> "Bookland (ISBN)"
            else -> null
        }
    }
}
