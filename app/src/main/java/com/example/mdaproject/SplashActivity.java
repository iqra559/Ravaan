package com.example.mdaproject;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.animation.DecelerateInterpolator;

import androidx.activity.EdgeToEdge;
import androidx.activity.SystemBarStyle;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Splash screen matching docs/design/Splash.dc.html: dark background, logo, name, tagline in
 * English and Urdu, and a loading bar that fills from 8% to 62%. After about 2.2 s it opens
 * {@link MainActivity}.
 */
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_MS = 2200;
    private static final int PROGRESS_START = 8;
    private static final int PROGRESS_END = 62;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable openMain = this::openMain;
    private ObjectAnimator progressAnimator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // The splash is always dark, so use light status/navigation bar icons.
        EdgeToEdge.enable(this,
                SystemBarStyle.dark(Color.TRANSPARENT),
                SystemBarStyle.dark(Color.TRANSPARENT));
        setContentView(R.layout.activity_splash);

        LinearProgressIndicator progress = findViewById(R.id.progress);
        if (animationsEnabled()) {
            progress.setProgress(PROGRESS_START);
            progressAnimator = ObjectAnimator.ofInt(progress, "progress", PROGRESS_START, PROGRESS_END);
            progressAnimator.setDuration(SPLASH_MS);
            progressAnimator.setInterpolator(new DecelerateInterpolator());
        } else {
            progress.setProgress(PROGRESS_END);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (progressAnimator != null) {
            progressAnimator.start();
        }
        handler.postDelayed(openMain, SPLASH_MS);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(openMain);
        if (progressAnimator != null) {
            progressAnimator.cancel();
        }
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    /** Respect the "remove animations" accessibility setting (same as prefers-reduced-motion). */
    private boolean animationsEnabled() {
        float scale = Settings.Global.getFloat(getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        return scale != 0f;
    }
}
