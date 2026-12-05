package com.itismob.s02.group9.mco.dormmate;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;

import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.itismob.s02.group9.mco.dormmate.GeoUtils.GeoPoint;

/**
 * "Where is the user right now?" Two sources, best first:
 *  1. The phone's own location (Google Play services), if the user allowed location permission.
 *  2. A free IP-address lookup (city-level, no key) if that is not available.
 * The callback always runs on the main thread; the point is null if neither worked.
 */
public final class LocationHelper {

    public interface Callback {
        /** @param precise true = real device location, false = approximate (IP-based) */
        void onLocation(GeoPoint point, boolean precise);
    }

    private LocationHelper() { }

    public static boolean hasPermission(Context ctx) {
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("MissingPermission") // checked by hasPermission() just above
    public static void locate(Context ctx, Callback callback) {
        final Context app = ctx.getApplicationContext();
        if (!hasPermission(app)) {
            approximate(app, callback);
            return;
        }
        FusedLocationProviderClient fused = LocationServices.getFusedLocationProviderClient(app);
        fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, new CancellationTokenSource().getToken())
                .addOnSuccessListener(loc -> {
                    if (loc != null) deliver(callback, loc);
                    else approximate(app, callback);
                })
                .addOnFailureListener(e -> approximate(app, callback));
    }

    private static void deliver(Callback callback, Location loc) {
        Async.main(() -> callback.onLocation(new GeoPoint(loc.getLatitude(), loc.getLongitude()), true));
    }

    private static void approximate(Context app, Callback callback) {
        Async.io(() -> {
            GeoPoint p = null;
            try {
                p = OpenApis.ipLocation().approximateLocation();
            } catch (HttpJson.ApiException ignored) { }
            final GeoPoint result = p;
            Async.main(() -> callback.onLocation(result, false));
        });
    }
}
