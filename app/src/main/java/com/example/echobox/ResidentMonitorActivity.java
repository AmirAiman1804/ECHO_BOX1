package com.example.echobox;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.widget.ImageView;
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
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ResidentMonitorActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private static final String DATABASE_URL = "https://echo-box-5e5f7-default-rtdb.asia-southeast1.firebasedatabase.app/";
    private DatabaseReference echoboxRef;
    private ValueEventListener statusListener;
    private ValueEventListener liveFrameListener;
    private ValueEventListener historyListener;
    private ValueEventListener photosListener;

    private boolean isStreamingLive = false;

    private MaterialButton btnCapture;
    private TextView tvCamStatus;
    private TextView tvObjectDetectionStatus;
    private TextView tvFps;
    private TextView tvRecOverlay;
    private ImageView ivLiveFeed;
    private ImageView ivSnapshot1;
    private ImageView ivSnapshot2;
    private ImageView ivSnapshot3;

    private final Map<String, PhotoSlot> slotsMap = new HashMap<>();

    // Heartbeat ping handler to keep ESP32-CAM streaming
    private final Handler pingHandler = new Handler(Looper.getMainLooper());
    private final Runnable pingRunnable = new Runnable() {
        @Override
        public void run() {
            if (echoboxRef != null) {
                echoboxRef.child("command").child("live_ping").setValue(String.valueOf(System.currentTimeMillis()));
            }
            pingHandler.postDelayed(this, 10000); // Send heartbeat every 10s
        }
    };

    private int frameCount = 0;
    private long fpsTimer = 0;

    private static class PhotoSlot {
        String key;
        String image;
        long seq;
        long takenAt;
        long timestamp;

        PhotoSlot(String key, String image, long seq, long takenAt, long timestamp) {
            this.key = key;
            this.image = image;
            this.seq = seq;
            this.takenAt = takenAt;
            this.timestamp = timestamp;
        }
    }

    private static long toMillis(long timestamp) {
        if (timestamp <= 0) return System.currentTimeMillis();
        if (timestamp < 10000000000L) {
            return timestamp * 1000L;
        }
        return timestamp;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_monitor);

        // Request Notification Permission on Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
        NotificationHelper.createNotificationChannel(this);

        echoboxRef = FirebaseDatabase.getInstance(DATABASE_URL).getReference("echobox");

        btnCapture = findViewById(R.id.btnCapture);
        tvCamStatus = findViewById(R.id.tvCamStatus);
        tvObjectDetectionStatus = findViewById(R.id.tvObjectDetectionStatus);
        tvFps = findViewById(R.id.tvFps);
        tvRecOverlay = findViewById(R.id.tvRecOverlay);
        ivLiveFeed = findViewById(R.id.ivLiveFeed);
        ivSnapshot1 = findViewById(R.id.ivSnapshot1);
        ivSnapshot2 = findViewById(R.id.ivSnapshot2);
        ivSnapshot3 = findViewById(R.id.ivSnapshot3);

        // 1. Listen for system status from ESP32
        statusListener = echoboxRef.child("status").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) return;

                if (tvCamStatus != null) {
                    tvCamStatus.setText("● CAM Online");
                    tvCamStatus.setTextColor(Color.parseColor("#22C55E"));
                }
                if (tvObjectDetectionStatus != null) {
                    tvObjectDetectionStatus.setText("ONLINE");
                    tvObjectDetectionStatus.setTextColor(Color.parseColor("#22C55E"));
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        // 2. Listen for Live Camera Frames from ESP32-CAM
        liveFrameListener = echoboxRef.child("live_frame").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) return;

                String imageBase64 = extractBase64Image(snapshot);

                if (imageBase64 != null && !imageBase64.isEmpty()) {
                    isStreamingLive = true;
                    Bitmap bmp = decodeBase64Bitmap(imageBase64);
                    if (bmp != null && ivLiveFeed != null) {
                        ivLiveFeed.setImageTintList(null);
                        ivLiveFeed.setImageBitmap(bmp);
                    }
                    updateRecOverlayTime(0); // Live stream = current time

                    // FPS Counter
                    long currentTime = System.currentTimeMillis();
                    frameCount++;
                    if (currentTime - fpsTimer >= 1000) {
                        if (tvFps != null) {
                            tvFps.setText("FPS: " + frameCount);
                        }
                        frameCount = 0;
                        fpsTimer = currentTime;
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        // 3. Listen for Persistent History (/echobox/history)
        historyListener = echoboxRef.child("history").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        parseAndStorePhotoSlot(child);
                    }
                }
                loadPhotosFallback();
                updateSnapshotsUI();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        // Snapshot Trigger Button
        btnCapture.setOnClickListener(v -> {
            echoboxRef.child("command").child("capture").setValue("true")
                    .addOnSuccessListener(aVoid -> Toast.makeText(this, "Snapshot capture triggered", Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(this, "Failed to capture snapshot: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        });

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            if (echoboxRef != null) {
                if (statusListener != null) echoboxRef.child("status").removeEventListener(statusListener);
                if (liveFrameListener != null) echoboxRef.child("live_frame").removeEventListener(liveFrameListener);
                if (historyListener != null) echoboxRef.child("history").removeEventListener(historyListener);
                if (photosListener != null) echoboxRef.child("photos").removeEventListener(photosListener);
                echoboxRef.child("command").child("live").setValue("false");
            }
            pingHandler.removeCallbacks(pingRunnable);
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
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

    private void loadPhotosFallback() {
        if (photosListener != null) return;
        photosListener = echoboxRef.child("photos").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        parseAndStorePhotoSlot(child);
                    }
                }
                updateSnapshotsUI();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void parseAndStorePhotoSlot(DataSnapshot child) {
        String img = extractBase64Image(child);
        Long seqVal = child.child("seq").getValue(Long.class);
        Long takenAtVal = child.child("taken_at").getValue(Long.class);
        Long tsVal = child.child("timestamp").getValue(Long.class);

        if (img != null && !img.isEmpty()) {
            long seq = (seqVal != null) ? seqVal : 0;
            long takenAt = (takenAtVal != null && takenAtVal > 0) ? takenAtVal :
                    ((tsVal != null && tsVal > 0) ? tsVal : System.currentTimeMillis());
            long ts = (tsVal != null && tsVal > 0) ? tsVal : System.currentTimeMillis();

            String key = child.getKey() != null ? child.getKey() : String.valueOf(takenAt);
            slotsMap.put(key, new PhotoSlot(key, img, seq, takenAt, ts));
        }
    }

    private String extractBase64Image(DataSnapshot child) {
        if (child == null || !child.exists()) return null;

        if (child.getValue() instanceof String) {
            String directStr = child.getValue(String.class);
            if (directStr != null && directStr.length() > 50) {
                return directStr;
            }
        }

        String[] keys = new String[]{"image", "photo", "img", "data", "base64", "pic", "snapshot"};
        for (String key : keys) {
            if (child.hasChild(key)) {
                String val = child.child(key).getValue(String.class);
                if (val != null && val.length() > 50) {
                    return val;
                }
            }
        }

        return null;
    }

    private void updateSnapshotsUI() {
        List<PhotoSlot> slots = new ArrayList<>(slotsMap.values());

        // Sort strictly newest timestamp first
        slots.sort((a, b) -> {
            long timeA = toMillis(a.takenAt);
            long timeB = toMillis(b.takenAt);
            if (timeA != timeB) {
                return Long.compare(timeB, timeA); // Highest/newest timestamp first
            }
            if (b.seq != a.seq) {
                return Long.compare(b.seq, a.seq);
            }
            if (a.key != null && b.key != null) {
                return b.key.compareTo(a.key);
            }
            return 0;
        });

        ImageView[] snapshotViews = new ImageView[]{ivSnapshot1, ivSnapshot2, ivSnapshot3};

        for (int i = 0; i < snapshotViews.length; i++) {
            if (i < slots.size()) {
                PhotoSlot photo = slots.get(i);
                Bitmap bmp = decodeBase64Bitmap(photo.image);
                if (bmp != null && snapshotViews[i] != null) {
                    snapshotViews[i].setImageTintList(null);
                    snapshotViews[i].setImageBitmap(bmp);

                    final Bitmap finalBmp = bmp;
                    final PhotoSlot finalPhoto = photo;
                    snapshotViews[i].setOnClickListener(v -> {
                        if (ivLiveFeed != null) {
                            ivLiveFeed.setImageTintList(null);
                            ivLiveFeed.setImageBitmap(finalBmp);
                            updateRecOverlayTime(finalPhoto.takenAt);
                        }
                    });
                }
            }
        }

        // If live stream hasn't produced frames yet, display the newest snapshot in main view
        if (!isStreamingLive && !slots.isEmpty() && ivLiveFeed != null) {
            PhotoSlot newest = slots.get(0);
            Bitmap bmp = decodeBase64Bitmap(newest.image);
            if (bmp != null) {
                ivLiveFeed.setImageTintList(null);
                ivLiveFeed.setImageBitmap(bmp);
                updateRecOverlayTime(newest.takenAt);
            }
        }
    }

    private Bitmap decodeBase64Bitmap(String rawBase64) {
        if (rawBase64 == null || rawBase64.trim().isEmpty()) return null;
        try {
            String cleanBase64 = rawBase64.trim();
            if (cleanBase64.contains(",")) {
                cleanBase64 = cleanBase64.substring(cleanBase64.indexOf(",") + 1);
            }
            cleanBase64 = cleanBase64.replaceAll("\\s+", "");

            int pad = cleanBase64.length() % 4;
            if (pad > 0) {
                cleanBase64 += "====".substring(pad);
            }

            byte[] decodedString;
            try {
                decodedString = Base64.decode(cleanBase64, Base64.DEFAULT);
            } catch (Exception e1) {
                try {
                    decodedString = Base64.decode(cleanBase64, Base64.NO_WRAP);
                } catch (Exception e2) {
                    decodedString = Base64.decode(cleanBase64, Base64.URL_SAFE);
                }
            }
            if (decodedString != null && decodedString.length > 0) {
                return BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void updateRecOverlayTime(long takenAtSec) {
        if (tvRecOverlay == null) return;
        long millis = toMillis(takenAtSec);
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        tvRecOverlay.setText("REC ● " + sdf.format(new Date(millis)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Start streaming on ESP32-CAM and start heartbeat ping
        if (echoboxRef != null) {
            echoboxRef.child("command").child("live").setValue("true");
        }
        pingHandler.post(pingRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        // Stop live streaming when activity is paused
        if (echoboxRef != null) {
            echoboxRef.child("command").child("live").setValue("false");
        }
        pingHandler.removeCallbacks(pingRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (echoboxRef != null) {
            if (statusListener != null) echoboxRef.child("status").removeEventListener(statusListener);
            if (liveFrameListener != null) echoboxRef.child("live_frame").removeEventListener(liveFrameListener);
            if (historyListener != null) echoboxRef.child("history").removeEventListener(historyListener);
            if (photosListener != null) echoboxRef.child("photos").removeEventListener(photosListener);
            echoboxRef.child("command").child("live").setValue("false");
        }
        pingHandler.removeCallbacks(pingRunnable);
    }
}
