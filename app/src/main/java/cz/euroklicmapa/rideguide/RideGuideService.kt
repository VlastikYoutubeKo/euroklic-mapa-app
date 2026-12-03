package cz.euroklicmapa.rideguide

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import cz.euroklicmapa.MainActivity
import cz.euroklicmapa.R
import cz.euroklicmapa.util.t

/**
 * Foreground service of the ride guide: follows the location only while the guide runs (with a visible
 * ongoing notification), so it works with the screen off without the "all the time" location permission.
 */
class RideGuideService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var following = false
    private var reminderIndex = -1
    private var reminder: Runnable? = null
    private val timeout = Runnable { finish() }
    private var voice: RideVoice? = null

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            if (!location.hasAccuracy()) return
            val alerts = RideGuide.onFix(Fix(location.latitude, location.longitude, location.accuracy.toDouble()))
            show(alerts)
            refresh()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish()
            return START_NOT_STICKY
        }
        createChannels()
        try {
            ServiceCompat.startForeground(
                this,
                ONGOING_ID,
                ongoing(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
            )
        } catch (e: SecurityException) {
            // The location permission was taken away: nothing to follow.
            stopSelf()
            return START_NOT_STICKY
        }
        if (RideGuide.state.value == null) {
            finish()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_BOARDED) show(RideGuide.confirmBoarded())
        if (intent?.action == ACTION_EXITED) RideGuide.confirmExited()
        if (!following) {
            startFollowing()
            handler.postDelayed(timeout, MAX_DURATION_MS)
        }
        refresh()
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission")
    private fun startFollowing() {
        if (!hasLocationPermission(this)) return
        // No minimum distance: also while standing at the stop we must see that the location is coming.
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 4_000L).build()
        fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
        following = true
    }

    private fun stopFollowing() {
        if (following) fused.removeLocationUpdates(callback)
        following = false
    }

    /** Updates the ongoing notification, the timetable reminder, and stops following after the last ride. */
    private fun refresh() {
        val state = RideGuide.state.value ?: return finish()
        if (state.currentRide == null) stopFollowing()
        if (state.rideIndex != reminderIndex) {
            reminderIndex = state.rideIndex
            cancelReminder()
            RideGuide.timetableReminder()?.let { (at, alert) ->
                val wait = at - System.currentTimeMillis()
                if (wait > 0) reminder = Runnable { show(listOf(alert)) }.also { handler.postDelayed(it, wait) }
            }
        }
        if (state.prepared) cancelReminder()
        notify(ONGOING_ID, ongoing())
    }

    private fun cancelReminder() {
        reminder?.let(handler::removeCallbacks)
        reminder = null
    }

    private fun finish() {
        stopFollowing()
        cancelReminder()
        handler.removeCallbacks(timeout)
        RideGuide.end()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        NotificationManagerCompat.from(this).cancel(ALERT_ID)
        stopSelf()
    }

    override fun onDestroy() {
        voice?.shutdown()
        voice = null
        stopFollowing()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun show(alerts: List<RideAlert>) {
        val alert = alerts.lastOrNull() ?: return
        if (RideVoicePrefs.enabled(this)) {
            (voice ?: RideVoice(this).also { voice = it }).speak("${alert.title}. ${alert.body}")
        }
        notify(
            ALERT_ID,
            NotificationCompat.Builder(this, CHANNEL_ALERT)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(alert.title)
                .setContentText(alert.body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.body))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
                .setVibrate(longArrayOf(0, 600, 300, 600))
                .setDefaults(NotificationCompat.DEFAULT_SOUND)
                .setContentIntent(openIntent())
                .setAutoCancel(true)
                .build(),
        )
    }

    @SuppressLint("MissingPermission")
    private fun notify(id: Int, notification: Notification) {
        val manager = NotificationManagerCompat.from(this)
        if (manager.areNotificationsEnabled()) manager.notify(id, notification)
    }

    private fun ongoing(): Notification {
        val state = RideGuide.state.value
        val ride = state?.currentRide
        val title = when {
            state == null -> t("Průvodce")
            ride == null -> t("Dojděte pěšky k cíli")
            state.phase == RidePhase.WAITING -> t("Nastupte na zastávce %s", ride.from.name)
            state.prepared -> t("Blíží se váš výstup: %s", ride.to.name)
            else -> t("Jedete linkou %s", ride.lineLabel)
        }
        val text = when {
            ride == null -> state?.placeName.orEmpty()
            state.phase == RidePhase.WAITING ->
                t("Linka %s směr %s, odjezd %s.", ride.lineLabel, ride.headsign, cz.euroklicmapa.odjezdy.JourneyClock.display(ride.departure))
            state.prepared -> exitAdvice(ride)
            state.canTrack && state.nextStopName != null -> buildList {
                add(t("Další zastávka: %s · zbývá %s", state.nextStopName, state.stopsLeft.toString()))
                state.distanceToExit?.let { add(t("do výstupu %s", cz.euroklicmapa.util.formatDistance(it))) }
                state.delayMs?.takeIf { it >= 60_000 }?.let { add(t("zpoždění +%s min", Math.round(it / 60_000.0).toString())) }
            }.joinToString(" · ")
            else -> t("Vystoupíte na zastávce %s.", ride.to.name)
        }
        return NotificationCompat.Builder(this, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openIntent())
            .addAction(0, t("Ukončit průvodce"), serviceIntent(ACTION_STOP))
            .build()
    }

    private fun openIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        1,
        Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("nav", NAV_RIDE_GUIDE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun serviceIntent(action: String): PendingIntent = PendingIntent.getService(
        this,
        action.hashCode(),
        Intent(this, RideGuideService::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ONGOING, t("Průvodce během jízdy"), NotificationManager.IMPORTANCE_LOW),
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ALERT, t("Upozornění na výstup"), NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 300, 600)
            },
        )
    }

    companion object {
        const val NAV_RIDE_GUIDE = "ride_guide"
        private const val ACTION_START = "cz.euroklicmapa.ride.START"
        private const val ACTION_STOP = "cz.euroklicmapa.ride.STOP"
        private const val ACTION_BOARDED = "cz.euroklicmapa.ride.BOARDED"
        private const val ACTION_EXITED = "cz.euroklicmapa.ride.EXITED"
        private const val CHANNEL_ONGOING = "ride_ongoing"
        private const val CHANNEL_ALERT = "ride_alert"
        private const val ONGOING_ID = 7001
        private const val ALERT_ID = 7002
        private const val MAX_DURATION_MS = 3 * 60 * 60 * 1000L

        fun hasLocationPermission(context: Context): Boolean =
            listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }

        private fun send(context: Context, action: String) {
            ContextCompat.startForegroundService(context, Intent(context, RideGuideService::class.java).setAction(action))
        }

        fun start(context: Context) = send(context, ACTION_START)
        fun stop(context: Context) = send(context, ACTION_STOP)
        fun boarded(context: Context) = send(context, ACTION_BOARDED)
        fun exited(context: Context) = send(context, ACTION_EXITED)
    }
}
