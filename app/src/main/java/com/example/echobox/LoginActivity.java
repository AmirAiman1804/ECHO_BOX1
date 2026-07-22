package com.example.echobox;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.firestore.FirebaseFirestore;

public class LoginActivity extends AppCompatActivity {

    private TextView tabResident, tabAdmin, tvGoToSignUp;
    private EditText etUsername, etPassword;
    private Button btnSignIn;

    private FirebaseFirestore db;
    private String selectedRole = "resident";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        db = FirebaseFirestore.getInstance();

        tabResident = findViewById(R.id.tabResident);
        tabAdmin = findViewById(R.id.tabAdmin);
        etUsername = findViewById(R.id.etUsername);
        etPassword = findViewById(R.id.etPassword);
        btnSignIn = findViewById(R.id.btnSignIn);
        tvGoToSignUp = findViewById(R.id.tvGoToSignUp);

        tabResident.setOnClickListener(v -> selectRole("resident"));
        tabAdmin.setOnClickListener(v -> selectRole("admin"));

        btnSignIn.setOnClickListener(v -> loginUser());

        tvGoToSignUp.setOnClickListener(v -> {
            startActivity(new Intent(LoginActivity.this, SignUpActivity.class));
        });
    }

    private void selectRole(String role) {
        selectedRole = role;
        if (role.equals("resident")) {
            tabResident.setBackgroundColor(Color.WHITE);
            tabResident.setTextColor(Color.parseColor("#8B5CF6"));
            tabAdmin.setBackgroundColor(Color.TRANSPARENT);
            tabAdmin.setTextColor(Color.parseColor("#4B5563"));
        } else {
            tabAdmin.setBackgroundColor(Color.WHITE);
            tabAdmin.setTextColor(Color.parseColor("#8B5CF6"));
            tabResident.setBackgroundColor(Color.TRANSPARENT);
            tabResident.setTextColor(Color.parseColor("#4B5563"));
        }
    }

    private void loginUser() {
        String username = etUsername.getText().toString().trim().toLowerCase();
        String password = etPassword.getText().toString().trim();

        if (username.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show();
            return;
        }

        // Query Firestore document by username
        db.collection("users").document(username).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        String dbPassword = documentSnapshot.getString("password");
                        String dbRole = documentSnapshot.getString("role");

                        // Check if password matches
                        if (dbPassword != null && dbPassword.equals(password)) {
                            // Check if role matches selected tab
                            if (selectedRole.equals(dbRole)) {
                                Toast.makeText(this, "Login Successful!", Toast.LENGTH_SHORT).show();
                                navigateToDashboard(dbRole);
                            } else {
                                Toast.makeText(this, "Access Denied: Incorrect role selected", Toast.LENGTH_LONG).show();
                            }
                        } else {
                            Toast.makeText(this, "Incorrect password", Toast.LENGTH_SHORT).show();
                        }
                    } else {
                        Toast.makeText(this, "Username not found", Toast.LENGTH_SHORT).show();
                    }
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this, "Error connecting to server: " + e.getMessage(), Toast.LENGTH_SHORT).show()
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