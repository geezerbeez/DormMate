package com.itismob.s02.group9.mco.dormmate;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

public class RoommateFilter implements Serializable {
    public static final int AGE_MIN = 18, AGE_MAX = 30;
    public static final int BUDGET_MIN = 3000, BUDGET_MAX = 15000;

    Set<String> genders = new HashSet<>();
    Set<String> locations = new HashSet<>();
    Set<String> interests = new HashSet<>();
    int minAge = AGE_MIN, maxAge = AGE_MAX;
    int minBudget = BUDGET_MIN, maxBudget = BUDGET_MAX;

    boolean isActive() {
        return !genders.isEmpty() || !locations.isEmpty() || !interests.isEmpty()
                || ageFilterOn() || budgetFilterOn();
    }

    private boolean ageFilterOn() {
        return minAge != AGE_MIN || maxAge != AGE_MAX;
    }

    private boolean budgetFilterOn() {
        return minBudget != BUDGET_MIN || maxBudget != BUDGET_MAX;
    }

    boolean matches(Roommate r) {
        // Age and budget only count once the sliders were moved, so students outside the slider range
        // (or without a budget yet) aren't hidden by the defaults.
        if (ageFilterOn() && (r.age < minAge || r.age > maxAge)) return false;

        if (budgetFilterOn()
                && (!r.hasBudget() || r.budgetMax < minBudget || r.budgetMin > maxBudget)) return false;

        if (!genders.isEmpty() && !genders.contains(r.gender)) return false;
        if (!locations.isEmpty() && !locations.contains(r.area)) return false;

        return r.interests.containsAll(interests);   // has every selected interest
    }
}
