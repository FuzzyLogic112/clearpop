package io.github.fuzzylogic112.clearpop.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import io.github.fuzzylogic112.clearpop.core.engine.FastQueryPlan
import io.github.fuzzylogic112.clearpop.core.model.NodeBounds
import io.github.fuzzylogic112.clearpop.core.model.UiNodeSnapshot
import io.github.fuzzylogic112.clearpop.core.model.WindowSnapshot

data class MappedWindow(
    val snapshot: WindowSnapshot,
    val liveNodes: Map<Int, AccessibilityNodeInfo>,
)

object NodeSnapshotMapper {
    private const val MAX_NODES = 240
    private const val MAX_DEPTH = 20

    /**
     * Hybrid FastQuery + BFS window mapper:
     * 1. Executes native Android Accessibility IPC queries (findAccessibilityNodeInfosByViewId /
     *    findAccessibilityNodeInfosByText) FIRST and injects matching nodes + up to 2 ancestor
     *    levels into the snapshot so deep targets on 1,000+ node screens are NEVER truncated.
     * 2. Optionally performs a bounded BFS pass for screen-level context signals & exclusions
     *    (editing focus guard, non-splash exclusions, modal context verification).
     */
    fun mapHybrid(
        root: AccessibilityNodeInfo,
        packageName: String,
        activityClassName: String?,
        screenWidth: Int,
        screenHeight: Int,
        plan: FastQueryPlan,
        nowMs: Long = System.currentTimeMillis(),
    ): MappedWindow {
        val snapshots = ArrayList<UiNodeSnapshot>(96)
        val liveNodes = HashMap<Int, AccessibilityNodeInfo>(96)
        val visitedKeys = HashSet<String>(128)
        val rect = Rect()
        var nextId = 1

        fun makeNodeKey(node: AccessibilityNodeInfo, r: Rect): String {
            return "${node.viewIdResourceName.orEmpty()}|${node.className?.toString().orEmpty()}|${r.left},${r.top},${r.right},${r.bottom}|${node.text?.toString()?.take(12).orEmpty()}"
        }

        fun addNode(node: AccessibilityNodeInfo, parentId: Int?): Int {
            node.getBoundsInScreen(rect)
            val key = makeNodeKey(node, rect)
            if (!visitedKeys.add(key)) {
                // Find existing nodeId if already captured
                val existing = snapshots.firstOrNull {
                    it.bounds.left == rect.left &&
                        it.bounds.top == rect.top &&
                        it.bounds.right == rect.right &&
                        it.bounds.bottom == rect.bottom &&
                        it.viewIdResourceName == node.viewIdResourceName
                }
                if (existing != null) return existing.nodeId
            }

            val id = nextId++
            snapshots.add(
                UiNodeSnapshot(
                    nodeId = id,
                    parentId = parentId,
                    viewIdResourceName = node.viewIdResourceName,
                    className = node.className?.toString(),
                    text = node.text?.toString(),
                    contentDescription = node.contentDescription?.toString(),
                    clickable = node.isClickable,
                    enabled = node.isEnabled,
                    visibleToUser = node.isVisibleToUser,
                    editable = node.isEditable,
                    focused = node.isFocused,
                    bounds = NodeBounds(rect.left, rect.top, rect.right, rect.bottom),
                ),
            )
            liveNodes[id] = node
            return id
        }

        fun ingestFastHit(hit: AccessibilityNodeInfo) {
            // Capture up to 2 ancestor levels so resolveCompactClickableTarget works cleanly
            val p1 = runCatching { hit.parent }.getOrNull()
            val p2 = if (p1 != null) runCatching { p1.parent }.getOrNull() else null
            val p2Id = if (p2 != null) addNode(p2, null) else null
            val p1Id = if (p1 != null) addNode(p1, p2Id) else null
            addNode(hit, p1Id)
        }

        // Stage 1: Native O(1) FastQuery by View ID
        for (vid in plan.viewIds) {
            val hits = runCatching { root.findAccessibilityNodeInfosByViewId(vid) }.getOrNull().orEmpty()
            for (hit in hits) {
                ingestFastHit(hit)
            }
        }

        // Stage 2: Native FastQuery by Text
        for (kw in plan.textQueries) {
            val hits = runCatching { root.findAccessibilityNodeInfosByText(kw) }.getOrNull().orEmpty()
            var count = 0
            for (hit in hits) {
                if (count >= 6) break
                ingestFastHit(hit)
                count += 1
            }
        }

        // Stage 3: Bounded BFS for screen context & safety guards (editable focus, exclusion signals)
        if (plan.shouldRunBfsFallback || snapshots.isNotEmpty()) {
            val bfsBudget = if (plan.shouldRunBfsFallback) MAX_NODES else 90
            val queue = ArrayDeque<Triple<AccessibilityNodeInfo, Int?, Int>>()
            queue.addLast(Triple(root, null, 0))

            while (queue.isNotEmpty() && snapshots.size < bfsBudget) {
                val (node, parentId, depth) = queue.removeFirst()
                val id = addNode(node, parentId)

                if (depth < MAX_DEPTH) {
                    val childCount = runCatching { node.childCount }.getOrDefault(0)
                    for (i in 0 until childCount) {
                        if (snapshots.size + queue.size >= bfsBudget) break
                        val child = runCatching { node.getChild(i) }.getOrNull() ?: continue
                        queue.addLast(Triple(child, id, depth + 1))
                    }
                }
            }
        }

        return MappedWindow(
            snapshot = WindowSnapshot(
                packageName = packageName,
                activityClassName = activityClassName,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                nodes = snapshots,
                capturedAtMs = nowMs,
            ),
            liveNodes = liveNodes,
        )
    }

    /**
     * Full bounded BFS snapshot for the interactive Floating Capture Orb ("指哪拦哪").
     */
    fun map(
        root: AccessibilityNodeInfo,
        packageName: String,
        activityClassName: String?,
        screenWidth: Int,
        screenHeight: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): MappedWindow = mapHybrid(
        root = root,
        packageName = packageName,
        activityClassName = activityClassName,
        screenWidth = screenWidth,
        screenHeight = screenHeight,
        plan = FastQueryPlan(emptyList(), emptyList(), shouldRunBfsFallback = true),
        nowMs = nowMs,
    )
}
