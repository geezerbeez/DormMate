package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.util.Log;

import com.itismob.s02.group9.mco.dormmate.GeoUtils.Mode;
import com.itismob.s02.group9.mco.dormmate.GoogleApiClient.ApiException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Glue between the Google APIs and the SQLite cache. Pattern everywhere: use the cached value if it is
 * fresh, otherwise ask Google, save the answer, and fall back to a clearly-marked estimate if Google
 * is unreachable (no key, no internet, quota...). Methods marked BLOCKING must run off the main thread
 * (see Async.io).
 */
public final class DormGeoService {

    private static final String TAG = "DormGeoService";

    private static final long COMMUTE_TTL_MS = 7L * 24 * 60 * 60 * 1000;   // transit schedules change
    private static final long SPOTS_TTL_MS = 30L * 24 * 60 * 60 * 1000;
    public static final int NEARBY_RADIUS_M = 800;                           // ~10 minutes on foot

    /** Where "commute to campus" and "km to campus" are measured to. */
    public static final class Campus {
        public final String name;
        public final String key;   // cache key
        public final double lat;
        public final double lng;
        public final boolean isDefault;

        Campus(String name, String key, double lat, double lng, boolean isDefault) {
            this.name = name;
            this.key = key;
            this.lat = lat;
            this.lng = lng;
            this.isDefault = isDefault;
        }
    }

    /** Used when the student has no university on their profile, or Google cannot find it. */
    public static final Campus DEFAULT_CAMPUS =
            new Campus("De La Salle University", "campus:default", 14.5648, 120.9932, true);

    private static final Set<String> RESOLVING = new HashSet<>();

    private DormGeoService() { }

    // ---- campus ------------------------------------------------------------------------

    /**
     * NON-blocking: the student's campus if we already know its position, else the default campus
     * (and a background lookup starts, so the next call has the real one).
     */
    public static Campus campusNow(Context ctx) {
        final Context app = ctx.getApplicationContext();
        final String name = Session.universityName(app);
        if (name == null) return DEFAULT_CAMPUS;

        String key = campusKey(name);
        DormGeoDao.CachedPlace cached = new DormGeoDao(app).findPlace(key);
        if (cached != null) return new Campus(name, key, cached.lat, cached.lng, false);

        if (GoogleApis.isConfigured(app)) {
            synchronized (RESOLVING) {
                if (!RESOLVING.add(key)) return DEFAULT_CAMPUS;
            }
            Async.io(() -> {
                try {
                    resolveCampus(app);
                } finally {
                    synchronized (RESOLVING) { RESOLVING.remove(key); }
                }
            });
        }
        return DEFAULT_CAMPUS;
    }

    /** BLOCKING: looks the student's university up with the Places API (once; then cached). */
    public static Campus resolveCampus(Context ctx) {
        Context app = ctx.getApplicationContext();
        String name = Session.universityName(app);
        if (name == null) return DEFAULT_CAMPUS;

        String key = campusKey(name);
        DormGeoDao dao = new DormGeoDao(app);
        DormGeoDao.CachedPlace cached = dao.findPlace(key);
        if (cached != null) return new Campus(name, key, cached.lat, cached.lng, false);

        try {
            PlacesApi.PlaceInfo p = GoogleApis.places(app).searchText(
                    name, DEFAULT_CAMPUS.lat, DEFAULT_CAMPUS.lng);
            if (p != null) {
                dao.savePlace(key, name, p.address, p.placeId, p.lat, p.lng);
                return new Campus(name, key, p.lat, p.lng, false);
            }
        } catch (ApiException e) {
            Log.w(TAG, "Could not look up campus '" + name + "': " + e.getMessage());
        }
        return DEFAULT_CAMPUS;
    }

    private static String campusKey(String universityName) {
        return "campus:" + universityName.trim().toLowerCase(Locale.ROOT);
    }

    // ---- geocoding (owner side) --------------------------------------------------------

    /** BLOCKING: coordinates for a typed address, or null. Used when the owner did not pick an autocomplete suggestion. */
    public static PlacesApi.PlaceInfo geocodeAddress(Context ctx, String address) {
        try {
            return GoogleApis.places(ctx).searchText(address, DEFAULT_CAMPUS.lat, DEFAULT_CAMPUS.lng);
        } catch (ApiException e) {
            Log.w(TAG, "Could not geocode address: " + e.getMessage());
            return null;
        }
    }

    // ---- nearby landmarks --------------------------------------------------------------

    /**
     * BLOCKING: landmarks around the dorm. Fresh cache -> cache; otherwise Places API -> saved;
     * if Google fails -> whatever is saved (possibly the demo data), possibly empty.
     */
    public static List<Dorm.Spot> loadNearbySpots(Context ctx, Dorm dorm) {
        Context app = ctx.getApplicationContext();
        DormGeoDao dao = new DormGeoDao(app);
        List<Dorm.Spot> saved = dao.listSpots(dorm.getId());

        boolean fresh = !saved.isEmpty()
                && dao.spotsFetchedAt(dorm.getId()) > System.currentTimeMillis() - SPOTS_TTL_MS;
        if (fresh || !dorm.hasLocation() || !GoogleApis.isConfigured(app)) return saved;

        try {
            List<PlacesApi.NearbySpot> found = GoogleApis.places(app)
                    .searchNearby(dorm.getLatitude(), dorm.getLongitude(), NEARBY_RADIUS_M);
            if (found.isEmpty()) return saved;
            List<Dorm.Spot> spots = new ArrayList<>();
            for (PlacesApi.NearbySpot s : found) {
                spots.add(new Dorm.Spot(s.name, s.category, s.lat, s.lng, s.distanceM));
            }
            dao.replaceSpots(dorm.getId(), spots, System.currentTimeMillis());
            return spots;
        } catch (ApiException e) {
            Log.w(TAG, "Nearby search failed: " + e.getMessage());
            return saved;
        }
    }

    // ---- commute -----------------------------------------------------------------------

    public interface CommuteListener {
        /** Called once per mode, from the background thread, as soon as that mode is known. */
        void onCommute(Mode mode, Dorm.Commute commute);
    }

    /**
     * BLOCKING: walk / transit / drive from the dorm to the campus. Uses the cache, then the Routes API;
     * if that fails the result is a rough estimate (Commute.estimated = true).
     * A "no route" answer is cached too (as 0 seconds) so we do not pay to ask again.
     */
    public static void loadCommutes(Context ctx, Dorm dorm, Campus campus, CommuteListener listener) {
        if (!dorm.hasLocation()) return;
        Context app = ctx.getApplicationContext();
        DormGeoDao dao = new DormGeoDao(app);
        Map<Mode, Dorm.Commute> cached = dao.listCommutes(dorm.getId(), campus.key, COMMUTE_TTL_MS);
        double straight = GeoUtils.distanceMeters(dorm.getLatitude(), dorm.getLongitude(), campus.lat, campus.lng);
        boolean canCallApi = GoogleApis.isConfigured(app);

        for (Mode mode : Mode.values()) {
            Dorm.Commute c = cached.get(mode);

            if (c == null && canCallApi) {
                try {
                    RoutesApi.Route r = GoogleApis.routes(app).computeRoute(
                            dorm.getLatitude(), dorm.getLongitude(), campus.lat, campus.lng, mode);
                    c = r == null ? new Dorm.Commute(0, 0, "", false)
                            : new Dorm.Commute(r.durationSec, r.distanceM, r.polyline, false);
                    dao.saveCommute(dorm.getId(), campus.key, mode, c);
                } catch (ApiException e) {
                    Log.w(TAG, "Route " + mode + " failed: " + e.getMessage());
                    c = null;
                }
            }
            if (c == null || c.durationSec == 0) {   // none found / Google failed / cached "no route"
                c = new Dorm.Commute(GeoUtils.estimateSeconds(straight, mode), (int) Math.round(straight * 1.3), "", true);
            }
            dorm.setCommute(mode, c);
            if (listener != null) listener.onCommute(mode, c);
        }
    }
}
