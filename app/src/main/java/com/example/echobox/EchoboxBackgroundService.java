package com.example.echobox;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class EchoboxBackgroundService extends Service {

    private static final String DATABASE_URL = "https://echo-box-5e5f7-default-rtdb.asia-southeast1.firebasedatabase.app/";
    public static final String SERVICE_CHANNEL_ID = "echobox_bg_service_channel";
    public static final int FOREGROUND_SERVICE_ID = 2002;

    private DatabaseReference echoboxRef;
    private ValueEventListener statusListener;

    private boolean isLocked = true;
    private String currentDoorState = "closed";
    private boolean isParcelInside = false;

    private final Handler alertDelayHandler = new Handler(Looper.getMainLooper());
    private Runnable alertDelayRunnable = null;

    public static void startService(Context context) {
        Intent intent = new Intent(context, EchoboxBackgroundService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent);
        } else {
            context.startService(intent);
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createForegroundChannel();
        startForeground(FOREGROUND_SERVICE_ID, buildForegroundNotification());

        echoboxRef = FirebaseDatabase.getInstance(DATABASE_URL).getReference("echobox");

        statusListener = echoboxRef.child("status").addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) return;

                Boolean locked = snapshot.child("locked").getValue(Boolean.class);
                if (locked != null) {
                    isLocked = locked;
                }

                String doorState = snapshot.child("door").getValue(String.class);
                if (doorState != null) {
                    currentDoorState = doorState;
                }

                Boolean parcel = snapshot.child("parcel").getValue(Boolean.class);
                Double distance = snapshot.child("distance_cm").getValue(Double.class);
                isParcelInside = (parcel != null && parcel) || (distance != null && distance > 1.5 && distance < 20.0);

                checkDoorAlertCondition();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {}
        });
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

                        // Send push notification even when app is minimized or closed!
                        NotificationHelper.sendDoorAlertNotification(
                                EchoboxBackgroundService.this,
                                "⚠️ Security Alert: Parcel at Risk!",
                                "Mailbox door opened while locked and a parcel was detected inside!"
                        );

                        if (echoboxRef != null) {
                            echoboxRef.child("command").child("capture").setValue("true");

                            Map<String, Object> alertRecord = new HashMap<>();
                            alertRecord.put("title", "⚠️ Security Alert: Parcel at Risk!");
                            alertRecord.put("timestamp", System.currentTimeMillis());
                            echoboxRef.child("alerts").push().setValue(alertRecord);
                        }
                    } else {
                        GlobalSecurityTracker.isAlertTimerRunning = false;
                    }
                };
                alertDelayHandler.postDelayed(alertDelayRunnable, 3000);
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

    private void createForegroundChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    SERVICE_CHANNEL_ID,
                    "ECHOBOX Background Monitoring",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("Keeps ECHOBOX security monitoring active in background");
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildForegroundNotification() {
        return new NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle("ECHOBOX Protection Active")
                .setContentText("Monitoring mailbox security in background...")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .build();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        return START_STICKY;
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (echoboxRef != null && statusListener != null) {
            echoboxRef.child("status").removeEventListener(statusListener);
        }
    }
}
