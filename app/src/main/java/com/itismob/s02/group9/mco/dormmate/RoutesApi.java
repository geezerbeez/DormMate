package com.itismob.s02.group9.mco.dormmate;

import com.itismob.s02.group9.mco.dormmate.GeoUtils.Mode;
import com.itismob.s02.group9.mco.dormmate.GoogleApiClient.ApiException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Google Routes API - computeRoutes: travel time, distance and the line to draw on the map.
 * https://developers.google.com/maps/documentation/routes
 */
public class RoutesApi {

    public static class Route {
        public final int durationSec;
        public final int distanceM;
        /** Google encoded polyline - decode with GeoUtils.decodePolyline. May be empty. */
        public final String polyline;

        public Route(int durationSec, int distanceM, String polyline) {
            this.durationSec = durationSec;
            this.distanceM = distanceM;
            this.polyline = polyline == null ? "" : polyline;
        }
    }

    private final GoogleApiClient api;

    public RoutesApi(GoogleApiClient api) {
        this.api = api;
    }

    /** @return the best route, or null when Google finds none (e.g. no transit line between the two points) */
    public Route computeRoute(double fromLat, double fromLng, double toLat, double toLng,
                              Mode mode) throws ApiException {
        try {
            JSONObject body = new JSONObject();
            body.put("origin", waypoint(fromLat, fromLng));
            body.put("destination", waypoint(toLat, toLng));
            body.put("travelMode", mode.name());
            // Traffic-aware routing is only valid for DRIVE.
            if (mode == Mode.DRIVE) body.put("routingPreference", "TRAFFIC_AWARE");
            body.put("languageCode", "en-US");
            body.put("units", "METRIC");

            JSONObject resp = api.post(api.url(GoogleApiClient.HOST_ROUTES, "/directions/v2:computeRoutes"), body,
                    "routes.duration,routes.distanceMeters,routes.polyline.encodedPolyline", false);

            JSONArray routes = resp.optJSONArray("routes");
            if (routes == null || routes.length() == 0) return null;
            JSONObject r = routes.getJSONObject(0);

            int seconds = parseSeconds(r.optString("duration", ""));
            if (seconds < 0) return null;
            JSONObject poly = r.optJSONObject("polyline");
            return new Route(seconds, r.optInt("distanceMeters", 0),
                    poly == null ? "" : poly.optString("encodedPolyline", ""));
        } catch (JSONException e) {
            throw new ApiException("Unexpected route response", 0);
        }
    }

    /** Routes API durations are strings such as "523s" or "523.4s". Returns -1 if unreadable. */
    static int parseSeconds(String duration) {
        if (duration == null) return -1;
        String d = duration.trim();
        if (d.endsWith("s")) d = d.substring(0, d.length() - 1);
        try {
            return (int) Math.round(Double.parseDouble(d));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static JSONObject waypoint(double lat, double lng) throws JSONException {
        return new JSONObject().put("location", new JSONObject().put("latLng",
                new JSONObject().put("latitude", lat).put("longitude", lng)));
    }
}
