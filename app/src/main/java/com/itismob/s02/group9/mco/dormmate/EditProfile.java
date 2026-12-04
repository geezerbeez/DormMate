package com.itismob.s02.group9.mco.dormmate;

import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.slider.RangeSlider;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;
import java.text.NumberFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import com.google.android.material.chip.Chip;
import java.util.ArrayList;
import java.util.Set;
import android.database.Cursor;
import java.util.HashSet;

public class EditProfile extends AppCompatActivity {

    //    private static final int MIN_AGE = 18;
//    private static final int MAX_AGE = 30;
    private static final int MAX_INFO_LENGTH = 300;

    // Roommate age-range slider limits (must match the slider in the layout)
    private static final float ROOMMATE_AGE_FROM = 18f;
    private static final float ROOMMATE_AGE_TO = 30f;

    private static final String[] GENDERS = {"Female", "Male", "Non-binary", "Prefer not to say"};
    private static final String[] COURSES = {"BA Communication", "BS Computer Science",
            "BS Business Administration", "BS Psychology"};
    private static final String[] AREAS = {
            "Katipunan · UP Diliman · Teacher's Village",
            "Taft · Malate · Vito Cruz",
            "España · Sampaloc · Morayta",
            "BGC · Guadalupe · Poblacion"};
    private static final String[] HABIT_OPTIONS = {"Yes", "Sometimes", "Trying to quit", "No"};

    private TextInputLayout genderLayout, ageLayout, courseLayout, universityLayout, areaLayout,
            drinkingLayout, smokingLayout, additionalInfoLayout;
    private MaterialAutoCompleteTextView genderDropdown, courseDropdown, universityDropdown,
            areaDropdown, drinkingDropdown, smokingDropdown;
    private TextInputEditText ageEt, additionalInfoEt;
    private RangeSlider budgetSlider, roommateAgeSlider;
    private TextView budgetRangeTv, roommateAgeTv;
    private ChipGroup roommateGenderChipGroup;

    private MaterialCardView earlySleeperCard, veryTidyCard, quietWeekdaysCard;

    private ImageView profilePicture, profilePictureEdit;
    private TextView profileProgressTv;
    private LinearProgressIndicator profileProgressBar;
    private Uri selectedPhotoUri; // photo picked in this session (null = none yet)
    private StudentProfile profile;
    private StudentProfileDao dao;
    private String[] universityNames; // loaded from the universities table
    private int CURRENT_USER_ID;
    private static final int MAX_INTERESTS = 5;
    private TextInputLayout stayTermLayout;
    private MaterialAutoCompleteTextView stayTermDropdown;
    private ChipGroup interestsChipGroup;
    private InterestDao interestDao;

    // Opens the system photo picker (no storage permission needed)
    private final ActivityResultLauncher<PickVisualMediaRequest> photoPicker =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    selectedPhotoUri = uri;
                    profilePicture.setImageURI(uri);
                    updateProgress();
                }
            });

    private final NumberFormat moneyFormat = NumberFormat.getNumberInstance(Locale.US);
    private View firstInvalid; // first field that failed validation (to focus it)

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        dao = new StudentProfileDao(this);
        CURRENT_USER_ID = dao.currentUserId();
        interestDao = new InterestDao(this);
        universityNames = loadUniversityNames();

        bindViews();
        ageEt.setFocusable(false);
        ageEt.setCursorVisible(false);
        ageEt.setKeyListener(null); // read-only: age comes from the date of birth
        setupDropdown(genderLayout, genderDropdown, GENDERS);
        setupDropdown(courseLayout, courseDropdown, COURSES);
        setupDropdown(universityLayout, universityDropdown, universityNames);
        setupDropdown(areaLayout, areaDropdown, AREAS);
        setupDropdown(stayTermLayout, stayTermDropdown, StudentProfile.STAY_TERM_LABELS);

        // setupDropdown(drinkingLayout, drinkingDropdown, HABIT_OPTIONS);
        // setupDropdown(smokingLayout, smokingDropdown, HABIT_OPTIONS);
        // setupHabitCard(earlySleeperCard);
        // setupHabitCard(veryTidyCard);
        // setupHabitCard(quietWeekdaysCard);
        setupBudgetSlider();
        setupRoommateAgeSlider();
        clearErrorOnEdit(ageLayout, ageEt);
        clearErrorOnEdit(additionalInfoLayout, additionalInfoEt);
        setupProfilePhoto();
        setupInterestChips();
        loadProfile();
        updateProgress();

        findViewById(R.id.backButtonIb).setOnClickListener(v -> finish());
        findViewById(R.id.saveButton).setOnClickListener(v -> onSavePressed());
    }

    private void bindViews() {
        genderLayout = findViewById(R.id.genderLayout);
        ageLayout = findViewById(R.id.ageLayout);
        courseLayout = findViewById(R.id.courseLayout);
        universityLayout = findViewById(R.id.universityLayout);
        areaLayout = findViewById(R.id.areaLayout);
        drinkingLayout = findViewById(R.id.drinkingLayout);
        smokingLayout = findViewById(R.id.smokingLayout);
        additionalInfoLayout = findViewById(R.id.additionalInfoLayout);

        genderDropdown = findViewById(R.id.genderDropdown);
        courseDropdown = findViewById(R.id.courseDropdown);
        universityDropdown = findViewById(R.id.universityDropdown);
        areaDropdown = findViewById(R.id.areaDropdown);
        drinkingDropdown = findViewById(R.id.drinkingDropdown);
        smokingDropdown = findViewById(R.id.smokingDropdown);
        earlySleeperCard = findViewById(R.id.earlySleeperCard);
        veryTidyCard = findViewById(R.id.veryTidyCard);
        quietWeekdaysCard = findViewById(R.id.quietWeekdaysCard);

        ageEt = findViewById(R.id.ageEt);
        additionalInfoEt = findViewById(R.id.additionalInfoEt);

        budgetSlider = findViewById(R.id.budgetSlider);
        budgetRangeTv = findViewById(R.id.budgetRangeTv);
        roommateAgeSlider = findViewById(R.id.roommateAgeSlider);
        roommateAgeTv = findViewById(R.id.roommateAgeTv);

        roommateGenderChipGroup = findViewById(R.id.roommateGenderChipGroup);

        profilePicture = findViewById(R.id.profilePicture);
        profilePictureEdit = findViewById(R.id.profilePictureEdit);
        profileProgressTv = findViewById(R.id.profileProgressTv);
        profileProgressBar = findViewById(R.id.profileProgressBar);

        stayTermLayout = findViewById(R.id.stayTermLayout);
        stayTermDropdown = findViewById(R.id.stayTermDropdown);
        interestsChipGroup = findViewById(R.id.interestsChipGroup);
    }

    // Setup
    private String[] loadUniversityNames() {
        List<University> universities = new UniversityDao(this).getAll();
        String[] names = new String[universities.size()];
        for (int i = 0; i < names.length; i++) names[i] = universities.get(i).getName();
        return names;
    }

    private void setupDropdown(TextInputLayout layout, MaterialAutoCompleteTextView dropdown,
                               String[] options) {
        dropdown.setAdapter(new ArrayAdapter<>(
                this, android.R.layout.simple_list_item_1, options));
        clearErrorOnEdit(layout, dropdown);

        // if the menu closes with nothing chosen, drop focus so the hint returns
        dropdown.setOnDismissListener(() -> {
            if (dropdown.getText().toString().trim().isEmpty()) {
                dropdown.clearFocus();
            }
        });
    }

    // Each card toggles on its own, so picking one doesn't unselect the others
//    private void setupHabitCard(MaterialCardView card) {
//        card.setCheckable(true);
//        card.setOnClickListener(v -> card.setChecked(!card.isChecked()));
//        card.setOnCheckedChangeListener((c, checked) -> {
//            c.setCardBackgroundColor(Color.parseColor(checked ? "#DCEFE6" : "#FFFFFF"));
//            c.setStrokeColor(Color.parseColor(checked ? "#2F7D5B" : "#E8E2D9"));
//            ((TextView) c.getChildAt(0))
//                    .setTextColor(Color.parseColor(checked ? "#2F7D5B" : "#000000"));
//        });
//    }

    // Habits are optional and independent, so no validation is needed
//    private List<String> getSelectedHabits() {
//        List<String> habits = new java.util.ArrayList<>();
//        if (earlySleeperCard.isChecked()) habits.add("Early sleeper");
//        if (veryTidyCard.isChecked()) habits.add("Very tidy");
//        if (quietWeekdaysCard.isChecked()) habits.add("Quiet weekdays");
//        return habits;
//    }

    private void setupBudgetSlider() {
        budgetSlider.setValues(6000f, 10000f); // otherwise both thumbs sit at the far left
        updateBudgetLabel();
        budgetSlider.addOnChangeListener((slider, value, fromUser) -> updateBudgetLabel());
    }

    private void updateBudgetLabel() {
        List<Float> v = budgetSlider.getValues();
        budgetRangeTv.setText("₱" + moneyFormat.format(Math.round(v.get(0)))
                + "–₱" + moneyFormat.format(Math.round(v.get(1))));
    }

    private void setupRoommateAgeSlider() {
        roommateAgeSlider.setValues(18f, 24f);
        updateRoommateAgeLabel();
        roommateAgeSlider.addOnChangeListener((slider, value, fromUser) -> updateRoommateAgeLabel());
    }

    private void updateRoommateAgeLabel() {
        List<Float> v = roommateAgeSlider.getValues();
        roommateAgeTv.setText(Math.round(v.get(0)) + "–" + Math.round(v.get(1)));
    }

    private void clearErrorOnEdit(TextInputLayout layout, TextView field) {
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            @Override public void onTextChanged(CharSequence s, int st, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                layout.setError(null);
                updateProgress();
            }
        });
    }

    private void setupProfilePhoto() {
        View.OnClickListener pickPhoto = v -> photoPicker.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build());
        profilePictureEdit.setOnClickListener(pickPhoto); // camera badge
        profilePicture.setOnClickListener(pickPhoto);     // tapping the photo also works
    }

    // Builds a draft from the form and lets StudentProfile compute the percentage, so this
    // always agrees with the profile screen. Birth date comes from sign-up, not from this form.
    private void updateProgress() {
        StudentProfile draft = new StudentProfile(CURRENT_USER_ID);
        draft.setGender(genderDropdown.getText().toString());
        draft.setCourse(courseDropdown.getText().toString());
        draft.setUniversity(universityDropdown.getText().toString());
        draft.setPreferredArea(areaDropdown.getText().toString());
        draft.setPreferredStayTerm(StudentProfile.stayTermToValue(stayTermDropdown.getText().toString().trim()));
        draft.setAbout(additionalInfoEt.getText().toString());
        if (profile != null) {
            draft.setBirthDate(profile.getBirthDate());
            draft.setCoverKey(profile.getCoverKey());
        }
        if (selectedPhotoUri != null) draft.setCoverKey(selectedPhotoUri.toString());

        int percent = draft.getCompletionPercent();
        profileProgressBar.setProgressCompat(percent, true);
        profileProgressTv.setText("Profile " + percent + "% complete");
    }

    // Validation
    private void onSavePressed() {
        if (!validateForm()) return;

        if (profile == null) profile = new StudentProfile(CURRENT_USER_ID);
        profile.setGender(genderDropdown.getText().toString().trim());
        profile.setUniversity(universityDropdown.getText().toString().trim());
        profile.setCourse(courseDropdown.getText().toString().trim());
        profile.setPreferredArea(areaDropdown.getText().toString().trim());
        profile.setPreferredStayTerm(StudentProfile.stayTermToValue(stayTermDropdown.getText().toString().trim()));
        profile.setAbout(additionalInfoEt.getText().toString().trim());

        if (selectedPhotoUri != null) { // copy the picked photo into app storage; cover_key points to it
            try {
                profile.setCoverKey(ProfilePhotos.save(this, selectedPhotoUri, CURRENT_USER_ID));
            } catch (IOException e) {
                Toast.makeText(this, "Couldn't save your photo", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        List<Float> b = budgetSlider.getValues();
        profile.setBudgetMin(Math.round(b.get(0)));
        profile.setBudgetMax(Math.round(b.get(1)));
        List<Float> a = roommateAgeSlider.getValues();
        profile.setPreferredAgeMin(Math.round(a.get(0)));
        profile.setPreferredAgeMax(Math.round(a.get(1)));

        int chip = roommateGenderChipGroup.getCheckedChipId();
        profile.setPreferredGender(chip == R.id.chipMale ? "Male"
                : chip == R.id.chipFemale ? "Female" : "No preference");

        if (dao.saveProfile(profile)) {
            interestDao.replaceForStudent(CURRENT_USER_ID, getSelectedInterestIds());
            Toast.makeText(this, "Profile updated!", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            Toast.makeText(this, "Couldn't save your profile", Toast.LENGTH_SHORT).show();
        }
    }

    private boolean validateForm() {
        firstInvalid = null;
        boolean valid = true;

        // Dropdowns: just make sure something was picked
        valid &= requireSelection(genderLayout, genderDropdown, GENDERS, "Please select your gender");
        // valid &= validateAge();
        valid &= requireSelection(courseLayout, courseDropdown, COURSES, "Please select your course");
        valid &= requireSelection(universityLayout, universityDropdown, universityNames, "Please select your university");
        valid &= requireSelection(areaLayout, areaDropdown, AREAS, "Please select a preferred area");
        valid &= requireSelection(stayTermLayout, stayTermDropdown, StudentProfile.STAY_TERM_LABELS, "Please select a stay term duration");
        // valid &= requireSelection(drinkingLayout, drinkingDropdown, "Select one");
        // valid &= requireSelection(smokingLayout, smokingDropdown, "Select one");

        // Roommate gender: one chip must be selected
        if (roommateGenderChipGroup.getCheckedChipId() == View.NO_ID) {
            Toast.makeText(this, "Select a roommate gender preference", Toast.LENGTH_SHORT).show();
            if (firstInvalid == null) firstInvalid = roommateGenderChipGroup;
            valid = false;
        }

        // Roommate age range: guard against values outside the allowed span
        List<Float> ages = roommateAgeSlider.getValues();
        if (ages.get(0) < ROOMMATE_AGE_FROM || ages.get(1) > ROOMMATE_AGE_TO
                || ages.get(0) > ages.get(1)) {
            Toast.makeText(this, "Choose a valid roommate age range", Toast.LENGTH_SHORT).show();
            if (firstInvalid == null) firstInvalid = roommateAgeSlider;
            valid = false;
        }

        // Additional information (optional, length cap only)
        String info = additionalInfoEt.getText().toString().trim();
        if (info.length() > MAX_INFO_LENGTH) {
            valid &= fail(additionalInfoLayout, additionalInfoEt,
                    "Keep this under " + MAX_INFO_LENGTH + " characters (currently " + info.length() + ")");
        }

        if (firstInvalid != null) firstInvalid.requestFocus();
        return valid;
    }

//    private boolean validateAge() {
//        String age = ageEt.getText().toString().trim();
//
//        if (age.isEmpty()) {
//            return fail(ageLayout, ageEt, "Age is required");
//        }
//        if (!age.matches("\\d{1,3}")) {
//            return fail(ageLayout, ageEt, "Age must be a whole number");
//        }
//        int value = Integer.parseInt(age);
//        if (value < MIN_AGE || value > MAX_AGE) {
//            return fail(ageLayout, ageEt, "Age must be between " + MIN_AGE + " and " + MAX_AGE);
//        }
//        return true;
//    }

    // Something must be picked, and it must be one of the current options
    // (an old saved value that is no longer in the list has to be re-picked).
    private boolean requireSelection(TextInputLayout layout, TextView field,
                                     String[] options, String message) {
        String value = field.getText().toString().trim();
        if (value.isEmpty()) {
            return fail(layout, field, message);
        }
        if (!Arrays.asList(options).contains(value)) {
            return fail(layout, field, "Please pick one from the list");
        }
        return true;
    }

    // Shows the error on the field, remembers the first bad field, returns false.
    private boolean fail(TextInputLayout layout, View field, String message) {
        layout.setError(message);
        if (firstInvalid == null) firstInvalid = field;
        return false;
    }

    private void loadProfile() {
        dao.ensureDemoProfile();     // temporary
        profile = dao.getProfile(CURRENT_USER_ID);
        if (profile == null) {
            ProfilePhotos.show(profilePicture, null);
            return;
        }
        ProfilePhotos.show(profilePicture, profile.getCoverKey());

        ((TextView) findViewById(R.id.nameTv)).setText(profile.getFullName());
        genderDropdown.setText(profile.getGender(), false);     // false = don't filter the list
        ageEt.setText(profile.getAge() == null ? "" : String.valueOf(profile.getAge()));
        universityDropdown.setText(profile.getUniversity(), false);
        courseDropdown.setText(profile.getCourse(), false);
        areaDropdown.setText(profile.getPreferredArea(), false);
        stayTermDropdown.setText(StudentProfile.stayTermToLabel(profile.getPreferredStayTerm()), false);

        Set<Long> mine = new HashSet<>();
        try (Cursor c = interestDao.listForStudent(CURRENT_USER_ID)) {
            int idCol = c.getColumnIndexOrThrow(DatabaseHelper.COL_ID);
            while (c.moveToNext()) mine.add(c.getLong(idCol));
        }
        for (int i = 0; i < interestsChipGroup.getChildCount(); i++) {
            Chip chip = (Chip) interestsChipGroup.getChildAt(i);
            chip.setChecked(mine.contains((Long) chip.getTag()));
        }

        additionalInfoEt.setText(profile.getAbout());

        if (profile.getBudgetMin() != null && profile.getBudgetMax() != null)
            budgetSlider.setValues((float) profile.getBudgetMin(), (float) profile.getBudgetMax());
        if (profile.getPreferredAgeMin() != null && profile.getPreferredAgeMax() != null)
            roommateAgeSlider.setValues((float) profile.getPreferredAgeMin(),
                    (float) profile.getPreferredAgeMax());

        String pg = profile.getPreferredGender();
        if ("Male".equals(pg)) roommateGenderChipGroup.check(R.id.chipMale);
        else if ("Female".equals(pg)) roommateGenderChipGroup.check(R.id.chipFemale);
        else if (pg != null) roommateGenderChipGroup.check(R.id.chipAnyGender);
    }

    private void setupInterestChips() {
        for (Interest interest : interestDao.loadSignupCatalog()) {
            Chip chip = (Chip) getLayoutInflater()
                    .inflate(R.layout.item_interest_choice, interestsChipGroup, false);
            chip.setText(interest.getName());
            chip.setTag(interest.getId());
            chip.setOnCheckedChangeListener((c, checked) -> {
                if (checked && getSelectedInterestIds().size() > MAX_INTERESTS) {
                    c.setChecked(false);
                    Toast.makeText(this, "Pick up to " + MAX_INTERESTS + " interests",
                            Toast.LENGTH_SHORT).show();
                }
            });
            interestsChipGroup.addView(chip);
        }
    }

    private List<Long> getSelectedInterestIds() {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < interestsChipGroup.getChildCount(); i++) {
            Chip chip = (Chip) interestsChipGroup.getChildAt(i);
            if (chip.isChecked()) ids.add((Long) chip.getTag());
        }
        return ids;
    }
}