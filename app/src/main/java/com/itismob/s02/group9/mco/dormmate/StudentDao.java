package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class StudentDao {
    private final DatabaseHelper helper;
    public StudentDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    // Creates the user row and the profile row together.
    public long insertStudent(ContentValues user, ContentValues profile) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues userValues = new ContentValues(user);
            userValues.put(DatabaseHelper.COL_ROLE, "STUDENT");
            long userId = db.insertOrThrow(DatabaseHelper.TABLE_USERS, null, userValues);

            ContentValues profileValues = new ContentValues(profile);
            profileValues.put(DatabaseHelper.COL_USER_ID, userId);
            db.insertOrThrow(DatabaseHelper.TABLE_STUDENT_PROFILES, null, profileValues);

            db.setTransactionSuccessful();
            return userId;
        } finally {
            db.endTransaction();
        }
    }

    // User columns + profile columns in one row (used after login).
    public Cursor findByFirebaseUid(String firebaseUid) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = "SELECT u.*, p.* "
                + "FROM users u "
                + "JOIN student_profiles p ON p.user_id = u.id "
                + "WHERE u.firebase_uid = ?";
        return db.rawQuery(sql, new String[]{firebaseUid});
    }

    // Same as above
    public Cursor findById(long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = "SELECT u.*, p.* "
                + "FROM users u "
                + "JOIN student_profiles p ON p.user_id = u.id "
                + "WHERE u.id = ?";
        return db.rawQuery(sql, new String[]{String.valueOf(userId)});
    }

    public int updateProfile(long userId, ContentValues changes) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(DatabaseHelper.TABLE_STUDENT_PROFILES, changes,
                "user_id = ?", new String[]{String.valueOf(userId)});
    }

}
