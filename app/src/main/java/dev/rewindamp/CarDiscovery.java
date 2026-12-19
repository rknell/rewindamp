package dev.rewindamp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.service.media.MediaBrowserService;

/** Local package checks only. The host controls its own launcher list. */
final class CarDiscovery {
    private static final String HOST = "com.google.android.projection.gearhead";

    static boolean visible(Context context, int flags) {
        Intent query = new Intent(MediaBrowserService.SERVICE_INTERFACE)
                .setPackage(context.getPackageName());
        var matches = context.getPackageManager().queryIntentServices(query, flags);
        if (matches.size() != 1) return false;
        var service = matches.get(0).serviceInfo;
        return service.exported && AutoPlaybackService.class.getName().equals(service.name);
    }

    static void show(Activity activity) {
        String host;
        try {
            var info = activity.getPackageManager().getPackageInfo(HOST, 0);
            host = info.versionName + (info.applicationInfo.enabled ? "" : " (disabled)");
        } catch (PackageManager.NameNotFoundException e) {
            host = "unavailable";
        }
        String message = "Mixarr " + BuildConfig.VERSION_NAME + "\nAndroid " + Build.VERSION.RELEASE
                + "\nAndroid Auto " + host
                + "\n\nMedia service lookup — " + result(visible(activity, 0))
                + "\nDefault lookup — " + result(visible(activity, PackageManager.MATCH_DEFAULT_ONLY))
                + "\n\nThese checks use Android’s app registry. Android Auto decides which apps appear in the car.";
        new AlertDialog.Builder(activity).setTitle("Android Auto").setMessage(message)
                .setPositiveButton("Close", null).show();
    }

    private static String result(boolean found) {
        return found ? "found" : "missing";
    }
}
