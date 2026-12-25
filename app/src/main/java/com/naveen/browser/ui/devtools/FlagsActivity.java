package com.naveen.browser.ui.devtools;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.naveen.browser.R;
import com.naveen.browser.utils.PreferenceManager;

/**
 * Experimental & Developer Flags page using unified subpage toolbar and BrowserSwitchRow components.
 */
public class FlagsActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        PreferenceManager pref = new PreferenceManager(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        View toolbar = LayoutInflater.from(this).inflate(R.layout.view_subpage_toolbar, root, false);
        ImageButton btnBack = toolbar.findViewById(R.id.btn_toolbar_back);
        TextView txtTitle = toolbar.findViewById(R.id.txt_toolbar_title);
        if (txtTitle != null) txtTitle.setText("Developer Flags");
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
        root.addView(toolbar);

        ScrollView scroll = new ScrollView(this);
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);

        addFlag(list, "WebView Remote Debugging", "Enable chrome://inspect over ADB",
                pref.isWebViewDebuggingEnabled(), pref::setWebViewDebuggingEnabled);
        addFlag(list, "Algorithmic Darkening", "Force dark web content in Dark Mode",
                pref.isForceDarkWebEnabled(), pref::setForceDarkWebEnabled);
        addFlag(list, "Background Tab Suspension", "Hibernate offscreen tabs on low RAM",
                pref.isTabSuspensionEnabled(), pref::setTabSuspensionEnabled);
        addFlag(list, "DNS-over-HTTPS (DoH)", "Resolve DNS queries over HTTPS",
                pref.isDohEnabled(), pref::setDohEnabled);
        addFlag(list, "Fingerprinting Protection", "Normalize navigator hardware signals",
                pref.isFingerprintingProtectionEnabled(), pref::setFingerprintingProtectionEnabled);
        addFlag(list, "Strict SSL Mode", "Block untrusted certificates without bypass",
                pref.isStrictSslEnabled(), pref::setStrictSslEnabled);
        addFlag(list, "Auto Picture-in-Picture", "Enter PiP automatically on fullscreen video",
                pref.isAutoPipEnabled(), pref::setAutoPipEnabled);
        addFlag(list, "Force Enable Zoom", "Override website zoom restrictions",
                pref.isForceEnableZoom(), pref::setForceEnableZoom);

        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
    }

    private interface BoolSetter {
        void set(boolean val);
    }

    private void addFlag(LinearLayout parent, String title, String subtitle, boolean initial, BoolSetter setter) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_setting_switch, parent, false);
        ImageView icon = row.findViewById(R.id.img_setting_icon);
        TextView tvTitle = row.findViewById(R.id.txt_setting_title);
        TextView tvSub = row.findViewById(R.id.txt_setting_subtitle);
        SwitchMaterial sw = row.findViewById(R.id.switch_setting);

        if (icon != null) icon.setImageResource(R.drawable.ic_settings);
        tvTitle.setText(title);
        tvSub.setText(subtitle);
        tvSub.setVisibility(View.VISIBLE);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener((btn, checked) -> setter.set(checked));
        row.setOnClickListener(v -> sw.toggle());
        parent.addView(row);
    }
}
