package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseUtils;
import android.database.sqlite.SQLiteDatabase;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class RoommateDao {
    public static final String LIKE = "LIKE";
    public static final String PASS = "PASS";

    private final DatabaseHelper helper;

    public RoommateDao(Context context) {
        helper = DatabaseHelper.getInstance(context);
    }

    // Saves a LIKE or PASS. If the student already decided on this person, it is overwritten.
    public void saveDecision(long studentId, long targetId, String decision) {
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COL_STUDENT_ID, studentId);
        values.put(DatabaseHelper.COL_TARGET_ID, targetId);
        values.put(DatabaseHelper.COL_DECISION, decision);
        values.put(DatabaseHelper.COL_DECIDED_AT, today());

        SQLiteDatabase db = helper.getWritableDatabase();
        db.insertWithOnConflict(DatabaseHelper.TABLE_ROOMMATE_DECISIONS, null, values,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    // Saves a LIKE and tells you if it created a match.
    public boolean likeStudent(long studentId, long targetId) {
        saveDecision(studentId, targetId, LIKE);
        return isMatch(studentId, targetId);
    }

    public void passStudent(long studentId, long targetId) {
        saveDecision(studentId, targetId, PASS);
    }

    public boolean isMatch(long studentId, long otherId) {
        // The view always stores the smaller id first
        long userOne = Math.min(studentId, otherId);
        long userTwo = Math.max(studentId, otherId);

        SQLiteDatabase db = helper.getReadableDatabase();
        long count = DatabaseUtils.queryNumEntries(db, DatabaseHelper.VIEW_ROOMMATE_MATCHES,
                "user_one_id = ? AND user_two_id = ?",
                new String[]{String.valueOf(userOne), String.valueOf(userTwo)});
        return count > 0;
    }

    // Students this student has not liked or passed yet (the swipe deck).
    public Cursor listCandidates(long studentId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String id = String.valueOf(studentId);
        String sql = "SELECT u.*, p.* "
                + "FROM users u "
                + "JOIN student_profiles p ON p.user_id = u.id "
                + "WHERE u.id <> ? "
                + "AND u.id NOT IN (SELECT target_id FROM roommate_decisions WHERE student_id = ?)";
        return db.rawQuery(sql, new String[]{id, id});
    }

    // Students this student passed on earlier (shown again when the swipe deck runs out).
    public Cursor listPassed(long studentId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String sql = "SELECT u.*, p.* "
                + "FROM users u "
                + "JOIN student_profiles p ON p.user_id = u.id "
                + "JOIN roommate_decisions d ON d.target_id = u.id "
                + "WHERE d.student_id = ? AND d.decision = 'PASS' "
                + "ORDER BY d.decided_at DESC";
        return db.rawQuery(sql, new String[]{String.valueOf(studentId)});
    }

    // The people this student matched with, newest first.
    public Cursor listMatches(long studentId) {
        SQLiteDatabase db = helper.getReadableDatabase();
        String id = String.valueOf(studentId);
        String sql = "SELECT m.matched_at, u.id AS partner_id, u.first_name, u.last_name, u.cover_key "
                + "FROM roommate_matches m "
                + "JOIN users u ON u.id = CASE WHEN m.user_one_id = ? "
                + "THEN m.user_two_id ELSE m.user_one_id END "
                + "WHERE m.user_one_id = ? OR m.user_two_id = ? "
                + "ORDER BY m.matched_at DESC";
        return db.rawQuery(sql, new String[]{id, id, id});
    }

    // The table needs the date as yyyy-MM-dd * MAKE SURE PHILIPPINES
    private String today() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("Asia/Manila"));
        return format.format(new Date());
    }
}
