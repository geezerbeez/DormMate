package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class DatabaseHelper extends SQLiteOpenHelper {
    public static final int DB_VERSION = 2;
    public static final String DB_NAME = "dormMate_db.sqlite";

    public static final String TABLE_USERS = "users";
    public static final String TABLE_STUDENT_PROFILES = "student_profiles";
    public static final String TABLE_INTERESTS = "interests";
    public static final String TABLE_STUDENT_INTERESTS = "student_interests";
    public static final String TABLE_ROOMMATE_DECISIONS = "roommate_decisions";
    public static final String TABLE_CONVERSATIONS = "conversations";
    public static final String TABLE_MESSAGES = "messages";
    public static final String TABLE_DORM_LISTINGS = "dorms_listings";
    public static final String TABLE_DORM_PHOTOS = "dorm_photos";
    public static final String TABLE_DORM_AMENITIES = "dorm_amenities";
    public static final String TABLE_DORM_RULES = "dorm_rules";
    public static final String VIEW_ROOMMATE_MATCHES = "roommate_matches";

    public static final String TABLE_SAVED_DORMS = "saved_dorms";
    public static final String TABLE_DORM_INQUIRIES = "dorm_inquiries";
    public static final String TABLE_UNIVERSITIES = "universities";

    // Added in DB version 2 (Google Maps / Places / Routes support)
    public static final String TABLE_PLACE_CACHE = "place_cache";
    public static final String TABLE_DORM_NEARBY_SPOTS = "dorm_nearby_spots";
    public static final String TABLE_DORM_COMMUTES = "dorm_commutes";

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

    //COLUMNS FOR interests
    public static final String COL_CATEGORY_NAME = "category_name";
    public static final String COL_NAME = "name";
    private static final String SQL_CREATE_INTERESTS =
            "CREATE TABLE " + TABLE_INTERESTS + " ( " +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_CATEGORY_NAME + " TEXT NOT NULL COLLATE NOCASE, " +
                    COL_NAME + " TEXT NOT NULL COLLATE NOCASE, " +
                    "UNIQUE (category_name, name) " +
                    ");";

    //COLUMNS FOR Student_Interest
    public static final String COL_STUDENT_ID = "student_id";
    public static final String COL_INTEREST_ID = "interest_id";
    private static final String SQL_CREATE_STUDENT_INTERESTS =
            "CREATE TABLE " + TABLE_STUDENT_INTERESTS + " ( " +
                    COL_STUDENT_ID + " INTEGER NOT NULL REFERENCES " + TABLE_STUDENT_PROFILES + "(user_id) ON DELETE CASCADE, " +
                    COL_INTEREST_ID + " INTEGER NOT NULL REFERENCES " + TABLE_INTERESTS + "(id), " +
                    "PRIMARY KEY (student_id, interest_id) " +
                    ");";

    //COLUMNS FOR Roommate_Decisions
    public static final String COL_TARGET_ID = "target_id";
    public static final String COL_DECISION = "decision";
    public static final String COL_DECIDED_AT = "decided_at";
    private static final String SQL_CREATE_ROOMMATE_DECISIONS =
            "CREATE TABLE " + TABLE_ROOMMATE_DECISIONS + " ( " +
                    COL_STUDENT_ID + " INTEGER NOT NULL REFERENCES " + TABLE_STUDENT_PROFILES + "(user_id) ON DELETE CASCADE, " +
                    COL_TARGET_ID + " INTEGER NOT NULL REFERENCES " + TABLE_STUDENT_PROFILES + "(user_id) ON DELETE CASCADE, " +
                    COL_DECISION + " TEXT NOT NULL CHECK (decision IN ('LIKE', 'PASS')), " +
                    COL_DECIDED_AT + " TEXT NOT NULL CHECK (decided_at IS date(decided_at, '+0 days')), " +
                    "PRIMARY KEY (student_id, target_id), " +
                    "CHECK (student_id <> target_id) " +
                    ");";

    //COLUMNS FOR conversations
    public static final String COL_USER_ONE_ID = "user_one_id";
    public static final String COL_USER_TWO_ID = "user_two_id";
    public static final String COL_CREATED_AT = "created_at";

    private static final String SQL_CREATE_CONVERSATIONS =
            "CREATE TABLE " + TABLE_CONVERSATIONS + " ( " +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_USER_ONE_ID + " INTEGER NOT NULL REFERENCES " + TABLE_USERS + "(id) ON DELETE CASCADE, " +
                    COL_USER_TWO_ID + " INTEGER NOT NULL REFERENCES " + TABLE_USERS + "(id) ON DELETE CASCADE, " +
                    COL_CREATED_AT + " INTEGER NOT NULL, " +
                    "CHECK (user_one_id < user_two_id), " +
                    "UNIQUE (user_one_id, user_two_id) " +
                    ");";

    //COLUMN FOR messages
    public static final String COL_CONVERSATION_ID = "conversation_id";
    public static final String COL_SENDER_SLOT = "sender_slot";
    public static final String COL_BODY = "body";
    public static final String COL_SENT_AT = "sent_at";
    public static final String COL_READ_AT = "read_at";
    private static final String SQL_CREATE_MESSAGES =
            "CREATE TABLE " + TABLE_MESSAGES + " ( " +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_CONVERSATION_ID + " INTEGER NOT NULL REFERENCES " + TABLE_CONVERSATIONS + "(id) ON DELETE CASCADE, " +
                    COL_SENDER_SLOT + " INTEGER NOT NULL CHECK (sender_slot IN (1, 2)), " +
                    COL_BODY + " TEXT NOT NULL CHECK (length(trim(body)) > 0), " +
                    COL_SENT_AT + " INTEGER NOT NULL, " +
                    COL_READ_AT + " INTEGER CHECK (read_at >= sent_at) " +
                    ");";

    //COLUMNS FOR dorm_listings
    public static final String COL_OWNER_ID = "owner_id";
    public static final String COL_ADDRESS = "address";
    public static final String COL_DESCRIPTION = "description";
    public static final String COL_ROOM_TYPE = "room_type";
    public static final String COL_MONTHLY_PRICE = "monthly_price";
    public static final String COL_DEPOSIT = "deposit";
    public static final String COL_ADVANCE_MONTHS = "advance_months";
    public static final String COL_LEASE_TERM = "lease_term";
    public static final String COL_TOTAL_SLOTS = "total_slots";
    public static final String COL_AVAILABLE_SLOTS = "available_slots";
    public static final String COL_ROOMMATE_COUNT = "roommate_count";
    public static final String COL_BED_COUNT = "bed_count";
    public static final String COL_BATH_COUNT = "bath_count";
    public static final String COL_AVAILABILITY_OVERRIDE = "availability_override";
    // Added in DB version 2
    public static final String COL_LATITUDE = "latitude";
    public static final String COL_LONGITUDE = "longitude";
    public static final String COL_PLACE_ID = "place_id";
    public static final String COL_CONTACT_NAME = "contact_name";
    public static final String COL_CONTACT_PHONE = "contact_phone";
    public static final String COL_CONTACT_EMAIL = "contact_email";
    private static final String SQL_CREATE_DORM_LISTINGS =
            "CREATE TABLE " + TABLE_DORM_LISTINGS + " ( " +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_OWNER_ID + " INTEGER NOT NULL REFERENCES " + TABLE_USERS + "(id) ON DELETE CASCADE, " +
                    COL_NAME + " TEXT NOT NULL, " +
                    COL_ADDRESS + " TEXT NOT NULL, " +
                    COL_DESCRIPTION + " TEXT NOT NULL, " +
                    COL_ROOM_TYPE + " TEXT NOT NULL CHECK (room_type IN ('Solo', 'Shared', 'Bedspace')), " +
                    COL_MONTHLY_PRICE + " INTEGER NOT NULL CHECK (monthly_price > 0), " +
                    COL_DEPOSIT + " INTEGER NOT NULL DEFAULT 0 CHECK (deposit >= 0), " +
                    COL_ADVANCE_MONTHS + " INTEGER NOT NULL DEFAULT 0 CHECK (advance_months >= 0), " +
                    COL_LEASE_TERM + " TEXT NOT NULL, " +
                    COL_TOTAL_SLOTS + " INTEGER NOT NULL CHECK (total_slots > 0), " +
                    COL_AVAILABLE_SLOTS + " INTEGER NOT NULL CHECK (available_slots BETWEEN 0 AND total_slots), " +
                    COL_ROOMMATE_COUNT + " INTEGER CHECK (roommate_count >= 0), " +
                    COL_BED_COUNT + " INTEGER NOT NULL DEFAULT 1 CHECK (bed_count >= 0), " +
                    COL_BATH_COUNT + " INTEGER NOT NULL DEFAULT 1 CHECK (bath_count >= 0), " +
                    COL_AVAILABILITY_OVERRIDE + " TEXT NOT NULL DEFAULT 'OPEN' " +
                    "CHECK (availability_override IN ('OPEN', 'FULL', 'HIDDEN')), " +
                    COL_LATITUDE + " REAL, " +
                    COL_LONGITUDE + " REAL, " +
                    COL_PLACE_ID + " TEXT, " +
                    COL_CONTACT_NAME + " TEXT, " +
                    COL_CONTACT_PHONE + " TEXT, " +
                    COL_CONTACT_EMAIL + " TEXT " +
                    ");";

    //COLUMNS FOR dorm_photos
    public static final String COL_DORM_ID = "dorm_id";
    public static final String COL_POSITION = "position";
    public static final String COL_IMAGE_KEY = "image_key";
    private static final String SQL_CREATE_DORM_PHOTOS =
            "CREATE TABLE " + TABLE_DORM_PHOTOS + " ( " +
                    COL_DORM_ID + " INTEGER NOT NULL REFERENCES " + TABLE_DORM_LISTINGS + "(id) ON DELETE CASCADE, " +
                    COL_POSITION + " INTEGER NOT NULL CHECK (position >= 0), " +
                    COL_IMAGE_KEY + " TEXT NOT NULL, " +
                    "PRIMARY KEY (dorm_id, position) " +
                    ");";

    //COLUMNS FOR dorm_amenities
    public static final String COL_AMENITY_ID= "amenity_id";
    public static final String COL_AMENITY_NAME= "amenity_name";
    private static final String SQL_CREATE_DORM_AMENITIES =
            "CREATE TABLE " + TABLE_DORM_AMENITIES + " ( " +
                    COL_AMENITY_ID + " INTEGER PRIMARY KEY, " +
                    COL_DORM_ID + " INTEGER NOT NULL REFERENCES " + TABLE_DORM_LISTINGS + "(id) ON DELETE CASCADE, " +
                    COL_AMENITY_NAME + " TEXT NOT NULL COLLATE NOCASE, " +
                    "UNIQUE (dorm_id, amenity_name) " +
                    ");";

    //COLUMNS FOR dorm_rules
    public static final String COL_RULE_TEXT = "rule_text";
    private static final String SQL_CREATE_DORM_RULES =
            "CREATE TABLE " + TABLE_DORM_RULES + " ( " +
                    COL_DORM_ID + " INTEGER NOT NULL REFERENCES " + TABLE_DORM_LISTINGS + "(id) ON DELETE CASCADE, " +
                    COL_POSITION + " INTEGER NOT NULL CHECK (position >= 0), " +
                    COL_RULE_TEXT + " TEXT NOT NULL CHECK (length(trim(rule_text)) > 0), " +
                    "PRIMARY KEY (dorm_id, position) " +
                    ");";

    //SAVED DORMS
    private static final String SQL_CREATE_SAVED_DORMS =
            "CREATE TABLE " + TABLE_SAVED_DORMS + " ( " +
                    COL_USER_ID + " INTEGER NOT NULL REFERENCES " + TABLE_USERS + "(id) ON DELETE CASCADE, " +
                    COL_DORM_ID + " INTEGER NOT NULL REFERENCES " + TABLE_DORM_LISTINGS + "(id) ON DELETE CASCADE, " +
                    "PRIMARY KEY (user_id, dorm_id) " +
                    ");";

    //COLUMNS FOR inquiries
    public static final String COL_CHANNEL = "channel";
    public static final String COL_INITIATED_AT = "initiated_at";
    private static final String SQL_CREATE_DORM_INQUIRIES =
            "CREATE TABLE " + TABLE_DORM_INQUIRIES + " ( " +
                    COL_ID + " INTEGER PRIMARY KEY, " +
                    COL_DORM_ID + " INTEGER NOT NULL REFERENCES " + TABLE_DORM_LISTINGS + "(id) ON DELETE CASCADE, " +
                    COL_USER_ID + " INTEGER NOT NULL REFERENCES " + TABLE_USERS + "(id) ON DELETE CASCADE, " +
                    COL_CHANNEL + " TEXT NOT NULL CHECK (channel IN ('CALL', 'EMAIL')), " +
                    COL_INITIATED_AT + " INTEGER NOT NULL " +
                    ");";

    //COLUMNS FOR Universities
    public static final String COL_UNIVERSITY_NAME = "university_name";
    public static final String COL_UNIVERSITY_ACRONYM = "university_acronym";

    private static final String SQL_CREATE_UNIVERSITIES =
            "CREATE TABLE " + TABLE_UNIVERSITIES + " (" +
                    COL_ID + " TEXT NOT NULL PRIMARY KEY, " +
                    COL_UNIVERSITY_NAME + " TEXT NOT NULL, " +
                    COL_UNIVERSITY_ACRONYM + " TEXT NOT NULL" +
                    ")";

    //PLACE CACHE (campus / searched places resolved through the Places API, so we only pay for them once)
    public static final String COL_QUERY_KEY = "query_key";
    public static final String COL_FETCHED_AT = "fetched_at";
    private static final String SQL_CREATE_PLACE_CACHE =
            "CREATE TABLE " + TABLE_PLACE_CACHE + " ( " +
                    COL_QUERY_KEY + " TEXT PRIMARY KEY, " +
                    COL_PLACE_ID + " TEXT, " +
                    COL_NAME + " TEXT, " +
                    COL_ADDRESS + " TEXT, " +
                    COL_LATITUDE + " REAL NOT NULL, " +
                    COL_LONGITUDE + " REAL NOT NULL, " +
                    COL_FETCHED_AT + " INTEGER NOT NULL " +
                    ");";

    //NEARBY LANDMARKS around a dorm (Places API nearby search, cached)
    public static final String COL_CATEGORY = "category";
    public static final String COL_DISTANCE_M = "distance_m";
    private static final String SQL_CREATE_DORM_NEARBY_SPOTS =
            "CREATE TABLE " + TABLE_DORM_NEARBY_SPOTS + " ( " +
                    COL_DORM_ID + " INTEGER NOT NULL REFERENCES " + TABLE_DORM_LISTINGS + "(id) ON DELETE CASCADE, " +
                    COL_POSITION + " INTEGER NOT NULL CHECK (position >= 0), " +
                    COL_NAME + " TEXT NOT NULL, " +
                    COL_CATEGORY + " TEXT, " +
                    COL_LATITUDE + " REAL, " +
                    COL_LONGITUDE + " REAL, " +
                    COL_DISTANCE_M + " INTEGER NOT NULL CHECK (distance_m >= 0), " +
                    COL_FETCHED_AT + " INTEGER NOT NULL, " +
                    "PRIMARY KEY (dorm_id, position) " +
                    ");";

    //COMMUTE from a dorm to a campus (Routes API, cached per mode)
    public static final String COL_CAMPUS_KEY = "campus_key";
    public static final String COL_MODE = "mode";
    public static final String COL_DURATION_S = "duration_s";
    public static final String COL_POLYLINE = "polyline";
    private static final String SQL_CREATE_DORM_COMMUTES =
            "CREATE TABLE " + TABLE_DORM_COMMUTES + " ( " +
                    COL_DORM_ID + " INTEGER NOT NULL REFERENCES " + TABLE_DORM_LISTINGS + "(id) ON DELETE CASCADE, " +
                    COL_CAMPUS_KEY + " TEXT NOT NULL, " +
                    COL_MODE + " TEXT NOT NULL CHECK (mode IN ('WALK', 'TRANSIT', 'DRIVE')), " +
                    COL_DURATION_S + " INTEGER NOT NULL CHECK (duration_s >= 0), " +
                    COL_DISTANCE_M + " INTEGER NOT NULL CHECK (distance_m >= 0), " +
                    COL_POLYLINE + " TEXT, " +
                    COL_FETCHED_AT + " INTEGER NOT NULL, " +
                    "PRIMARY KEY (dorm_id, campus_key, mode) " +
                    ");";

    private static final String SQL_CREATE_IDX_DORM_OWNER =
            "CREATE INDEX idx_dorm_listings_owner ON " + TABLE_DORM_LISTINGS + " (" + COL_OWNER_ID + ");";

    //FOR MATCHING ROOMMATES
    private static final String SQL_CREATE_ROOMMATE_MATCHES =
            "CREATE VIEW " + VIEW_ROOMMATE_MATCHES + " AS " +
                    "SELECT a.student_id AS user_one_id, a.target_id AS user_two_id, " +
                    "MAX(a.decided_at, b.decided_at) AS matched_at " +
                    "FROM " + TABLE_ROOMMATE_DECISIONS + " a JOIN " + TABLE_ROOMMATE_DECISIONS + " b " +
                    "ON a.student_id = b.target_id AND a.target_id = b.student_id " +
                    "WHERE a.student_id < a.target_id AND a.decision = 'LIKE' AND b.decision = 'LIKE';";

    //Used by every DAO for a shared helper
    private static DatabaseHelper instance;

    public static synchronized DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            instance = new DatabaseHelper(context.getApplicationContext());
        }
        return instance;
    }
    private DatabaseHelper(Context ctx) {
        super(ctx, DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL(SQL_CREATE_USERS);
        db.execSQL(SQL_CREATE_STUDENT_PROFILES);
        db.execSQL(SQL_CREATE_INTERESTS);
        db.execSQL(SQL_CREATE_STUDENT_INTERESTS);
        db.execSQL(SQL_CREATE_ROOMMATE_DECISIONS);
        db.execSQL(SQL_CREATE_CONVERSATIONS);
        db.execSQL(SQL_CREATE_MESSAGES);
        db.execSQL(SQL_CREATE_DORM_LISTINGS);
        db.execSQL(SQL_CREATE_DORM_PHOTOS);
        db.execSQL(SQL_CREATE_DORM_AMENITIES);
        db.execSQL(SQL_CREATE_DORM_RULES);
        db.execSQL(SQL_CREATE_SAVED_DORMS);
        db.execSQL(SQL_CREATE_DORM_INQUIRIES);
        db.execSQL(SQL_CREATE_PLACE_CACHE);
        db.execSQL(SQL_CREATE_DORM_NEARBY_SPOTS);
        db.execSQL(SQL_CREATE_DORM_COMMUTES);
        db.execSQL(SQL_CREATE_IDX_DORM_OWNER);
        db.execSQL(SQL_CREATE_ROOMMATE_MATCHES);
        db.execSQL(SQL_CREATE_UNIVERSITIES);
        DatabaseSeeder.seed(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 1) {
            throw new IllegalStateException(
                    "No migration from version " + oldVersion + " to " + newVersion);
        }
        // v1 -> v2: map coordinates + contact info on listings, and the three API cache tables.
        // Existing rows are kept; the new listing columns are simply NULL until the owner edits them.
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE " + TABLE_DORM_LISTINGS + " ADD COLUMN " + COL_LATITUDE + " REAL");
            db.execSQL("ALTER TABLE " + TABLE_DORM_LISTINGS + " ADD COLUMN " + COL_LONGITUDE + " REAL");
            db.execSQL("ALTER TABLE " + TABLE_DORM_LISTINGS + " ADD COLUMN " + COL_PLACE_ID + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_DORM_LISTINGS + " ADD COLUMN " + COL_CONTACT_NAME + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_DORM_LISTINGS + " ADD COLUMN " + COL_CONTACT_PHONE + " TEXT");
            db.execSQL("ALTER TABLE " + TABLE_DORM_LISTINGS + " ADD COLUMN " + COL_CONTACT_EMAIL + " TEXT");
            db.execSQL(SQL_CREATE_PLACE_CACHE);
            db.execSQL(SQL_CREATE_DORM_NEARBY_SPOTS);
            db.execSQL(SQL_CREATE_DORM_COMMUTES);
            db.execSQL(SQL_CREATE_IDX_DORM_OWNER);

            // The universities table (and its seed rows) was added to onCreate without a version bump,
            // so a v1 database created before that has no such table. Add it here if it is missing.
            if (!tableExists(db, TABLE_UNIVERSITIES)) {
                db.execSQL(SQL_CREATE_UNIVERSITIES);
                DatabaseSeeder.seedUniversities(db);
            }
        }
    }

    private static boolean tableExists(SQLiteDatabase db, String table) {
        try (android.database.Cursor c = db.rawQuery(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", new String[]{table})) {
            return c.moveToFirst();
        }
    }
}
