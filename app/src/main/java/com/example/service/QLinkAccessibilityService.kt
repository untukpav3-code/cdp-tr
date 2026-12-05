package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.preferences.AppPreferences
import com.example.data.repository.QLinkRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern

class QLinkAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private var lastRecordedUrl: String? = null
    private var lastRecordedTime: Long = 0

    private val appPreferences by lazy {
        AppPreferences.getInstance(applicationContext)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        _isServiceActive.value = true
        Log.d(TAG, "qlinkwatcher Accessibility Service connected & monitoring")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val packageName = event.packageName?.toString() ?: return

        // Skip our own app
        if (packageName == applicationContext.packageName) return

        // Check if package is allowed in current mode (ALL_APPS or FOCUS_APPS)
        if (!appPreferences.isAppAllowed(packageName)) {
            return
        }

        val appDisplayName = getApplicationLabel(packageName)

        // 1. Check direct event text or content descriptions
        val directUrls = extractAllUrlsFromEvent(event)
        for ((url, title) in directUrls) {
            handleDetectedUrl(url, appDisplayName, title)
        }

        // 2. Scan active window hierarchy
        val rootNode = rootInActiveWindow ?: return
        try {
            val hierarchyItems = mutableListOf<DetectedLinkItem>()
            scanHierarchyForUrls(rootNode, hierarchyItems, packageName, maxItems = 6)
            for (item in hierarchyItems) {
                handleDetectedUrl(item.url, appDisplayName, item.title)
            }
        } finally {
            rootNode.recycle()
        }
    }

    private data class DetectedLinkItem(val url: String, val title: String = "")

    private fun extractAllUrlsFromEvent(event: AccessibilityEvent): List<DetectedLinkItem> {
        val results = mutableListOf<DetectedLinkItem>()
        val texts = event.text
        if (!texts.isNullOrEmpty()) {
            for (t in texts) {
                val str = t?.toString()
                val urls = extractUrlsFromString(str)
                for (u in urls) {
                    results.add(DetectedLinkItem(u))
                }
            }
        }
        val contentDesc = event.contentDescription?.toString()
        if (!contentDesc.isNullOrBlank()) {
            val urls = extractUrlsFromString(contentDesc)
            for (u in urls) {
                results.add(DetectedLinkItem(u))
            }
        }
        return results
    }

    private fun scanHierarchyForUrls(
        node: AccessibilityNodeInfo?,
        collector: MutableList<DetectedLinkItem>,
        packageName: String,
        maxItems: Int
    ) {
        if (node == null || collector.size >= maxItems) return

        val viewId = node.viewIdResourceName?.lowercase() ?: ""
        val text = node.text?.toString()?.trim()
        val contentDesc = node.contentDescription?.toString()?.trim()

        // 1. Direct text scan
        if (!text.isNullOrBlank()) {
            val urls = extractUrlsFromString(text)
            for (u in urls) {
                if (collector.none { it.url.equals(u, ignoreCase = true) }) {
                    collector.add(DetectedLinkItem(u, text))
                }
                if (collector.size >= maxItems) return
            }
        }

        // 2. Direct content description scan
        if (!contentDesc.isNullOrBlank()) {
            val urls = extractUrlsFromString(contentDesc)
            for (u in urls) {
                if (collector.none { it.url.equals(u, ignoreCase = true) }) {
                    collector.add(DetectedLinkItem(u, contentDesc))
                }
                if (collector.size >= maxItems) return
            }
        }

        // 3. Smart App-Specific Content Inspector (YouTube videos, Instagram posts/reels, TikTok)
        detectAppSpecificMedia(packageName, viewId, text, contentDesc, collector)

        val childCount = node.childCount.coerceAtMost(30)
        for (i in 0 until childCount) {
            if (collector.size >= maxItems) break
            val child = node.getChild(i) ?: continue
            scanHierarchyForUrls(child, collector, packageName, maxItems)
            child.recycle()
        }
    }

    private fun detectAppSpecificMedia(
        packageName: String,
        viewId: String,
        text: String?,
        contentDesc: String?,
        collector: MutableList<DetectedLinkItem>
    ) {
        val pkg = packageName.lowercase()

        // === YOUTUBE APP INSPECTION ===
        if (pkg.contains("youtube")) {
            // Check content descriptions (e.g. "Title - Channel - 10 minutes - Play video" or "Shorts video ID")
            if (!contentDesc.isNullOrBlank()) {
                val cleanDesc = contentDesc.trim()

                // Check for explicit video URL or ID patterns
                val ytMatch = YOUTUBE_SHORT_PATTERN.matcher(cleanDesc)
                if (ytMatch.find()) {
                    val vid = ytMatch.group(1)
                    val generated = "https://www.youtube.com/watch?v=$vid"
                    if (collector.none { it.url.equals(generated, ignoreCase = true) }) {
                        collector.add(DetectedLinkItem(generated, cleanDesc.take(60)))
                        return
                    }
                }

                // If user is playing/watching a video in player view or tapping a video item
                if (viewId.contains("player") || viewId.contains("video_title") || viewId.contains("watch") ||
                    cleanDesc.contains("Play video", ignoreCase = true) ||
                    cleanDesc.contains("Playing video", ignoreCase = true) ||
                    cleanDesc.contains("putar video", ignoreCase = true) ||
                    cleanDesc.contains("menit", ignoreCase = true) ||
                    cleanDesc.contains("views", ignoreCase = true)
                ) {
                    val rawTitle = cleanDesc
                        .replace("Play video", "", ignoreCase = true)
                        .replace("Playing video", "", ignoreCase = true)
                        .replace("putar video", "", ignoreCase = true)
                        .trim(' ', '-', ',', '.')

                    if (rawTitle.length >= 4 && !rawTitle.equals("YouTube", ignoreCase = true)) {
                        val searchSlug = safeUrlEncode(rawTitle.take(50))
                        val generatedUrl = "https://www.youtube.com/results?search_query=$searchSlug"
                        if (collector.none { it.url.equals(generatedUrl, ignoreCase = true) }) {
                            collector.add(DetectedLinkItem(generatedUrl, rawTitle))
                            return
                        }
                    }
                }
            }

            // Check if text is a specific video title on a watch view
            if (!text.isNullOrBlank() && (viewId.contains("title") || viewId.contains("watch") || viewId.contains("video"))) {
                val t = text.trim()
                if (t.length >= 6 && !t.equals("YouTube", ignoreCase = true) && !t.contains("http")) {
                    val searchSlug = safeUrlEncode(t.take(50))
                    val generatedUrl = "https://www.youtube.com/results?search_query=$searchSlug"
                    if (collector.none { it.url.equals(generatedUrl, ignoreCase = true) }) {
                        collector.add(DetectedLinkItem(generatedUrl, t))
                    }
                }
            }
        }

        // === INSTAGRAM APP INSPECTION ===
        if (pkg.contains("instagram")) {
            if (!contentDesc.isNullOrBlank()) {
                val reelMatch = INSTAGRAM_REEL_PATTERN.matcher(contentDesc)
                if (reelMatch.find()) {
                    val code = reelMatch.group(1)
                    val generated = "https://www.instagram.com/reel/$code/"
                    if (collector.none { it.url.equals(generated, ignoreCase = true) }) {
                        collector.add(DetectedLinkItem(generated, "Instagram Reel ($code)"))
                    }
                }
            }
        }
    }

    private fun safeUrlEncode(str: String): String {
        return try {
            URLEncoder.encode(str, StandardCharsets.UTF_8.toString())
        } catch (_: Exception) {
            str.replace(" ", "+")
        }
    }

    private fun handleDetectedUrl(rawUrl: String, appName: String, titleHint: String = "") {
        val cleanUrl = cleanExtractedUrl(rawUrl) ?: return

        val currentTime = System.currentTimeMillis()
        // Deduplicate duplicate signals within 5 seconds for the exact same URL
        if (cleanUrl.equals(lastRecordedUrl, ignoreCase = true) && (currentTime - lastRecordedTime < 5_000)) {
            return
        }

        lastRecordedUrl = cleanUrl
        lastRecordedTime = currentTime

        serviceScope.launch {
            val repo = QLinkRepository.getInstance(applicationContext)
            val displayTitle = if (titleHint.isNotBlank() && !titleHint.startsWith("http")) {
                titleHint
            } else {
                ""
            }
            repo.recordVisit(
                rawUrl = cleanUrl,
                sourceApp = appName,
                durationSeconds = 0,
                dataBytes = 0,
                title = displayTitle
            )
        }
    }

    private fun cleanExtractedUrl(rawUrl: String): String? {
        var url = rawUrl.trim()
        url = url.trim('\"', '\'', '(', ')', '[', ']', '<', '>', ',', ';')

        if (url.length < 5 ||
            url.startsWith("chrome-native://") ||
            url.startsWith("about:") ||
            url.startsWith("file://") ||
            url.startsWith("javascript:")
        ) {
            return null
        }

        // Never record just "youtube.com" or "m.youtube.com" without path or query if the user is in the YouTube app
        val lower = url.lowercase().removePrefix("https://").removePrefix("http://").trimEnd('/')
        if (lower == "youtube.com" || lower == "www.youtube.com" || lower == "m.youtube.com") {
            return null // Reject plain bare domain
        }

        val hasProtocol = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
        val hasValidHost = url.contains(".") && !url.contains(" ") && url.split("/")[0].contains(".")

        if (!hasProtocol && !hasValidHost) {
            return null
        }

        if (!hasProtocol) {
            url = "https://$url"
        }

        return url
    }

    private fun extractUrlsFromString(content: String?): List<String> {
        if (content.isNullOrBlank()) return emptyList()
        val trimmed = content.trim()
        val list = mutableListOf<String>()

        // 1. Direct Regex matcher for explicit links
        val matcher = WEB_URL_PATTERN.matcher(trimmed)
        while (matcher.find()) {
            val u = matcher.group()
            if (!list.contains(u)) {
                list.add(u)
            }
        }

        // 2. Single token domain check (e.g., youtu.be/xyz123)
        if (list.isEmpty() && !trimmed.contains(" ") && trimmed.contains(".") && trimmed.length >= 4) {
            val tldParts = trimmed.split("/")
            val domain = tldParts[0].lowercase()
            if (COMMON_TLDS.any { domain.endsWith(it) }) {
                list.add(trimmed)
            }
        }

        return list
    }

    private fun getApplicationLabel(packageName: String): String {
        return try {
            val pm = applicationContext.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            when {
                packageName.contains("youtube") -> "YouTube"
                packageName.contains("instagram") -> "Instagram"
                packageName.contains("whatsapp") -> "WhatsApp"
                packageName.contains("telegram") -> "Telegram"
                packageName.contains("twitter") || packageName.contains("x.android") -> "X (Twitter)"
                packageName.contains("facebook") -> "Facebook"
                packageName.contains("tiktok") || packageName.contains("musically") -> "TikTok"
                packageName.contains("chrome") -> "Google Chrome"
                packageName.contains("firefox") -> "Firefox"
                else -> packageName.substringAfterLast('.')
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "qlinkwatcher Accessibility Service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        _isServiceActive.value = false
    }

    companion object {
        private const val TAG = "QLinkAccessibility"
        private val _isServiceActive = MutableStateFlow(false)
        val isServiceActive = _isServiceActive.asStateFlow()

        // Matches HTTP/HTTPS URLs, CDN links (.jpg/.mp4/.webp), and web domains
        private val WEB_URL_PATTERN: Pattern = Pattern.compile(
            "\\b((https?|ftp)://[-a-zA-Z0-9+&@#/%?=~_|!:,.;]*[-a-zA-Z0-9+&@#/%=~_|])|" +
                "\\b([a-zA-Z0-9][-a-zA-Z0-9]*\\.)+(com|org|net|edu|gov|id|io|co|me|xyz|app|dev|tech|info|ai|tv|my|site|online|store|us|uk|de|jp|cdninstagram\\.com|fbcdn\\.net|tiktokcdn\\.com|googlevideo\\.com|youtu\\.be)(/[-a-zA-Z0-9+&@#/%?=~_|!:,.;]*)?",
            Pattern.CASE_INSENSITIVE
        )

        private val INSTAGRAM_REEL_PATTERN: Pattern = Pattern.compile(
            "(?:reel|p)/([A-Za-z0-9_-]+)",
            Pattern.CASE_INSENSITIVE
        )

        private val YOUTUBE_SHORT_PATTERN: Pattern = Pattern.compile(
            "(?:shorts/|watch\\?v=|v=)([A-Za-z0-9_-]{11})",
            Pattern.CASE_INSENSITIVE
        )

        private val COMMON_TLDS = listOf(
            ".com", ".id", ".org", ".net", ".io", ".co", ".app", ".dev", ".edu", ".gov",
            ".ai", ".me", ".xyz", ".info", ".tv", ".site", ".tech", ".online", ".store",
            "youtu.be"
        )

        fun isAccessibilityEnabled(context: Context): Boolean {
            val expectedServiceName = "${context.packageName}/${QLinkAccessibilityService::class.java.canonicalName}"
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false

            val colonSplitter = enabledServices.split(":")
            for (service in colonSplitter) {
                if (service.equals(expectedServiceName, ignoreCase = true) ||
                    service.contains(QLinkAccessibilityService::class.java.simpleName, ignoreCase = true)
                ) {
                    return true
                }
            }
            return false
        }
    }
}
