package com.itismob.s02.group9.mco.dormmate;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class SignUp5 extends AppCompatActivity {
    public static final String EXTRA_UNIVERSITY_ID = "university_id";

    private final Map<String, University> universitiesByLabel = new LinkedHashMap<>();
    private AutoCompleteTextView universityField;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_sign_up5);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets contentInsets = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime()
            );
            view.setPadding(
                    contentInsets.left,
                    contentInsets.top,
                    contentInsets.right,
                    contentInsets.bottom
            );
            return insets;
        });

        universityField = findViewById(R.id.actUniversity);
        setupUniversityPicker();

        ImageButton continueButton = findViewById(R.id.btnContinue);
        TextView skipButton = findViewById(R.id.btnSkip);

        continueButton.setOnClickListener(view -> {
            String label = universityField.getText().toString().trim();
            University university = universitiesByLabel.get(label);

            if (!label.isEmpty() && university == null) {
                universityField.requestFocus();
                universityField.setError("Choose a university from the list or clear this field.");
                universityField.showDropDown();
                return;
            }

            openNextStep(university);
        });

        skipButton.setOnClickListener(view -> openNextStep(null));
    }
    private void setupUniversityPicker() {
        universityField.setThreshold(1);

        new Thread(() -> {
            try {
                java.util.List<University> universities =
                        new UniversityDao(getApplicationContext()).getAll();

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    ArrayList<String> labels = new ArrayList<>();
                    for (University university : universities) {
                        String label = university.getName() + " (" + university.getAcronym() + ")";
                        labels.add(label);
                        universitiesByLabel.put(label, university);
                    }

                    universityField.setAdapter(new ArrayAdapter<>(
                            this, android.R.layout.simple_dropdown_item_1line, labels));
                });
            } catch (android.database.sqlite.SQLiteException e) {
                android.util.Log.e("SignUp5", "Could not load universities", e);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        universityField.setError("Could not load universities. You can skip this step.");
                    }
                });
            }
        }).start();
    }


    private void openNextStep(University university) {
        Intent intent = new Intent(this, SignUp6.class);
        intent.putExtras(getIntent());

        if (university != null) {
            intent.putExtra(EXTRA_UNIVERSITY_ID, university.getId());
            intent.putExtra(DatabaseHelper.COL_UNIVERSITY, university.getName());
        }

        startActivity(intent);
    }
}