package com.itismob.s02.group9.mco.dormmate;

import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {
    public static final int DB_VERSION = 1;
    public static final String DB_NAME = "dormMate_db.sqlite";

    public static final String TABLE_USERS = "users";
    public static final String TABLE_STUDENT_PROFILES = "student_profiles";
    public static final String TABLE_INTERESTS = "interests";
    public static final String TABLE_STUDENT_INTERESTS = "student_interests";
    public static final String TABLE_ROOMMATE_DECISION = "roommate_decision";
    public static final String TABLE_CONVERSATIONS = "conversations";
    public static final String TABLE_MESSAGES = "messages";
    public static final String TABLE_DORM_LISTINGS = "dorms_listings";
    public static final String TABLE_DORM_PHOTOS = "dorm_photos";
    public static final String TABLE_DORM_AMENITIES = "dorm_amenities";

    public static final String TABLE_SAVED_DORMS = "saved_dorms";
    public static final String TABLE_DORM_INQUIRES = "dorm_inquiries";

    //COLUMNS FOR USERS
    public static final String COL_ID = "id";
    public static final String COL_FIREBASE_UID = "firebase_uid";
    public static final String COL_ROLE = "role";
    public static final String COL_FIRST_NAME = "first_name";
    public static final String COL_LAST_NAME = "last_name";
    public static final String COL_PHONE = "phone";
    public static final String COL_COVER_KEY = "cover_key";

    private static final String SQL_CREATE_USERS =
            "CREATE TABLE " + TABLE_USERS + " ( " +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_FIREBASE_UID + " TEXT UNIQUE CHECK (length(trim(firebase_uid)) > 0), " +
                    COL_ROLE + " TEXT NOT NULL CHECK (role IN ('STUDENT', 'LANDLORD')), " +
                    COL_FIRST_NAME + " TEXT, " +
                    COL_LAST_NAME + " TEXT, " +
                    COL_PHONE + " TEXT, " +
                    COL_COVER_KEY + " TEXT " +
                    ");";

    //COLUMNS FOR student_profiles
    public static final String COL_USER_ID = "user_id";
    public static final String COL_BIRTH_DATE = "birth_date";
    public static final String COL_GENDER = "gender";
    public static final String COL_COURSE = "course";
    public static final String COL_UNIVERSITY = "university";
    public static final String COL_PREFERRED_AREA = "preferred_area";
    public static final String COL_PREFERRED_STAY_TERM = "preferred_stay_term";
    public static final String COL_BUDGET_MIN = "budget_min";
    public static final String COL_BUDGET_MAX = "budget_max";
    public static final String COL_PREFERRED_GENDER = "preferred_gender";
    public static final String COL_PREFERRED_AGE_MIN = "preferred_age_min";
    public static final String COL_PREFERRED_AGE_MAX = "preferred_age_max";
    public static final String COL_ABOUT = "about";
    private static final String SQL_CREATE_STUDENT_PROFILES =
            "CREATE TABLE " + TABLE_STUDENT_PROFILES + " ( " +
                    COL_USER_ID + " INTEGER PRIMARY KEY REFERENCES " + TABLE_USERS + "(id) ON DELETE CASCADE, " +
                    COL_BIRTH_DATE + " TEXT, " +
                    COL_GENDER + " TEXT, " +
                    COL_COURSE + " TEXT, " +
                    COL_UNIVERSITY + " TEXT, " +
                    COL_PREFERRED_AREA + " TEXT, " +
                    COL_PREFERRED_STAY_TERM + " TEXT CHECK (preferred_stay_term IN ('Longterm', 'ShortTerm', 'temporary')), " +
                    COL_BUDGET_MIN + " INTEGER CHECK (budget_min >= 0), " +
                    COL_BUDGET_MAX + " INTEGER CHECK (budget_max >= budget_min AND budget_max >= 0), " +
                    COL_PREFERRED_GENDER + " TEXT, " +
                    COL_PREFERRED_AGE_MIN + " INTEGER CHECK (preferred_age_min BETWEEN 18 AND 30), " +
                    COL_PREFERRED_AGE_MAX + " INTEGER CHECK (preferred_age_max >= preferred_age_min AND preferred_age_max BETWEEN 18 AND 30), " +
                    COL_ABOUT + " TEXT " +
                    ");";

    //COLUMNS IN INTEREST
    public static final String COL_CATEGORY_NAME = "category_name";
    public static final String COL_NAME = "name";
    private static final String SQL_CREATE_INTERESTS =
            "CREATE TABLE " + TABLE_INTERESTS + " ( " +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_CATEGORY_NAME + " TEXT NOT NULL COLLATE NOCASE, " +
                    COL_NAME + " TEXT NOT NULL COLLATE NOCASE, " +
                    "UNIQUE (category_name, name) " +
                    ");";

    //COLUMNS FOR STUDENT_INTEREST
    public static final String COL_STUDENT_ID = "student_id";
    public static final String COL_INTEREST_ID = "interest_id";
    private static final String SQL_CREATE_STUDENT_INTERESTS =
            "CREATE TABLE " + TABLE_STUDENT_INTERESTS + " ( " +
                    COL_STUDENT_ID + " INTEGER NOT NULL REFERENCES " + TABLE_STUDENT_PROFILES + "(user_id) ON DELETE CASCADE, " +
                    COL_INTEREST_ID + " INTEGER NOT NULL REFERENCES " + TABLE_INTERESTS + "(id), " +
                    "PRIMARY KEY (student_id, interest_id) " +
                    ");";



    @Override
    public void onCreate(SQLiteDatabase db) {

    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {

    }
}
