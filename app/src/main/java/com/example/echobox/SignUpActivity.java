package com.example.echobox;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioGroup;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class SignUpActivity extends AppCompatActivity {

    private EditText etUsername, etPassword;
    private RadioGroup rgRole;
    private Button btnRegister;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);

        db = FirebaseFirestore.getInstance();

        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        rgRole = findViewById(R.id.rgRole);
        btnRegister = findViewById(R.id.btnRegister);

        btnRegister.setOnClickListener(v -> registerUser());
    }

    private void registerUser() {
        String username = etUsername.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString().trim();
        String role = (rgRole.getCheckedRadioButtonId() == R.id.rbAdmin) ? "admin" : "resident";

        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check Firestore to make sure the username isn't already taken
        db.collection("users").document(username).get()
                .addOnSuccessListener(document -> {
                    if (document.exists()) {
                        Toast.makeText(this, "Username already taken! Choose another.", Toast.LENGTH_SHORT).show();
                    } else {
                        // Create user record using username as document ID
                        Map<String, Object> userMap = new HashMap<>();
                        userMap.put("username", username);
                        userMap.put("password", password);
                        userMap.put("role", role);
                        userMap.put("createdAt", System.currentTimeMillis());

                        db.collection("users").document(username).set(userMap)
                                .addOnSuccessListener(aVoid -> {
                                    Toast.makeText(this, "Account Registered Successfully!", Toast.LENGTH_SHORT).show();
                                    navigateToDashboard(role);
                                })
                                .addOnFailureListener(e ->
                                        Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show()
                                );
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Database connection error", Toast.LENGTH_SHORT).show()
                );
    }

    private void navigateToDashboard(String role) {
        Intent intent;
        if (role.equals("admin")) {
            intent = new Intent(this, AdminDashboardActivity.class);
        } else {
            intent = new Intent(this, ResidentDashboardActivity.class);
        }
        startActivity(intent);
        finish();
    }
}