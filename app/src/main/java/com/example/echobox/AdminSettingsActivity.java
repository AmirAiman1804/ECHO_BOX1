package com.example.echobox;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import java.util.HashMap;
import java.util.Map;

public class AdminSettingsActivity extends AppCompatActivity {

    private FirebaseFirestore db;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_settings);

        db = FirebaseFirestore.getInstance();

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout navOverview = findViewById(R.id.navOverview);
        LinearLayout navResidents = findViewById(R.id.navResidents);
        LinearLayout navSecurity = findViewById(R.id.navSecurity);
        Button btnAddManager = findViewById(R.id.btnAddManager);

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

        navResidents.setOnClickListener(v -> {
            startActivity(new Intent(this, ResidentManagementActivity.class));
            finish();
        });

        navSecurity.setOnClickListener(v -> {
            startActivity(new Intent(this, SecurityLogsActivity.class));
            finish();
        });

        btnAddManager.setOnClickListener(v -> showAddManagerDialog());
    }

    private void showAddManagerDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_add_manager, null);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        EditText etUsername = dialogView.findViewById(R.id.etUsername);
        EditText etPassword = dialogView.findViewById(R.id.etPassword);
        EditText etFullName = dialogView.findViewById(R.id.etFullName);

        dialogView.findViewById(R.id.btnCancel).setOnClickListener(v -> dialog.dismiss());
        dialogView.findViewById(R.id.btnSubmit).setOnClickListener(v -> {
            String username = etUsername.getText().toString().trim().toLowerCase();
            String password = etPassword.getText().toString().trim();
            String fullName = etFullName.getText().toString().trim();

            if (username.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Username and Password are required", Toast.LENGTH_SHORT).show();
                return;
            }

            registerManager(username, password, fullName, dialog);
        });

        dialog.show();
    }

    private void registerManager(String username, String password, String fullName, AlertDialog dialog) {
        db.collection("users").document(username).get().addOnSuccessListener(doc -> {
            if (doc != null && doc.exists()) {
                Toast.makeText(this, "Username already exists", Toast.LENGTH_SHORT).show();
            } else {
                Map<String, Object> user = new HashMap<>();
                user.put("username", username);
                user.put("password", password);
                user.put("role", "admin");
                user.put("fullName", fullName);
                user.put("createdAt", System.currentTimeMillis());

                db.collection("users").document(username).set(user)
                    .addOnSuccessListener(aVoid -> {
                        Toast.makeText(this, "Manager registered successfully!", Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                    })
                    .addOnFailureListener(e -> Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
            }
        });
    }
}