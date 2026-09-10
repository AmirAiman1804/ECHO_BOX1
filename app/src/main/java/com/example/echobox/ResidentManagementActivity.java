package com.example.echobox;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class ResidentManagementActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private LinearLayout llResidentList, llEmptyState;
    private TextView tvTotalResidents, tvActiveAccounts, tvInactiveAccounts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_management);

        db = FirebaseFirestore.getInstance();
        
        llResidentList = findViewById(R.id.llResidentList);
        llEmptyState = findViewById(R.id.llEmptyState);
        tvTotalResidents = findViewById(R.id.tvTotalResidents);
        tvActiveAccounts = findViewById(R.id.tvActiveAccounts);
        tvInactiveAccounts = findViewById(R.id.tvInactiveAccounts);

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout navOverview = findViewById(R.id.navOverview);
        LinearLayout navSecurity = findViewById(R.id.navSecurity);
        Button btnAddResident = findViewById(R.id.btnAddResident);

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        navOverview.setOnClickListener(v -> {
            startActivity(new Intent(this, AdminDashboardActivity.class));
            finish();
        });

        navSecurity.setOnClickListener(v -> {
            startActivity(new Intent(this, SecurityLogsActivity.class));
            finish();
        });

        findViewById(R.id.navSettings).setOnClickListener(v -> {
            startActivity(new Intent(this, AdminSettingsActivity.class));
            finish();
        });

        btnAddResident.setOnClickListener(v -> showAddResidentDialog());

        fetchResidents();
    }

    private void fetchResidents() {
        db.collection("users")
            .whereEqualTo("role", "resident")
            .get()
            .addOnSuccessListener(queryDocumentSnapshots -> {
                llResidentList.removeAllViews();
                int total = 0, active = 0, inactive = 0;

                for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                    total++;
                    String status = doc.getString("status");
                    if ("Active".equalsIgnoreCase(status)) active++;
                    else inactive++;

                    addResidentToTable(doc);
                }

                tvTotalResidents.setText(String.valueOf(total));
                tvActiveAccounts.setText(String.valueOf(active));
                tvInactiveAccounts.setText(String.valueOf(inactive));

                if (total > 0) {
                    llEmptyState.setVisibility(View.GONE);
                } else {
                    llEmptyState.setVisibility(View.VISIBLE);
                }
            })
            .addOnFailureListener(e -> Toast.makeText(this, "Failed to load residents", Toast.LENGTH_SHORT).show());
    }

    private void addResidentToTable(QueryDocumentSnapshot doc) {
        View row = getLayoutInflater().inflate(R.layout.item_resident_row, null);
        
        TextView tvName = row.findViewById(R.id.tvName);
        TextView tvUsername = row.findViewById(R.id.tvUsername);
        TextView tvUnit = row.findViewById(R.id.tvUnit);
        TextView tvEmail = row.findViewById(R.id.tvEmail);
        TextView tvPhone = row.findViewById(R.id.tvPhone);
        TextView tvDeviceId = row.findViewById(R.id.tvDeviceId);
        TextView tvStatus = row.findViewById(R.id.tvStatus);
        TextView tvJoinDate = row.findViewById(R.id.tvJoinDate);
        ImageView btnDelete = row.findViewById(R.id.btnDelete);

        tvName.setText(doc.getString("fullName"));
        tvUsername.setText("@" + doc.getString("username"));
        tvUnit.setText(doc.getString("unit"));
        tvEmail.setText(doc.getString("email"));
        tvPhone.setText(doc.getString("phone"));
        tvDeviceId.setText(doc.getString("deviceId"));
        
        String status = doc.getString("status");
        tvStatus.setText(status);
        if ("Inactive".equalsIgnoreCase(status)) {
            tvStatus.setBackgroundResource(android.R.color.darker_gray);
            tvStatus.setTextColor(androidx.core.content.ContextCompat.getColor(this, android.R.color.white));
        }

        Long createdAt = doc.getLong("createdAt");
        if (createdAt != null) {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
            tvJoinDate.setText(sdf.format(new Date(createdAt)));
        }

        btnDelete.setOnClickListener(v -> deleteResident(doc.getId()));

        llResidentList.addView(row);
    }

    private void deleteResident(String docId) {
        new AlertDialog.Builder(this)
            .setTitle("Delete Resident")
            .setMessage("Are you sure you want to delete this resident?")
            .setPositiveButton("Yes", (dialog, which) -> {
                db.collection("users").document(docId).delete()
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Resident deleted", Toast.LENGTH_SHORT).show();
                        fetchResidents();
                    });
            })
            .setNegativeButton("No", null)
            .show();
    }

    private void showAddResidentDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_resident, null);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        EditText etUsername = dialogView.findViewById(R.id.etUsername);
        EditText etPassword = dialogView.findViewById(R.id.etPassword);
        EditText etFullName = dialogView.findViewById(R.id.etFullName);
        EditText etUnitNumber = dialogView.findViewById(R.id.etUnitNumber);
        EditText etEmail = dialogView.findViewById(R.id.etEmail);
        EditText etPhone = dialogView.findViewById(R.id.etPhone);
        EditText etDeviceId = dialogView.findViewById(R.id.etDeviceId);
        Spinner spinnerStatus = dialogView.findViewById(R.id.spinnerStatus);

        String[] statusOptions = {"Active", "Inactive"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, statusOptions);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStatus.setAdapter(adapter);

        dialogView.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btnSubmit).setOnClickListener(v -> {
            String username = etUsername.getText().toString().trim().toLowerCase();
            String password = etPassword.getText().toString().trim();
            String fullName = etFullName.getText().toString().trim();
            String unit = etUnitNumber.getText().toString().trim();
            String email = etEmail.getText().toString().trim();
            String phone = etPhone.getText().toString().trim();
            String deviceId = etDeviceId.getText().toString().trim();
            String status = spinnerStatus.getSelectedItem().toString();

            if (username.isEmpty() || password.isEmpty() || fullName.isEmpty() || unit.isEmpty()) {
                Toast.makeText(this, "Please fill in all required fields", Toast.LENGTH_SHORT).show();
                return;
            }

            registerResident(username, password, fullName, unit, email, phone, deviceId, status, dialog);
        });

        dialog.show();
    }

    private void registerResident(String username, String password, String fullName, String unit, 
                                 String email, String phone, String deviceId, String status, AlertDialog dialog) {
        
        db.collection("users").document(username).get().addOnSuccessListener(doc -> {
            if (doc != null && doc.exists()) {
                Toast.makeText(this, "Username already exists", Toast.LENGTH_SHORT).show();
            } else {
                Map<String, Object> user = new HashMap<>();
                user.put("username", username);
                user.put("password", password);
                user.put("role", "resident");
                user.put("fullName", fullName);
                user.put("unit", unit);
                user.put("email", email);
                user.put("phone", phone);
                user.put("deviceId", deviceId);
                user.put("status", status);
                user.put("createdAt", System.currentTimeMillis());

                db.collection("users").document(username).set(user)
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Resident registered successfully!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                        fetchResidents(); // Refresh the list
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }
}