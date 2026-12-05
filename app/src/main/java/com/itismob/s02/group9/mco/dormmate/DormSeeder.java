package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Fills an EMPTY database with 6 sample dormitories (once) so the Explore page, map and details page
 * have something to show during development and the demo. The demo listings belong to a demo landlord.
 *
 * To log in as that landlord: create a user in Firebase Console -> Authentication, copy its UID,
 * and paste it into DEMO_LANDLORD_FIREBASE_UID below (then clear the app's data once).
 * Positions are approximate and the dorms are fictional.
 */
public final class DormSeeder {

    /** Replace with the Firebase UID of a real Firebase Auth account to log in as the demo landlord. */
    public static final String DEMO_LANDLORD_FIREBASE_UID = "I9nOzVmYyuVojRNOp1nWOVtkgof2";

    private static final String PLACEHOLDER_UID = "demo_landlord";
    private static final long DEMO_LANDLORD_ROW_ID = 1000;
    private static final String PREFS = "dorm_seed";
    private static final String KEY_SEEDED = "seeded_v1";

    private DormSeeder() { }

    public static synchronized void seedIfNeeded(Context ctx) {
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        UsersDao users = new UsersDao(ctx);

        // The owner row is kept in sync with the constant above, even after the first seeding.
        long ownerId = ensureDemoLandlord(users);

        if (prefs.getBoolean(KEY_SEEDED, false)) return;
        DormDao dao = new DormDao(ctx);
        DormGeoDao geo = new DormGeoDao(ctx);
        if (dao.countAll() > 0) {                      // someone already has real data - leave it alone
            prefs.edit().putBoolean(KEY_SEEDED, true).apply();
            return;
        }

        for (Sample s : samples()) {
            ContentValues v = new ContentValues();
            v.put(DatabaseHelper.COL_OWNER_ID, ownerId);
            v.put(DatabaseHelper.COL_NAME, s.name);
            v.put(DatabaseHelper.COL_ADDRESS, s.address);
            v.put(DatabaseHelper.COL_DESCRIPTION, s.description);
            v.put(DatabaseHelper.COL_ROOM_TYPE, s.type);
            v.put(DatabaseHelper.COL_MONTHLY_PRICE, s.price);
            v.put(DatabaseHelper.COL_DEPOSIT, s.deposit);
            v.put(DatabaseHelper.COL_ADVANCE_MONTHS, s.advance);
            v.put(DatabaseHelper.COL_LEASE_TERM, s.lease);
            v.put(DatabaseHelper.COL_TOTAL_SLOTS, s.total);
            v.put(DatabaseHelper.COL_AVAILABLE_SLOTS, s.available);
            v.put(DatabaseHelper.COL_ROOMMATE_COUNT, s.roommates);
            v.put(DatabaseHelper.COL_BED_COUNT, s.beds);
            v.put(DatabaseHelper.COL_BATH_COUNT, s.baths);
            v.put(DatabaseHelper.COL_LATITUDE, s.lat);
            v.put(DatabaseHelper.COL_LONGITUDE, s.lng);
            v.put(DatabaseHelper.COL_CONTACT_NAME, s.contactName);
            v.put(DatabaseHelper.COL_CONTACT_PHONE, s.contactPhone);
            v.put(DatabaseHelper.COL_CONTACT_EMAIL, s.contactEmail);

            long dormId = dao.insertDorm(v, Arrays.asList(s.photos), Arrays.asList(s.amenities), Arrays.asList(s.rules));

            // Demo landmarks (fetched_at = 0 means "stale": replaced by real OpenStreetMap results the first time the dorm is opened online).
            List<Dorm.Spot> spots = new ArrayList<>();
            for (Object[] sp : s.spots) {
                spots.add(new Dorm.Spot((String) sp[0], (String) sp[1], Double.NaN, Double.NaN, (Integer) sp[2]));
            }
            geo.replaceSpots(dormId, spots, 0);
        }
        prefs.edit().putBoolean(KEY_SEEDED, true).apply();
    }

    private static long ensureDemoLandlord(UsersDao users) {
        // 1) already there under the configured uid
        try (Cursor c = users.findByFirebaseUid(DEMO_LANDLORD_FIREBASE_UID)) {
            if (c.moveToFirst()) return c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ID));
        }
        // 2) there under the placeholder uid, and a real uid was configured later -> re-point it
        if (!PLACEHOLDER_UID.equals(DEMO_LANDLORD_FIREBASE_UID)) {
            try (Cursor c = users.findByFirebaseUid(PLACEHOLDER_UID)) {
                if (c.moveToFirst()) {
                    long id = c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ID));
                    ContentValues v = new ContentValues();
                    v.put(DatabaseHelper.COL_FIREBASE_UID, DEMO_LANDLORD_FIREBASE_UID);
                    users.updateUser(id, v);
                    return id;
                }
            }
        }
        // 3) first run. The id is fixed and high on purpose: StudentProfileDao.ensureDemoProfile() creates a
        //    demo student with users.id = 1, and the two must never share a row.
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_ID, DEMO_LANDLORD_ROW_ID);
        v.put(DatabaseHelper.COL_FIREBASE_UID, DEMO_LANDLORD_FIREBASE_UID);
        v.put(DatabaseHelper.COL_FIRST_NAME, "Demo");
        v.put(DatabaseHelper.COL_LAST_NAME, "Landlord");
        v.put(DatabaseHelper.COL_PHONE, "09171234567");
        return users.insertLandlord(v);
    }

    // ---- sample listings ---------------------------------------------------------------

    private static class Sample {
        String name, address, type, lease, description, contactName, contactPhone, contactEmail;
        int price, deposit, advance, total, available, roommates, beds, baths;
        double lat, lng;
        String[] photos, amenities, rules;
        Object[][] spots;
    }

    private static Sample sample(String name, String address, String type, int price, int deposit, int advance,
                                 String lease, int total, int available, int roommates, int beds, int baths,
                                 double lat, double lng, String[] photos, String description,
                                 String[] amenities, String[] rules, Object[][] spots,
                                 String contactName, String contactPhone, String contactEmail) {
        Sample s = new Sample();
        s.name = name; s.address = address; s.type = type; s.price = price; s.deposit = deposit;
        s.advance = advance; s.lease = lease; s.total = total; s.available = available;
        s.roommates = roommates; s.beds = beds; s.baths = baths; s.lat = lat; s.lng = lng;
        s.photos = photos; s.description = description; s.amenities = amenities; s.rules = rules;
        s.spots = spots; s.contactName = contactName; s.contactPhone = contactPhone; s.contactEmail = contactEmail;
        return s;
    }

    private static String[] photos(int... n) {
        String[] out = new String[n.length];
        for (int i = 0; i < n.length; i++) out[i] = DormImageStore.PREFIX_RES + "dorm_photo_" + n[i];
        return out;
    }

    private static List<Sample> samples() {
        List<Sample> l = new ArrayList<>();
        l.add(sample("1 Bedroom with Skyline View", "SM Green Residences, Taft, Manila", Dorm.TYPE_SOLO,
                8500, 8500, 1, "8 - 12 mo", 1, 1, 0, 1, 1, 14.5634, 120.9942, photos(1, 7, 5),
                "Bright 1-bedroom unit on a high floor with a city skyline view. Fully furnished with a bed, study desk, and wardrobe. Ideal for a student who wants a quiet space close to campus.",
                new String[]{"WiFi", "Study Area", "24/7 Security", "Gym", "Aircon", "Water"},
                new String[]{"No smoking inside the unit", "Visitors until 9:00 PM", "Quiet hours 10 PM - 6 AM", "Keep common areas clean"},
                new Object[][]{{"LRT Vito Cruz Station", "transit", 250}, {"Kuya J Restaurant", "food", 300}, {"McDonald's Taft", "food", 60}, {"Jollibee Taft", "food", 80}},
                "Maria Santos", "09171234567", "maria.santos@example.com"));
        l.add(sample("Casa Verde Dormitory", "Fidel Reyes St., Malate, Manila", Dorm.TYPE_BEDSPACE,
                4200, 4200, 1, "6 - 12 mo", 8, 3, 5, 6, 2, 14.5668, 120.9921, photos(2, 4, 6),
                "Affordable bedspaces in a student-only dormitory. Bunk beds with personal lockers, shared kitchen, and a common study lounge. Curfew is observed for everyone's safety.",
                new String[]{"WiFi", "Water", "Study Area", "Laundry", "Kitchen", "24/7 Security"},
                new String[]{"Curfew at 11:00 PM", "No overnight guests", "No cooking after 9:00 PM", "Lights out by midnight"},
                new Object[][]{{"LRT Quirino Station", "transit", 480}, {"Robinsons Place Manila", "shop", 700}, {"Mang Inasal Malate", "food", 200}},
                "Mang Rodel", "09281234567", "casaverde.dorm@example.com"));
        l.add(sample("Archer's Place Shared Room", "Agno St., Taft, Manila", Dorm.TYPE_SHARED,
                6500, 6500, 2, "10 - 12 mo", 4, 2, 1, 2, 1, 14.5640, 120.9935, photos(4, 3, 2),
                "Shared room for two with separate beds, personal desks, and an aircon. A quiet, study-friendly building a short walk from the university gate.",
                new String[]{"WiFi", "Aircon", "Water", "Study Area", "Laundry"},
                new String[]{"No pets", "No smoking", "Visitors in the lobby only", "Respect quiet hours"},
                new Object[][]{{"LRT Vito Cruz Station", "transit", 400}, {"7-Eleven Agno", "shop", 50}, {"Coffee Project Taft", "food", 240}},
                "Ana Villanueva", "09191234567", "archers.place@example.com"));
        l.add(sample("Hillcrest Residences Studio", "Pablo Ocampo St., Malate, Manila", Dorm.TYPE_SOLO,
                11800, 23600, 2, "12 mo", 1, 1, 0, 1, 1, 14.5605, 120.9945, photos(6, 7, 1),
                "Modern studio condo with a kitchenette, balcony, and building amenities. Great for students or interns who prefer full privacy.",
                new String[]{"WiFi", "Aircon", "Water", "Kitchen", "Gym", "Parking", "Elevator", "24/7 Security"},
                new String[]{"No parties", "No smoking inside", "Max 2 occupants", "Pets not allowed"},
                new Object[][]{{"LRT Pedro Gil Station", "transit", 400}, {"Robinsons Place Manila", "shop", 550}},
                "Hillcrest Leasing", "09351234567", "leasing.hillcrest@example.com"));
        l.add(sample("Malate Garden Suites", "Mabini St., Malate, Manila", Dorm.TYPE_SHARED,
                5200, 5200, 1, "6 mo", 6, 3, 3, 4, 2, 14.5700, 120.9895, photos(5, 4),
                "Cozy shared rooms in a renovated apartment building with a rooftop garden. Friendly caretaker on site, and jeepney routes just outside.",
                new String[]{"WiFi", "Water", "Kitchen", "Laundry", "Aircon"},
                new String[]{"Quiet hours 10 PM - 6 AM", "Visitors until 8:00 PM", "Clean as you go"},
                new Object[][]{{"Jeepney stop (Mabini)", "transit", 40}, {"Mercury Drug", "health", 150}},
                "Lola Cora", "09451234567", "malategarden@example.com"));
        l.add(sample("Pioneer Student Lodge", "Leon Guinto St., Malate, Manila", Dorm.TYPE_BEDSPACE,
                3500, 3500, 1, "6 - 12 mo", 12, 5, 7, 8, 3, 14.5662, 120.9928, photos(2, 6),
                "Budget-friendly bedspaces with free WiFi and a study hall open 24 hours. Separate floors for male and female residents.",
                new String[]{"WiFi", "Water", "Study Area", "24/7 Security", "Laundry"},
                new String[]{"Separate floors by gender", "Curfew at 11:30 PM", "No cooking in rooms"},
                new Object[][]{{"LRT Vito Cruz Station", "transit", 700}, {"Ayala Malls Manila Bay", "shop", 950}},
                "Pioneer Admin Office", "09561234567", "pioneer.lodge@example.com"));
        return l;
    }
}
