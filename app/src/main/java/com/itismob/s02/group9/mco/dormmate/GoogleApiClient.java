package com.itismob.s02.group9.mco.dormmate;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Minimal HTTPS + JSON client shared by the Places, Routes and Geolocation APIs.
 * Blocking: ALWAYS call it from a background thread (see Async.io).
 * Contains no Android classes so it can be unit-tested on a plain JVM.
 */
public class GoogleApiClient {

    /** Anything that goes wrong talking to Google (no key, no network, quota, bad request...). */
    public static class ApiException extends Exception {
        public final int httpStatus;

        public ApiException(String message, int httpStatus) {
            super(message);
            this.httpStatus = httpStatus;
        }
    }

    public static final String HOST_PLACES = "places.googleapis.com";
    public static final String HOST_ROUTES = "routes.googleapis.com";
    public static final String HOST_GOOGLEAPIS = "www.googleapis.com";

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 12000;

    private final String apiKey;
    private final String androidPackage;   // optional - needed only if the key is restricted to the Android app
    private final String androidCertSha1;  // optional
    private final String rootOverride;     // tests only: send every request to this base URL instead

    public GoogleApiClient(String apiKey, String androidPackage, String androidCertSha1) {
        this(apiKey, androidPackage, androidCertSha1, null);
    }

    public GoogleApiClient(String apiKey, String androidPackage, String androidCertSha1, String rootOverride) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.androidPackage = androidPackage;
        this.androidCertSha1 = androidCertSha1;
        this.rootOverride = rootOverride;
    }

    public boolean isConfigured() {
        return !apiKey.isEmpty();
    }

    public String url(String host, String path) {
        return rootOverride != null ? rootOverride + path : "https://" + host + path;
    }

    public JSONObject post(String url, JSONObject body, String fieldMask, boolean keyInQuery) throws ApiException {
        return execute("POST", url, body, fieldMask, keyInQuery);
    }

    public JSONObject get(String url, String fieldMask) throws ApiException {
        return execute("GET", url, null, fieldMask, false);
    }

    private JSONObject execute(String method, String url, JSONObject body, String fieldMask,
                               boolean keyInQuery) throws ApiException {
        if (!isConfigured()) {
            throw new ApiException("No Google API key configured (see MAPS_SETUP.md)", -1);
        }
        HttpURLConnection conn = null;
        try {
            String fullUrl = keyInQuery
                    ? url + (url.contains("?") ? "&" : "?") + "key=" + java.net.URLEncoder.encode(apiKey, "UTF-8")
                    : url;
            conn = (HttpURLConnection) new URL(fullUrl).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("Accept", "application/json");
            if (!keyInQuery) conn.setRequestProperty("X-Goog-Api-Key", apiKey);
            if (fieldMask != null) conn.setRequestProperty("X-Goog-FieldMask", fieldMask);
            // These two headers are what Google checks when the key is restricted to "Android apps".
            if (androidPackage != null) conn.setRequestProperty("X-Android-Package", androidPackage);
            if (androidCertSha1 != null) conn.setRequestProperty("X-Android-Cert", androidCertSha1);

            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                conn.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
            }

            int status = conn.getResponseCode();
            InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = stream == null ? "" : readAll(stream);

            if (status >= 400) {
                throw new ApiException(errorMessage(text, status), status);
            }
            return text.trim().isEmpty() ? new JSONObject() : new JSONObject(text);
        } catch (JSONException e) {
            throw new ApiException("Unexpected response from Google", 0);
        } catch (IOException e) {
            throw new ApiException("Network error: " + e.getMessage(), 0);
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readAll(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }

    /** Google errors look like {"error":{"code":403,"message":"...","status":"PERMISSION_DENIED"}}. */
    private static String errorMessage(String text, int status) {
        try {
            JSONObject err = new JSONObject(text).optJSONObject("error");
            if (err != null) {
                String msg = err.optString("message", "");
                String st = err.optString("status", "");
                if (!msg.isEmpty()) return (st.isEmpty() ? "" : st + ": ") + msg;
            }
        } catch (JSONException ignored) { }
        return "HTTP " + status;
    }
}
