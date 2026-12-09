package com.basicfit.pplu;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;

@CapacitorPlugin(
        name = "RestTimer",
        permissions = {
                @Permission(
                        alias = "notifications",
                        strings = { Manifest.permission.POST_NOTIFICATIONS }
                )
        }
)
public class RestTimerPlugin extends Plugin {

    @Override
    public void load() {
        super.load();
        RestTimerService.setStateListener(state -> notifyListeners("timerStateChanged", state.toJSObject()));
    }

    @Override
    protected void handleOnDestroy() {
        RestTimerService.setStateListener(null);
        super.handleOnDestroy();
    }

    @PluginMethod
    public void start(PluginCall call) {
        int durationSec = call.getInt("durationSec", 120);
        if (durationSec <= 0) {
            durationSec = 120;
        }
        Context ctx = getContext();
        Intent intent = new Intent(ctx, RestTimerService.class);
        intent.setAction(RestTimerService.ACTION_START);
        intent.putExtra(RestTimerService.EXTRA_DURATION_SEC, durationSec);
        intent.putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true);
        ContextCompat.startForegroundService(ctx, intent);

        JSObject res = RestTimerService.getCurrentState().toJSObject();
        res.put("durationSec", durationSec);
        call.resolve(res);
    }

    @PluginMethod
    public void pause(PluginCall call) {
        RestTimerService.State cur = RestTimerService.getCurrentState();
        if (cur.isRunning) {
            Intent intent = new Intent(getContext(), RestTimerService.class);
            intent.setAction(RestTimerService.ACTION_PAUSE);
            getContext().startService(intent);
        }
        call.resolve(RestTimerService.getCurrentState().toJSObject());
    }

    @PluginMethod
    public void resume(PluginCall call) {
        RestTimerService.State cur = RestTimerService.getCurrentState();
        if (cur.isPaused) {
            Intent intent = new Intent(getContext(), RestTimerService.class);
            intent.setAction(RestTimerService.ACTION_RESUME);
            getContext().startService(intent);
        }
        call.resolve(RestTimerService.getCurrentState().toJSObject());
    }

    @PluginMethod
    public void adjust(PluginCall call) {
        int deltaSec = call.getInt("deltaSec", 15);
        RestTimerService.State cur = RestTimerService.getCurrentState();
        if (!cur.isRunning && !cur.isPaused) {
            if (deltaSec > 0) {
                Intent intent = new Intent(getContext(), RestTimerService.class);
                intent.setAction(RestTimerService.ACTION_ADJUST);
                intent.putExtra(RestTimerService.EXTRA_DELTA_SEC, deltaSec);
                intent.putExtra(RestTimerService.EXTRA_STARTED_AS_FOREGROUND, true);
                ContextCompat.startForegroundService(getContext(), intent);
            }
        } else {
            Intent intent = new Intent(getContext(), RestTimerService.class);
            intent.setAction(RestTimerService.ACTION_ADJUST);
            intent.putExtra(RestTimerService.EXTRA_DELTA_SEC, deltaSec);
            getContext().startService(intent);
        }
        call.resolve(RestTimerService.getCurrentState().toJSObject());
    }

    @PluginMethod
    public void stop(PluginCall call) {
        RestTimerService.State cur = RestTimerService.getCurrentState();
        if (cur.isRunning || cur.isPaused) {
            Intent intent = new Intent(getContext(), RestTimerService.class);
            intent.setAction(RestTimerService.ACTION_STOP);
            getContext().startService(intent);
        }
        call.resolve(RestTimerService.getCurrentState().toJSObject());
    }

    @PluginMethod
    public void getState(PluginCall call) {
        call.resolve(RestTimerService.getCurrentState().toJSObject());
    }

    @PluginMethod
    public void requestNotificationPermission(PluginCall call) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            JSObject res = new JSObject();
            res.put("granted", true);
            call.resolve(res);
            return;
        }
        if (getPermissionState("notifications") == PermissionState.GRANTED) {
            JSObject res = new JSObject();
            res.put("granted", true);
            call.resolve(res);
            return;
        }
        requestPermissionForAlias("notifications", call, "notificationsPermCallback");
    }

    @PermissionCallback
    private void notificationsPermCallback(PluginCall call) {
        JSObject res = new JSObject();
        res.put("granted", getPermissionState("notifications") == PermissionState.GRANTED);
        call.resolve(res);
    }

    @PluginMethod
    public void getNotificationStatus(PluginCall call) {
        NotificationManagerCompat nm = NotificationManagerCompat.from(getContext());
        JSObject res = new JSObject();
        res.put("notificationsEnabled", nm.areNotificationsEnabled());
        res.put("canPostPromoted", nm.canPostPromotedNotifications());
        res.put("sdkInt", Build.VERSION.SDK_INT);
        call.resolve(res);
    }

    @PluginMethod
    public void openPromotedSettings(PluginCall call) {
        Context ctx = getContext();
        String pkg = ctx.getPackageName();
        boolean launched = false;

        if (Build.VERSION.SDK_INT >= 36) {
            Intent promotedIntent = new Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (promotedIntent.resolveActivity(ctx.getPackageManager()) != null) {
                ctx.startActivity(promotedIntent);
                launched = true;
            }
        }

        if (!launched) {
            Intent notifSettings = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (notifSettings.resolveActivity(ctx.getPackageManager()) != null) {
                ctx.startActivity(notifSettings);
                launched = true;
            }
        }

        if (!launched) {
            Intent appDetails = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", pkg, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(appDetails);
        }

        JSObject res = new JSObject();
        res.put("opened", true);
        call.resolve(res);
    }
}
