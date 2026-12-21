package com.opencaller

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Fails the build if the app (or any library merged into it) ever gains INTERNET or another
 * risky permission, exports a component it should not, or turns backup back on.
 * Checks the source manifest AND the merged debug/release manifests Gradle produced.
 */
class ManifestSecurityTest {
    private val androidNs = "http://schemas.android.com/apk/res/android"
    private val toolsNs = "http://schemas.android.com/tools"

    /** The ONLY permissions the shipped app may request. Adding one must be a deliberate, reviewed change. */
    private val allowedPermissions = setOf(
        "android.permission.READ_CALL_LOG",
        "android.permission.POST_NOTIFICATIONS",
        // Added by androidx.core for its own not-exported dynamic receivers (signature-level, app-private).
        "com.opencaller.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
    )

    private val mustNeverAppear = listOf(
        "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
        "android.permission.READ_CONTACTS", "android.permission.WRITE_CONTACTS", "android.permission.READ_SMS",
        "android.permission.RECEIVE_SMS", "android.permission.SEND_SMS", "android.permission.RECORD_AUDIO",
        "android.permission.SYSTEM_ALERT_WINDOW", "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION", "android.permission.READ_PHONE_STATE",
        "android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.MANAGE_EXTERNAL_STORAGE", "android.permission.CALL_PHONE",
        "android.permission.WRITE_CALL_LOG", "android.permission.QUERY_ALL_PACKAGES",
        "android.permission.REQUEST_INSTALL_PACKAGES", "com.google.android.gms.permission.AD_ID",
    )

    private val sourceManifest = ProjectFiles.file("app/src/main/AndroidManifest.xml")

    private fun parse(f: File): Element = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
        // No external entities / DTDs while parsing (XXE-safe).
        setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    }.newDocumentBuilder().parse(f).documentElement

    private fun Element.children(tag: String): List<Element> {
        val nl = getElementsByTagName(tag)
        return (0 until nl.length).map { nl.item(it) as Element }
    }

    private fun Element.a(name: String) = getAttributeNS(androidNs, name)

    private fun requested(root: Element): Set<String> =
        (root.children("uses-permission") + root.children("uses-permission-sdk-23"))
            .filter { it.getAttributeNS(toolsNs, "node") != "remove" }
            .map { it.a("name") }.toSet()

    private fun mergedManifests(): List<File> {
        val dir = ProjectFiles.file("app/build/intermediates/merged_manifest")
        return dir.walkTopDown()
            .filter { it.name == "AndroidManifest.xml" && !it.path.contains("UnitTest") && !it.path.contains("AndroidTest") }
            .toList()
    }

    private fun checkPermissions(f: File) {
        val perms = requested(parse(f))
        for (p in mustNeverAppear) assertTrue("$p must never be requested ($f)", p !in perms)
        val extra = perms - allowedPermissions
        assertTrue("Unexpected permissions in $f: $extra", extra.isEmpty())
    }

    private fun checkComponents(f: File, release: Boolean) {
        val app = parse(f).children("application").single()
        assertEquals("allowBackup must stay false ($f)", "false", app.a("allowBackup"))
        assertTrue("dataExtractionRules must be set ($f)", app.a("dataExtractionRules").isNotEmpty())
        assertTrue("cleartext traffic must stay off ($f)", app.a("usesCleartextTraffic") != "true")
        if (release) assertTrue("release must not be debuggable ($f)", app.a("debuggable") != "true")

        val components = listOf("activity", "activity-alias", "service", "receiver", "provider")
            .flatMap { app.children(it) }
        for (c in components) {
            val name = c.a("name").let { if (it.startsWith(".")) "com.opencaller$it" else it }
            val exported = c.a("exported") == "true"
            when (name) {
                "com.opencaller.ui.MainActivity" -> assertTrue("launcher must be exported", exported)
                "com.opencaller.screening.CallScreeningServiceImpl" -> assertEquals(
                    "screening service must require BIND_SCREENING_SERVICE ($f)",
                    "android.permission.BIND_SCREENING_SERVICE", c.a("permission"),
                )
                "com.opencaller.screening.NotificationActionReceiver" ->
                    assertTrue("notification receiver must not be exported ($f)", !exported)
                // Compose tooling, debugImplementation only: allowed in debug, must not ship in release.
                "androidx.compose.ui.tooling.PreviewActivity" ->
                    assertTrue("PreviewActivity must not be in the release manifest", !release)
                else -> if (exported) {
                    assertTrue("$name is exported without a permission ($f)", c.a("permission").isNotEmpty())
                }
            }
        }
    }

    @Test fun sourceManifestRequestsOnlyAllowedPermissions() {
        checkPermissions(sourceManifest)
        checkComponents(sourceManifest, release = true)
        // The explicit tools:node="remove" guard for INTERNET must stay.
        val removed = parse(sourceManifest).children("uses-permission")
            .filter { it.getAttributeNS(toolsNs, "node") == "remove" }.map { it.a("name") }
        assertTrue(removed.contains("android.permission.INTERNET"))
    }

    @Test fun mergedManifestsRequestOnlyAllowedPermissions() {
        val merged = mergedManifests()
        assertTrue("no merged manifest found; run via Gradle (testDebugUnitTest)", merged.isNotEmpty())
        for (f in merged) {
            checkPermissions(f)
            checkComponents(f, release = f.path.contains("release", ignoreCase = true))
        }
    }

    @Test fun releaseMergedManifestIsChecked() {
        assertTrue(
            "release merged manifest missing (build.gradle.kts makes tests depend on processReleaseMainManifest)",
            mergedManifests().any { it.path.contains("release", ignoreCase = true) },
        )
    }
}
