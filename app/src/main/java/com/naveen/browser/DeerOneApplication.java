package com.naveen.browser;

import android.app.Application;
import android.util.Log;

import androidx.appcompat.app.AppCompatDelegate;

import com.google.android.material.color.DynamicColors;
import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.utils.CrashHandler;
import com.naveen.browser.utils.PreferenceManager;

/**
 * Application entry point for DeerOne Browser.
 * Initializes crash reporting, theme/dynamic colors, and pre-warms storage off the main thread.
 */
public class DeerOneApplication extends Application {

    private static final String TAG = "DeerOneApplication";

    @Override
    public void onCreate() {
        super.onCreate();

        try {
            CrashHandler.init(this);
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize CrashHandler", e);
        }

        try {
            AppCompatDelegate.setCompatVectorFromResourcesEnabled(true);
        } catch (Exception e) {
            Log.w(TAG, "Failed to enable vector drawable compat", e);
        }

        try {
            PreferenceManager pref = new PreferenceManager(this);
            pref.applyTheme();
            if (pref.isDynamicColorsEnabled()) {
                DynamicColors.applyToActivitiesIfAvailable(this);
            }
        } catch (Exception e) {
            Log.w(TAG, "Failed to apply theme", e);
        }

        // Pre-warm SQLite connection off the main thread so first UI access is instant.
        AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                DatabaseHelper.getInstance(this).getReadableDatabase();
            } catch (Exception e) {
                Log.w(TAG, "Failed to pre-warm database", e);
            }
        });
    }
}
