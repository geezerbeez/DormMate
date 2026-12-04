package com.itismob.s02.group9.mco.dormmate;

import java.util.Calendar;

public class StudentProfile {

    private final int userId;

    // from users
    private String firstName, lastName, phone;
    private String coverKey; // profile picture; currently a drawable name, e.g. "img_roommateprofile"

    // from student_profiles
    private String birthDate; // ISO text ("YYYY-MM-DD") (written at sign-up)
    private String gender, course, university, preferredArea, preferredGender, about;
    private String preferredStayTerm; // 'Longterm', 'ShortTerm' or 'temporary' (DB CHECK); not on the screens yet
    private Integer budgetMin, budgetMax, preferredAgeMin, preferredAgeMax;
    private static final String[] STAY_TERM_VALUES = {"Longterm", "ShortTerm", "temporary"};
    public static final String[] STAY_TERM_LABELS = {"Long-term", "Short-term", "Temporary"};


    public StudentProfile(int userId) {
        this.userId = userId;
    }

    // since the birth_date is stored, age is computed for
    // returns null if there is no/unreadable birthdate.
    public Integer getAge() {
        if (birthDate == null || birthDate.trim().isEmpty()) return null;
        try {
            String[] p = birthDate.trim().split("-");
            Calendar dob = Calendar.getInstance();
            dob.set(Integer.parseInt(p[0]), Integer.parseInt(p[1]) - 1, Integer.parseInt(p[2]));
            Calendar now = Calendar.getInstance();
            int age = now.get(Calendar.YEAR) - dob.get(Calendar.YEAR);
            if (now.get(Calendar.DAY_OF_YEAR) < dob.get(Calendar.DAY_OF_YEAR)) age--;
            return age;
        } catch (RuntimeException e) { // wrong format (e.g., not YYYY-MM-DD)
            return null;
        }
    }

    // Profile completeness = filled-in items / total items. Single source of truth for both
    // the profile screen and the edit screen.
    public int getCompletionPercent() {
        String[] items = {gender, birthDate, course, university, preferredArea, preferredStayTerm, about, coverKey};
        int filled = 0;
        for (String item : items) {
            if (item != null && !item.trim().isEmpty()) filled++;
        }
        return Math.round(filled * 100f / items.length);
    }

    public String getFullName() {
        String first = firstName == null ? "" : firstName.trim();
        String last = lastName == null ? "" : lastName.trim();
        return (first + " " + last).trim();
    }

    public static String stayTermToLabel(String dbValue) {
        for (int i = 0; i < STAY_TERM_VALUES.length; i++) {
            if (STAY_TERM_VALUES[i].equals(dbValue)) return STAY_TERM_LABELS[i];
        }
        return "";
    }

    public static String stayTermToValue(String label) {
        for (int i = 0; i < STAY_TERM_LABELS.length; i++) {
            if (STAY_TERM_LABELS[i].equals(label)) return STAY_TERM_VALUES[i];
        }
        return null;
    }

    public int getUserId() { return userId; }

    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getCoverKey() { return coverKey; }
    public void setCoverKey(String coverKey) { this.coverKey = coverKey; }

    public String getBirthDate() { return birthDate; }
    public void setBirthDate(String birthDate) { this.birthDate = birthDate; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getCourse() { return course; }
    public void setCourse(String course) { this.course = course; }
    public String getUniversity() { return university; }
    public void setUniversity(String university) { this.university = university; }
    public String getPreferredArea() { return preferredArea; }
    public void setPreferredArea(String preferredArea) { this.preferredArea = preferredArea; }
    public String getPreferredGender() { return preferredGender; }
    public void setPreferredGender(String preferredGender) { this.preferredGender = preferredGender; }
    public String getPreferredStayTerm() { return preferredStayTerm; }
    public void setPreferredStayTerm(String preferredStayTerm) { this.preferredStayTerm = preferredStayTerm; }
    public String getAbout() { return about; }
    public void setAbout(String about) { this.about = about; }

    public Integer getBudgetMin() { return budgetMin; }
    public void setBudgetMin(Integer budgetMin) { this.budgetMin = budgetMin; }
    public Integer getBudgetMax() { return budgetMax; }
    public void setBudgetMax(Integer budgetMax) { this.budgetMax = budgetMax; }
    public Integer getPreferredAgeMin() { return preferredAgeMin; }
    public void setPreferredAgeMin(Integer preferredAgeMin) { this.preferredAgeMin = preferredAgeMin; }
    public Integer getPreferredAgeMax() { return preferredAgeMax; }
    public void setPreferredAgeMax(Integer preferredAgeMax) { this.preferredAgeMax = preferredAgeMax; }
}