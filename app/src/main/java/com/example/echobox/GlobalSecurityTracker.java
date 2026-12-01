package com.example.echobox;

public class GlobalSecurityTracker {
    public static boolean isDoorAlertTriggered = false;
    public static boolean isAlertTimerRunning = false;
    public static boolean isRetrievalMode = false;

    public static void resetAlertState() {
        isDoorAlertTriggered = false;
        isAlertTimerRunning = false;
        isRetrievalMode = false;
    }
}
