package com.itismob.s02.group9.mco.dormmate;

import com.itismob.s02.group9.mco.dormmate.GeoUtils.Mode;
import com.itismob.s02.group9.mco.dormmate.HttpJson.ApiException;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

/**
 * OSRM routing on OpenStreetMap roads - free, no key. Replaces the Google Routes API for walking and driving.
 * Uses the OSM community servers at routing.openstreetmap.de (separate "foot" and "car" profiles);
 * driving falls back to the OSRM project demo server.
 *
 * Limits to be aware of (and to tell the user about):
 *  - there is NO public-transport routing in OSRM, so TRANSIT is not supported here (callers estimate it);
 *  - driving times are free-flow: they do not include traffic.
 */
public class OsrmApi {

    public static class Route {
        public final int durationSec;
        public final int distanceM;
        /** Encoded polyline (precision 5) - decode with GeoUtils.decodePolyline. */
        public final String polyline;

        public Route(int durationSec, int distanceM, String polyline) {
            this.durationSec = durationSec;
            this.distanceM = distanceM;
            this.polyline = polyline == null ? "" : polyline;
        }
    }

    private final HttpJson http;

    public OsrmApi(HttpJson http) {
        this.http = http;
    }

    public static boolean supports(Mode mode) {
        return mode == Mode.WALK || mode == Mode.DRIVE;
    }

    /** @return the route, or null when there is none (or the mode is unsupported) */
    public Route route(double fromLat, double fromLng, double toLat, double toLng, Mode mode) throws ApiException {
        if (!supports(mode)) return null;

        // OSRM wants "longitude,latitude" pairs. The path always says "driving"; the server picks the profile from its name.
        String coords = String.format(Locale.US, "%.6f,%.6f;%.6f,%.6f", fromLng, fromLat, toLng, toLat);
        String query = "?overview=full&geometries=polyline&steps=false&alternatives=false";
        String profile = mode == Mode.WALK ? "/routed-foot" : "/routed-car";

        try {
            return parse(http.get(http.url("routing.openstreetmap.de", profile + "/route/v1/driving/" + coords + query)));
        } catch (ApiException e) {
            if (mode != Mode.DRIVE) throw e;
            // demo server: car only
            return parse(http.get(http.url("router.project-osrm.org", "/route/v1/driving/" + coords + query)));
        }
    }

    static Route parse(JSONObject resp) {
        if (!"Ok".equals(resp.optString("code", ""))) return null;   // "NoRoute", "InvalidQuery", ...
        JSONArray routes = resp.optJSONArray("routes");
        if (routes == null || routes.length() == 0) return null;
        JSONObject r = routes.optJSONObject(0);
        if (r == null) return null;
        double duration = r.optDouble("duration", Double.NaN);
        if (Double.isNaN(duration)) return null;
        return new Route((int) Math.round(duration), (int) Math.round(r.optDouble("distance", 0)),
                r.optString("geometry", ""));
    }
}
