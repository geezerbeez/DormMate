package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class UsersDao {

    private final DatabaseHelper helper;

    public UsersDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    public Cursor findById(long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_USERS, null,
                "id = ?", new String[]{String.valueOf(userId)},
                null, null, null);
    }

    public Cursor findByFirebaseUid(String firebaseUid) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_USERS, null,
                "firebase_uid = ?", new String[]{firebaseUid},
                null, null, null);
    }

    public long insertLandlord(ContentValues landlord) {
        ContentValues values = new ContentValues(landlord);
        values.put(DatabaseHelper.COL_ROLE, "LANDLORD");

        SQLiteDatabase db = helper.getWritableDatabase();
        return db.insertOrThrow(DatabaseHelper.TABLE_USERS, null, values);
    }

    // Returns how many rows were changed (0 = user not found).
    public int updateUser(long userId, ContentValues changes) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(DatabaseHelper.TABLE_USERS, changes,
                "id = ?", new String[]{String.valueOf(userId)});
    }

    public int deleteUser(long userId) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.delete(DatabaseHelper.TABLE_USERS,
                "id = ?", new String[]{String.valueOf(userId)});
    }

    // Returns users.id for this firebase uid, creating a STUDENT row the first time.
    // Lets the mock roommates ("user_002", ...) and the logged-in user have real ids.
    public long getOrCreateByFirebaseUid(String firebaseUid, String firstName, String lastName) {
        SQLiteDatabase db = helper.getWritableDatabase();
        Cursor cursor = db.query(DatabaseHelper.TABLE_USERS, new String[]{"id"},
                "firebase_uid = ?", new String[]{firebaseUid}, null, null, null);
        try {
            if (cursor.moveToFirst()) {
                return cursor.getLong(0);
            }
        } finally {
            cursor.close();
        }

        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_FIREBASE_UID, firebaseUid);
        values.put(DatabaseHelper.COL_ROLE, "STUDENT");
        values.put(DatabaseHelper.COL_FIRST_NAME, firstName);
        values.put(DatabaseHelper.COL_LAST_NAME, lastName);
        return db.insertOrThrow(DatabaseHelper.TABLE_USERS, null, values);
    }
}
