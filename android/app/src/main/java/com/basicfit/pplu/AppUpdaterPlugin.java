package com.basicfit.pplu;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.content.pm.PackageInfoCompat;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@CapacitorPlugin(name = "AppUpdater")
public class AppUpdaterPlugin extends Plugin {

    private static final int MAX_REDIRECTS = 6;
    private static final int CONNECT_TIMEOUT_MS = 15000;
    private static final int READ_TIMEOUT_MS = 30000;
    private static final String UPDATE_APK_FILENAME = "pplu-update.apk";
    private static final String UPDATE_CHANNEL_ID = "pplu_app_updates";
    private static final int UPDATE_NOTIF_ID = 4203;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile boolean isAppInForeground = true;

    @Override
    protected void handleOnResume() {
        super.handleOnResume();
        isAppInForeground = true;
    }

    @Override
    protected void handleOnPause() {
        isAppInForeground = false;
        super.handleOnPause();
    }

    @Override
    protected void handleOnDestroy() {
        executor.shutdownNow();
        super.handleOnDestroy();
    }

    @PluginMethod
    public void getAppInfo(PluginCall call) {
        Context ctx = getContext();
        try {
            PackageInfo pi = getPackageInfoCompat(ctx);
            long versionCode = PackageInfoCompat.getLongVersionCode(pi);
            String versionName = pi.versionName != null ? pi.versionName : "1.0.0";
            boolean canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O
                    || ctx.getPackageManager().canRequestPackageInstalls();

            JSObject res = new JSObject();
            res.put("versionCode", versionCode);
            res.put("versionName", versionName);
            res.put("canRequestPackageInstalls", canInstall);
            call.resolve(res);
        } catch (Exception e) {
            call.reject("Impossible de lire la version de l'application", e);
        }
    }

    @PluginMethod
    public void openInstallPermissionSettings(PluginCall call) {
        Context ctx = getContext();
        String pkg = ctx.getPackageName();
        boolean launched = false;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent unknownSources = new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + pkg)
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (unknownSources.resolveActivity(ctx.getPackageManager()) != null) {
                ctx.startActivity(unknownSources);
                launched = true;
            }
        }

        if (!launched) {
            Intent details = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", pkg, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(details);
        }

        JSObject res = new JSObject();
        res.put("opened", true);
        call.resolve(res);
    }

    @PluginMethod
    public void downloadAndInstall(PluginCall call) {
        String downloadUrl = call.getString("url");
        if (downloadUrl == null || downloadUrl.trim().isEmpty()) {
            call.reject("URL de téléchargement manquante");
            return;
        }

        Context ctx = getContext().getApplicationContext();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !ctx.getPackageManager().canRequestPackageInstalls()) {
            JSObject res = new JSObject();
            res.put("started", false);
            res.put("needsPermission", true);
            call.resolve(res);
            return;
        }

        final String targetUrl = downloadUrl.trim();
        executor.execute(() -> {
            File outFile = new File(ctx.getCacheDir(), UPDATE_APK_FILENAME);
            if (outFile.exists()) {
                //noinspection ResultOfMethodCallIgnored
                outFile.delete();
            }

            HttpURLConnection conn = null;
            try {
                conn = openConnectionWithRedirects(targetUrl);
                int status = conn.getResponseCode();
                if (status < 200 || status >= 300) {
                    throw new IOException("HTTP " + status);
                }

                long totalBytes = conn.getContentLengthLong();
                long downloadedBytes = 0L;
                int lastEmittedPct = -1;

                try (InputStream is = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream fos = new FileOutputStream(outFile)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = is.read(buffer)) != -1) {
                        fos.write(buffer, 0, read);
                        downloadedBytes += read;
                        if (totalBytes > 0) {
                            int pct = (int) Math.min(100L, (downloadedBytes * 100L) / totalBytes);
                            if (pct == 100 || pct - lastEmittedPct >= 3) {
                                lastEmittedPct = pct;
                                emitProgress(pct, downloadedBytes, totalBytes);
                            }
                        }
                    }
                    fos.flush();
                }

                if (downloadedBytes <= 0 || outFile.length() <= 0) {
                    throw new IOException("Fichier APK téléchargé vide");
                }

                if (lastEmittedPct < 100) {
                    emitProgress(100, downloadedBytes, totalBytes > 0 ? totalBytes : downloadedBytes);
                }

                mainHandler.post(() -> {
                    try {
                        Uri apkUri = FileProvider.getUriForFile(
                                ctx,
                                ctx.getPackageName() + ".fileprovider",
                                outFile
                        );
                        Activity activity = getActivity();
                        boolean canLaunchDirectly = isAppInForeground
                                && activity != null
                                && !activity.isFinishing()
                                && !activity.isDestroyed();

                        if (canLaunchDirectly) {
                            NotificationManagerCompat.from(ctx).cancel(UPDATE_NOTIF_ID);
                            activity.startActivity(buildInstallIntent(apkUri, false));

                            JSObject res = new JSObject();
                            res.put("started", true);
                            res.put("needsPermission", false);
                            res.put("pendingInBackground", false);
                            call.resolve(res);
                        } else {
                            postUpdateReadyNotification(ctx, apkUri);

                            JSObject res = new JSObject();
                            res.put("started", false);
                            res.put("needsPermission", false);
                            res.put("pendingInBackground", true);
                            call.resolve(res);
                        }
                    } catch (Exception e) {
                        call.reject("Impossible d'ouvrir l'installeur Android", e);
                    }
                });
            } catch (Exception e) {
                if (outFile.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    outFile.delete();
                }
                mainHandler.post(() -> call.reject("Erreur de téléchargement APK: " + e.getMessage(), e));
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        });
    }

    @PluginMethod
    public void installDownloadedApk(PluginCall call) {
        Context ctx = getContext().getApplicationContext();
        File outFile = new File(ctx.getCacheDir(), UPDATE_APK_FILENAME);
        if (!outFile.exists() || outFile.length() <= 0) {
            JSObject res = new JSObject();
            res.put("started", false);
            res.put("missingFile", true);
            call.resolve(res);
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !ctx.getPackageManager().canRequestPackageInstalls()) {
            JSObject res = new JSObject();
            res.put("started", false);
            res.put("needsPermission", true);
            call.resolve(res);
            return;
        }

        mainHandler.post(() -> {
            try {
                NotificationManagerCompat.from(ctx).cancel(UPDATE_NOTIF_ID);
                Uri apkUri = FileProvider.getUriForFile(
                        ctx,
                        ctx.getPackageName() + ".fileprovider",
                        outFile
                );
                Activity activity = getActivity();
                if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) {
                    activity.startActivity(buildInstallIntent(apkUri, false));
                } else {
                    ctx.startActivity(buildInstallIntent(apkUri, true));
                }
                JSObject res = new JSObject();
                res.put("started", true);
                res.put("needsPermission", false);
                call.resolve(res);
            } catch (Exception e) {
                call.reject("Impossible d'ouvrir l'installeur Android", e);
            }
        });
    }

    @PluginMethod
    public void cleanupUpdateCache(PluginCall call) {
        Context ctx = getContext().getApplicationContext();
        NotificationManagerCompat.from(ctx).cancel(UPDATE_NOTIF_ID);
        File outFile = new File(ctx.getCacheDir(), UPDATE_APK_FILENAME);
        boolean deleted = false;
        if (outFile.exists()) {
            deleted = outFile.delete();
        }
        JSObject res = new JSObject();
        res.put("cleaned", deleted);
        call.resolve(res);
    }

    private Intent buildInstallIntent(Uri apkUri, boolean newTask) {
        Intent installIntent = new Intent(Intent.ACTION_VIEW);
        installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        installIntent.setClipData(ClipData.newRawUri("apk", apkUri));
        int flags = Intent.FLAG_GRANT_READ_URI_PERMISSION;
        if (newTask) {
            flags |= Intent.FLAG_ACTIVITY_NEW_TASK;
        }
        installIntent.addFlags(flags);
        return installIntent;
    }

    private void postUpdateReadyNotification(Context ctx, Uri apkUri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            if (nm != null && nm.getNotificationChannel(UPDATE_CHANNEL_ID) == null) {
                NotificationChannel channel = new NotificationChannel(
                        UPDATE_CHANNEL_ID,
                        "Mises à jour de l'application",
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription("Notification lorsque le nouvel APK est prêt à installer");
                nm.createNotificationChannel(channel);
            }
        }
        PendingIntent pi = PendingIntent.getActivity(
                ctx,
                UPDATE_NOTIF_ID,
                buildInstallIntent(apkUri, true),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        NotificationCompat.Builder builder = new NotificationCompat.Builder(ctx, UPDATE_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Mise à jour PPLU prête")
                .setContentText("Touchez pour installer la nouvelle version")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi);
        try {
            NotificationManagerCompat.from(ctx).notify(UPDATE_NOTIF_ID, builder.build());
        } catch (SecurityException ignored) {
            // Permission notification refusée sur Android 13+
        }
    }

    private void emitProgress(int percent, long downloadedBytes, long totalBytes) {
        JSObject payload = new JSObject();
        payload.put("percent", percent);
        payload.put("downloadedBytes", downloadedBytes);
        payload.put("totalBytes", totalBytes);
        mainHandler.post(() -> notifyListeners("downloadProgress", payload));
    }

    private static void validateUpdateUrl(URL url) throws IOException {
        String protocol = url.getProtocol();
        if (!"https".equalsIgnoreCase(protocol)) {
            throw new IOException("Protocole non sécurisé refusé: " + protocol);
        }
        String host = url.getHost();
        if (host == null) {
            throw new IOException("Hôte de téléchargement manquant");
        }
        String lowerHost = host.toLowerCase(java.util.Locale.ROOT);
        boolean allowed = lowerHost.equals("github.com")
                || lowerHost.equals("api.github.com")
                || lowerHost.equals("objects.githubusercontent.com")
                || lowerHost.equals("release-assets.githubusercontent.com")
                || lowerHost.endsWith(".githubusercontent.com");
        if (!allowed) {
            throw new IOException("Domaine de téléchargement non autorisé: " + host);
        }
    }

    private static HttpURLConnection openConnectionWithRedirects(String initialUrl) throws IOException {
        String currentUrl = initialUrl;
        for (int i = 0; i < MAX_REDIRECTS; i++) {
            URL url = new URL(currentUrl);
            validateUpdateUrl(url);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "PPLU-BasicFit-Android");

            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307
                    || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.isEmpty()) {
                    throw new IOException("Redirection invalide sans en-tête Location");
                }
                URL nextUrl = new URL(url, location);
                validateUpdateUrl(nextUrl);
                currentUrl = nextUrl.toString();
                continue;
            }
            return conn;
        }
        throw new IOException("Trop de redirections HTTP");
    }

    private static PackageInfo getPackageInfoCompat(Context ctx) throws PackageManager.NameNotFoundException {
        PackageManager pm = ctx.getPackageManager();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return pm.getPackageInfo(ctx.getPackageName(), PackageManager.PackageInfoFlags.of(0));
        }
        //noinspection deprecation
        return pm.getPackageInfo(ctx.getPackageName(), 0);
    }
}
