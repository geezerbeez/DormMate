package com.itismob.s02.group9.mco.dormmate;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.flexbox.FlexDirection;
import com.google.android.flexbox.FlexWrap;
import com.google.android.flexbox.FlexboxLayoutManager;

import java.util.ArrayList;
import java.util.Arrays;


public class SignUp4 extends AppCompatActivity {
    public static final String EXTRA_INTEREST_IDS = "signup_interest_ids";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_sign_up4);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        ImageButton btnContinue = findViewById(R.id.btnContinue);
        ImageButton btnClearSearch = findViewById(R.id.btnClearSearch);
        EditText etInterestSearch = findViewById(R.id.etInterestSearch);
        TextView btnSkip = findViewById(R.id.btnSkip);
        TextView tvInterestError = findViewById(R.id.tvInterestError);
        RecyclerView rvInterests = findViewById(R.id.rvInterests);

        FlexboxLayoutManager layoutManager = new FlexboxLayoutManager(this);
        layoutManager.setFlexDirection(FlexDirection.ROW);
        layoutManager.setFlexWrap(FlexWrap.WRAP);
        rvInterests.setLayoutManager(layoutManager);



        btnContinue.setEnabled(false);
        btnClearSearch.setOnClickListener(v -> etInterestSearch.setText(""));
        btnSkip.setOnClickListener(v -> openSignUp5(new long[0]));

        new Thread(() -> {
            ArrayList<Interest> interests;
            try {
                interests = new InterestDao(getApplicationContext()).loadSignupCatalog();
            } catch (android.database.sqlite.SQLiteException e) {
                android.util.Log.e("SignUp4", "Could not load interests", e);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        tvInterestError.setText("Could not load interests. You can skip this step.");
                        tvInterestError.setVisibility(View.VISIBLE);
                    }
                });
                return;
            }

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }

                InterestAdapter loadedAdapter = new InterestAdapter(interests);
                loadedAdapter.setOnSelectionChanged(
                        () -> tvInterestError.setVisibility(View.GONE));
                rvInterests.setAdapter(loadedAdapter);
                loadedAdapter.filter(etInterestSearch.getText().toString());

                etInterestSearch.addTextChangedListener(new TextWatcher() {
                    @Override
                    public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

                    @Override
                    public void onTextChanged(CharSequence s, int start, int before, int count) {
                        loadedAdapter.filter(s.toString());
                    }

                    @Override
                    public void afterTextChanged(Editable s) {}
                });

                btnContinue.setEnabled(true);
                btnContinue.setOnClickListener(v -> {
                    int count = loadedAdapter.getSelectedCount();
                    if (count == 5) {
                        openSignUp5(loadedAdapter.getSelectedInterestIds());
                        return;
                    }

                    if (count < 5) {
                        tvInterestError.setText("Please select " + (5 - count) + " more.");
                    } else {
                        tvInterestError.setText("Please remove " + (count - 5) + " to continue.");
                    }
                    tvInterestError.setVisibility(View.VISIBLE);
                });
            });
        }).start();
    }

    private void openSignUp5(long[] interestIds) {
        Intent intent = new Intent(SignUp4.this, SignUp5.class);
        intent.putExtras(getIntent());
        intent.putExtra(EXTRA_INTEREST_IDS, interestIds);
        startActivity(intent);
    }
}