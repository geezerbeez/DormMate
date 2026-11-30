package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {
    public static final int DB_VERSION = 1;
    public static final String DB_NAME = "dormmate.db";

    //TABLES
    public static final String TABLE_USERS = "users";
    public static final String TABLE_USER_HOBBIES = "user_hobbies";
    public static final String TABLE_DORM_LISTINGS = "dorm_listings";
    public static final String TABLE_LIKES = "likes";
    public static final String TABLE_MATCHES = "matches";
    public static final String TABLE_MESSAGES = "messages";

    //USER COLUMNS & HOBBIES
    public static final String COL_ID = "id";
    public static final String COL_FIRST_NAME = "first_name";
    public static final String COL_LAST_NAME = "last_name";
    public static final String COL_DATE_OF_BIRTH = "date_of_birth";
    public static final String COL_STAY_PREFERENCE = "stay_preference";
    public static final String COL_PROFILE_IMAGE_KEY = "profile_image_key";
    public static final String COL_PROFILE_IMAGE_PATH = "profile_image_path";
    public static final String COL_ROOMMATE_GENDER_PREFERENCE = "roommate_gender_preference";
    public static final String COL_SMOKING = "smoking";
    public static final String COL_DRINKING = "drinking";
    public static final String COL_USER_ID = "user_id";
    public static final String COL_HOBBY = "hobby";

    // Dorm listing columns
    public static final String COL_OWNER_ID = "owner_id";
    public static final String COL_NAME = "name";
    public static final String COL_ADDRESS = "address";
    public static final String COL_DESCRIPTION = "description";
    public static final String COL_MONTHLY_RENT = "monthly_rent";
    public static final String COL_COVER_KEY = "cover_key";
    public static final String COL_COVER_PATH = "cover_path";

    // Like, match, and message columns
    public static final String COL_FROM_USER_ID = "from_user_id";
    public static final String COL_TO_USER_ID = "to_user_id";
    public static final String COL_USER_ONE_ID = "user_one_id";
    public static final String COL_USER_TWO_ID = "user_two_id";
    public static final String COL_MATCHED_AT = "matched_at";
    public static final String COL_MATCH_ID = "match_id";
    public static final String COL_SENDER_ID = "sender_id";
    public static final String COL_BODY = "body";
    public static final String COL_SENT_AT = "sent_at";

    private static final String SQL_REFERENCE_USER =
            " REFERENCES " + TABLE_USERS + "(" + COL_ID + ")";

    //CREATION OF TABLES
    private static final String SQL_CREATE_USERS =
            "CREATE TABLE " + TABLE_USERS + " (" +
                    COL_ID + " TEXT PRIMARY KEY NOT NULL, " +
                    COL_FIRST_NAME + " TEXT NOT NULL, " +
                    COL_LAST_NAME + " TEXT NOT NULL, " +
                    COL_DATE_OF_BIRTH + " TEXT, " +
                    COL_STAY_PREFERENCE + " TEXT, " +
                    COL_ROOMMATE_GENDER_PREFERENCE + " TEXT, " +
                    COL_SMOKING + " TEXT, " +
                    COL_DRINKING + " TEXT, " +
                    COL_PROFILE_IMAGE_KEY + " TEXT, " +
                    COL_PROFILE_IMAGE_PATH + " TEXT)";

    private static final String SQL_CREATE_USER_HOBBIES =
            "CREATE TABLE " + TABLE_USER_HOBBIES + " (" +
                    COL_USER_ID + " TEXT NOT NULL" + SQL_REFERENCE_USER + ", " +
                    COL_HOBBY + " TEXT NOT NULL, " +
                    "PRIMARY KEY (" + COL_USER_ID + ", " + COL_HOBBY + "))";

    private static final String SQL_CREATE_DORM_LISTINGS =
            "CREATE TABLE " + TABLE_DORM_LISTINGS + " (" +
                    COL_ID + " TEXT PRIMARY KEY NOT NULL, " +
                    COL_OWNER_ID + " TEXT" + SQL_REFERENCE_USER + ", " +
                    COL_NAME + " TEXT NOT NULL, " +
                    COL_ADDRESS + " TEXT, " +
                    COL_DESCRIPTION + " TEXT NOT NULL, " +
                    COL_MONTHLY_RENT + " INTEGER NOT NULL, " +
                    COL_COVER_KEY + " TEXT, " +
                    COL_COVER_PATH + " TEXT)";

    private static final String SQL_CREATE_LIKES =
            "CREATE TABLE " + TABLE_LIKES + " (" +
                    COL_FROM_USER_ID + " TEXT NOT NULL" + SQL_REFERENCE_USER + ", " +
                    COL_TO_USER_ID + " TEXT NOT NULL" + SQL_REFERENCE_USER + ", " +
                    "PRIMARY KEY (" + COL_FROM_USER_ID + ", " + COL_TO_USER_ID + "), " +
                    "CHECK (" + COL_FROM_USER_ID + " <> " + COL_TO_USER_ID + "))";

    private static final String SQL_CREATE_MATCHES =
            "CREATE TABLE " + TABLE_MATCHES + " (" +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_USER_ONE_ID + " TEXT NOT NULL" + SQL_REFERENCE_USER + ", " +
                    COL_USER_TWO_ID + " TEXT NOT NULL" + SQL_REFERENCE_USER + ", " +
                    COL_MATCHED_AT + " INTEGER NOT NULL, " +
                    "UNIQUE (" + COL_USER_ONE_ID + ", " + COL_USER_TWO_ID + "), " +
                    "CHECK (" + COL_USER_ONE_ID + " < " + COL_USER_TWO_ID + "))";

    private static final String SQL_CREATE_MESSAGES =
            "CREATE TABLE " + TABLE_MESSAGES + " (" +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_MATCH_ID + " INTEGER NOT NULL REFERENCES " +
                    TABLE_MATCHES + "(" + COL_ID + "), " +
                    COL_SENDER_ID + " TEXT NOT NULL" + SQL_REFERENCE_USER + ", " +
                    COL_BODY + " TEXT NOT NULL, " +
                    COL_SENT_AT + " INTEGER NOT NULL)";

    public DatabaseHelper(Context ctx) {
        super(ctx, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        createUserAndSocialTables(db);
        db.execSQL(SQL_CREATE_DORM_LISTINGS);

        db.execSQL(
                "INSERT INTO " + TABLE_DORM_LISTINGS + " (" +
                        COL_ID + ", " + COL_NAME + ", " + COL_ADDRESS + ", " +
                        COL_DESCRIPTION + ", " + COL_MONTHLY_RENT + ", " +
                        COL_COVER_KEY + ") VALUES (?, ?, ?, ?, ?, ?)",
                new Object[]{
                        "demo-dorm-01", "Campus Dorm", "Manila",
                        "Shared room near campus", 5000, "demo_dorm_01"
                }
        );
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            createUserAndSocialTables(db);
            db.execSQL("ALTER TABLE " + TABLE_DORM_LISTINGS + " ADD COLUMN " +
                    COL_OWNER_ID + " TEXT" + SQL_REFERENCE_USER);
            db.execSQL("ALTER TABLE " + TABLE_DORM_LISTINGS + " ADD COLUMN " +
                    COL_ADDRESS + " TEXT");
        }
    }

    private void createUserAndSocialTables(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_USERS);
        db.execSQL(SQL_CREATE_USER_HOBBIES);
        db.execSQL(SQL_CREATE_LIKES);
        db.execSQL(SQL_CREATE_MATCHES);
        db.execSQL(SQL_CREATE_MESSAGES);
    }
}
