package com.regain.clone.data.engine

import com.regain.clone.data.model.WebsiteCategory

object ContentFilterLists {
    val browserPackages = setOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.sec.android.app.sbrowser",
        "com.opera.browser",
        "com.duckduckgo.mobile.android",
        "com.vivaldi.browser",
    )

    val browserUrlViewIds = listOf(
        "com.android.chrome:id/url_bar",
        "com.brave.browser:id/url_bar",
        "com.microsoft.emmx:id/url_bar",
        "com.sec.android.app.sbrowser:id/location_bar_edit_text",
        "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
        "com.duckduckgo.mobile.android:id/omnibarTextInput",
        "com.opera.browser:id/url_field",
        "com.vivaldi.browser:id/url_bar",
    )

    val settingsPackages = setOf(
        "com.android.settings",
        "com.miui.securitycenter",
        "com.samsung.android.lool",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
    )

    val launcherPackages = setOf(
        "com.google.android.apps.nexuslauncher",
        "com.android.launcher3",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.oneplus.launcher",
        "com.oppo.launcher",
        "com.nothing.launcher",
        "com.teslacoilsw.launcher",
    )

    val neverBlockPackages = setOf(
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.incallui",
        "com.android.server.telecom",
        "com.android.emergency",
        "com.android.deskclock",
        "com.google.android.deskclock",
        "com.android.systemui",
        "com.google.android.inputmethod.latin",
    )

    // Never capture or cancel notifications from authenticators, banking, or UPI payment apps
    val sensitiveNeverMutePackages = setOf(
        "com.google.android.apps.authenticator2",
        "com.authy.authy",
        "com.azure.authenticator",
        "net.one97.paytm",
        "com.phonepe.app",
        "com.google.android.apps.nbu.paisa.user",
        "in.org.npci.upiapp",
    )

    val sensitiveOtpPatterns = listOf(
        "otp", "one-time password", "one time password", "verification code",
        "security code", "passcode", "cvv", "transaction pin", "2fa", "auth code",
    )

    val adultDomainPatterns = listOf(
        "pornhub", "xvideos", "xnxx", "xhamster", "redtube", "youporn",
        "onlyfans", "chaturbate", "stripchat", "cam4", "bongacams", "spankbang",
        "eporner", "hqporner", "rule34", "nhentai", "hentaihaven", "brazzers",
        "adultfriendfinder", "fapello", "fansly", "porntrex",
        ".xxx", ".adult", ".porn", ".sex",
    )

    val adultExactHosts = setOf("sex.com", "porn.com", "xxx.com")

    val categoryDomains: Map<WebsiteCategory, List<String>> = mapOf(
        WebsiteCategory.ADULT to adultDomainPatterns,
        WebsiteCategory.SOCIAL to listOf(
            "instagram.com", "facebook.com", "tiktok.com", "snapchat.com",
            "x.com", "twitter.com", "reddit.com", "threads.net", "pinterest.com",
        ),
        WebsiteCategory.NEWS to listOf(
            "news.ycombinator.com", "cnn.com", "bbc.com", "nytimes.com",
            "buzzfeed.com", "ndtv.com", "timesofindia.indiatimes.com",
        ),
        WebsiteCategory.GAMING to listOf(
            "twitch.tv", "store.steampowered.com", "poki.com", "crazygames.com",
            "miniclip.com", "ign.com", "roblox.com", "lichess.org",
        ),
        WebsiteCategory.STREAMING to listOf(
            "netflix.com", "primevideo.com", "hotstar.com", "jiocinema.com",
            "disneyplus.com", "hulu.com", "max.com", "crunchyroll.com",
        ),
        WebsiteCategory.SHOPPING to listOf(
            "amazon.in", "amazon.com", "flipkart.com", "myntra.com",
            "ajio.com", "ebay.com", "temu.com", "shein.com",
        ),
    )

    val defaultEducationalChannels = listOf(
        "Khan Academy",
        "3Blue1Brown",
        "MIT OpenCourseWare",
        "Physics Wallah",
        "Unacademy",
        "CrashCourse",
        "freeCodeCamp",
        "Gate Smashers",
        "Veritasium",
        "Numberphile",
    )

    val defaultBlockedYoutubeKeywords = listOf(
        "shorts",
        "vlog",
        "prank",
        "reaction",
        "roast",
        "meme",
        "funny compilation",
        "gaming",
        "trailer",
        "highlights",
        "standup comedy",
        "drama",
    )

    // Active player / viewer view IDs only (avoids persistent bottom-nav tab IDs that false-positive outside Shorts/Reels)
    val reelsViewIdHints: Map<String, List<String>> = mapOf(
        "com.instagram.android" to listOf(
            "clips_viewer_view_pager", "clips_viewer", "reel_viewer_root", "reel_viewer",
        ),
        "com.google.android.youtube" to listOf(
            "reel_player_page_container", "reel_watch_fragment_root", "shorts_player_container",
        ),
        "com.facebook.katana" to listOf(
            "reels_viewer", "fb_shorts_viewer",
        ),
        "com.snapchat.android" to listOf(
            "spotlight_viewer", "spotlight_fragment",
        ),
        "com.zhiliaoapp.musically" to listOf(
            "vertical_view_pager", "tiktok_feed",
        ),
        "com.reddit.frontpage" to listOf(
            "video_player_feed", "reddit_video_pager",
        ),
        "com.twitter.android" to listOf(
            "media_viewer_pager", "immersive_video",
        ),
    )

    val motivationalQuotes = listOf(
        "Your future self is watching right now. Choose focus.",
        "One swipe turns into forty minutes. Break the loop.",
        "Discipline is choosing what you want most over what you want now.",
        "Small daily wins build unbreakable streaks.",
        "You opened this on autopilot — take one breath and decide.",
        "Deep work is a superpower in a distracted world.",
        "Guard your attention like it is your most valuable asset.",
    )
}
