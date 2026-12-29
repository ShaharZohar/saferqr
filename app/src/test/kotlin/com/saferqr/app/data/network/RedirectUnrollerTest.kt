package com.saferqr.app.data.network

import com.saferqr.app.domain.model.UnrollStatus
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class RedirectUnrollerTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `unrolls multi-hop redirect chain and records status codes`() = runTest {
        val finalUrl = server.url("/final-destination").toString()
        val hop2Url = server.url("/hop2").toString()

        server.enqueue(MockResponse().setResponseCode(301).addHeader("Location", hop2Url))
        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", finalUrl))
        server.enqueue(MockResponse().setResponseCode(200))

        val unroller = RedirectUnroller(allowPrivateAddresses = true)
        val result = unroller.unroll(server.url("/short").toString())

        assertEquals(UnrollStatus.SUCCESS, result.status)
        assertEquals(finalUrl, result.finalUrl)
        assertEquals(3, result.hops.size)
        assertEquals(301, result.hops[0].statusCode)
        assertEquals(302, result.hops[1].statusCode)
        assertEquals(200, result.hops[2].statusCode)
    }

    @Test
    fun `falls back to GET when HEAD returns 405 Method Not Allowed`() = runTest {
        val destination = server.url("/dest").toString()
        server.enqueue(MockResponse().setResponseCode(405))
        server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", destination))
        server.enqueue(MockResponse().setResponseCode(200))

        val unroller = RedirectUnroller(allowPrivateAddresses = true)
        val result = unroller.unroll(server.url("/no-head").toString())

        assertEquals(UnrollStatus.SUCCESS, result.status)
        assertEquals(destination, result.finalUrl)
    }

    @Test
    fun `blocks private loopback addresses by default`() = runTest {
        val unroller = RedirectUnroller(allowPrivateAddresses = false)
        val result = unroller.unroll(server.url("/internal").toString())

        assertEquals(UnrollStatus.BLOCKED_PRIVATE_ADDRESS, result.status)
    }

    @Test
    fun `stops redirect loops at maxHops`() = runTest {
        val loopUrl = server.url("/loop").toString()
        repeat(4) {
            server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", loopUrl))
        }

        val unroller = RedirectUnroller(maxHops = 3, allowPrivateAddresses = true)
        val result = unroller.unroll(loopUrl)

        assertEquals(UnrollStatus.TOO_MANY_HOPS, result.status)
        assertEquals(3, result.hops.size)
    }
}
