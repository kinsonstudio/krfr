package com.github.krfr.ui.screens

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

internal const val WEB = "www.tiktok.com"
internal const val SUPPORT = "support.tiktok.com"

private inline fun <T> fetch(url: String, read: (HttpsURLConnection) -> T): T {
    val connection = URL(url).openConnection() as HttpsURLConnection
    return try {
        connection.requestMethod = "GET"
        connection.instanceFollowRedirects = false
        connection.useCaches = false
        connection.connectTimeout = 3500
        connection.readTimeout = 3500
        read(connection)
    } finally { connection.disconnect() }
}

internal suspend fun checkSites(online: Boolean, portal: Boolean) = coroutineScope {
    listOf(WEB, SUPPORT).map { host ->
        async(Dispatchers.IO) {
            val start = SystemClock.elapsedRealtime()
            // Read headers only. A valid HTTP response establishes a path even when the URL is unavailable.
            val result = diagnose(online, portal) { fetch("https://$host/") { it.responseCode } }
            Reach(host, result, SystemClock.elapsedRealtime() - start)
        }
    }.awaitAll()
}

internal fun expandPost(post: Post) = TikTokLinks.expand(post) { url ->
    fetch(url) { if (it.responseCode in 300..399) it.getHeaderField("Location") else null }
}

internal fun matchesVideo(json: JSONObject, id: String): Boolean {
    if (json.optString("type") != "video" || !json.optString("provider_name").equals("TikTok", true)) return false
    val product = json.optString("embed_product_id")
    if (product.isNotBlank()) return product == id
    // Earlier oEmbed responses only identify the post in the embed markup. Never render this HTML.
    val html = json.optString("html")
    return html.contains("data-video-id=\"$id\"") || html.contains("/player/v1/$id?") ||
        html.contains("/player/v1/$id\"")
}

internal fun checkVideo(post: Post): Boolean {
    require(post.kind == Kind.VIDEO && post.id != null)
    val address = "https://$WEB/oembed?url=" + URLEncoder.encode(post.url, "UTF-8")
    return fetch(address) { response ->
        if (response.responseCode != 200) return@fetch false
        response.inputStream.bufferedReader().use { input ->
            val chunk = CharArray(2048)
            val json = StringBuilder()
            while (json.length <= 65536) {
                val n = input.read(chunk)
                if (n == -1) return@fetch matchesVideo(JSONObject(json.toString()), post.id)
                json.append(chunk, 0, n)
            }
            false
        }
    }
}
