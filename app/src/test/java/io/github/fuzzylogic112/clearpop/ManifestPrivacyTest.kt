package io.github.fuzzylogic112.clearpop

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Hard privacy invariant: ClearPop MUST NEVER declare network permissions in AndroidManifest.xml.
 */
class ManifestPrivacyTest {
    @Test
    fun `AndroidManifest strictly omits INTERNET and ACCESS_NETWORK_STATE permissions`() {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        )
        val manifest = candidates.firstOrNull { it.exists() }
        assertTrue("AndroidManifest.xml must exist for privacy audit", manifest != null)

        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = factory.newDocumentBuilder().parse(manifest!!)
        val permissionNodes = doc.getElementsByTagName("uses-permission")
        val declaredPermissions = buildList {
            for (i in 0 until permissionNodes.length) {
                val elem = permissionNodes.item(i) as? Element ?: continue
                val name = elem.getAttributeNS("http://schemas.android.com/apk/res/android", "name")
                    .ifBlank { elem.getAttribute("android:name") }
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

        val serviceNodes = doc.getElementsByTagName("service")
        val services = buildList {
            for (i in 0 until serviceNodes.length) {
                val elem = serviceNodes.item(i) as? Element ?: continue
                val name = elem.getAttributeNS("http://schemas.android.com/apk/res/android", "name")
                    .ifBlank { elem.getAttribute("android:name") }
                if (name.isNotBlank()) add(name)
            }
        }
        assertTrue(
            "ClearPopAccessibilityService must be registered in AndroidManifest.xml",
            services.any { it.endsWith("ClearPopAccessibilityService") },
        )
    }
}
