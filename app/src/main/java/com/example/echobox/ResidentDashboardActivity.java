package com.example.echobox;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;

public class ResidentDashboardActivity extends AppCompatActivity {

    private boolean isLocked = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_dashboard);

        ImageView btnLogout = findViewById(R.id.btnLogout);
        MaterialButton btnUnlock = findViewById(R.id.btnUnlock);
        TextView tvDoorStatus = findViewById(R.id.tvDoorStatus);
        ImageView ivDoorLockIcon = findViewById(R.id.ivDoorLockIcon);

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(ResidentDashboardActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        btnUnlock.setOnClickListener(v -> {
            isLocked = !isLocked;
            updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);
        });

        // Navigation
        findViewById(R.id.navHistory).setOnClickListener(v -> {
            Intent intent = new Intent(this, ResidentHistoryActivity.class);
            startActivity(intent);
            overridePendingTransition(0, 0);
            finish();
        });

        findViewById(R.id.navMonitor).setOnClickListener(v -> {
            Intent intent = new Intent(this, ResidentMonitorActivity.class);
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

    private void updateLockUI(MaterialButton button, TextView statusText, ImageView lockIcon) {
        if (isLocked) {
            statusText.setText("Locked");
            lockIcon.setImageResource(R.drawable.ic_lock);
            button.setText("Unlock Mailbox");
            button.setIconResource(R.drawable.ic_lock);
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#16A34A"))); // Green
            Toast.makeText(this, "Mailbox Locked", Toast.LENGTH_SHORT).show();
        } else {
            statusText.setText("Unlocked");
            lockIcon.setImageResource(R.drawable.ic_lock_open);
            button.setText("Lock Mailbox");
            button.setIconResource(R.drawable.ic_lock_open);
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#DC2626"))); // Red
            Toast.makeText(this, "Mailbox Unlocked", Toast.LENGTH_SHORT).show();
        }
    }
}