package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

public class InquiryDao {
    public static final String CALL = "CALL";
    public static final String EMAIL = "EMAIL";

    private final DatabaseHelper helper;

    public InquiryDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    // channel must be CALL or EMAIL
    public long addInquiry(long dormId, long userId, String channel) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_DORM_ID, dormId);
        values.put(DatabaseHelper.COL_USER_ID, userId);
        values.put(DatabaseHelper.COL_CHANNEL, channel);
        values.put(DatabaseHelper.COL_INITIATED_AT, System.currentTimeMillis());

        SQLiteDatabase db = helper.getWritableDatabase();
        return db.insertOrThrow(DatabaseHelper.TABLE_DORM_INQUIRIES, null, values);
    }

    public int countForDorm(long dormId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return (int) DatabaseUtils.queryNumEntries(db, DatabaseHelper.TABLE_DORM_INQUIRIES,
                "dorm_id = ?", new String[]{String.valueOf(dormId)});
    }

    // Who contacted this dorm, newest first (for the landlord).
    public Cursor listForDorm(long dormId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = "SELECT i.channel, i.initiated_at, "
                + "u.id AS user_id, u.first_name, u.last_name, u.phone "
                + "FROM dorm_inquiries i "
                + "JOIN users u ON u.id = i.user_id "
                + "WHERE i.dorm_id = ? "
                + "ORDER BY i.initiated_at DESC";
        return db.rawQuery(sql, new String[]{String.valueOf(dormId)});
    }

}
