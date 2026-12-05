package com.itismob.s02.group9.mco.dormmate;

import java.util.List;
import java.util.Locale;

// One student as shown on the roommate pages. Built by RoommateRepository from the database.
public class Roommate {
    String id;
    String name;
    int age;
    String gender;
    String course;
    String university;
    String area;
    int budgetMin;
    int budgetMax;
    String stayTerm;
    int compatibility;
    int budgetMatch;
    int interestMatch;
    int homeMatch;
    String about;
    String lookingFor;
    List<String> interests;
    String coverKey;
    int photoRes;

    Roommate(String id, String name, int age, String gender, String course, String university,
             String area, int budgetMin, int budgetMax, String stayTerm,
             int compatibility, int budgetMatch, int interestMatch, int homeMatch,
             String about, String lookingFor, List<String> interests,
             String coverKey, int photoRes) {
        this.id = id;
        this.name = name;
        this.age = age;
        this.gender = gender;
        this.course = course;
        this.university = university;
        this.area = area;
        this.budgetMin = budgetMin;
        this.budgetMax = budgetMax;
        this.stayTerm = stayTerm;
        this.compatibility = compatibility;
        this.budgetMatch = budgetMatch;
        this.interestMatch = interestMatch;
        this.homeMatch = homeMatch;
        this.about = about;
        this.lookingFor = lookingFor;
        this.interests = interests;
        this.coverKey = coverKey;
        this.photoRes = photoRes;
    }

    boolean hasBudget() {
        return budgetMax > 0;
    }

    String courseLabel() {
        StringBuilder label = new StringBuilder();
        if (course != null && !course.isEmpty()) label.append(course);
        if (university != null && !university.isEmpty()) {
            if (label.length() > 0) label.append(" • ");
            label.append(university);
        }
        return label.length() == 0 ? "Course not set" : label.toString();
    }

    String areaLabel() {
        return area == null || area.isEmpty() ? "Not set" : area;
    }

    String stayTermLabel() {
        return stayTerm == null || stayTerm.isEmpty() ? "Not set" : stayTerm;
    }

    String budgetLabel() {
        return String.format(Locale.US, "₱%,d-₱%,d/month", budgetMin, budgetMax);
    }

    String budgetShort() {
        if (!hasBudget()) return "Not set";
        return "₱" + shortK(budgetMin) + "-₱" + shortK(budgetMax);
    }

    private static String shortK(int value) {
        return value % 1000 == 0
                ? (value / 1000) + "k"
                : String.format(Locale.US, "%.1fk", value / 1000f);
    }

    String compatibilityLabel() {
        return compatibility + "% compatible";
    }

    // Lowest compatibility % that gets each label. Below GOOD_FIT there is no label at all.
    static final int EXCELLENT_FIT = 90, GREAT_FIT = 75, GOOD_FIT = 60;

    String fitLabel() {
        if (compatibility >= EXCELLENT_FIT) return "Excellent fit";
        if (compatibility >= GREAT_FIT) return "Great fit";
        if (compatibility >= GOOD_FIT) return "Good fit";
        return "";
    }
}
