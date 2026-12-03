package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

public class UsersDao {

    private final DatabaseHelper helper;

    public UsersDao(Context ctx){
        this.helper = new DatabaseHelper(ctx);
    }

    public UsersDao(DatabaseHelper helper) {
        this.helper = helper;
    }

    public Cursor findById(long userId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_USERS, null, DatabaseHelper.COL_ID + " = ?",
                new String[]{String.valueOf(userId)}, null, null, null);
    }

    public Cursor findByFirebaseUid(String firebaseUid) {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_USERS, null, DatabaseHelper.COL_FIREBASE_UID + " = ?",
                new String[]{firebaseUid}, null, null, null);
    }

    public int updateAccount(long userId, ContentValues changes) {
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.update(DatabaseHelper.TABLE_USERS, changes, DatabaseHelper.COL_ID + " = ?",
                new String[]{String.valueOf(userId)});
    }

    public long insertLandlord(ContentValues owner) {
        return insertWithRole(owner, "LANDLORD");
    }


    long insertWithRole(ContentValues user, String role) {
        ContentValues values = new ContentValues(user);
        values.put(DatabaseHelper.COL_ROLE, role);
        SQLiteDatabase db = helper.getWritableDatabase();
        return db.insertOrThrow(DatabaseHelper.TABLE_USERS, null, values);
    }
}
