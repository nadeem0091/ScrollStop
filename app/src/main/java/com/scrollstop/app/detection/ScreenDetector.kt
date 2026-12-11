package com.scrollstop.app.detection

/**
 * A light, Android-free copy of the bits of a view node we care about.
 * Keeping the detector free of Android classes makes it unit-testable.
 */
data class NodeLite(
    val viewId: String? = null,
    val text: String? = null,
    val description: String? = null,
    val className: String? = null,
    val selected: Boolean = false,
    val visible: Boolean = true,
    val focused: Boolean = false,
    val heightPx: Int = 0,
    /** Screen position (only filled where covers need it). */
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
)

/** Read-only view of the current screen. Implemented with AccessibilityNodeInfo in the service. */
interface ScreenSnapshot {
    val packageName: String
    val windowHeightPx: Int

    /** Nodes whose full resource id is exactly [fullViewId] ("pkg:id/name"). */
    fun findById(fullViewId: String): List<NodeLite>

    /** Nodes whose text or content-description CONTAINS [text] (case-insensitive). */
    fun findByText(text: String): List<NodeLite>

    /** All visible nodes of [className] (only used if a rule lists class names). */
    fun findByClass(className: String): List<NodeLite> = emptyList()

    /**
     * Nodes whose content-description CONTAINS [text]. Some apps (YouTube feed) use virtual
     * views that the platform text search skips, so the real implementation walks the tree.
     */
    fun findByDescription(text: String): List<NodeLite> =
        findByText(text).filter { it.description?.contains(text, ignoreCase = true) == true }
}

data class DetectionResult(
    val isShortVideo: Boolean,
    val score: Int,
    val reasons: List<String>,
)

/** Applies [AppRule]s from [DetectionRules] to a [ScreenSnapshot]. Pure logic, no side effects. */
object ScreenDetector {

    private val NONE = DetectionResult(false, 0, emptyList())

    fun detect(rule: AppRule, screen: ScreenSnapshot): DetectionResult {
        if (screen.packageName !in rule.packages) return NONE
        if (rule.wholeApp) return DetectionResult(true, rule.threshold, listOf("wholeApp"))

        val pkg = screen.packageName
        fun full(id: String) = "$pkg:id/$id"

        // Veto first: if a "definitely not short video" view is visible, stop.
        for (id in rule.vetoViewIds) {
            if (screen.findById(full(id)).any { it.visible }) {
                return DetectionResult(false, 0, listOf("veto:$id"))
            }
        }

        var score = 0
        val reasons = mutableListOf<String>()
        val minHeight = (screen.windowHeightPx * rule.minPlayerHeightRatio).toInt()

        for (id in rule.playerViewIds) {
            val nodes = screen.findById(full(id))
            if (nodes.any { it.visible && screen.windowHeightPx > 0 && it.heightPx >= minHeight }) {
                score += 2
                reasons += "player:$id"
                break // one full-screen player is enough; don't double count nested ids
            }
        }

        if (reasons.isEmpty()) {
            for (d in rule.playerDescriptions) {
                val nodes = screen.findByDescription(d)
                if (nodes.any {
                        it.visible && screen.windowHeightPx > 0 && it.heightPx >= minHeight &&
                            it.description?.trim().equals(d, ignoreCase = true)
                    }
                ) {
                    score += 2
                    reasons += "playerDesc:$d"
                    break
                }
            }
        }

        for (label in rule.selectedTabLabels) {
            val nodes = screen.findByText(label)
            if (nodes.any { it.visible && it.selected && labelMatches(it, label) }) {
                score += 2
                reasons += "tab:$label"
                break
            }
        }

        for (id in rule.supportViewIds) {
            if (screen.findById(full(id)).any { it.visible }) {
                score += 1
                reasons += "support:$id"
            }
        }

        for (desc in rule.supportDescriptions) {
            val nodes = screen.findByDescription(desc)
            if (nodes.any { it.visible }) {
                score += 1
                reasons += "desc:$desc"
            }
        }

        for (cls in rule.playerClassNames) {
            if (screen.findByClass(cls).any { it.visible && it.heightPx >= minHeight }) {
                score += 1
                reasons += "class:$cls"
            }
        }

        return DetectionResult(score >= rule.threshold, score, reasons)
    }

    /**
     * A tab label matches when the node's text or description equals the label or starts
     * with it ("Shorts", "Shorts, tab 2 of 5"). "Watch Shorts later" does NOT match.
     */
    internal fun labelMatches(node: NodeLite, label: String): Boolean {
        fun ok(s: String?): Boolean {
            val t = s?.trim() ?: return false
            return t.equals(label, ignoreCase = true) ||
                t.startsWith("$label,", ignoreCase = true) ||
                t.startsWith("$label ", ignoreCase = true)
        }
        return ok(node.text) || ok(node.description)
    }

    internal fun labelEquals(node: NodeLite, label: String): Boolean =
        node.text?.trim().equals(label, ignoreCase = true) || node.description?.trim().equals(label, ignoreCase = true)

    /**
     * Returns the blocked URL if a browser's address bar shows a short-video page.
     * An address bar that has focus is ignored (the user is still typing).
     */
    fun detectBrowserUrl(rule: BrowserRule, screen: ScreenSnapshot): String? {
        if (screen.packageName != rule.packageName) return null
        for (id in rule.urlBarIds) {
            for (node in screen.findById("${rule.packageName}:id/$id")) {
                if (!node.visible || node.focused) continue
                val url = node.text ?: continue
                if (DetectionRules.isBlockedUrl(url)) return url
            }
        }
        return null
    }

    /**
     * Rectangles (left, top, right, bottom) of Shorts/Reels entry points that should be
     * hidden under a cover: shelves in the feed, Shorts thumbnails and the Shorts/Reels tab.
     * Never returns a rectangle taller than [AppRule.maxCoverHeightRatio] of the window, so
     * a wrong match can never hide the whole screen.
     */
    fun coverRects(rule: AppRule, screen: ScreenSnapshot): List<IntArray> {
        if (screen.packageName !in rule.packages || rule.wholeApp) return emptyList()
        val pkg = screen.packageName
        val maxH = (screen.windowHeightPx * rule.maxCoverHeightRatio).toInt()
        val out = ArrayList<IntArray>()
        fun add(n: NodeLite) {
            val h = n.bottom - n.top
            val w = n.right - n.left
            if (!n.visible || h <= 0 || w <= 0 || h > maxH) return
            val r = intArrayOf(n.left, n.top, n.right, n.bottom)
            if (out.none { it.contentEquals(r) }) out += r
        }
        rule.hideViewIds.forEach { id -> screen.findById("$pkg:id/$id").forEach(::add) }
        rule.hideLabels.forEach { label ->
            // Exact match only: Instagram's stories row is called "reels tray container"!
            screen.findByText(label).filter { labelEquals(it, label) && !it.selected }.forEach(::add)
        }
        rule.hideDescriptions.forEach { d -> screen.findByDescription(d).forEach(::add) }
        // A cover inside another cover (tab button + its label) is not needed.
        return out.filter { r ->
            out.none { o -> o !== r && o[0] <= r[0] && o[1] <= r[1] && o[2] >= r[2] && o[3] >= r[3] && !o.contentEquals(r) }
        }
    }

    /** True if a Settings screen looks like it is about removing / disabling [appLabel]. */
    fun detectTamper(screen: ScreenSnapshot, appLabel: String): Boolean {
        if (screen.packageName !in DetectionRules.settingsPackages) return false
        if (screen.findByText(appLabel).none { it.visible }) return false
        // The Accessibility page of our own service ("Use ScrollStop" switch).
        if (screen.findByText("Use $appLabel").any { it.visible }) return true
        if (screen.findByText("$appLabel استعمال کریں").any { it.visible }) return true
        return DetectionRules.tamperKeywords.any { kw -> screen.findByText(kw).any { it.visible } }
    }
}
