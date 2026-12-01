package com.example.echobox;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;

import java.util.Locale;

public class AdminSettingsActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_settings);

        mAuth = FirebaseAuth.getInstance();

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout navOverview = findViewById(R.id.navOverview);
        LinearLayout navResidents = findViewById(R.id.navResidents);
        LinearLayout navSecurity = findViewById(R.id.navSecurity);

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
        LocaleListCompat currentLocales = AppCompatDelegate.getApplicationLocales();
        Locale firstLocale = !currentLocales.isEmpty() ? currentLocales.get(0) : null;
        String currentLang = (firstLocale != null) ? firstLocale.getLanguage() : Locale.getDefault().getLanguage();

        if ("ms".equalsIgnoreCase(currentLang)) {
            rgLanguage.check(R.id.rbBM);
        } else {
            rgLanguage.check(R.id.rbEnglish);
        }

        rgLanguage.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbBM) {
                if (!"ms".equalsIgnoreCase(currentLang)) {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ms"));
                    Toast.makeText(this, "Bahasa ditukar ke Bahasa Melayu", Toast.LENGTH_SHORT).show();
                }
            } else if (checkedId == R.id.rbEnglish) {
                if (!"en".equalsIgnoreCase(currentLang)) {
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"));
                    Toast.makeText(this, "Language set to English", Toast.LENGTH_SHORT).show();
                }
            }
        });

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
    }
}
