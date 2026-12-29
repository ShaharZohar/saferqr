package com.saferqr.app.domain.security

import com.saferqr.app.domain.model.RedirectHop
import com.saferqr.app.domain.model.RiskLevel
import com.saferqr.app.domain.model.UnrollResult
import com.saferqr.app.domain.model.UnrollStatus
import com.saferqr.app.domain.parser.PayloadParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAnalyzerTest {
    @Test
    fun `marks clean HTTPS URL as low risk`() {
        val result = PayloadParser.inspect("https://developer.android.com/guide")
        assertEquals(RiskLevel.SAFE, result.security.riskLevel)
    }

    @Test
    fun `flags shortened URL as caution`() {
        val result = PayloadParser.inspect("https://bit.ly/3abcXYZ")
        assertEquals(RiskLevel.CAUTION, result.security.riskLevel)
        assertTrue(result.security.findings.any { it.title.contains("Shortened URL") })
    }

    @Test
    fun `flags dangerous URI schemes, punycode, and embedded credentials as high risk`() {
        val jsResult = PayloadParser.inspect("javascript:alert(1)")
        assertEquals(RiskLevel.DANGEROUS, jsResult.security.riskLevel)

        val punycodeResult = PayloadParser.inspect("https://xn--pple-43d.com/login")
        assertEquals(RiskLevel.DANGEROUS, punycodeResult.security.riskLevel)

        val credsResult = PayloadParser.inspect("https://bank.com@evil.example/signin")
        assertEquals(RiskLevel.DANGEROUS, credsResult.security.riskLevel)

        val ipResult = PayloadParser.inspect("http://198.51.100.10/payload.apk")
        assertEquals(RiskLevel.DANGEROUS, ipResult.security.riskLevel)
    }

    @Test
    fun `flags open and WEP Wi-Fi networks appropriately`() {
        val openWifi = PayloadParser.inspect("WIFI:T:nopass;S:FreeAirport;;")
        assertEquals(RiskLevel.CAUTION, openWifi.security.riskLevel)

        val wepWifi = PayloadParser.inspect("WIFI:T:WEP;S:LegacyNet;P:12345;;")
        assertEquals(RiskLevel.DANGEROUS, wepWifi.security.riskLevel)
    }

    @Test
    fun `elevates risk when unroll detects HTTPS downgrade`() {
        val base = PayloadParser.inspect("https://bit.ly/3demo")
        val unroll = UnrollResult(
            originalUrl = "https://bit.ly/3demo",
            finalUrl = "http://insecure.example/landing",
            finalHost = "insecure.example",
            hops = listOf(
                RedirectHop("https://bit.ly/3demo", "bit.ly", 301, isHttps = true),
                RedirectHop("http://insecure.example/landing", "insecure.example", 200, isHttps = false),
            ),
            status = UnrollStatus.SUCCESS,
            hadHttpsDowngrade = true,
            crossedDomains = true,
        )
        val analyzed = SecurityAnalyzer.analyze(base.parsed, base.rawPayload, unroll)
        assertEquals(RiskLevel.DANGEROUS, analyzed.riskLevel)
        assertTrue(analyzed.findings.any { it.title.contains("HTTPS Downgrade") })
    }
}
