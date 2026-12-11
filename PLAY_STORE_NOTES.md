# ScrollStop: Google Play submission notes

## 1. Accessibility API declaration (Play Console → App content → Sensitive permissions)

**Is the AccessibilityService API used?** Yes. `isAccessibilityTool` is **not** set: ScrollStop
is not an accessibility tool, so the app shows a prominent disclosure and asks for consent first.

**Suggested declaration text:**

> ScrollStop is a digital-wellbeing app that helps users (and parents, on their child's phone)
> stop endless scrolling of short-video feeds. It uses the AccessibilityService API only to
> recognise when a short-video screen (YouTube Shorts, Instagram Reels, Facebook Reels, TikTok,
> Snapchat Spotlight, or Shorts/Reels websites in a browser) is on screen, and then performs the
> global Back or Home action to leave that screen. The service is limited to these apps' package
> names. Screen content is checked in memory on the device at that moment and is never stored,
> logged, or transmitted. The app has no INTERNET permission. Before the user is sent to the
> system Accessibility settings, a prominent in-app disclosure explains this use, and the user
> must tap "Agree & continue". The user can switch the service off at any time.

**Core functionality that needs it:** detecting short-video screens inside other apps and
leaving them. There is no other Android API that can do this (UsageStats only gives the app,
not the screen inside the app).

**Prominent disclosure location:** shown right after onboarding (`PermissionScreen.kt →
Disclosure`), before any system settings page is opened. Buttons: "Agree & continue" / "Not now".

**Device admin:** optional, off by default. Only used so the app cannot be uninstalled without
the PIN. No device-admin policies are requested (`res/xml/device_admin.xml` has an empty
`<uses-policies/>`).

---

## 2. Data safety form

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | **No** |
| Is all of the user data collected by your app encrypted in transit? | Not applicable: no data is transmitted |
| Do you provide a way for users to request that their data is deleted? | Uninstalling deletes all data; nothing exists off-device |
| Ads | **No ads** |
| In-app purchases | **None** |
| Target audience | 13+ (the app can be installed by a parent on a child's phone; the app itself does not target children) |

---

## 3. Privacy policy (host this text at a public URL for the store listing)

> **ScrollStop privacy policy**
>
> Last updated: 2026-12-11
>
> ScrollStop does not collect, store on a server, share, or sell any personal data.
>
> * **No internet.** ScrollStop has no internet permission. It cannot send anything anywhere.
> * **Accessibility permission.** Used only to recognise short-video screens in YouTube,
>   Instagram, Facebook, TikTok, Snapchat and web browsers, and to press Back or Home. The
>   screen is checked on your phone at that moment and is never saved or logged.
> * **What is stored, only on your phone:** your settings, a salted SHA-256 hash of your PIN
>   and security answer (if you set them), and a daily count of blocked short videos.
> * **No ads, analytics, tracking, or accounts.**
> * **Device admin (optional).** Only used to stop the app being uninstalled without the PIN.
> * **Deleting data:** uninstall ScrollStop. All of its data is removed.
>
> Contact: *(add your support email here)*

The same text is inside the app (Settings → Privacy policy).

---

## 4. Store listing

### English

**App name:** ScrollStop: Shorts & Reels Blocker

**Short description (≤ 80 chars):**
Block YouTube Shorts, Reels & TikTok. Keep the rest. Free, no ads, offline.

**Full description:**

> Short videos eat hours every day. ScrollStop blocks the endless feeds and keeps the
> useful parts of your apps.
>
> ✅ Blocks YouTube Shorts: normal YouTube videos still play
> ✅ Blocks Instagram Reels: chats, stories and feed still work
> ✅ Blocks Facebook Reels: posts and Messenger links still work
> ✅ Closes TikTok
> ✅ Optional: Snapchat Spotlight and Shorts/Reels websites in Chrome, Samsung Internet, Firefox, Edge, Opera, Brave
>
> Choose per app: Always block, Daily limit (5, 15, 30 or 60 minutes), or Off.
> Add a night or study-time schedule.
>
> For parents: install it on your child's phone and lock the settings with a 6-digit PIN.
> Deleting the app also needs the PIN. Optional: hide the app icon and block silently.
> For yourself: Self-control mode makes turning it off take 10 minutes, so you don't give in
> on impulse.
>
> See your progress: blocks per day, time saved and your Shorts-free streak 🔥
>
> 100% free. No ads. No purchases. No account. **No internet permission**: nothing ever leaves
> your phone.
>
> Urdu and English.
>
> ScrollStop uses the Accessibility permission only to recognise short-video screens and press
> Back for you. It is not used to read, store or send anything else.

### اردو

**نام:** ScrollStop: شارٹس اور ریلز بلاکر

**مختصر تفصیل:**
یوٹیوب شارٹس، ریلز اور ٹک ٹاک بلاک کریں، باقی ایپ چلتی رہے۔ مفت، بغیر اشتہار۔

**مکمل تفصیل:**

> چھوٹی ویڈیوز روز گھنٹوں کا وقت کھا جاتی ہیں۔ ScrollStop نہ ختم ہونے والی فیڈ بلاک کرتی ہے
> اور ایپ کے کام کے حصے چلنے دیتی ہے۔
>
> ✅ یوٹیوب شارٹس بلاک: عام ویڈیوز چلتی رہیں گی
> ✅ انسٹاگرام ریلز بلاک: چیٹ، اسٹوریز اور فیڈ چلتی رہیں گی
> ✅ فیس بک ریلز بلاک: پوسٹس چلتی رہیں گی
> ✅ ٹک ٹاک بند
> ✅ اختیاری: اسنیپ چیٹ اسپاٹ لائٹ اور براؤزر میں شارٹس/ریلز کی ویب سائٹس
>
> ہر ایپ کے لیے چنیں: ہمیشہ بلاک، روزانہ حد (5، 15، 30 یا 60 منٹ)، یا بند۔
> رات یا پڑھائی کے وقت کا شیڈول بھی لگائیں۔
>
> والدین کے لیے: بچے کے فون پر انسٹال کریں اور 4 ہندسوں کے PIN سے سیٹنگز لاک کریں۔
> اختیاری اَن انسٹال تحفظ۔
> اپنے لیے: سیلف کنٹرول موڈ میں بند کرنے کے لیے 10 منٹ انتظار کرنا پڑتا ہے۔
>
> اپنی پیش رفت دیکھیں: روزانہ بلاک، بچایا گیا وقت اور شارٹس سے پاک دنوں کا سلسلہ 🔥
>
> بالکل مفت۔ نہ اشتہار، نہ خریداری، نہ اکاؤنٹ۔ **انٹرنیٹ کی اجازت ہی نہیں**: کچھ بھی آپ کے
> فون سے باہر نہیں جاتا۔
>
> ScrollStop Accessibility اجازت صرف شارٹ ویڈیو کی اسکرین پہچاننے اور آپ کی جگہ "واپس" دبانے
> کے لیے استعمال کرتی ہے۔

**Category:** Productivity (or Tools). **Tags:** digital wellbeing, focus, parental control.

---

## 5. Demo video shot list (required for the Accessibility declaration)

Record the screen of a real phone (≤ 2 min, upload to YouTube as *unlisted*, paste the link in
the declaration form). Show it in English so reviewers can follow.

1. **Fresh install** → open ScrollStop → swipe the 3 onboarding pages → pick English → *Get started*.
2. **Prominent disclosure** screen: pause 3 seconds so the full text is readable → tap *Agree & continue*.
3. Guide screen → *Open Settings* → system Accessibility page → ScrollStop → switch ON →
   Android's own confirmation dialog → *Allow*. The app comes back and shows "Protection is ON ✅".
4. **Home** screen: main switch ON, four app cards.
5. Open **YouTube** → play a normal video for 3 s (keeps playing) → tap the **Shorts** tab →
   the app leaves Shorts and the "Shorts blocked" message appears.
6. Open **Instagram** → send a DM (works) → tap **Reels** → blocked.
7. Open **TikTok** → goes to the home screen.
8. Back in ScrollStop → **Stats** screen showing the new blocks.
9. Settings → *Privacy policy* (scroll slowly).
10. Turn protection OFF with the main switch → open YouTube Shorts → plays (shows user control).

---

## 6. Pre-launch checklist

- [ ] Replace support email in the privacy policy and host it at a public URL.
- [ ] Verify all detection rules on current app versions (README section 3).
- [ ] `./gradlew bundleRelease` with a real keystore; enroll in Play App Signing.
- [ ] Screenshots: Home (Urdu + English), App detail, Stats, Disclosure screen.
- [ ] Feature graphic 1024×500 (teal + coral, phone with pause badge).
- [ ] Fill in the Data safety form as in section 2.
