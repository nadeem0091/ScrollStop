package com.scrollstop.app.service

import android.graphics.Rect
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.scrollstop.app.detection.NodeLite
import com.scrollstop.app.detection.ScreenSnapshot

/** Recycles a node on Android 12 and older (a no-op and deprecated on 13+). */
@Suppress("DEPRECATION")
internal fun AccessibilityNodeInfo?.safeRecycle() {
    if (this == null || Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return
    runCatching { recycle() }
}

internal fun AccessibilityNodeInfo.toLite(rect: Rect = Rect()): NodeLite {
    getBoundsInScreen(rect)
    return NodeLite(
        viewId = viewIdResourceName,
        text = text?.toString(),
        description = contentDescription?.toString(),
        className = className?.toString(),
        selected = isSelected,
        visible = isVisibleToUser,
        focused = isFocused,
        heightPx = rect.height(),
        left = rect.left,
        top = rect.top,
        right = rect.right,
        bottom = rect.bottom,
    )
}

/**
 * [ScreenSnapshot] backed by the live accessibility tree. Every query copies what it
 * needs into [NodeLite]s and recycles the platform nodes right away, so nothing leaks.
 * Results are cached for the lifetime of one check.
 */
internal class NodeSnapshot(
    private val root: AccessibilityNodeInfo,
    override val packageName: String,
    override val windowHeightPx: Int,
) : ScreenSnapshot {

    private val idCache = HashMap<String, List<NodeLite>>()
    private var described: List<NodeLite>? = null
    private val textCache = HashMap<String, List<NodeLite>>()
    private val rect = Rect()

    override fun findById(fullViewId: String): List<NodeLite> = idCache.getOrPut(fullViewId) {
        collect { root.findAccessibilityNodeInfosByViewId(fullViewId) }
    }

    override fun findByText(text: String): List<NodeLite> = textCache.getOrPut(text.lowercase()) {
        collect { root.findAccessibilityNodeInfosByText(text) }
    }

    override fun findByDescription(text: String): List<NodeLite> =
        allDescribed().filter { it.description?.contains(text, ignoreCase = true) == true }

    /** One walk of the tree per check, collecting every visible node that has a description. */
    private fun allDescribed(): List<NodeLite> {
        described?.let { return it }
        val out = ArrayList<NodeLite>()
        var count = 0
        fun walk(node: AccessibilityNodeInfo, depth: Int) {
            if (count >= MAX_WALK_NODES || depth > MAX_WALK_DEPTH) return
            count++
            try {
                if (node.contentDescription != null && node.isVisibleToUser) out += node.toLite(rect)
                for (i in 0 until node.childCount) {
                    val child = node.getChild(i) ?: continue
                    walk(child, depth + 1)
                    child.safeRecycle()
                }
            } catch (_: Throwable) {
                // stale node
            }
        }
        walk(root, 0)
        described = out
        return out
    }

    private inline fun collect(query: () -> List<AccessibilityNodeInfo>?): List<NodeLite> {
        val nodes = try {
            query()
        } catch (t: Throwable) {
            Log.w(TAG, "query failed", t)
            null
        } ?: return emptyList()
        val out = ArrayList<NodeLite>(nodes.size)
        for (n in nodes) {
            try {
                out += n.toLite(rect)
            } catch (_: Throwable) {
                // Node went stale while reading it; ignore.
            } finally {
                n.safeRecycle()
            }
        }
        return out
    }

    companion object {
        private const val TAG = "ScrollStop"
        private const val MAX_WALK_NODES = 800
        private const val MAX_WALK_DEPTH = 40
    }
}
