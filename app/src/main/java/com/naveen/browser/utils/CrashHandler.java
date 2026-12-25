package com.naveen.browser.utils;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import com.naveen.browser.BuildConfig;
import com.naveen.browser.CrashReportActivity;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Global uncaught exception handler that synchronously persists crash diagnostics
 * before terminating the process and launching {@link CrashReportActivity}.
 */
public final class CrashHandler implements Thread.UncaughtExceptionHandler {

    private static final String TAG = "CrashHandler";
    private static final String PREF_NAME = "deerone_crash_logs";
    private static final String KEY_LAST_CRASH = "last_crash_report";

    private final Context context;
    private final Thread.UncaughtExceptionHandler defaultHandler;

    private CrashHandler(Context context) {
        this.context = context.getApplicationContext();
        this.defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
    }

    /** Installs {@link CrashHandler} as the default uncaught exception handler. */
    public static void init(Context context) {
        if (context == null) return;
        Thread.setDefaultUncaughtExceptionHandler(new CrashHandler(context));
    }

    @SuppressLint("ApplySharedPref")
    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        try {
            Log.e(TAG, "Uncaught Exception in thread: " + thread.getName(), throwable);
            String report = buildCrashReport(thread, throwable);

            // Commit synchronously before process termination so the report is never lost.
            SharedPreferences pref = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
            pref.edit().putString(KEY_LAST_CRASH, report).commit();

            Intent intent = new Intent(context, CrashReportActivity.class);
            intent.putExtra(CrashReportActivity.EXTRA_CRASH_REPORT, report);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            context.startActivity(intent);

            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        } catch (Exception e) {
            Log.e(TAG, "Error in CrashHandler", e);
            if (defaultHandler != null) {
                defaultHandler.uncaughtException(thread, throwable);
            }
        }
    }

    private String buildCrashReport(Thread thread, Throwable throwable) {
        StringBuilder sb = new StringBuilder();
        String timeStamp = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date());

        sb.append("===== DEERONE CRASH REPORT =====\n");
        sb.append("App Version: ").append(BuildConfig.VERSION_NAME)
          .append(" (").append(BuildConfig.VERSION_CODE).append(")\n");
        sb.append("Timestamp: ").append(timeStamp).append("\n");
        sb.append("Thread: ").append(thread.getName()).append(" (ID: ").append(thread.getId()).append(")\n\n");

        sb.append("--- DEVICE DETAILS ---\n");
        sb.append("Manufacturer: ").append(Build.MANUFACTURER).append("\n");
        sb.append("Model: ").append(Build.MODEL).append("\n");
        sb.append("Android Version: ").append(Build.VERSION.RELEASE)
          .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n\n");

        sb.append("--- EXCEPTION DETAILS ---\n");
        sb.append("Exception: ").append(throwable.getClass().getName()).append("\n");
        sb.append("Message: ").append(throwable.getMessage()).append("\n\n");

        sb.append("--- STACK TRACE ---\n");
        StringWriter sw = new StringWriter();
        PrintWriter pw = new PrintWriter(sw);
        throwable.printStackTrace(pw);
        sb.append(sw);

        return sb.toString();
    }

    /** Returns the most recent persisted crash report, or null if none exists. */
    public static String getLastCrashReport(Context context) {
        SharedPreferences pref = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        return pref.getString(KEY_LAST_CRASH, null);
    }

    /** Clears the stored crash report after the user restarts the app. */
    public static void clearLastCrashReport(Context context) {
        SharedPreferences pref = context.getApplicationContext()
                .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        pref.edit().remove(KEY_LAST_CRASH).apply();
    }
}
