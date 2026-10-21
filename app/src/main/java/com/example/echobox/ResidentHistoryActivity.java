package com.example.echobox;

import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.util.Base64;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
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

public class ResidentHistoryActivity extends AppCompatActivity {

    private static final String DATABASE_URL = "https://echo-box-5e5f7-default-rtdb.asia-southeast1.firebasedatabase.app/";
    private DatabaseReference echoboxRef;
    private ValueEventListener historyListener;
    private ValueEventListener photosListener;

    private TextView tvTotalDeliveries;
    private TextView tvImagesCaptured;
    private LinearLayout historyListContainer;

    private static class HistoryItem {
        String key;
        String image;
        long takenAt;
        long seq;
        String event;

        HistoryItem(String key, String image, long takenAt, long seq, String event) {
            this.key = key;
            this.image = image;
            this.takenAt = takenAt;
            this.seq = seq;
            this.event = event;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_resident_history);

        tvTotalDeliveries = findViewById(R.id.tvTotalDeliveries);
        tvImagesCaptured = findViewById(R.id.tvImagesCaptured);
        historyListContainer = findViewById(R.id.historyListContainer);

        echoboxRef = FirebaseDatabase.getInstance(DATABASE_URL).getReference("echobox");

        // Listen directly for all history photos under /echobox/history
        historyListener = echoboxRef.child("history").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<HistoryItem> items = new ArrayList<>();
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        String img = child.child("image").getValue(String.class);
                        Long takenAtVal = child.child("taken_at").getValue(Long.class);
                        Long seqVal = child.child("seq").getValue(Long.class);
                        String eventStr = child.child("event").getValue(String.class);

                        if (img != null && !img.isEmpty()) {
                            long takenAt = (takenAtVal != null) ? takenAtVal : 0;
                            long seq = (seqVal != null) ? seqVal : 0;
                            String event = (eventStr != null) ? eventStr : "Parcel Delivery Detected";
                            items.add(new HistoryItem(child.getKey(), img, takenAt, seq, event));
                        }
                    }
                }

                // Fallback to live photo slots if /echobox/history is empty
                if (items.isEmpty()) {
                    loadPhotosFallback();
                } else {
                    displayHistory(items);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                if (FirebaseAuth.getInstance().getCurrentUser() != null && error.getCode() != DatabaseError.PERMISSION_DENIED) {
                    Toast.makeText(ResidentHistoryActivity.this, "Error loading history: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                }
            }
        });

        findViewById(R.id.btnLogout).setOnClickListener(v -> {
            if (echoboxRef != null) {
                if (historyListener != null) echoboxRef.child("history").removeEventListener(historyListener);
                if (photosListener != null) echoboxRef.child("photos").removeEventListener(photosListener);
            }
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        // Navigation
        LinearLayout navHome = findViewById(R.id.navHome);
        navHome.setOnClickListener(v -> {
            Intent intent = new Intent(this, ResidentDashboardActivity.class);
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
                List<HistoryItem> items = new ArrayList<>();
                if (snapshot.exists()) {
                    for (DataSnapshot child : snapshot.getChildren()) {
                        String img = child.child("image").getValue(String.class);
                        Long takenAtVal = child.child("taken_at").getValue(Long.class);
                        Long seqVal = child.child("seq").getValue(Long.class);

                        if (img != null && !img.isEmpty()) {
                            long takenAt = (takenAtVal != null) ? takenAtVal : 0;
                            long seq = (seqVal != null) ? seqVal : 0;
                            items.add(new HistoryItem(child.getKey(), img, takenAt, seq, "Camera Snapshot"));
                        }
                    }
                }
                displayHistory(items);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
    }

    private void displayHistory(List<HistoryItem> items) {
        if (historyListContainer == null) return;

        historyListContainer.removeAllViews();

        int totalCount = items.size();
        if (tvImagesCaptured != null) {
            tvImagesCaptured.setText(String.valueOf(totalCount));
        }
        if (tvTotalDeliveries != null) {
            tvTotalDeliveries.setText(String.valueOf(totalCount));
        }

        if (items.isEmpty()) {
            showEmptyState();
            return;
        }

        // Sort newest first
        items.sort((a, b) -> {
            if (b.seq != a.seq) {
                return Long.compare(b.seq, a.seq);
            }
            return Long.compare(b.takenAt, a.takenAt);
        });

        SimpleDateFormat sdf = new SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.getDefault());

        for (HistoryItem item : items) {
            Bitmap bmp = decodeBase64Bitmap(item.image);
            if (bmp == null) continue;

            CardView card = new CardView(this);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            int marginPx = dpToPx(6);
            cardParams.setMargins(0, marginPx, 0, marginPx);
            card.setLayoutParams(cardParams);
            card.setRadius(dpToPx(12));
            card.setCardElevation(dpToPx(2));
            card.setCardBackgroundColor(Color.WHITE);

            LinearLayout horizontalLayout = new LinearLayout(this);
            horizontalLayout.setOrientation(LinearLayout.HORIZONTAL);
            horizontalLayout.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));

            // Image Thumbnail Card
            CardView imgCard = new CardView(this);
            LinearLayout.LayoutParams imgCardParams = new LinearLayout.LayoutParams(dpToPx(80), dpToPx(80));
            imgCard.setLayoutParams(imgCardParams);
            imgCard.setRadius(dpToPx(8));
            imgCard.setCardElevation(0);

            ImageView iv = new ImageView(this);
            iv.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            imgCard.addView(iv);

            // Information Column
            LinearLayout infoLayout = new LinearLayout(this);
            LinearLayout.LayoutParams infoParams = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f
            );
            infoParams.setMarginStart(dpToPx(12));
            infoLayout.setLayoutParams(infoParams);
            infoLayout.setOrientation(LinearLayout.VERTICAL);

            TextView tvTitle = new TextView(this);
            tvTitle.setText(item.event);
            tvTitle.setTextColor(Color.parseColor("#1E293B"));
            tvTitle.setTextSize(14);
            tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);

            TextView tvTime = new TextView(this);
            long millis = (item.takenAt > 0) ? (item.takenAt * 1000L) : System.currentTimeMillis();
            String formattedTime = sdf.format(new Date(millis));
            tvTime.setText(formattedTime);
            tvTime.setTextColor(Color.parseColor("#64748B"));
            tvTime.setTextSize(12);
            tvTime.setPadding(0, dpToPx(4), 0, 0);

            TextView tvStatus = new TextView(this);
            tvStatus.setText("● Verified Image");
            tvStatus.setTextColor(Color.parseColor("#16A34A"));
            tvStatus.setTextSize(11);
            tvStatus.setTypeface(null, android.graphics.Typeface.BOLD);
            tvStatus.setPadding(0, dpToPx(6), 0, 0);

            infoLayout.addView(tvTitle);
            infoLayout.addView(tvTime);
            infoLayout.addView(tvStatus);

            horizontalLayout.addView(imgCard);
            horizontalLayout.addView(infoLayout);
            card.addView(horizontalLayout);

            // Tap card for full-size image modal
            final String titleText = item.event;
            card.setOnClickListener(v -> showImagePreviewDialog(bmp, titleText, formattedTime));

            historyListContainer.addView(card);
        }
    }

    private void showEmptyState() {
        if (historyListContainer == null) return;
        ImageView ivEmpty = new ImageView(this);
        LinearLayout.LayoutParams ivParams = new LinearLayout.LayoutParams(dpToPx(48), dpToPx(48));
        ivParams.setMargins(0, dpToPx(24), 0, 0);
        ivEmpty.setLayoutParams(ivParams);
        ivEmpty.setImageResource(R.drawable.ic_history);
        ivEmpty.setAlpha(0.3f);

        TextView tv1 = new TextView(this);
        tv1.setText("No delivery history yet");
        tv1.setTextColor(Color.parseColor("#64748B"));
        tv1.setTextSize(14);
        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        p1.setMargins(0, dpToPx(12), 0, 0);
        tv1.setLayoutParams(p1);

        TextView tv2 = new TextView(this);
        tv2.setText("Your captured photos will appear here after a delivery.");
        tv2.setTextColor(Color.parseColor("#94A3B8"));
        tv2.setTextSize(11);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        p2.setMargins(0, dpToPx(2), 0, 0);
        tv2.setLayoutParams(p2);

        historyListContainer.addView(ivEmpty);
        historyListContainer.addView(tv1);
        historyListContainer.addView(tv2);
    }

    private void showImagePreviewDialog(Bitmap bitmap, String title, String timestamp) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dpToPx(16), dpToPx(16), dpToPx(16), dpToPx(16));
        layout.setBackgroundColor(Color.WHITE);

        TextView tvDialogTitle = new TextView(this);
        tvDialogTitle.setText(title + "\n" + timestamp);
        tvDialogTitle.setTextColor(Color.parseColor("#1E293B"));
        tvDialogTitle.setTextSize(14);
        tvDialogTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvDialogTitle.setPadding(0, 0, 0, dpToPx(12));

        ImageView ivFull = new ImageView(this);
        ivFull.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(280)
        ));
        ivFull.setScaleType(ImageView.ScaleType.FIT_CENTER);
        ivFull.setImageBitmap(bitmap);

        layout.addView(tvDialogTitle);
        layout.addView(ivFull);

        dialog.setContentView(layout);
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }
        dialog.show();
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

    private int dpToPx(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(dp * density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (echoboxRef != null) {
            if (historyListener != null) echoboxRef.child("history").removeEventListener(historyListener);
            if (photosListener != null) echoboxRef.child("photos").removeEventListener(photosListener);
        }
    }
}
