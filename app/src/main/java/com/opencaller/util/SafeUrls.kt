package com.opencaller.util

import java.net.URI

/**
 * The app only ever hands two kinds of links to the browser: a Google search and a GitHub issue
 * draft on the OpenCaller repo. Anything else is refused, so a crafted number or name can never
 * turn into some other link, scheme (javascript:, intent:, file:) or host.
 */
object SafeUrls {
    private val GOOGLE_HOSTS = setOf("www.google.com", "google.com")

    fun isAllowed(url: String): Boolean {
        val u = try { URI(url) } catch (e: Exception) { return false }
        if (u.scheme != "https" || u.rawUserInfo != null || u.port != -1) return false
        val host = u.host?.lowercase() ?: return false
        val path = u.rawPath ?: ""
        return when (host) {
            in GOOGLE_HOSTS -> path == "/search"
            "github.com" -> path.startsWith("/$OWNER_GITHUB/$GITHUB_REPO/")
            else -> false
        }
    }
}
