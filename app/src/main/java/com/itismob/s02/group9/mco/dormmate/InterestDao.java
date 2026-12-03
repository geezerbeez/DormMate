package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

public class InterestDao {
    private final DatabaseHelper helper;

    public InterestDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    // Returns the new id, or -1 if this category + name already exists.
    public long insertInterest(String category, String name) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_CATEGORY_NAME, category);
        values.put(DatabaseHelper.COL_NAME, name);

        SQLiteDatabase db = helper.getWritableDatabase();
        return db.insertWithOnConflict(DatabaseHelper.TABLE_INTERESTS, null, values,
                SQLiteDatabase.CONFLICT_IGNORE);
    }

    public Cursor listAll() {
        SQLiteDatabase db = helper.getReadableDatabase();
        return db.query(DatabaseHelper.TABLE_INTERESTS, null, null, null,
                null, null, "category_name, name");
    }

    public Cursor listForStudent(long studentId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = "SELECT i.* "
                + "FROM interests i "
                + "JOIN student_interests si ON si.interest_id = i.id "
                + "WHERE si.student_id = ? "
                + "ORDER BY i.category_name, i.name";
        return db.rawQuery(sql, new String[]{String.valueOf(studentId)});
    }

    // Deletes the student's old interests and saves the new list.
    public void replaceForStudent(long studentId, List<Long> interestIds) {
        SQLiteDatabase db = helper.getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(DatabaseHelper.TABLE_STUDENT_INTERESTS,
                    "student_id = ?", new String[]{String.valueOf(studentId)});

            for (long interestId : interestIds) {
                ContentValues values = new ContentValues();
                values.put(DatabaseHelper.COL_STUDENT_ID, studentId);
                values.put(DatabaseHelper.COL_INTEREST_ID, interestId);
                // IGNORE so a duplicated id in the list does not crash
                db.insertWithOnConflict(DatabaseHelper.TABLE_STUDENT_INTERESTS, null, values,
                        SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
    public ArrayList<Interest> loadSignupCatalog() {
        ArrayList<Interest> interests = new ArrayList<>();

        try (Cursor cursor = listAll()) {
            int idColumn = cursor.getColumnIndexOrThrow(DatabaseHelper.COL_ID);
            int nameColumn = cursor.getColumnIndexOrThrow(DatabaseHelper.COL_NAME);
            int categoryColumn = cursor.getColumnIndexOrThrow(DatabaseHelper.COL_CATEGORY_NAME);

            while (cursor.moveToNext()) {
                interests.add(new Interest(
                        cursor.getLong(idColumn),
                        cursor.getString(nameColumn),
                        cursor.getString(categoryColumn)));
            }
        }

        return interests;
    }
}
