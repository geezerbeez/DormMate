package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

public class SavedDormDao {
    private final DatabaseHelper helper;

    public SavedDormDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    // Saving the same dorm twice is fine, nothing happens the second time.
    public void saveDorm(long userId, long dormId) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_USER_ID, userId);
        values.put(DatabaseHelper.COL_DORM_ID, dormId);

        SQLiteDatabase db = helper.getWritableDatabase();
        db.insertWithOnConflict(DatabaseHelper.TABLE_SAVED_DORMS, null, values,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    public void unsaveDorm(long userId, long dormId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.delete(DatabaseHelper.TABLE_SAVED_DORMS,
                "user_id = ? AND dorm_id = ?",
                new String[]{String.valueOf(userId), String.valueOf(dormId)});
    }

    public boolean isSaved(long userId, long dormId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        long count = DatabaseUtils.queryNumEntries(db, DatabaseHelper.TABLE_SAVED_DORMS,
                "user_id = ? AND dorm_id = ?",
                new String[]{String.valueOf(userId), String.valueOf(dormId)});
        return count > 0;
    }

    // Full dorm rows for the "Saved" list.
    public Cursor listSavedDorms(long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = "SELECT d.* "
                + "FROM dorms_listings d "
                + "JOIN saved_dorms s ON s.dorm_id = d.id "
                + "WHERE s.user_id = ? AND d.availability_override <> 'HIDDEN' "
                + "ORDER BY d.name";
        return db.rawQuery(sql, new String[]{String.valueOf(userId)});
    }

    // Just the dorm ids this user saved (used to put the filled heart on Explore cards).
    public Cursor listSavedIds(long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.rawQuery("SELECT dorm_id FROM saved_dorms WHERE user_id = ?",
                new String[]{String.valueOf(userId)});
    }
}
