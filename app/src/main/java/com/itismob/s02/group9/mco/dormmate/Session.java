package com.itismob.s02.group9.mco.dormmate;

import android.content.Context;
import android.database.Cursor;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Who is logged in? Firebase Auth still handles the login itself, and keeps the user signed in
 * between launches; this maps that account to the local SQLite users row (id + role).
 * LogIn already passes USER_ID to the next screen, but fragments and deeper screens just ask here.
 */
public final class Session {

    private static String cachedFirebaseUid;
    private static long cachedUserId = -1;
    private static String cachedRole;

    private Session() { }

    /** Local users.id of the logged-in account, or -1 if nobody is logged in / no local row. */
    public static synchronized long userId(Context ctx) {
        resolve(ctx);
        return cachedUserId;
    }

    /** "STUDENT", "LANDLORD", or null. */
    public static synchronized String role(Context ctx) {
        resolve(ctx);
        return cachedRole;
    }

    public static boolean isLandlord(Context ctx) { return "LANDLORD".equals(role(ctx)); }

    public static boolean isStudent(Context ctx) { return "STUDENT".equals(role(ctx)); }

    /** Call after sign-out. */
    public static synchronized void clear() {
        cachedFirebaseUid = null;
        cachedUserId = -1;
        cachedRole = null;
    }

    /** The student's university (from their profile), used as the "campus" for commute times. Null if unknown. */
    public static String universityName(Context ctx) {
        long id = userId(ctx);
        if (id < 0 || !isStudent(ctx)) return null;
        try (Cursor c = new StudentDao(ctx).findById(id)) {
            if (c.moveToFirst()) {
                int col = c.getColumnIndex(DatabaseHelper.COL_UNIVERSITY);
                if (col >= 0 && !c.isNull(col)) {
                    String u = c.getString(col).trim();
                    return u.isEmpty() ? null : u;
                }
            }
        }
        return null;
    }

    private static void resolve(Context ctx) {
        FirebaseUser fu = FirebaseAuth.getInstance().getCurrentUser();
        if (fu == null) {
            clear();
            return;
        }
        String uid = fu.getUid();
        if (uid.equals(cachedFirebaseUid) && cachedUserId >= 0) return;

        cachedFirebaseUid = uid;
        cachedUserId = -1;
        cachedRole = null;
        try (Cursor c = new UsersDao(ctx.getApplicationContext()).findByFirebaseUid(uid)) {
            if (c.moveToFirst()) {
                cachedUserId = c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ID));
                cachedRole = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ROLE));
            }
        }
    }
}
