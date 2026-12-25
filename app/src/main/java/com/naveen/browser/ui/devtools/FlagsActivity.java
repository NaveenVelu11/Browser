package com.naveen.browser.ui.devtools;

import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.naveen.browser.utils.PreferenceManager;

/**
 * Experimental Flags page (chrome://flags equivalent) for power users and developers.
 */
public class FlagsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PreferenceManager pref = new PreferenceManager(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("Experiments & Flags");
        title.setTextSize(20);
        title.setPadding(0, 0, 0, pad);
        root.addView(title);

        addFlag(root, "WebView Remote Debugging (chrome://inspect)",
                pref.isWebViewDebuggingEnabled(), pref::setWebViewDebuggingEnabled);
        addFlag(root, "Algorithmic Darkening / Force Dark Web Content",
                pref.isForceDarkWebEnabled(), pref::setForceDarkWebEnabled);
        addFlag(root, "Background Tab Suspension (100+ Tabs RAM Saver)",
                pref.isTabSuspensionEnabled(), pref::setTabSuspensionEnabled);
        addFlag(root, "DNS-over-HTTPS (DoH)",
                pref.isDohEnabled(), pref::setDohEnabled);
        addFlag(root, "Fingerprinting Protection",
                pref.isFingerprintingProtectionEnabled(), pref::setFingerprintingProtectionEnabled);
        addFlag(root, "Strict SSL Mode (Block Untrusted Certificates)",
                pref.isStrictSslEnabled(), pref::setStrictSslEnabled);
        addFlag(root, "Auto Picture-in-Picture on Leave",
                pref.isAutoPipEnabled(), pref::setAutoPipEnabled);
        addFlag(root, "Force Enable Zoom on All Sites",
                pref.isForceEnableZoom(), pref::setForceEnableZoom);

        scroll.addView(root, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
    }

    private interface BoolSetter {
        void set(boolean val);
    }

    private void addFlag(LinearLayout parent, String label, boolean initial, BoolSetter setter) {
        SwitchMaterial sw = new SwitchMaterial(this);
        sw.setText(label);
        sw.setChecked(initial);
        sw.setPadding(0, 20, 0, 20);
        sw.setOnCheckedChangeListener((btn, checked) -> setter.set(checked));
        parent.addView(sw);
    }
}
