package com.scrollstop.app.service

import android.content.Context
import android.graphics.Rect
import java.io.File
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo

/**
 * DEBUG BUILDS ONLY: prints the visible view ids / descriptions of the current screen so
 * DetectionRules.kt can be updated when an app changes its design.
 *
 *     adb logcat -s ScrollStopDump
 *
 * Some phones (e.g. Infinix / Tecno) hide debug logs, so the last 30 dumps are also written to
 *     /sdcard/Android/data/com.scrollstop.app.debug/files/dumps/
 */
internal object ScreenDumper {
    const val TAG = "ScrollStopDump"
    private const val MAX_NODES = 600
    private const val MAX_DEPTH = 40

    private var counter = 0

    fun dump(context: Context, root: AccessibilityNodeInfo, windowHeight: Int) {
        val sb = StringBuilder("---- ${root.packageName} (window h=$windowHeight) ----\n")
        var count = 0
        val rect = Rect()

        fun walk(node: AccessibilityNodeInfo, depth: Int) {
            if (count >= MAX_NODES || depth > MAX_DEPTH) return
            count++
            try {
                if (node.isVisibleToUser) {
                    val id = node.viewIdResourceName
                    val desc = node.contentDescription
                    val text = node.text
                    if (id != null || desc != null || text != null) {
                        node.getBoundsInScreen(rect)
                        sb.append("  ".repeat(minOf(depth, 12)))
                            .append(id?.substringAfter(":id/") ?: "-")
                            .append(" | desc=").append(desc?.take(60) ?: "")
                            .append(" | text=").append(text?.take(40) ?: "")
                            .append(if (node.isSelected) " | SELECTED" else "")
                            .append(" | ").append(rect.toShortString())
                            .append('\n')
                    }
                }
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
        // Logcat lines are limited to ~4 KB; split.
        val text = sb.toString()
        text.chunked(3500).forEach { Log.d(TAG, it) }
        runCatching {
            val dir = File(context.getExternalFilesDir(null), "dumps").apply { mkdirs() }
            val n = counter++ % 30
            File(dir, "dump_%02d_%s.txt".format(n, root.packageName)).writeText(
                "time=${System.currentTimeMillis()}\n" + text,
            )
        }
    }
}
