package com.scrollstop.app.detection

/*
 * ============================================================================
 *  DETECTION RULES: the ONLY file you normally need to edit when YouTube,
 *  Instagram, Facebook or TikTok change their design.
 * ============================================================================
 *
 * How a screen is judged (see ScreenDetector.kt):
 *   Every signal that is found on screen adds points. When the total reaches
 *   `threshold`, the screen is treated as a short-video screen and is blocked.
 *   If ANY `vetoViewIds` is visible, the screen is never blocked.
 *
 *   Signal                     Points   Meaning
 *   -------------------------  ------   ------------------------------------------
 *   playerViewIds              2        A view with this resource id is visible AND
 *                                       fills at least `minPlayerHeightRatio` of the
 *                                       window height (a full-screen vertical player).
 *                                       The same id that is only small (a shelf or a
 *                                       preview in the feed) scores 0.
 *   selectedTabLabels          2        A tab/button whose text or content-description
 *                                       equals (or starts with) the label AND is
 *                                       *selected*. "Shorts" on the bottom bar of the
 *                                       YouTube home screen is NOT selected -> 0 points.
 *   supportViewIds             1        A visible view with this id (like/remix buttons
 *                                       that only exist inside the short-video player).
 *   supportDescriptions        1        A visible view whose content-description
 *                                       contains this text (case-insensitive).
 *   playerClassNames           1        A visible view of this class name fills the
 *                                       window height (rarely needed).
 *
 *   With threshold = 2 a single tiny button can never trigger a block; a
 *   full-screen player id or a selected Shorts/Reels tab can. When in doubt,
 *   RAISE the threshold: a missed Short is much better than blocking a normal
 *   video (false positives are worse than misses).
 *
 * View ids are written WITHOUT the package prefix; the detector adds
 * "<package>:id/" for every package of the rule.
 *
 * How to find new ids on a real phone:
 *   1. Install the debug build, enable Protection.
 *   2. Open the Shorts/Reels screen.
 *   3. Run:  adb logcat -s ScrollStopDump
 *      The debug build prints every visible view id + description of the
 *      current screen for the target apps (see ScreenDumper.kt).
 *   Or use Android Studio > Tools > Layout Inspector / `uiautomator dump`.
 *
 * Labels are matched in both English and Urdu because the other apps may run
 * in either language. Add more languages by adding more labels.
 */

/** Which app (or app family) a rule belongs to. Also used for settings and stats. */
enum class AppId {
    YOUTUBE,
    INSTAGRAM,
    FACEBOOK,
    TIKTOK,
    SNAPCHAT,
    BROWSER,
}

/** What to do when a short-video screen is detected. */
enum class BlockAction {
    /** Press Back (repeated once if needed). The rest of the app keeps working. */
    BACK,

    /** Go to the home screen: used when the whole app is short video (TikTok). */
    HOME,
}

data class AppRule(
    val app: AppId,
    val packages: Set<String>,
    val action: BlockAction = BlockAction.BACK,
    /** If true every screen of the app counts as short video (no other signals needed). */
    val wholeApp: Boolean = false,
    val playerViewIds: List<String> = emptyList(),
    val selectedTabLabels: List<String> = emptyList(),
    val supportViewIds: List<String> = emptyList(),
    val supportDescriptions: List<String> = emptyList(),
    val playerClassNames: List<String> = emptyList(),
    /** If any of these ids is visible the screen is NEVER blocked. */
    val vetoViewIds: List<String> = emptyList(),
    val threshold: Int = 2,
    val minPlayerHeightRatio: Float = 0.6f,
    /**
     * Player found by content-description instead of id (apps with obfuscated ids, e.g.
     * Facebook). Description must EQUAL one of these and the view must fill the screen.
     */
    val playerDescriptions: List<String> = emptyList(),
    // ---- "Hide Shorts in feeds": views covered with an overlay so they are not even seen.
    /** Views (by id) to cover, e.g. the Shorts shelf in the home feed. */
    val hideViewIds: List<String> = emptyList(),
    /** Buttons/headers whose text or description equals (or starts with) the label. */
    val hideLabels: List<String> = emptyList(),
    /** Views whose content-description contains this text (e.g. Shorts thumbnails). */
    val hideDescriptions: List<String> = emptyList(),
    /** Safety: a cover is never taller than this part of the window. */
    val maxCoverHeightRatio: Float = 0.5f,
)

/** One rule for web browsers: the address bar is read and compared with [blockedUrlParts]. */
data class BrowserRule(
    val packageName: String,
    /** Resource ids of the address bar (without package prefix). */
    val urlBarIds: List<String>,
)

object DetectionRules {

    // ------------------------------------------------------------------ YouTube
    val YOUTUBE = AppRule(
        app = AppId.YOUTUBE,
        packages = setOf("com.google.android.youtube"),
        playerViewIds = listOf(
            "reel_recycler",               // vertical pager of the Shorts player
            "reel_player_page_container",  // one Short inside the pager
            "reel_watch_player",           // Shorts video surface
        ),
        selectedTabLabels = listOf(
            "Shorts",      // bottom bar tab, English
            "شارٹس",       // bottom bar tab, Urdu
        ),
        supportViewIds = listOf(
            "shorts_container",
            "reel_dyn_remix",
            "reel_like_button",
            "reel_dislike_button",
            "reel_comments_button",
            "reel_main_title",
            "shorts_like_button",
        ),
        supportDescriptions = listOf(
            "Remix",          // only Shorts have the Remix button
        ),
        hideViewIds = listOf(
            "reel_shelf",                 // Shorts shelf in the home / subscriptions feed
            "reel_shelf_header",
            "shorts_shelf",
        ),
        hideLabels = listOf("Shorts", "شارٹس"),   // bottom-bar tab + shelf header
        hideDescriptions = listOf("play Short"), // each Shorts thumbnail: "<title>, … - play Short"
        // Note: no veto ids for YouTube. The normal watch page never contains
        // the reel_* ids above, so it is not blocked.
    )

    // ---------------------------------------------------------------- Instagram
    val INSTAGRAM = AppRule(
        app = AppId.INSTAGRAM,
        packages = setOf("com.instagram.android"),
        playerViewIds = listOf(
            "clips_viewer_view_pager",     // full-screen Reels viewer
            "clips_viewer_pager",
            "clips_video_container",
        ),
        selectedTabLabels = listOf(
            "Reels",
            "ریلز",
        ),
        supportViewIds = listOf(
            "clips_tab",                   // bottom bar Reels tab (only counts 1 point)
            "clips_ufi_component",         // like/comment/share column of a Reel
            "clips_author_username",
            "clips_media_component",
            "clips_caption_component",
        ),
        // Stories viewer and Direct messages must keep working.
        vetoViewIds = listOf(
            "reel_viewer_root",            // Instagram calls STORIES "reel" internally!
            "direct_thread_view",
        ),
        // Only the bottom-bar Reels tab. NOT a "Reels" label: Instagram's STORIES row is
        // described as "reels tray container" and must stay visible.
        hideViewIds = listOf("clips_tab"),
    )

    // ----------------------------------------------------------------- Facebook
    // Facebook draws most of its UI without resource ids, so content descriptions
    // and the selected Reels tab are the main signals.
    val FACEBOOK = AppRule(
        app = AppId.FACEBOOK,
        packages = setOf("com.facebook.katana", "com.facebook.lite"),
        playerViewIds = listOf(
            "reels_viewer_container",
            "video_reels_container",
        ),
        selectedTabLabels = listOf(
            "Reels",
            "Video",          // some regions show Reels inside the "Video" tab
            "ریلز",
        ),
        // Facebook 2026 (verified on device): the full-screen reel view is described "Reel"
        // and ids are obfuscated ("name removed").
        playerDescriptions = listOf("Reel", "ریل"),
        supportDescriptions = listOf(
            "Reels viewer",
            "Create reel",
            "Reel by",
            "Follow reel creator",
            "'s reels",       // "View <page>'s reels" next to the reel author
        ),
        // Facebook signals are weaker, so require 3 points (e.g. tab + 1 hint).
        threshold = 3,
        hideLabels = listOf("Reels", "ریلز"),
        // Bottom-bar tab is described "Reels, tab 2 of 6"
        hideDescriptions = listOf("Reels and short videos", "Reels, tab", "ریلز، ٹیب"),
    )

    // ------------------------------------------------------------------- TikTok
    val TIKTOK = AppRule(
        app = AppId.TIKTOK,
        packages = setOf(
            "com.zhiliaoapp.musically",
            "com.ss.android.ugc.trill",
            "com.zhiliaoapp.musically.go",
        ),
        action = BlockAction.HOME,
        wholeApp = true,
    )

    // ----------------------------------------------------- Snapchat (Spotlight)
    // Disabled by default in settings; chats and camera must keep working.
    val SNAPCHAT = AppRule(
        app = AppId.SNAPCHAT,
        packages = setOf("com.snapchat.android"),
        selectedTabLabels = listOf(
            "Spotlight",
            "اسپاٹ لائٹ",
        ),
        supportViewIds = listOf(
            "spotlight_container",
        ),
    )

    /** All in-app rules. Order does not matter. */
    val appRules: List<AppRule> = listOf(YOUTUBE, INSTAGRAM, FACEBOOK, TIKTOK, SNAPCHAT)

    // ------------------------------------------------------------------ Browsers
    val browserRules: List<BrowserRule> = listOf(
        BrowserRule("com.android.chrome", listOf("url_bar")),
        BrowserRule("com.chrome.beta", listOf("url_bar")),
        BrowserRule("com.sec.android.app.sbrowser", listOf("location_bar_edit_text", "custom_tab_toolbar_url_bar_text")),
        BrowserRule("org.mozilla.firefox", listOf("mozac_browser_toolbar_url_view", "url_bar_title")),
        BrowserRule("com.microsoft.emmx", listOf("url_bar")),
        BrowserRule("com.opera.browser", listOf("url_field")),
        BrowserRule("com.opera.mini.native", listOf("url_field")),
        BrowserRule("com.brave.browser", listOf("url_bar")),
    )

    /**
     * Parts of a web address that mean "short-video page". Matched case-insensitively
     * anywhere inside the address bar text (browsers often hide "https://www.").
     */
    val blockedUrlParts: List<String> = listOf(
        "youtube.com/shorts",
        "tiktok.com",
        "instagram.com/reel",   // covers /reel/ and /reels/
        "facebook.com/reel",    // covers /reel/ and /reels/
    )

    // ------------------------------------------------- Tamper protection (Settings)
    /** System apps watched while a PIN is set (uninstall / disable / force-stop guard). */
    val settingsPackages: Set<String> = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.miui.securitycenter",
        "com.samsung.android.packageinstaller",
        "com.android.vending",                 // Play Store "Uninstall" button
        "com.transsion.phonemaster",           // Infinix / Tecno app manager
    )

    /**
     * A Settings screen is treated as "trying to remove ScrollStop" when it shows the
     * app name AND one of these words.
     */
    val tamperKeywords: List<String> = listOf(
        "uninstall", "deactivate", "device admin", "admin app", "force stop",
        "ان انسٹال", "غیر فعال", "زبردستی روکیں",
    )

    // ------------------------------------------------------------------ Helpers
    fun ruleForPackage(packageName: String): AppRule? =
        appRules.firstOrNull { packageName in it.packages }

    fun browserRuleForPackage(packageName: String): BrowserRule? =
        browserRules.firstOrNull { it.packageName == packageName }

    fun packagesFor(app: AppId): Set<String> = when (app) {
        AppId.BROWSER -> browserRules.map { it.packageName }.toSet()
        else -> appRules.first { it.app == app }.packages
    }

    /** Every package the service needs to listen to (Settings packages are added at runtime). */
    val allWatchedPackages: Set<String>
        get() = appRules.flatMap { it.packages }.toSet() + browserRules.map { it.packageName }

    fun isBlockedUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val u = url.lowercase()
        return blockedUrlParts.any { u.contains(it) }
    }
}
