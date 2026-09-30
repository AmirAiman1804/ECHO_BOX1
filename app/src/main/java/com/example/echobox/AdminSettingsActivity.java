package com.example.echobox;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.Map;

public class AdminSettingsActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_settings);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout navOverview = findViewById(R.id.navOverview);
        LinearLayout navResidents = findViewById(R.id.navResidents);
        LinearLayout navSecurity = findViewById(R.id.navSecurity);
        Button btnAddAdmin = findViewById(R.id.btnAddAdmin);

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(AdminSettingsActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        navOverview.setOnClickListener(v -> {
            Intent intent = new Intent(AdminSettingsActivity.this, AdminDashboardActivity.class);
            startActivity(intent);
            finish();
        });

        navResidents.setOnClickListener(v -> {
            Intent intent = new Intent(AdminSettingsActivity.this, ResidentManagementActivity.class);
            startActivity(intent);
            finish();
        });

        navSecurity.setOnClickListener(v -> {
            Intent intent = new Intent(AdminSettingsActivity.this, SecurityLogsActivity.class);
            startActivity(intent);
            finish();
        });

        btnAddAdmin.setOnClickListener(v -> showAddUserDialog());
    }

    private void showAddUserDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_resident, null);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvTitle = dialogView.findViewById(R.id.tvDialogTitle);
        tvTitle.setText("Add New Admin");

        // Hide resident-specific house fields for admin creation
        View houseNameLabel = dialogView.findViewById(R.id.tvHouseNameLabel);
        View etHouseName = dialogView.findViewById(R.id.etHouseName);
        View houseNumberLabel = dialogView.findViewById(R.id.tvHouseNumberLabel);
        View etHouseNumber = dialogView.findViewById(R.id.etHouseNumber);
        View contactNumberLabel = dialogView.findViewById(R.id.tvContactNumberLabel);
        View etContactNumber = dialogView.findViewById(R.id.etContactNumber);

        if (houseNameLabel != null) houseNameLabel.setVisibility(View.GONE);
        if (etHouseName != null) etHouseName.setVisibility(View.GONE);
        if (houseNumberLabel != null) houseNumberLabel.setVisibility(View.GONE);
        if (etHouseNumber != null) etHouseNumber.setVisibility(View.GONE);
        if (contactNumberLabel != null) contactNumberLabel.setVisibility(View.GONE);
        if (etContactNumber != null) etContactNumber.setVisibility(View.GONE);

        EditText etUsername = dialogView.findViewById(R.id.etUsername);
        EditText etEmail = dialogView.findViewById(R.id.etEmail);
        EditText etStaffId = dialogView.findViewById(R.id.etStaffId);
        EditText etPassword = dialogView.findViewById(R.id.etPassword);
        Button btnCancel = dialogView.findViewById(R.id.btnCancel);
        Button btnSubmit = dialogView.findViewById(R.id.btnSubmit);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSubmit.setOnClickListener(v -> {
            String username = etUsername.getText().toString().trim();
            String emailInput = etEmail.getText().toString().trim();
            String staffId = etStaffId != null ? etStaffId.getText().toString().trim() : "";
            String password = etPassword.getText().toString().trim();

            if (username.isEmpty() || emailInput.isEmpty() || password.length() < 6) {
                Toast.makeText(this, "Username, Email and 6-char password required", Toast.LENGTH_SHORT).show();
                return;
            }

            final String email = emailInput.contains("@") ? emailInput : emailInput + "@echobox.com";

            mAuth.createUserWithEmailAndPassword(email, password)
                    .addOnSuccessListener(authResult -> {
                        Map<String, Object> user = new HashMap<>();
                        user.put("username", username);
                        user.put("email", email);
                        user.put("staffId", staffId);
                        user.put("role", "admin");
                        user.put("createdAt", System.currentTimeMillis());

                        db.collection("users").document(email).set(user)
                                .addOnSuccessListener(aVoid -> {
                                    Toast.makeText(this, "Admin created successfully", Toast.LENGTH_SHORT).show();
                                    dialog.dismiss();
                                })
                                .addOnFailureListener(e -> Toast.makeText(this, "Firestore Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Auth Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        });

        dialog.show();
    }
}