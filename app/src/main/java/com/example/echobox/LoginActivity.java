package com.example.echobox;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private static final String TAG = "LoginActivity";
    private EditText etEmail, etPassword;
    private Button btnSignIn;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        // Initialize Firebase safely
        try {
            mAuth = FirebaseAuth.getInstance();
            db = FirebaseFirestore.getInstance();
        } catch (Exception e) {
            Log.e(TAG, "Firebase initialization failed", e);
            Toast.makeText(this, "Firebase initialization failed. Please check your internet and google-services.json", Toast.LENGTH_LONG).show();
        }

        etEmail = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnSignIn = findViewById(R.id.btnSignIn);

        btnSignIn.setOnClickListener(v -> loginUser());

        // Splash screen fade animation
        View splashContainer = findViewById(R.id.splashContainer);
        if (splashContainer != null) {
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(() -> {
                splashContainer.animate()
                        .alpha(0f)
                        .setDuration(400)
                        .withEndAction(() -> splashContainer.setVisibility(View.GONE))
                        .start();
            }, 1800);
        }

        // Hide old UI elements
        View tabResident = findViewById(R.id.tabResident);
        View tabAdmin = findViewById(R.id.tabAdmin);
        if (tabResident != null && tabResident.getParent() instanceof View) {
            ((View)tabResident.getParent()).setVisibility(View.GONE);
        }
    }

    private void loginUser() {
        String input = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        if (input.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please enter both Username/Email and Password", Toast.LENGTH_SHORT).show();
            return;
        }

        btnSignIn.setEnabled(false);
        Toast.makeText(this, "Authenticating...", Toast.LENGTH_SHORT).show();

        if (input.contains("@")) {
            // User typed an email directly
            authenticateWithEmail(input, password, input);
        } else {
            // User typed a username; search Firestore for matching username
            db.collection("users").whereEqualTo("username", input).get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        if (!queryDocumentSnapshots.isEmpty()) {
                            String foundEmail = queryDocumentSnapshots.getDocuments().get(0).getString("email");
                            if (foundEmail != null && !foundEmail.isEmpty()) {
                                authenticateWithEmail(foundEmail, password, input);
                            } else {
                                authenticateWithEmail(input + "@echobox.com", password, input);
                            }
                        } else {
                            // Document not found by username field, fallback to default domain
                            authenticateWithEmail(input + "@echobox.com", password, input);
                        }
                    })
                    .addOnFailureListener(e -> {
                        // Query failed, fallback to default domain
                        authenticateWithEmail(input + "@echobox.com", password, input);
                    });
        }
    }

    private void authenticateWithEmail(String email, String password, String originalInput) {
        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    btnSignIn.setEnabled(true);
                    if (task.isSuccessful()) {
                        fetchUserRole(email);
                    } else {
                        handleLoginFailure(originalInput, password, email, task.getException());
                    }
                });
    }

    private void fetchUserRole(String email) {
        db.collection("users").document(email).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String role = documentSnapshot.getString("role");
                        Toast.makeText(LoginActivity.this, "Welcome to ECHO BOX!", Toast.LENGTH_SHORT).show();
                        navigateToDashboard(role);
                    } else {
                        // Fallback: search for a document with just the username
                        db.collection("users").document(email.split("@")[0]).get()
                                .addOnSuccessListener(doc -> {
                                    if (doc.exists()) {
                                        navigateToDashboard(doc.getString("role"));
                                    } else {
                                        Toast.makeText(this, "User role not found. Please re-register.", Toast.LENGTH_LONG).show();
                                    }
                                });
                    }
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, "Database Error: " + e.getLocalizedMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void handleLoginFailure(String username, String password, String email, Exception e) {
        Log.e(TAG, "Login failed", e);
        
        // Try Legacy Login (check Firestore only)
        String cleanUsername = username.contains("@") ? username.split("@")[0] : username;
        db.collection("users").document(cleanUsername).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists() && password.equals(documentSnapshot.getString("password"))) {
                        Toast.makeText(this, "Legacy Login Successful", Toast.LENGTH_SHORT).show();
                        navigateToDashboard(documentSnapshot.getString("role"));
                    } else {
                        // All attempts failed, show specific Firebase error
                        String message = "Login Failed: ";
                        if (e instanceof FirebaseAuthInvalidUserException) {
                            message += "User not found. Please register.";
                        } else if (e instanceof FirebaseAuthInvalidCredentialsException) {
                            message += "Invalid password.";
                        } else {
                            message += e.getLocalizedMessage();
                        }
                        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(err -> {
                    Toast.makeText(this, "Login Failed: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
                });
    }

    private void navigateToDashboard(String role) {
        Intent intent;
        if ("admin".equalsIgnoreCase(role)) {
            intent = new Intent(this, AdminDashboardActivity.class);
        } else {
            intent = new Intent(this, ResidentDashboardActivity.class);
        }
        startActivity(intent);
        finish();
    }
}