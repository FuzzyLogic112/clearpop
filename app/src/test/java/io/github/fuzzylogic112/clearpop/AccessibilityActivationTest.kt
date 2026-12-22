package io.github.fuzzylogic112.clearpop

import io.github.fuzzylogic112.clearpop.core.guide.AccessibilityServiceListCodec
import io.github.fuzzylogic112.clearpop.core.guide.RomGuideProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityActivationTest {
    private val pkg = "io.github.fuzzylogic112.clearpop"
    private val cls = "io.github.fuzzylogic112.clearpop.service.ClearPopAccessibilityService"
    private val other = "com.example.other/com.example.other.MyService"

    @Test
    fun `adds service to null or empty list cleanly`() {
        assertEquals("$pkg/$cls", AccessibilityServiceListCodec.addService(null, pkg, cls))
        assertEquals("$pkg/$cls", AccessibilityServiceListCodec.addService("   ", pkg, cls))
    }

    @Test
    fun `preserves existing sibling accessibility services when adding`() {
        val updated = AccessibilityServiceListCodec.addService(other, pkg, cls)
        assertEquals("$other:$pkg/$cls", updated)
        assertTrue(AccessibilityServiceListCodec.containsService(updated, pkg, cls))
    }

    @Test
    fun `idempotent when canonical or shorthand component already enabled`() {
        val canonicalList = "$other:$pkg/$cls"
        assertEquals(canonicalList, AccessibilityServiceListCodec.addService(canonicalList, pkg, cls))

        val shorthandList = "$other:$pkg/.service.ClearPopAccessibilityService"
        assertTrue(AccessibilityServiceListCodec.containsService(shorthandList, pkg, cls))
        assertEquals(shorthandList, AccessibilityServiceListCodec.addService(shorthandList, pkg, cls))
    }

    @Test
    fun `removes both canonical and shorthand entries while preserving other services`() {
        val mixed = "$other:$pkg/$cls:$pkg/.service.ClearPopAccessibilityService"
        val after = AccessibilityServiceListCodec.removeService(mixed, pkg, cls)
        assertEquals(other, after)
        assertFalse(AccessibilityServiceListCodec.containsService(after, pkg, cls))
    }

    @Test
    fun `detects Xiaomi HyperOS and provides downloaded apps guide plus Android 13+ restricted unlock`() {
        val guide = RomGuideProvider.forDevice("Xiaomi", "Redmi", sdkInt = 34)
        assertTrue(guide.romLabel.contains("小米"))
        assertTrue(guide.shortBannerHint.contains("已下载的应用"))
        assertTrue(guide.steps.any { it.contains("已下载的应用") })
        assertTrue(guide.supportsRestrictedSettingsUnlock)
    }

    @Test
    fun `detects Huawei, Honor, OPPO, vivo, Samsung, Meizu with keep-alive steps and compatibility notes`() {
        val huawei = RomGuideProvider.forDevice("HUAWEI", "HUAWEI", 31)
        assertTrue(huawei.romLabel.contains("华为"))
        assertFalse(huawei.supportsRestrictedSettingsUnlock)
        assertTrue(huawei.keepAliveSteps.isNotEmpty())
        assertTrue(huawei.compatibilityNote.contains("HarmonyOS"))

        val honor = RomGuideProvider.forDevice("HONOR", "HONOR", 34)
        assertTrue(honor.romLabel.contains("荣耀"))
        assertTrue(honor.keepAliveSteps.isNotEmpty())

        val oppo = RomGuideProvider.forDevice("OPPO", "OnePlus", 35)
        assertTrue(oppo.romLabel.contains("ColorOS"))
        assertTrue(oppo.keepAliveSteps.isNotEmpty())

        val vivo = RomGuideProvider.forDevice("vivo", "iQOO", 34)
        assertTrue(vivo.romLabel.contains("OriginOS"))
        assertTrue(vivo.keepAliveSteps.isNotEmpty())

        val samsung = RomGuideProvider.forDevice("samsung", "samsung", 33)
        assertTrue(samsung.romLabel.contains("One UI"))
        assertTrue(samsung.keepAliveSteps.isNotEmpty())

        val meizu = RomGuideProvider.forDevice("Meizu", "meizu", 33)
        assertTrue(meizu.romLabel.contains("魅族"))
        assertTrue(meizu.keepAliveSteps.isNotEmpty())

        val generic = RomGuideProvider.forDevice("Google", "Pixel", 35)
        assertTrue(generic.romLabel.contains("Android"))
        assertTrue(generic.keepAliveSteps.isNotEmpty())
    }
}
