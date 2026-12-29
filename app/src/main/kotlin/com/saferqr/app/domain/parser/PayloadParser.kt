package com.saferqr.app.domain.parser

import com.saferqr.app.domain.model.BarcodeFormatType
import com.saferqr.app.domain.model.InspectionResult
import com.saferqr.app.domain.model.ParsedPayload
import com.saferqr.app.domain.model.PayloadCategory
import com.saferqr.app.domain.model.UrlQueryParam
import com.saferqr.app.domain.security.SecurityAnalyzer
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object PayloadParser {
    private val trackingParamPrefixes = listOf("utm_", "mtm_", "pk_", "hsa_", "oly_")
    private val trackingParamNames = setOf(
        "fbclid",
        "gclid",
        "dclid",
        "gbraid",
        "wbraid",
        "msclkid",
        "yclid",
        "ttclid",
        "twclid",
        "mc_cid",
        "mc_eid",
        "igshid",
        "si",
        "ref",
        "ref_src",
        "ref_url",
        "spm",
        "mkt_tok",
        "_hsenc",
        "_hsmi",
        "vero_id",
        "wickedid",
    )

    private val menuKeywords = listOf(
        "menu",
        "toasttab",
        "clover.com",
        "square.site",
        "opentable",
        "order.online",
        "chownow",
        "olo.com",
        "bento",
        "untappd",
        "singleplatform",
        "menupages",
        "ubereats",
        "doordash",
        "wolt",
        "tabit",
    )

    private val dangerousOrSpecialSchemes = setOf(
        "http",
        "https",
        "javascript",
        "data",
        "file",
        "intent",
        "vbscript",
        "ftp",
        "upi",
        "bitcoin",
        "ethereum",
        "market",
    )

    fun inspect(
        rawPayload: String,
        format: BarcodeFormatType = BarcodeFormatType.QR_CODE,
    ): InspectionResult {
        val trimmed = rawPayload.trim()
        val parsed = parse(trimmed, format)
        val category = inferCategory(parsed, trimmed)
        val security = SecurityAnalyzer.analyze(parsed, trimmed)
        return InspectionResult(
            rawPayload = rawPayload,
            format = format,
            parsed = parsed,
            suggestedCategory = category,
            security = security,
        )
    }

    fun parse(
        raw: String,
        format: BarcodeFormatType = BarcodeFormatType.QR_CODE,
    ): ParsedPayload {
        val trimmed = raw.trim()

        if (format.isProductFormat && !trimmed.contains("://")) {
            return parseProduct(trimmed, format)
        }

        val upper = trimmed.uppercase()

        return when {
            upper.startsWith("WIFI:") -> parseWifi(trimmed)
            upper.startsWith("BEGIN:VCARD") -> parseVCard(trimmed)
            upper.startsWith("MECARD:") -> parseMeCard(trimmed)
            upper.startsWith("MATMSG:") -> parseMatMsg(trimmed)
            upper.startsWith("MAILTO:") -> parseMailto(trimmed)
            upper.startsWith("SMSTO:") || upper.startsWith("SMS:") -> parseSms(trimmed)
            upper.startsWith("TEL:") -> parsePhone(trimmed)
            upper.startsWith("GEO:") -> parseGeo(trimmed)
            looksLikeUrl(trimmed) -> parseUrl(trimmed)
            looksLikeStandaloneBarcode(trimmed) -> parseProduct(trimmed, guessProductFormat(trimmed))
            else -> ParsedPayload.PlainTextPayload(trimmed)
        }
    }

    private fun parseProduct(code: String, format: BarcodeFormatType): ParsedPayload.ProductPayload {
        val checkValid = if (code.length in setOf(8, 12, 13, 14) && code.all { it.isDigit() }) {
            BarcodeValidators.isValidGtinCheckDigit(code)
        } else {
            null
        }
        val country = if (code.length == 13) BarcodeValidators.gs1CountryHint(code) else null
        return ParsedPayload.ProductPayload(
            code = code,
            format = format,
            isValidCheckDigit = checkValid,
            countryHint = country,
        )
    }

    private fun looksLikeStandaloneBarcode(text: String): Boolean {
        return text.length in setOf(8, 12, 13, 14) && text.all { it.isDigit() }
    }

    private fun guessProductFormat(code: String): BarcodeFormatType = when (code.length) {
        8 -> BarcodeFormatType.EAN_8
        12 -> BarcodeFormatType.UPC_A
        13 -> BarcodeFormatType.EAN_13
        else -> BarcodeFormatType.CODE_128
    }

    private fun looksLikeUrl(text: String): Boolean {
        if (text.contains('\n') || text.contains(' ')) return false
        val colonIdx = text.indexOf(':')
        if (colonIdx > 0) {
            val scheme = text.substring(0, colonIdx).lowercase()
            if (scheme in dangerousOrSpecialSchemes) return true
            if (text.contains("://")) return true
        }
        // Bare domain like bit.ly/abc or www.example.com
        val lower = text.lowercase()
        if (lower.startsWith("www.")) return true
        val firstSegment = lower.substringBefore('/')
        return firstSegment in SecurityAnalyzer.knownShortenerDomains
    }

    internal fun parseUrl(raw: String): ParsedPayload.UrlPayload {
        val normalized = if (!raw.contains(":")) "https://$raw" else raw
        val scheme = normalized.substringBefore(':').lowercase()
        val isHttpWeb = scheme == "http" || scheme == "https"

        val uri = runCatching { URI(normalized) }.getOrNull()
        val host = (uri?.host ?: extractHostFallback(normalized)).orEmpty()
        val port = uri?.port?.takeIf { it != -1 }
        val path = uri?.rawPath.orEmpty()
        val fragment = uri?.rawFragment
        val userInfo = uri?.rawUserInfo
        val rawQuery = uri?.rawQuery

        val params = parseQueryParams(rawQuery)
        val cleanUrl = buildCleanUrl(normalized, params)
        val isShortener = SecurityAnalyzer.isKnownShortener(host)

        return ParsedPayload.UrlPayload(
            rawUrl = raw,
            scheme = scheme,
            host = host,
            port = port,
            path = path,
            fragment = fragment,
            userInfo = userInfo,
            queryParams = params,
            cleanUrl = cleanUrl,
            isShortener = isShortener,
            isHttpWebUrl = isHttpWeb,
        )
    }

    private fun extractHostFallback(url: String): String? {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = "")
        if (afterScheme.isBlank()) return null
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val withoutCreds = authority.substringAfterLast('@')
        return withoutCreds.substringBefore(':').ifBlank { null }
    }

    private fun parseQueryParams(rawQuery: String?): List<UrlQueryParam> {
        if (rawQuery.isNullOrBlank()) return emptyList()
        return rawQuery.split('&')
            .filter { it.isNotBlank() }
            .map { pair ->
                val idx = pair.indexOf('=')
                val rawKey = if (idx >= 0) pair.substring(0, idx) else pair
                val rawVal = if (idx >= 0) pair.substring(idx + 1) else ""
                val key = decodeComponent(rawKey)
                val value = decodeComponent(rawVal)
                UrlQueryParam(
                    key = key,
                    value = value,
                    isTracking = isTrackingParam(key),
                )
            }
    }

    private fun isTrackingParam(key: String): Boolean {
        val lower = key.lowercase()
        return lower in trackingParamNames || trackingParamPrefixes.any { lower.startsWith(it) }
    }

    private fun buildCleanUrl(url: String, params: List<UrlQueryParam>): String {
        if (params.none { it.isTracking }) return url
        val base = url.substringBefore('?')
        val fragment = if ('#' in url) "#" + url.substringAfter('#') else ""
        val kept = params.filterNot { it.isTracking }
        if (kept.isEmpty()) return base + fragment
        val query = kept.joinToString("&") { p ->
            if (p.value.isEmpty()) p.key else "${p.key}=${p.value}"
        }
        return "$base?$query$fragment"
    }

    private fun decodeComponent(value: String): String {
        return runCatching {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        }.getOrDefault(value)
    }

    internal fun parseWifi(raw: String): ParsedPayload.WifiPayload {
        val body = raw.substringAfter(':')
        val tokens = splitEscaped(body, ';')
        var ssid = ""
        var password = ""
        var security = "Open"
        var hidden = false

        for (token in tokens) {
            if (token.isBlank()) continue
            val colonIdx = token.indexOf(':')
            if (colonIdx <= 0) continue
            val key = token.substring(0, colonIdx).uppercase()
            val value = unescapeWifi(token.substring(colonIdx + 1))
            when (key) {
                "S" -> ssid = value
                "P" -> password = value
                "T" -> security = when (value.uppercase()) {
                    "WPA", "WPA2", "WPA/WPA2" -> "WPA/WPA2"
                    "WPA3", "SAE" -> "WPA3"
                    "WEP" -> "WEP"
                    "NOPASS", "" -> "Open"
                    else -> value
                }
                "H" -> hidden = value.equals("true", ignoreCase = true) || value == "1"
            }
        }
        if (password.isBlank() && security == "WPA/WPA2") {
            security = "Open"
        }

        return ParsedPayload.WifiPayload(
            ssid = ssid,
            password = password,
            securityType = security,
            isHidden = hidden,
        )
    }

    private fun splitEscaped(input: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaped = false
        for (ch in input) {
            when {
                escaped -> {
                    current.append('\\').append(ch)
                    escaped = false
                }
                ch == '\\' -> escaped = true
                ch == delimiter -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        if (escaped) current.append('\\')
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private fun unescapeWifi(value: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < value.length) {
            if (value[i] == '\\' && i + 1 < value.length) {
                sb.append(value[i + 1])
                i += 2
            } else {
                sb.append(value[i])
                i += 1
            }
        }
        return sb.toString()
    }

    internal fun parseVCard(raw: String): ParsedPayload.VCardPayload {
        // Unfold RFC 6350 folded lines (CRLF + space/tab)
        val unfolded = raw.replace(Regex("\r?\n[ \t]"), "")
        val lines = unfolded.lines()

        var fullName = ""
        var structuredName = ""
        var org: String? = null
        var title: String? = null
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        val addresses = mutableListOf<String>()
        val urls = mutableListOf<String>()
        var note: String? = null

        for (line in lines) {
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val propertyPart = line.substring(0, colonIdx)
            val value = line.substring(colonIdx + 1).trim()
            if (value.isBlank()) continue

            val propName = propertyPart.substringBefore(';').substringAfterLast('.').uppercase()
            when (propName) {
                "FN" -> fullName = value
                "N" -> {
                    val parts = value.split(';').filter { it.isNotBlank() }
                    if (parts.size >= 2) {
                        structuredName = "${parts[1]} ${parts[0]}".trim()
                    } else if (parts.size == 1) {
                        structuredName = parts[0]
                    }
                }
                "ORG" -> org = value.replace(';', ' ').trim()
                "TITLE" -> title = value
                "TEL" -> phones.add(value)
                "EMAIL" -> emails.add(value)
                "ADR" -> addresses.add(value.split(';').filter { it.isNotBlank() }.joinToString(", "))
                "URL" -> urls.add(value)
                "NOTE" -> note = value.replace("\\n", "\n")
            }
        }

        return ParsedPayload.VCardPayload(
            fullName = fullName.ifBlank { structuredName },
            organization = org,
            title = title,
            phones = phones,
            emails = emails,
            addresses = addresses,
            urls = urls,
            note = note,
        )
    }

    internal fun parseMeCard(raw: String): ParsedPayload.VCardPayload {
        val body = raw.substringAfter(':')
        val tokens = splitEscaped(body, ';')
        var name = ""
        var org: String? = null
        val phones = mutableListOf<String>()
        val emails = mutableListOf<String>()
        val addresses = mutableListOf<String>()
        val urls = mutableListOf<String>()
        var note: String? = null

        for (token in tokens) {
            val idx = token.indexOf(':')
            if (idx <= 0) continue
            val key = token.substring(0, idx).uppercase()
            val value = unescapeWifi(token.substring(idx + 1)).trim()
            if (value.isBlank()) continue
            when (key) {
                "N" -> {
                    val parts = value.split(',')
                    name = if (parts.size >= 2) "${parts[1].trim()} ${parts[0].trim()}" else value
                }
                "ORG" -> org = value
                "TEL" -> phones.add(value)
                "EMAIL" -> emails.add(value)
                "ADR" -> addresses.add(value)
                "URL" -> urls.add(value)
                "NOTE" -> note = value
            }
        }

        return ParsedPayload.VCardPayload(
            fullName = name,
            organization = org,
            title = null,
            phones = phones,
            emails = emails,
            addresses = addresses,
            urls = urls,
            note = note,
        )
    }

    private fun parseMailto(raw: String): ParsedPayload.EmailPayload {
        val body = raw.substringAfter(':')
        val address = decodeComponent(body.substringBefore('?'))
        val query = if ('?' in body) body.substringAfter('?') else null
        val params = parseQueryParams(query).associateBy { it.key.lowercase() }
        return ParsedPayload.EmailPayload(
            address = address,
            subject = params["subject"]?.value,
            body = params["body"]?.value,
        )
    }

    private fun parseMatMsg(raw: String): ParsedPayload.EmailPayload {
        val body = raw.substringAfter(':')
        val tokens = splitEscaped(body, ';')
        var to = ""
        var subject: String? = null
        var msgBody: String? = null
        for (token in tokens) {
            val idx = token.indexOf(':')
            if (idx <= 0) continue
            val key = token.substring(0, idx).uppercase()
            val value = unescapeWifi(token.substring(idx + 1))
            when (key) {
                "TO" -> to = value
                "SUB" -> subject = value
                "BODY" -> msgBody = value
            }
        }
        return ParsedPayload.EmailPayload(address = to, subject = subject, body = msgBody)
    }

    private fun parseSms(raw: String): ParsedPayload.SmsPayload {
        val afterScheme = raw.substringAfter(':')
        val parts = afterScheme.split(':', limit = 2)
        return ParsedPayload.SmsPayload(
            number = parts.getOrNull(0).orEmpty(),
            message = parts.getOrNull(1)?.takeIf { it.isNotBlank() },
        )
    }

    private fun parsePhone(raw: String): ParsedPayload.PhonePayload {
        return ParsedPayload.PhonePayload(number = raw.substringAfter(':').trim())
    }

    private fun parseGeo(raw: String): ParsedPayload.GeoPayload {
        val body = raw.substringAfter(':')
        val coordsPart = body.substringBefore('?')
        val queryPart = if ('?' in body) body.substringAfter('?') else null
        val coords = coordsPart.split(',')
        val lat = coords.getOrNull(0)?.toDoubleOrNull() ?: 0.0
        val lon = coords.getOrNull(1)?.toDoubleOrNull() ?: 0.0
        val query = parseQueryParams(queryPart).firstOrNull { it.key.equals("q", ignoreCase = true) }?.value
        return ParsedPayload.GeoPayload(latitude = lat, longitude = lon, query = query)
    }

    internal fun inferCategory(parsed: ParsedPayload, raw: String): PayloadCategory = when (parsed) {
        is ParsedPayload.WifiPayload -> PayloadCategory.WIFI
        is ParsedPayload.VCardPayload -> PayloadCategory.CONTACT
        is ParsedPayload.ProductPayload -> PayloadCategory.PRODUCT
        is ParsedPayload.UrlPayload -> {
            val lower = raw.lowercase()
            if (menuKeywords.any { it in lower }) PayloadCategory.MENU else PayloadCategory.LINK
        }
        else -> PayloadCategory.OTHER
    }
}
