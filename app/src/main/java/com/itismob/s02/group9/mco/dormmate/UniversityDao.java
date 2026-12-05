package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

public class UniversityDao {
    private final DatabaseHelper helper;

    public UniversityDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    public List<University> getAll() {
        SQLiteDatabase db = helper.getReadableDatabase();
        List<University> universities = new ArrayList<>();

        String[] columns = {
                DatabaseHelper.COL_ID,
                DatabaseHelper.COL_UNIVERSITY_NAME,
                DatabaseHelper.COL_UNIVERSITY_ACRONYM
        };

        try (Cursor cursor = db.query(
                DatabaseHelper.TABLE_UNIVERSITIES,
                columns,
                null,
                null,
                null,
                null,
                DatabaseHelper.COL_UNIVERSITY_NAME + " COLLATE NOCASE ASC"
        )) {
            int idColumn = cursor.getColumnIndexOrThrow(DatabaseHelper.COL_ID);
            int nameColumn = cursor.getColumnIndexOrThrow(
                    DatabaseHelper.COL_UNIVERSITY_NAME);
            int acronymColumn = cursor.getColumnIndexOrThrow(
                    DatabaseHelper.COL_UNIVERSITY_ACRONYM);

            while (cursor.moveToNext()) {
                University university = new University();
                university.id = cursor.getString(idColumn);
                university.name = cursor.getString(nameColumn);
                university.acronym = cursor.getString(acronymColumn);
                universities.add(university);
            }
        }

        return universities;
    }
}

