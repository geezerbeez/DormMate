package com.itismob.s02.group9.mco.dormmate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Small, Android-free helpers: distances, time estimates, text formatting, polyline decoding. */
public final class GeoUtils {

    private GeoUtils() { }

    /** A latitude / longitude pair. */
    public static final class GeoPoint {
        public final double lat;
        public final double lng;

        public GeoPoint(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
        }
    }

    /** Travel modes shown in the app (OSRM routes WALK and DRIVE; TRANSIT is estimated). */
    public enum Mode { WALK, TRANSIT, DRIVE }

    // ---- distance ----------------------------------------------------------------------

    /** Straight-line (great-circle) distance in metres. Free, no API call. */
    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        final double r = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * r * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    public static boolean isValid(double lat, double lng) {
        return !Double.isNaN(lat) && !Double.isNaN(lng)
                && lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180
                && !(lat == 0 && lng == 0);
    }

    // ---- text --------------------------------------------------------------------------

    /** "250 m" or "1.2 km". */
    public static String formatDistance(double meters) {
        if (meters < 1000) return Math.round(meters / 10.0) * 10 + " m";
        return String.format(Locale.US, "%.1f km", meters / 1000.0);
    }

    /** "5 min" / "1 hr 5 min". */
    public static String formatDuration(int seconds) {
        int mins = Math.max(1, (int) Math.round(seconds / 60.0));
        if (mins < 60) return mins + " min";
        int h = mins / 60;
        int m = mins % 60;
        return m == 0 ? h + " hr" : h + " hr " + m + " min";
    }

    /** "3 minutes walk (250 m)" - the wording used in the Spots-near-the-location list. */
    public static String walkingLabel(int meters) {
        int mins = Math.max(1, (int) Math.round(meters / 80.0)); // ~4.8 km/h
        return mins + (mins == 1 ? " minute" : " minutes") + " walk (" + formatDistance(meters) + ")";
    }

    // ---- estimates (used when OSRM has no route, and always for TRANSIT) ----------------------

    /** Rough travel time from a straight-line distance. Always shown with a "~" so it is not mistaken for a real route. */
    public static int estimateSeconds(double straightLineMeters, Mode mode) {
        double routeMeters = straightLineMeters * 1.3; // streets are never straight
        double metresPerSecond;
        double extraSeconds = 0;
        switch (mode) {
            case WALK:
                metresPerSecond = 1.33;           // ~4.8 km/h
                break;
            case DRIVE:
                metresPerSecond = 4.2;            // ~15 km/h in city traffic
                extraSeconds = 120;
                break;
            default:                              // TRANSIT
                metresPerSecond = 3.3;            // ~12 km/h incl. stops
                extraSeconds = 420;               // waiting + walking to the stop
                break;
        }
        return (int) Math.round(routeMeters / metresPerSecond + extraSeconds);
    }

    // ---- encoded polyline --------------------------------------------------------------

    /** Decodes an encoded polyline (precision 5, the format OSRM returns) into points. */
    public static List<GeoPoint> decodePolyline(String encoded) {
        List<GeoPoint> points = new ArrayList<>();
        if (encoded == null) return points;
        int index = 0, lat = 0, lng = 0;
        int len = encoded.length();
        while (index < len) {
            int result = 0, shift = 0, b;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20 && index < len);
            lat += ((result & 1) != 0) ? ~(result >> 1) : (result >> 1);

            result = 0;
            shift = 0;
            do {
                b = encoded.charAt(index++) - 63;
                result |= (b & 0x1f) << shift;
                shift += 5;
            } while (b >= 0x20 && index < len);
            lng += ((result & 1) != 0) ? ~(result >> 1) : (result >> 1);

            points.add(new GeoPoint(lat / 1e5, lng / 1e5));
        }
        return points;
    }
}
