package com.example.echobox;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Build;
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

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ResidentDashboardActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private boolean isLocked = true;
    private boolean isAlertMode = false;
    private long lastStatusTimestamp = 0;
    private long lastUserLockCommandTime = 0;
    private String currentDoorState = "closed";
    private boolean isParcelInside = false;

    // 3-second verification delay timer to prevent random false alarms
    private final Handler alertDelayHandler = new Handler(Looper.getMainLooper());
    private Runnable alertDelayRunnable = null;

    private static final String DATABASE_URL = "https://echo-box-5e5f7-default-rtdb.asia-southeast1.firebasedatabase.app/";
    private DatabaseReference echoboxRef;
    private ValueEventListener statusListener;
    private ValueEventListener alertModeListener;
    private ValueEventListener historyListener;
    private ValueEventListener photosListener;
    private ValueEventListener alertsListener;

    private MaterialButton btnAlertMode;
    private TextView tvMailboxStatus;
    private TextView tvMailboxOnline;
    private TextView tvWifiStatus;
    private TextView tvDeliveriesCount;
    private TextView tvLastDelivery;
    private TextView tvAlertsCount;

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

        // Request Notification Permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
        NotificationHelper.createNotificationChannel(this);
        EchoboxBackgroundService.startService(this);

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

        tvDeliveriesCount = findViewById(R.id.tvDeliveriesCount);
        tvLastDelivery = findViewById(R.id.tvLastDelivery);
        tvAlertsCount = findViewById(R.id.tvAlertsCount);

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
                DataSnapshot lockedSnap = snapshot.child("locked");
                if (lockedSnap.exists()) {
                    Boolean locked = lockedSnap.getValue(Boolean.class);
                    if (locked != null) {
                        if (System.currentTimeMillis() - lastUserLockCommandTime > 5000) {
                            isLocked = locked;
                        }
                    } else {
                        Object val = lockedSnap.getValue();
                        if (val != null && System.currentTimeMillis() - lastUserLockCommandTime > 5000) {
                            isLocked = "true".equalsIgnoreCase(val.toString()) || "1".equals(val.toString());
                        }
                    }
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
                    boolean detected = (distance > 1.5 && distance < 20.0);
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

                // Check parcel status (filtering out 0.0cm sensor noise glitches)
                isParcelInside = (parcel != null && parcel) || (distance != null && distance > 1.5 && distance < 20.0);

                checkOnlineStatus();

                // Check security alert condition
                checkDoorAlertCondition();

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

        // 1. Listen for Deliveries History matching ResidentHistoryActivity
        historyListener = echoboxRef.child("history").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<DataSnapshot> items = new ArrayList<>();
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        String img = child.child("image").getValue(String.class);
                        if (img != null && !img.isEmpty()) {
                            items.add(child);
                        }
                    }
                }

                if (items.isEmpty()) {
                    loadPhotosFallback();
                } else {
                    updateDeliveriesUI(items);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        // 2. Listen for Notification Alerts Sent Today (/echobox/alerts)
        alertsListener = echoboxRef.child("alerts").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    if (tvAlertsCount != null) tvAlertsCount.setText("0");
                    return;
                }

                Calendar cal = Calendar.getInstance();
                cal.set(Calendar.HOUR_OF_DAY, 0);
                cal.set(Calendar.MINUTE, 0);
                cal.set(Calendar.SECOND, 0);
                cal.set(Calendar.MILLISECOND, 0);
                long startOfToday = cal.getTimeInMillis();

                int todayAlertsCount = 0;
                for (DataSnapshot child : snapshot.getChildren()) {
                    Long ts = child.child("timestamp").getValue(Long.class);
                    long itemMillis = (ts != null) ? ts : 0;
                    if (itemMillis >= startOfToday) {
                        todayAlertsCount++;
                    }
                }

                if (tvAlertsCount != null) {
                    tvAlertsCount.setText(String.valueOf(todayAlertsCount));
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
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
            lastUserLockCommandTime = System.currentTimeMillis();
            if (isLocked) {
                // Optimistically set to unlocked and enable retrieval mode
                isLocked = false;
                GlobalSecurityTracker.isRetrievalMode = true;
                if (alertDelayRunnable != null) {
                    alertDelayHandler.removeCallbacks(alertDelayRunnable);
                    alertDelayRunnable = null;
                }
                GlobalSecurityTracker.isAlertTimerRunning = false;
                GlobalSecurityTracker.isDoorAlertTriggered = false;

                updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);

                // Write both boolean and string for maximum ESP32 firmware compatibility
                echoboxRef.child("command").child("unlock").setValue(true);
                echoboxRef.child("command").child("unlock_str").setValue("true");
                echoboxRef.child("status").child("locked").setValue(false)
                        .addOnSuccessListener(aVoid -> Toast.makeText(this, "Remote unlock signal sent to ESP32", Toast.LENGTH_SHORT).show())
                        .addOnFailureListener(e -> {
                            isLocked = true;
                            GlobalSecurityTracker.isRetrievalMode = false;
                            updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);
                            Toast.makeText(this, "Failed to send unlock signal: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        });
            } else {
                // Optimistically set to locked
                isLocked = true;
                GlobalSecurityTracker.isRetrievalMode = false;
                updateLockUI(btnUnlock, tvDoorStatus, ivDoorLockIcon);

                echoboxRef.child("command").child("unlock").setValue(false);
                echoboxRef.child("command").child("unlock_str").setValue("false");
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
                if (historyListener != null) echoboxRef.child("history").removeEventListener(historyListener);
                if (photosListener != null) echoboxRef.child("photos").removeEventListener(photosListener);
                if (alertsListener != null) echoboxRef.child("alerts").removeEventListener(alertsListener);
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

    private void loadPhotosFallback() {
        if (photosListener != null) return;
        photosListener = echoboxRef.child("photos").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<DataSnapshot> items = new ArrayList<>();
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        String img = child.child("image").getValue(String.class);
                        if (img != null && !img.isEmpty()) {
                            items.add(child);
                        }
                    }
                }
                updateDeliveriesUI(items);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void updateDeliveriesUI(List<DataSnapshot> items) {
        if (items.isEmpty()) {
            if (tvDeliveriesCount != null) tvDeliveriesCount.setText("0");
            if (tvLastDelivery != null) tvLastDelivery.setText("Last: ---");
            return;
        }

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long startOfToday = cal.getTimeInMillis();

        int todayDeliveries = 0;
        long latestDeliveryTime = 0;
        SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());

        for (DataSnapshot child : items) {
            Long takenAtVal = child.child("taken_at").getValue(Long.class);
            Long tsVal = child.child("timestamp").getValue(Long.class);

            long itemMillis = (takenAtVal != null && takenAtVal > 0) ? (takenAtVal * 1000L) :
                    ((tsVal != null) ? tsVal : 0);

            if (itemMillis >= startOfToday) {
                todayDeliveries++;
                if (itemMillis > latestDeliveryTime) {
                    latestDeliveryTime = itemMillis;
                }
            }
        }

        if (tvDeliveriesCount != null) {
            tvDeliveriesCount.setText(String.valueOf(todayDeliveries));
        }

        if (tvLastDelivery != null) {
            if (latestDeliveryTime > 0) {
                tvLastDelivery.setText("Last: " + timeFormat.format(new Date(latestDeliveryTime)));
            } else {
                tvLastDelivery.setText("Last: ---");
            }
        }
    }

    private void checkOnlineStatus() {
        long now = System.currentTimeMillis();
        boolean isOnline = (lastStatusTimestamp > 0) && ((now - lastStatusTimestamp) <= 30000);

        if (tvMailboxStatus != null) {
            if (isOnline) {
                tvMailboxStatus.setText(getString(R.string.status_online));
                tvMailboxStatus.setTextColor(Color.parseColor("#16A34A")); // Green
            } else {
                tvMailboxStatus.setText(getString(R.string.status_offline));
                tvMailboxStatus.setTextColor(Color.parseColor("#DC2626")); // Red
            }
        }

        if (tvMailboxOnline != null) {
            if (isOnline) {
                tvMailboxOnline.setText("● Active (" + currentDoorState + ")");
                tvMailboxOnline.setTextColor(Color.parseColor("#16A34A"));
            } else {
                tvMailboxOnline.setText("○ " + getString(R.string.status_disconnected));
                tvMailboxOnline.setTextColor(Color.parseColor("#64748B"));
            }
        }

        if (tvWifiStatus != null) {
            tvWifiStatus.setText(isOnline ? getString(R.string.status_connected) : getString(R.string.status_disconnected));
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
        if (alertDelayRunnable != null) {
            alertDelayHandler.removeCallbacks(alertDelayRunnable);
        }
    }

    private void updateLockUI(MaterialButton button, TextView statusText, ImageView lockIcon) {
        if (isLocked) {
            statusText.setText(getString(R.string.status_locked));
            lockIcon.setImageResource(R.drawable.ic_lock);
            button.setText(getString(R.string.btn_unlock_mailbox));
            button.setIconResource(R.drawable.ic_lock);
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#16A34A"))); // Green
        } else {
            statusText.setText(getString(R.string.status_unlocked));
            lockIcon.setImageResource(R.drawable.ic_lock_open);
            button.setText(getString(R.string.btn_lock_mailbox));
            button.setIconResource(R.drawable.ic_lock_open);
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#DC2626"))); // Red
        }
    }

    private void updateAlertModeUI(MaterialButton button) {
        if (button == null) return;
        if (isAlertMode) {
            button.setText(getString(R.string.alert_mode_on));
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#EA580C"))); // High-visibility Orange
            button.setTextColor(Color.WHITE);
            button.setIconTint(ColorStateList.valueOf(Color.WHITE));
            button.setStrokeWidth(0);
        } else {
            button.setText(getString(R.string.alert_mode_off));
            button.setBackgroundTintList(ColorStateList.valueOf(Color.parseColor("#F1F5F9"))); // Neutral Gray
            button.setTextColor(Color.parseColor("#64748B"));
            button.setIconTint(ColorStateList.valueOf(Color.parseColor("#64748B")));
            button.setStrokeColor(ColorStateList.valueOf(Color.parseColor("#CBD5E1")));
            button.setStrokeWidth(2); // Outline
        }
    }

    private void checkDoorAlertCondition() {
        if (!isLocked || GlobalSecurityTracker.isRetrievalMode) {
            if ("closed".equalsIgnoreCase(currentDoorState)) {
                GlobalSecurityTracker.isRetrievalMode = false;
            }
            if (alertDelayRunnable != null) {
                alertDelayHandler.removeCallbacks(alertDelayRunnable);
                alertDelayRunnable = null;
            }
            GlobalSecurityTracker.isAlertTimerRunning = false;
            GlobalSecurityTracker.isDoorAlertTriggered = false;
            return;
        }

        // When door is closed, reset the trigger state
        if ("closed".equalsIgnoreCase(currentDoorState)) {
            if (alertDelayRunnable != null) {
                alertDelayHandler.removeCallbacks(alertDelayRunnable);
                alertDelayRunnable = null;
            }
            GlobalSecurityTracker.resetAlertState();
            return;
        }

        boolean isBreached = isLocked && "open".equalsIgnoreCase(currentDoorState) && isParcelInside;

        if (isBreached) {
            if (!GlobalSecurityTracker.isDoorAlertTriggered && !GlobalSecurityTracker.isAlertTimerRunning) {
                GlobalSecurityTracker.isAlertTimerRunning = true;
                alertDelayRunnable = () -> {
                    if (isLocked && "open".equalsIgnoreCase(currentDoorState) && isParcelInside && !GlobalSecurityTracker.isDoorAlertTriggered && !GlobalSecurityTracker.isRetrievalMode) {
                        GlobalSecurityTracker.isDoorAlertTriggered = true;
                        GlobalSecurityTracker.isAlertTimerRunning = false;

                        // 1. Send system alert notification
                        NotificationHelper.sendDoorAlertNotification(
                                ResidentDashboardActivity.this,
                                "⚠️ Security Alert: Parcel at Risk!",
                                "Mailbox door opened while locked and a parcel was detected inside!"
                        );

                        // 2. Trigger automatic camera capture & push alert record to /echobox/alerts
                        if (echoboxRef != null) {
                            echoboxRef.child("command").child("capture").setValue("true");

                            Map<String, Object> alertRecord = new HashMap<>();
                            alertRecord.put("title", "⚠️ Security Alert: Parcel at Risk!");
                            alertRecord.put("timestamp", System.currentTimeMillis());
                            echoboxRef.child("alerts").push().setValue(alertRecord);
                        }

                        Toast.makeText(ResidentDashboardActivity.this, "⚠️ Security Alert: Parcel inside while door is open! Camera capture triggered.", Toast.LENGTH_LONG).show();
                    } else {
                        GlobalSecurityTracker.isAlertTimerRunning = false;
                    }
                };
                alertDelayHandler.postDelayed(alertDelayRunnable, 3000); // 3 seconds verification delay
            }
        } else {
            if (alertDelayRunnable != null) {
                alertDelayHandler.removeCallbacks(alertDelayRunnable);
                alertDelayRunnable = null;
            }
            GlobalSecurityTracker.isAlertTimerRunning = false;
            GlobalSecurityTracker.isDoorAlertTriggered = false;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        heartbeatHandler.removeCallbacks(heartbeatRunnable);
        if (echoboxRef != null) {
            if (statusListener != null) echoboxRef.child("status").removeEventListener(statusListener);
            if (alertModeListener != null) echoboxRef.child("command").child("alert_mode").removeEventListener(alertModeListener);
            if (historyListener != null) echoboxRef.child("history").removeEventListener(historyListener);
            if (photosListener != null) echoboxRef.child("photos").removeEventListener(photosListener);
            if (alertsListener != null) echoboxRef.child("alerts").removeEventListener(alertsListener);
        }
    }
}
