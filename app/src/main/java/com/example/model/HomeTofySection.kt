package com.example.model

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.HomeFallbackAccent
import com.example.ui.theme.LiveFallbackAccent
import com.example.ui.theme.SocialFallbackAccent
import com.example.ui.theme.WatchFallbackAccent
import java.net.URI

data class WebThemePalette(
    val backgroundArgb: Int,
    val surfaceArgb: Int,
    val accentArgb: Int,
    val textArgb: Int,
    val isDark: Boolean,
)

data class DiscoveredWebLink(
    val title: String,
    val url: String,
)

enum class HomeTofySection(
    val id: String,
    val baseUrl: String,
    val pathPrefix: String,
    @StringRes val labelRes: Int,
    @StringRes val subtitleRes: Int,
    val fallbackAccent: Color,
) {
    HOME(
        id = "home",
        baseUrl = "https://hometofy.com/",
        pathPrefix = "/",
        labelRes = R.string.nav_home,
        subtitleRes = R.string.section_subtitle_home,
        fallbackAccent = HomeFallbackAccent,
    ),
    LIVE(
        id = "live",
        baseUrl = "https://hometofy.com/live",
        pathPrefix = "/live",
        labelRes = R.string.nav_live,
        subtitleRes = R.string.section_subtitle_live,
        fallbackAccent = LiveFallbackAccent,
    ),
    WATCH(
        id = "watch",
        baseUrl = "https://hometofy.com/watch",
        pathPrefix = "/watch",
        labelRes = R.string.nav_watch,
        subtitleRes = R.string.section_subtitle_watch,
        fallbackAccent = WatchFallbackAccent,
    ),
    SOCIAL(
        id = "social",
        baseUrl = "https://hometofy.com/social",
        pathPrefix = "/social",
        labelRes = R.string.nav_social,
        subtitleRes = R.string.section_subtitle_social,
        fallbackAccent = SocialFallbackAccent,
    );

    fun accentColor(syncedPalette: WebThemePalette? = null): Color =
        if (syncedPalette != null) Color(syncedPalette.accentArgb) else fallbackAccent

    companion object {
        fun fromId(id: String?): HomeTofySection =
            entries.firstOrNull { it.id == id } ?: HOME

        fun resolveForUrl(rawUrl: String?): HomeTofySection? {
            if (rawUrl.isNullOrBlank()) return null
            val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return null
            val host = uri.host?.lowercase() ?: return null
            if (host != "hometofy.com" && host != "www.hometofy.com") return null
            val path = (uri.path ?: "/").lowercase()
            return when {
                path == "/live" || path.startsWith("/live/") -> LIVE
                path == "/watch" || path.startsWith("/watch/") -> WATCH
                path == "/social" || path.startsWith("/social/") -> SOCIAL
                else -> HOME
            }
        }

        fun isHomeTofyHost(rawUrl: String?): Boolean {
            if (rawUrl.isNullOrBlank()) return false
            val host = runCatching { URI(rawUrl).host?.lowercase() }.getOrNull() ?: return false
            return host == "hometofy.com" || host.endsWith(".hometofy.com")
        }

        fun isAuthHost(rawUrl: String?): Boolean {
            if (rawUrl.isNullOrBlank()) return false
            val host = runCatching { URI(rawUrl).host?.lowercase() }.getOrNull() ?: return false
            return host == "discord.com" ||
                host.endsWith(".discord.com") ||
                host == "discordapp.com" ||
                host.endsWith(".discordapp.com") ||
                host == "accounts.google.com" ||
                host.endsWith(".hcaptcha.com") ||
                host.endsWith(".cloudflare.com") ||
                host == "challenges.cloudflare.com"
        }

        fun formatDisplayPath(rawUrl: String): String {
            val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return "hometofy.com"
            val host = uri.host?.removePrefix("www.") ?: "hometofy.com"
            val rawPath = uri.rawPath.orEmpty().trimEnd('/')
            val decodedPath = if (rawPath.isEmpty()) {
                ""
            } else {
                runCatching {
                    java.net.URLDecoder.decode(rawPath.replace("+", "%2B"), "UTF-8")
                }.getOrDefault(rawPath)
            }
            return if (decodedPath.isEmpty()) host else "$host$decodedPath"
        }

        fun sanitizeInviteUsername(raw: String): String {
            var cleaned = raw.replace(Regex("""[\r\n\t]"""), "").trim()
            val invitePrefixRegex = Regex(
                """^https?://(www\.)?hometofy\.com/invite/""",
                RegexOption.IGNORE_CASE,
            )
            cleaned = cleaned.replace(invitePrefixRegex, "")
            cleaned = cleaned.trim().removePrefix("@").trim('/')
            cleaned = cleaned.substringBefore('?').substringBefore('#').substringBefore('/')
            // Decode if pasted from an encoded URL, preserving literal '+' characters
            if (cleaned.contains('%')) {
                cleaned = runCatching {
                    java.net.URLDecoder.decode(cleaned.replace("+", "%2B"), "UTF-8")
                }.getOrDefault(cleaned)
            }
            // Keep exact casing and characters as written in HomeTofy (only drop control chars)
            return cleaned.filter { !it.isISOControl() }.trim().take(40)
        }

        fun buildInviteUrl(username: String): String {
            val exact = sanitizeInviteUsername(username)
            if (exact.isEmpty()) return "https://hometofy.com/"
            val encodedSegment = buildString {
                val utf8 = java.net.URLEncoder.encode(exact, "UTF-8")
                    .replace("+", "%20")
                    .replace("%2E", ".")
                    .replace("%5F", "_")
                    .replace("%2D", "-")
                    .replace("%7E", "~")
                append(utf8)
            }
            return "https://hometofy.com/invite/$encodedSegment"
        }
    }
}

enum class ThemeMode(val id: String) {
    DARK("dark"),
    LIGHT("light"),
    SYSTEM("system");

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.id == id } ?: DARK
    }
}

data class BookmarkItem(
    val url: String,
    val title: String,
    val sectionId: String,
    val savedAtMillis: Long = System.currentTimeMillis(),
)

data class TabWebState(
    val section: HomeTofySection,
    val currentUrl: String = section.baseUrl,
    val pageTitle: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = true,
    val hasLoadedOnce: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val errorMessage: String? = null,
    val errorCode: String? = null,
    val webPalette: WebThemePalette? = null,
)
