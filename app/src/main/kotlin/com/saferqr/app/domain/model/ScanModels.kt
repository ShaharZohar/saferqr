package com.saferqr.app.domain.model

import kotlinx.serialization.Serializable

enum class BarcodeFormatType(val label: String, val isProductFormat: Boolean = false) {
    QR_CODE("QR Code"),
    EAN_13("EAN-13", isProductFormat = true),
    EAN_8("EAN-8", isProductFormat = true),
    UPC_A("UPC-A", isProductFormat = true),
    UPC_E("UPC-E", isProductFormat = true),
    CODE_128("Code 128", isProductFormat = true),
    CODE_39("Code 39", isProductFormat = true),
    CODE_93("Code 93", isProductFormat = true),
    ITF("ITF", isProductFormat = true),
    CODABAR("Codabar", isProductFormat = true),
    DATA_MATRIX("Data Matrix"),
    PDF_417("PDF417"),
    AZTEC("Aztec"),
    MANUAL("Manual Input"),
    UNKNOWN("Barcode"),
}

enum class PayloadCategory(val label: String) {
    LINK("Links"),
    WIFI("Wi-Fi"),
    MENU("Menus"),
    PRODUCT("Products"),
    CONTACT("Contacts"),
    OTHER("Other"),
}

enum class RiskLevel(val label: String) {
    SAFE("Low Risk"),
    CAUTION("Review Carefully"),
    DANGEROUS("High Risk"),
}

@Serializable
data class SecurityFinding(
    val title: String,
    val detail: String,
    val severity: RiskLevel,
)

data class SecurityAssessment(
    val riskLevel: RiskLevel,
    val summary: String,
    val findings: List<SecurityFinding>,
)

data class UrlQueryParam(
    val key: String,
    val value: String,
    val isTracking: Boolean,
)

sealed interface ParsedPayload {
    val typeLabel: String
    val displayTitle: String
    val displaySubtitle: String

    data class UrlPayload(
        val rawUrl: String,
        val scheme: String,
        val host: String,
        val port: Int?,
        val path: String,
        val fragment: String?,
        val userInfo: String?,
        val queryParams: List<UrlQueryParam>,
        val cleanUrl: String,
        val isShortener: Boolean,
        val isHttpWebUrl: Boolean,
    ) : ParsedPayload {
        override val typeLabel: String = if (isShortener) "Shortened URL" else "Web Link"
        override val displayTitle: String = host.ifBlank { rawUrl.take(48) }
        override val displaySubtitle: String = buildString {
            append(scheme.lowercase())
            append("://")
            append(host)
            if (path.isNotBlank() && path != "/") append(path)
        }.ifBlank { rawUrl }
    }

    data class WifiPayload(
        val ssid: String,
        val password: String,
        val securityType: String,
        val isHidden: Boolean,
    ) : ParsedPayload {
        override val typeLabel: String = "Wi-Fi Network"
        override val displayTitle: String = ssid.ifBlank { "Unnamed Network" }
        override val displaySubtitle: String = buildString {
            append(securityType)
            if (isHidden) append(" • Hidden")
        }
    }

    data class VCardPayload(
        val fullName: String,
        val organization: String?,
        val title: String?,
        val phones: List<String>,
        val emails: List<String>,
        val addresses: List<String>,
        val urls: List<String>,
        val note: String?,
    ) : ParsedPayload {
        override val typeLabel: String = "Contact Card"
        override val displayTitle: String = fullName.ifBlank {
            organization ?: emails.firstOrNull() ?: phones.firstOrNull() ?: "Contact"
        }
        override val displaySubtitle: String = listOfNotNull(
            title?.takeIf { it.isNotBlank() },
            organization?.takeIf { it.isNotBlank() },
            phones.firstOrNull(),
            emails.firstOrNull(),
        ).take(2).joinToString(" • ").ifBlank { "vCard / Contact" }
    }

    data class ProductPayload(
        val code: String,
        val format: BarcodeFormatType,
        val isValidCheckDigit: Boolean?,
        val countryHint: String?,
    ) : ParsedPayload {
        override val typeLabel: String = "Product Barcode"
        override val displayTitle: String = code
        override val displaySubtitle: String = buildString {
            append(format.label)
            if (countryHint != null) append(" • $countryHint")
        }
    }

    data class EmailPayload(
        val address: String,
        val subject: String?,
        val body: String?,
    ) : ParsedPayload {
        override val typeLabel: String = "Email"
        override val displayTitle: String = address
        override val displaySubtitle: String = subject?.takeIf { it.isNotBlank() } ?: "Email draft"
    }

    data class PhonePayload(
        val number: String,
    ) : ParsedPayload {
        override val typeLabel: String = "Phone Number"
        override val displayTitle: String = number
        override val displaySubtitle: String = "Tap to copy or dial"
    }

    data class SmsPayload(
        val number: String,
        val message: String?,
    ) : ParsedPayload {
        override val typeLabel: String = "SMS Message"
        override val displayTitle: String = number
        override val displaySubtitle: String = message?.take(60) ?: "Pre-filled SMS"
    }

    data class GeoPayload(
        val latitude: Double,
        val longitude: Double,
        val query: String?,
    ) : ParsedPayload {
        override val typeLabel: String = "Location"
        override val displayTitle: String = query?.takeIf { it.isNotBlank() }
            ?: "%.5f, %.5f".format(latitude, longitude)
        override val displaySubtitle: String = "%.5f, %.5f".format(latitude, longitude)
    }

    data class PlainTextPayload(
        val text: String,
    ) : ParsedPayload {
        override val typeLabel: String = "Plain Text"
        override val displayTitle: String = text.lineSequence().firstOrNull()?.take(60) ?: "Text"
        override val displaySubtitle: String = "${text.length} characters"
    }
}

@Serializable
data class RedirectHop(
    val url: String,
    val host: String,
    val statusCode: Int,
    val isHttps: Boolean,
)

@Serializable
data class UnrollResult(
    val originalUrl: String,
    val finalUrl: String,
    val finalHost: String,
    val hops: List<RedirectHop>,
    val status: UnrollStatus,
    val errorMessage: String? = null,
    val hadHttpsDowngrade: Boolean = false,
    val crossedDomains: Boolean = false,
)

@Serializable
enum class UnrollStatus {
    SUCCESS,
    NO_REDIRECT,
    TOO_MANY_HOPS,
    BLOCKED_PRIVATE_ADDRESS,
    NETWORK_ERROR,
}

data class InspectionResult(
    val rawPayload: String,
    val format: BarcodeFormatType,
    val parsed: ParsedPayload,
    val suggestedCategory: PayloadCategory,
    val security: SecurityAssessment,
    val unrollResult: UnrollResult? = null,
)
