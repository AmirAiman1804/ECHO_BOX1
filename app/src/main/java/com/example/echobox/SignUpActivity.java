package com.example.echobox;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class SignUpActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private static final String TAG = "SignUpActivity";
    private EditText etUsername, etEmail, etStaffId, etPassword;
    private Button btnRegister;
    private TextView tvBackToLogin;

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        etUsername = findViewById(R.id.etUsername);
        etEmail = findViewById(R.id.etEmail);
        etStaffId = findViewById(R.id.etStaffId);
        etPassword = findViewById(R.id.etPassword);
        btnRegister = findViewById(R.id.btnRegister);
        tvBackToLogin = findViewById(R.id.tvBackToLogin);

        btnRegister.setOnClickListener(v -> registerUser());
        
        tvBackToLogin.setOnClickListener(v -> {
            finish();
        });
    }

    private void registerUser() {
        String username = etUsername.getText().toString().trim();
        String emailInput = etEmail.getText().toString().trim();
        String staffId = etStaffId != null ? etStaffId.getText().toString().trim() : "";
        String password = etPassword.getText().toString().trim();
        final String role = "admin";

        if (username.isEmpty() || emailInput.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        if (password.length() < 6) {
            Toast.makeText(this, "Password must be at least 6 characters long", Toast.LENGTH_LONG).show();
            return;
        }

        final String email = emailInput.contains("@") ? emailInput : emailInput + "@echobox.com";

        btnRegister.setEnabled(false);
        Toast.makeText(this, "Creating account...", Toast.LENGTH_SHORT).show();

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    btnRegister.setEnabled(true);
                    if (task.isSuccessful()) {
                        saveUserToFirestore(username, email, staffId, role);
                    } else {
                        handleRegistrationFailure(task.getException());
                    }
                });
    }

    private void handleRegistrationFailure(Exception e) {
        Log.e(TAG, "Registration failed", e);
        String message = "Registration Failed: ";
        if (e instanceof FirebaseAuthUserCollisionException) {
            message += "This email/username is already registered.";
        } else if (e instanceof FirebaseAuthWeakPasswordException) {
            message += "The password is too weak.";
        } else {
            message += e.getLocalizedMessage();
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void saveUserToFirestore(String username, String email, String staffId, String role) {
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("username", username);
        userMap.put("email", email);
        userMap.put("staffId", staffId);
        userMap.put("role", role);
        userMap.put("createdAt", System.currentTimeMillis());

        db.collection("users").document(email).set(userMap)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Account Created Successfully!", Toast.LENGTH_LONG).show();
                    navigateToDashboard(role);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Firestore save failed", e);
                    Toast.makeText(this, "Auth created, but database failed: " + e.getLocalizedMessage(), Toast.LENGTH_LONG).show();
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