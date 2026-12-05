package com.itismob.s02.group9.mco.dormmate;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

/** Everything the student can narrow / sort the Explore list by. */
public class DormFilter implements Serializable {

    public static final int PRICE_MIN = 0;
    public static final int PRICE_MAX = 30000;   // slider maximum = "no upper limit"

    public String query = "";
    public int minPrice = PRICE_MIN;
    public int maxPrice = PRICE_MAX;
    /** null = any room type */
    public String roomType = null;
    public Set<String> amenities = new HashSet<>();

    /** Only the student's saved (hearted) dorms. */
    public boolean savedOnly = false;

    /**
     * Location reference: the user's current location ("Near me") or a place picked from the
     * search suggestions. NaN = none; distances are then measured to the student's campus.
     */
    public double refLat = Double.NaN;
    public double refLng = Double.NaN;
    /** Shown on the chip, e.g. "Near me" or "Near De La Salle University". */
    public String refLabel = null;
    /** Distance wording on each card, e.g. "from you". */
    public String refDistanceText = null;
    /** Only listings within this distance of the reference (0 = no limit, just sort by distance). */
    public double radiusKm = 0;

    public boolean hasReference() {
        return GeoUtils.isValid(refLat, refLng);
    }

    public void clearReference() {
        refLat = Double.NaN;
        refLng = Double.NaN;
        refLabel = null;
        refDistanceText = null;
        radiusKm = 0;
    }

    /** Number of active filters in the sheet (badge on the Filter button). */
    public int activeCount() {
        int n = 0;
        if (minPrice > PRICE_MIN || maxPrice < PRICE_MAX) n++;
        if (roomType != null) n++;
        n += amenities.size();
        return n;
    }
}
