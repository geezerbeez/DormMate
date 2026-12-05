package com.itismob.s02.group9.mco.dormmate;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;

public class RoommateProfileActivity extends AppCompatActivity {

    public static final String EXTRA_ROOMMATE_ID = "roommate_id";

    private ImageButton btnBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_roommate_profile);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, 0, bars.right, bars.bottom);
            findViewById(R.id.topBar).setPadding(0, bars.top, 0, 0);
            return insets;
        });

        btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(v -> finish());

        View connectBar = (View) findViewById(R.id.btnConnect).getParent();
        connectBar.setVisibility(View.GONE);


        String id = getIntent().getStringExtra(EXTRA_ROOMMATE_ID);
        Roommate roommate = null;
        if (id != null) {
            try {
                long myId = new StudentProfileDao(this).currentUserId();
                roommate = new RoommateRepository(this).loadById(myId, Long.parseLong(id));
            } catch (NumberFormatException ignored) {
            }
        }
        if (roommate == null) {
            Toast.makeText(this, "Profile not found", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        bind(roommate);

    }

    private void bind(Roommate r) {
        ProfilePhotos.show((ImageView) findViewById(R.id.roommateImage), r.coverKey);

        setText(R.id.roommateNameAge, r.name + ", " + r.age);
        setText(R.id.roommateCourse, r.courseLabel());
        setText(R.id.compatibilityPercent, r.compatibility + "%");

        setText(R.id.aboutUser, "About " + r.name);
        setText(R.id.aboutDesc, r.about);

        setText(R.id.roommateBudget, r.budgetShort());
        setText(R.id.roommateArea, r.areaLabel());
        setText(R.id.roommateStayDuration, r.stayTermLabel());

        setText(R.id.roommateLookingFor, r.lookingFor);

        // Interest chips
        ChipGroup tags = findViewById(R.id.roommateTags);
        tags.removeAllViews();
        for (String tag : r.interests) {
            Chip chip = (Chip) getLayoutInflater()
                    .inflate(R.layout.item_profile_tag_chip, tags, false);
            chip.setText(tag);
            tags.addView(chip);
        }

        // Why you match
        setText(R.id.matchLabel, r.fitLabel());
        findViewById(R.id.matchLabel).setVisibility(r.fitLabel().isEmpty() ? View.GONE : View.VISIBLE);
        setProgress(R.id.budgetProgress, R.id.matchBudgetPercentage, r.budgetMatch);
        setProgress(R.id.lifestyleProgress, R.id.matchLifestylePercentage, r.interestMatch);
        setProgress(R.id.homeprefProgress, R.id.matchHomePrefPercentage, r.homeMatch);
    }

    private void setText(int viewId, String text) {
        ((TextView) findViewById(viewId)).setText(text);
    }

    private void setProgress(int barId, int percentTextId, int value) {
        ((LinearProgressIndicator) findViewById(barId)).setProgress(value);
        setText(percentTextId, value + "%");
    }
}
