package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class StudentProfileDao {

    private final DatabaseHelper helper;
    private final UsersDao usersDao;

    public StudentProfileDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
        usersDao = new UsersDao(context);
    }

    // READ: users + student_profiles for one user. Returns null if the user does not exist.
    public StudentProfile getProfile(int userId) {
        SQLiteDatabase db = helper.getReadableDatabase();

        // LEFT JOIN: a user with no student_profiles row yet still comes back (profile fields null)
        String sql = "SELECT u." + DatabaseHelper.COL_FIRST_NAME
                + ", u." + DatabaseHelper.COL_LAST_NAME
                + ", u." + DatabaseHelper.COL_PHONE
                + ", u." + DatabaseHelper.COL_COVER_KEY
                + ", sp." + DatabaseHelper.COL_BIRTH_DATE
                + ", sp." + DatabaseHelper.COL_GENDER
                + ", sp." + DatabaseHelper.COL_COURSE
                + ", sp." + DatabaseHelper.COL_UNIVERSITY
                + ", sp." + DatabaseHelper.COL_PREFERRED_AREA
                + ", sp." + DatabaseHelper.COL_PREFERRED_STAY_TERM
                + ", sp." + DatabaseHelper.COL_BUDGET_MIN
                + ", sp." + DatabaseHelper.COL_BUDGET_MAX
                + ", sp." + DatabaseHelper.COL_PREFERRED_GENDER
                + ", sp." + DatabaseHelper.COL_PREFERRED_AGE_MIN
                + ", sp." + DatabaseHelper.COL_PREFERRED_AGE_MAX
                + ", sp." + DatabaseHelper.COL_ABOUT
                + " FROM " + DatabaseHelper.TABLE_USERS + " u"
                + " LEFT JOIN " + DatabaseHelper.TABLE_STUDENT_PROFILES + " sp ON sp."
                + DatabaseHelper.COL_USER_ID + " = u." + DatabaseHelper.COL_ID
                + " WHERE u." + DatabaseHelper.COL_ID + " = ?";

        try (Cursor c = db.rawQuery(sql, new String[]{String.valueOf(userId)})) {
            if (!c.moveToFirst()) return null;

            StudentProfile p = new StudentProfile(userId);
            p.setFirstName(str(c, DatabaseHelper.COL_FIRST_NAME));
            p.setLastName(str(c, DatabaseHelper.COL_LAST_NAME));
            p.setPhone(str(c, DatabaseHelper.COL_PHONE));
            p.setCoverKey(str(c, DatabaseHelper.COL_COVER_KEY));
            p.setBirthDate(str(c, DatabaseHelper.COL_BIRTH_DATE));
            p.setGender(str(c, DatabaseHelper.COL_GENDER));
            p.setCourse(str(c, DatabaseHelper.COL_COURSE));
            p.setUniversity(str(c, DatabaseHelper.COL_UNIVERSITY));
            p.setPreferredArea(str(c, DatabaseHelper.COL_PREFERRED_AREA));
            p.setPreferredStayTerm(str(c, DatabaseHelper.COL_PREFERRED_STAY_TERM));
            p.setBudgetMin(integer(c, DatabaseHelper.COL_BUDGET_MIN));
            p.setBudgetMax(integer(c, DatabaseHelper.COL_BUDGET_MAX));
            p.setPreferredGender(str(c, DatabaseHelper.COL_PREFERRED_GENDER));
            p.setPreferredAgeMin(integer(c, DatabaseHelper.COL_PREFERRED_AGE_MIN));
            p.setPreferredAgeMax(integer(c, DatabaseHelper.COL_PREFERRED_AGE_MAX));
            p.setAbout(str(c, DatabaseHelper.COL_ABOUT));
            return p;
        }
    }

    // UPDATE (or create the student_profiles row if it doesn't exist yet).
    // Writes cover_key to users (through UsersDao) and the editable fields to student_profiles,
    // in one transaction. Returns false if the user doesn't exist or a DB constraint rejects it.
    public boolean saveProfile(StudentProfile p) {
        SQLiteDatabase db = helper.getWritableDatabase();

        ContentValues userChanges = new ContentValues();
        userChanges.put(DatabaseHelper.COL_COVER_KEY, p.getCoverKey());

        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_GENDER, p.getGender());
        v.put(DatabaseHelper.COL_COURSE, p.getCourse());
        v.put(DatabaseHelper.COL_UNIVERSITY, p.getUniversity());
        v.put(DatabaseHelper.COL_PREFERRED_AREA, p.getPreferredArea());
        v.put(DatabaseHelper.COL_PREFERRED_STAY_TERM, p.getPreferredStayTerm());
        v.put(DatabaseHelper.COL_BUDGET_MIN, p.getBudgetMin());
        v.put(DatabaseHelper.COL_BUDGET_MAX, p.getBudgetMax());
        v.put(DatabaseHelper.COL_PREFERRED_GENDER, p.getPreferredGender());
        v.put(DatabaseHelper.COL_PREFERRED_AGE_MIN, p.getPreferredAgeMin());
        v.put(DatabaseHelper.COL_PREFERRED_AGE_MAX, p.getPreferredAgeMax());
        v.put(DatabaseHelper.COL_ABOUT, p.getAbout());

        db.beginTransaction();
        try {
            if (usersDao.updateUser(p.getUserId(), userChanges) == 0) {
                return false; // no such user (finally rolls the transaction back)
            }

            int rows = db.update(DatabaseHelper.TABLE_STUDENT_PROFILES, v,
                    DatabaseHelper.COL_USER_ID + " = ?",
                    new String[]{String.valueOf(p.getUserId())});
            if (rows == 0) { // no profile row yet -> create it
                v.put(DatabaseHelper.COL_USER_ID, p.getUserId());
                db.insertOrThrow(DatabaseHelper.TABLE_STUDENT_PROFILES, null, v);
            }
            db.setTransactionSuccessful();
            return true;
        } catch (SQLiteConstraintException e) {
            return false;
        } finally {
            db.endTransaction();
        }
    }

    // FOR TESTING ONLY: the seeder only has interests and universities, so this makes one student.
    public void ensureDemoProfile() {
        SQLiteDatabase db = helper.getWritableDatabase();

        ContentValues u = new ContentValues();
        u.put(DatabaseHelper.COL_ID, 1);
        u.put(DatabaseHelper.COL_ROLE, "STUDENT");
        u.put(DatabaseHelper.COL_FIRST_NAME, "Maya");
        u.put(DatabaseHelper.COL_LAST_NAME, "Santos");
        u.put(DatabaseHelper.COL_COVER_KEY, "img_roommateprofile");
        db.insertWithOnConflict(DatabaseHelper.TABLE_USERS, null, u, SQLiteDatabase.CONFLICT_IGNORE);

        ContentValues s = new ContentValues();
        s.put(DatabaseHelper.COL_USER_ID, 1);
        s.put(DatabaseHelper.COL_BIRTH_DATE, "2006-03-14");
        s.put(DatabaseHelper.COL_GENDER, "Female");
        s.put(DatabaseHelper.COL_COURSE, "BA Communication");
        s.put(DatabaseHelper.COL_UNIVERSITY, "De La Salle University"); // must match the seeded name
        s.put(DatabaseHelper.COL_PREFERRED_AREA, "Katipunan · UP Diliman · Teacher's Village");
        s.put(DatabaseHelper.COL_BUDGET_MIN, 6000);
        s.put(DatabaseHelper.COL_BUDGET_MAX, 10000);
        s.put(DatabaseHelper.COL_PREFERRED_GENDER, "No preference");
        s.put(DatabaseHelper.COL_PREFERRED_AGE_MIN, 18);
        s.put(DatabaseHelper.COL_PREFERRED_AGE_MAX, 30);
        s.put(DatabaseHelper.COL_ABOUT, "I value clear communication, shared chores, and a calm home for studying.");
        s.put(DatabaseHelper.COL_PREFERRED_STAY_TERM, "Longterm");
        db.insertWithOnConflict(DatabaseHelper.TABLE_STUDENT_PROFILES, null, s, SQLiteDatabase.CONFLICT_IGNORE);
    }

    private static String str(Cursor c, String col) {
        return c.getString(c.getColumnIndexOrThrow(col));
    }

    private static Integer integer(Cursor c, String col) {
        int i = c.getColumnIndexOrThrow(col);
        return c.isNull(i) ? null : c.getInt(i);
    }

    public static final int NO_USER = -1;

    // users.id for the signed-in Firebase account, or NO_USER if nobody is signed in or the account
    // has no row in the users table. (It used to fall back to the demo user 1, which made the app act as Maya.)
    public int currentUserId() {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser != null) {
            try (Cursor c = usersDao.findByFirebaseUid(firebaseUser.getUid())) {
                if (c.moveToFirst()) {
                    return c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_ID));
                }
            }
        }
        return NO_USER;
    }
}