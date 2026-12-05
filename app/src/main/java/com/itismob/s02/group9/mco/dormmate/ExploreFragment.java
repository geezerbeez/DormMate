package com.itismob.s02.group9.mco.dormmate;

import android.Manifest;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ListPopupWindow;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Explore tab (student side): search + place autocomplete (Places API), filters, "Near me"
 * (device location / Geolocation API), list view and map view (Google Maps). Data comes from SQLite.
 */
public class ExploreFragment extends Fragment implements ExploreFilterBottomSheet.FilterListener {

    private static final double PLACE_RADIUS_KM = 3.0;   // "near <place>" = within 3 km of it

    private DormFilter filter = new DormFilter();
    private DormRepository repo;
    private DormAdapter adapter;
    private DormMapController mapController;

    private RecyclerView recycler;
    private View mapContainer, emptyState, searchBar;
    private TextView resultCountTv, filterBadgeTv, emptyTitleTv, emptySubTv;
    private ChipGroup typeChipGroup;
    private Chip nearMeChip, nearPlaceChip;
    private EditText searchEtv;

    private boolean syncingChips = false;
    private boolean suppressSearch = false;
    private boolean refIsNearMe = false;

    // place autocomplete
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable suggestRunnable;
    private PlaceSuggestAdapter suggestAdapter;
    private ListPopupWindow suggestPopup;
    private String sessionToken = UUID.randomUUID().toString();

    private ActivityResultLauncher<String[]> locationPermissionLauncher;

    public ExploreFragment() {
        super(R.layout.fragment_explore);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Whatever the user answers, we try to locate: with permission it is precise, without it
        // LocationHelper falls back to Google's Geolocation API (approximate).
        locationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    if (nearMeChip != null && nearMeChip.isChecked()) locateUser();
                });
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = DormRepository.get(requireContext());

        recycler = view.findViewById(R.id.dormRecycler);
        mapContainer = view.findViewById(R.id.mapContainer);
        emptyState = view.findViewById(R.id.emptyState);
        searchBar = view.findViewById(R.id.searchBar);
        resultCountTv = view.findViewById(R.id.resultCountTv);
        filterBadgeTv = view.findViewById(R.id.filterBadgeTv);
        emptyTitleTv = view.findViewById(R.id.emptyTitleTv);
        emptySubTv = view.findViewById(R.id.emptySubTv);
        typeChipGroup = view.findViewById(R.id.typeChipGroup);
        nearMeChip = view.findViewById(R.id.nearMeChip);
        nearPlaceChip = view.findViewById(R.id.nearPlaceChip);
        searchEtv = view.findViewById(R.id.searchEtv);
        ImageButton filterBtn = view.findViewById(R.id.filterBtn);
        MaterialButtonToggleGroup viewToggle = view.findViewById(R.id.viewToggle);
        Button clearBtn = view.findViewById(R.id.clearFiltersBtn);

        adapter = new DormAdapter(new DormAdapter.Listener() {
            @Override public void onDormClick(Dorm dorm) { openDetails(dorm.getId()); }

            @Override public void onSaveToggled(Dorm dorm) { saveToggled(dorm); }
        });
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        mapController = new DormMapController(this, view.findViewById(R.id.mapHost),
                view.findViewById(R.id.mapMessageTv), this::openDetails);

        suggestAdapter = new PlaceSuggestAdapter();

        // ---- search: filters the list as you type, and asks Places for matching locations ----
        searchEtv.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (suppressSearch) return;
                filter.query = s.toString();
                refresh();
                scheduleSuggestions(s.toString());
            }
        });

        // ---- quick chips: room type / saved ----
        viewToggle.check(R.id.listViewBtn);
        typeChipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (syncingChips) return;
            int id = checkedIds.isEmpty() ? R.id.chipAll : checkedIds.get(0);
            filter.savedOnly = id == R.id.chipSaved;
            if (id == R.id.chipSolo) filter.roomType = Dorm.TYPE_SOLO;
            else if (id == R.id.chipShared) filter.roomType = Dorm.TYPE_SHARED;
            else if (id == R.id.chipBedspace) filter.roomType = Dorm.TYPE_BEDSPACE;
            else filter.roomType = null;
            refresh();
        });

        // ---- location: Near me / picked place ----
        nearMeChip.setOnCheckedChangeListener((btn, checked) -> {
            if (syncingChips) return;
            if (checked) {
                if (LocationHelper.hasPermission(requireContext())) {
                    locateUser();
                } else {
                    locationPermissionLauncher.launch(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION});
                }
            } else if (refIsNearMe) {
                clearReference();
            }
        });
        nearPlaceChip.setOnCloseIconClickListener(v -> clearReference());

        // ---- filter sheet ----
        filterBtn.setOnClickListener(v ->
                ExploreFilterBottomSheet.newInstance(filter).show(getChildFragmentManager(), "filter"));

        // ---- list / map ----
        viewToggle.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            boolean showMap = checkedId == R.id.mapViewBtn;
            mapContainer.setVisibility(showMap ? View.VISIBLE : View.GONE);
            if (showMap) mapController.show();
            refresh();
        });

        clearBtn.setOnClickListener(v -> {
            String q = filter.query;
            filter = new DormFilter();
            filter.query = q;
            refIsNearMe = false;
            syncChips();
            refresh();
        });

        refresh();
    }

    @Override
    public void onResume() {
        super.onResume();
        // Pick up changes made elsewhere (owner edits, hearts from the details page)
        if (adapter != null) refresh();
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacksAndMessages(null);
        dismissSuggestions();
        super.onDestroyView();
    }

    @Override
    public void onFilterApplied(DormFilter newFilter) {
        // The sheet only knows price / type / amenities - keep everything else as it was.
        newFilter.query = filter.query;
        newFilter.savedOnly = filter.savedOnly;
        newFilter.refLat = filter.refLat;
        newFilter.refLng = filter.refLng;
        newFilter.refLabel = filter.refLabel;
        newFilter.refDistanceText = filter.refDistanceText;
        newFilter.radiusKm = filter.radiusKm;
        filter = newFilter;
        syncChips();
        refresh();
    }

    // ================================ list =============================================

    private void openDetails(long dormId) {
        Intent i = new Intent(requireContext(), DormDetailsActivity.class);
        i.putExtra(DormDetailsActivity.EXTRA_DORM_ID, dormId);
        startActivity(i);
    }

    private void saveToggled(Dorm dorm) {
        long userId = Session.userId(requireContext());
        if (userId <= 0) {
            dorm.setSaved(false);
            adapter.notifyDataSetChanged();
            Toast.makeText(requireContext(), "Log in to save dorms.", Toast.LENGTH_SHORT).show();
            return;
        }
        repo.setSaved(userId, dorm.getId(), dorm.isSaved());
        if (filter.savedOnly) refresh();   // an un-hearted dorm leaves the Saved list
    }

    private void refresh() {
        if (repo == null || !isAdded()) return;
        long userId = Session.userId(requireContext());
        List<Dorm> results = repo.search(filter, userId);
        adapter.submit(results);

        resultCountTv.setText(results.size() + (results.size() == 1 ? " listing" : " listings"));

        int count = filter.activeCount();
        filterBadgeTv.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
        filterBadgeTv.setText(String.valueOf(count));

        boolean mapShown = mapContainer.getVisibility() == View.VISIBLE;
        boolean empty = results.isEmpty();
        emptyState.setVisibility(empty && !mapShown ? View.VISIBLE : View.GONE);
        recycler.setVisibility(empty || mapShown ? View.GONE : View.VISIBLE);
        if (empty) {
            if (filter.savedOnly) {
                emptyTitleTv.setText("No saved dorms yet");
                emptySubTv.setText("Tap the heart on a listing to save it here.");
            } else if (filter.hasReference() && filter.radiusKm > 0) {
                emptyTitleTv.setText("No dorms near that place");
                emptySubTv.setText("Try another area, or clear the location.");
            } else {
                emptyTitleTv.setText("No dorms match your search");
                emptySubTv.setText("Try a different keyword or clear your filters.");
            }
        }
        if (mapShown) mapController.setDorms(results, DormGeoService.campusNow(requireContext()));
    }

    private void syncChips() {
        syncingChips = true;
        int id = R.id.chipAll;
        if (filter.savedOnly) id = R.id.chipSaved;
        else if (Dorm.TYPE_SOLO.equals(filter.roomType)) id = R.id.chipSolo;
        else if (Dorm.TYPE_SHARED.equals(filter.roomType)) id = R.id.chipShared;
        else if (Dorm.TYPE_BEDSPACE.equals(filter.roomType)) id = R.id.chipBedspace;
        typeChipGroup.check(id);

        nearMeChip.setChecked(refIsNearMe && filter.hasReference());
        boolean placeRef = filter.hasReference() && !refIsNearMe;
        nearPlaceChip.setVisibility(placeRef ? View.VISIBLE : View.GONE);
        if (placeRef) nearPlaceChip.setText(filter.refLabel);
        syncingChips = false;
    }

    // ================================ location =========================================

    /** "Near me": get the device location, then sort the list by distance from it. */
    private void locateUser() {
        Toast.makeText(requireContext(), "Finding your location\u2026", Toast.LENGTH_SHORT).show();
        LocationHelper.locate(requireContext(), (point, precise) -> {
            if (!isAdded()) return;
            if (point == null) {
                syncingChips = true;
                nearMeChip.setChecked(false);
                syncingChips = false;
                Toast.makeText(requireContext(),
                        "Couldn't find your location. Check location settings and internet.", Toast.LENGTH_LONG).show();
                return;
            }
            filter.refLat = point.lat;
            filter.refLng = point.lng;
            filter.refLabel = "Near me";
            filter.refDistanceText = precise ? "from you" : "from you (approx.)";
            filter.radiusKm = 0;               // no cut-off, just nearest first
            refIsNearMe = true;
            syncChips();
            refresh();
            if (!precise) {
                Toast.makeText(requireContext(),
                        "Using your approximate location. Allow location access for exact distances.",
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void clearReference() {
        filter.clearReference();
        refIsNearMe = false;
        syncChips();
        refresh();
    }

    // ================================ place autocomplete ===============================

    private void scheduleSuggestions(String text) {
        if (suggestRunnable != null) handler.removeCallbacks(suggestRunnable);
        final String q = text == null ? "" : text.trim();
        if (q.length() < 3 || !GoogleApis.isConfigured(requireContext())) {
            dismissSuggestions();
            return;
        }
        // Bias suggestions to where the student already is looking (reference, else their campus).
        DormGeoService.Campus campus = DormGeoService.campusNow(requireContext());
        final double biasLat = filter.hasReference() ? filter.refLat : campus.lat;
        final double biasLng = filter.hasReference() ? filter.refLng : campus.lng;

        suggestRunnable = () -> fetchSuggestions(q, biasLat, biasLng);
        handler.postDelayed(suggestRunnable, 350);   // wait until they pause typing (saves API calls)
    }

    private void fetchSuggestions(String q, double biasLat, double biasLng) {
        if (!isAdded()) return;
        final android.content.Context app = requireContext().getApplicationContext();
        final String token = sessionToken;
        Async.io(() -> {
            List<PlacesApi.PlaceSuggestion> found;
            try {
                found = GoogleApis.places(app).autocomplete(q, token, biasLat, biasLng);
            } catch (GoogleApiClient.ApiException e) {
                found = new ArrayList<>();
            }
            final List<PlacesApi.PlaceSuggestion> result = found;
            Async.main(() -> {
                if (!isAdded()) return;
                // The user kept typing while we were waiting - this answer is already out of date.
                if (!q.equals(searchEtv.getText().toString().trim())) return;
                showSuggestions(result);
            });
        });
    }

    private void showSuggestions(List<PlacesApi.PlaceSuggestion> list) {
        if (list.isEmpty() || !searchEtv.hasFocus()) {
            dismissSuggestions();
            return;
        }
        suggestAdapter.setItems(list);
        if (suggestPopup == null) {
            suggestPopup = new ListPopupWindow(requireContext());
            suggestPopup.setAdapter(suggestAdapter);
            suggestPopup.setAnchorView(searchBar);
            suggestPopup.setWidth(ListPopupWindow.MATCH_PARENT);
            suggestPopup.setHeight(ListPopupWindow.WRAP_CONTENT);
            suggestPopup.setModal(false);   // keep the keyboard / typing working
            suggestPopup.setInputMethodMode(ListPopupWindow.INPUT_METHOD_NEEDED);
            suggestPopup.setBackgroundDrawable(new ColorDrawable(Color.WHITE));
            suggestPopup.setOnItemClickListener((parent, v, position, id) ->
                    onSuggestionPicked(suggestAdapter.getItem(position)));
        }
        if (!suggestPopup.isShowing()) suggestPopup.show();
    }

    private void dismissSuggestions() {
        if (suggestPopup != null && suggestPopup.isShowing()) suggestPopup.dismiss();
    }

    private void onSuggestionPicked(PlacesApi.PlaceSuggestion s) {
        dismissSuggestions();
        final android.content.Context app = requireContext().getApplicationContext();
        final String token = sessionToken;
        sessionToken = UUID.randomUUID().toString();   // the details call below ends this billing session

        Async.io(() -> {
            PlacesApi.PlaceInfo place = null;
            try {
                place = GoogleApis.places(app).getPlace(s.placeId, token);
            } catch (GoogleApiClient.ApiException ignored) { }
            final PlacesApi.PlaceInfo p = place;
            Async.main(() -> {
                if (!isAdded()) return;
                if (p == null) {
                    Toast.makeText(requireContext(), "Couldn't open that place. Try again.", Toast.LENGTH_SHORT).show();
                    return;
                }
                filter.refLat = p.lat;
                filter.refLng = p.lng;
                filter.refLabel = "Near " + s.mainText;
                filter.refDistanceText = "from " + s.mainText;
                filter.radiusKm = PLACE_RADIUS_KM;
                refIsNearMe = false;

                suppressSearch = true;
                searchEtv.setText("");
                suppressSearch = false;
                filter.query = "";
                searchEtv.clearFocus();

                syncChips();
                refresh();
            });
        });
    }
}
