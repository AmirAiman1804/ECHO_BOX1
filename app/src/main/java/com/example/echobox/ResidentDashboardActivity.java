package com.example.echobox;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class ResidentDashboardActivity extends AppCompatActivity {

    private boolean isLocked = true;
    private boolean isAlertMode = false;
    private long lastStatusTimestamp = 0;
    private String currentDoorState = "closed";

    private static final String DATABASE_URL = "https://echo-box-5e5f7-default-rtdb.asia-southeast1.firebasedatabase.app/";
    private DatabaseReference echoboxRef;
    private ValueEventListener statusListener;
    private ValueEventListener alertModeListener;

    private MaterialButton btnAlertMode;
    private TextView tvMailboxStatus;
    private TextView tvMailboxOnline;
    private TextView tvWifiStatus;

    private final Handler heartbeatHandler = new Handler(Looper.getMainLooper());
    private final Runnable heartbeatRunnable = new Runnable() {
        @Override
        public void run() {
            checkOnlineStatus();
            heartbeatHandler.postDelayed(this, 5000); // Check every 5 seconds
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_dashboard);

        // Connect to Realtime Database
        echoboxRef = FirebaseDatabase.getInstance(DATABASE_URL).getReference("echobox");

        ImageView btnLogout = findViewById(R.id.btnLogout);
        MaterialButton btnUnlock = findViewById(R.id.btnUnlock);
        btnAlertMode = findViewById(R.id.btnAlertMode);

        TextView tvDoorStatus = findViewById(R.id.tvDoorStatus);
        ImageView ivDoorLockIcon = findViewById(R.id.ivDoorLockIcon);
        tvMailboxStatus = findViewById(R.id.tvMailboxStatus);
        tvMailboxOnline = findViewById(R.id.tvMailboxOnline);
        TextView tvDistance = findViewById(R.id.tvDistance);
        ProgressBar progressBarDistance = findViewById(R.id.progressBarDistance);
        tvWifiStatus = findViewById(R.id.tvWifiStatus);
        TextView tvUptime = findViewById(R.id.tvUptime);

        // Listen for real-time changes under '/echobox/status'
        statusListener = echoboxRef.child("status").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    checkOnlineStatus();
                    return;
                }

                lastStatusTimestamp = System.currentTimeMillis();

                // Read 'locked' boolean (true = locked, false = unlocked)
                Boolean locked = snapshot.child("locked").getValue(Boolean.class);
                if (locked != null) {
                    isLocked = locked;
                }

                // Read 'parcel' boolean (true = parcel inside, false = empty)
                Boolean parcel = snapshot.child("parcel").getValue(Boolean.class);
                if (parcel != null) {
                    tvDistance.setText(parcel ? "Detected" : "No Parcel Detected");
                    tvDistance.setTextColor(parcel ? Color.parseColor("#16A34A") : Color.parseColor("#64748B"));
                    if (progressBarDistance != null) {
                        progressBarDistance.setProgress(parcel ? 100 : 0);
                        progressBarDistance.setProgressTintList(ColorStateList.valueOf(parcel ? Color.parseColor("#16A34A") : Color.parseColor("#CBD5E1")));
                    }
                }

                // Read 'door' state ("open" / "closed")
                String doorState = snapshot.child("door").getValue(String.class);
                if (doorState != null) {
                    currentDoorState = doorState;
                }

                // Fallback check on 'distance_cm' if 'parcel' key is missing
                Double distance = snapshot.child("distance_cm").getValue(Double.class);
                if (distance != null && parcel == null) {
                    boolean detected = distance < 20.0;
                    tvDistance.setText(detected ? "Detected" : "No Parcel Detected");
                    tvDistance.setTextColor(detected ? Color.parseColor("#16A34A") : Color.parseColor("#64748B"));
                    if (progressBarDistance != null) {
                        progressBarDistance.setProgress(detected ? 100 : 0);
                        progressBarDistance.setProgressTintList(ColorStateList.valueOf(detected ? Color.parseColor("#16A34A") : Color.parseColor("#CBD5E1")));
                    }
                }

                // Read 'uptime_s'
                Long uptimeSeconds = snapshot.child("uptime_s").getValue(Long.class);
                if (uptimeSeconds != null) {
                    long mins = uptimeSeconds / 60;
                    long secs = uptimeSeconds % 60;
                    tvUptime.setText(mins + "m " + secs + "s");
                }

                checkOnlineStatus();

                // Update UI lock state
                updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (FirebaseAuth.getInstance().getCurrentUser() != null && error.getCode() != DatabaseError.PERMISSION_DENIED) {
                    Toast.makeText(ResidentDashboardActivity.this, "Database Error: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        // Read & Listen for '/echobox/command/alert_mode'
        alertModeListener = echoboxRef.child("command").child("alert_mode").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    Boolean mode = snapshot.getValue(Boolean.class);
                    if (mode != null) {
                        isAlertMode = mode;
                    } else {
                        Object val = snapshot.getValue();
                        if (val != null) {
                            isAlertMode = "true".equalsIgnoreCase(val.toString());
                        }
                    }
                } else {
                    isAlertMode = false;
                }
                updateAlertModeUI(btnAlertMode);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        // Toggle Alert Mode button
        if (btnAlertMode != null) {
            btnAlertMode.setOnClickListener(v -> {
                boolean newState = !isAlertMode;
                isAlertMode = newState;
                updateAlertModeUI(btnAlertMode);

                echoboxRef.child("command").child("alert_mode").setValue(newState)
                        .addOnSuccessListener(aVoid -> {
                            String msg = newState ? "Alert Mode Activated" : "Alert Mode Deactivated";
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                        })
                        .addOnFailureListener(e -> {
                            isAlertMode = !newState;
                            updateAlertModeUI(btnAlertMode);
                            Toast.makeText(this, "Failed to update Alert Mode: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            });
        }

        // Toggle Lock/Unlock button
        btnUnlock.setOnClickListener(v -> {
            if (isLocked) {
                // Optimistically set to unlocked
                isLocked = false;
                updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);

                echoboxRef.child("command").child("unlock").setValue("true")
                        .addOnSuccessListener(aVoid -> Toast.makeText(this, "Remote unlock signal sent to ESP32", Toast.LENGTH_SHORT).show())
                        .addOnFailureListener(e -> {
                            isLocked = true;
                            updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);
                            Toast.makeText(this, "Failed to send unlock signal: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            } else {
                // Optimistically set to locked
                isLocked = true;
                updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);

                echoboxRef.child("command").child("unlock").setValue("false");
                echoboxRef.child("status").child("locked").setValue(true)
                        .addOnSuccessListener(aVoid -> Toast.makeText(this, "Lock signal sent to ESP32", Toast.LENGTH_SHORT).show())
                        .addOnFailureListener(e -> {
                            isLocked = false;
                            updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);
                            Toast.makeText(this, "Failed to send lock signal: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            }
        });

        btnLogout.setOnClickListener(v -> {
            if (echoboxRef != null) {
                if (statusListener != null) echoboxRef.child("status").removeEventListener(statusListener);
                if (alertModeListener != null) echoboxRef.child("command").child("alert_mode").removeEventListener(alertModeListener);
            }
            heartbeatHandler.removeCallbacks(heartbeatRunnable);
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(ResidentDashboardActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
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

    private void checkOnlineStatus() {
        long now = System.currentTimeMillis();
        boolean isOnline = (lastStatusTimestamp > 0) && ((now - lastStatusTimestamp) <= 30000);

        if (tvMailboxStatus != null) {
            if (isOnline) {
                tvMailboxStatus.setText("Online");
                tvMailboxStatus.setTextColor(Color.parseColor("#16A34A")); // Green
            } else {
                tvMailboxStatus.setText("Offline");
                tvMailboxStatus.setTextColor(Color.parseColor("#DC2626")); // Red
            }
        }

        if (tvMailboxOnline != null) {
            if (isOnline) {
                tvMailboxOnline.setText("● Active (" + currentDoorState + ")");
                tvMailboxOnline.setTextColor(Color.parseColor("#16A34A"));
            } else {
                tvMailboxOnline.setText("○ Disconnected");
                tvMailboxOnline.setTextColor(Color.parseColor("#64748B"));
            }
        }

        if (tvWifiStatus != null) {
            tvWifiStatus.setText(isOnline ? "Connected" : "Disconnected");
            tvWifiStatus.setTextColor(isOnline ? Color.parseColor("#16A34A") : Color.parseColor("#64748B"));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        heartbeatHandler.post(heartbeatRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        heartbeatHandler.removeCallbacks(heartbeatRunnable);
    }

    private void updateLockUI(MaterialButton button, TextView statusText, ImageView lockIcon) {
        if (isLocked) {
            statusText.setText("Locked");
            lockIcon.setImageResource(R.drawable.ic_lock);
            button.setText("Unlock Mailbox");
            button.setIconResource(R.drawable.ic_lock);
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#16A34A"))); // Green
        } else {
            statusText.setText("Unlocked");
            lockIcon.setImageResource(R.drawable.ic_lock_open);
            button.setText("Lock Mailbox");
            button.setIconResource(R.drawable.ic_lock_open);
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#DC2626"))); // Red
        }
    }

    private void updateAlertModeUI(MaterialButton button) {
        if (button == null) return;
        if (isAlertMode) {
            button.setText("Alert Mode: ON");
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#EA580C"))); // High-visibility Orange
            button.setTextColor(Color.WHITE);
            button.setIconTint(ColorStateList.valueOf(Color.WHITE));
            button.setStrokeWidth(0);
        } else {
            button.setText("Alert Mode: OFF");
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#F1F5F9"))); // Neutral Gray
            button.setTextColor(Color.parseColor("#64748B"));
            button.setIconTint(ColorStateList.valueOf(Color.parseColor("#64748B")));
            button.setStrokeColor(ColorStateList.valueOf(Color.parseColor("#CBD5E1")));
            button.setStrokeWidth(2); // Outline
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        heartbeatHandler.removeCallbacks(heartbeatRunnable);
        if (echoboxRef != null) {
            if (statusListener != null) echoboxRef.child("status").removeEventListener(statusListener);
            if (alertModeListener != null) echoboxRef.child("command").child("alert_mode").removeEventListener(alertModeListener);
        }
    }
}
