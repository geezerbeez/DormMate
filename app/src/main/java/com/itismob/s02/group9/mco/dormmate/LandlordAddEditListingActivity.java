package com.itismob.s02.group9.mco.dormmate;

import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Add / Edit Dormitory Listing (dorm-owner side). Saved in SQLite.
 * Launch without extras to add; pass EXTRA_DORM_ID to edit one of your own listings.
 *  - Photos come from the phone's photo picker and are copied into app storage.
 *  - The address field uses Places autocomplete; the picked place gives the map position.
 *    If the owner types an address without picking, we try to find its position when saving.
 */
public class LandlordAddEditListingActivity extends AppCompatActivity {

    public static final String EXTRA_DORM_ID = "dorm_id";

    private static final int MAX_PHOTOS = 6;

    private DormRepository repo;
    private long ownerId;
    private Dorm editing;                                 // null when adding

    private final List<String> photos = new ArrayList<>();   // stored keys ("file:..." / "res:...")
    private final Set<String> importedThisSession = new HashSet<>();
    private int pendingImports = 0;
    private boolean saved = false;

    // chosen map position
    private boolean hasPlace = false;
    private double placeLat, placeLng;
    private String placeId;

    // address autocomplete
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable suggestRunnable;
    private PlaceSuggestAdapter suggestAdapter;
    private String sessionToken = UUID.randomUUID().toString();
    private boolean ignoreAddressChange = false;

    private LinearLayout photoStrip;
    private ChipGroup amenityGroup;
    private MaterialAutoCompleteTextView typeActv, addressActv;
    private TextView locationStatusTv;
    private Button saveBtn;
    private ActivityResultLauncher<PickVisualMediaRequest> photoPicker;

    private TextInputLayout nameTil, typeTil, addressTil, descTil, priceTil, depositTil, advanceTil,
            leaseTil, totalTil, availTil, rulesTil, contactNameTil, phoneTil, emailTil;
    private TextInputEditText nameEtv, descEtv, priceEtv, depositEtv, advanceEtv,
            leaseEtv, totalEtv, availEtv, rulesEtv, contactNameEtv, phoneEtv, emailEtv;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_landlord_add_edit_listing);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, Math.max(bars.bottom, ime.bottom));
            return insets;
        });

        ownerId = Session.userId(this);
        if (ownerId <= 0 || !Session.isLandlord(this)) {
            Toast.makeText(this, "Please log in with a dorm-owner account.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        repo = DormRepository.get(this);

        bindViews();

        long id = getIntent().getLongExtra(EXTRA_DORM_ID, -1);
        if (id > 0) {
            editing = repo.getById(id, ownerId);
            if (editing == null || editing.getOwnerId() != ownerId) {   // not found, or someone else's listing
                Toast.makeText(this, "Listing not found.", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
        }

        typeActv.setSimpleItems(new String[]{Dorm.TYPE_SOLO, Dorm.TYPE_SHARED, Dorm.TYPE_BEDSPACE});

        for (String a : DormRepository.ALL_AMENITIES) {
            Chip chip = (Chip) getLayoutInflater().inflate(R.layout.item_chip_filter, amenityGroup, false);
            chip.setText(a);
            amenityGroup.addView(chip);
        }

        photoPicker = registerForActivityResult(
                new ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS), this::onPhotosPicked);

        setupAddressAutocomplete();

        if (editing != null) {
            ((TextView) findViewById(R.id.formTitleTv)).setText("Edit Listing");
            prefill(editing);
        } else {
            typeActv.setText(Dorm.TYPE_SOLO, false);
        }
        renderPhotos();

        findViewById(R.id.backBtn).setOnClickListener(v -> finish());
        findViewById(R.id.cancelBtn).setOnClickListener(v -> finish());
        saveBtn.setOnClickListener(v -> save());
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        // Left without saving: delete the photos we copied in for this form.
        if (!saved) deleteImported(new HashSet<String>());
        super.onDestroy();
    }

    private void bindViews() {
        photoStrip = findViewById(R.id.photoStrip);
        amenityGroup = findViewById(R.id.amenityGroup);
        typeActv = findViewById(R.id.typeEtv);
        addressActv = findViewById(R.id.addressEtv);
        locationStatusTv = findViewById(R.id.locationStatusTv);
        saveBtn = findViewById(R.id.saveListingBtn);

        nameTil = findViewById(R.id.nameTil);       nameEtv = findViewById(R.id.nameEtv);
        typeTil = findViewById(R.id.typeTil);
        addressTil = findViewById(R.id.addressTil);
        descTil = findViewById(R.id.descTil);       descEtv = findViewById(R.id.descEtv);
        priceTil = findViewById(R.id.priceTil);     priceEtv = findViewById(R.id.priceEtv);
        depositTil = findViewById(R.id.depositTil); depositEtv = findViewById(R.id.depositEtv);
        advanceTil = findViewById(R.id.advanceTil); advanceEtv = findViewById(R.id.advanceEtv);
        leaseTil = findViewById(R.id.leaseTil);     leaseEtv = findViewById(R.id.leaseEtv);
        totalTil = findViewById(R.id.totalTil);     totalEtv = findViewById(R.id.totalEtv);
        availTil = findViewById(R.id.availTil);     availEtv = findViewById(R.id.availEtv);
        rulesTil = findViewById(R.id.rulesTil);     rulesEtv = findViewById(R.id.rulesEtv);
        contactNameTil = findViewById(R.id.contactNameTil); contactNameEtv = findViewById(R.id.contactNameEtv);
        phoneTil = findViewById(R.id.phoneTil);     phoneEtv = findViewById(R.id.phoneEtv);
        emailTil = findViewById(R.id.emailTil);     emailEtv = findViewById(R.id.emailEtv);
    }

    // ---- prefill (edit mode) -----------------------------------------------------------

    private void prefill(Dorm d) {
        nameEtv.setText(d.getName());
        typeActv.setText(d.getRoomType(), false);
        descEtv.setText(d.getDescription());
        priceEtv.setText(String.valueOf(d.getPrice()));
        depositEtv.setText(String.valueOf(d.getDeposit()));
        advanceEtv.setText(String.valueOf(d.getAdvanceMonths()));
        leaseEtv.setText(d.getLease());
        totalEtv.setText(String.valueOf(d.getTotalSlots()));
        availEtv.setText(String.valueOf(d.getAvailableSlots()));
        contactNameEtv.setText(d.getContactName());
        phoneEtv.setText(d.getContactPhone());
        emailEtv.setText(d.getContactEmail());

        StringBuilder rules = new StringBuilder();
        for (String r : d.getHouseRules()) {
            if (rules.length() > 0) rules.append("\n");
            rules.append(r);
        }
        rulesEtv.setText(rules.toString());

        for (int i = 0; i < amenityGroup.getChildCount(); i++) {
            Chip c = (Chip) amenityGroup.getChildAt(i);
            c.setChecked(d.getAmenities().contains(c.getText().toString()));
        }
        photos.clear();
        photos.addAll(d.getPhotoKeys());

        ignoreAddressChange = true;
        addressActv.setText(d.getAddress());
        ignoreAddressChange = false;
        if (d.hasLocation()) setPlace(d.getLatitude(), d.getLongitude(), d.getPlaceId());
    }

    // ---- photos ------------------------------------------------------------------------

    private void renderPhotos() {
        photoStrip.removeAllViews();
        for (int i = 0; i < photos.size(); i++) {
            final String key = photos.get(i);
            View tile = getLayoutInflater().inflate(R.layout.item_photo_tile, photoStrip, false);
            DormImageLoader.load((ImageView) tile.findViewById(R.id.tilePhotoIv), key, 400);
            tile.findViewById(R.id.tileRemoveBtn).setOnClickListener(v -> {
                photos.remove(key);
                renderPhotos();
            });
            photoStrip.addView(tile);
        }
        if (photos.size() < MAX_PHOTOS) {
            View add = getLayoutInflater().inflate(R.layout.item_photo_add, photoStrip, false);
            add.setOnClickListener(v -> photoPicker.launch(new PickVisualMediaRequest.Builder()
                    .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE).build()));
            photoStrip.addView(add);
        }
    }

    private void onPhotosPicked(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) return;
        int room = MAX_PHOTOS - photos.size();
        final android.content.Context app = getApplicationContext();
        for (int i = 0; i < uris.size() && i < room; i++) {
            final Uri uri = uris.get(i);
            pendingImports++;
            Async.io(() -> {
                String key = null;
                try {
                    key = DormImageStore.importUri(app, uri);   // copy + shrink into app storage
                } catch (Exception ignored) { }
                final String result = key;
                Async.main(() -> {
                    pendingImports--;
                    if (result == null) {
                        Toast.makeText(this, "Couldn't use that photo.", Toast.LENGTH_SHORT).show();
                    } else if (isFinishing() || photos.size() >= MAX_PHOTOS) {
                        DormImageStore.delete(app, result);
                    } else {
                        importedThisSession.add(result);
                        photos.add(result);
                        renderPhotos();
                    }
                });
            });
        }
        if (uris.size() > room) {
            Toast.makeText(this, "Up to " + MAX_PHOTOS + " photos per listing.", Toast.LENGTH_SHORT).show();
        }
    }

    /** Deletes photos copied in during this form, except the ones in keep. */
    private void deleteImported(Set<String> keep) {
        for (String key : importedThisSession) {
            if (!keep.contains(key)) DormImageStore.delete(getApplicationContext(), key);
        }
    }

    // ---- address autocomplete (Places API) ---------------------------------------------

    private void setupAddressAutocomplete() {
        suggestAdapter = new PlaceSuggestAdapter();
        addressActv.setAdapter(suggestAdapter);

        addressActv.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (ignoreAddressChange) return;
                clearPlace();   // the text changed, so any earlier pick no longer matches it
                String text = s.toString().trim();
                // When AutoCompleteTextView fills in a chosen suggestion it also lands here - don't search again.
                if (!isSuggestionText(text)) scheduleSuggestions(text);
            }
        });

        addressActv.setOnItemClickListener((parent, v, position, id) -> {
            PlacesApi.PlaceSuggestion s = suggestAdapter.getItem(position);
            if (suggestRunnable != null) handler.removeCallbacks(suggestRunnable);
            final String token = sessionToken;
            sessionToken = UUID.randomUUID().toString();
            final String pickedText = s.fullText();
            final android.content.Context app = getApplicationContext();
            locationStatusTv.setText("Finding that place\u2026");
            Async.io(() -> {
                PlacesApi.PlaceInfo p = null;
                try {
                    p = GoogleApis.places(app).getPlace(s.placeId, token);
                } catch (GoogleApiClient.ApiException ignored) { }
                final PlacesApi.PlaceInfo place = p;
                Async.main(() -> {
                    if (isFinishing()) return;
                    // The owner changed the text while we were waiting - ignore this answer.
                    if (!pickedText.equals(String.valueOf(addressActv.getText()).trim())) return;
                    if (place == null) {
                        locationStatusTv.setText("Couldn't get that place's position. We'll try again when you save.");
                    } else {
                        setPlace(place.lat, place.lng, place.placeId);
                    }
                });
            });
        });
    }

    private boolean isSuggestionText(String text) {
        for (int i = 0; i < suggestAdapter.getCount(); i++) {
            if (suggestAdapter.getItem(i).fullText().equals(text)) return true;
        }
        return false;
    }

    private void scheduleSuggestions(String text) {
        if (suggestRunnable != null) handler.removeCallbacks(suggestRunnable);
        if (text.length() < 3 || !GoogleApis.isConfigured(this)) return;
        DormGeoService.Campus campus = DormGeoService.campusNow(this);
        final android.content.Context app = getApplicationContext();
        final String token = sessionToken;
        suggestRunnable = () -> Async.io(() -> {
            List<PlacesApi.PlaceSuggestion> found;
            try {
                found = GoogleApis.places(app).autocomplete(text, token, campus.lat, campus.lng);
            } catch (GoogleApiClient.ApiException e) {
                found = new ArrayList<>();
            }
            final List<PlacesApi.PlaceSuggestion> result = found;
            Async.main(() -> {
                if (isFinishing()) return;
                if (!text.equals(String.valueOf(addressActv.getText()).trim())) return;   // out of date
                suggestAdapter.setItems(result);
                if (!result.isEmpty() && addressActv.hasFocus()) addressActv.showDropDown();
            });
        });
        handler.postDelayed(suggestRunnable, 350);   // wait until typing pauses (saves API calls)
    }

    private void setPlace(double lat, double lng, String id) {
        hasPlace = true;
        placeLat = lat;
        placeLng = lng;
        placeId = id;
        locationStatusTv.setText("\u2713 Location set \u2013 students will see this dorm on the map.");
        locationStatusTv.setTextColor(getColor(R.color.statusGreen));
    }

    private void clearPlace() {
        hasPlace = false;
        placeId = null;
        locationStatusTv.setText(GoogleApis.isConfigured(this)
                ? "Pick a suggestion so your dorm shows on the map."
                : "Map location needs a Google API key (see MAPS_SETUP.md).");
        locationStatusTv.setTextColor(getColor(R.color.inkSoft));
    }

    // ---- validation + save -------------------------------------------------------------

    private String text(TextInputEditText e) {
        return e.getText() == null ? "" : e.getText().toString().trim();
    }

    /** Returns the number, or -1 when empty / not a number. */
    private int number(TextInputEditText e) {
        String s = text(e);
        if (s.isEmpty()) return -1;
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    private void clearErrors() {
        for (TextInputLayout t : Arrays.asList(nameTil, typeTil, addressTil, descTil, priceTil, depositTil,
                advanceTil, leaseTil, totalTil, availTil, rulesTil, contactNameTil, phoneTil, emailTil)) {
            t.setError(null);
        }
    }

    private boolean validate() {
        clearErrors();
        boolean ok = true;
        View firstBad = null;

        if (text(nameEtv).isEmpty()) { nameTil.setError("Listing name is required."); ok = false; firstBad = nameTil; }
        String type = typeActv.getText() == null ? "" : typeActv.getText().toString();
        if (!type.equals(Dorm.TYPE_SOLO) && !type.equals(Dorm.TYPE_SHARED) && !type.equals(Dorm.TYPE_BEDSPACE)) {
            typeTil.setError("Choose Solo, Shared or Bedspace."); ok = false; if (firstBad == null) firstBad = typeTil;
        }
        String address = String.valueOf(addressActv.getText()).trim();
        if (address.isEmpty()) { addressTil.setError("Address is required."); ok = false; if (firstBad == null) firstBad = addressTil; }
        if (text(descEtv).isEmpty()) { descTil.setError("Please add a short description."); ok = false; if (firstBad == null) firstBad = descTil; }

        if (number(priceEtv) <= 0) { priceTil.setError("Enter a monthly rate greater than 0 (numbers only)."); ok = false; if (firstBad == null) firstBad = priceTil; }
        if (number(depositEtv) < 0) { depositTil.setError("Enter the deposit (0 if none)."); ok = false; if (firstBad == null) firstBad = depositTil; }
        if (number(advanceEtv) < 0) { advanceTil.setError("Enter advance months (0 if none)."); ok = false; if (firstBad == null) firstBad = advanceTil; }
        if (text(leaseEtv).isEmpty()) { leaseTil.setError("Lease length is required."); ok = false; if (firstBad == null) firstBad = leaseTil; }

        int total = number(totalEtv);
        int avail = number(availEtv);
        if (total <= 0) { totalTil.setError("Total slots must be at least 1."); ok = false; if (firstBad == null) firstBad = totalTil; }
        if (avail < 0) { availTil.setError("Enter available slots (0 if full)."); ok = false; if (firstBad == null) firstBad = availTil; }
        else if (total > 0 && avail > total) { availTil.setError("Cannot be more than total slots."); ok = false; if (firstBad == null) firstBad = availTil; }

        if (text(contactNameEtv).isEmpty()) { contactNameTil.setError("Contact person is required."); ok = false; if (firstBad == null) firstBad = contactNameTil; }
        String phone = text(phoneEtv);
        if (phone.isEmpty()) { phoneTil.setError("Mobile number is required."); ok = false; if (firstBad == null) firstBad = phoneTil; }
        else if (!phone.matches("^09\\d{9}$")) { phoneTil.setError("Use an 11-digit number starting with 09."); ok = false; if (firstBad == null) firstBad = phoneTil; }
        String email = text(emailEtv);
        if (email.isEmpty()) { emailTil.setError("Email is required."); ok = false; if (firstBad == null) firstBad = emailTil; }
        else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) { emailTil.setError("Please enter a valid email address."); ok = false; if (firstBad == null) firstBad = emailTil; }

        if (firstBad != null) firstBad.requestFocus();
        return ok;
    }

    private void save() {
        if (pendingImports > 0) {
            Toast.makeText(this, "Still adding photos \u2013 one moment.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (!validate()) return;

        final Dorm d = editing != null ? editing : new Dorm();
        d.setName(text(nameEtv));
        d.setRoomType(typeActv.getText().toString());
        d.setAddress(String.valueOf(addressActv.getText()).trim());
        d.setDescription(text(descEtv));
        d.setPrice(number(priceEtv));
        d.setDeposit(number(depositEtv));
        d.setAdvanceMonths(number(advanceEtv));
        d.setLease(text(leaseEtv));
        d.setTotalSlots(number(totalEtv));
        d.setAvailableSlots(number(availEtv));
        d.setContact(text(contactNameEtv), text(phoneEtv), text(emailEtv));

        List<String> amenities = new ArrayList<>();
        for (int i = 0; i < amenityGroup.getChildCount(); i++) {
            Chip c = (Chip) amenityGroup.getChildAt(i);
            if (c.isChecked()) amenities.add(c.getText().toString());
        }
        d.setAmenities(amenities);

        List<String> rules = new ArrayList<>();
        for (String line : text(rulesEtv).split("\n")) {
            if (!line.trim().isEmpty()) rules.add(line.trim());
        }
        d.setHouseRules(rules);
        d.setPhotoKeys(new ArrayList<>(photos));

        if (hasPlace) {
            d.setLocation(placeLat, placeLng);
            d.setPlaceId(placeId);
        } else {
            d.clearLocation();
            d.setPlaceId(null);
        }

        // Keep status in sync with vacancy (but never un-hide a hidden listing)
        if (d.getStatus() != Dorm.Status.HIDDEN) {
            d.setStatus(d.getAvailableSlots() > 0 ? Dorm.Status.ACTIVE : Dorm.Status.FULL);
        }

        final boolean adding = editing == null;
        final Set<String> finalPhotos = new HashSet<>(photos);
        final android.content.Context app = getApplicationContext();
        saveBtn.setEnabled(false);
        saveBtn.setText("Saving\u2026");

        Async.io(() -> {
            // No suggestion picked? Try to find the typed address on the map before saving.
            if (!d.hasLocation() && GoogleApis.isConfigured(app)) {
                PlacesApi.PlaceInfo p = DormGeoService.geocodeAddress(app, d.getAddress());
                if (p != null) {
                    d.setLocation(p.lat, p.lng);
                    d.setPlaceId(p.placeId);
                }
            }
            boolean ok;
            try {
                ok = adding ? repo.add(ownerId, d) > 0 : repo.update(ownerId, d);
            } catch (RuntimeException e) {
                ok = false;
            }
            final boolean success = ok;
            Async.main(() -> {
                if (!success) {
                    saveBtn.setEnabled(true);
                    saveBtn.setText("Save Listing");
                    Toast.makeText(this, "Couldn't save the listing. Please try again.", Toast.LENGTH_LONG).show();
                    return;
                }
                saved = true;
                deleteImported(finalPhotos);   // photos added then removed again
                String msg = adding ? "Listing added" : "Listing updated";
                if (!d.hasLocation()) msg += " (no map location \u2013 edit the address and pick a suggestion)";
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                finish();
            });
            // Warm the cache so students see nearby landmarks right away.
            if (success && d.hasLocation()) DormGeoService.loadNearbySpots(app, d);
        });
    }
}
