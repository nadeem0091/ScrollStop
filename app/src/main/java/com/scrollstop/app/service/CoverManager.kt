package com.scrollstop.app.service

import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.scrollstop.app.R

/**
 * Draws opaque "covers" (accessibility overlays) over Shorts shelves, Shorts thumbnails and
 * the Shorts/Reels tab, so they are not even seen. Covers do not take touches; if the user
 * still taps the hidden spot, the normal blocker leaves the Short.
 *
 * Views are reused between updates so scrolling does not create garbage.
 */
internal class CoverManager(private val service: Context) {

    private val wm = service.getSystemService(WindowManager::class.java)
    private val views = ArrayList<TextView>()
    private val shown = ArrayList<IntArray>()

    /** Package the covers belong to; covers are removed as soon as another app is in front. */
    var ownerPackage: String? = null
        private set

    val isShowing: Boolean get() = shown.isNotEmpty()

    private var silentShown: Boolean? = null

    fun show(pkg: String, rects: List<IntArray>, labelContext: Context, urdu: Boolean, silent: Boolean) {
        if (rects.isEmpty()) {
            clear()
            return
        }
        if (ownerPackage == pkg && silentShown == silent && sameRects(rects)) return
        ownerPackage = pkg
        silentShown = silent
        try {
            while (views.size < rects.size) views += newView(labelContext, urdu)
            val bg = if (silent) backgroundFor(pkg) else LABEL_BG
            rects.forEachIndexed { i, r ->
                views[i].text = when {
                    silent -> "" // looks like empty space in the app
                    r[3] - r[1] < SMALL_PX -> "🛑" // a tab button only gets the stop sign
                    else -> labelContext.getString(R.string.cover_label)
                }
                (views[i].background as? GradientDrawable)?.apply {
                    setColor(bg)
                    cornerRadius = if (silent) 0f else 12 * service.resources.displayMetrics.density
                }
                place(views[i], r, attached = i < shown.size)
            }
            for (i in rects.size until shown.size) runCatching { wm?.removeView(views[i]) }
            shown.clear()
            rects.forEach { shown += it.copyOf() }
        } catch (t: Throwable) {
            Log.w(TAG, "cover update failed", t)
            clear()
        }
    }

    fun clear() {
        for (i in 0 until shown.size) runCatching { wm?.removeView(views[i]) }
        shown.clear()
        ownerPackage = null
        silentShown = null
    }

    /** Plain background colour of the app, so a silent cover looks like empty space. */
    private fun backgroundFor(pkg: String): Int {
        val night = (service.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return when {
            !night -> 0xFFFFFFFF.toInt()
            pkg.startsWith("com.google.android.youtube") -> 0xFF0F0F0F.toInt()
            pkg.startsWith("com.facebook") -> 0xFF242526.toInt()
            else -> 0xFF000000.toInt()
        }
    }

    private fun sameRects(rects: List<IntArray>): Boolean =
        rects.size == shown.size && rects.indices.all { rects[it].contentEquals(shown[it]) }

    private fun place(v: View, r: IntArray, attached: Boolean) {
        val lp = WindowManager.LayoutParams(
            r[2] - r[0],
            r[3] - r[1],
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = r[0]
            y = r[1]
            windowAnimations = 0
        }
        if (attached) wm?.updateViewLayout(v, lp) else wm?.addView(v, lp)
    }

    private fun newView(ctx: Context, urdu: Boolean): TextView {
        val dp = ctx.resources.displayMetrics.density
        return TextView(ctx).apply {
            text = ctx.getString(R.string.cover_label)
            gravity = Gravity.CENTER
            setTextColor(0xFF9CA3AF.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 2
            if (urdu) runCatching { typeface = ResourcesCompat.getFont(ctx, R.font.noto_nastaliq_urdu) }
            background = GradientDrawable().apply {
                cornerRadius = 12 * dp
                setColor(LABEL_BG)
            }
        }
    }

    companion object {
        private const val TAG = "ScrollStop"
        private const val SMALL_PX = 160
        private const val LABEL_BG = 0xFF1F2937.toInt()
    }
}
