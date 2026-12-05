package com.itismob.s02.group9.mco.dormmate;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A dormitory / condo / bedspace listing, as the screens see it.
 * Built by DormRepository from the dorms_listings table (+ photos, amenities, rules, cached API data).
 */
public class Dorm {

    public enum Status { ACTIVE, FULL, HIDDEN }

    /** A nearby landmark (from OpenStreetMap via Overpass, cached in dorm_nearby_spots). */
    public static class Spot {
        public final String name;
        public final String category;   // transit | food | shop | health | other
        public final double lat;        // NaN when unknown
        public final double lng;
        public final int distanceM;

        public Spot(String name, String category, double lat, double lng, int distanceM) {
            this.name = name;
            this.category = category;
            this.lat = lat;
            this.lng = lng;
            this.distanceM = distanceM;
        }

        public String getDistanceLabel() {
            return GeoUtils.walkingLabel(distanceM);
        }
    }

    /** Travel time from the dorm to the campus for one mode (Routes API, cached in dorm_commutes). */
    public static class Commute {
        public final int durationSec;
        public final int distanceM;
        public final String polyline;     // encoded; may be empty
        public final boolean estimated;   // true = rough guess from straight-line distance, not a real route

        public Commute(int durationSec, int distanceM, String polyline, boolean estimated) {
            this.durationSec = durationSec;
            this.distanceM = distanceM;
            this.polyline = polyline == null ? "" : polyline;
            this.estimated = estimated;
        }

        public String getLabel() {
            return (estimated ? "~" : "") + GeoUtils.formatDuration(durationSec);
        }
    }

    public static final String TYPE_SOLO = "Solo";
    public static final String TYPE_SHARED = "Shared";
    public static final String TYPE_BEDSPACE = "Bedspace";

    private long id;
    private long ownerId;
    private String name = "";
    private String address = "";
    private String description = "";
    private String roomType = TYPE_SOLO;
    private int price;
    private int deposit;
    private int advanceMonths = 1;
    private String lease = "6 - 12 mo";
    private int totalSlots = 1;
    private int availableSlots = 1;
    private int roommates;
    private int beds = 1;
    private int baths = 1;
    private double latitude = Double.NaN;
    private double longitude = Double.NaN;
    private String placeId;
    private String contactName = "";
    private String contactPhone = "";
    private String contactEmail = "";
    private Status status = Status.ACTIVE;
    private boolean saved;
    private int inquiries;

    // filled in by the repository for the current search / viewer
    private double distanceKm = Double.NaN;
    private String distanceRef = "to campus";

    private List<String> photoKeys = new ArrayList<>();
    private List<String> amenities = new ArrayList<>();
    private List<String> houseRules = new ArrayList<>();
    private List<Spot> nearbySpots = new ArrayList<>();
    private Commute walk, transit, drive;

    public Dorm() { }

    // ---- display helpers ---------------------------------------------------------------

    public static String formatPeso(int amount) {
        return String.format(Locale.US, "\u20B1%,d", amount);
    }

    public String getPriceLabel() {
        return formatPeso(price);
    }

    public boolean hasLocation() {
        return GeoUtils.isValid(latitude, longitude);
    }

    /** "0.4 km to campus" / "1.2 km from you" / "Distance unavailable". */
    public String getDistanceLabel() {
        if (Double.isNaN(distanceKm)) return hasLocation() ? "Distance unavailable" : "Location not set";
        return String.format(Locale.US, "%.1f km %s", distanceKm, distanceRef);
    }

    public String getSlotsLabel() {
        if (availableSlots <= 0 || status == Status.FULL) return "Fully occupied";
        return availableSlots + (availableSlots == 1 ? " slot left" : " slots left");
    }

    public boolean isFull() {
        return status == Status.FULL || availableSlots <= 0;
    }

    public String getCoverPhotoKey() {
        return photoKeys.isEmpty() ? null : photoKeys.get(0);
    }

    public Commute getCommute(GeoUtils.Mode mode) {
        switch (mode) {
            case WALK: return walk;
            case TRANSIT: return transit;
            default: return drive;
        }
    }

    public void setCommute(GeoUtils.Mode mode, Commute c) {
        switch (mode) {
            case WALK: walk = c; break;
            case TRANSIT: transit = c; break;
            default: drive = c; break;
        }
    }

    // ---- getters / setters -------------------------------------------------------------

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public long getOwnerId() { return ownerId; }
    public void setOwnerId(long ownerId) { this.ownerId = ownerId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getRoomType() { return roomType; }
    public void setRoomType(String roomType) { this.roomType = roomType; }
    public int getPrice() { return price; }
    public void setPrice(int price) { this.price = price; }
    public int getDeposit() { return deposit; }
    public void setDeposit(int deposit) { this.deposit = deposit; }
    public int getAdvanceMonths() { return advanceMonths; }
    public void setAdvanceMonths(int advanceMonths) { this.advanceMonths = advanceMonths; }
    public String getLease() { return lease; }
    public void setLease(String lease) { this.lease = lease; }
    public int getTotalSlots() { return totalSlots; }
    public void setTotalSlots(int totalSlots) { this.totalSlots = totalSlots; }
    public int getAvailableSlots() { return availableSlots; }
    public void setAvailableSlots(int availableSlots) { this.availableSlots = availableSlots; }
    public int getRoommates() { return roommates; }
    public void setRoommates(int roommates) { this.roommates = roommates; }
    public int getBeds() { return beds; }
    public void setBeds(int beds) { this.beds = beds; }
    public int getBaths() { return baths; }
    public void setBaths(int baths) { this.baths = baths; }
    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public void setLocation(double latitude, double longitude) { this.latitude = latitude; this.longitude = longitude; }
    public void clearLocation() { this.latitude = Double.NaN; this.longitude = Double.NaN; }
    public String getPlaceId() { return placeId; }
    public void setPlaceId(String placeId) { this.placeId = placeId; }
    public String getContactName() { return contactName; }
    public String getContactPhone() { return contactPhone; }
    public String getContactEmail() { return contactEmail; }
    public void setContact(String name, String phone, String email) {
        this.contactName = name == null ? "" : name;
        this.contactPhone = phone == null ? "" : phone;
        this.contactEmail = email == null ? "" : email;
    }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public boolean isSaved() { return saved; }
    public void setSaved(boolean saved) { this.saved = saved; }
    public int getInquiries() { return inquiries; }
    public void setInquiries(int inquiries) { this.inquiries = inquiries; }
    public double getDistanceKm() { return distanceKm; }
    public void setDistance(double km, String ref) { this.distanceKm = km; this.distanceRef = ref; }
    public List<String> getPhotoKeys() { return photoKeys; }
    public void setPhotoKeys(List<String> photoKeys) { this.photoKeys = photoKeys; }
    public List<String> getAmenities() { return amenities; }
    public void setAmenities(List<String> amenities) { this.amenities = amenities; }
    public List<String> getHouseRules() { return houseRules; }
    public void setHouseRules(List<String> houseRules) { this.houseRules = houseRules; }
    public List<Spot> getNearbySpots() { return nearbySpots; }
    public void setNearbySpots(List<Spot> nearbySpots) { this.nearbySpots = nearbySpots; }
}
