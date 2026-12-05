package com.example.data.repository

import android.net.Uri
import com.example.data.model.WebsiteCategory

object WebsiteCategorizer {

    fun extractHost(rawUrl: String): String {
        return try {
            val normalized = if (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://")) {
                "https://$rawUrl"
            } else {
                rawUrl
            }
            val uri = Uri.parse(normalized)
            val host = uri.host?.lowercase() ?: ""
            if (host.startsWith("www.")) host.removePrefix("www.") else host
        } catch (_: Exception) {
            rawUrl.substringBefore("/").removePrefix("www.")
        }
    }

    fun normalizeUrl(rawUrl: String): String {
        var trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            trimmed = "https://$trimmed"
        }
        return try {
            val uri = Uri.parse(trimmed)
            val scheme = uri.scheme ?: "https"
            val host = (uri.host ?: "").lowercase()
            val path = uri.path ?: ""
            val query = if (uri.query != null) "?${uri.query}" else ""
            "$scheme://$host$path$query"
        } catch (_: Exception) {
            trimmed
        }
    }

    fun categorize(url: String): WebsiteCategory {
        val host = extractHost(url).lowercase()

        return when {
            // Search engines
            listOf("google.", "bing.", "duckduckgo.", "yahoo.", "yandex.", "ecosia.", "baidu.").any { host.contains(it) } ->
                WebsiteCategory.SEARCH

            // Social Media
            listOf("instagram.com", "facebook.com", "fb.com", "twitter.com", "x.com", "tiktok.com",
                "linkedin.com", "reddit.com", "pinterest.com", "threads.net", "discord.gg", "discord.com",
                "t.me", "telegram.org", "whatsapp.com").any { host.contains(it) } ->
                WebsiteCategory.SOCIAL

            // Streaming & Video
            listOf("youtube.com", "youtu.be", "netflix.com", "spotify.com", "twitch.tv", "vimeo.com",
                "disneyplus.com", "vidio.com", "bilibili.tv", "soundcloud.com", "hotstar.com").any { host.contains(it) } ->
                WebsiteCategory.STREAMING

            // E-Commerce
            listOf("amazon.", "shopee.", "tokopedia.com", "lazada.", "bukalapak.com", "ebay.com",
                "blibli.com", "zalora.", "temu.com", "aliexpress.com", "alibaba.com", "etsy.com").any { host.contains(it) } ->
                WebsiteCategory.ECOMMERCE

            // Tech & Education
            listOf("github.com", "gitlab.com", "stackoverflow.com", "medium.com", "wikipedia.org",
                "android.com", "kotlinlang.org", "w3schools.com", "coursera.org", "udemy.com",
                "dev.to", "developer.mozilla.org", "npmjs.com", "flutter.dev", "arxiv.org").any { host.contains(it) } ->
                WebsiteCategory.TECH_EDUCATION

            // News & Media
            listOf("kompas.com", "detik.com", "kumparan.com", "tempo.co", "tribunnews.com",
                "bbc.com", "cnn.com", "nytimes.com", "reuters.com", "bloomberg.com", "cnbcindonesia.com",
                "theverge.com", "techcrunch.com").any { host.contains(it) } ->
                WebsiteCategory.NEWS

            // Productivity
            listOf("notion.so", "trello.com", "figma.com", "canva.com", "slack.com", "miro.com",
                "asana.com", "docs.google.com", "drive.google.com", "office.com", "zoom.us",
                "meet.google.com", "linear.app").any { host.contains(it) } ->
                WebsiteCategory.PRODUCTIVITY

            // Finance
            listOf("bca.co.id", "bankmandiri.co.id", "bni.co.id", "bri.co.id", "paypal.com",
                "stripe.com", "binance.com", "bibit.id", "ajaib.co.id", "revolut.com", "wise.com",
                "coinbase.com", "pluang.com").any { host.contains(it) } ->
                WebsiteCategory.FINANCE

            else -> WebsiteCategory.OTHER
        }
    }
}
