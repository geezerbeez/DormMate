package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;


import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class DormDao {
    private final DatabaseHelper helper;

    public DormDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    //ADDING A DORM
    // Saves the listing and its lists together (all or nothing)
    // Any of the three lists can be null if there is nothing to save
    public long insertDorm(ContentValues dorm, List<String> photoKeys,
                           List<String> amenities, List<String> rules) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            long dormId = db.insertOrThrow(DatabaseHelper.TABLE_DORM_LISTINGS, null, dorm);

            savePhotos(db, dormId, photoKeys);
            saveAmenities(db, dormId, amenities);
            saveRules(db, dormId, rules);

            db.setTransactionSuccessful();
            return dormId;
        } finally {
            db.endTransaction();
        }
    }

    //FINDING A DORM
    public Cursor findById(long dormId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_DORM_LISTINGS, null,
                "id = ?", new String[]{String.valueOf(dormId)},
                null, null, null);
    }


    // FOR LANDLORDS
    public Cursor listByOwner(long ownerId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_DORM_LISTINGS, null,
                "owner_id = ?", new String[]{String.valueOf(ownerId)},
                null, null, "id DESC");
    }

    // For the Explore screen. Hidden listings never show up.
    // Pass null / 0 for any filter you do not want to use.
    public Cursor searchDorms(String searchText, String roomType, int maxPrice) {
        SQLiteDatabase db = helper.getReadableDatabase();

        String where = "availability_override <> 'HIDDEN'";
        List<String> args = new ArrayList<>();

        if (searchText != null && !searchText.trim().isEmpty()) {
            where += " AND (name LIKE ? OR address LIKE ?)";
            args.add("%" + searchText.trim() + "%");
            args.add("%" + searchText.trim() + "%");
        }
        if (roomType != null) {
            where += " AND room_type = ?";
            args.add(roomType);
        }
        if (maxPrice > 0) {
            where += " AND monthly_price <= ?";
            args.add(String.valueOf(maxPrice));
        }

        return db.query(DatabaseHelper.TABLE_DORM_LISTINGS, null,
                where, args.toArray(new String[0]),
                null, null, "monthly_price");
    }

    public Cursor listPhotos(long dormId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_DORM_PHOTOS, null,
                "dorm_id = ?", new String[]{String.valueOf(dormId)},
                null, null, "position");
    }

    public Cursor listAmenities(long dormId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_DORM_AMENITIES, null,
                "dorm_id = ?", new String[]{String.valueOf(dormId)},
                null, null, "amenity_name");
    }

    public Cursor listRules(long dormId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_DORM_RULES, null,
                "dorm_id = ?", new String[]{String.valueOf(dormId)},
                null, null, "position");
    }

    //UPDATING

    // Edit screen: changes the listing, and replaces each list that is NOT null.
    // Returns false if the dorm does not exist or belongs to someone else.
    public boolean updateDorm(long dormId, long ownerId, ContentValues changes,
                              List<String> photoKeys, List<String> amenities, List<String> rules) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            int updated = db.update(DatabaseHelper.TABLE_DORM_LISTINGS, changes,
                    "id = ? AND owner_id = ?",
                    new String[]{String.valueOf(dormId), String.valueOf(ownerId)});
            if (updated == 0) {
                return false;
            }

            if (photoKeys != null) {
                savePhotos(db, dormId, photoKeys);
            }
            if (amenities != null) {
                saveAmenities(db, dormId, amenities);
            }
            if (rules != null) {
                saveRules(db, dormId, rules);
            }

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    public boolean updatePrice(long dormId, long ownerId, int newPrice) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_MONTHLY_PRICE, newPrice);
        return updateListingColumns(dormId, ownerId, values);
    }

    // status must be 'OPEN', 'FULL' or 'HIDDEN'
    public boolean updateAvailability(long dormId, long ownerId, String status) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_AVAILABILITY_OVERRIDE, status);
        return updateListingColumns(dormId, ownerId, values);
    }

    // Must be between 0 and total_slots (the table checks this)
    public boolean updateAvailableSlots(long dormId, long ownerId, int availableSlots) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_AVAILABLE_SLOTS, availableSlots);
        return updateListingColumns(dormId, ownerId, values);
    }

    // ---------- delete ----------

    // Photos, amenities and rules are deleted automatically (ON DELETE CASCADE).
    public boolean deleteDorm(long dormId, long ownerId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        int deleted = db.delete(DatabaseHelper.TABLE_DORM_LISTINGS,
                "id = ? AND owner_id = ?",
                new String[]{String.valueOf(dormId), String.valueOf(ownerId)});
        return deleted > 0;
    }



    private boolean updateListingColumns(long dormId, long ownerId, ContentValues values) {
        SQLiteDatabase db = helper.getWritableDatabase();
        int updated = db.update(DatabaseHelper.TABLE_DORM_LISTINGS, values,
                "id = ? AND owner_id = ?",
                new String[]{String.valueOf(dormId), String.valueOf(ownerId)});
        return updated > 0;
    }

    // Each save method deletes the old rows first, then inserts the new list.
    // Call them inside a transaction.

    private void savePhotos(SQLiteDatabase db, long dormId, List<String> photoKeys) {
        db.delete(DatabaseHelper.TABLE_DORM_PHOTOS, "dorm_id = ?", new String[]{String.valueOf(dormId)});
        if (photoKeys == null) {
            return;
        }
        for (int i = 0; i < photoKeys.size(); i++) {
            ContentValues values = new ContentValues();
            values.put(DatabaseHelper.COL_DORM_ID, dormId);
            values.put(DatabaseHelper.COL_POSITION, i);
            values.put(DatabaseHelper.COL_IMAGE_KEY, photoKeys.get(i));
            db.insertOrThrow(DatabaseHelper.TABLE_DORM_PHOTOS, null, values);
        }
    }

    private void saveRules(SQLiteDatabase db, long dormId, List<String> rules) {
        db.delete(DatabaseHelper.TABLE_DORM_RULES, "dorm_id = ?", new String[]{String.valueOf(dormId)});
        if (rules == null) {
            return;
        }
        for (int i = 0; i < rules.size(); i++) {
            ContentValues values = new ContentValues();
            values.put(DatabaseHelper.COL_DORM_ID, dormId);
            values.put(DatabaseHelper.COL_POSITION, i);
            values.put(DatabaseHelper.COL_RULE_TEXT, rules.get(i));
            db.insertOrThrow(DatabaseHelper.TABLE_DORM_RULES, null, values);
        }
    }

    private void saveAmenities(SQLiteDatabase db, long dormId, List<String> amenities) {
        db.delete(DatabaseHelper.TABLE_DORM_AMENITIES, "dorm_id = ?", new String[]{String.valueOf(dormId)});
        if (amenities == null) {
            return;
        }
        for (String name : amenities) {
            ContentValues values = new ContentValues();
            values.put(DatabaseHelper.COL_DORM_ID, dormId);
            values.put(DatabaseHelper.COL_AMENITY_NAME, name);
            db.insertWithOnConflict(DatabaseHelper.TABLE_DORM_AMENITIES, null, values,
                    SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    // ---------------------------------------------------------------------------------
    // Added for the Explore screen (filters, saved-only, amenities) and the map
    // ---------------------------------------------------------------------------------

    /**
     * Explore search. Hidden listings never show up. Full ones are listed last.
     * Pass null for text / roomType, 0 / Integer.MAX_VALUE for open price ends, an empty list for no
     * amenity filter, and savedByUserId = 0 to include every dorm (not just that user's saved ones).
     */
    public Cursor searchListings(String searchText, String roomType, int minPrice, int maxPrice,
                                 List<String> amenities, long savedByUserId) {
        SQLiteDatabase db = helper.getReadableDatabase();

        List<String> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT d.* FROM dorms_listings d ");
        if (savedByUserId > 0) {
            sql.append("JOIN saved_dorms s ON s.dorm_id = d.id AND s.user_id = ? ");
            args.add(String.valueOf(savedByUserId));
        }
        sql.append("WHERE d.availability_override <> 'HIDDEN' AND d.monthly_price BETWEEN ? AND ? ");
        args.add(String.valueOf(minPrice));
        args.add(String.valueOf(maxPrice));

        if (searchText != null && !searchText.trim().isEmpty()) {
            sql.append("AND (d.name LIKE ? ESCAPE '\\' OR d.address LIKE ? ESCAPE '\\') ");
            String like = "%" + escapeLike(searchText.trim()) + "%";
            args.add(like);
            args.add(like);
        }
        if (roomType != null) {
            sql.append("AND d.room_type = ? ");
            args.add(roomType);
        }
        if (amenities != null) {
            for (String a : amenities) {
                sql.append("AND EXISTS (SELECT 1 FROM dorm_amenities am WHERE am.dorm_id = d.id "
                        + "AND am.amenity_name = ? COLLATE NOCASE) ");
                args.add(a);
            }
        }
        sql.append("ORDER BY (d.availability_override = 'FULL' OR d.available_slots = 0), d.monthly_price, d.id");
        return db.rawQuery(sql.toString(), args.toArray(new String[0]));
    }

    /** One row per dorm: (dorm_id, image_key) for its first photo. */
    public Cursor listCoverPhotos(Collection<Long> dormIds) {
        SQLiteDatabase db = helper.getReadableDatabase();
        if (dormIds.isEmpty()) {
            return db.rawQuery("SELECT dorm_id, image_key FROM dorm_photos WHERE 0", null);
        }
        StringBuilder in = new StringBuilder();
        List<String> args = new ArrayList<>();
        for (Long id : dormIds) {
            if (in.length() > 0) in.append(',');
            in.append('?');
            args.add(String.valueOf(id));
        }
        return db.rawQuery("SELECT dorm_id, image_key FROM dorm_photos WHERE position = 0 AND dorm_id IN ("
                + in + ")", args.toArray(new String[0]));
    }

    /** Sets the map position of a listing. Returns false if it does not exist / is not this owner's. */
    public boolean updateLocation(long dormId, long ownerId, Double lat, Double lng, String placeId) {
        ContentValues values = new ContentValues();
        if (lat == null || lng == null) {
            values.putNull(DatabaseHelper.COL_LATITUDE);
            values.putNull(DatabaseHelper.COL_LONGITUDE);
        } else {
            values.put(DatabaseHelper.COL_LATITUDE, lat);
            values.put(DatabaseHelper.COL_LONGITUDE, lng);
        }
        if (placeId == null) values.putNull(DatabaseHelper.COL_PLACE_ID);
        else values.put(DatabaseHelper.COL_PLACE_ID, placeId);
        return updateListingColumns(dormId, ownerId, values);
    }

    /** Same as updateLocation but without the owner check - for the background job that geocodes a saved listing. */
    public boolean setLocationInternal(long dormId, double lat, double lng) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_LATITUDE, lat);
        values.put(DatabaseHelper.COL_LONGITUDE, lng);
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(DatabaseHelper.TABLE_DORM_LISTINGS, values, "id = ?",
                new String[]{String.valueOf(dormId)}) > 0;
    }

    public int countAll() {
        SQLiteDatabase db = helper.getReadableDatabase();
        return (int) android.database.DatabaseUtils.queryNumEntries(db, DatabaseHelper.TABLE_DORM_LISTINGS);
    }

    private static String escapeLike(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

}
