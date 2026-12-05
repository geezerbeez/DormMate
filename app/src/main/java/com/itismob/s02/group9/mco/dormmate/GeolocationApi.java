package com.itismob.s02.group9.mco.dormmate;

import com.itismob.s02.group9.mco.dormmate.GeoUtils.GeoPoint;
import com.itismob.s02.group9.mco.dormmate.GoogleApiClient.ApiException;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * Google Geolocation API: an approximate position when the phone's own GPS / location permission
 * is not available. With only an API key (no cell-tower / Wi-Fi data) Google locates the device by
 * its IP address, so expect city-level accuracy - fine for "show dorms near me".
 * https://developers.google.com/maps/documentation/geolocation/overview
 */
public class GeolocationApi {

    private final GoogleApiClient api;

    public GeolocationApi(GoogleApiClient api) {
        this.api = api;
    }

    public GeoPoint approximateLocation() throws ApiException {
        try {
            JSONObject body = new JSONObject().put("considerIp", true);
            // This endpoint takes the key as ?key=... rather than the X-Goog-Api-Key header.
            JSONObject resp = api.post(api.url(GoogleApiClient.HOST_GOOGLEAPIS, "/geolocation/v1/geolocate"),
                    body, null, true);
            JSONObject loc = resp.optJSONObject("location");
            if (loc == null) throw new ApiException("No location in response", 0);
            double lat = loc.optDouble("lat", Double.NaN);
            double lng = loc.optDouble("lng", Double.NaN);
            if (!GeoUtils.isValid(lat, lng)) throw new ApiException("Invalid location in response", 0);
            return new GeoPoint(lat, lng);
        } catch (JSONException e) {
            throw new ApiException("Unexpected geolocation response", 0);
        }
    }
}
