package com.itismob.s02.group9.mco.dormmate;

import com.itismob.s02.group9.mco.dormmate.HttpJson.ApiException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Photon - free, open-source search-as-you-type geocoder built on OpenStreetMap data (by Komoot). No key.
 * Replaces Google Places Autocomplete + Place Details + Text Search. A result already contains its
 * coordinates, so picking a suggestion needs no second request.
 * https://photon.komoot.io  /  https://github.com/komoot/photon
 *
 * The public server is "fair use" - we only search after the user pauses typing (min. 3 letters).
 */
public class PhotonApi {

    /** A place: a search suggestion, or a looked-up campus / address. */
    public static class Place {
        public final String id;            // "N123" / "W456" / "R789" (OSM type + id)
        public final String mainText;      // "De La Salle University"
        public final String secondaryText; // "Taft Avenue, Malate, Manila"
        public final double lat;
        public final double lng;

        public Place(String id, String mainText, String secondaryText, double lat, double lng) {
            this.id = id;
            this.mainText = mainText;
            this.secondaryText = secondaryText;
            this.lat = lat;
            this.lng = lng;
        }

        public String fullText() {
            return secondaryText == null || secondaryText.isEmpty() ? mainText : mainText + ", " + secondaryText;
        }
    }

    /** Results are limited to this box (lon/lat) - roughly the Philippines. Change it if the app is used elsewhere. */
    public static final double[] BOUNDS_MIN_LON_LAT_MAX_LON_LAT = {116.9, 4.5, 126.7, 21.2};

    private final HttpJson http;

    public PhotonApi(HttpJson http) {
        this.http = http;
    }

    /**
     * @param biasLat / biasLng optional: rank results near this point higher (may be null)
     * @return up to {@code limit} places, best first; empty for very short input
     */
    public List<Place> search(String query, Double biasLat, Double biasLng, int limit) throws ApiException {
        List<Place> out = new ArrayList<>();
        if (query == null || query.trim().length() < 3) return out;

        StringBuilder url = new StringBuilder(http.url("photon.komoot.io", "/api/"));
        url.append("?q=").append(HttpJson.enc(query.trim()));
        url.append("&limit=").append(limit);
        url.append("&lang=en");
        url.append("&bbox=").append(BOUNDS_MIN_LON_LAT_MAX_LON_LAT[0]).append(',')
                .append(BOUNDS_MIN_LON_LAT_MAX_LON_LAT[1]).append(',')
                .append(BOUNDS_MIN_LON_LAT_MAX_LON_LAT[2]).append(',')
                .append(BOUNDS_MIN_LON_LAT_MAX_LON_LAT[3]);
        if (biasLat != null && biasLng != null) {
            url.append("&lat=").append(biasLat).append("&lon=").append(biasLng);
        }

        JSONObject resp = http.get(url.toString());
        JSONArray features = resp.optJSONArray("features");
        if (features == null) return out;

        Set<String> seen = new HashSet<>();
        try {
            for (int i = 0; i < features.length(); i++) {
                Place p = parse(features.getJSONObject(i));
                if (p != null && seen.add(p.fullText().toLowerCase())) out.add(p);
            }
        } catch (JSONException e) {
            throw new ApiException("Unexpected search response", 0);
        }
        return out;
    }

    /** Best match for free text such as "De La Salle University" or a typed address. Null if nothing found. */
    public Place findFirst(String query, Double biasLat, Double biasLng) throws ApiException {
        List<Place> r = search(query, biasLat, biasLng, 1);
        return r.isEmpty() ? null : r.get(0);
    }

    static Place parse(JSONObject feature) {
        JSONObject geom = feature.optJSONObject("geometry");
        JSONObject props = feature.optJSONObject("properties");
        if (geom == null || props == null) return null;
        JSONArray c = geom.optJSONArray("coordinates");
        if (c == null || c.length() < 2) return null;
        double lng = c.optDouble(0, Double.NaN);   // GeoJSON order is [longitude, latitude]
        double lat = c.optDouble(1, Double.NaN);
        if (!GeoUtils.isValid(lat, lng)) return null;

        String name = props.optString("name", "");
        String street = props.optString("street", "");
        String house = props.optString("housenumber", "");
        String streetLine = (house.isEmpty() ? street : (street.isEmpty() ? house : house + " " + street)).trim();

        String main = !name.isEmpty() ? name : streetLine;
        if (main.isEmpty()) main = props.optString("city", props.optString("state", ""));
        if (main.isEmpty()) return null;

        // second line: street (when the place has its own name), then district / city / province - no country
        List<String> parts = new ArrayList<>();
        if (!name.isEmpty() && !streetLine.isEmpty()) parts.add(streetLine);
        for (String key : new String[]{"district", "locality", "city", "county", "state"}) {
            String v = props.optString(key, "");
            if (!v.isEmpty() && !v.equals(main) && !parts.contains(v)) parts.add(v);
        }
        StringBuilder sec = new StringBuilder();
        for (String p : parts) {
            if (sec.length() > 0) sec.append(", ");
            sec.append(p);
        }

        String id = props.optString("osm_type", "") + props.optString("osm_id", "");
        return new Place(id, main, sec.toString(), lat, lng);
    }
}
