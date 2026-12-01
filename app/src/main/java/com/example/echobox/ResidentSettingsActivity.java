package com.example.echobox;

import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.widget.RadioGroup;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;

public class ResidentSettingsActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_settings);

        // 1. Dark Mode Switch
        SwitchMaterial switchDarkMode = findViewById(R.id.switchDarkMode);
        int currentNightMode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        switchDarkMode.setChecked(currentNightMode == Configuration.UI_MODE_NIGHT_YES);

        switchDarkMode.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
                Toast.makeText(this, "Dark mode enabled", Toast.LENGTH_SHORT).show();
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
                Toast.makeText(this, "Light mode enabled", Toast.LENGTH_SHORT).show();
            }
        });

        // 2. Language Selection (English / Bahasa Melayu)
        RadioGroup rgLanguage = findViewById(R.id.rgLanguage);
        String currentLang = LocaleHelper.getSavedLanguage(this);

        if ("ms".equalsIgnoreCase(currentLang)) {
            rgLanguage.check(R.id.rbBM);
        } else {
            rgLanguage.check(R.id.rbEnglish);
        }

        rgLanguage.setOnCheckedChangeListener((group, checkedId) -> {
            String selectedLang = (checkedId == R.id.rbBM) ? "ms" : "en";
            if (!selectedLang.equalsIgnoreCase(LocaleHelper.getSavedLanguage(this))) {
                LocaleHelper.setLocale(this, selectedLang);
                recreate();
            }
        });

        // Logout
        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        // Navigation
        findViewById(R.id.navHome).setOnClickListener(v -> {
            startActivity(new Intent(this, ResidentDashboardActivity.class));
            overridePendingTransition(0, 0);
            finish();
        });

        findViewById(R.id.navHistory).setOnClickListener(v -> {
            startActivity(new Intent(this, ResidentHistoryActivity.class));
            overridePendingTransition(0, 0);
            finish();
        });

        findViewById(R.id.navMonitor).setOnClickListener(v -> {
            startActivity(new Intent(this, ResidentMonitorActivity.class));
            overridePendingTransition(0, 0);
            finish();
        });
    }
}
