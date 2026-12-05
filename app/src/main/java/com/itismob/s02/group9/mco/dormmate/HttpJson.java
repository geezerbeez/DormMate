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
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Minimal HTTPS + JSON client used by the free OpenStreetMap-based services (Photon, Overpass, OSRM, IP lookup).
 * None of them needs an API key or billing. They DO ask every client to identify itself with a User-Agent,
 * so every request carries one.
 *
 * Blocking: ALWAYS call from a background thread (see Async.io). No Android classes, so it is unit-testable on a plain JVM.
 */
public class HttpJson {

    /** Anything that goes wrong talking to a service (no internet, rate limit, server error, bad answer). */
    public static class ApiException extends Exception {
        public final int httpStatus;

        public ApiException(String message, int httpStatus) {
            super(message);
            this.httpStatus = httpStatus;
        }
    }

    /**
     * Public OSM services require an identifying User-Agent (generic ones get blocked).
     * If you publish the app, add a contact e-mail here.
     */
    public static final String USER_AGENT =
            "DormMate/1.0 (com.itismob.s02.group9.mco.dormmate; DLSU ITISMOB course project)";

    private static final int CONNECT_TIMEOUT_MS = 8000;

    private final String rootOverride;   // tests only: send every request to this base URL
    private final int readTimeoutMs;

    public HttpJson() {
        this(null, 15000);
    }

    public HttpJson(String rootOverride, int readTimeoutMs) {
        this.rootOverride = rootOverride;
        this.readTimeoutMs = readTimeoutMs;
    }

    /** "https://host" + path, or rootOverride + path in tests. */
    public String url(String host, String path) {
        return rootOverride != null ? rootOverride + path : "https://" + host + path;
    }

    public static String enc(String s) {
        try {
            return URLEncoder.encode(s, "UTF-8");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);   // UTF-8 always exists
        }
    }

    public JSONObject get(String url) throws ApiException {
        return execute("GET", url, null);
    }

    /** POST an application/x-www-form-urlencoded body, e.g. "data=" + enc(query) (what Overpass expects). */
    public JSONObject postForm(String url, String formBody) throws ApiException {
        return execute("POST", url, formBody);
    }

    private JSONObject execute(String method, String url, String formBody) throws ApiException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(readTimeoutMs);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept", "application/json");

            if (formBody != null) {
                byte[] bytes = formBody.getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
                conn.setFixedLengthStreamingMode(bytes.length);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(bytes);
                }
            }

            int status = conn.getResponseCode();
            InputStream stream = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = stream == null ? "" : readAll(stream);

            if (status == 429) throw new ApiException("Too many requests - the free service is rate limiting us", 429);
            if (status >= 400) throw new ApiException("HTTP " + status, status);
            return text.trim().isEmpty() ? new JSONObject() : new JSONObject(text);
        } catch (JSONException e) {
            throw new ApiException("Unexpected response from the service", 0);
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
}
