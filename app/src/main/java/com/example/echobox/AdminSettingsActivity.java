package com.example.echobox;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class AdminSettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_settings);

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout navOverview = findViewById(R.id.navOverview);
        LinearLayout navResidents = findViewById(R.id.navResidents);
        LinearLayout navSecurity = findViewById(R.id.navSecurity);

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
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
    }
}