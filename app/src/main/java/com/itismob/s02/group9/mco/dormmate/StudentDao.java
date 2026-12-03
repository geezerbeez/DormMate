package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class StudentDao {
    private final DatabaseHelper helper;
    private final UsersDao users;

    public StudentDao(Context ctx) {
        this(new DatabaseHelper(ctx));
    }

    public StudentDao(DatabaseHelper helper) {
        this.helper = helper;
        this.users = new UsersDao(helper);
    }

    public long insertStudent(ContentValues user, ContentValues profile) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            long userId = users.insertWithRole(user, "STUDENT");

            ContentValues studentProfile = new ContentValues(profile);
            studentProfile.put(DatabaseHelper.COL_USER_ID, userId);
            db.insertOrThrow(DatabaseHelper.TABLE_STUDENT_PROFILES, null, studentProfile);
            db.setTransactionSuccessful();
            return userId;
        } finally {
            db.endTransaction();
        }
    }

    public Cursor findByFirebaseUid(String firebaseUid) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.rawQuery(
                "SELECT u.*, p.* FROM " + DatabaseHelper.TABLE_USERS + " u JOIN " + DatabaseHelper.TABLE_STUDENT_PROFILES
                        + " p ON p.user_id = u.id WHERE u.firebase_uid = ?",
                new String[]{firebaseUid});
    }

    public Cursor findProfile(long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_STUDENT_PROFILES, null,
                DatabaseHelper.COL_USER_ID + " = ?", new String[]{String.valueOf(userId)}, null, null, null);
    }

    public int updateProfile(long userId, ContentValues changes) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(DatabaseHelper.TABLE_STUDENT_PROFILES, changes,
                DatabaseHelper.COL_USER_ID + " = ?", new String[]{String.valueOf(userId)});
    }

    public int updateAccount(long userId, ContentValues changes) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(DatabaseHelper.TABLE_USERS, changes,
                DatabaseHelper.COL_ID + " = ? AND " + DatabaseHelper.COL_ROLE + " = 'STUDENT'", new String[]{String.valueOf(userId)});
    }

    public long insertInterest(String category, String name) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_CATEGORY_NAME, category);
        values.put(DatabaseHelper.COL_NAME, name);
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.insertOrThrow(DatabaseHelper.TABLE_INTERESTS, null, values);
    }

    public Cursor listInterests() {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_INTERESTS, null, null, null, null,
                null, DatabaseHelper.COL_CATEGORY_NAME + ", " + DatabaseHelper.COL_NAME);
    }

    public Cursor listStudentInterests(long studentId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.rawQuery(
                "SELECT i.* FROM " + DatabaseHelper.TABLE_INTERESTS + " i JOIN " + DatabaseHelper.TABLE_STUDENT_INTERESTS
                        + " si ON si.interest_id = i.id WHERE si.student_id = ?"
                        + " ORDER BY i.category_name, i.name",
                new String[]{String.valueOf(studentId)});
    }

    public void replaceStudentInterests(long studentId, Iterable<Long> interestIds) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(DatabaseHelper.TABLE_STUDENT_INTERESTS, DatabaseHelper.COL_STUDENT_ID + " = ?",
                    new String[]{String.valueOf(studentId)});
            for (Long interestId : interestIds) {
                ContentValues values = new ContentValues();
                values.put(DatabaseHelper.COL_STUDENT_ID, studentId);
                values.put(DatabaseHelper.COL_INTEREST_ID, interestId);
                db.insertOrThrow(DatabaseHelper.TABLE_STUDENT_INTERESTS, null, values);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
