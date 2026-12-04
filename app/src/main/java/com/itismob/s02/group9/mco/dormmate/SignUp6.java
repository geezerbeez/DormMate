package com.itismob.s02.group9.mco.dormmate;

import android.content.ContentValues;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;

public class SignUp6 extends AppCompatActivity {
    private Button btnAcceptSignUp;
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_sign_up6);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
        this.btnAcceptSignUp = findViewById(R.id.btnAcceptSignUp);
        btnAcceptSignUp.setOnClickListener(v -> saveStudent());


    }
    private void saveStudent() {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser == null) {
            Toast.makeText(this, "Sign in to finish signup.", Toast.LENGTH_SHORT).show();
            return;
        }

        Intent draft = getIntent();
        String firstName = draft.getStringExtra(DatabaseHelper.COL_FIRST_NAME);
        String lastName = draft.getStringExtra(DatabaseHelper.COL_LAST_NAME);
        String birthDate = draft.getStringExtra(DatabaseHelper.COL_BIRTH_DATE);

        if (firstName == null || lastName == null || birthDate == null) {
            Toast.makeText(this, "Go back and complete your signup details.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        ContentValues user = new ContentValues();
        user.put(DatabaseHelper.COL_FIREBASE_UID, firebaseUser.getUid());
        user.put(DatabaseHelper.COL_FIRST_NAME, firstName);
        user.put(DatabaseHelper.COL_LAST_NAME, lastName);

        ContentValues profile = new ContentValues();
        profile.put(DatabaseHelper.COL_BIRTH_DATE, birthDate);
        profile.put(DatabaseHelper.COL_PREFERRED_STAY_TERM,
                draft.getStringExtra(DatabaseHelper.COL_PREFERRED_STAY_TERM));
        profile.put(DatabaseHelper.COL_PREFERRED_GENDER,
                draft.getStringExtra(DatabaseHelper.COL_PREFERRED_GENDER));
        profile.put(DatabaseHelper.COL_UNIVERSITY,
                draft.getStringExtra(DatabaseHelper.COL_UNIVERSITY));

        ArrayList<Long> interestIds = new ArrayList<>();
        long[] selectedIds = draft.getLongArrayExtra(SignUp4.EXTRA_INTEREST_IDS);
        if (selectedIds != null) {
            for (long id : selectedIds) {
                interestIds.add(id);
            }
        }

        btnAcceptSignUp.setEnabled(false);

        new Thread(() -> {
            try {
                SQLiteDatabase db = DatabaseHelper.getInstance(getApplicationContext())
                        .getWritableDatabase();

                db.beginTransaction();
                try {
                    long studentId = new StudentDao(getApplicationContext())
                            .insertStudent(user, profile);
                    new InterestDao(getApplicationContext())
                            .replaceForStudent(studentId, interestIds);

                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
            } catch (SQLiteException e) {
                Log.e("SignUp6", "Could not save student signup", e);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    btnAcceptSignUp.setEnabled(true);
                    Toast.makeText(this, "Could not save your profile. Please try again.",
                            Toast.LENGTH_SHORT).show();
                });
                return;
            }

            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Intent intent = new Intent(this, MainActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
            });
        }).start();
    }
}