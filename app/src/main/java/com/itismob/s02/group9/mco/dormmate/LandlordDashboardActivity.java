package com.itismob.s02.group9.mco.dormmate;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Dorm-owner home: Manage Dormitory Listings (view, edit, hide, mark full, delete, add) - saved in SQLite. */
public class LandlordDashboardActivity extends AppCompatActivity implements LandlordListingAdapter.Actions {

    private DormRepository repo;
    private long ownerId;

    private LandlordListingAdapter adapter;
    private RecyclerView recycler;
    private View emptyState;
    private ChipGroup statusChipGroup;
    private TextView statListings, statVacant, statInquiries;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_landlord_dashboard);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Only a logged-in dorm owner may be here. LogIn passes USER_ID; Session covers every other way in.
        long fromIntent = getIntent().getLongExtra("USER_ID", -1);
        ownerId = fromIntent > 0 ? fromIntent : Session.userId(this);
        if (ownerId <= 0) {                       // nobody logged in
            Toast.makeText(this, "Please log in with a dorm-owner account.", Toast.LENGTH_LONG).show();
            logOut();
            return;
        }
        if (!Session.isLandlord(this)) {          // logged in, but as a student - just leave
            Toast.makeText(this, "This page is for dorm owners.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        repo = DormRepository.get(this);

        recycler = findViewById(R.id.listingRecycler);
        emptyState = findViewById(R.id.emptyState);
        statusChipGroup = findViewById(R.id.statusChipGroup);
        statListings = findViewById(R.id.statListingsTv);
        statVacant = findViewById(R.id.statVacantTv);
        statInquiries = findViewById(R.id.statInquiriesTv);
        ExtendedFloatingActionButton fab = findViewById(R.id.addListingFab);

        adapter = new LandlordListingAdapter(this);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        statusChipGroup.setOnCheckedStateChangeListener((group, ids) -> refresh());

        fab.setOnClickListener(v ->
                startActivity(new Intent(this, LandlordAddEditListingActivity.class)));

        findViewById(R.id.exitBtn).setOnClickListener(v -> logOut());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (repo != null) refresh(); // pick up anything added/edited on the form screen
    }

    private void logOut() {
        FirebaseAuth.getInstance().signOut();
        Session.clear();
        Intent i = new Intent(this, LogIn.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(i);
        finish();
    }

    private void refresh() {
        List<Dorm> all = repo.listByOwner(ownerId);

        // Summary numbers
        int slots = 0, inquiries = 0;
        for (Dorm d : all) {
            if (d.getStatus() == Dorm.Status.ACTIVE) slots += d.getAvailableSlots();
            inquiries += d.getInquiries();
        }
        statListings.setText(String.valueOf(all.size()));
        statVacant.setText(String.valueOf(slots));
        statInquiries.setText(String.valueOf(inquiries));

        // Status filter
        int checked = statusChipGroup.getCheckedChipId();
        List<Dorm> shown = new ArrayList<>();
        for (Dorm d : all) {
            if (checked == R.id.chipStatusActive && d.getStatus() != Dorm.Status.ACTIVE) continue;
            if (checked == R.id.chipStatusFull && d.getStatus() != Dorm.Status.FULL) continue;
            if (checked == R.id.chipStatusHidden && d.getStatus() != Dorm.Status.HIDDEN) continue;
            shown.add(d);
        }
        adapter.submit(shown);
        emptyState.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        recycler.setVisibility(shown.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // ---- row actions -------------------------------------------------------------------

    @Override
    public void onPreview(Dorm dorm) {
        Intent i = new Intent(this, DormDetailsActivity.class);
        i.putExtra(DormDetailsActivity.EXTRA_DORM_ID, dorm.getId());
        i.putExtra(DormDetailsActivity.EXTRA_PREVIEW, true);
        startActivity(i);
    }

    @Override
    public void onEdit(Dorm dorm) {
        Intent i = new Intent(this, LandlordAddEditListingActivity.class);
        i.putExtra(LandlordAddEditListingActivity.EXTRA_DORM_ID, dorm.getId());
        startActivity(i);
    }

    @Override
    public void onToggleVisibility(Dorm dorm) {
        boolean wasHidden = dorm.getStatus() == Dorm.Status.HIDDEN;
        // Showing again: back to Active, or Full if there are no free slots.
        Dorm.Status next = !wasHidden ? Dorm.Status.HIDDEN
                : (dorm.getAvailableSlots() > 0 ? Dorm.Status.ACTIVE : Dorm.Status.FULL);
        if (repo.setStatus(ownerId, dorm.getId(), next)) {
            Toast.makeText(this, wasHidden ? "Listing is now visible to students" : "Listing hidden from Explore",
                    Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    @Override
    public void onToggleFull(Dorm dorm) {
        Dorm.Status next = dorm.getStatus() == Dorm.Status.FULL ? Dorm.Status.ACTIVE : Dorm.Status.FULL;
        repo.setStatus(ownerId, dorm.getId(), next);
        refresh();
    }

    @Override
    public void onDelete(Dorm dorm) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete listing?")
                .setMessage("\"" + dorm.getName() + "\" will be removed permanently.")
                .setPositiveButton("Delete", (d, w) -> {
                    if (repo.delete(ownerId, dorm.getId())) {
                        Toast.makeText(this, "Listing deleted", Toast.LENGTH_SHORT).show();
                    }
                    refresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void onShowInquiries(Dorm dorm) {
        List<DormRepository.Inquiry> list = repo.listInquiries(dorm.getId());
        StringBuilder sb = new StringBuilder();
        DateFormat fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        for (DormRepository.Inquiry q : list) {
            sb.append(q.studentName).append(" \u2014 ")
                    .append(InquiryDao.CALL.equals(q.channel) ? "called" : "emailed").append("\n")
                    .append(fmt.format(new Date(q.timeMs)));
            if (q.studentPhone != null && !q.studentPhone.isEmpty()) sb.append(" \u00B7 ").append(q.studentPhone);
            sb.append("\n\n");
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle("Inquiries \u2013 " + dorm.getName())
                .setMessage(list.isEmpty() ? "No one has contacted you about this listing yet." : sb.toString().trim())
                .setPositiveButton("Close", null)
                .show();
    }
}
