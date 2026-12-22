package cz.euroklicmapa.ui.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import cz.euroklicmapa.odjezdy.Journey
import cz.euroklicmapa.odjezdy.JourneyLeg
import cz.euroklicmapa.odjezdy.JourneyPoint
import cz.euroklicmapa.ui.theme.EuroklicTheme
import org.osmdroid.config.Configuration
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/** Colour of a ride line by vehicle (ARGB). */
fun rideLineColor(mode: String?, brand: Int): Int = when (mode) {
    "tram" -> 0xFFD32F2F.toInt()
    "metro" -> 0xFF2E7D32.toInt()
    "train" -> 0xFF7B1FA2.toInt()
    "trolleybus" -> 0xFF00838F.toInt()
    else -> brand
}

private fun dotIcon(context: Context, color: Int, sizeDp: Float): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (sizeDp * density).toInt().coerceAtLeast(8)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = Color.WHITE
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
    paint.color = color
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2.5f * density, paint)
    return BitmapDrawable(context.resources, bitmap)
}

private fun List<JourneyPoint>.geo(): List<GeoPoint> = map { GeoPoint(it.lat, it.lng) }

/**
 * Map of the connection in the guide: the ride along the road or rail (as the server computed it), walks as
 * dashed lines, stops of the current ride, the destination and the phone's position. Without internet the line
 * and stops stay visible, only the tiles are missing.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun RideRouteMap(
    journey: Journey,
    rideIndex: Int,
    destination: JourneyPoint?,
    phonePosition: JourneyPoint?,
    follow: Boolean,
    modifier: Modifier = Modifier,
    /** false = only a preview in the page: it takes no gestures, so the page scrolls over it. */
    interactive: Boolean = true,
) {
    val context = LocalContext.current
    val extended = EuroklicTheme.extended
    val brand = extended.brandButton.toArgb()
    val dotColor = extended.userDot.toArgb()
    val haloColor = extended.userHalo.toArgb()
    val ringColor = extended.userRing.toArgb()
    val mapView = remember {
        Configuration.getInstance().load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        MapView(context).apply {
            setTileSource(MapyCzTileSource())
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isHorizontalMapRepetitionEnabled = false
            isVerticalMapRepetitionEnabled = false
            controller.setZoom(15.0)
        }
    }
    mapView.setMultiTouchControls(interactive)
    // A preview inside the scrolling page eats the gestures (like MiniMap) so the page scrolls; the full-screen map gets them.
    mapView.setOnTouchListener(
        if (interactive) {
            View.OnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> v.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        } else {
            View.OnTouchListener { _, _ -> true }
        },
    )

    Box(modifier) {
    AndroidView(
        factory = { mapView },
        modifier = Modifier.fillMaxSize(),
        update = { mv ->
            val key = "${journey.departure}|${journey.arrival}|$rideIndex|${destination?.lat}|${destination?.lng}|$follow"
            if (mv.tag != key) {
                mv.tag = key
                mv.overlays.clear()
                val density = mv.context.resources.displayMetrics.density
                val rides = journey.legs.filterIsInstance<JourneyLeg.Ride>()
                var rideNumber = -1
                var lastEnd: JourneyPoint? = null
                val walks = mutableListOf<Pair<JourneyPoint, JourneyPoint>>()
                var fitPoints: List<JourneyPoint> = emptyList()
                journey.legs.forEach { leg ->
                    when (leg) {
                        is JourneyLeg.Ride -> {
                            rideNumber++
                            val points = leg.routePoints
                            if (points.size >= 2) {
                                val current = rideNumber == rideIndex
                                mv.overlays.add(
                                    Polyline(mv).apply {
                                        setPoints(points.geo())
                                        outlinePaint.color = rideLineColor(leg.mode, brand)
                                        outlinePaint.alpha = if (current) 255 else if (rideNumber < rideIndex) 90 else 150
                                        outlinePaint.strokeWidth = (if (current) 6f else 3.5f) * density
                                        outlinePaint.strokeCap = Paint.Cap.ROUND
                                    },
                                )
                                if (current) fitPoints = points
                                lastEnd = points.last()
                            }
                        }
                        is JourneyLeg.Walk -> {
                            val a = leg.from
                            val b = leg.to
                            if (a.lat != null && a.lng != null && b.lat != null && b.lng != null &&
                                !(a.name == b.name && leg.seconds <= 90)
                            ) {
                                walks += JourneyPoint(a.lat, a.lng) to JourneyPoint(b.lat, b.lng)
                            }
                        }
                    }
                }
                val end = lastEnd
                if (end != null && destination != null && rides.isNotEmpty()) {
                    walks += end to destination
                    if (rideIndex >= rides.size) fitPoints = listOf(end, destination)
                }
                // Walks: dashed straight lines (the real footpath is in the "Trasa pěšky" link).
                walks.forEach { (a, b) ->
                    mv.overlays.add(
                        Polyline(mv).apply {
                            setPoints(listOf(GeoPoint(a.lat, a.lng), GeoPoint(b.lat, b.lng)))
                            outlinePaint.color = 0xFF757575.toInt()
                            outlinePaint.strokeWidth = 3.5f * density
                            outlinePaint.pathEffect = DashPathEffect(floatArrayOf(6f * density, 8f * density), 0f)
                        },
                    )
                }
                // Stops of the current ride; boarding green, exit red.
                val ride = rides.getOrNull(rideIndex)
                if (ride != null) {
                    val stops = ride.stops.filter { it.lat != null && it.lng != null }
                        .ifEmpty { listOf(ride.from, ride.to).filter { it.lat != null && it.lng != null } }
                    stops.forEachIndexed { i, s ->
                        val color = when (i) {
                            0 -> 0xFF2E7D32.toInt()
                            stops.lastIndex -> 0xFFD32F2F.toInt()
                            else -> 0xFF616161.toInt()
                        }
                        val big = i == 0 || i == stops.lastIndex
                        mv.overlays.add(
                            Marker(mv).apply {
                                position = GeoPoint(s.lat!!, s.lng!!)
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                icon = dotIcon(mv.context, color, if (big) 18f else 11f)
                                title = s.name
                            },
                        )
                    }
                }
                if (destination != null) {
                    mv.overlays.add(
                        Marker(mv).apply {
                            position = GeoPoint(destination.lat, destination.lng)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = dotIcon(mv.context, brand, 20f)
                        },
                    )
                }
                if (fitPoints.size >= 2) {
                    val box = BoundingBox.fromGeoPoints(fitPoints.geo())
                    if (mv.isLaidOut && mv.width > 0) {
                        mv.zoomToBoundingBox(box, false, (32 * density).toInt())
                    } else {
                        mv.addOnFirstLayoutListener { _, _, _, _, _ -> mv.zoomToBoundingBox(box, false, (32 * density).toInt()) }
                    }
                }
            }
            // The phone's own dot is replaced on every update.
            mv.overlays.removeAll { it is Marker && it.id == POSITION_ID }
            if (phonePosition != null) {
                val p = GeoPoint(phonePosition.lat, phonePosition.lng)
                mv.overlays.add(
                    Marker(mv).apply {
                        id = POSITION_ID
                        this.position = p
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = UserLocationIcon.build(mv.context, dotColor, haloColor, ringColor)
                        setInfoWindow(null)
                    },
                )
                if (follow) {
                    if (mv.zoomLevelDouble < 15.5) mv.controller.setZoom(16.0)
                    mv.controller.animateTo(p)
                }
            }
            mv.invalidate()
        },
    )
    MapyAttribution(Modifier.align(Alignment.BottomStart))
    }

    DisposableEffect(Unit) {
        onDispose { mapView.onDetach() }
    }
}

private const val POSITION_ID = "ride-position"
