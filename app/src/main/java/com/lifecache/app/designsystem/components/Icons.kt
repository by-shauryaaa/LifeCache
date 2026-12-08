package com.lifecache.app.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lifecache.app.data.db.AppCategory
import com.lifecache.app.data.db.ObservationEntity
import com.lifecache.app.data.db.Source
import com.lifecache.app.engine.AppPurposes
import com.lifecache.app.engine.InferenceRules

/** The icon for an event, from its title (the engine names events by purpose: "Laundry · …"). */
fun eventIcon(title: String, conflict: Boolean = false): ImageVector {
    val t = title.lowercase()
    return when {
        t.startsWith("class") -> if (conflict) LcIcons.EventBusy else LcIcons.School
        "presentation" in t || "review" in t || "seminar" in t -> LcIcons.CoPresent
        t.startsWith("laundry") || "vending" in t -> LcIcons.LocalLaundryService
        "alarm" in t -> LcIcons.Alarm
        t.startsWith("phone call") -> LcIcons.Call
        t.startsWith("video call") -> LcIcons.VideoCall
        t.startsWith("ride") -> LcIcons.DirectionsCar
        t.startsWith("food") -> LcIcons.Restaurant
        t.startsWith("shopping") -> LcIcons.ShoppingBag
        t.startsWith("ticket") -> LcIcons.Ticket
        t.startsWith("payment") -> LcIcons.Payments
        t.startsWith("directions") -> LcIcons.Directions
        t.startsWith("fitness") -> LcIcons.FitnessCenter
        "document" in t -> LcIcons.Description
        t.startsWith("photos") -> LcIcons.PhotoCamera
        t.startsWith("screenshots") -> LcIcons.Screenshot
        t.startsWith("phone use") -> LcIcons.Smartphone
        t.startsWith("at ") || "stay" in t -> LcIcons.Place
        conflict -> LcIcons.EventBusy
        else -> LcIcons.Event
    }
}

fun sourceIcon(source: Source): ImageVector = when (source) {
    Source.PHOTO -> LcIcons.PhotoCamera
    Source.SCREENSHOT -> LcIcons.ScreenshotMonitor
    Source.AUDIO -> LcIcons.Mic
    Source.CALENDAR -> LcIcons.CalendarMonth
    Source.APP_USAGE -> LcIcons.Apps
    Source.LOCATION -> LcIcons.LocationOn
    Source.MESSAGE -> LcIcons.Chat
}

fun appIcon(o: ObservationEntity): ImageVector {
    val resolved = AppPurposes.resolve(o)
    val t = resolved.title.lowercase()
    return when (resolved.appCategory) {
        AppCategory.PAYMENT -> LcIcons.Payments
        AppCategory.SERVICE -> if ("laundry" in t || "wash" in t) LcIcons.LocalLaundryService else LcIcons.Apps
        AppCategory.ALARM -> LcIcons.Alarm
        AppCategory.RIDE -> LcIcons.DirectionsCar
        AppCategory.FOOD -> LcIcons.Restaurant
        AppCategory.SHOPPING -> LcIcons.ShoppingBag
        AppCategory.TICKET -> LcIcons.Ticket
        AppCategory.NAVIGATION -> LcIcons.Directions
        AppCategory.CALLS -> LcIcons.Call
        AppCategory.MEETING -> LcIcons.VideoCall
        AppCategory.FITNESS -> LcIcons.FitnessCenter
        AppCategory.SLIDES -> LcIcons.Slideshow
        AppCategory.DOCS -> LcIcons.Description
        AppCategory.MESSAGING, AppCategory.MAIL -> LcIcons.Chat
        AppCategory.VIDEO -> LcIcons.SmartDisplay
        AppCategory.CAMERA -> LcIcons.PhotoCamera
        else -> LcIcons.Apps
    }
}

fun observationIcon(o: ObservationEntity): ImageVector =
    if (o.source == Source.APP_USAGE) appIcon(o) else sourceIcon(o.source)

fun inferenceIcon(kind: String?): ImageVector = when (kind) {
    InferenceRules.TRAVEL -> LcIcons.DirectionsWalk
    InferenceRules.PRESENTING -> LcIcons.Slideshow
    InferenceRules.SHARED_DOCUMENT -> LcIcons.Share
    InferenceRules.PAID -> LcIcons.Payments
    InferenceRules.RIDE -> LcIcons.DirectionsCar
    InferenceRules.ALARMS -> LcIcons.Alarm
    InferenceRules.CALL -> LcIcons.Call
    InferenceRules.JOINED_ONLINE -> LcIcons.Videocam
    InferenceRules.UP_LATE -> LcIcons.Bedtime
    InferenceRules.ATTENDANCE, InferenceRules.PRESENCE -> LcIcons.HowToReg
    else -> LcIcons.Event
}

/** An icon on a soft tinted square, as on the design canvas's cards. */
@Composable
fun IconTile(icon: ImageVector, tint: Color, background: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
    Box(
        modifier.background(background, RoundedCornerShape(10.dp)).padding(7.dp),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size)) }
}

/** Builds one of [LcIcons] from its SVG path data (24×24 grid, filled). */
internal fun lcIcon(name: String, autoMirror: Boolean, vararg paths: Pair<String, Boolean>): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = autoMirror).apply {
        paths.forEach { (d, evenOdd) ->
            addPath(addPathNodes(d), fill = SolidColor(Color.Black), pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero)
        }
    }.build()
