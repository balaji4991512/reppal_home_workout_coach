package com.homeworkoutcoach.engine

/**
 * Which apps Wick leaves open by default. Everything else on the home screen starts blocked, and the user unblocks
 * what they want. Essentials are the phone's own roles (dialer, messages, launcher, camera, settings: the app layer
 * passes those in), apps the developer filed as productivity, maps or accessibility, and a list of known calling,
 * messaging, mail, work, money and getting-around apps. Feeds and browsers are never essential.
 */
object EssentialApps {
    /** The app categories Android lets a developer declare that count as essential. */
    enum class Category { PRODUCTIVITY, MAPS, ACCESSIBILITY, OTHER }

    /** Known essentials, by package name. */
    val KNOWN: Set<String> = setOf(
        // Calls and messages.
        "com.whatsapp", "com.whatsapp.w4b", "com.truecaller", "org.telegram.messenger", "org.thoughtcrime.securesms",
        "com.google.android.dialer", "com.google.android.apps.messaging", "com.google.android.contacts",
        "com.samsung.android.dialer", "com.samsung.android.messaging", "com.samsung.android.app.contacts",
        "com.android.dialer", "com.android.mms", "com.android.contacts",
        // Mail and calendar.
        "com.google.android.gm", "com.microsoft.office.outlook", "com.samsung.android.email.provider",
        "com.google.android.calendar", "com.samsung.android.calendar",
        // Work.
        "com.microsoft.teams", "com.Slack", "us.zoom.videomeetings", "com.google.android.apps.meetings",
        "com.google.android.apps.tachyon", "com.google.android.apps.docs", "com.google.android.apps.docs.editors.docs",
        "com.google.android.apps.docs.editors.sheets", "com.google.android.apps.docs.editors.slides",
        "com.google.android.keep", "com.microsoft.office.officehubrow", "com.microsoft.skydrive", "com.notion.id",
        "com.google.android.apps.authenticator2", "com.azure.authenticator", "com.okta.android.auth",
        // The phone's own tools.
        "com.android.settings", "com.google.android.deskclock", "com.sec.android.app.clockpackage",
        "com.google.android.calculator", "com.sec.android.app.popupcalculator", "com.google.android.GoogleCamera",
        "com.sec.android.app.camera", "com.google.android.apps.photos", "com.sec.android.gallery3d",
        "com.google.android.apps.maps", "com.google.android.apps.nbu.files", "com.sec.android.app.myfiles", "com.google.android.documentsui",
        // Money.
        "com.google.android.apps.nbu.paisa.user", "com.phonepe.app", "net.one97.paytm", "in.org.npci.upiapp",
        "com.sbi.lotusintouch", "com.snapwork.hdfc", "com.csam.icici.bank.imobile", "com.axis.mobile",
        "com.msf.kbank.mobile",
        // Getting around, and getting apps.
        "com.ubercab", "com.olacabs.customer", "com.android.vending",
    )

    /**
     * Never essential, whatever category they declare: feeds and browsers (Google files Chrome and its own app, with
     * the Discover feed, as productivity).
     */
    val FEEDS: Set<String> = setOf(
        "com.instagram.android", "com.google.android.youtube", "com.facebook.katana", "com.zhiliaoapp.musically",
        "com.twitter.android", "com.snapchat.android", "com.reddit.frontpage", "com.instagram.barcelona",
        "com.pinterest", "in.mohalla.sharechat", "in.mohalla.video", "com.linkedin.android",
        "com.google.android.googlequicksearchbox", "com.android.chrome", "org.mozilla.firefox", "com.sec.android.app.sbrowser",
        "com.brave.browser", "com.opera.browser", "com.microsoft.emmx", "com.duckduckgo.mobile.android",
    )

    /** Whether [pkg] stays open by default; [roles] are the packages holding the phone's own roles. */
    fun isEssential(pkg: String, category: Category = Category.OTHER, roles: Set<String> = emptySet()): Boolean =
        pkg !in FEEDS && (pkg in KNOWN || pkg in roles || category != Category.OTHER)

    /** The apps to block when nothing has been chosen yet: every app given except the essentials. */
    fun defaultBlocked(apps: Map<String, Category>, roles: Set<String>): List<String> =
        apps.filter { (pkg, category) -> !isEssential(pkg, category, roles) }.keys.sorted()
}
