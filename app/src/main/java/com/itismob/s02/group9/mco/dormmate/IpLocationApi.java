package com.itismob.s02.group9.mco.dormmate;

import com.itismob.s02.group9.mco.dormmate.GeoUtils.GeoPoint;
import com.itismob.s02.group9.mco.dormmate.HttpJson.ApiException;

import org.json.JSONObject;

/**
 * Approximate "where am I" from the device's IP address (city-level), used only when the phone's own
 * location is unavailable (permission denied / location off). Replaces the Google Geolocation API.
 * Two free, key-less services; the second is tried if the first fails.
 */
public class IpLocationApi {

    private final HttpJson http;

    public IpLocationApi(HttpJson http) {
        this.http = http;
    }

    public GeoPoint approximateLocation() throws ApiException {
        ApiException last = null;
        try {
            // {"latitude":"14.6","longitude":"121.0",...}  (numbers as strings)
            JSONObject r = http.get(http.url("get.geojs.io", "/v1/ip/geo.json"));
            GeoPoint p = point(r.optString("latitude", ""), r.optString("longitude", ""));
            if (p != null) return p;
        } catch (ApiException e) {
            last = e;
        }
        try {
            // {"success":true,"latitude":14.6,"longitude":121.0,...}
            JSONObject r = http.get(http.url("ipwho.is", "/"));
            if (r.optBoolean("success", true)) {
                GeoPoint p = point(r.optString("latitude", ""), r.optString("longitude", ""));
                if (p != null) return p;
            }
        } catch (ApiException e) {
            last = e;
        }
        throw last != null ? last : new ApiException("Could not determine location", 0);
    }

    private static GeoPoint point(String lat, String lng) {
        try {
            double a = Double.parseDouble(lat);
            double b = Double.parseDouble(lng);
            return GeoUtils.isValid(a, b) ? new GeoPoint(a, b) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
