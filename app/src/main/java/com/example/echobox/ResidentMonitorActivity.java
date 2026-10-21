package com.example.echobox;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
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
import java.util.List;
import java.util.Locale;

public class ResidentMonitorActivity extends AppCompatActivity {

    private static final String DATABASE_URL = "https://echo-box-5e5f7-default-rtdb.asia-southeast1.firebasedatabase.app/";
    private DatabaseReference echoboxRef;
    private ValueEventListener statusListener;
    private ValueEventListener liveFrameListener;
    private ValueEventListener historyListener;

    private boolean isRecording = false;
    private boolean isFlashOn = false;
    private boolean isStreamingLive = false;

    private MaterialButton btnCapture;
    private MaterialButton btnRecord;
    private MaterialButton btnFlash;
    private TextView tvCamStatus;
    private TextView tvObjectDetectionStatus;
    private TextView tvFps;
    private TextView tvLatency;
    private TextView tvRecOverlay;
    private ImageView ivLiveFeed;
    private ImageView ivSnapshot1;
    private ImageView ivSnapshot2;
    private ImageView ivSnapshot3;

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
        String image;
        long seq;
        long takenAt;
        long timestamp;

        PhotoSlot(String image, long seq, long takenAt, long timestamp) {
            this.image = image;
            this.seq = seq;
            this.takenAt = takenAt;
            this.timestamp = timestamp;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_monitor);

        echoboxRef = FirebaseDatabase.getInstance(DATABASE_URL).getReference("echobox");

        btnCapture = findViewById(R.id.btnCapture);
        btnRecord = findViewById(R.id.btnRecord);
        btnFlash = findViewById(R.id.btnFlash);
        tvCamStatus = findViewById(R.id.tvCamStatus);
        tvObjectDetectionStatus = findViewById(R.id.tvObjectDetectionStatus);
        tvFps = findViewById(R.id.tvFps);
        tvLatency = findViewById(R.id.tvLatency);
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

                String imageBase64 = snapshot.child("image").getValue(String.class);
                Long timestamp = snapshot.child("timestamp").getValue(Long.class);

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

                    // Latency calculation
                    if (timestamp != null && tvLatency != null) {
                        long latency = Math.abs(currentTime - timestamp);
                        tvLatency.setText("Latency: " + latency + "ms");
                    }
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        // 3. Listen for Latest Captured Images from Persistent History (/echobox/history)
        historyListener = echoboxRef.child("history").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) return;

                List<PhotoSlot> slots = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    String img = child.child("image").getValue(String.class);
                    Long seqVal = child.child("seq").getValue(Long.class);
                    Long takenAtVal = child.child("taken_at").getValue(Long.class);
                    Long tsVal = child.child("timestamp").getValue(Long.class);

                    if (img != null && !img.isEmpty()) {
                        long seq = (seqVal != null) ? seqVal : 0;
                        long takenAt = (takenAtVal != null) ? takenAtVal : 0;
                        long ts = (tsVal != null) ? tsVal : 0;
                        slots.add(new PhotoSlot(img, seq, takenAt, ts));
                    }
                }

                // Sort descending by seq and takenAt (highest seq = newest photo)
                slots.sort((a, b) -> {
                    if (b.seq != a.seq) {
                        return Long.compare(b.seq, a.seq);
                    }
                    return Long.compare(b.takenAt, a.takenAt);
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

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });

        // Snapshot Trigger Button
        btnCapture.setOnClickListener(v -> {
            echoboxRef.child("command").child("capture").setValue("true")
                    .addOnSuccessListener(aVoid -> Toast.makeText(this, "Snapshot capture triggered", Toast.LENGTH_SHORT).show())
                    .addOnFailureListener(e -> Toast.makeText(this, "Failed to capture snapshot: " + e.getMessage(), Toast.LENGTH_SHORT).show());
        });

        // Toggle Recording Button
        btnRecord.setOnClickListener(v -> {
            isRecording = !isRecording;
            updateRecordUI();

            echoboxRef.child("command").child("record").setValue(String.valueOf(isRecording))
                    .addOnSuccessListener(aVoid -> {
                        String msg = isRecording ? "Recording started" : "Recording stopped";
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        isRecording = !isRecording;
                        updateRecordUI();
                        Toast.makeText(this, "Failed to change recording state: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });

        // Toggle Flash Button
        btnFlash.setOnClickListener(v -> {
            isFlashOn = !isFlashOn;
            updateFlashUI();

            echoboxRef.child("command").child("flash").setValue(String.valueOf(isFlashOn))
                    .addOnSuccessListener(aVoid -> {
                        String msg = isFlashOn ? "Flash turned ON" : "Flash turned OFF";
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                    })
                    .addOnFailureListener(e -> {
                        isFlashOn = !isFlashOn;
                        updateFlashUI();
                        Toast.makeText(this, "Failed to change flash state: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    });
        });

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            if (echoboxRef != null) {
                if (statusListener != null) echoboxRef.child("status").removeEventListener(statusListener);
                if (liveFrameListener != null) echoboxRef.child("live_frame").removeEventListener(liveFrameListener);
                if (historyListener != null) echoboxRef.child("history").removeEventListener(historyListener);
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

    private Bitmap decodeBase64Bitmap(String rawBase64) {
        try {
            String cleanBase64 = rawBase64;
            if (rawBase64.contains(",")) {
                cleanBase64 = rawBase64.substring(rawBase64.indexOf(",") + 1);
            }
            byte[] decodedString = Base64.decode(cleanBase64, Base64.DEFAULT);
            return BitmapFactory.decodeByteArray(decodedString, 0, decodedString.length);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void updateRecOverlayTime(long takenAtSec) {
        if (tvRecOverlay == null) return;
        long millis = (takenAtSec > 0) ? (takenAtSec * 1000L) : System.currentTimeMillis();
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

    private void updateRecordUI() {
        if (isRecording) {
            btnRecord.setText("Stop Recording");
            btnRecord.setTextColor(Color.parseColor("#DC2626"));
            btnRecord.setStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#DC2626")));
        } else {
            btnRecord.setText("Start Recording");
            btnRecord.setTextColor(Color.parseColor("#64748B"));
            btnRecord.setStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#E2E8F0")));
        }
    }

    private void updateFlashUI() {
        if (isFlashOn) {
            btnFlash.setText("Turn Flash Off");
            btnFlash.setTextColor(Color.parseColor("#EAB308"));
            btnFlash.setStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#EAB308")));
        } else {
            btnFlash.setText("Toggle Flash");
            btnFlash.setTextColor(Color.parseColor("#64748B"));
            btnFlash.setStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#E2E8F0")));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (echoboxRef != null) {
            if (statusListener != null) echoboxRef.child("status").removeEventListener(statusListener);
            if (liveFrameListener != null) echoboxRef.child("live_frame").removeEventListener(liveFrameListener);
            if (historyListener != null) echoboxRef.child("history").removeEventListener(historyListener);
            echoboxRef.child("command").child("live").setValue("false");
        }
        pingHandler.removeCallbacks(pingRunnable);
    }
}
