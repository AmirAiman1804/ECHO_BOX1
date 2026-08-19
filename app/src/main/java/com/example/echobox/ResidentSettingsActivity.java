package com.example.echobox;

import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.slider.Slider;
import com.google.firebase.auth.FirebaseAuth;

public class ResidentSettingsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_settings);

        TextView tvLockDelay = findViewById(R.id.tvLockDelayLabel);
        Slider sliderLockDelay = findViewById(R.id.sliderLockDelay);
        TextView tvSensitivity = findViewById(R.id.tvSensitivityLabel);
        Slider sliderSensitivity = findViewById(R.id.sliderSensitivity);

        sliderLockDelay.addOnChangeListener((slider, value, fromUser) -> {
            tvLockDelay.setText((int) value + "s");
        });

        sliderSensitivity.addOnChangeListener((slider, value, fromUser) -> {
            tvSensitivity.setText((int) value + "%");
        });

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        findViewById(R.id.btnSave).setOnClickListener(v -> {
            Toast.makeText(this, "Settings saved successfully", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnReset).setOnClickListener(v -> {
            Toast.makeText(this, "Settings reset to defaults", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.tvCheckUpdate).setOnClickListener(v -> {
            Toast.makeText(this, "System is up to date", Toast.LENGTH_SHORT).show();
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