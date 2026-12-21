package com.opencaller

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lint-style checks on build files: release stays minified and never debuggable. */
class ReleaseConfigTest {
    private val gradle = ProjectFiles.file("app/build.gradle.kts").readText()

    private fun releaseBlock(): String {
        val start = gradle.indexOf("release {")
        assertTrue("release block missing", start >= 0)
        var depth = 0
        for (i in start until gradle.length) {
            if (gradle[i] == '{') depth++
            if (gradle[i] == '}') { depth--; if (depth == 0) return gradle.substring(start, i + 1) }
        }
        error("unbalanced release block")
    }

    @Test fun releaseIsMinifiedAndNotDebuggable() {
        val r = releaseBlock()
        assertTrue(r.contains("isMinifyEnabled = true"))
        assertTrue(r.contains("isShrinkResources = true"))
        assertTrue(r.contains("isDebuggable = false"))
        assertFalse(gradle.contains("isDebuggable = true"))
        assertFalse("no signing secrets in the build file", gradle.contains("storePassword"))
    }

    @Test fun releaseStripsLogCalls() {
        val rules = ProjectFiles.file("app/proguard-rules.pro").readText()
        assertTrue(rules.contains("-assumenosideeffects class android.util.Log"))
    }

    @Test fun backupRulesExcludeEverything() {
        val xml = ProjectFiles.file("app/src/main/res/xml/data_extraction_rules.xml").readText()
        for (domain in listOf("root", "database", "sharedpref", "file")) {
            assertTrue(Regex("<exclude domain=\"$domain\"").findAll(xml).count() == 2)
        }
    }

    @Test fun versionIs030() {
        assertTrue(gradle.contains("versionCode = 3"))
        assertTrue(gradle.contains("versionName = \"0.3.0\""))
    }
}
