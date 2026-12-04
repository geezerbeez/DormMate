package com.itismob.s02.group9.mco.dormmate;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.slider.RangeSlider;

import java.text.NumberFormat;
import java.util.Locale;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import java.util.List;
import android.database.Cursor;
import java.util.ArrayList;


public class ProfileFragment extends Fragment {

    private int CURRENT_USER_ID;

    private final NumberFormat moneyFormat = NumberFormat.getNumberInstance(Locale.US);

    public ProfileFragment() {
        super(R.layout.fragment_profile);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        view.findViewById(R.id.editButtonIb).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), EditProfile.class)));
    }

    // Runs every time the fragment comes back into view, e.g. after saving in EditProfile
    @Override
    public void onResume() {
        super.onResume();
        View root = getView();
        if (root != null) showProfile(root);
    }

    private void showProfile(View root) {
        StudentProfileDao dao = new StudentProfileDao(requireContext());
        dao.ensureDemoProfile(); // TEMPORARY: delete once sign-up creates the real rows
        CURRENT_USER_ID = dao.currentUserId();
        StudentProfile p = dao.getProfile(CURRENT_USER_ID);
        if (p == null) return;

        setText(root, R.id.nameTv, p.getFullName());
        showPhoto(root, p.getCoverKey());
        showCompleteness(root, p);

        Integer age = p.getAge();
        setText(root, R.id.genderTv, p.getGender());
        setText(root, R.id.ageTv, age == null ? "" : String.valueOf(age));
        setText(root, R.id.courseTv, p.getCourse());
        setText(root, R.id.universityTv, p.getUniversity());

        Integer budgetMin = p.getBudgetMin(), budgetMax = p.getBudgetMax();
        if (budgetMin != null && budgetMax != null) {
            setText(root, R.id.budgetRangeTv, "₱" + moneyFormat.format(budgetMin)
                    + "–₱" + moneyFormat.format(budgetMax));
            ((RangeSlider) root.findViewById(R.id.budgetSlider))
                    .setValues((float) budgetMin, (float) budgetMax);
        }
        setText(root, R.id.areaTv, p.getPreferredArea());

        setText(root, R.id.stayTermTv, StudentProfile.stayTermToLabel(p.getPreferredStayTerm()));

        ChipGroup interestsGroup = root.findViewById(R.id.interestsChipGroup);
        interestsGroup.removeAllViews(); // onResume runs again after editing
        List<String> interests = new ArrayList<>();
        try (Cursor c = new InterestDao(requireContext()).listForStudent(CURRENT_USER_ID)) {
            int nameCol = c.getColumnIndexOrThrow(DatabaseHelper.COL_NAME);
            while (c.moveToNext()) interests.add(c.getString(nameCol));
        }
        for (String name : interests) {
            Chip chip = (Chip) getLayoutInflater()
                    .inflate(R.layout.item_interest_display, interestsGroup, false);
            chip.setText(name);
            interestsGroup.addView(chip);
        }
        root.findViewById(R.id.interestsEmptyTv)
                .setVisibility(interests.isEmpty() ? View.VISIBLE : View.GONE);

        setText(root, R.id.roommateGenderTv, p.getPreferredGender());
        Integer ageMin = p.getPreferredAgeMin(), ageMax = p.getPreferredAgeMax();
        if (ageMin != null && ageMax != null) {
            setText(root, R.id.roommateAgeTv, ageMin + "–" + ageMax);
            ((RangeSlider) root.findViewById(R.id.roommateAgeSlider))
                    .setValues((float) ageMin, (float) ageMax);
        }

        setText(root, R.id.additionalInfoTv, p.getAbout());
    }

    private void showPhoto(View root, String coverKey) {
        ProfilePhotos.show((ShapeableImageView) root.findViewById(R.id.profilePicture), coverKey);
    }

    private void showCompleteness(View root, StudentProfile p) {
        int percent = p.getCompletionPercent();
        setText(root, R.id.profileProgressTv, "Profile " + percent + "% complete");
        ((LinearProgressIndicator) root.findViewById(R.id.profileProgressBar)).setProgress(percent);
    }

    private void setText(View root, int viewId, String text) {
        ((TextView) root.findViewById(viewId)).setText(text == null ? "" : text);
    }

    // placeholder data rn; replace with saved data later
//    private void showProfile(View root) {
//        ((TextView) root.findViewById(R.id.nameTv)).setText("Maya Santos");
//        ((ShapeableImageView) root.findViewById(R.id.profilePicture))
//                .setImageResource(R.drawable.img_roommateprofile);
//        ((TextView) root.findViewById(R.id.profileProgressTv)).setText("Profile 100% complete");
//        ((LinearProgressIndicator) root.findViewById(R.id.profileProgressBar)).setProgress(100);
//
//        ((TextView) root.findViewById(R.id.genderTv)).setText("Woman");
//        ((TextView) root.findViewById(R.id.ageTv)).setText("20");
//        ((TextView) root.findViewById(R.id.courseTv)).setText("BA Communication");
//        ((TextView) root.findViewById(R.id.universityTv)).setText("De La Salle University - Manila");
//
//        ((TextView) root.findViewById(R.id.budgetRangeTv)).setText("₱6,000–₱10,000");
//        ((RangeSlider) root.findViewById(R.id.budgetSlider)).setValues(6000f, 10000f);
//        ((TextView) root.findViewById(R.id.areaTv)).setText("Katipunan · UP Diliman · Teacher's Village");
//
//        // ((TextView) root.findViewById(R.id.drinkingTv)).setText("Sometimes");
//        // ((TextView) root.findViewById(R.id.smokingTv)).setText("No");
//        // root.findViewById(R.id.earlySleeperChip).setVisibility(View.GONE);
//        // root.findViewById(R.id.veryTidyChip).setVisibility(View.VISIBLE);
//        // root.findViewById(R.id.quietWeekdaysChip).setVisibility(View.VISIBLE);
//
//        ((TextView) root.findViewById(R.id.roommateGenderTv)).setText("Any gender");
//        ((TextView) root.findViewById(R.id.roommateAgeTv)).setText("18–30");
//        ((RangeSlider) root.findViewById(R.id.roommateAgeSlider)).setValues(18f, 30f);
//
//        ((TextView) root.findViewById(R.id.additionalInfoTv)).setText(
//                "I value clear communication, shared chores, and a calm home for studying.");
//    }
}