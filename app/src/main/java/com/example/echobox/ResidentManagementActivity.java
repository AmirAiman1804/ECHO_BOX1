package com.example.echobox;

import android.content.Context;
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

public class ResidentManagementActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private FirebaseAuth mAuth;
    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_management);

        mAuth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout navOverview = findViewById(R.id.navOverview);
        LinearLayout navSecurity = findViewById(R.id.navSecurity);
        Button btnAddResident = findViewById(R.id.btnAddResident);
        Button btnAddStaff = findViewById(R.id.btnAddStaff);

        btnLogout.setOnClickListener(v -> {
            mAuth.signOut();
            Intent intent = new Intent(ResidentManagementActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        navOverview.setOnClickListener(v -> {
            Intent intent = new Intent(ResidentManagementActivity.this, AdminDashboardActivity.class);
            startActivity(intent);
            finish();
        });

        navSecurity.setOnClickListener(v -> {
            Intent intent = new Intent(ResidentManagementActivity.this, SecurityLogsActivity.class);
            startActivity(intent);
            finish();
        });

        LinearLayout navSettings = findViewById(R.id.navSettings);
        navSettings.setOnClickListener(v -> {
            Intent intent = new Intent(ResidentManagementActivity.this, AdminSettingsActivity.class);
            startActivity(intent);
            finish();
        });

        btnAddResident.setOnClickListener(v -> showAddUserDialog());
        if (btnAddStaff != null) {
            btnAddStaff.setOnClickListener(v -> showAddStaffDialog());
        }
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
        tvTitle.setText("Add New Resident");

        // Hide staff ID field for resident creation
        View staffIdLabel = dialogView.findViewById(R.id.tvStaffIdLabel);
        View etStaffId = dialogView.findViewById(R.id.etStaffId);
        if (staffIdLabel != null) staffIdLabel.setVisibility(View.GONE);
        if (etStaffId != null) etStaffId.setVisibility(View.GONE);

        EditText etUsername = dialogView.findViewById(R.id.etUsername);
        EditText etEmail = dialogView.findViewById(R.id.etEmail);
        EditText etPassword = dialogView.findViewById(R.id.etPassword);
        EditText etHouseName = dialogView.findViewById(R.id.etHouseName);
        EditText etHouseNumber = dialogView.findViewById(R.id.etHouseNumber);
        EditText etContactNumber = dialogView.findViewById(R.id.etContactNumber);
        Button btnCancel = dialogView.findViewById(R.id.btnCancel);
        Button btnSubmit = dialogView.findViewById(R.id.btnSubmit);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSubmit.setOnClickListener(v -> {
            String username = etUsername.getText().toString().trim();
            String emailInput = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();
            String houseName = etHouseName != null ? etHouseName.getText().toString().trim() : "";
            String houseNumber = etHouseNumber != null ? etHouseNumber.getText().toString().trim() : "";
            String contactNumber = etContactNumber != null ? etContactNumber.getText().toString().trim() : "";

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
                        user.put("role", "resident");
                        user.put("houseName", houseName);
                        user.put("houseNumber", houseNumber);
                        user.put("contactNumber", contactNumber);
                        user.put("createdAt", System.currentTimeMillis());

                        db.collection("users").document(email).set(user)
                                .addOnSuccessListener(aVoid -> {
                                    Toast.makeText(this, "Resident created successfully", Toast.LENGTH_SHORT).show();
                                    dialog.dismiss();
                                })
                                .addOnFailureListener(e -> Toast.makeText(this, "Firestore Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Auth Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        });

        dialog.show();
    }

    private void showAddStaffDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_resident, null);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView tvTitle = dialogView.findViewById(R.id.tvDialogTitle);
        tvTitle.setText("Register Staff / Admin");

        // Hide resident-specific house fields for staff/admin registration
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
                                    Toast.makeText(this, "Staff registered successfully", Toast.LENGTH_SHORT).show();
                                    dialog.dismiss();
                                })
                                .addOnFailureListener(e -> Toast.makeText(this, "Firestore Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Auth Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        });

        dialog.show();
    }
}