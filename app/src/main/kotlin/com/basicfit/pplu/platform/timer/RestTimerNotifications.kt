package com.basicfit.pplu.platform.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.ColorInt
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.basicfit.pplu.MainActivity
import com.basicfit.pplu.R
import com.basicfit.pplu.data.prefs.TimerAlertSettings
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

internal object RestTimerNotifications {

    private val LEGACY_DONE_CHANNELS = listOf(
        "pplu_rest_timer_done",
        "pplu_rest_timer_done_vibrate",
        "pplu_rest_timer_done_sound"
    )

    private const val ALERT_PREFS_NAME = "pplu_timer_alert_prefs"
    private const val KEY_ALERT_SOUND = "sound_enabled"
    private const val KEY_ALERT_VIBRATION = "vibration_enabled"
    private const val KEY_ALERT_PRE = "pre_alert_enabled"
    private const val KEY_ALERT_DONE_NOTIF = "done_notification_enabled"
    private const val KEY_ALERT_LIVE_NOTIF = "live_notification_enabled"

    private const val REQ_OPEN_APP = 100
    private const val REQ_ACTION_PAUSE = 101
    private const val REQ_ACTION_STOP = 103
    private const val REQ_ALARM = 104
    private const val REQ_ALARM_PRE_ALERT = 105

    @ColorInt
    private const val COLOR_PRIMARY = 0xFF7C6CF6.toInt()
    @ColorInt
    private const val COLOR_PAUSED = 0xFFF59E0B.toInt()
    @ColorInt
    private const val COLOR_DONE = 0xFF22C58B.toInt()

    fun cancelDoneNotification(context: Context) {
        NotificationManagerCompat.from(context.applicationContext).cancel(RestTimerService.DONE_NOTIF_ID)
    }

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        LEGACY_DONE_CHANNELS.forEach { legacyId ->
            runCatching { nm.deleteNotificationChannel(legacyId) }
        }

        if (nm.getNotificationChannel(RestTimerService.CHANNEL_LIVE) == null) {
            val liveChannel = NotificationChannel(
                RestTimerService.CHANNEL_LIVE,
                "Chrono de repos (En direct)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Affichage du compte à rebours en cours sur l'écran verrouillé et la Now Bar"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(liveChannel)
        }

        ensureDoneChannels(nm)
    }

    private fun ensureDoneChannels(nm: NotificationManager) {
        if (nm.getNotificationChannel(RestTimerService.CHANNEL_DONE_BANNER) == null) {
            val bannerChannel = NotificationChannel(
                RestTimerService.CHANNEL_DONE_BANNER,
                "Fin du temps de repos",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Bannière visuelle de fin de repos (son et vibration gérés directement par l'app)"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(bannerChannel)
        }

        if (nm.getNotificationChannel(RestTimerService.CHANNEL_DONE_SILENT) == null) {
            val silentChannel = NotificationChannel(
                RestTimerService.CHANNEL_DONE_SILENT,
                "Fin du temps de repos (Silencieux)",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notification visuelle discrète sans son ni vibration"
                setSound(null, null)
                enableVibration(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            nm.createNotificationChannel(silentChannel)
        }
    }

    fun saveAlertSettings(context: Context, settings: TimerAlertSettings) {
        context.applicationContext
            .getSharedPreferences(ALERT_PREFS_NAME, Context.MODE_PRIVATE)
            .edit {
                putBoolean(KEY_ALERT_SOUND, settings.soundEnabled)
                putBoolean(KEY_ALERT_VIBRATION, settings.vibrationEnabled)
                putBoolean(KEY_ALERT_PRE, settings.preAlertEnabled)
                putBoolean(KEY_ALERT_DONE_NOTIF, settings.doneNotificationEnabled)
                putBoolean(KEY_ALERT_LIVE_NOTIF, settings.liveNotificationEnabled)
            }
    }

    fun readAlertSettings(context: Context): TimerAlertSettings {
        val prefs = context.applicationContext
            .getSharedPreferences(ALERT_PREFS_NAME, Context.MODE_PRIVATE)
        return TimerAlertSettings(
            soundEnabled = prefs.getBoolean(KEY_ALERT_SOUND, true),
            vibrationEnabled = prefs.getBoolean(KEY_ALERT_VIBRATION, true),
            preAlertEnabled = prefs.getBoolean(KEY_ALERT_PRE, false),
            doneNotificationEnabled = prefs.getBoolean(KEY_ALERT_DONE_NOTIF, true),
            liveNotificationEnabled = prefs.getBoolean(KEY_ALERT_LIVE_NOTIF, true)
        )
    }

    fun resolveDoneChannelId(soundEnabled: Boolean, vibrationEnabled: Boolean): String =
        if (soundEnabled || vibrationEnabled) {
            RestTimerService.CHANNEL_DONE_BANNER
        } else {
            RestTimerService.CHANNEL_DONE_SILENT
        }

    fun buildOngoingNotification(
        context: Context,
        paused: Boolean,
        remSec: Int,
        totalSec: Int
    ): Notification {
        val formatted = formatMMSS(remSec)
        val safeTotal = max(1, totalSec)
        val safeRem = max(0, min(safeTotal, remSec))
        val barColor = if (paused) COLOR_PAUSED else COLOR_PRIMARY

        val progressStyle = NotificationCompat.ProgressStyle()
            .setStyledByProgress(true)
            .setProgress(safeRem)
            .addProgressSegment(
                NotificationCompat.ProgressStyle.Segment(safeTotal).setColor(barColor)
            )

        val builder = NotificationCompat.Builder(context, RestTimerService.CHANNEL_LIVE)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setColor(COLOR_PRIMARY)
            .setContentTitle(if (paused) "Repos en pause" else "Temps de repos")
            .setContentText(formatted)
            .setShortCriticalText(formatted)
            .setShowWhen(false)
            .setUsesChronometer(false)
            .setStyle(progressStyle)
            .setOngoing(true)
            .setRequestPromotedOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(createOpenAppIntent(context))

        val pauseIcon = if (paused) R.drawable.ic_notif_play else R.drawable.ic_notif_pause
        val pauseLabel = if (paused) "Reprendre" else "Pause"
        builder.addAction(
            pauseIcon,
            pauseLabel,
            createServiceActionIntent(context, RestTimerService.ACTION_TOGGLE_PAUSE, REQ_ACTION_PAUSE)
        )
        builder.addAction(
            R.drawable.ic_notif_stop,
            "Arrêter",
            createServiceActionIntent(context, RestTimerService.ACTION_STOP, REQ_ACTION_STOP)
        )

        return builder.build()
    }

    fun buildDoneNotification(
        context: Context,
        alerts: TimerAlertSettings
    ): Notification {
        val channelId = resolveDoneChannelId(alerts.soundEnabled, alerts.vibrationEnabled)
        val isSilent = !alerts.soundEnabled && !alerts.vibrationEnabled
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setColor(COLOR_DONE)
            .setContentTitle("Temps de repos terminé")
            .setContentText("Prêt pour la série suivante")
            .setPriority(if (isSilent) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (isSilent) NotificationCompat.CATEGORY_STATUS else NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(createOpenAppIntent(context))
            .build()
    }

    fun createAlarmPendingIntent(context: Context, token: Long): PendingIntent {
        val alarmIntent = Intent(context, RestTimerService.AlarmReceiver::class.java).apply {
            action = RestTimerService.ACTION_FINISH
            putExtra(RestTimerService.EXTRA_SESSION_TOKEN, token)
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_ALARM,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun createPreAlertAlarmPendingIntent(context: Context, token: Long): PendingIntent {
        val alarmIntent = Intent(context, RestTimerService.AlarmReceiver::class.java).apply {
            action = RestTimerService.ACTION_PRE_ALERT
            putExtra(RestTimerService.EXTRA_SESSION_TOKEN, token)
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_ALARM_PRE_ALERT,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createOpenAppIntent(context: Context): PendingIntent {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQ_OPEN_APP,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createServiceActionIntent(
        context: Context,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, RestTimerService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun formatMMSS(totalSeconds: Int): String {
        val safe = max(0, totalSeconds)
        val m = safe / 60
        val s = safe % 60
        return String.format(Locale.US, "%02d:%02d", m, s)
    }
}
