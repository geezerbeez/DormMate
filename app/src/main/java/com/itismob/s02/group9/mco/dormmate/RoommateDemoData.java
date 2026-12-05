
package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

// FOR CONVENIENCE IN DEMOING + TESTING ONLY. Adds sample students so the roommate feed has people to swipe on
// and makes one of them already like the logged-in student so a match can be tried.
public final class RoommateDemoData {

    private RoommateDemoData() {}

    public static void ensure(Context context, long myId) {

        SQLiteDatabase db = DatabaseHelper.getInstance(context)
                .getWritableDatabase();

        long abigail = insert(db, "demo_abigail",
                "Abigail", "Reyes", "img_roommateprofile",
                "2005-03-10", "Female",
                "BS Psychology", "University of the Philippines Diliman",
                "Katipunan · UP Diliman · Teacher's Village",
                "ShortTerm", 6000, 9000,
                "No preference", 18, 30,
                "Weekend cafe explorer who loves reading and yoga. I prefer a peaceful and organized home during weekdays, but I'm always happy to share meals and explore new places with my roommate.",
                "Cats", "Coffee", "Reading", "Yoga", "Travel"
        );
        insert(db, "demo_haley",
                "Haley", "Cruz", "img_roommateprofile2",
                "2006-01-20", "Female",
                "BS Medical Technology", "University of Santo Tomas",
                "España · Sampaloc · U-Belt",
                "Longterm", 5000, 8000,
                "No preference", 18, 30,
                "An introvert who enjoys quiet nights, watching horror movies, and taking care of plants. I value personal space, cleanliness, and a comfortable living environment.",
                "Horror", "Reading", "Gaming", "Cats", "Movies"
        );
        long sam = insert(db, "demo_sam",
                "Sam", "Dela Cruz", "img_roommateprofile3",
                "2004-08-02", "Male",
                "BS Business Administration", "De La Salle University",
                "Taft · Malate · Vito Cruz",
                "Longterm", 7000, 10000,
                "No preference", 18, 30,
                "Outgoing and easygoing. I enjoy going to the gym, playing basketball, and trying new coffee shops. I keep shared spaces organized and believe communication is important between roommates.",
                "Coffee", "Gym", "Basketball", "Cooking", "Music"
        );
        insert(db, "demo_seb",
                "Sebastian", "Villanueva", "img_roommateprofile4",
                "2004-08-02", "Male",
                "BS Psychology", "Ateneo de Manila University",
                "Katipunan · Loyola Heights · UP Diliman",
                "Longterm", 8000, 12000,
                "No preference", 18, 30,
                "A responsible and laid-back student who enjoys music, photography, and outdoor activities. I prefer a clean and respectful home where everyone understands each other's schedules.",
                "Photography", "Music", "Travel", "Reading", "Gym"
        );
        long harvey = insert(db, "demo_harvey",
                "Harvey", "Villanueva", "img_roommateprofile5",
                "2004-11-18", "Male",
                "BS Information Technology", "University of the Philippines Diliman",
                "Taft · Malate · Vito Cruz",
                "Longterm", 6000, 9000,
                "No preference", 18, 30,
                "Friendly and responsible roommate who enjoys gaming and technology. I like having movie nights, keeping things tidy, and respecting everyone's personal space.",
                "Gaming", "Movies", "Technology", "Coffee", "Basketball"
        );
        long leah = insert(db, "demo_leah",
                "Leah", "Santos", "img_roommateprofile6",
                "2005-06-25", "Female",
                "BS Architecture", "University of Santo Tomas",
                "España · Sampaloc · U-Belt",
                "ShortTerm", 5000, 7000,
                "No preference", 18, 30,
                "Creative and cheerful student who loves sketching, cooking, and discovering new places. I appreciate a clean home, shared responsibilities, and occasional conversations with my roommate.",
                "Art", "Cooking", "Photography", "Travel", "Coffee"
        );

        // Four students already liked the logged-in student.
        if (myId > 0 && hasProfile(db, myId)) {
            addLike(db, abigail, myId);
            addLike(db, sam, myId);
            addLike(db, harvey, myId);
            addLike(db, leah, myId);
        }
    }

    // Inserts a student only once and returns their user ID.
    private static long insert(
            SQLiteDatabase db,
            String uid,
            String first,
            String last,
            String cover,
            String birth,
            String gender,
            String course,
            String university,
            String area,
            String stay,
            int budgetMin,
            int budgetMax,
            String prefGender,
            int prefAgeMin,
            int prefAgeMax,
            String about,
            String... interests) {

        long existing = idOf(db, uid);
        if (existing > 0) return existing;

        db.beginTransaction();

        try {
            ContentValues user = new ContentValues();
            user.put(DatabaseHelper.COL_FIREBASE_UID, uid);
            user.put(DatabaseHelper.COL_ROLE, "STUDENT");
            user.put(DatabaseHelper.COL_FIRST_NAME, first);
            user.put(DatabaseHelper.COL_LAST_NAME, last);
            user.put(DatabaseHelper.COL_COVER_KEY, cover);

            long id = db.insertOrThrow(
                    DatabaseHelper.TABLE_USERS, null, user);

            ContentValues p = new ContentValues();
            p.put(DatabaseHelper.COL_USER_ID, id);
            p.put(DatabaseHelper.COL_BIRTH_DATE, birth);
            p.put(DatabaseHelper.COL_GENDER, gender);
            p.put(DatabaseHelper.COL_COURSE, course);
            p.put(DatabaseHelper.COL_UNIVERSITY, university);
            p.put(DatabaseHelper.COL_PREFERRED_AREA, area);
            p.put(DatabaseHelper.COL_PREFERRED_STAY_TERM, stay);
            p.put(DatabaseHelper.COL_BUDGET_MIN, budgetMin);
            p.put(DatabaseHelper.COL_BUDGET_MAX, budgetMax);
            p.put(DatabaseHelper.COL_PREFERRED_GENDER, prefGender);
            p.put(DatabaseHelper.COL_PREFERRED_AGE_MIN, prefAgeMin);
            p.put(DatabaseHelper.COL_PREFERRED_AGE_MAX, prefAgeMax);
            p.put(DatabaseHelper.COL_ABOUT, about);

            db.insertOrThrow(
                    DatabaseHelper.TABLE_STUDENT_PROFILES, null, p);

            for (String name : interests) {

                try (Cursor c = db.rawQuery(
                        "SELECT id FROM interests WHERE name = ?",
                        new String[]{name})) {

                    if (c.moveToFirst()) {
                        ContentValues link = new ContentValues();

                        link.put(DatabaseHelper.COL_STUDENT_ID, id);
                        link.put(DatabaseHelper.COL_INTEREST_ID, c.getLong(0));

                        db.insertWithOnConflict(
                                DatabaseHelper.TABLE_STUDENT_INTERESTS,
                                null,
                                link,
                                SQLiteDatabase.CONFLICT_IGNORE
                        );
                    }
                }
            }

            db.setTransactionSuccessful();
            return id;

        } finally {
            db.endTransaction();
        }
    }

    // Makes a student like the logged-in student.
    private static void addLike(
            SQLiteDatabase db, long studentId, long targetId) {

        if (studentId <= 0 || studentId == targetId) return;

        ContentValues like = new ContentValues();

        like.put(DatabaseHelper.COL_STUDENT_ID, studentId);
        like.put(DatabaseHelper.COL_TARGET_ID, targetId);
        like.put(DatabaseHelper.COL_DECISION, RoommateDao.LIKE);
        like.put(DatabaseHelper.COL_DECIDED_AT, "2026-12-05");

        db.insertWithOnConflict(
                DatabaseHelper.TABLE_ROOMMATE_DECISIONS,
                null,
                like,
                SQLiteDatabase.CONFLICT_IGNORE
        );
    }

    private static long idOf(SQLiteDatabase db, String firebaseUid) {

        try (Cursor c = db.rawQuery(
                "SELECT id FROM users WHERE firebase_uid = ?",
                new String[]{firebaseUid})) {

            return c.moveToFirst() ? c.getLong(0) : -1;
        }
    }

    private static boolean hasProfile(SQLiteDatabase db, long userId) {

        try (Cursor c = db.rawQuery(
                "SELECT 1 FROM student_profiles WHERE user_id = ?",
                new String[]{String.valueOf(userId)})) {

            return c.moveToFirst();
        }
    }
}
