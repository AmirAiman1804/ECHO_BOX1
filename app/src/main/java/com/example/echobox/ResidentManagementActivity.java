package com.example.echobox;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class ResidentManagementActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_management);

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout navOverview = findViewById(R.id.navOverview);
        LinearLayout navSecurity = findViewById(R.id.navSecurity);
        Button btnAddResident = findViewById(R.id.btnAddResident);

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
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

        btnAddResident.setOnClickListener(v -> showAddResidentDialog());
    }

    private void showAddResidentDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        LayoutInflater inflater = getLayoutInflater();
        View dialogView = inflater.inflate(R.layout.dialog_add_resident, null);
        builder.setView(dialogView);

        AlertDialog dialog = builder.create();
        dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);

        Spinner spinnerStatus = dialogView.findViewById(R.id.spinnerStatus);
        String[] statusOptions = {"Active", "Inactive"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, statusOptions);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerStatus.setAdapter(adapter);

        Button btnCancel = dialogView.findViewById(R.id.btnCancel);
        Button btnSubmit = dialogView.findViewById(R.id.btnSubmit);

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        btnSubmit.setOnClickListener(v -> {
            // Logic to add resident will go here
            dialog.dismiss();
        });

        dialog.show();
    }
}