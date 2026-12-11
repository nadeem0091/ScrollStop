package com.scrollstop.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.scrollstop.app.BuildConfig
import com.scrollstop.app.MainActivity
import com.scrollstop.app.R
import com.scrollstop.app.ScrollStopApp
import com.scrollstop.app.data.BlockPolicy
import com.scrollstop.app.data.Decision
import com.scrollstop.app.data.Prefs
import com.scrollstop.app.data.UsageAccumulator
import com.scrollstop.app.detection.AppId
import com.scrollstop.app.detection.BlockAction
import com.scrollstop.app.detection.DetectionRules
import com.scrollstop.app.detection.ScreenDetector
import com.scrollstop.app.launchSafely
import com.scrollstop.app.util.DateUtil
import com.scrollstop.app.util.LocaleHelper
import com.scrollstop.app.util.Notifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * The blocking engine. Listens only to the packages in DetectionRules (set at runtime and
 * in res/xml/accessibility_service_config.xml), checks at most every [THROTTLE_MS] per
 * package and leaves short-video screens with Back (or Home for TikTok).
 *
 * Everything runs on the main thread: node queries are fast, cheap lookups by id/text
 * done inside the target app; no full-tree walk except the debug dump.
 */
class ShortsBlockerService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as ScrollStopApp

    @Volatile
    private var prefs = Prefs()
    private var prefsLoaded = false

    // Throttling
    private val lastCheckAt = HashMap<String, Long>()
    private val scheduledChecks = HashMap<String, Runnable>()

    // Blocking sequence (Back, Back again, then Home)
    private var lastActionAt = 0L
    private var lastOverlayAt = 0L
    private val lastRecordedAt = HashMap<AppId, Long>()
    private var overlayView: View? = null

    // Daily-limit time tracking
    private val usage = UsageAccumulator()
    private var usageDate: LocalDate = DateUtil.today()
    private val usedSeconds = HashMap<AppId, Long>()
    private val unsavedMs = HashMap<AppId, Long>()
    private var streakBrokenOn: LocalDate? = null
    private var tickingPackage: String? = null
    private val ticker = object : Runnable {
        override fun run() {
            val pkg = tickingPackage ?: return
            runCheck(pkg, force = true)
            if (tickingPackage != null) handler.postDelayed(this, TICK_MS)
        }
    }

    // Debug dump throttle
    private val lastDumpAt = HashMap<String, Long>()

    // "Hide Shorts in feeds" covers
    private var covers: CoverManager? = null
    private val coverWatch = object : Runnable {
        override fun run() {
            val c = covers ?: return
            if (!c.isShowing) return
            // Remove covers the moment another app (launcher, other app) is in front.
            var root: AccessibilityNodeInfo? = null
            try {
                root = rootInActiveWindow
                if (root?.packageName?.toString() != c.ownerPackage) c.clear()
            } catch (_: Throwable) {
                c.clear()
            } finally {
                root.safeRecycle()
            }
            if (c.isShowing) handler.postDelayed(this, COVER_WATCH_MS)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        app.container.serviceRunning.value = true
        Notifier.cancelProtectionOff(this)
        covers = CoverManager(this)

        scope.launchSafely {
            app.container.prefsRepository.prefs.collect { p ->
                val first = !prefsLoaded
                val tamperChanged = first || p.uninstallProtection != prefs.uninstallProtection ||
                    p.hasPin != prefs.hasPin
                prefs = p
                prefsLoaded = true
                LocaleHelper.cachedLanguage = p.language
                if (tamperChanged) updateWatchedPackages()
                if (first && !p.onboardingDone) bringAppToFront(null)
                // Self-control timer finished while we were running: commit the "off".
                if (p.protectionOn && p.pendingOffAt > 0 && System.currentTimeMillis() >= p.pendingOffAt) {
                    app.container.prefsRepository.setProtection(false, DateUtil.todayEpochDay())
                }
            }
        }
        scope.launchSafely {
            app.container.prefsRepository.prefs.map { it.pendingOffAt }.distinctUntilChanged().collect { at ->
                if (at > 0) {
                    val delay = (at - System.currentTimeMillis()).coerceAtLeast(0)
                    handler.postDelayed({
                        scope.launchSafely {
                            val p = app.container.prefsRepository.current()
                            if (p.pendingOffAt > 0 && System.currentTimeMillis() >= p.pendingOffAt) {
                                app.container.prefsRepository.setProtection(false, DateUtil.todayEpochDay())
                            }
                        }
                    }, delay + 500)
                }
            }
        }
        scope.launchSafely { reloadUsage() }
    }

    /** Listen only to target apps (+ Settings / installer while a PIN is set) to save battery. */
    private fun updateWatchedPackages() {
        val info = serviceInfo ?: return
        val pkgs = DetectionRules.allWatchedPackages.toMutableSet()
        // With a PIN, Settings / installer / Play Store are watched so ScrollStop can't be removed.
        if (prefs.hasPin) pkgs += DetectionRules.settingsPackages
        info.packageNames = pkgs.toTypedArray()
        info.flags = info.flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        runCatching { serviceInfo = info }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (!prefsLoaded) return
        val now = System.currentTimeMillis()
        val last = lastCheckAt[pkg] ?: 0L
        // While covers are on screen, follow scrolling more closely so they stay in place.
        val throttle = if (covers?.isShowing == true) COVER_THROTTLE_MS else THROTTLE_MS
        if (now - last >= throttle) {
            runCheck(pkg, force = false)
        } else if (!scheduledChecks.containsKey(pkg)) {
            // Trailing check so the final state after a burst of events is always evaluated.
            val r = Runnable {
                scheduledChecks.remove(pkg)
                runCheck(pkg, force = false)
            }
            scheduledChecks[pkg] = r
            handler.postDelayed(r, (throttle - (now - last)).coerceAtLeast(0))
        }
    }

    private fun runCheck(eventPkg: String, force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force) lastCheckAt[eventPkg] = now
        var root: AccessibilityNodeInfo? = null
        try {
            root = rootInActiveWindow ?: run {
                covers?.clear()
                return stopTicking(eventPkg)
            }
            val pkg = root.packageName?.toString() ?: return
            // The user left the app we were timing (e.g. went to the launcher).
            if (pkg != eventPkg) stopTicking(eventPkg)
            val rect = Rect()
            root.getBoundsInScreen(rect)
            val height = if (rect.height() > 0) rect.height() else resources.displayMetrics.heightPixels
            val snapshot = NodeSnapshot(root, pkg, height)

            if (BuildConfig.DEBUG && pkg !in DetectionRules.settingsPackages) maybeDump(root, pkg, height, now)

            // 1) Tamper protection on system Settings pages.
            if (pkg in DetectionRules.settingsPackages) {
                covers?.clear()
                checkTamper(snapshot, now)
                return
            }

            // 2) In-app short-video screens.
            val rule = DetectionRules.ruleForPackage(pkg)
            if (rule != null) {
                val result = ScreenDetector.detect(rule, snapshot)
                if (BuildConfig.DEBUG && result.score > 0) Log.d(TAG, "$pkg score=${result.score} ${result.reasons}")
                handleDetection(rule.app, pkg, result.isShortVideo, rule.action, now)
                if (result.isShortVideo) covers?.clear() else updateCovers(rule, snapshot, pkg, now)
                return
            }
            covers?.clear()

            // 3) Browsers.
            val browser = DetectionRules.browserRuleForPackage(pkg)
            if (browser != null) {
                val url = ScreenDetector.detectBrowserUrl(browser, snapshot)
                handleDetection(AppId.BROWSER, pkg, url != null, BlockAction.BACK, now)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "check failed", t)
        } finally {
            root.safeRecycle()
        }
    }

    private fun handleDetection(appId: AppId, pkg: String, isShort: Boolean, action: BlockAction, now: Long) {
        rollUsageDay()
        if (!isShort) {
            usage.stop(appId)
            stopTicking(pkg)
            return
        }
        val decision = BlockPolicy.decide(prefs, appId, now, DateUtil.minuteOfDay(), usedSeconds[appId] ?: 0L)
        when (decision) {
            Decision.ALLOW -> {
                usage.stop(appId)
                stopTicking(pkg)
            }
            Decision.ALLOW_COUNTING -> {
                addUsage(appId, usage.onSeen(appId, now))
                startTicking(pkg)
            }
            Decision.BLOCK -> {
                usage.stop(appId)
                stopTicking(pkg)
                block(appId, pkg, action, attempt = 0)
            }
        }
    }

    /**
     * attempt 0: first action (+ stats + message), then re-check after [VERIFY_MS].
     * attempt 1: still on Shorts -> Back once more. attempt 2: still there -> Home.
     */
    private fun block(appId: AppId, pkg: String, action: BlockAction, attempt: Int) {
        val now = System.currentTimeMillis()
        if (attempt == 0 && now - lastActionAt < MIN_ACTION_GAP_MS) return
        lastActionAt = now
        val global = if (action == BlockAction.HOME || attempt >= 2) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK
        performGlobalAction(global)

        // One Short can fire many events: count it once per [RECORD_GAP_MS].
        if (attempt == 0 && now - (lastRecordedAt[appId] ?: 0L) > RECORD_GAP_MS) {
            lastRecordedAt[appId] = now
            scope.launchSafely { app.container.statsRepository.recordBlock(appId) }
            showBlockedMessage()
        }
        if (attempt < 2 && global == GLOBAL_ACTION_BACK) {
            handler.postDelayed({ verifyStillBlocked(appId, pkg, action, attempt + 1) }, VERIFY_MS)
        }
    }

    private fun verifyStillBlocked(appId: AppId, pkg: String, action: BlockAction, attempt: Int) {
        var root: AccessibilityNodeInfo? = null
        try {
            root = rootInActiveWindow ?: return
            val current = root.packageName?.toString() ?: return
            if (current != pkg) return
            val rect = Rect().also { root.getBoundsInScreen(it) }
            val snapshot = NodeSnapshot(root, current, rect.height().takeIf { it > 0 } ?: resources.displayMetrics.heightPixels)
            val still = DetectionRules.ruleForPackage(current)?.let { ScreenDetector.detect(it, snapshot).isShortVideo }
                ?: DetectionRules.browserRuleForPackage(current)?.let { ScreenDetector.detectBrowserUrl(it, snapshot) != null }
                ?: false
            if (still) block(appId, pkg, action, attempt)
        } catch (t: Throwable) {
            Log.w(TAG, "verify failed", t)
        } finally {
            root.safeRecycle()
        }
    }

    // ------------------------------------------------------------ Covers

    private fun updateCovers(rule: com.scrollstop.app.detection.AppRule, snapshot: NodeSnapshot, pkg: String, now: Long) {
        val c = covers ?: return
        val p = prefs
        // Hide only what would be blocked anyway (respects Off and an unused daily limit).
        val wouldBlock = p.hideShortsInFeeds &&
            BlockPolicy.decide(p, rule.app, now, DateUtil.minuteOfDay(), usedSeconds[rule.app] ?: 0L) == Decision.BLOCK
        if (!wouldBlock) {
            c.clear()
            return
        }
        val rects = ScreenDetector.coverRects(rule, snapshot)
        val wasShowing = c.isShowing
        c.show(pkg, rects, LocaleHelper.localizedContext(this, p.language), p.language == LocaleHelper.URDU, p.silentMode)
        if (c.isShowing && !wasShowing) handler.postDelayed(coverWatch, COVER_WATCH_MS)
    }

    // ------------------------------------------------------------ Tamper protection

    private fun checkTamper(snapshot: NodeSnapshot, now: Long) {
        val p = prefs
        // Guard whenever a PIN exists, even while blocking is paused: only the parent may remove it.
        if (!p.hasPin) return
        if (now < app.container.settingsUnlockedUntil) return
        if (now - lastActionAt < MIN_ACTION_GAP_MS) return
        val label = getString(R.string.app_name)
        if (ScreenDetector.detectTamper(snapshot, label)) {
            lastActionAt = now
            performGlobalAction(GLOBAL_ACTION_BACK)
            bringAppToFront(MainActivity.EXTRA_TAMPER)
        }
    }

    private fun bringAppToFront(extra: String?) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            if (extra != null) putExtra(extra, true)
        }
        runCatching { startActivity(intent) }
    }

    // ------------------------------------------------------------ Daily limit time

    private fun rollUsageDay() {
        val today = DateUtil.today()
        if (today != usageDate) {
            usageDate = today
            usedSeconds.clear()
            unsavedMs.clear()
            usage.stopAll()
        }
    }

    private suspend fun reloadUsage() {
        val today = DateUtil.today()
        usageDate = today
        for (id in AppId.entries) usedSeconds[id] = app.container.statsRepository.usedSeconds(id, today)
    }

    private fun addUsage(appId: AppId, ms: Long) {
        if (ms <= 0) return
        val total = (unsavedMs[appId] ?: 0L) + ms
        val whole = total / 1000
        unsavedMs[appId] = total % 1000
        if (whole > 0) {
            usedSeconds[appId] = (usedSeconds[appId] ?: 0L) + whole
            val date = usageDate
            scope.launchSafely { app.container.statsRepository.addUsedSeconds(appId, whole, date) }
        }
        if (streakBrokenOn != usageDate) {
            streakBrokenOn = usageDate
            scope.launchSafely { app.container.prefsRepository.breakStreak(usageDate.toEpochDay()) }
        }
    }

    private fun startTicking(pkg: String) {
        if (tickingPackage == pkg) return
        tickingPackage = pkg
        handler.removeCallbacks(ticker)
        handler.postDelayed(ticker, TICK_MS)
    }

    private fun stopTicking(pkg: String) {
        if (tickingPackage == pkg) {
            tickingPackage = null
            handler.removeCallbacks(ticker)
        }
    }

    // ------------------------------------------------------------ Overlay message

    private fun showBlockedMessage() {
        if (prefs.silentMode) return // block quietly: nobody should notice an app is doing it
        val now = System.currentTimeMillis()
        if (now - lastOverlayAt < OVERLAY_GAP_MS) return
        lastOverlayAt = now
        try {
            removeOverlay()
            val ctx = LocaleHelper.localizedContext(this, prefs.language)
            val dp = resources.displayMetrics.density
            val view = TextView(ctx).apply {
                text = ctx.getString(R.string.overlay_blocked)
                setTextColor(0xFFFFFFFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
                gravity = Gravity.CENTER
                setPadding((22 * dp).toInt(), (14 * dp).toInt(), (22 * dp).toInt(), (14 * dp).toInt())
                if (prefs.language == LocaleHelper.URDU) {
                    runCatching { typeface = ResourcesCompat.getFont(ctx, R.font.noto_nastaliq_urdu) }
                    setLineSpacing(0f, 1.25f)
                }
                background = GradientDrawable().apply {
                    cornerRadius = 24 * dp
                    setColor(ContextCompat.getColor(ctx, R.color.brand_teal))
                }
                elevation = 8 * dp
            }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = (120 * dp).toInt()
                windowAnimations = android.R.style.Animation_Toast
            }
            getSystemService(WindowManager::class.java)?.addView(view, lp)
            overlayView = view
            handler.postDelayed({ removeOverlay() }, OVERLAY_SHOW_MS)
        } catch (t: Throwable) {
            Log.w(TAG, "overlay failed", t)
        }
    }

    private fun removeOverlay() {
        val v = overlayView ?: return
        overlayView = null
        runCatching { getSystemService(WindowManager::class.java)?.removeView(v) }
    }

    // ------------------------------------------------------------ Debug

    private fun maybeDump(root: AccessibilityNodeInfo, pkg: String, height: Int, now: Long) {
        if (now - (lastDumpAt[pkg] ?: 0L) < DUMP_GAP_MS) return
        lastDumpAt[pkg] = now
        ScreenDumper.dump(this, root, height)
    }

    // ------------------------------------------------------------ Lifecycle

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        onStopped()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        onStopped()
        scope.cancel()
        super.onDestroy()
    }

    private var stopped = false

    private fun onStopped() {
        if (stopped) return
        stopped = true
        handler.removeCallbacksAndMessages(null)
        removeOverlay()
        covers?.clear()
        app.container.serviceRunning.value = false
        // The user (or the system) switched the service off while protection is wanted.
        if (prefs.onboardingDone && prefs.isProtectionActive(System.currentTimeMillis())) {
            Notifier.showProtectionOff(this)
        }
    }

    companion object {
        private const val TAG = "ScrollStop"
        private const val THROTTLE_MS = 300L
        private const val VERIFY_MS = 450L
        private const val MIN_ACTION_GAP_MS = 700L
        private const val TICK_MS = 5_000L
        private const val OVERLAY_GAP_MS = 3_000L
        private const val RECORD_GAP_MS = 3_000L
        private const val OVERLAY_SHOW_MS = 2_500L
        private const val DUMP_GAP_MS = 2_000L
        private const val COVER_THROTTLE_MS = 120L
        private const val COVER_WATCH_MS = 400L
    }
}
