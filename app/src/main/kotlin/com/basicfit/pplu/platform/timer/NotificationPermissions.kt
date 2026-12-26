package com.basicfit.pplu.platform.timer

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Immutable
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

@Immutable
data class NotificationPermissionStatus(
    val notificationsEnabled: Boolean = false,
    val runtimePermissionGranted: Boolean = false,
    val canPostPromoted: Boolean = false,
    val sdkInt: Int = Build.VERSION.SDK_INT
)

object NotificationPermissions {

    fun getStatus(context: Context): NotificationPermissionStatus {
        val nm = NotificationManagerCompat.from(context)
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return NotificationPermissionStatus(
            notificationsEnabled = nm.areNotificationsEnabled() && runtimeGranted,
            runtimePermissionGranted = runtimeGranted,
            canPostPromoted = nm.canPostPromotedNotifications(),
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    fun openPromotedOrNotificationSettings(context: Context) {
        val pkg = context.packageName
        var launched = false

        if (Build.VERSION.SDK_INT >= 36) {
            val promotedIntent = Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (promotedIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(promotedIntent)
                launched = true
            }
        }

        if (!launched) {
            val notifSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, pkg)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (notifSettings.resolveActivity(context.packageManager) != null) {
                context.startActivity(notifSettings)
                launched = true
            }
        }

        if (!launched) {
            val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.fromParts("package", pkg, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(appDetails)
        }
    }
}
