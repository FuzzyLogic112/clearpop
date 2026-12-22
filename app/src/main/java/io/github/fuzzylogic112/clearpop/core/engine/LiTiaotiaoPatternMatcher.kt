package io.github.fuzzylogic112.clearpop.core.engine

import io.github.fuzzylogic112.clearpop.core.model.NodeBounds
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot

/**
 * Clean-room Kotlin implementation of the public LiTiaotiao-compatible expression syntax:
 * - `=text`   : exact match on text or contentDescription
 * - `+prefix` : startsWith match
 * - `-suffix` : endsWith match
 * - `a&b`     : logical AND (all clauses must match)
 * - `view_id` : matches resource entry name or full viewId
 * - `x1,y1,x2,y2` : screen bounds tap target
 * - `GLOBAL_ACTION_BACK` : triggers Android AccessibilityService global Back action
 */
object LiTiaotiaoPatternMatcher {
    const val ACTION_GLOBAL_BACK = "GLOBAL_ACTION_BACK"

    private val BOUNDS_REGEX = Regex("^\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)(?:\\s*,\\s*[01])?\\s*$")
    private val IDENTIFIER_LIKE_REGEX = Regex("^[A-Za-z0-9_.:/-]+$")

    fun isGlobalBackAction(expr: String?): Boolean =
        expr?.trim().equals(ACTION_GLOBAL_BACK, ignoreCase = true)

    fun parseBounds(expr: String?): NodeBounds? {
        val raw = expr?.trim() ?: return null
        val m = BOUNDS_REGEX.matchEntire(raw) ?: return null
        val l = m.groupValues[1].toIntOrNull() ?: return null
        val t = m.groupValues[2].toIntOrNull() ?: return null
        val r = m.groupValues[3].toIntOrNull() ?: return null
        val b = m.groupValues[4].toIntOrNull() ?: return null
        if (r <= l || b <= t) return null
        return NodeBounds(l, t, r, b)
    }

    /**
     * Checks whether a condition expression matches at least one visible node in [window].
     * For `&` compound conditions, first tries matching all clauses on a single node, then
     * falls back to verifying every clause is satisfied somewhere on the same screen.
     */
    fun matchesConditionInWindow(expr: String, window: WindowSnapshot): Boolean {
        val trimmed = expr.trim()
        if (trimmed.isEmpty()) return false

        val bounds = parseBounds(trimmed)
        if (bounds != null) {
            return window.nodes.any { node ->
                node.visibleToUser &&
                    node.bounds.isValid &&
                    node.bounds.centerX >= bounds.left &&
                    node.bounds.centerX <= bounds.right &&
                    node.bounds.centerY >= bounds.top &&
                    node.bounds.centerY <= bounds.bottom
            }
        }

        val clauses = trimmed.split('&').map { it.trim() }.filter { it.isNotEmpty() }
        if (clauses.isEmpty()) return false

        // Fast path: single node matches all clauses
        if (window.nodes.any { node -> node.visibleToUser && clauses.all { clauseMatchesNode(it, node) } }) {
            return true
        }
        // Multi-clause screen check (e.g., "及时获取&消息" split across title & body)
        return clauses.size > 1 && clauses.all { clause ->
            window.nodes.any { node -> node.visibleToUser && clauseMatchesNode(clause, node) }
        }
    }

    /**
     * Finds the best visible non-editable target node matching an action expression.
     */
    fun findActionNode(expr: String, window: WindowSnapshot, maxTextLen: Int = 24): UiNodeSnapshot? {
        val trimmed = expr.trim()
        if (trimmed.isEmpty()) return null
        val clauses = trimmed.split('&').map { it.trim() }.filter { it.isNotEmpty() }
        if (clauses.isEmpty()) return null

        return window.nodes.firstOrNull { node ->
            if (!node.visibleToUser || !node.enabled || node.editable) return@firstOrNull false
            val textLen = node.text?.trim()?.length ?: 0
            if (textLen > maxTextLen && clauses.none { looksLikeViewIdClause(it) }) return@firstOrNull false
            clauses.all { clauseMatchesNode(it, node) }
        }
    }

    /**
     * Extracts plain query tokens (viewId entries and text literals) for FastQueryPlanner.
     */
    fun extractFastQueryHints(expr: String?, packageName: String): Pair<List<String>, List<String>> {
        val raw = expr?.trim().orEmpty()
        if (raw.isEmpty() || isGlobalBackAction(raw) || parseBounds(raw) != null) {
            return emptyList<String>() to emptyList()
        }
        val ids = ArrayList<String>()
        val texts = ArrayList<String>()
        val clauses = raw.split('&').map { it.trim() }.filter { it.isNotEmpty() }
        for (c in clauses) {
            val clean = stripModifier(c)
            if (clean.isEmpty()) continue
            if (looksLikeViewIdClause(c)) {
                ids.add(if (clean.contains(":id/")) clean else "$packageName:id/$clean")
            } else {
                texts.add(clean)
            }
        }
        return ids to texts
    }

    private fun clauseMatchesNode(clause: String, node: UiNodeSnapshot): Boolean {
        val text = node.text?.trim().orEmpty()
        val desc = node.contentDescription?.trim().orEmpty()
        val viewId = node.viewIdResourceName?.trim().orEmpty()
        val entry = BuiltinRules.extractResourceEntry(viewId).orEmpty()

        return when {
            clause.startsWith("=") -> {
                val target = clause.substring(1)
                target.isNotEmpty() && (text == target || desc == target || entry == target)
            }
            clause.startsWith("+") -> {
                val prefix = clause.substring(1)
                prefix.isNotEmpty() && (text.startsWith(prefix, ignoreCase = true) || desc.startsWith(prefix, ignoreCase = true))
            }
            clause.startsWith("-") -> {
                val suffix = clause.substring(1)
                suffix.isNotEmpty() && (text.endsWith(suffix, ignoreCase = true) || desc.endsWith(suffix, ignoreCase = true))
            }
            else -> {
                val idMatch = viewId.isNotEmpty() && (viewId == clause || entry == clause)
                val textMatch = text.isNotEmpty() && text.contains(clause, ignoreCase = true)
                val descMatch = desc.isNotEmpty() && desc.contains(clause, ignoreCase = true)
                idMatch || textMatch || descMatch
            }
        }
    }

    private fun stripModifier(clause: String): String =
        if (clause.startsWith("=") || clause.startsWith("+") || clause.startsWith("-")) {
            clause.substring(1).trim()
        } else {
            clause.trim()
        }

    private fun looksLikeViewIdClause(clause: String): Boolean {
        if (clause.startsWith("=") || clause.startsWith("+") || clause.startsWith("-")) return false
        return (clause.contains("_") || clause.contains(":id/")) && IDENTIFIER_LIKE_REGEX.matches(clause)
    }
}
