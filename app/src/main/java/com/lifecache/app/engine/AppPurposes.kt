package com.lifecache.app.engine

import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.AppCategory.ALARM
import com.lifecache.app.data.db.AppCategory.BROWSER
import com.lifecache.app.data.db.AppCategory.CALLS
import com.lifecache.app.data.db.AppCategory.CAMERA
import com.lifecache.app.data.db.AppCategory.DOCS
import com.lifecache.app.data.db.AppCategory.FITNESS
import com.lifecache.app.data.db.AppCategory.FOOD
import com.lifecache.app.data.db.AppCategory.MAIL
import com.lifecache.app.data.db.AppCategory.MEETING
import com.lifecache.app.data.db.AppCategory.MESSAGING
import com.lifecache.app.data.db.AppCategory.MUSIC
import com.lifecache.app.data.db.AppCategory.NAVIGATION
import com.lifecache.app.data.db.AppCategory.OTHER
import com.lifecache.app.data.db.AppCategory.PAYMENT
import com.lifecache.app.data.db.AppCategory.RIDE
import com.lifecache.app.data.db.AppCategory.SERVICE
import com.lifecache.app.data.db.AppCategory.SHOPPING
import com.lifecache.app.data.db.AppCategory.SLIDES
import com.lifecache.app.data.db.AppCategory.SOCIAL
import com.lifecache.app.data.db.AppCategory.SYSTEM
import com.lifecache.app.data.db.AppCategory.TICKET
import com.lifecache.app.data.db.AppCategory.VIDEO
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source

/**
 * D6.A (GUIDE §22.3): what each app is for. One resolver used at ingest, on every rebuild and
 * when old rows are re-categorised, so a row saved before this map existed still gets its purpose.
 *
 * Order: exact package → the stored value if it isn't OTHER (the old map, or Android's own app
 * category saved at ingest) → keywords in the package/title → OTHER.
 */
object AppPurposes {
    fun packageOf(sourceUri: String): String? =
        if (sourceUri.startsWith(PREFIX)) sourceUri.removePrefix(PREFIX) else null

    fun categoryOf(sourceUri: String, title: String, stored: AppCategory?): AppCategory {
        val pkg = packageOf(sourceUri)
        pkg?.let(PACKAGES::get)?.let { return it }
        if (stored != null && stored != OTHER) return stored
        return keywords(pkg.orEmpty(), title) ?: OTHER
    }

    /** The same observation with its resolved category (only app usage has one). */
    fun resolve(o: ObservationEntity): ObservationEntity {
        if (o.source != Source.APP_USAGE) return o
        val c = categoryOf(o.sourceUri, o.title, o.appCategory)
        return if (c == o.appCategory) o else o.copy(appCategory = c)
    }

    /** Apps you open to get something done (and maybe pay for): they make errand events. */
    val ERRANDS = setOf(SERVICE, FOOD, SHOPPING, RIDE, TICKET)

    /** Apps that only say the phone was in use: folded into "Phone use", never events of their own. */
    val BACKGROUND = setOf(MESSAGING, MAIL, SOCIAL, VIDEO, BROWSER, MUSIC, CAMERA, OTHER)

    private const val PREFIX = "package:"

    private fun keywords(pkg: String, title: String): AppCategory? {
        val parts = pkg.lowercase().split('.', '_') + title.lowercase().split(' ', '-', '_')
        fun any(vararg words: String) = parts.any { p -> words.any { w -> p == w || (w.length >= 5 && p.contains(w)) } }
        return when {
            any("laundry", "washer", "vend", "justvend") -> SERVICE
            any("redbus", "irctc", "ixigo", "makemytrip", "goibibo", "bookmyshow", "confirmtkt", "cleartrip", "abhibus", "district", "ticket", "tickets") -> TICKET
            any("upi", "wallet", "pay", "paisa", "bhim") -> PAYMENT
            any("deskclock", "alarmclock", "alarm", "clock") -> ALARM
            any("dialer", "incallui", "truecaller") -> CALLS
            any("metro", "navigator", "navigation", "maps") -> NAVIGATION
            any("cab", "cabs", "taxi", "rider", "passenger") -> RIDE
            any("swiggy", "zomato", "pizza", "burger", "eats", "food") -> FOOD
            any("music", "radio", "podcast") -> MUSIC
            any("fitness", "workout", "health", "fit") -> FITNESS
            any("meet", "zoom", "webex") -> MEETING
            else -> null
        }
    }

    private val PACKAGES: Map<String, AppCategory> = buildMap {
        fun all(cat: AppCategory, vararg pkgs: String) = pkgs.forEach { put(it, cat) }
        all(
            SLIDES, "com.microsoft.office.powerpoint", "com.google.android.apps.docs.editors.slides",
            "com.keynote.android", "com.zoho.show", "com.canva.editor",
        )
        all(
            DOCS, "com.microsoft.office.word", "com.microsoft.office.excel", "com.microsoft.office.officehubrow",
            "com.google.android.apps.docs.editors.docs", "com.google.android.apps.docs.editors.sheets",
            "com.google.android.apps.docs", "cn.wps.moffice_eng", "com.adobe.reader",
            "com.google.android.keep", "com.microsoft.office.onenote", "notion.id",
        )
        all(
            MESSAGING, "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger", "com.google.android.apps.messaging",
            "com.discord", "com.Slack", "com.microsoft.teams", "com.facebook.orca", "org.thoughtcrime.securesms",
            "com.samsung.android.messaging", "com.android.mms",
        )
        all(MAIL, "com.google.android.gm", "com.microsoft.office.outlook")
        all(
            VIDEO, "com.google.android.youtube", "com.netflix.mediaclient", "in.startv.hotstar",
            "com.amazon.avod.thirdpartyclient", "com.jio.media.ondemand",
        )
        all(
            SOCIAL, "com.instagram.android", "com.facebook.katana", "com.twitter.android", "com.snapchat.android",
            "com.linkedin.android", "com.reddit.frontpage", "com.instagram.barcelona", "com.pinterest",
        )
        all(CAMERA, "com.oplus.camera", "com.oppo.camera", "com.android.camera", "com.google.android.GoogleCamera")
        all(
            BROWSER, "com.android.chrome", "org.mozilla.firefox", "com.heytap.browser", "com.microsoft.emmx",
            "com.brave.browser", "com.opera.browser", "com.google.android.googlequicksearchbox",
        )
        // UPI and payments
        all(
            PAYMENT, "indwin.c3.shareapp", "com.phonepe.app", "net.one97.paytm", "com.google.android.apps.nbu.paisa.user",
            "com.mobikwik_new", "com.google.android.apps.walletnfcrel", "in.org.npci.upiapp", "com.dreamplug.androidapp",
            "com.freecharge.android", "com.fampay.in", "com.sbi.upi", "com.csam.icici.bank.imobile", "com.snapwork.hdfc",
            "com.axis.mobile", "com.sbi.lotusintouch", "com.kotak.mobile", "money.jupiter", "com.naviapp",
        )
        all(
            RIDE, "com.rapido.passenger", "com.ubercab", "com.olacabs.customer", "in.juspay.nammayatri",
            "com.blusmart.rider", "com.bounceshare",
        )
        all(
            NAVIGATION, "com.google.android.apps.maps", "com.tilzmatictech.mobile.navigation.delhimetronavigator",
            "com.mmi.maps", "com.waze", "in.gov.dmrc", "com.whereismytrain.android",
        )
        all(
            FOOD, "in.swiggy.android", "com.application.zomato", "com.grofers.customerapp", "com.zeptoconsumerapp",
            "com.bigbasket.mobileapp", "in.burgerking.android", "com.Dominos", "com.done.faasos", "com.mcdonalds.mobileapp",
            "com.eatsure", "com.magicpin.local",
        )
        all(
            SHOPPING, "in.amazon.mShop.android.shopping", "com.flipkart.android", "com.myntra.android", "com.ril.ajio",
            "com.thesouledstore", "com.tul.tatacliq", "com.lenskart.app", "com.meesho.supply", "com.fsn.nykaa",
            "com.snapdeal.main", "com.hyugalife", "com.jpl.jiomart", "com.decathlon.app", "club.cred.store",
        )
        // Bus, train, flight, movie and event tickets
        all(
            TICKET, "in.redbus.android", "cris.org.in.prs.ima", "com.cris.utsmobile", "com.ixigo", "com.ixigo.train.ixitrain",
            "com.confirmtkt.lite", "com.railyatri.in", "com.makemytrip", "com.goibibo", "com.cleartrip.android",
            "com.easemytrip.android", "com.yatra.base", "com.app.abhibus", "in.goindigo.android", "com.bt.bms",
            "com.application.zomato.district", "in.insider.consumer",
        )
        // Laundry, vending, utilities, home services
        all(
            SERVICE, "com.lge.laundrymanager", "com.justvend", "com.urbanclap.urbanclap", "com.tatapower.ddl",
            "com.bses.brpl", "com.bses.bypl", "com.washapp", "com.uclean",
        )
        all(
            ALARM, "com.google.android.deskclock", "com.coloros.alarmclock", "com.sec.android.app.clockpackage",
            "com.android.deskclock", "com.oneplus.deskclock", "com.oplus.alarmclock",
        )
        all(
            CALLS, "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer",
            "com.android.incallui", "com.oplus.dialer", "com.truecaller",
        )
        all(
            MEETING, "com.google.android.apps.tachyon", "us.zoom.videomeetings", "com.google.android.apps.meetings",
            "com.cisco.webex.meetings",
        )
        all(
            MUSIC, "com.apple.android.music", "com.spotify.music", "com.google.android.apps.youtube.music",
            "com.jio.media.jiobeats", "com.gaana", "com.bsbportal.music", "com.audible.application",
        )
        all(
            FITNESS, "com.fitbit.FitbitMobile", "com.sillens.shapeupclub", "com.brndme.myfitness", "com.healthifyme.basic",
            "com.google.android.apps.fitness", "com.strava", "fit.cure.android", "com.samsung.android.app.health",
        )
        // Noise: system screens and helpers, not something the user was doing.
        all(
            SYSTEM, "com.google.android.captiveportallogin", "com.android.intentresolver", "com.google.android.gms",
            "com.oplus.stdsp", "com.android.settings", "com.oplus.wirelesssettings", "com.oplus.wallpapers",
            "com.oplus.uxdesign", "com.oplus.notificationmanager", "com.oplus.battery", "com.coloros.phonemanager",
            "com.google.android.permissioncontroller", "com.android.permissioncontroller", "com.android.packageinstaller",
            "com.google.android.packageinstaller", "com.oplus.screenshot", "com.google.android.photopicker",
            "com.oplus.games", "com.android.vending", "com.google.android.apps.wellbeing", "com.coloros.safecenter",
            "com.oplus.securitypermission", "com.android.systemui", "com.oplus.appdetail", "com.google.android.setupwizard",
        )
    }
}
