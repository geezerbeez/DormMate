package com.itismob.s02.group9.mco.dormmate;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;

import java.util.ArrayList;
import java.util.List;

/**
 * View Dormitory Details. Everything except the map, commute times and landmarks comes straight from
 * SQLite and shows instantly; those three are completed in the background (OpenStreetMap tiles, OSRM routes and
 * Overpass landmarks - all free, no API key) and cached, so the next visit - even offline - is instant too.
 */
public class DormDetailsActivity extends AppCompatActivity {

    public static final String EXTRA_DORM_ID = "dorm_id";
    /** Owner previewing their own listing: hides Save / Contact. */
    public static final String EXTRA_PREVIEW = "preview";

    private DormRepository repo;
    private Dorm dorm;
    private long userId;
    private boolean preview;

    private ImageButton heartBtn;
    private Button saveBtn;

    // map / commute state
    private MapView map;
    private Polyline routeLine;
    private DormGeoService.Campus campus;
    private GeoUtils.Mode selectedMode = GeoUtils.Mode.WALK;
    private TextView walkTv, transitTv, driveTv;
    private View walkCard, transitCard, driveCard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_dorm_details);

        // Only pad the sides/bottom so the photo can reach the top of the screen.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, 0, bars.right, bars.bottom);
            findViewById(R.id.backBtn).setTranslationY(bars.top);
            ((View) findViewById(R.id.shareBtn).getParent()).setTranslationY(bars.top);
            return insets;
        });

        repo = DormRepository.get(this);
        userId = Session.userId(this);
        preview = getIntent().getBooleanExtra(EXTRA_PREVIEW, false);

        long id = getIntent().getLongExtra(EXTRA_DORM_ID, -1);
        dorm = id < 0 ? null : repo.getById(id, userId);
        if (dorm == null) {
            Toast.makeText(this, "This listing is no longer available.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        heartBtn = findViewById(R.id.heartBtn);
        saveBtn = findViewById(R.id.saveBtn);
        walkTv = findViewById(R.id.walkTv);
        transitTv = findViewById(R.id.transitTv);
        driveTv = findViewById(R.id.driveTv);
        walkCard = findViewById(R.id.walkCard);
        transitCard = findViewById(R.id.transitCard);
        driveCard = findViewById(R.id.driveCard);

        bindGallery();
        bindDetails();
        bindActions();
        bindMapAndGeo();
    }

    // ---- gallery -----------------------------------------------------------------------

    private void bindGallery() {
        RecyclerView gallery = findViewById(R.id.galleryRecycler);
        TextView counter = findViewById(R.id.photoCounterTv);
        List<String> photos = new ArrayList<>(dorm.getPhotoKeys());
        if (photos.isEmpty()) photos.add(null);   // one neutral placeholder instead of an empty gap

        gallery.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        gallery.setAdapter(new GalleryAdapter(photos));
        PagerSnapHelper snap = new PagerSnapHelper();
        snap.attachToRecyclerView(gallery);

        counter.setText("1 / " + Math.max(1, photos.size()));
        counter.setVisibility(photos.size() > 1 ? View.VISIBLE : View.GONE);
        gallery.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                View snapView = snap.findSnapView(rv.getLayoutManager());
                if (snapView != null) {
                    int pos = rv.getChildAdapterPosition(snapView);
                    counter.setText((pos + 1) + " / " + photos.size());
                }
            }
        });
    }

    private static class GalleryAdapter extends RecyclerView.Adapter<GalleryAdapter.VH> {
        private final List<String> photos;

        GalleryAdapter(List<String> photos) { this.photos = photos; }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ImageView iv = (ImageView) LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_gallery_photo, parent, false);
            return new VH(iv);
        }

        @Override
        public void onBindViewHolder(@NonNull VH h, int position) {
            DormImageLoader.load((ImageView) h.itemView, photos.get(position), 1080);
        }

        @Override
        public int getItemCount() { return photos.size(); }

        static class VH extends RecyclerView.ViewHolder {
            VH(@NonNull View v) { super(v); }
        }
    }

    // ---- details -----------------------------------------------------------------------

    private void bindDetails() {
        ((TextView) findViewById(R.id.detailNameTv)).setText(dorm.getName());
        ((TextView) findViewById(R.id.detailPriceTv)).setText(dorm.getPriceLabel());
        ((TextView) findViewById(R.id.detailAddressTv)).setText(dorm.getAddress());

        ((TextView) findViewById(R.id.factRoommatesTv)).setText(
                dorm.getRoommates() + (dorm.getRoommates() == 1 ? " Roommate" : " Roommates"));
        ((TextView) findViewById(R.id.factBedsTv)).setText(
                dorm.getBeds() + (dorm.getBeds() == 1 ? " Bed" : " Beds"));
        ((TextView) findViewById(R.id.factBathsTv)).setText(
                dorm.getBaths() + (dorm.getBaths() == 1 ? " Bath" : " Baths"));

        TextView vacancy = findViewById(R.id.vacancyTv);
        if (!dorm.isFull()) {
            vacancy.setText("Vacancy: " + dorm.getAvailableSlots() + " of " + dorm.getTotalSlots() + " available");
            vacancy.setBackgroundResource(R.drawable.bg_status_active);
            vacancy.setTextColor(getColor(R.color.statusGreen));
        } else {
            vacancy.setText("Fully occupied");
            vacancy.setBackgroundResource(R.drawable.bg_status_full);
            vacancy.setTextColor(getColor(R.color.statusOrange));
        }

        ((TextView) findViewById(R.id.depositTv)).setText(Dorm.formatPeso(dorm.getDeposit()));
        int adv = dorm.getAdvanceMonths();
        ((TextView) findViewById(R.id.advanceTv)).setText(adv + (adv == 1 ? " month" : " months"));
        ((TextView) findViewById(R.id.leaseTv)).setText(dorm.getLease());
        ((TextView) findViewById(R.id.descriptionTv)).setText(dorm.getDescription());

        ChipGroup amenities = findViewById(R.id.amenitiesGroup);
        for (String a : dorm.getAmenities()) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_info, amenities, false);
            chip.setText(a);
            amenities.addView(chip);
        }

        StringBuilder rules = new StringBuilder();
        for (String r : dorm.getHouseRules()) {
            if (rules.length() > 0) rules.append("\n");
            rules.append("\u2022  ").append(r);
        }
        ((TextView) findViewById(R.id.rulesTv)).setText(rules.length() == 0 ? "No house rules listed." : rules.toString());

        renderSpots(dorm.getNearbySpots());

        ((TextView) findViewById(R.id.contactNameTv)).setText(dorm.getContactName());
        ((TextView) findViewById(R.id.contactPhoneTv)).setText(dorm.getContactPhone());
        TextView email = findViewById(R.id.contactEmailTv);
        email.setText(dorm.getContactEmail());
        email.setVisibility(dorm.getContactEmail().isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void renderSpots(List<Dorm.Spot> spotsList) {
        renderSpots(spotsList, false, false);
    }

    /**
     * @param finished the lookup is over (so an empty list means "nothing found", not "still looking")
     * @param failed   the lookup could not reach the server (tap to retry)
     */
    private void renderSpots(List<Dorm.Spot> spotsList, boolean finished, boolean failed) {
        LinearLayout spots = findViewById(R.id.spotsContainer);
        spots.removeAllViews();
        if (spotsList.isEmpty()) {
            TextView none = new TextView(this);
            if (!dorm.hasLocation()) {
                none.setText("Nearby places appear once the owner sets the location.");
            } else if (!finished) {
                none.setText("Looking for places nearby\u2026");
            } else if (failed) {
                none.setText("Couldn't load nearby places (no connection or the free map server is busy). Tap to try again.");
                none.setOnClickListener(v -> {
                    renderSpots(new ArrayList<>(), false, false);   // back to "Looking for places nearby..."
                    loadSpotsInBackground();
                });
            } else {
                none.setText("No landmarks found near this dorm on OpenStreetMap yet.");
            }
            none.setTextColor(getColor(R.color.inkSoft));
            none.setTextSize(13);
            spots.addView(none);
            return;
        }
        for (Dorm.Spot s : spotsList) {
            View row = getLayoutInflater().inflate(R.layout.item_spot, spots, false);
            ((TextView) row.findViewById(R.id.spotNameTv)).setText(s.name);
            ((TextView) row.findViewById(R.id.spotDistanceTv)).setText(s.getDistanceLabel());
            spots.addView(row);
        }
    }

    // ---- buttons -----------------------------------------------------------------------

    private void bindActions() {
        findViewById(R.id.backBtn).setOnClickListener(v -> finish());

        if (preview) {
            // The owner is looking at their own listing: no heart, no Contact.
            heartBtn.setVisibility(View.GONE);
            findViewById(R.id.bottomBar).setVisibility(View.GONE);
        } else {
            updateSaved();
            View.OnClickListener toggleSave = v -> {
                if (userId <= 0) {
                    Toast.makeText(this, "Log in to save dorms.", Toast.LENGTH_SHORT).show();
                    return;
                }
                dorm.setSaved(!dorm.isSaved());
                repo.setSaved(userId, dorm.getId(), dorm.isSaved());
                updateSaved();
                Toast.makeText(this, dorm.isSaved() ? "Saved to your list" : "Removed from saved",
                        Toast.LENGTH_SHORT).show();
            };
            heartBtn.setOnClickListener(toggleSave);
            saveBtn.setOnClickListener(toggleSave);
            findViewById(R.id.contactBtn).setOnClickListener(v -> showContactDialog());
        }

        findViewById(R.id.shareBtn).setOnClickListener(v -> {
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("text/plain");
            share.putExtra(Intent.EXTRA_TEXT, dorm.getName() + " - " + dorm.getPriceLabel()
                    + "/month\n" + dorm.getAddress() + "\nFound on DormMate");
            startActivity(Intent.createChooser(share, "Share listing"));
        });
    }

    private void updateSaved() {
        heartBtn.setImageResource(dorm.isSaved() ? R.drawable.ic_favorite : R.drawable.ic_favorite_border);
        saveBtn.setText(dorm.isSaved() ? "Saved" : "Save");
    }

    private void showContactDialog() {
        StringBuilder msg = new StringBuilder(dorm.getContactName());
        if (!dorm.getContactPhone().isEmpty()) msg.append("\n").append(dorm.getContactPhone());
        if (!dorm.getContactEmail().isEmpty()) msg.append("\n").append(dorm.getContactEmail());

        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(this)
                .setTitle("Contact Landlord")
                .setMessage(msg.toString())
                .setNegativeButton("Close", null);

        if (!dorm.getContactPhone().isEmpty()) {
            b.setPositiveButton("Call", (d, w) -> {
                repo.logInquiry(dorm.getId(), userId, InquiryDao.CALL);   // the owner sees who is interested
                launch(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + dorm.getContactPhone())), "No dialer app found");
            });
        }
        if (!dorm.getContactEmail().isEmpty()) {
            b.setNeutralButton("Email", (d, w) -> {
                repo.logInquiry(dorm.getId(), userId, InquiryDao.EMAIL);
                Intent mail = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + dorm.getContactEmail()));
                mail.putExtra(Intent.EXTRA_SUBJECT, "Inquiry about " + dorm.getName());
                launch(mail, "No email app found");
            });
        }
        b.show();
    }

    private void launch(Intent intent, String errorMessage) {
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show();
        }
    }

    // ---- map, commute, landmarks (OpenStreetMap) ----------------------------------------------

    private void bindMapAndGeo() {
        TextView mapMessage = findViewById(R.id.detailMapMessageTv);
        View openMaps = findViewById(R.id.openMapsTv);

        if (!dorm.hasLocation()) {
            mapMessage.setText("The owner hasn't set this dorm's location yet.");
            mapMessage.setVisibility(View.VISIBLE);
            openMaps.setVisibility(View.GONE);
            ((TextView) findViewById(R.id.commuteHintTv)).setText("Commute times need the dorm's location.");
            for (TextView tv : new TextView[]{walkTv, transitTv, driveTv}) tv.setText("\u2014");
            return;
        }

        campus = DormGeoService.campusNow(this);
        updateCommuteTitle();
        showCachedCommutes();

        View.OnClickListener openInMaps = v -> {
            Uri uri = Uri.parse("geo:" + dorm.getLatitude() + "," + dorm.getLongitude()
                    + "?q=" + dorm.getLatitude() + "," + dorm.getLongitude() + "(" + Uri.encode(dorm.getName()) + ")");
            launch(new Intent(Intent.ACTION_VIEW, uri), "No maps app found");
        };
        openMaps.setOnClickListener(openInMaps);

        walkCard.setOnClickListener(v -> selectMode(GeoUtils.Mode.WALK));
        transitCard.setOnClickListener(v -> selectMode(GeoUtils.Mode.TRANSIT));
        driveCard.setOnClickListener(v -> selectMode(GeoUtils.Mode.DRIVE));
        highlightMode();

        // A small map: dorm + campus markers and the route line. It is not interactive (so the page
        // still scrolls); tapping it opens the phone's maps app.
        android.widget.FrameLayout host = findViewById(R.id.detailMapHost);
        map = OsmMap.create(this);
        map.setMultiTouchControls(false);
        map.setOnTouchListener((v, e) -> true);   // ignore touches: the click catcher below handles taps
        host.addView(map, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        View clickCatcher = new View(this);   // lets a swipe scroll the page, a tap open Maps
        clickCatcher.setOnClickListener(openInMaps);
        host.addView(clickCatcher, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        mapMessage.setVisibility(View.GONE);
        drawMap();

        // Network work, off the main thread. Landmarks run on their own thread so a slow campus lookup or
        // route request can never keep "Looking for places nearby" waiting.
        loadSpotsInBackground();
        final android.content.Context app = getApplicationContext();
        Async.io(() -> {
            // 1) the student's real campus position (the default campus is used until this resolves)
            DormGeoService.Campus real = DormGeoService.resolveCampus(app);
            Async.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (!real.key.equals(campus.key)) {
                    campus = real;
                    updateCommuteTitle();
                    drawMap();
                }
            });
            // 2) commute times, one mode at a time so the screen fills in progressively
            DormGeoService.loadCommutes(app, dorm, real, (mode, commute) -> Async.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                dorm.setCommute(mode, commute);
                showCommute(mode, commute);
                if (mode == selectedMode) drawRoute();
            }));
        });
    }

    /** Landmarks around the dorm (cache, else Overpass). Also used by the tap-to-retry message. */
    private void loadSpotsInBackground() {
        final android.content.Context app = getApplicationContext();
        Async.io(() -> {
            DormGeoService.NearbyResult r = DormGeoService.loadNearby(app, dorm);
            Async.main(() -> {
                if (isFinishing() || isDestroyed()) return;
                renderSpots(r.spots, true, r.failed);
            });
        });
    }

    private void updateCommuteTitle() {
        ((TextView) findViewById(R.id.commuteTitleTv)).setText("Commute to " + campus.name);
    }

    private void showCachedCommutes() {
        for (GeoUtils.Mode m : GeoUtils.Mode.values()) {
            Dorm.Commute c = dorm.getCommute(m);
            showCommute(m, c);
        }
    }

    private void showCommute(GeoUtils.Mode mode, Dorm.Commute c) {
        TextView tv = mode == GeoUtils.Mode.WALK ? walkTv : mode == GeoUtils.Mode.TRANSIT ? transitTv : driveTv;
        tv.setText(c == null ? "\u2026" : c.getLabel());
    }

    private void selectMode(GeoUtils.Mode mode) {
        selectedMode = mode;
        highlightMode();
        drawRoute();
        Dorm.Commute c = dorm.getCommute(mode);
        TextView hint = findViewById(R.id.commuteHintTv);
        if (c == null) hint.setText("Loading route\u2026");
        else if (c.estimated) hint.setText("Estimated from the straight-line distance" + (mode == GeoUtils.Mode.TRANSIT
                ? " - there is no free public-transit routing, so this is a rough guess." : " - no route was found."));
        else hint.setText(GeoUtils.formatDistance(c.distanceM) + " by " + mode.name().toLowerCase() + " to " + campus.name + ".");
    }

    private void highlightMode() {
        float on = 1f, off = 0.55f;
        walkCard.setAlpha(selectedMode == GeoUtils.Mode.WALK ? on : off);
        transitCard.setAlpha(selectedMode == GeoUtils.Mode.TRANSIT ? on : off);
        driveCard.setAlpha(selectedMode == GeoUtils.Mode.DRIVE ? on : off);
    }

    /** Draws the dorm and campus markers, then the selected route. */
    private void drawMap() {
        if (map == null || campus == null) return;
        map.getOverlays().clear();
        routeLine = null;
        GeoPoint dormPos = new GeoPoint(dorm.getLatitude(), dorm.getLongitude());
        GeoPoint campusPos = new GeoPoint(campus.lat, campus.lng);

        Marker dormMarker = new Marker(map);
        dormMarker.setPosition(dormPos);
        dormMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        dormMarker.setTitle(dorm.getName());
        dormMarker.setIcon(OsmMap.dot(this, 0xFFED6445));
        Marker campusMarker = new Marker(map);
        campusMarker.setPosition(campusPos);
        campusMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
        campusMarker.setTitle(campus.name);
        campusMarker.setIcon(OsmMap.dot(this, 0xFF2F80ED));
        map.getOverlays().add(dormMarker);
        map.getOverlays().add(campusMarker);

        drawRoute();
        OsmMap.fit(map, OsmMap.points(dormPos.getLatitude(), dormPos.getLongitude(),
                campusPos.getLatitude(), campusPos.getLongitude()));
        map.invalidate();
    }

    private void drawRoute() {
        if (map == null || campus == null) return;
        if (routeLine != null) {
            map.getOverlays().remove(routeLine);
            routeLine = null;
        }
        Dorm.Commute c = dorm.getCommute(selectedMode);
        List<GeoPoint> points = new ArrayList<>();
        boolean real = c != null && !c.estimated && !c.polyline.isEmpty();
        if (real) {
            for (GeoUtils.GeoPoint p : GeoUtils.decodePolyline(c.polyline)) points.add(new GeoPoint(p.lat, p.lng));
        }
        if (points.isEmpty()) {   // no real route yet: a plain straight line between the two pins
            points.add(new GeoPoint(dorm.getLatitude(), dorm.getLongitude()));
            points.add(new GeoPoint(campus.lat, campus.lng));
        }
        routeLine = new Polyline();
        routeLine.setPoints(points);
        routeLine.getOutlinePaint().setColor(real ? 0xFFED6445 : 0x88888888);
        routeLine.getOutlinePaint().setStrokeWidth(10f);
        map.getOverlays().add(0, routeLine);   // under the markers
        map.invalidate();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (map != null) map.onResume();
    }

    @Override
    protected void onPause() {
        if (map != null) map.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (map != null) map.onDetach();
        super.onDestroy();
    }
}
