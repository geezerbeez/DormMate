package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Cache for data that comes from the free map services (Photon / Overpass / OSRM). Saving it means a dorm's landmarks and
 * commute times are fetched once and then work offline, and the free public servers see very little traffic from us.
 * Tables: place_cache, dorm_nearby_spots, dorm_commutes (all created in DatabaseHelper v2).
 */
public class DormGeoDao {

    /** A place we looked up by name (e.g. a student's university). */
    public static class CachedPlace {
        public final String name;
        public final String address;
        public final String placeId;
        public final double lat;
        public final double lng;
        public final long fetchedAt;

        public CachedPlace(String name, String address, String placeId, double lat, double lng, long fetchedAt) {
            this.name = name;
            this.address = address;
            this.placeId = placeId;
            this.lat = lat;
            this.lng = lng;
            this.fetchedAt = fetchedAt;
        }
    }

    private final DatabaseHelper helper;

    public DormGeoDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    // ---- place_cache -------------------------------------------------------------------

    public CachedPlace findPlace(String queryKey) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_PLACE_CACHE, null, "query_key = ?",
                new String[]{queryKey}, null, null, null)) {
            if (!c.moveToFirst()) return null;
            return new CachedPlace(
                    c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_NAME)),
                    c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ADDRESS)),
                    c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_PLACE_ID)),
                    c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_LATITUDE)),
                    c.getDouble(c.getColumnIndexOrThrow(DatabaseHelper.COL_LONGITUDE)),
                    c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_FETCHED_AT)));
        }
    }

    public void savePlace(String queryKey, String name, String address, String placeId, double lat, double lng) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_QUERY_KEY, queryKey);
        v.put(DatabaseHelper.COL_NAME, name);
        v.put(DatabaseHelper.COL_ADDRESS, address);
        v.put(DatabaseHelper.COL_PLACE_ID, placeId);
        v.put(DatabaseHelper.COL_LATITUDE, lat);
        v.put(DatabaseHelper.COL_LONGITUDE, lng);
        v.put(DatabaseHelper.COL_FETCHED_AT, System.currentTimeMillis());
        helper.getWritableDatabase().insertWithOnConflict(DatabaseHelper.TABLE_PLACE_CACHE, null, v,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    // ---- dorm_nearby_spots -------------------------------------------------------------

    public List<Dorm.Spot> listSpots(long dormId) {
        List<Dorm.Spot> out = new ArrayList<>();
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_DORM_NEARBY_SPOTS, null, "dorm_id = ?",
                new String[]{String.valueOf(dormId)}, null, null, "position")) {
            while (c.moveToNext()) {
                int latCol = c.getColumnIndexOrThrow(DatabaseHelper.COL_LATITUDE);
                int lngCol = c.getColumnIndexOrThrow(DatabaseHelper.COL_LONGITUDE);
                out.add(new Dorm.Spot(
                        c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_NAME)),
                        c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_CATEGORY)),
                        c.isNull(latCol) ? Double.NaN : c.getDouble(latCol),
                        c.isNull(lngCol) ? Double.NaN : c.getDouble(lngCol),
                        c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_DISTANCE_M))));
            }
        }
        return out;
    }

    /** When the spots were last fetched from Overpass (0 = never / demo data). */
    public long spotsFetchedAt(long dormId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.rawQuery("SELECT MAX(fetched_at) FROM dorm_nearby_spots WHERE dorm_id = ?",
                new String[]{String.valueOf(dormId)})) {
            return c.moveToFirst() && !c.isNull(0) ? c.getLong(0) : 0;
        }
    }

    public void replaceSpots(long dormId, List<Dorm.Spot> spots, long fetchedAt) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(DatabaseHelper.TABLE_DORM_NEARBY_SPOTS, "dorm_id = ?", new String[]{String.valueOf(dormId)});
            for (int i = 0; i < spots.size(); i++) {
                Dorm.Spot s = spots.get(i);
                ContentValues v = new ContentValues();
                v.put(DatabaseHelper.COL_DORM_ID, dormId);
                v.put(DatabaseHelper.COL_POSITION, i);
                v.put(DatabaseHelper.COL_NAME, s.name);
                v.put(DatabaseHelper.COL_CATEGORY, s.category);
                if (Double.isNaN(s.lat) || Double.isNaN(s.lng)) {
                    v.putNull(DatabaseHelper.COL_LATITUDE);
                    v.putNull(DatabaseHelper.COL_LONGITUDE);
                } else {
                    v.put(DatabaseHelper.COL_LATITUDE, s.lat);
                    v.put(DatabaseHelper.COL_LONGITUDE, s.lng);
                }
                v.put(DatabaseHelper.COL_DISTANCE_M, s.distanceM);
                v.put(DatabaseHelper.COL_FETCHED_AT, fetchedAt);
                db.insertOrThrow(DatabaseHelper.TABLE_DORM_NEARBY_SPOTS, null, v);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    // ---- dorm_commutes -----------------------------------------------------------------

    /** Cached commutes to one campus, newer than maxAgeMs. Modes with no fresh row are missing from the map. */
    public Map<GeoUtils.Mode, Dorm.Commute> listCommutes(long dormId, String campusKey, long maxAgeMs) {
        Map<GeoUtils.Mode, Dorm.Commute> out = new EnumMap<>(GeoUtils.Mode.class);
        long oldest = System.currentTimeMillis() - maxAgeMs;
        SQLiteDatabase db = helper.getReadableDatabase();
        try (Cursor c = db.query(DatabaseHelper.TABLE_DORM_COMMUTES, null,
                "dorm_id = ? AND campus_key = ? AND fetched_at >= ?",
                new String[]{String.valueOf(dormId), campusKey, String.valueOf(oldest)},
                null, null, null)) {
            while (c.moveToNext()) {
                GeoUtils.Mode mode = GeoUtils.Mode.valueOf(
                        c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_MODE)));
                out.put(mode, new Dorm.Commute(
                        c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_DURATION_S)),
                        c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_DISTANCE_M)),
                        c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_POLYLINE)),
                        false));
            }
        }
        return out;
    }

    public void saveCommute(long dormId, String campusKey, GeoUtils.Mode mode, Dorm.Commute commute) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_DORM_ID, dormId);
        v.put(DatabaseHelper.COL_CAMPUS_KEY, campusKey);
        v.put(DatabaseHelper.COL_MODE, mode.name());
        v.put(DatabaseHelper.COL_DURATION_S, commute.durationSec);
        v.put(DatabaseHelper.COL_DISTANCE_M, commute.distanceM);
        v.put(DatabaseHelper.COL_POLYLINE, commute.polyline);
        v.put(DatabaseHelper.COL_FETCHED_AT, System.currentTimeMillis());
        helper.getWritableDatabase().insertWithOnConflict(DatabaseHelper.TABLE_DORM_COMMUTES, null, v,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    /** Forget everything fetched for a dorm - call when its position changes. */
    public void clearForDorm(long dormId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        String[] arg = {String.valueOf(dormId)};
        db.delete(DatabaseHelper.TABLE_DORM_NEARBY_SPOTS, "dorm_id = ?", arg);
        db.delete(DatabaseHelper.TABLE_DORM_COMMUTES, "dorm_id = ?", arg);
    }
}
