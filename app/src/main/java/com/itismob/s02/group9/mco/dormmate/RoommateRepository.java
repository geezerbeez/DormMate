package com.itismob.s02.group9.mco.dormmate;

import android.annotation.SuppressLint;
import android.content.Context;
import android.database.Cursor;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

// Make Roommate objects for the roommate pages from RoommateDao, StudentDao, InterestDao
// Scores each one against the logged-in student's own profile.
public class RoommateRepository {

    private static final int UNKNOWN = -1;

    private final Context context;
    private final RoommateDao roommateDao;
    private final StudentDao studentDao;
    private final InterestDao interestDao;

    public RoommateRepository(Context context) {
        this.context = context.getApplicationContext();
        this.roommateDao = new RoommateDao(this.context);
        this.studentDao = new StudentDao(this.context);
        this.interestDao = new InterestDao(this.context);
    }

    public List<Roommate> loadDeck(long myId) {
        try (Cursor cursor = roommateDao.listCandidates(myId)) {
            return readAll(cursor, loadMe(myId));
        }
    }

    public List<Roommate> loadPassed(long myId) {
        try (Cursor cursor = roommateDao.listPassed(myId)) {
            return readAll(cursor, loadMe(myId));
        }
    }

    public boolean hasPassed(long myId) {
        try (Cursor cursor = roommateDao.listPassed(myId)) {
            return cursor.getCount() > 0;
        }
    }

    @Nullable
    public Roommate loadById(long myId, long studentId) {
        Me me = loadMe(myId);
        try (Cursor cursor = studentDao.findById(studentId)) {
            return cursor.moveToFirst() ? toRoommate(cursor, me) : null;
        }
    }

    public RoommateFilter preferenceFilter(long myId) {
        RoommateFilter filter = new RoommateFilter();
        try (Cursor c = studentDao.findById(myId)) {
            if (!c.moveToFirst()) return filter;

            String preferredGender = text(c, DatabaseHelper.COL_PREFERRED_GENDER);
            if (preferredGender != null && !"No preference".equals(preferredGender)) {
                filter.genders.add(preferredGender);   // "Male" or "Female"
            }

            Integer ageMin = integer(c, DatabaseHelper.COL_PREFERRED_AGE_MIN);
            Integer ageMax = integer(c, DatabaseHelper.COL_PREFERRED_AGE_MAX);
            if (ageMin != null && ageMax != null) {
                filter.minAge = clamp(ageMin, RoommateFilter.AGE_MIN);
                filter.maxAge = clamp(ageMax, filter.minAge);
            }
        }
        return filter;
    }

    private List<Roommate> readAll(Cursor cursor, Me me) {
        List<Roommate> list = new ArrayList<>();
        while (cursor.moveToNext()) {
            list.add(toRoommate(cursor, me));
        }
        list.sort((a, b) -> Integer.compare(b.compatibility, a.compatibility));
        return list;
    }


    // Logged In Student
    private static class Me {
        Integer budgetMin, budgetMax;
        String area, stayTerm;
        Set<String> interests = new HashSet<>();
    }

    private Me loadMe(long myId) {
        Me me = new Me();
        try (Cursor c = studentDao.findById(myId)) {
            if (c.moveToFirst()) {
                me.budgetMin = integer(c, DatabaseHelper.COL_BUDGET_MIN);
                me.budgetMax = integer(c, DatabaseHelper.COL_BUDGET_MAX);
                me.area = text(c, DatabaseHelper.COL_PREFERRED_AREA);
                me.stayTerm = text(c, DatabaseHelper.COL_PREFERRED_STAY_TERM);
            }
        }
        me.interests.addAll(interestNames(myId));
        return me;
    }

    private List<String> interestNames(long studentId) {
        List<String> names = new ArrayList<>();
        try (Cursor c = interestDao.listForStudent(studentId)) {
            int nameColumn = c.getColumnIndexOrThrow(DatabaseHelper.COL_NAME);
            while (c.moveToNext()) {
                names.add(c.getString(nameColumn));
            }
        }
        return names;
    }

    private Roommate toRoommate(Cursor c, Me me) {
        long id = c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ID));
        String firstName = text(c, DatabaseHelper.COL_FIRST_NAME);
        String coverKey = text(c, DatabaseHelper.COL_COVER_KEY);

        String gender = text(c, DatabaseHelper.COL_GENDER);
        String course = text(c, DatabaseHelper.COL_COURSE);
        String university = text(c, DatabaseHelper.COL_UNIVERSITY);
        String area = text(c, DatabaseHelper.COL_PREFERRED_AREA);
        String stayTerm = text(c, DatabaseHelper.COL_PREFERRED_STAY_TERM);
        Integer budgetMin = integer(c, DatabaseHelper.COL_BUDGET_MIN);
        Integer budgetMax = integer(c, DatabaseHelper.COL_BUDGET_MAX);
        String about = text(c, DatabaseHelper.COL_ABOUT);

        List<String> interests = interestNames(id);

        int budgetMatch = budgetScore(me, budgetMin, budgetMax);
        int interestMatch = interestScore(me, interests);
        int homeMatch = homeScore(me, area, stayTerm);


        int weighted = 0, weights = 0;
        if (budgetMatch != UNKNOWN) { weighted += budgetMatch * 30; weights += 30; }
        if (interestMatch != UNKNOWN) { weighted += interestMatch * 40; weights += 40; }
        if (homeMatch != UNKNOWN) { weighted += homeMatch * 30; weights += 30; }
        int compatibility = weights == 0 ? 0 : weighted / weights;

        return new Roommate(
                String.valueOf(id),
                firstName == null ? "" : firstName,
                ageFrom(text(c, DatabaseHelper.COL_BIRTH_DATE)),
                gender == null ? "" : gender,
                course == null ? "" : course,
                university == null ? "" : university,
                area == null ? "" : area,
                budgetMin == null ? 0 : budgetMin,
                budgetMax == null ? 0 : budgetMax,
                StudentProfile.stayTermToLabel(stayTerm),
                compatibility,
                Math.max(0, budgetMatch), Math.max(0, interestMatch), Math.max(0, homeMatch),
                about == null || about.trim().isEmpty() ? "Not set" : about,
                lookingFor(c),
                interests,
                coverKey,
                drawableFor(coverKey));
    }


    private static int budgetScore(Me me, @Nullable Integer budgetMin, @Nullable Integer budgetMax) {
        if (me.budgetMin == null || me.budgetMax == null || budgetMin == null || budgetMax == null) {
            return UNKNOWN;
        }
        int overlap = Math.min(me.budgetMax, budgetMax) - Math.max(me.budgetMin, budgetMin);
        if (overlap < 0) return 0;

        int narrower = Math.min(me.budgetMax - me.budgetMin, budgetMax - budgetMin);
        if (narrower <= 0) return 100;
        return Math.min(100, overlap * 100 / narrower);
    }


    private static int interestScore(Me me, List<String> interests) {
        if (me.interests.isEmpty() || interests.isEmpty()) return UNKNOWN;

        Set<String> shared = new HashSet<>(interests);
        shared.retainAll(me.interests);
        return shared.size() * 100 / Math.min(me.interests.size(), interests.size());
    }


    private static int homeScore(Me me, @Nullable String area, @Nullable String stayTerm) {
        int known = 0, same = 0;
        if (me.area != null && area != null) {
            known++;
            if (me.area.equals(area)) same++;
        }
        if (me.stayTerm != null && stayTerm != null) {
            known++;
            if (me.stayTerm.equals(stayTerm)) same++;
        }
        return known == 0 ? UNKNOWN : same * 100 / known;
    }


    private static String lookingFor(Cursor c) {
        List<String> parts = new ArrayList<>();

        String preferredGender = text(c, DatabaseHelper.COL_PREFERRED_GENDER);
        if (preferredGender != null) {
            parts.add("No preference".equals(preferredGender)
                    ? "Any gender" : preferredGender + " roommates");
        }

        Integer ageMin = integer(c, DatabaseHelper.COL_PREFERRED_AGE_MIN);
        Integer ageMax = integer(c, DatabaseHelper.COL_PREFERRED_AGE_MAX);
        if (ageMin != null && ageMax != null) {
            parts.add(ageMin + "–" + ageMax);
        }

        if (parts.isEmpty()) return "Not set";

        StringBuilder joined = new StringBuilder(parts.get(0));
        for (int i = 1; i < parts.size(); i++) joined.append(" • ").append(parts.get(i));
        return joined.toString();
    }

    @SuppressLint("DiscouragedApi")
    private int drawableFor(@Nullable String coverKey) {
        if (coverKey == null || coverKey.startsWith("file:")) return 0;
        return context.getResources().getIdentifier(coverKey, "drawable", context.getPackageName());
    }


    private static int ageFrom(@Nullable String birthDate) {
        if (birthDate == null) return 0;
        try {
            String[] parts = birthDate.trim().split("-");
            int year = Integer.parseInt(parts[0]);
            int month = Integer.parseInt(parts[1]);
            int day = Integer.parseInt(parts[2]);

            Calendar now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Manila"));
            int age = now.get(Calendar.YEAR) - year;
            int nowMonth = now.get(Calendar.MONTH) + 1;
            if (nowMonth < month || (nowMonth == month && now.get(Calendar.DAY_OF_MONTH) < day)) {
                age--;
            }
            return age;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static int clamp(int value, int min) {
        return Math.max(min, Math.min(RoommateFilter.AGE_MAX, value));
    }

    private static String text(Cursor c, String column) {
        int index = c.getColumnIndexOrThrow(column);
        return c.isNull(index) ? null : c.getString(index);
    }

    private static Integer integer(Cursor c, String column) {
        int index = c.getColumnIndexOrThrow(column);
        return c.isNull(index) ? null : c.getInt(index);
    }
}
