package com.saferqr.app.domain.security

import com.saferqr.app.domain.model.ParsedPayload
import com.saferqr.app.domain.model.RiskLevel
import com.saferqr.app.domain.model.SecurityAssessment
import com.saferqr.app.domain.model.SecurityFinding
import com.saferqr.app.domain.model.UnrollResult
import com.saferqr.app.domain.model.UnrollStatus

object SecurityAnalyzer {
    val knownShortenerDomains = setOf(
        "bit.ly",
        "tinyurl.com",
        "t.co",
        "goo.gl",
        "ow.ly",
        "rb.gy",
        "cutt.ly",
        "is.gd",
        "buff.ly",
        "lnkd.in",
        "qr.ae",
        "rebrand.ly",
        "shorturl.at",
        "tiny.cc",
        "v.gd",
        "bit.do",
        "s.id",
        "x.co",
        "tr.im",
        "bl.ink",
        "shrtco.de",
        "qrco.de",
        "me-qr.com",
        "qrfy.com",
        "qr-code-generator.com",
    )

    private val dangerousSchemes = setOf("javascript", "data", "file", "intent", "vbscript")
    private val suspiciousTlds = setOf(
        "zip", "mov", "tk", "ml", "ga", "cf", "gq", "top", "click", "loan", "work", "xyz",
    )
    private val ipv4Regex = Regex("^(\\d{1,3}\\.){3}\\d{1,3}$")

    fun isKnownShortener(host: String): Boolean {
        val clean = host.lowercase().removePrefix("www.")
        return clean in knownShortenerDomains
    }

    fun analyze(
        payload: ParsedPayload,
        rawPayload: String,
        unrollResult: UnrollResult? = null,
    ): SecurityAssessment {
        val findings = mutableListOf<SecurityFinding>()

        when (payload) {
            is ParsedPayload.UrlPayload -> analyzeUrl(payload, findings)
            is ParsedPayload.WifiPayload -> analyzeWifi(payload, findings)
            is ParsedPayload.ProductPayload -> analyzeProduct(payload, findings)
            is ParsedPayload.VCardPayload -> {
                if (payload.urls.isNotEmpty()) {
                    findings.add(
                        SecurityFinding(
                            title = "Embedded Website Links",
                            detail = "Contact card contains ${payload.urls.size} URL(s). Review before visiting.",
                            severity = RiskLevel.SAFE,
                        ),
                    )
                }
            }
            is ParsedPayload.SmsPayload -> {
                findings.add(
                    SecurityFinding(
                        title = "Pre-filled SMS Action",
                        detail = "Verify the recipient number (${payload.number}) to avoid premium-rate SMS scams.",
                        severity = RiskLevel.CAUTION,
                    ),
                )
            }
            else -> {
                if (rawPayload.contains("http://", ignoreCase = true) ||
                    rawPayload.contains("https://", ignoreCase = true)
                ) {
                    findings.add(
                        SecurityFinding(
                            title = "Contains Embedded Link",
                            detail = "Plain text contains a URL string. Inspect carefully before copying.",
                            severity = RiskLevel.SAFE,
                        ),
                    )
                }
            }
        }

        if (unrollResult != null) {
            analyzeUnrollResult(unrollResult, findings)
        }

        val overall = when {
            findings.any { it.severity == RiskLevel.DANGEROUS } -> RiskLevel.DANGEROUS
            findings.any { it.severity == RiskLevel.CAUTION } -> RiskLevel.CAUTION
            else -> RiskLevel.SAFE
        }

        val summary = when (overall) {
            RiskLevel.DANGEROUS -> "Potential security threat detected. Do not open blindly."
            RiskLevel.CAUTION -> "Review destination and parameters before taking action."
            RiskLevel.SAFE -> "No obvious red flags found in offline inspection."
        }

        return SecurityAssessment(
            riskLevel = overall,
            summary = summary,
            findings = findings,
        )
    }

    private fun analyzeUrl(url: ParsedPayload.UrlPayload, findings: MutableList<SecurityFinding>) {
        if (url.scheme in dangerousSchemes) {
            findings.add(
                SecurityFinding(
                    title = "Dangerous URI Scheme (${url.scheme}:)",
                    detail = "Non-web scheme can trigger scripts, local files, or Android app intents.",
                    severity = RiskLevel.DANGEROUS,
                ),
            )
        }

        if (url.scheme == "http") {
            findings.add(
                SecurityFinding(
                    title = "Unencrypted HTTP Connection",
                    detail = "Traffic to ${url.host} is not encrypted with HTTPS and can be intercepted.",
                    severity = RiskLevel.CAUTION,
                ),
            )
        }

        if (!url.userInfo.isNullOrBlank()) {
            findings.add(
                SecurityFinding(
                    title = "Embedded Credentials / '@' Deception",
                    detail = "URL contains '${url.userInfo}@' before the real host (${url.host}), a common phishing trick.",
                    severity = RiskLevel.DANGEROUS,
                ),
            )
        }

        val hostLower = url.host.lowercase()
        if (hostLower.contains("xn--") || hostLower.any { it.code > 127 }) {
            findings.add(
                SecurityFinding(
                    title = "Punycode / Homograph Domain",
                    detail = "Domain uses internationalized characters ($hostLower) that may spoof a trusted brand.",
                    severity = RiskLevel.DANGEROUS,
                ),
            )
        }

        if (ipv4Regex.matches(hostLower) || hostLower.startsWith("[") || hostLower.contains(':')) {
            findings.add(
                SecurityFinding(
                    title = "Direct IP Address Host",
                    detail = "Links directly to an IP address ($hostLower) instead of a registered domain name.",
                    severity = RiskLevel.DANGEROUS,
                ),
            )
        }

        if (url.isShortener) {
            findings.add(
                SecurityFinding(
                    title = "Shortened URL (${url.host})",
                    detail = "Real destination is hidden behind a redirector. Unroll before opening.",
                    severity = RiskLevel.CAUTION,
                ),
            )
        }

        val labels = hostLower.split('.').filter { it.isNotBlank() }
        if (labels.size >= 4 && !ipv4Regex.matches(hostLower)) {
            findings.add(
                SecurityFinding(
                    title = "Deep Subdomain Structure",
                    detail = "Host has ${labels.size} domain levels ($hostLower), which can disguise the real domain.",
                    severity = RiskLevel.CAUTION,
                ),
            )
        }

        val tld = labels.lastOrNull()
        if (tld != null && tld in suspiciousTlds) {
            findings.add(
                SecurityFinding(
                    title = "High-Risk TLD (.$tld)",
                    detail = "The .$tld top-level domain is frequently used in phishing and deceptive QR codes.",
                    severity = RiskLevel.CAUTION,
                ),
            )
        }

        val trackers = url.queryParams.filter { it.isTracking }
        if (trackers.isNotEmpty()) {
            findings.add(
                SecurityFinding(
                    title = "${trackers.size} Tracking Parameter(s) Detected",
                    detail = "Found ${trackers.joinToString(", ") { it.key }}. You can open a cleaned URL without trackers.",
                    severity = RiskLevel.SAFE,
                ),
            )
        }
    }

    private fun analyzeWifi(wifi: ParsedPayload.WifiPayload, findings: MutableList<SecurityFinding>) {
        when (wifi.securityType.uppercase()) {
            "OPEN" -> findings.add(
                SecurityFinding(
                    title = "Open / Unencrypted Wi-Fi",
                    detail = "This network has no password encryption. Traffic may be visible to others nearby.",
                    severity = RiskLevel.CAUTION,
                ),
            )
            "WEP" -> findings.add(
                SecurityFinding(
                    title = "Obsolete WEP Encryption",
                    detail = "WEP encryption is broken and offers virtually no protection.",
                    severity = RiskLevel.DANGEROUS,
                ),
            )
        }
        if (wifi.isHidden) {
            findings.add(
                SecurityFinding(
                    title = "Hidden SSID Flag",
                    detail = "This QR tag marks '${wifi.ssid}' as a hidden network.",
                    severity = RiskLevel.SAFE,
                ),
            )
        }
    }

    private fun analyzeProduct(
        product: ParsedPayload.ProductPayload,
        findings: MutableList<SecurityFinding>,
    ) {
        if (product.isValidCheckDigit == false) {
            findings.add(
                SecurityFinding(
                    title = "Invalid Barcode Check Digit",
                    detail = "The GS1 check digit for ${product.code} does not match. Code may be misread or counterfeit.",
                    severity = RiskLevel.CAUTION,
                ),
            )
        }
    }

    private fun analyzeUnrollResult(
        result: UnrollResult,
        findings: MutableList<SecurityFinding>,
    ) {
        if (result.status == UnrollStatus.BLOCKED_PRIVATE_ADDRESS) {
            findings.add(
                SecurityFinding(
                    title = "Blocked Local / Private Network Target",
                    detail = "Redirect pointed to a private or loopback IP address and was blocked for safety.",
                    severity = RiskLevel.DANGEROUS,
                ),
            )
        }
        if (result.hadHttpsDowngrade) {
            findings.add(
                SecurityFinding(
                    title = "HTTPS Downgrade in Redirect Chain",
                    detail = "A redirect downgraded the connection from HTTPS to unencrypted HTTP.",
                    severity = RiskLevel.DANGEROUS,
                ),
            )
        }
        if (result.crossedDomains && result.hops.size > 1) {
            findings.add(
                SecurityFinding(
                    title = "Cross-Domain Redirect (${result.hops.size} hops)",
                    detail = "Final destination resolves to ${result.finalHost}.",
                    severity = RiskLevel.CAUTION,
                ),
            )
        }
    }
}
