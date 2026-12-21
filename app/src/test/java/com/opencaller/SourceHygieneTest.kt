package com.opencaller

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Scans app sources for patterns that would leak call data or weaken the app:
 * logging (numbers would end up in logcat / bug reports), network code, mutable PendingIntents.
 */
class SourceHygieneTest {
    private val sources = ProjectFiles.file("app/src/main/java").walkTopDown()
        .filter { it.isFile && (it.extension == "kt" || it.extension == "java") }
        .associate { it.relativeTo(ProjectFiles.root).path to it.readText() }

    private fun forbid(what: String, regex: Regex) {
        val hits = sources.filter { (_, text) -> regex.containsMatchIn(text) }.keys
        assertTrue("$what found in: $hits", hits.isEmpty())
    }

    @Test fun sourcesFound() = assertTrue(sources.size > 10)

    @Test fun noLogging() {
        forbid("android.util.Log", Regex("""\bandroid\.util\.Log\b|\bLog\.[vdiwe]\(|\bLog\.wtf\("""))
        forbid("println / printStackTrace", Regex("""\bprintln\(|\.printStackTrace\(|System\.(out|err)"""))
        forbid("Timber", Regex("""\bTimber\b"""))
    }

    @Test fun noNetworkCode() {
        forbid("network classes", Regex("""HttpURLConnection|OkHttp|java\.net\.Socket|URL\([^)]*\)\.open|WebView"""))
        forbid("plain http links", Regex(""""http://"""))
    }

    @Test fun pendingIntentsAreImmutable() {
        val uses = sources.filter { it.value.contains("PendingIntent.get") }
        for ((path, text) in uses) {
            val calls = Regex("""PendingIntent\.get\w+\(""").findAll(text).count()
            val immutable = Regex("""FLAG_IMMUTABLE""").findAll(text).count()
            assertTrue("$path: every PendingIntent must use FLAG_IMMUTABLE", immutable >= calls)
        }
    }

    @Test fun browserLinksGoThroughTheAllowlist() {
        val activity = sources.entries.single { it.key.endsWith("MainActivity.kt") }.value
        assertTrue(activity.contains("SafeUrls.isAllowed(url)"))
        val viewers = sources.filter { it.value.contains("Intent.ACTION_VIEW") }.keys
        assertTrue("ACTION_VIEW only in MainActivity.openUrl: $viewers", viewers.all { it.endsWith("MainActivity.kt") })
    }
}
