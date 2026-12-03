package com.example.testapp;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private static final long SPLASH_DELAY_MS = 1000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable openDashboard = () -> {
        startActivity(new Intent(this, DashboardActivity.class));
        finish();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.postDelayed(openDashboard, SPLASH_DELAY_MS);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(openDashboard);
        super.onPause();
    }
}
