package com.saferqr.app.domain.parser

import com.saferqr.app.domain.model.BarcodeFormatType
import com.saferqr.app.domain.model.ParsedPayload
import com.saferqr.app.domain.model.PayloadCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PayloadParserTest {
    @Test
    fun `parses URL with tracking parameters and builds clean URL`() {
        val raw = "https://example.com/item?id=42&utm_source=qr&fbclid=xyz999&lang=en#details"
        val result = PayloadParser.inspect(raw)

        val url = result.parsed as ParsedPayload.UrlPayload
        assertEquals("https", url.scheme)
        assertEquals("example.com", url.host)
        assertEquals("/item", url.path)
        assertEquals("details", url.fragment)
        assertEquals(4, url.queryParams.size)
        assertEquals(2, url.queryParams.count { it.isTracking })
        assertEquals("https://example.com/item?id=42&lang=en#details", url.cleanUrl)
        assertFalse(url.isShortener)
    }

    @Test
    fun `detects restaurant menu URLs automatically`() {
        val raw = "https://order.toasttab.com/online/bistro-downtown/menu"
        val result = PayloadParser.inspect(raw)
        assertEquals(PayloadCategory.MENU, result.suggestedCategory)
    }

    @Test
    fun `parses Wi-Fi payload with escaped special characters`() {
        val raw = """WIFI:T:WPA;S:Coffee\;Shop\:5G;P:P@ss\\word\;1;H:true;;"""
        val result = PayloadParser.inspect(raw)

        val wifi = result.parsed as ParsedPayload.WifiPayload
        assertEquals("Coffee;Shop:5G", wifi.ssid)
        assertEquals("""P@ss\word;1""", wifi.password)
        assertEquals("WPA/WPA2", wifi.securityType)
        assertTrue(wifi.isHidden)
        assertEquals(PayloadCategory.WIFI, result.suggestedCategory)
    }

    @Test
    fun `parses vCard contact fields`() {
        val raw = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Maya Chen
            ORG:Secure Labs
            TITLE:Staff Engineer
            TEL;TYPE=CELL:+1-555-0100
            EMAIL:maya@securelabs.example
            URL:https://securelabs.example
            END:VCARD
        """.trimIndent()

        val result = PayloadParser.inspect(raw)
        val vcard = result.parsed as ParsedPayload.VCardPayload
        assertEquals("Maya Chen", vcard.fullName)
        assertEquals("Secure Labs", vcard.organization)
        assertEquals("Staff Engineer", vcard.title)
        assertEquals(listOf("+1-555-0100"), vcard.phones)
        assertEquals(listOf("maya@securelabs.example"), vcard.emails)
        assertEquals(PayloadCategory.CONTACT, result.suggestedCategory)
    }

    @Test
    fun `validates GS1 check digits for EAN-13, UPC-A, and EAN-8`() {
        assertTrue(BarcodeValidators.isValidGtinCheckDigit("4006381333931")) // EAN-13 Germany
        assertTrue(BarcodeValidators.isValidGtinCheckDigit("036000291452")) // UPC-A
        assertTrue(BarcodeValidators.isValidGtinCheckDigit("96385074")) // EAN-8
        assertFalse(BarcodeValidators.isValidGtinCheckDigit("4006381333932")) // Bad check digit
        assertEquals("Germany", BarcodeValidators.gs1CountryHint("4006381333931"))
        assertEquals("Israel", BarcodeValidators.gs1CountryHint("7290000066318"))

        val productResult = PayloadParser.inspect("4006381333931", BarcodeFormatType.EAN_13)
        val product = productResult.parsed as ParsedPayload.ProductPayload
        assertEquals(true, product.isValidCheckDigit)
        assertEquals("Germany", product.countryHint)
        assertEquals(PayloadCategory.PRODUCT, productResult.suggestedCategory)
    }
}
