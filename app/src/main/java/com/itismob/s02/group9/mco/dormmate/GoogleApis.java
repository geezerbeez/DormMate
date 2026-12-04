package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Bundle;

import java.security.MessageDigest;

/**
 * One place to get the Google API clients. The API key is read from the manifest
 * (meta-data com.google.android.geo.API_KEY), which Gradle fills in from local.properties -
 * so the key never ends up in source control. See MAPS_SETUP.md.
 */
public final class GoogleApis {

    public static final String META_KEY = "com.google.android.geo.API_KEY";

    private static GoogleApiClient client;

    private GoogleApis() { }

    public static synchronized GoogleApiClient client(Context ctx) {
        if (client == null) {
            Context app = ctx.getApplicationContext();
            client = new GoogleApiClient(readKey(app), app.getPackageName(), certSha1(app));
        }
        return client;
    }

    /** False when MAPS_API_KEY is missing from local.properties - the app then falls back to saved / estimated data. */
    public static boolean isConfigured(Context ctx) {
        return client(ctx).isConfigured();
    }

    public static PlacesApi places(Context ctx) { return new PlacesApi(client(ctx)); }
    public static RoutesApi routes(Context ctx) { return new RoutesApi(client(ctx)); }
    public static GeolocationApi geolocation(Context ctx) { return new GeolocationApi(client(ctx)); }

    private static String readKey(Context app) {
        try {
            ApplicationInfo ai = app.getPackageManager()
                    .getApplicationInfo(app.getPackageName(), PackageManager.GET_META_DATA);
            Bundle md = ai.metaData;
            String key = md == null ? null : md.getString(META_KEY);
            return key == null ? "" : key.trim();
        } catch (PackageManager.NameNotFoundException e) {
            return "";
        }
    }

    /** SHA-1 of the app's signing certificate (hex, no colons) - sent to Google for Android-restricted keys. */
    @SuppressWarnings("deprecation")
    private static String certSha1(Context app) {
        try {
            PackageManager pm = app.getPackageManager();
            Signature[] sigs;
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pi = pm.getPackageInfo(app.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
                sigs = pi.signingInfo == null ? null : pi.signingInfo.getApkContentsSigners();
            } else {
                PackageInfo pi = pm.getPackageInfo(app.getPackageName(), PackageManager.GET_SIGNATURES);
                sigs = pi.signatures;
            }
            if (sigs == null || sigs.length == 0) return null;
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(sigs[0].toByteArray());
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) sb.append(String.format("%02X", b));
            return sb.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
