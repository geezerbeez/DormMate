package com.itismob.s02.group9.mco.dormmate;

import android.content.Intent;
import android.database.Cursor;
import android.os.Bundle;
import android.util.Log;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.facebook.CallbackManager;
import com.facebook.FacebookCallback;
import com.facebook.FacebookException;
import com.facebook.login.LoginManager;
import com.facebook.login.LoginResult;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FacebookAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWebException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.auth.OAuthProvider;

import java.util.Arrays;

public class SignUpEmail extends AppCompatActivity {

    private EditText etEmailEntry, etPasswordEntry;
    private ImageButton imgbtnEmail;
    private CheckBox cbShowPassword;

    private TextView tvEmptyEmail, tvEmptyPassword, tvInvalidCredentials;

    private static final String TAG = "SignUpEmail";
    private Button signUpGoogleBtn, signUpFacebookBtn;
    private CallbackManager callbackManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_sign_up_email);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        this.etEmailEntry = findViewById(R.id.etEmailEntry);
        this.etPasswordEntry = findViewById(R.id.etPasswordEntry);
        this.imgbtnEmail = findViewById(R.id.imgbtnEmail);
        this.cbShowPassword = findViewById(R.id.cbShowPassword);
        this.tvEmptyEmail = findViewById(R.id.tvEmptyEmail);
        this.tvEmptyPassword = findViewById(R.id.tvEmptyPassword);
        this.tvInvalidCredentials = findViewById(R.id.tvInvalidCredentials);
        this.signUpGoogleBtn = findViewById(R.id.signUpGoogleBtn);
        this.signUpFacebookBtn = findViewById(R.id.signUpFacebookBtn);

        signUpGoogleBtn.setOnClickListener(v -> signUpWithGoogle());
        setUpFacebookSignUp();

        cbShowPassword.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                etPasswordEntry.setTransformationMethod(null);
            } else {
                etPasswordEntry.setTransformationMethod(PasswordTransformationMethod.getInstance());
            }
        });

        imgbtnEmail.setOnClickListener(v -> {
            String email = etEmailEntry.getText().toString().trim();
            String password = etPasswordEntry.getText().toString();


            boolean missingEmail = email.isEmpty();
            boolean missingPassword = password.isEmpty();



            boolean shortPassword = !missingPassword && password.length() < 12;
            tvEmptyPassword.setText(shortPassword
                    ? "* Password must be at least 12 characters"
                    : "* Password is Missing");
            tvEmptyPassword.setVisibility(missingPassword || shortPassword ? View.VISIBLE : View.GONE);

            if (missingEmail) {
                tvEmptyEmail.setText("Enter your email address");
                tvEmptyEmail.setVisibility(View.VISIBLE);
            }
            else {
                tvEmptyEmail.setVisibility(View.GONE);
            }

            if (missingEmail || missingPassword || shortPassword) {
                return;
            }

            setLoading(true);
            FirebaseAuth.getInstance()
                    .createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener(this, task -> {
                        setLoading(false);
                        if (task.isSuccessful()) {
                            Intent intent = new Intent(SignUpEmail.this, SignUp3.class);
                            intent.putExtras(getIntent());
                            startActivity(intent);
                        }
                        else{
                            tvInvalidCredentials.setVisibility(View.VISIBLE);
                        }

                    });




        });

    }

    // Sign up with Google/FB
    private void signUpWithGoogle() {
        setLoading(true);

        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .setServerClientId(getString(R.string.default_web_client_id))
                .build();

        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        CredentialManager.create(this).getCredentialAsync(
                this,
                request,
                null,
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        handleGoogleCredential(result.getCredential());
                    }

                    @Override
                    public void onError(@NonNull GetCredentialException e) {
                        setLoading(false);
                        Log.w(TAG, "Google sign-up failed", e);

                        if (e instanceof GetCredentialCancellationException) {
                            return;
                        }
                        if (e instanceof NoCredentialException) {
                            signUpWithGoogleInBrowser();
                        } else {
                            toast("Google sign-up failed. Please try again.");
                        }
                    }
                });
    }

    private void handleGoogleCredential(Credential credential) {
        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            GoogleIdTokenCredential googleCredential =
                    GoogleIdTokenCredential.createFrom(credential.getData());
            firebaseSignIn(GoogleAuthProvider.getCredential(googleCredential.getIdToken(), null));
        } else {
            setLoading(false);
            toast("Unexpected credential type.");
        }
    }

    private void setUpFacebookSignUp() {
        callbackManager = CallbackManager.Factory.create();

        LoginManager.getInstance().registerCallback(callbackManager,
                new FacebookCallback<>() {
                    @Override
                    public void onSuccess(LoginResult loginResult) {
                        firebaseSignIn(FacebookAuthProvider.getCredential(
                                loginResult.getAccessToken().getToken()));
                    }

                    @Override
                    public void onCancel() {
                        setLoading(false);
                    }

                    @Override
                    public void onError(@NonNull FacebookException error) {
                        setLoading(false);
                        Log.w(TAG, "Facebook sign-up failed", error);
                        toast("Facebook sign-up failed. Please try again.");
                    }
                });

        signUpFacebookBtn.setOnClickListener(v -> {
            setLoading(true);
            LoginManager.getInstance().logInWithReadPermissions(
                    this, callbackManager, Arrays.asList("email", "public_profile"));
        });
    }

    private void firebaseSignIn(AuthCredential credential) {
        FirebaseAuth.getInstance().signInWithCredential(credential).addOnCompleteListener(this, task -> {
            setLoading(false);
            if (!task.isSuccessful()) {
                showAuthError(task.getException());
                return;
            }
            continueAfterFirebaseSignIn();
        });
    }

    private void continueAfterFirebaseSignIn() {
        FirebaseUser firebaseUser = FirebaseAuth.getInstance().getCurrentUser();
        if (firebaseUser == null) {
            toast("Authentication session not found.");
            return;
        }

        // Already registered (this Google/Facebook account has a DormMate account): send them to log in.
        try (Cursor cursor = new UsersDao(this).findByFirebaseUid(firebaseUser.getUid())) {
            if (cursor.moveToFirst()) {
                FirebaseAuth.getInstance().signOut();
                toast("You already have a DormMate account. Please log in instead.");
                return;
            }
        }

        Intent intent = new Intent(SignUpEmail.this, SignUp3.class);
        intent.putExtras(getIntent());
        startActivity(intent);
    }

    private void signUpWithGoogleInBrowser() {
        setLoading(true);
        FirebaseAuth.getInstance()
                .startActivityForSignInWithProvider(this, OAuthProvider.newBuilder("google.com").build())
                .addOnSuccessListener(result -> {
                    setLoading(false);
                    continueAfterFirebaseSignIn();
                })
                .addOnFailureListener(e -> {
                    setLoading(false);
                    if (e instanceof FirebaseAuthWebException
                            && ((FirebaseAuthWebException) e).getErrorCode().contains("CANCELED")) {
                        return; // they closed the page
                    }
                    showAuthError(e);
                });
    }

    private void showAuthError(Exception e) {
        Log.w(TAG, "Sign-up failed", e);
        if (e instanceof FirebaseNetworkException) {
            toast("No internet connection.");
        } else if (e instanceof FirebaseAuthUserCollisionException) {
            toast("An account with this email already exists using a different sign-in method. Log in with that method instead.");
        } else {
            toast("Sign-up failed. Please try again.");
        }
    }

    private void setLoading(boolean loading) {
        imgbtnEmail.setEnabled(!loading);
        signUpGoogleBtn.setEnabled(!loading);
        signUpFacebookBtn.setEnabled(!loading);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        LoginManager.getInstance().unregisterCallback(callbackManager);
    }
}