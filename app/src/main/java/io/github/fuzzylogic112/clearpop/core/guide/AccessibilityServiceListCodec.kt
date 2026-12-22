package io.github.fuzzylogic112.clearpop.core.guide

/**
 * Pure Kotlin codec for Android's colon-separated Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES.
 * Handles both canonical ("pkg/pkg.Service") and shorthand ("pkg/.Service") component strings
 * without disturbing any other third-party or system accessibility services.
 */
object AccessibilityServiceListCodec {

    fun canonicalComponent(packageName: String, serviceClassName: String): String {
        val pkg = packageName.trim()
        val cls = serviceClassName.trim()
        require(pkg.isNotEmpty() && cls.isNotEmpty()) { "packageName and serviceClassName must be non-blank" }
        val fqcn = if (cls.startsWith(".")) "$pkg$cls" else cls
        return "$pkg/$fqcn"
    }

    fun shorthandComponent(packageName: String, serviceClassName: String): String? {
        val pkg = packageName.trim()
        val cls = serviceClassName.trim()
        val fqcn = if (cls.startsWith(".")) "$pkg$cls" else cls
        return if (fqcn.startsWith("$pkg.")) {
            "$pkg/${fqcn.removePrefix(pkg)}"
        } else {
            null
        }
    }

    fun parseEntries(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(':')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    fun containsService(raw: String?, packageName: String, serviceClassName: String): Boolean {
        val canonical = canonicalComponent(packageName, serviceClassName)
        val shorthand = shorthandComponent(packageName, serviceClassName)
        return parseEntries(raw).any { entry ->
            entry.equals(canonical, ignoreCase = false) ||
                (shorthand != null && entry.equals(shorthand, ignoreCase = false))
        }
    }

    fun addService(raw: String?, packageName: String, serviceClassName: String): String {
        val canonical = canonicalComponent(packageName, serviceClassName)
        val shorthand = shorthandComponent(packageName, serviceClassName)
        val existing = parseEntries(raw)
        if (existing.any { it == canonical || (shorthand != null && it == shorthand) }) {
            return existing.joinToString(":")
        }
        return (existing + canonical).joinToString(":")
    }

    fun removeService(raw: String?, packageName: String, serviceClassName: String): String {
        val canonical = canonicalComponent(packageName, serviceClassName)
        val shorthand = shorthandComponent(packageName, serviceClassName)
        return parseEntries(raw)
            .filterNot { it == canonical || (shorthand != null && it == shorthand) }
            .joinToString(":")
    }
}
