package com.example.echobox;

import android.app.DatePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import com.google.firebase.auth.FirebaseAuth;
import java.util.Calendar;

public class SecurityLogsActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleHelper.onAttach(newBase));
    }

    private TextView tvSelectedDate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_security_logs);

        ImageView btnLogout = findViewById(R.id.btnLogout);
        LinearLayout navOverview = findViewById(R.id.navOverview);
        LinearLayout navResidents = findViewById(R.id.navResidents);
        CardView btnDatePicker = findViewById(R.id.btnDatePicker);
        tvSelectedDate = findViewById(R.id.tvSelectedDate);

        btnLogout.setOnClickListener(v -> {
            FirebaseAuth.getInstance().signOut();
            Intent intent = new Intent(SecurityLogsActivity.this, LoginActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
        });

        navOverview.setOnClickListener(v -> {
            Intent intent = new Intent(SecurityLogsActivity.this, AdminDashboardActivity.class);
            startActivity(intent);
            finish();
        });

        navResidents.setOnClickListener(v -> {
            Intent intent = new Intent(SecurityLogsActivity.this, ResidentManagementActivity.class);
            startActivity(intent);
            finish();
        });

        LinearLayout navSettings = findViewById(R.id.navSettings);
        navSettings.setOnClickListener(v -> {
            Intent intent = new Intent(SecurityLogsActivity.this, AdminSettingsActivity.class);
            startActivity(intent);
            finish();
        });

        btnDatePicker.setOnClickListener(v -> showDatePicker());
    }

    private void showDatePicker() {
        final Calendar c = Calendar.getInstance();
        int year = c.get(Calendar.YEAR);
        int month = c.get(Calendar.MONTH);
        int day = c.get(Calendar.DAY_OF_MONTH);

        DatePickerDialog datePickerDialog = new DatePickerDialog(this,
                (view, year1, monthOfYear, dayOfMonth) -> {
                    String date = dayOfMonth + "/" + (monthOfYear + 1) + "/" + year1;
                    tvSelectedDate.setText(date);
                }, year, month, day);
        datePickerDialog.show();
    }
}