package com.example.echobox;

import android.content.Intent;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;

public class ResidentMonitorActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_monitor);

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        findViewById(R.id.btnCapture).setOnClickListener(v -> {
            Toast.makeText(this, "Cannot capture: CAM not detected", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnRecord).setOnClickListener(v -> {
            Toast.makeText(this, "Cannot record: CAM not detected", Toast.LENGTH_SHORT).show();
        });

        findViewById(R.id.btnFlash).setOnClickListener(v -> {
            Toast.makeText(this, "Cannot toggle flash: CAM not detected", Toast.LENGTH_SHORT).show();
        });

        // Navigation
        findViewById(R.id.navHome).setOnClickListener(v -> {
            Intent intent = new Intent(this, ResidentDashboardActivity.class);
            startActivity(intent);
            overridePendingTransition(0, 0);
            finish();
        });

        findViewById(R.id.navHistory).setOnClickListener(v -> {
            Intent intent = new Intent(this, ResidentHistoryActivity.class);
            startActivity(intent);
            overridePendingTransition(0, 0);
            finish();
        });

        findViewById(R.id.navSettings).setOnClickListener(v -> {
            Intent intent = new Intent(this, ResidentSettingsActivity.class);
            startActivity(intent);
            overridePendingTransition(0, 0);
            finish();
        });
    }
}