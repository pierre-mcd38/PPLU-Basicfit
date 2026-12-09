package com.basicfit.pplu;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.app.ServiceCompat;

import com.getcapacitor.JSObject;

import java.util.Locale;

public class RestTimerService extends Service {

    public static final String CHANNEL_LIVE = "pplu_rest_timer_live";
    public static final String CHANNEL_DONE = "pplu_rest_timer_done";

    public static final int ONGOING_NOTIF_ID = 4201;
    public static final int DONE_NOTIF_ID = 4202;

    public static final String ACTION_START = "com.basicfit.pplu.timer.START";
    public static final String ACTION_PAUSE = "com.basicfit.pplu.timer.PAUSE";
    public static final String ACTION_RESUME = "com.basicfit.pplu.timer.RESUME";
    public static final String ACTION_TOGGLE_PAUSE = "com.basicfit.pplu.timer.TOGGLE_PAUSE";
    public static final String ACTION_ADJUST = "com.basicfit.pplu.timer.ADJUST";
    public static final String ACTION_STOP = "com.basicfit.pplu.timer.STOP";
    public static final String ACTION_FINISH = "com.basicfit.pplu.timer.FINISH";

    public static final String EXTRA_DURATION_SEC = "durationSec";
    public static final String EXTRA_DELTA_SEC = "deltaSec";
    public static final String EXTRA_SESSION_TOKEN = "sessionToken";
    public static final String EXTRA_STARTED_AS_FOREGROUND = "startedAsForeground";

    private static final int REQ_OPEN_APP = 100;
    private static final int REQ_ACTION_PAUSE = 101;
    private static final int REQ_ACTION_STOP = 103;
    private static final int REQ_ALARM = 104;

    public static final class State {
        public final boolean isRunning;
        public final boolean isPaused;
        public final int remainingSec;
        public final int totalSec;
        public final long endTimeMs;
        public final boolean finished;

        public State(boolean isRunning, boolean isPaused, int remainingSec, int totalSec, long endTimeMs, boolean finished) {
            this.isRunning = isRunning;
            this.isPaused = isPaused;
            this.remainingSec = remainingSec;
            this.totalSec = totalSec;
            this.endTimeMs = endTimeMs;
            this.finished = finished;
        }

        public JSObject toJSObject() {
            JSObject obj = new JSObject();
            obj.put("isRunning", isRunning);
            obj.put("isPaused", isPaused);
            obj.put("remainingSec", remainingSec);
            obj.put("totalSec", totalSec);
            obj.put("endTimeMs", endTimeMs);
            obj.put("finished", finished);
            return obj;
        }
    }

    public interface StateListener {
        void onStateChanged(State state);
    }

    private static final Object LOCK = new Object();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static boolean sIsRunning = false;
    private static boolean sIsPaused = false;
    private static int sRemainingSec = 0;
    private static int sTotalSec = 0;
    private static long sEndTimeMs = 0L;
    private static long sSessionToken = 0L;
    private static StateListener sStateListener = null;
    private static RestTimerService sInstance = null;
    private static Runnable sFinishRunnable = null;
    private static Runnable sTickRunnable = null;

    private boolean isForeground = false;

    public static void setStateListener(@Nullable StateListener listener) {
        synchronized (LOCK) {
            sStateListener = listener;
        }
    }

    public static State getCurrentState() {
        synchronized (LOCK) {
            int rem = sRemainingSec;
            if (sIsRunning && sEndTimeMs > 0L) {
                long diff = sEndTimeMs - System.currentTimeMillis();
                rem = Math.max(0, (int) Math.ceil(diff / 1000.0));
            }
            return new State(sIsRunning, sIsPaused, rem, sTotalSec, sEndTimeMs, false);
        }
    }

    private static void emitState(State state) {
        final StateListener listener;
        synchronized (LOCK) {
            listener = sStateListener;
        }
        if (listener != null) {
            MAIN_HANDLER.post(() -> listener.onStateChanged(state));
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        synchronized (LOCK) {
            sInstance = this;
        }
        ensureChannels(this);
    }

    @Override
    public int onStartCommand(@Nullable Intent intent, int flags, int startId) {
        ensureChannels(this);
        boolean startedAsForeground = intent != null && intent.getBooleanExtra(EXTRA_STARTED_AS_FOREGROUND, false);
        String action = intent != null ? intent.getAction() : null;
        if (action == null) {
            action = ACTION_STOP;
        }

        switch (action) {
            case ACTION_START: {
                int duration = intent.getIntExtra(EXTRA_DURATION_SEC, 120);
                if (duration <= 0) {
                    duration = 120;
                }
                startTimer(duration);
                break;
            }
            case ACTION_PAUSE:
                pauseTimer();
                if (startedAsForeground && !isForeground) stopTimer(true);
                break;
            case ACTION_RESUME:
                resumeTimer();
                if (startedAsForeground && !isForeground) stopTimer(true);
                break;
            case ACTION_TOGGLE_PAUSE:
                if (sIsRunning) {
                    pauseTimer();
                } else if (sIsPaused) {
                    resumeTimer();
                } else if (startedAsForeground && !isForeground) {
                    stopTimer(true);
                }
                break;
            case ACTION_ADJUST: {
                int delta = intent.getIntExtra(EXTRA_DELTA_SEC, 15);
                adjustTimer(delta, startedAsForeground);
                break;
            }
            case ACTION_STOP:
            default:
                stopTimer(startedAsForeground);
                break;
        }

        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        synchronized (LOCK) {
            if (sInstance == this) {
                sInstance = null;
            }
        }
        isForeground = false;
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void startTimer(int durationSec) {
        State snapshot;
        long token;
        long endMs;

        synchronized (LOCK) {
            cancelScheduledFinishLocked(this);
            sSessionToken++;
            token = sSessionToken;
            sTotalSec = durationSec;
            sRemainingSec = durationSec;
            sEndTimeMs = System.currentTimeMillis() + (durationSec * 1000L);
            endMs = sEndTimeMs;
            sIsRunning = true;
            sIsPaused = false;
            snapshot = new State(true, false, durationSec, durationSec, endMs, false);
        }

        cancelDoneNotification(this);
        promoteToForeground(buildOngoingNotification(this, true, false, durationSec, durationSec, endMs));
        scheduleFinish(this, endMs, token);
        scheduleUiTick(this, token);
        emitState(snapshot);
    }

    private void pauseTimer() {
        State snapshot = null;
        synchronized (LOCK) {
            if (!sIsRunning) {
                return;
            }
            long diff = sEndTimeMs - System.currentTimeMillis();
            int rem = Math.max(1, (int) Math.ceil(diff / 1000.0));
            cancelScheduledFinishLocked(this);
            sSessionToken++;
            sRemainingSec = rem;
            sEndTimeMs = 0L;
            sIsRunning = false;
            sIsPaused = true;
            snapshot = new State(false, true, rem, sTotalSec, 0L, false);
        }

        if (snapshot != null) {
            updateOrPromoteNotification(buildOngoingNotification(this, false, true, snapshot.remainingSec, snapshot.totalSec, 0L));
            emitState(snapshot);
        }
    }

    private void resumeTimer() {
        State snapshot = null;
        long token = 0L;
        long endMs = 0L;

        synchronized (LOCK) {
            if (!sIsPaused || sRemainingSec <= 0) {
                return;
            }
            sSessionToken++;
            token = sSessionToken;
            sEndTimeMs = System.currentTimeMillis() + (sRemainingSec * 1000L);
            endMs = sEndTimeMs;
            sIsRunning = true;
            sIsPaused = false;
            snapshot = new State(true, false, sRemainingSec, sTotalSec, endMs, false);
        }

        if (snapshot != null) {
            updateOrPromoteNotification(buildOngoingNotification(this, true, false, snapshot.remainingSec, snapshot.totalSec, endMs));
            scheduleFinish(this, endMs, token);
            scheduleUiTick(this, token);
            emitState(snapshot);
        }
    }

    private void adjustTimer(int deltaSec, boolean startedAsForeground) {
        State snapshot;
        boolean shouldCancelNow = false;
        long token = 0L;
        long endMs = 0L;
        int rem;

        synchronized (LOCK) {
            if (!sIsRunning && !sIsPaused) {
                if (deltaSec > 0) {
                    // Demarre un nouveau chrono si inactif
                    sTotalSec = deltaSec;
                    sRemainingSec = deltaSec;
                    sEndTimeMs = System.currentTimeMillis() + (deltaSec * 1000L);
                    sIsRunning = true;
                    sIsPaused = false;
                    sSessionToken++;
                    token = sSessionToken;
                    endMs = sEndTimeMs;
                    snapshot = new State(true, false, deltaSec, deltaSec, endMs, false);
                } else {
                    if (startedAsForeground) {
                        shouldCancelNow = true;
                        snapshot = new State(false, false, 0, 0, 0L, false);
                    } else {
                        return;
                    }
                }
            } else {
                if (sIsRunning) {
                    long diff = sEndTimeMs - System.currentTimeMillis();
                    rem = Math.max(0, (int) Math.ceil(diff / 1000.0));
                } else {
                    rem = sRemainingSec;
                }
                rem = Math.max(0, rem + deltaSec);
                sRemainingSec = rem;
                if (rem > sTotalSec) {
                    sTotalSec = rem;
                }

                if (rem <= 0) {
                    shouldCancelNow = true;
                    snapshot = new State(false, false, 0, 0, 0L, false);
                } else if (sIsRunning) {
                    cancelScheduledFinishLocked(this);
                    sSessionToken++;
                    token = sSessionToken;
                    sEndTimeMs = System.currentTimeMillis() + (rem * 1000L);
                    endMs = sEndTimeMs;
                    snapshot = new State(true, false, rem, sTotalSec, endMs, false);
                } else {
                    snapshot = new State(false, true, rem, sTotalSec, 0L, false);
                }
            }
        }

        if (shouldCancelNow) {
            stopTimer(startedAsForeground);
            return;
        }

        if (snapshot.isRunning) {
            cancelDoneNotification(this);
            updateOrPromoteNotification(buildOngoingNotification(this, true, false, snapshot.remainingSec, snapshot.totalSec, endMs));
            scheduleFinish(this, endMs, token);
            scheduleUiTick(this, token);
        } else {
            updateOrPromoteNotification(buildOngoingNotification(this, false, true, snapshot.remainingSec, snapshot.totalSec, 0L));
        }
        emitState(snapshot);
    }

    private void stopTimer(boolean startedAsForeground) {
        if (startedAsForeground && !isForeground) {
            promoteToForeground(buildOngoingNotification(this, false, false, 0, 1, 0L));
        }
        State snapshot;
        synchronized (LOCK) {
            cancelScheduledFinishLocked(this);
            sSessionToken++;
            sIsRunning = false;
            sIsPaused = false;
            sRemainingSec = 0;
            sTotalSec = 0;
            sEndTimeMs = 0L;
            snapshot = new State(false, false, 0, 0, 0L, false);
        }

        if (isForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE);
            isForeground = false;
        }
        NotificationManagerCompat.from(this).cancel(ONGOING_NOTIF_ID);
        emitState(snapshot);
        stopSelf();
    }

    private void promoteToForeground(Notification notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceCompat.startForeground(
                    this,
                    ONGOING_NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            );
        } else {
            ServiceCompat.startForeground(this, ONGOING_NOTIF_ID, notification, 0);
        }
        isForeground = true;
    }

    private void updateOrPromoteNotification(Notification notification) {
        if (!isForeground) {
            promoteToForeground(notification);
        } else {
            try {
                NotificationManagerCompat.from(this).notify(ONGOING_NOTIF_ID, notification);
            } catch (SecurityException ignored) {
            }
        }
    }

    private static void scheduleFinish(Context context, long endTimeMs, long token) {
        long delayMs = Math.max(0L, endTimeMs - System.currentTimeMillis());

        synchronized (LOCK) {
            if (sFinishRunnable != null) {
                MAIN_HANDLER.removeCallbacks(sFinishRunnable);
            }
            final Context appCtx = context.getApplicationContext();
            sFinishRunnable = () -> handleTimerFinished(appCtx, token);
            MAIN_HANDLER.postDelayed(sFinishRunnable, delayMs);
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            PendingIntent alarmPi = createAlarmPendingIntent(context, token);
            try {
                boolean canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms();
                if (canExact) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endTimeMs, alarmPi);
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endTimeMs, alarmPi);
                }
            } catch (SecurityException e) {
                try {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endTimeMs, alarmPi);
                } catch (SecurityException ignored) {
                }
            }
        }
    }

    private static void scheduleUiTick(Context context, long token) {
        final Context appCtx = context.getApplicationContext();
        synchronized (LOCK) {
            if (sTickRunnable != null) {
                MAIN_HANDLER.removeCallbacks(sTickRunnable);
            }
            sTickRunnable = new Runnable() {
                @Override
                public void run() {
                    int rem;
                    int tot;
                    long endMs;
                    synchronized (LOCK) {
                        if (!sIsRunning || token != sSessionToken) {
                            return;
                        }
                        long diff = sEndTimeMs - System.currentTimeMillis();
                        rem = Math.max(0, (int) Math.ceil(diff / 1000.0));
                        sRemainingSec = rem;
                        tot = sTotalSec;
                        endMs = sEndTimeMs;
                    }

                    if (rem <= 0) {
                        handleTimerFinished(appCtx, token);
                        return;
                    }

                    Notification notif = buildOngoingNotification(appCtx, true, false, rem, tot, endMs);
                    try {
                        NotificationManagerCompat.from(appCtx).notify(ONGOING_NOTIF_ID, notif);
                    } catch (SecurityException ignored) {
                    }

                    synchronized (LOCK) {
                        if (sIsRunning && token == sSessionToken && sTickRunnable == this) {
                            MAIN_HANDLER.postDelayed(this, 1000L);
                        }
                    }
                }
            };
            if (sIsRunning && token == sSessionToken) {
                MAIN_HANDLER.postDelayed(sTickRunnable, 1000L);
            }
        }
    }

    private static void cancelScheduledFinishLocked(Context context) {
        if (sFinishRunnable != null) {
            MAIN_HANDLER.removeCallbacks(sFinishRunnable);
            sFinishRunnable = null;
        }
        if (sTickRunnable != null) {
            MAIN_HANDLER.removeCallbacks(sTickRunnable);
            sTickRunnable = null;
        }
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            PendingIntent alarmPi = createAlarmPendingIntent(context, sSessionToken);
            alarmManager.cancel(alarmPi);
        }
    }

    private static void handleTimerFinished(Context context, long token) {
        RestTimerService activeService;
        synchronized (LOCK) {
            if (!sIsRunning || token != sSessionToken) {
                return;
            }
            cancelScheduledFinishLocked(context);
            sSessionToken++;
            sIsRunning = false;
            sIsPaused = false;
            sRemainingSec = 0;
            sTotalSec = 0;
            sEndTimeMs = 0L;
            activeService = sInstance;
        }

        if (activeService != null) {
            if (activeService.isForeground) {
                ServiceCompat.stopForeground(activeService, ServiceCompat.STOP_FOREGROUND_REMOVE);
                activeService.isForeground = false;
            }
            activeService.stopSelf();
        }
        NotificationManagerCompat.from(context).cancel(ONGOING_NOTIF_ID);

        ensureChannels(context);
        Notification doneNotif = buildDoneNotification(context);
        try {
            NotificationManagerCompat.from(context).notify(DONE_NOTIF_ID, doneNotif);
        } catch (SecurityException ignored) {
        }

        emitState(new State(false, false, 0, 0, 0L, true));
    }

    private static void cancelDoneNotification(Context context) {
        NotificationManagerCompat.from(context).cancel(DONE_NOTIF_ID);
    }

    public static void ensureChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm == null) {
            return;
        }

        if (nm.getNotificationChannel(CHANNEL_LIVE) == null) {
            NotificationChannel liveChannel = new NotificationChannel(
                    CHANNEL_LIVE,
                    "Chrono de repos (En direct)",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            liveChannel.setDescription("Affichage du compte a rebours en cours sur l'ecran verrouille et la Now Bar");
            liveChannel.setSound(null, null);
            liveChannel.enableVibration(false);
            liveChannel.setShowBadge(false);
            liveChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(liveChannel);
        }

        if (nm.getNotificationChannel(CHANNEL_DONE) == null) {
            NotificationChannel doneChannel = new NotificationChannel(
                    CHANNEL_DONE,
                    "Fin du temps de repos",
                    NotificationManager.IMPORTANCE_HIGH
            );
            doneChannel.setDescription("Alerte sonore et vibration lorsque le temps de repos est termine");
            Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            AudioAttributes audioAttrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            doneChannel.setSound(soundUri, audioAttrs);
            doneChannel.enableVibration(true);
            doneChannel.setVibrationPattern(new long[]{0L, 220L, 100L, 220L});
            doneChannel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(doneChannel);
        }
    }

    private static Notification buildOngoingNotification(
            Context context,
            boolean running,
            boolean paused,
            int remSec,
            int totalSec,
            long endMs
    ) {
        String formatted = formatMMSS(remSec);
        int safeTotal = Math.max(1, totalSec);
        int safeRem = Math.max(0, Math.min(safeTotal, remSec));
        int barColor = paused ? Color.parseColor("#FBBF24") : Color.parseColor("#FF6B00");

        NotificationCompat.ProgressStyle progressStyle = new NotificationCompat.ProgressStyle()
                .setStyledByProgress(true)
                .setProgress(safeRem)
                .addProgressSegment(
                        new NotificationCompat.ProgressStyle.Segment(safeTotal).setColor(barColor)
                );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_LIVE)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setColor(Color.parseColor("#FF6B00"))
                .setContentTitle(paused ? "Repos en pause" : "Temps de repos")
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
                .setContentIntent(createOpenAppIntent(context));

        int pauseIcon = paused ? R.drawable.ic_notif_play : R.drawable.ic_notif_pause;
        String pauseLabel = paused ? "Reprendre" : "Pause";
        builder.addAction(pauseIcon, pauseLabel, createServiceActionIntent(context, ACTION_TOGGLE_PAUSE, REQ_ACTION_PAUSE, 0));

        builder.addAction(R.drawable.ic_notif_stop, "Arrêter", createServiceActionIntent(context, ACTION_STOP, REQ_ACTION_STOP, 0));

        return builder.build();
    }

    private static Notification buildDoneNotification(Context context) {
        Uri soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        return new NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setColor(Color.parseColor("#10B981"))
                .setContentTitle("🔥 Temps de repos terminé !")
                .setContentText("Prêt pour la série suivante")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setSound(soundUri)
                .setVibrate(new long[]{0L, 220L, 100L, 220L})
                .setContentIntent(createOpenAppIntent(context))
                .build();
    }

    private static PendingIntent createOpenAppIntent(Context context) {
        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(
                context,
                REQ_OPEN_APP,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static PendingIntent createServiceActionIntent(Context context, String action, int requestCode, int deltaSec) {
        Intent intent = new Intent(context, RestTimerService.class);
        intent.setAction(action);
        if (deltaSec != 0) {
            intent.putExtra(EXTRA_DELTA_SEC, deltaSec);
        }
        return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static PendingIntent createAlarmPendingIntent(Context context, long token) {
        Intent alarmIntent = new Intent(context, AlarmReceiver.class);
        alarmIntent.setAction(ACTION_FINISH);
        alarmIntent.putExtra(EXTRA_SESSION_TOKEN, token);
        return PendingIntent.getBroadcast(
                context,
                REQ_ALARM,
                alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static String formatMMSS(int totalSeconds) {
        int safe = Math.max(0, totalSeconds);
        int m = safe / 60;
        int s = safe % 60;
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    public static class AlarmReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null) {
                return;
            }
            long token = intent.getLongExtra(EXTRA_SESSION_TOKEN, -1L);
            if (token > 0L) {
                handleTimerFinished(context.getApplicationContext(), token);
            }
        }
    }
}
