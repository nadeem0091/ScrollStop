package com.scrollstop.app

import com.scrollstop.app.detection.DetectionRules
import com.scrollstop.app.detection.NodeLite
import com.scrollstop.app.detection.ScreenDetector
import com.scrollstop.app.detection.ScreenSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-memory screen used to test rules without a phone. */
private class FakeScreen(
    override val packageName: String,
    override val windowHeightPx: Int = 2000,
    private val nodes: List<NodeLite>,
) : ScreenSnapshot {
    override fun findById(fullViewId: String) = nodes.filter { it.viewId == fullViewId }
    override fun findByText(text: String) = nodes.filter {
        it.text?.contains(text, ignoreCase = true) == true || it.description?.contains(text, ignoreCase = true) == true
    }
}

class DetectionRulesTest {

    private val yt = "com.google.android.youtube"
    private val ig = "com.instagram.android"

    @Test
    fun youtube_fullScreenShortsPlayer_isBlocked() {
        val screen = FakeScreen(yt, nodes = listOf(NodeLite(viewId = "$yt:id/reel_recycler", heightPx = 1900)))
        assertTrue(ScreenDetector.detect(DetectionRules.YOUTUBE, screen).isShortVideo)
    }

    @Test
    fun youtube_smallShortsShelfInHomeFeed_isNotBlocked() {
        // Same id but only a 500px shelf, and the Shorts tab is NOT selected.
        val screen = FakeScreen(
            yt,
            nodes = listOf(
                NodeLite(viewId = "$yt:id/reel_recycler", heightPx = 500),
                NodeLite(description = "Shorts", selected = false, heightPx = 120),
            ),
        )
        assertFalse(ScreenDetector.detect(DetectionRules.YOUTUBE, screen).isShortVideo)
    }

    @Test
    fun youtube_normalVideoPlayer_isNotBlocked() {
        val screen = FakeScreen(
            yt,
            nodes = listOf(
                NodeLite(viewId = "$yt:id/watch_player", heightPx = 600),
                NodeLite(description = "Shorts", selected = false),
                NodeLite(description = "Like this video"),
            ),
        )
        val r = ScreenDetector.detect(DetectionRules.YOUTUBE, screen)
        assertFalse(r.isShortVideo)
        assertEquals(0, r.score)
    }

    @Test
    fun youtube_selectedShortsTab_isBlocked() {
        val screen = FakeScreen(yt, nodes = listOf(NodeLite(description = "Shorts", selected = true)))
        assertTrue(ScreenDetector.detect(DetectionRules.YOUTUBE, screen).isShortVideo)
    }

    @Test
    fun youtube_urduSelectedTab_isBlocked() {
        val screen = FakeScreen(yt, nodes = listOf(NodeLite(text = "شارٹس", selected = true)))
        assertTrue(ScreenDetector.detect(DetectionRules.YOUTUBE, screen).isShortVideo)
    }

    @Test
    fun youtube_singleSupportButton_isNotEnough() {
        val screen = FakeScreen(yt, nodes = listOf(NodeLite(viewId = "$yt:id/reel_like_button")))
        val r = ScreenDetector.detect(DetectionRules.YOUTUBE, screen)
        assertEquals(1, r.score)
        assertFalse(r.isShortVideo)
    }

    @Test
    fun youtube_twoSupportButtons_reachThreshold() {
        val screen = FakeScreen(
            yt,
            nodes = listOf(
                NodeLite(viewId = "$yt:id/reel_like_button"),
                NodeLite(viewId = "$yt:id/reel_comments_button"),
            ),
        )
        assertTrue(ScreenDetector.detect(DetectionRules.YOUTUBE, screen).isShortVideo)
    }

    @Test
    fun invisibleNodes_doNotCount() {
        val screen = FakeScreen(yt, nodes = listOf(NodeLite(viewId = "$yt:id/reel_recycler", heightPx = 1900, visible = false)))
        assertFalse(ScreenDetector.detect(DetectionRules.YOUTUBE, screen).isShortVideo)
    }

    @Test
    fun tabLabel_mustMatchStartNotJustContain() {
        assertTrue(ScreenDetector.labelMatches(NodeLite(description = "Shorts, tab 2 of 5"), "Shorts"))
        assertFalse(ScreenDetector.labelMatches(NodeLite(description = "Watch more Shorts"), "Shorts"))
    }

    @Test
    fun instagram_reelsViewer_isBlocked() {
        val screen = FakeScreen(ig, nodes = listOf(NodeLite(viewId = "$ig:id/clips_viewer_view_pager", heightPx = 1950)))
        assertTrue(ScreenDetector.detect(DetectionRules.INSTAGRAM, screen).isShortVideo)
    }

    @Test
    fun instagram_storiesViewer_isVetoed() {
        val screen = FakeScreen(
            ig,
            nodes = listOf(
                NodeLite(viewId = "$ig:id/reel_viewer_root", heightPx = 1950),
                NodeLite(viewId = "$ig:id/clips_viewer_view_pager", heightPx = 1950),
            ),
        )
        assertFalse(ScreenDetector.detect(DetectionRules.INSTAGRAM, screen).isShortVideo)
    }

    @Test
    fun instagram_feedWithReelsTabButton_isNotBlocked() {
        val screen = FakeScreen(ig, nodes = listOf(NodeLite(viewId = "$ig:id/clips_tab"), NodeLite(description = "Reels", selected = false)))
        assertFalse(ScreenDetector.detect(DetectionRules.INSTAGRAM, screen).isShortVideo)
    }

    @Test
    fun facebook_needsThreePoints() {
        val fb = "com.facebook.katana"
        val onlyTab = FakeScreen(fb, nodes = listOf(NodeLite(description = "Reels, tab 3 of 6", selected = true)))
        assertFalse(ScreenDetector.detect(DetectionRules.FACEBOOK, onlyTab).isShortVideo)
        val tabAndHint = FakeScreen(
            fb,
            nodes = listOf(
                NodeLite(description = "Reels, tab 3 of 6", selected = true),
                NodeLite(description = "Create reel"),
            ),
        )
        assertTrue(ScreenDetector.detect(DetectionRules.FACEBOOK, tabAndHint).isShortVideo)
    }

    @Test
    fun tiktok_wholeAppIsBlocked() {
        val screen = FakeScreen("com.zhiliaoapp.musically", nodes = emptyList())
        assertTrue(ScreenDetector.detect(DetectionRules.TIKTOK, screen).isShortVideo)
    }

    @Test
    fun rule_ignoresOtherPackages() {
        val screen = FakeScreen("com.whatsapp", nodes = listOf(NodeLite(description = "Shorts", selected = true)))
        assertFalse(ScreenDetector.detect(DetectionRules.YOUTUBE, screen).isShortVideo)
    }

    @Test
    fun ruleForPackage_findsFacebookLite() {
        assertEquals(DetectionRules.FACEBOOK, DetectionRules.ruleForPackage("com.facebook.lite"))
        assertNull(DetectionRules.ruleForPackage("com.whatsapp"))
    }

    @Test
    fun browserUrls() {
        assertTrue(DetectionRules.isBlockedUrl("youtube.com/shorts/abc123"))
        assertTrue(DetectionRules.isBlockedUrl("https://m.YouTube.com/shorts/x"))
        assertTrue(DetectionRules.isBlockedUrl("www.tiktok.com/@someone"))
        assertTrue(DetectionRules.isBlockedUrl("instagram.com/reels/xyz"))
        assertTrue(DetectionRules.isBlockedUrl("facebook.com/reel/123"))
        assertFalse(DetectionRules.isBlockedUrl("youtube.com/watch?v=abc"))
        assertFalse(DetectionRules.isBlockedUrl("instagram.com/someuser"))
        assertFalse(DetectionRules.isBlockedUrl(null))
    }

    @Test
    fun browser_focusedAddressBar_isIgnored() {
        val chrome = DetectionRules.browserRuleForPackage("com.android.chrome")!!
        val typing = FakeScreen("com.android.chrome", nodes = listOf(NodeLite(viewId = "com.android.chrome:id/url_bar", text = "youtube.com/shorts", focused = true)))
        assertNull(ScreenDetector.detectBrowserUrl(chrome, typing))
        val viewing = FakeScreen("com.android.chrome", nodes = listOf(NodeLite(viewId = "com.android.chrome:id/url_bar", text = "youtube.com/shorts/abc")))
        assertEquals("youtube.com/shorts/abc", ScreenDetector.detectBrowserUrl(chrome, viewing))
    }

    @Test
    fun tamper_requiresAppNameAndKeyword() {
        val settings = "com.android.settings"
        val appInfo = FakeScreen(settings, nodes = listOf(NodeLite(text = "ScrollStop"), NodeLite(text = "Uninstall")))
        assertTrue(ScreenDetector.detectTamper(appInfo, "ScrollStop"))
        val otherApp = FakeScreen(settings, nodes = listOf(NodeLite(text = "WhatsApp"), NodeLite(text = "Uninstall")))
        assertFalse(ScreenDetector.detectTamper(otherApp, "ScrollStop"))
        val appList = FakeScreen(settings, nodes = listOf(NodeLite(text = "ScrollStop"), NodeLite(text = "WhatsApp")))
        assertFalse(ScreenDetector.detectTamper(appList, "ScrollStop"))
        val accessibilityPage = FakeScreen(settings, nodes = listOf(NodeLite(text = "ScrollStop"), NodeLite(text = "Use ScrollStop")))
        assertTrue(ScreenDetector.detectTamper(accessibilityPage, "ScrollStop"))
    }

    @Test
    fun covers_shelfAndTab_butNeverHugeOrSelected() {
        val nodes = listOf(
            // Shorts shelf header + 2 thumbnails in the home feed
            NodeLite(text = "Shorts", left = 0, top = 400, right = 720, bottom = 460),
            NodeLite(description = "Funny cat, 2M views - play Short", left = 0, top = 470, right = 350, bottom = 900),
            NodeLite(description = "Cricket, 1M views - play Short", left = 370, top = 470, right = 720, bottom = 900),
            // bottom-bar Shorts tab (not selected)
            NodeLite(description = "Shorts", left = 150, top = 1500, right = 290, bottom = 1600),
            // a normal video: must not be covered
            NodeLite(description = "Normal video - 10 minutes", left = 0, top = 1000, right = 720, bottom = 1400),
            // a giant node that also says play Short: too tall, skipped for safety
            NodeLite(description = "play Short", left = 0, top = 0, right = 720, bottom = 1900),
        )
        val rects = ScreenDetector.coverRects(DetectionRules.YOUTUBE, FakeScreen(yt, nodes = nodes))
        assertEquals(4, rects.size)
        assertTrue(rects.none { it[1] == 1000 })
        assertTrue(rects.none { it[3] - it[1] > 1000 })

        // Inside the Shorts player the selected tab is not "covered" (the screen is blocked instead).
        val selected = FakeScreen(yt, nodes = listOf(NodeLite(description = "Shorts", selected = true, top = 1500, bottom = 1600, right = 100)))
        assertTrue(ScreenDetector.coverRects(DetectionRules.YOUTUBE, selected).isEmpty())
        // TikTok is never covered (whole app is left instead).
        assertTrue(ScreenDetector.coverRects(DetectionRules.TIKTOK, FakeScreen("com.zhiliaoapp.musically", nodes = nodes)).isEmpty())
    }

    @Test
    fun instagram_storiesTray_isNeverCovered_reelsTabIs() {
        val nodes = listOf(
            NodeLite(description = "reels tray container", left = 0, top = 192, right = 720, bottom = 451),
            NodeLite(viewId = "$ig:id/clips_tab", description = "Reels", left = 144, top = 1416, right = 288, bottom = 1504),
        )
        val rects = ScreenDetector.coverRects(DetectionRules.INSTAGRAM, FakeScreen(ig, nodes = nodes))
        assertEquals(1, rects.size)
        assertEquals(1416, rects[0][1])
    }

    @Test
    fun facebook2026_reelViewer_isDetected_feedReelIsNot() {
        val fb = "com.facebook.katana"
        val viewer = FakeScreen(fb, nodes = listOf(
            NodeLite(description = "Reel", heightPx = 1408, top = 80, bottom = 1488, right = 720),
            NodeLite(description = "View Zindagi Gulzar Hai's reels", heightPx = 72),
            NodeLite(description = "Reels, tab 2 of 6", selected = true, heightPx = 112),
        ))
        assertTrue(ScreenDetector.detect(DetectionRules.FACEBOOK, viewer).isShortVideo)

        // A small reel card inside the home feed is not the reel viewer.
        val feed = FakeScreen(fb, nodes = listOf(
            NodeLite(description = "Reel", heightPx = 500),
            NodeLite(description = "Home, tab 1 of 6", selected = true, heightPx = 112),
            NodeLite(description = "Reels, tab 2 of 6", heightPx = 112, left = 120, top = 1488, right = 240, bottom = 1600),
        ))
        assertFalse(ScreenDetector.detect(DetectionRules.FACEBOOK, feed).isShortVideo)
        // ...but its Reels tab gets covered.
        assertEquals(1, ScreenDetector.coverRects(DetectionRules.FACEBOOK, feed).size)
    }

    @Test
    fun everyRuleHasPackages_andXmlListIsComplete() {
        DetectionRules.appRules.forEach { assertTrue(it.packages.isNotEmpty()) }
        assertTrue(DetectionRules.allWatchedPackages.contains("com.google.android.youtube"))
        assertTrue(DetectionRules.allWatchedPackages.contains("com.android.chrome"))
    }
}
