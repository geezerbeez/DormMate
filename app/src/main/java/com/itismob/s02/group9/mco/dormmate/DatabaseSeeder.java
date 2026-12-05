package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;

public class DatabaseSeeder {
    private DatabaseSeeder() {}

    public static void seed(SQLiteDatabase db) {
        seedInterests(db);
        seedUniversities(db);
    }

    static void seedInterests(SQLiteDatabase db) {
        String[][] interests = {
                {"Pets", "Cats"},
                {"Pets", "Dogs"},
                {"Movies", "Horror"},
                {"Movies", "Romance"},
                {"Movies", "Comedy"},
                {"Fitness", "Pilates"},
                {"Fitness", "Yoga"},
                {"Fitness", "Gym"},
                {"Food and Drink", "Coffee"},
                {"Food and Drink", "Matcha"},
                {"Food and Drink", "Cooking"},
                {"Sports", "Basketball"},
                {"Sports", "Volleyball"},
                {"Sports", "Badminton"},
                {"Gaming", "Gaming"},
                {"Hobbies", "Reading"},
                {"Hobbies", "Photography"},
                {"Music", "K-Pop"},
                {"Travel", "Traveling"},
                {"Lifestyle", "Fashion"}
        };

        for (String[] interest : interests) {
            ContentValues values = new ContentValues();
            values.put(DatabaseHelper.COL_CATEGORY_NAME, interest[0]);
            values.put(DatabaseHelper.COL_NAME, interest[1]);

            db.insertWithOnConflict(
                    DatabaseHelper.TABLE_INTERESTS,
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    static void seedUniversities(SQLiteDatabase db) {
        insertUniversity(db, "dlsu", "De La Salle University", "DLSU");
        insertUniversity(db, "admu", "Ateneo de Manila University", "ADMU");
        insertUniversity(db, "upd", "University of the Philippines Diliman", "UPD");
        insertUniversity(db, "ust", "University of Santo Tomas", "UST");
    }

    private static void insertUniversity(
            SQLiteDatabase db, String id, String name, String acronym) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_ID, id);
        values.put(DatabaseHelper.COL_UNIVERSITY_NAME, name);
        values.put(DatabaseHelper.COL_UNIVERSITY_ACRONYM, acronym);

        db.insertWithOnConflict(
                DatabaseHelper.TABLE_UNIVERSITIES,
                null,
                values,
                SQLiteDatabase.CONFLICT_IGNORE);
    }
}
