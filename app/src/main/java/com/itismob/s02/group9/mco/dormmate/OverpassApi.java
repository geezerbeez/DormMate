package com.itismob.s02.group9.mco.dormmate;

import com.itismob.s02.group9.mco.dormmate.HttpJson.ApiException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Overpass API - free, read-only query service for the OpenStreetMap database. No key.
 * Replaces Google Places "nearby search": stations, food, shops and pharmacies around a dorm.
 * https://overpass-api.de  /  https://wiki.openstreetmap.org/wiki/Overpass_API
 *
 * Fair use: each dorm is queried once and cached for 30 days (see DormGeoService).
 */
public class OverpassApi {

    public static class NearbySpot {
        public final String name;
        /** transit | food | shop | health | other */
        public final String category;
        public final double lat;
        public final double lng;
        public final int distanceM;

        public NearbySpot(String name, String category, double lat, double lng, int distanceM) {
            this.name = name;
            this.category = category;
            this.lat = lat;
            this.lng = lng;
            this.distanceM = distanceM;
        }
    }

    /** Public Overpass servers; the second is tried if the first is busy or down. */
    private static final String[] HOSTS = {"overpass-api.de", "overpass.kumi.systems"};

    private final HttpJson http;

    public OverpassApi(HttpJson http) {
        this.http = http;
    }

    /** Up to 8 useful landmarks within radiusM: nearest transit stations first (max 3), then food / shops / pharmacies. */
    public List<NearbySpot> nearby(double lat, double lng, int radiusM) throws ApiException {
        String query = buildQuery(lat, lng, radiusM);
        ApiException last = null;
        JSONObject resp = null;
        for (String host : HOSTS) {
            try {
                resp = http.postForm(http.url(host, "/api/interpreter"), "data=" + HttpJson.enc(query));
                break;
            } catch (ApiException e) {
                last = e;   // try the next server
            }
        }
        if (resp == null) throw last != null ? last : new ApiException("Overpass unavailable", 0);
        return parse(resp, lat, lng, radiusM);
    }

    static String buildQuery(double lat, double lng, int radiusM) {
        String around = String.format(Locale.US, "(around:%d,%.6f,%.6f)", radiusM, lat, lng);
        return "[out:json][timeout:20];("
                + "nwr" + around + "[\"railway\"~\"^(station|halt|tram_stop)$\"][\"name\"];"
                + "nwr" + around + "[\"public_transport\"=\"station\"][\"name\"];"
                + "nwr" + around + "[\"amenity\"~\"^(bus_station|restaurant|fast_food|cafe|pharmacy)$\"][\"name\"];"
                + "nwr" + around + "[\"shop\"~\"^(convenience|supermarket|mall|department_store)$\"][\"name\"];"
                + ");out center 250;";
    }

    static List<NearbySpot> parse(JSONObject resp, double lat, double lng, int radiusM) throws ApiException {
        List<NearbySpot> transit = new ArrayList<>();
        List<NearbySpot> others = new ArrayList<>();
        JSONArray elements = resp.optJSONArray("elements");
        if (elements == null) return new ArrayList<>();
        try {
            for (int i = 0; i < elements.length(); i++) {
                JSONObject el = elements.getJSONObject(i);
                JSONObject tags = el.optJSONObject("tags");
                if (tags == null) continue;
                String name = tags.optString("name", "").trim();
                if (name.isEmpty()) continue;

                double pLat, pLng;
                if (el.has("lat") && el.has("lon")) {                    // node
                    pLat = el.optDouble("lat", Double.NaN);
                    pLng = el.optDouble("lon", Double.NaN);
                } else {                                                 // way / relation: "out center"
                    JSONObject c = el.optJSONObject("center");
                    if (c == null) continue;
                    pLat = c.optDouble("lat", Double.NaN);
                    pLng = c.optDouble("lon", Double.NaN);
                }
                if (!GeoUtils.isValid(pLat, pLng)) continue;
                int dist = (int) Math.round(GeoUtils.distanceMeters(lat, lng, pLat, pLng));
                if (dist > radiusM) continue;

                String category = categoryOf(tags);
                String shown = name;
                String network = tags.optString("network", "");
                if (category.equals("transit") && !network.isEmpty() && !name.toLowerCase().contains(network.toLowerCase())) {
                    shown = name + " (" + network + ")";   // "Vito Cruz (LRT-1)"
                }
                NearbySpot s = new NearbySpot(shown, category, pLat, pLng, dist);
                (category.equals("transit") ? transit : others).add(s);
            }
        } catch (JSONException e) {
            throw new ApiException("Unexpected Overpass response", 0);
        }

        Comparator<NearbySpot> byDistance = new Comparator<NearbySpot>() {
            @Override public int compare(NearbySpot a, NearbySpot b) { return Integer.compare(a.distanceM, b.distanceM); }
        };
        Collections.sort(transit, byDistance);
        Collections.sort(others, byDistance);

        Set<String> seen = new HashSet<>();
        List<NearbySpot> result = new ArrayList<>();
        for (NearbySpot s : transit) {
            if (result.size() >= 3) break;
            if (seen.add(s.name.toLowerCase())) result.add(s);
        }
        for (NearbySpot s : others) {
            if (result.size() >= 8) break;
            if (seen.add(s.name.toLowerCase())) result.add(s);
        }
        return result;
    }

    static String categoryOf(JSONObject tags) {
        String railway = tags.optString("railway", "");
        if (railway.equals("station") || railway.equals("halt") || railway.equals("tram_stop")
                || tags.optString("public_transport", "").equals("station")
                || tags.optString("amenity", "").equals("bus_station")) return "transit";
        switch (tags.optString("amenity", "")) {
            case "restaurant": case "fast_food": case "cafe": return "food";
            case "pharmacy": return "health";
            default: break;
        }
        switch (tags.optString("shop", "")) {
            case "convenience": case "supermarket": case "mall": case "department_store": return "shop";
            default: return "other";
        }
    }
}
