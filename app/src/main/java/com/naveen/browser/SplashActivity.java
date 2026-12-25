package com.naveen.browser;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Fast launch trampoline activity that animates the brand mark briefly on cold start
 * and forwards any incoming VIEW intent data to {@link MainActivity}.
 */
public class SplashActivity extends AppCompatActivity {

    private static final String TAG = "SplashActivity";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable navigateRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent incoming = getIntent();
        if (incoming != null && Intent.ACTION_VIEW.equals(incoming.getAction()) && incoming.getData() != null) {
            navigateAfterSplash();
            return;
        }

        try {
            setContentView(R.layout.activity_splash);
            View splashContent = findViewById(R.id.splash_content);
            if (splashContent != null) {
                splashContent.setAlpha(0f);
                splashContent.setScaleX(0.92f);
                splashContent.setScaleY(0.92f);
                splashContent.animate()
                        .alpha(1f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(220)
                        .setInterpolator(new AccelerateDecelerateInterpolator())
                        .start();
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to load splash layout", e);
            navigateAfterSplash();
            return;
        }

        navigateRunnable = () -> {
            if (!isFinishing() && !isDestroyed()) {
                navigateAfterSplash();
            }
        };
        handler.postDelayed(navigateRunnable, 150);
    }

    private void navigateAfterSplash() {
        try {
            Intent intent = new Intent(SplashActivity.this, MainActivity.class);
            Intent incoming = getIntent();
            if (incoming != null) {
                if (incoming.getAction() != null) intent.setAction(incoming.getAction());
                if (incoming.getData() != null) intent.setData(incoming.getData());
            }
            startActivity(intent);
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
            finish();
        } catch (Exception e) {
            Log.e(TAG, "Error navigating after splash", e);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (navigateRunnable != null) {
            handler.removeCallbacks(navigateRunnable);
        }
    }
}
