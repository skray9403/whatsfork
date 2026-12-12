package com.whatsfork.app.util

import android.util.LruCache
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LinkPreviewData(
    val url: String,
    val domain: String,
    val title: String,
    val description: String? = null,
    val imageUrl: String? = null
)

object LinkPreviewFetcher {
    private val cache = object : LruCache<String, LinkPreviewData>(96) {}
    private val failedUrls = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    private val UrlRegex = Regex("""https?://[^\s<>()\[\]"]+""", RegexOption.IGNORE_CASE)
    private val OgTitleRegex = Regex("""<meta[^>]+(?:property|name)=["'](?:og:title|twitter:title)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val OgDescRegex = Regex("""<meta[^>]+(?:property|name)=["'](?:og:description|description|twitter:description)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val OgImageRegex = Regex("""<meta[^>]+(?:property|name)=["'](?:og:image|twitter:image)["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val HtmlTitleRegex = Regex("""<title[^>]*>([^<]+)</title>""", RegexOption.IGNORE_CASE)

    fun extractFirstHttpUrl(text: String): String? =
        UrlRegex.find(text)?.value?.trimEnd('.', ',', ';', '!', '?')

    fun getCached(url: String): LinkPreviewData? = cache.get(url)

    suspend fun fetch(url: String): LinkPreviewData? {
        cache.get(url)?.let { return it }
        if (url in failedUrls) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 3_000
                    readTimeout = 3_500
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "WhatsFork/1.0 (+https://github.com/skray9403/whatsfork)")
                }
                try {
                    val code = conn.responseCode
                    val contentType = conn.contentType.orEmpty()
                    if (code !in 200..299 || !contentType.contains("text/html", ignoreCase = true)) {
                        failedUrls.add(url)
                        return@runCatching null
                    }
                    val buf = ByteArray(32_768)
                    val stream = conn.inputStream
                    var total = 0
                    while (total < buf.size) {
                        val read = stream.read(buf, total, buf.size - total)
                        if (read <= 0) break
                        total += read
                    }
                    val html = String(buf, 0, total, Charsets.UTF_8)
                    val title = decodeEntities(
                        OgTitleRegex.find(html)?.groupValues?.getOrNull(1)
                            ?: HtmlTitleRegex.find(html)?.groupValues?.getOrNull(1)
                            ?: ""
                    ).trim()
                    if (title.isBlank()) {
                        failedUrls.add(url)
                        return@runCatching null
                    }
                    val desc = OgDescRegex.find(html)?.groupValues?.getOrNull(1)?.let(::decodeEntities)?.trim()?.takeIf { it.isNotBlank() }
                    val rawImg = OgImageRegex.find(html)?.groupValues?.getOrNull(1)?.let(::decodeEntities)?.trim()
                    val img = rawImg?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    val domain = runCatching { URI(url).host?.removePrefix("www.") }.getOrNull().orEmpty().ifBlank { url }
                    LinkPreviewData(
                        url = url,
                        domain = domain,
                        title = title.take(120),
                        description = desc?.take(160),
                        imageUrl = img
                    ).also { cache.put(url, it) }
                } finally {
                    conn.disconnect()
                }
            }.getOrElse {
                failedUrls.add(url)
                null
            }
        }
    }

    private fun decodeEntities(raw: String): String = raw
        .replace("&amp;", "&")
        .replace("&quot;", """)
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("""\s+"""), " ")
}
