package io.github.fuzzylogic112.clearpop

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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

        val xml = manifest!!.readText(Charsets.UTF_8)
        assertFalse(
            "PRIVACY VIOLATION: INTERNET permission must never be declared",
            xml.contains("android.permission.INTERNET"),
        )
        assertFalse(
            "PRIVACY VIOLATION: ACCESS_NETWORK_STATE permission must never be declared",
            xml.contains("android.permission.ACCESS_NETWORK_STATE"),
        )
        assertTrue(
            "AccessibilityService must be registered in AndroidManifest.xml",
            xml.contains("ClearPopAccessibilityService"),
        )
    }
}
