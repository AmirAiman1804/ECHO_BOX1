package com.example.echobox;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class AdminDashboardActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout btnToggleList = findViewById(R.id.btnToggleList);
        LinearLayout layoutUnitList = findViewById(R.id.layoutUnitList);
        ImageView ivToggleArrow = findViewById(R.id.ivToggleArrow);

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(AdminDashboardActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        LinearLayout navResidents = findViewById(R.id.navResidents);
        navResidents.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, ResidentManagementActivity.class);
            startActivity(intent);
            finish();
        });

        LinearLayout navSecurity = findViewById(R.id.navSecurity);
        navSecurity.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, SecurityLogsActivity.class);
            startActivity(intent);
            finish();
        });

        LinearLayout navSettings = findViewById(R.id.navSettings);
        navSettings.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDashboardActivity.this, AdminSettingsActivity.class);
            startActivity(intent);
            finish();
        });

        btnToggleList.setOnClickListener(v -> {
            if (layoutUnitList.getVisibility() == View.GONE) {
                layoutUnitList.setVisibility(View.VISIBLE);
                ivToggleArrow.animate().rotation(180f).start();
            } else {
                layoutUnitList.setVisibility(View.GONE);
                ivToggleArrow.animate().rotation(0f).start();
            }
        });
    }
}