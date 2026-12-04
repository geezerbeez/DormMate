package com.itismob.s02.group9.mco.dormmate;

import com.itismob.s02.group9.mco.dormmate.GoogleApiClient.ApiException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Google Places API (New) - Web Service.
 *  - autocomplete: search-as-you-type for locations / universities
 *  - getPlace / searchText: turn a place id or a text address into coordinates
 *  - searchNearby: landmarks around a dorm
 * https://developers.google.com/maps/documentation/places/web-service/overview
 */
public class PlacesApi {

    /** Results are limited to this country. Change it if the app is used elsewhere. */
    public static final String REGION_CODE = "ph";

    public static class PlaceSuggestion {
        public final String placeId;
        public final String mainText;
        public final String secondaryText;

        public PlaceSuggestion(String placeId, String mainText, String secondaryText) {
            this.placeId = placeId;
            this.mainText = mainText;
            this.secondaryText = secondaryText;
        }

        public String fullText() {
            return secondaryText == null || secondaryText.isEmpty() ? mainText : mainText + ", " + secondaryText;
        }
    }

    public static class PlaceInfo {
        public final String placeId;
        public final String name;
        public final String address;
        public final double lat;
        public final double lng;

        public PlaceInfo(String placeId, String name, String address, double lat, double lng) {
            this.placeId = placeId;
            this.name = name;
            this.address = address;
            this.lat = lat;
            this.lng = lng;
        }
    }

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

    private static final String[] TRANSIT_TYPES = {
            "light_rail_station", "subway_station", "train_station", "transit_station", "bus_station"};
    private static final String[] OTHER_TYPES = {
            "restaurant", "fast_food_restaurant", "cafe", "convenience_store",
            "supermarket", "pharmacy", "shopping_mall"};

    private final GoogleApiClient api;

    public PlacesApi(GoogleApiClient api) {
        this.api = api;
    }

    // ---- autocomplete ------------------------------------------------------------------

    /**
     * @param sessionToken one random string per "typing session" - Google bills a whole session as one request
     * @param biasLat / biasLng optional: prefer results near this point (may be null)
     */
    public List<PlaceSuggestion> autocomplete(String input, String sessionToken,
                                              Double biasLat, Double biasLng) throws ApiException {
        List<PlaceSuggestion> out = new ArrayList<>();
        if (input == null || input.trim().length() < 2) return out;
        try {
            JSONObject body = new JSONObject();
            body.put("input", input.trim());
            body.put("languageCode", "en");
            body.put("includedRegionCodes", new JSONArray().put(REGION_CODE));
            if (sessionToken != null) body.put("sessionToken", sessionToken);
            if (biasLat != null && biasLng != null) {
                body.put("locationBias", new JSONObject().put("circle", new JSONObject()
                        .put("center", latLng(biasLat, biasLng))
                        .put("radius", 30000.0)));
            }

            JSONObject resp = api.post(api.url(GoogleApiClient.HOST_PLACES, "/v1/places:autocomplete"),
                    body, null, false);

            JSONArray suggestions = resp.optJSONArray("suggestions");
            if (suggestions == null) return out;
            for (int i = 0; i < suggestions.length(); i++) {
                JSONObject pp = suggestions.getJSONObject(i).optJSONObject("placePrediction");
                if (pp == null) continue; // "queryPrediction" entries are not places
                String placeId = pp.optString("placeId", "");
                if (placeId.isEmpty()) continue;
                String main = "";
                String secondary = "";
                JSONObject sf = pp.optJSONObject("structuredFormat");
                if (sf != null) {
                    main = text(sf.optJSONObject("mainText"));
                    secondary = text(sf.optJSONObject("secondaryText"));
                }
                if (main.isEmpty()) main = text(pp.optJSONObject("text"));
                out.add(new PlaceSuggestion(placeId, main, secondary));
            }
            return out;
        } catch (JSONException e) {
            throw new ApiException("Unexpected autocomplete response", 0);
        }
    }

    // ---- place details / text search ---------------------------------------------------

    /** Coordinates + address for a place id picked from autocomplete. */
    public PlaceInfo getPlace(String placeId, String sessionToken) throws ApiException {
        try {
            String url = api.url(GoogleApiClient.HOST_PLACES,
                    "/v1/places/" + URLEncoder.encode(placeId, "UTF-8"));
            if (sessionToken != null) url += "?sessionToken=" + URLEncoder.encode(sessionToken, "UTF-8");
            JSONObject resp = api.get(url, "id,displayName,formattedAddress,location");
            return parsePlace(resp);
        } catch (UnsupportedEncodingException e) {
            throw new ApiException("Bad place id", 0);
        }
    }

    /** First match for free text such as "De La Salle University" or a typed address. Null if nothing found. */
    public PlaceInfo searchText(String query, Double biasLat, Double biasLng) throws ApiException {
        try {
            JSONObject body = new JSONObject();
            body.put("textQuery", query);
            body.put("regionCode", REGION_CODE.toUpperCase());
            body.put("maxResultCount", 1);
            if (biasLat != null && biasLng != null) {
                body.put("locationBias", new JSONObject().put("circle", new JSONObject()
                        .put("center", latLng(biasLat, biasLng))
                        .put("radius", 30000.0)));
            }
            JSONObject resp = api.post(api.url(GoogleApiClient.HOST_PLACES, "/v1/places:searchText"), body,
                    "places.id,places.displayName,places.formattedAddress,places.location", false);
            JSONArray places = resp.optJSONArray("places");
            if (places == null || places.length() == 0) return null;
            return parsePlace(places.getJSONObject(0));
        } catch (JSONException e) {
            throw new ApiException("Unexpected search response", 0);
        }
    }

    // ---- nearby ------------------------------------------------------------------------

    /**
     * Up to 8 useful landmarks within radiusM of a dorm: nearest transit stations first,
     * then food / shops / pharmacies, each group sorted by distance.
     */
    public List<NearbySpot> searchNearby(double lat, double lng, int radiusM) throws ApiException {
        List<NearbySpot> transit = nearbyOfTypes(lat, lng, radiusM, TRANSIT_TYPES, 6);
        List<NearbySpot> others = nearbyOfTypes(lat, lng, radiusM, OTHER_TYPES, 12);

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

    private List<NearbySpot> nearbyOfTypes(double lat, double lng, int radiusM, String[] types,
                                           int max) throws ApiException {
        List<NearbySpot> out = new ArrayList<>();
        try {
            JSONArray includedTypes = new JSONArray();
            for (String t : types) includedTypes.put(t);

            JSONObject body = new JSONObject();
            body.put("includedTypes", includedTypes);
            body.put("maxResultCount", max);
            body.put("rankPreference", "DISTANCE");
            body.put("locationRestriction", new JSONObject().put("circle", new JSONObject()
                    .put("center", latLng(lat, lng))
                    .put("radius", (double) radiusM)));

            JSONObject resp = api.post(api.url(GoogleApiClient.HOST_PLACES, "/v1/places:searchNearby"), body,
                    "places.id,places.displayName,places.location,places.primaryType,places.types", false);

            JSONArray places = resp.optJSONArray("places");
            if (places == null) return out;
            for (int i = 0; i < places.length(); i++) {
                JSONObject p = places.getJSONObject(i);
                JSONObject loc = p.optJSONObject("location");
                String name = text(p.optJSONObject("displayName"));
                if (loc == null || name.isEmpty()) continue;
                double pLat = loc.optDouble("latitude", Double.NaN);
                double pLng = loc.optDouble("longitude", Double.NaN);
                if (!GeoUtils.isValid(pLat, pLng)) continue;
                int dist = (int) Math.round(GeoUtils.distanceMeters(lat, lng, pLat, pLng));
                if (dist > radiusM) continue;
                out.add(new NearbySpot(name, categoryOf(p), pLat, pLng, dist));
            }
            Collections.sort(out, new Comparator<NearbySpot>() {
                @Override public int compare(NearbySpot a, NearbySpot b) {
                    return Integer.compare(a.distanceM, b.distanceM);
                }
            });
            return out;
        } catch (JSONException e) {
            throw new ApiException("Unexpected nearby-search response", 0);
        }
    }

    // ---- helpers -----------------------------------------------------------------------

    static String categoryOf(JSONObject place) {
        List<String> types = new ArrayList<>();
        String primary = place.optString("primaryType", "");
        if (!primary.isEmpty()) types.add(primary);
        JSONArray arr = place.optJSONArray("types");
        if (arr != null) for (int i = 0; i < arr.length(); i++) types.add(arr.optString(i));
        for (String t : types) {
            switch (t) {
                case "light_rail_station": case "subway_station": case "train_station":
                case "transit_station": case "bus_station":
                    return "transit";
                case "restaurant": case "fast_food_restaurant": case "cafe":
                    return "food";
                case "convenience_store": case "supermarket": case "shopping_mall":
                    return "shop";
                case "pharmacy":
                    return "health";
                default:
                    break;
            }
        }
        return "other";
    }

    private static PlaceInfo parsePlace(JSONObject p) throws ApiException {
        JSONObject loc = p.optJSONObject("location");
        if (loc == null) throw new ApiException("Place has no coordinates", 0);
        double lat = loc.optDouble("latitude", Double.NaN);
        double lng = loc.optDouble("longitude", Double.NaN);
        if (!GeoUtils.isValid(lat, lng)) throw new ApiException("Place has invalid coordinates", 0);
        return new PlaceInfo(p.optString("id", ""), text(p.optJSONObject("displayName")),
                p.optString("formattedAddress", ""), lat, lng);
    }

    private static JSONObject latLng(double lat, double lng) throws JSONException {
        return new JSONObject().put("latitude", lat).put("longitude", lng);
    }

    private static String text(JSONObject o) {
        return o == null ? "" : o.optString("text", "");
    }
}
