package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The one place the screens go to for dorm data. Backed by SQLite (DormDao, SavedDormDao, InquiryDao,
 * DormGeoDao) - every method here is a quick local query, safe on the main thread. Anything that needs
 * The map services (OpenStreetMap) live in DormGeoService and runs on a background thread.
 */
public class DormRepository {

    public static final String[] ALL_AMENITIES = {
            "WiFi", "Water", "Aircon", "Study Area", "24/7 Security", "Laundry",
            "Kitchen", "Gym", "Parking", "Elevator"
    };

    /** One call / email a student made from a listing (shown to the owner). */
    public static class Inquiry {
        public final String studentName;
        public final String studentPhone;
        public final String channel;
        public final long timeMs;

        Inquiry(String studentName, String studentPhone, String channel, long timeMs) {
            this.studentName = studentName;
            this.studentPhone = studentPhone;
            this.channel = channel;
            this.timeMs = timeMs;
        }
    }

    private static DormRepository instance;

    private final Context app;
    private final DormDao dormDao;
    private final SavedDormDao savedDao;
    private final InquiryDao inquiryDao;
    private final DormGeoDao geoDao;

    public static synchronized DormRepository get(Context ctx) {
        if (instance == null) {
            instance = new DormRepository(ctx.getApplicationContext());
            DormSeeder.seedIfNeeded(instance.app);
        }
        return instance;
    }

    private DormRepository(Context app) {
        this.app = app;
        this.dormDao = new DormDao(app);
        this.savedDao = new SavedDormDao(app);
        this.inquiryDao = new InquiryDao(app);
        this.geoDao = new DormGeoDao(app);
    }

    // ================================ student side =====================================

    /** Explore list: filtered, with distances, hearts for this user, sorted (by distance if a reference is set). */
    public List<Dorm> search(DormFilter f, long userId) {
        int maxPrice = f.maxPrice >= DormFilter.PRICE_MAX ? Integer.MAX_VALUE : f.maxPrice;
        long savedBy = f.savedOnly ? userId : 0;
        if (f.savedOnly && userId <= 0) return new ArrayList<>(); // not logged in -> nothing saved

        List<Dorm> out = new ArrayList<>();
        try (Cursor c = dormDao.searchListings(f.query, f.roomType, f.minPrice, maxPrice,
                new ArrayList<>(f.amenities), savedBy)) {
            while (c.moveToNext()) out.add(fromRow(c));
        }
        attachCoverPhotos(out);
        attachSaved(out, userId);

        // distance: to the chosen reference, otherwise to the student's campus
        double refLat, refLng;
        String refText;
        if (f.hasReference()) {
            refLat = f.refLat;
            refLng = f.refLng;
            refText = f.refDistanceText != null ? f.refDistanceText : "away";
        } else {
            DormGeoService.Campus campus = DormGeoService.campusNow(app);
            refLat = campus.lat;
            refLng = campus.lng;
            refText = "to campus";
        }
        for (Dorm d : out) {
            if (d.hasLocation()) {
                d.setDistance(GeoUtils.distanceMeters(refLat, refLng, d.getLatitude(), d.getLongitude()) / 1000.0, refText);
            }
        }

        if (f.hasReference() && f.radiusKm > 0) {
            List<Dorm> within = new ArrayList<>();
            for (Dorm d : out) {
                if (!Double.isNaN(d.getDistanceKm()) && d.getDistanceKm() <= f.radiusKm) within.add(d);
            }
            out = within;
        }
        if (f.hasReference()) {
            Collections.sort(out, new Comparator<Dorm>() {
                @Override public int compare(Dorm a, Dorm b) {
                    double da = Double.isNaN(a.getDistanceKm()) ? Double.MAX_VALUE : a.getDistanceKm();
                    double db = Double.isNaN(b.getDistanceKm()) ? Double.MAX_VALUE : b.getDistanceKm();
                    return Double.compare(da, db);
                }
            });
        }
        return out;
    }

    /** Full listing for the details page (cached landmarks / commutes included; no network). Null if it does not exist. */
    public Dorm getById(long dormId, long userId) {
        Dorm d;
        try (Cursor c = dormDao.findById(dormId)) {
            if (!c.moveToFirst()) return null;
            d = fromRow(c);
        }
        try (Cursor c = dormDao.listPhotos(dormId)) {
            while (c.moveToNext()) d.getPhotoKeys().add(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_IMAGE_KEY)));
        }
        try (Cursor c = dormDao.listAmenities(dormId)) {
            while (c.moveToNext()) d.getAmenities().add(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_AMENITY_NAME)));
        }
        try (Cursor c = dormDao.listRules(dormId)) {
            while (c.moveToNext()) d.getHouseRules().add(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_RULE_TEXT)));
        }
        d.setNearbySpots(geoDao.listSpots(dormId));
        d.setSaved(userId > 0 && savedDao.isSaved(userId, dormId));
        d.setInquiries(inquiryDao.countForDorm(dormId));
        fillContactFromOwner(d);

        DormGeoService.Campus campus = DormGeoService.campusNow(app);
        if (d.hasLocation()) {
            d.setDistance(GeoUtils.distanceMeters(campus.lat, campus.lng, d.getLatitude(), d.getLongitude()) / 1000.0, "to campus");
            for (Map.Entry<GeoUtils.Mode, Dorm.Commute> e : geoDao.listCommutes(dormId, campus.key, Long.MAX_VALUE / 2).entrySet()) {
                if (e.getValue().durationSec > 0) d.setCommute(e.getKey(), e.getValue());
            }
        }
        return d;
    }

    public void setSaved(long userId, long dormId, boolean saved) {
        if (userId <= 0) return;
        if (saved) savedDao.saveDorm(userId, dormId);
        else savedDao.unsaveDorm(userId, dormId);
    }

    /** Records that a student tapped Call / Email on a listing, so the owner can see who is interested. */
    public void logInquiry(long dormId, long userId, String channel) {
        if (userId <= 0) return;
        inquiryDao.addInquiry(dormId, userId, channel);
    }

    // ================================ owner side =======================================

    public List<Dorm> listByOwner(long ownerId) {
        List<Dorm> out = new ArrayList<>();
        try (Cursor c = dormDao.listByOwner(ownerId)) {
            while (c.moveToNext()) out.add(fromRow(c));
        }
        attachCoverPhotos(out);
        for (Dorm d : out) d.setInquiries(inquiryDao.countForDorm(d.getId()));
        return out;
    }

    /** Creates the listing (photos, amenities, rules in the same transaction). Returns the new id. */
    public long add(long ownerId, Dorm d) {
        long id = dormDao.insertDorm(toValues(d, ownerId), d.getPhotoKeys(), d.getAmenities(), d.getHouseRules());
        d.setId(id);
        d.setOwnerId(ownerId);
        return id;
    }

    /** Saves edits. False if the listing is not this owner's. Removed photo files are deleted from storage. */
    public boolean update(long ownerId, Dorm d) {
        double oldLat = Double.NaN, oldLng = Double.NaN;
        try (Cursor c = dormDao.findById(d.getId())) {
            if (c.moveToFirst()) {
                int la = c.getColumnIndexOrThrow(DatabaseHelper.COL_LATITUDE);
                int lo = c.getColumnIndexOrThrow(DatabaseHelper.COL_LONGITUDE);
                if (!c.isNull(la) && !c.isNull(lo)) {
                    oldLat = c.getDouble(la);
                    oldLng = c.getDouble(lo);
                }
            }
        }
        List<String> oldPhotos = new ArrayList<>();
        try (Cursor c = dormDao.listPhotos(d.getId())) {
            while (c.moveToNext()) oldPhotos.add(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_IMAGE_KEY)));
        }

        boolean ok = dormDao.updateDorm(d.getId(), ownerId, toValues(d, ownerId),
                d.getPhotoKeys(), d.getAmenities(), d.getHouseRules());
        if (!ok) return false;

        // The dorm moved: landmarks and commute times saved for the old spot are wrong now.
        boolean moved = Double.compare(oldLat, d.getLatitude()) != 0 || Double.compare(oldLng, d.getLongitude()) != 0;
        if (moved) geoDao.clearForDorm(d.getId());

        for (String key : oldPhotos) {
            if (!d.getPhotoKeys().contains(key)) DormImageStore.delete(app, key);
        }
        return true;
    }

    public boolean setStatus(long ownerId, long dormId, Dorm.Status status) {
        return dormDao.updateAvailability(dormId, ownerId, statusToDb(status));
    }

    public boolean delete(long ownerId, long dormId) {
        List<String> photos = new ArrayList<>();
        try (Cursor c = dormDao.listPhotos(dormId)) {
            while (c.moveToNext()) photos.add(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_IMAGE_KEY)));
        }
        boolean ok = dormDao.deleteDorm(dormId, ownerId);
        if (ok) for (String key : photos) DormImageStore.delete(app, key);
        return ok;
    }

    /** Who called / emailed about this listing, newest first. */
    public List<Inquiry> listInquiries(long dormId) {
        List<Inquiry> out = new ArrayList<>();
        try (Cursor c = inquiryDao.listForDorm(dormId)) {
            while (c.moveToNext()) {
                String first = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_FIRST_NAME));
                String last = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_LAST_NAME));
                String name = ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
                out.add(new Inquiry(name.isEmpty() ? "A student" : name,
                        c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_PHONE)),
                        c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_CHANNEL)),
                        c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_INITIATED_AT))));
            }
        }
        return out;
    }

    // ================================ mapping ==========================================

    static String statusToDb(Dorm.Status s) {
        switch (s) {
            case FULL: return "FULL";
            case HIDDEN: return "HIDDEN";
            default: return "OPEN";
        }
    }

    private ContentValues toValues(Dorm d, long ownerId) {
        ContentValues v = new ContentValues();
        v.put(DatabaseHelper.COL_OWNER_ID, ownerId);
        v.put(DatabaseHelper.COL_NAME, d.getName());
        v.put(DatabaseHelper.COL_ADDRESS, d.getAddress());
        v.put(DatabaseHelper.COL_DESCRIPTION, d.getDescription());
        v.put(DatabaseHelper.COL_ROOM_TYPE, d.getRoomType());
        v.put(DatabaseHelper.COL_MONTHLY_PRICE, d.getPrice());
        v.put(DatabaseHelper.COL_DEPOSIT, d.getDeposit());
        v.put(DatabaseHelper.COL_ADVANCE_MONTHS, d.getAdvanceMonths());
        v.put(DatabaseHelper.COL_LEASE_TERM, d.getLease());
        v.put(DatabaseHelper.COL_TOTAL_SLOTS, d.getTotalSlots());
        v.put(DatabaseHelper.COL_AVAILABLE_SLOTS, d.getAvailableSlots());
        v.put(DatabaseHelper.COL_ROOMMATE_COUNT, d.getRoommates());
        v.put(DatabaseHelper.COL_BED_COUNT, d.getBeds());
        v.put(DatabaseHelper.COL_BATH_COUNT, d.getBaths());
        v.put(DatabaseHelper.COL_AVAILABILITY_OVERRIDE, statusToDb(d.getStatus()));
        if (d.hasLocation()) {
            v.put(DatabaseHelper.COL_LATITUDE, d.getLatitude());
            v.put(DatabaseHelper.COL_LONGITUDE, d.getLongitude());
        } else {
            v.putNull(DatabaseHelper.COL_LATITUDE);
            v.putNull(DatabaseHelper.COL_LONGITUDE);
        }
        v.put(DatabaseHelper.COL_PLACE_ID, d.getPlaceId());
        v.put(DatabaseHelper.COL_CONTACT_NAME, d.getContactName());
        v.put(DatabaseHelper.COL_CONTACT_PHONE, d.getContactPhone());
        v.put(DatabaseHelper.COL_CONTACT_EMAIL, d.getContactEmail());
        return v;
    }

    private static Dorm fromRow(Cursor c) {
        Dorm d = new Dorm();
        d.setId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_ID)));
        d.setOwnerId(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_OWNER_ID)));
        d.setName(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_NAME)));
        d.setAddress(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ADDRESS)));
        d.setDescription(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_DESCRIPTION)));
        d.setRoomType(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_ROOM_TYPE)));
        d.setPrice(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_MONTHLY_PRICE)));
        d.setDeposit(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_DEPOSIT)));
        d.setAdvanceMonths(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_ADVANCE_MONTHS)));
        d.setLease(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_LEASE_TERM)));
        d.setTotalSlots(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_TOTAL_SLOTS)));
        d.setAvailableSlots(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_AVAILABLE_SLOTS)));
        int rc = c.getColumnIndexOrThrow(DatabaseHelper.COL_ROOMMATE_COUNT);
        d.setRoommates(c.isNull(rc) ? 0 : c.getInt(rc));
        d.setBeds(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_BED_COUNT)));
        d.setBaths(c.getInt(c.getColumnIndexOrThrow(DatabaseHelper.COL_BATH_COUNT)));

        int la = c.getColumnIndexOrThrow(DatabaseHelper.COL_LATITUDE);
        int lo = c.getColumnIndexOrThrow(DatabaseHelper.COL_LONGITUDE);
        if (!c.isNull(la) && !c.isNull(lo)) d.setLocation(c.getDouble(la), c.getDouble(lo));
        d.setPlaceId(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_PLACE_ID)));
        d.setContact(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_CONTACT_NAME)),
                c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_CONTACT_PHONE)),
                c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_CONTACT_EMAIL)));

        String override = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_AVAILABILITY_OVERRIDE));
        if ("HIDDEN".equals(override)) d.setStatus(Dorm.Status.HIDDEN);
        else if ("FULL".equals(override) || d.getAvailableSlots() <= 0) d.setStatus(Dorm.Status.FULL);
        else d.setStatus(Dorm.Status.ACTIVE);
        return d;
    }

    private void attachCoverPhotos(List<Dorm> dorms) {
        if (dorms.isEmpty()) return;
        Map<Long, Dorm> byId = new HashMap<>();
        for (Dorm d : dorms) byId.put(d.getId(), d);
        try (Cursor c = dormDao.listCoverPhotos(byId.keySet())) {
            while (c.moveToNext()) {
                Dorm d = byId.get(c.getLong(c.getColumnIndexOrThrow(DatabaseHelper.COL_DORM_ID)));
                if (d != null) d.getPhotoKeys().add(c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_IMAGE_KEY)));
            }
        }
    }

    private void attachSaved(List<Dorm> dorms, long userId) {
        if (userId <= 0 || dorms.isEmpty()) return;
        Set<Long> saved = new HashSet<>();
        try (Cursor c = savedDao.listSavedIds(userId)) {
            while (c.moveToNext()) saved.add(c.getLong(0));
        }
        for (Dorm d : dorms) d.setSaved(saved.contains(d.getId()));
    }

    /** If the owner left the contact fields empty, show the owner's own name / phone instead. */
    private void fillContactFromOwner(Dorm d) {
        if (!d.getContactName().isEmpty() && !d.getContactPhone().isEmpty()) return;
        try (Cursor c = new UsersDao(app).findById(d.getOwnerId())) {
            if (!c.moveToFirst()) return;
            String first = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_FIRST_NAME));
            String last = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_LAST_NAME));
            String phone = c.getString(c.getColumnIndexOrThrow(DatabaseHelper.COL_PHONE));
            String name = ((first == null ? "" : first) + " " + (last == null ? "" : last)).trim();
            d.setContact(d.getContactName().isEmpty() ? name : d.getContactName(),
                    d.getContactPhone().isEmpty() ? (phone == null ? "" : phone) : d.getContactPhone(),
                    d.getContactEmail());
        }
    }
}
