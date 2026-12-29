package com.saferqr.app.data.network

import com.saferqr.app.domain.model.RedirectHop
import com.saferqr.app.domain.model.UnrollResult
import com.saferqr.app.domain.model.UnrollStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.util.concurrent.TimeUnit

class RedirectUnroller(
    private val client: OkHttpClient = defaultClient(),
    private val maxHops: Int = 10,
    private val allowPrivateAddresses: Boolean = false,
) {
    suspend fun unroll(rawUrl: String): UnrollResult = withContext(Dispatchers.IO) {
        val normalized = if (!rawUrl.contains("://")) "https://$rawUrl" else rawUrl
        val startUrl = normalized.toHttpUrlOrNull()
            ?: return@withContext UnrollResult(
                originalUrl = rawUrl,
                finalUrl = rawUrl,
                finalHost = "",
                hops = emptyList(),
                status = UnrollStatus.NETWORK_ERROR,
                errorMessage = "Invalid HTTP/HTTPS URL",
            )

        val hops = mutableListOf<RedirectHop>()
        var currentUrl: HttpUrl = startUrl
        var hadDowngrade = false
        val startHost = startUrl.host.lowercase()

        for (step in 0 until maxHops) {
            if (!allowPrivateAddresses && isPrivateOrLocalHost(currentUrl.host)) {
                return@withContext UnrollResult(
                    originalUrl = rawUrl,
                    finalUrl = currentUrl.toString(),
                    finalHost = currentUrl.host,
                    hops = hops,
                    status = UnrollStatus.BLOCKED_PRIVATE_ADDRESS,
                    errorMessage = "Blocked redirect to private/local network address (${currentUrl.host}).",
                    hadHttpsDowngrade = hadDowngrade,
                    crossedDomains = currentUrl.host.lowercase() != startHost,
                )
            }

            val hopOutcome = fetchHop(currentUrl)
                ?: return@withContext UnrollResult(
                    originalUrl = rawUrl,
                    finalUrl = currentUrl.toString(),
                    finalHost = currentUrl.host,
                    hops = hops,
                    status = UnrollStatus.NETWORK_ERROR,
                    errorMessage = "Unable to reach ${currentUrl.host}. Check your connection.",
                    hadHttpsDowngrade = hadDowngrade,
                    crossedDomains = currentUrl.host.lowercase() != startHost,
                )

            hops.add(
                RedirectHop(
                    url = currentUrl.toString(),
                    host = currentUrl.host,
                    statusCode = hopOutcome.code,
                    isHttps = currentUrl.isHttps,
                ),
            )

            val location = hopOutcome.location
            if (hopOutcome.code in REDIRECT_CODES && !location.isNullOrBlank()) {
                val nextUrl = currentUrl.resolve(location)
                if (nextUrl == null || (nextUrl.scheme != "http" && nextUrl.scheme != "https")) {
                    return@withContext UnrollResult(
                        originalUrl = rawUrl,
                        finalUrl = location,
                        finalHost = nextUrl?.host.orEmpty(),
                        hops = hops,
                        status = UnrollStatus.SUCCESS,
                        hadHttpsDowngrade = hadDowngrade,
                        crossedDomains = true,
                    )
                }
                if (currentUrl.isHttps && !nextUrl.isHttps) {
                    hadDowngrade = true
                }
                currentUrl = nextUrl
            } else {
                val status = if (hops.size <= 1) UnrollStatus.NO_REDIRECT else UnrollStatus.SUCCESS
                return@withContext UnrollResult(
                    originalUrl = rawUrl,
                    finalUrl = currentUrl.toString(),
                    finalHost = currentUrl.host,
                    hops = hops,
                    status = status,
                    hadHttpsDowngrade = hadDowngrade,
                    crossedDomains = !sameBaseDomain(startHost, currentUrl.host.lowercase()),
                )
            }
        }

        UnrollResult(
            originalUrl = rawUrl,
            finalUrl = currentUrl.toString(),
            finalHost = currentUrl.host,
            hops = hops,
            status = UnrollStatus.TOO_MANY_HOPS,
            errorMessage = "Stopped after $maxHops redirects to prevent a redirect loop.",
            hadHttpsDowngrade = hadDowngrade,
            crossedDomains = !sameBaseDomain(startHost, currentUrl.host.lowercase()),
        )
    }

    private data class HopResponse(val code: Int, val location: String?)

    private fun fetchHop(url: HttpUrl): HopResponse? {
        val headRequest = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", USER_AGENT)
            .build()

        val headResult = runCatching {
            client.newCall(headRequest).execute().use { resp ->
                HopResponse(resp.code, resp.header("Location"))
            }
        }.getOrNull() ?: return null

        // Some shorteners reject HEAD with 403/405/501; retry lightweight GET with Range header
        if (headResult.code in setOf(403, 405, 501)) {
            val getRequest = Request.Builder()
                .url(url)
                .get()
                .header("User-Agent", USER_AGENT)
                .header("Range", "bytes=0-0")
                .build()
            return runCatching {
                client.newCall(getRequest).execute().use { resp ->
                    HopResponse(resp.code, resp.header("Location"))
                }
            }.getOrNull() ?: headResult
        }

        return headResult
    }

    private fun isPrivateOrLocalHost(host: String): Boolean {
        val lower = host.lowercase()
        if (lower == "localhost" || lower.endsWith(".local") || lower.endsWith(".internal")) {
            return true
        }
        return runCatching {
            val addresses = InetAddress.getAllByName(host)
            addresses.any { addr ->
                addr.isAnyLocalAddress ||
                    addr.isLoopbackAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isMulticastAddress
            }
        }.getOrDefault(false)
    }

    private fun sameBaseDomain(hostA: String, hostB: String): Boolean {
        val a = hostA.removePrefix("www.")
        val b = hostB.removePrefix("www.")
        if (a == b) return true
        val partsA = a.split('.')
        val partsB = b.split('.')
        if (partsA.size < 2 || partsB.size < 2) return false
        return partsA.takeLast(2) == partsB.takeLast(2)
    }

    companion object {
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        private const val USER_AGENT = "SaferQR/1.0 (Android; RedirectCheck)"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }
}
