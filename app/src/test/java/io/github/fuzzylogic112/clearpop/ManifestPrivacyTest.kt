package io.github.fuzzylogic112.clearpop

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Hard privacy & launcher integrity invariants on AndroidManifest.xml.
 */
class ManifestPrivacyTest {
    private val androidNs = "http://schemas.android.com/apk/res/android"

    private fun loadManifestDocument() = run {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        )
        val manifest = candidates.firstOrNull { it.exists() }
        assertTrue("AndroidManifest.xml must exist for audit", manifest != null)
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        factory.newDocumentBuilder().parse(manifest!!)
    }

    private fun Element.androidAttr(name: String): String =
        getAttributeNS(androidNs, name).ifBlank { getAttribute("android:$name") }

    @Test
    fun `AndroidManifest strictly omits INTERNET and ACCESS_NETWORK_STATE permissions`() {
        val doc = loadManifestDocument()
        val permissionNodes = doc.getElementsByTagName("uses-permission")
        val declaredPermissions = buildList {
            for (i in 0 until permissionNodes.length) {
                val elem = permissionNodes.item(i) as? Element ?: continue
                val name = elem.androidAttr("name")
                if (name.isNotBlank()) add(name)
            }
        }

        assertFalse(
            "PRIVACY VIOLATION: INTERNET permission must never be declared",
            declaredPermissions.any { it == "android.permission.INTERNET" },
        )
        assertFalse(
            "PRIVACY VIOLATION: ACCESS_NETWORK_STATE permission must never be declared",
            declaredPermissions.any { it == "android.permission.ACCESS_NETWORK_STATE" },
        )
    }

    @Test
    fun `MainActivity declares exported MAIN and valid LAUNCHER category for home-screen icon`() {
        val doc = loadManifestDocument()
        val activities = doc.getElementsByTagName("activity")
        var mainActivity: Element? = null
        for (i in 0 until activities.length) {
            val elem = activities.item(i) as? Element ?: continue
            if (elem.androidAttr("name").endsWith("MainActivity")) {
                mainActivity = elem
                break
            }
        }
        assertTrue("MainActivity must be declared in AndroidManifest.xml", mainActivity != null)
        assertEquals("MainActivity must be exported=true", "true", mainActivity!!.androidAttr("exported"))

        val actions = buildList {
            val nodes = mainActivity.getElementsByTagName("action")
            for (i in 0 until nodes.length) {
                (nodes.item(i) as? Element)?.androidAttr("name")?.let(::add)
            }
        }
        val categories = buildList {
            val nodes = mainActivity.getElementsByTagName("category")
            for (i in 0 until nodes.length) {
                (nodes.item(i) as? Element)?.androidAttr("name")?.let(::add)
            }
        }

        assertTrue(
            "MainActivity must declare android.intent.action.MAIN",
            "android.intent.action.MAIN" in actions,
        )
        assertTrue(
            "MainActivity must declare exact android.intent.category.LAUNCHER (not CATEGORY_LAUNCHER)",
            "android.intent.category.LAUNCHER" in categories,
        )
    }

    @Test
    fun `AccessibilityService and QuickToggleTileService are properly registered`() {
        val doc = loadManifestDocument()
        val serviceNodes = doc.getElementsByTagName("service")
        val services = buildList {
            for (i in 0 until serviceNodes.length) {
                val elem = serviceNodes.item(i) as? Element ?: continue
                val name = elem.androidAttr("name")
                if (name.isNotBlank()) add(name)
            }
        }
        assertTrue(services.any { it.endsWith("ClearPopAccessibilityService") })
        assertTrue(services.any { it.endsWith("QuickToggleTileService") })
    }
}
