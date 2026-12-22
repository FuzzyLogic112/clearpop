package io.github.fuzzylogic112.clearpop.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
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

    fun map(
        root: AccessibilityNodeInfo,
        packageName: String,
        activityClassName: String?,
        screenWidth: Int,
        screenHeight: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): MappedWindow {
        val snapshots = ArrayList<UiNodeSnapshot>(64)
        val liveNodes = HashMap<Int, AccessibilityNodeInfo>(64)
        val queue = ArrayDeque<Triple<AccessibilityNodeInfo, Int?, Int>>()
        val rect = Rect()

        var nextId = 1
        queue.addLast(Triple(root, null, 0))

        while (queue.isNotEmpty() && snapshots.size < MAX_NODES) {
            val (node, parentId, depth) = queue.removeFirst()
            val id = nextId++
            node.getBoundsInScreen(rect)

            val snap = UiNodeSnapshot(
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
            )
            snapshots.add(snap)
            liveNodes[id] = node

            if (depth < MAX_DEPTH) {
                val childCount = node.childCount
                for (i in 0 until childCount) {
                    if (snapshots.size + queue.size >= MAX_NODES) break
                    val child = node.getChild(i) ?: continue
                    queue.addLast(Triple(child, id, depth + 1))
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
}
