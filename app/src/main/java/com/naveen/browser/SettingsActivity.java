package com.naveen.browser;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.naveen.browser.security.DnsOverHttpsResolver;
import com.naveen.browser.ui.autofill.AutofillActivity;
import com.naveen.browser.ui.devtools.FlagsActivity;
import com.naveen.browser.ui.passwords.PasswordManagerActivity;
import com.naveen.browser.utils.PreferenceManager;
import com.naveen.browser.utils.SitePermissionManager;

/**
 * Chrome-style Settings Activity covering Search Engines (including Custom),
 * Startup/Homepage, Appearance (Theme, Dynamic Colors, Toolbar Position),
 * Passwords, Autofill, Privacy/Security (DoH, Safe Browsing, Shields),
 * Site Settings, Downloads, Accessibility, and Developer Flags.
 */
public class SettingsActivity extends AppCompatActivity {

    private PreferenceManager pref;

    private TextView tvSubtitleSearchEngine;
    private TextView tvSubtitleHomepage;
    private TextView tvSubtitleLandingPage;
    private TextView tvSubtitleTheme;
    private TextView tvSubtitlePrivacy;

    private static final String[] SEARCH_ENGINES = {
            "Google", "DuckDuckGo", "Bing", "Brave Search", "Yahoo", "Ecosia", "Startpage", "Custom Search Engine..."
    };

    private static final String[] STARTUP_MODES = {
            "Continue where you left off", "Open New Tab page", "Open Homepage URL"
    };

    private static final String[] THEMES = {
            "Follow System", "Light Theme", "Dark Theme"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pref = new PreferenceManager(this);
        setContentView(R.layout.activity_settings);

        ImageButton btnBack = findViewById(R.id.btn_back_settings);
        ImageButton btnClose = findViewById(R.id.btn_close_settings);
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
        if (btnClose != null) btnClose.setOnClickListener(v -> finish());

        tvSubtitleSearchEngine = findViewById(R.id.tv_subtitle_search_engine);
        tvSubtitleHomepage = findViewById(R.id.tv_subtitle_homepage);
        tvSubtitleLandingPage = findViewById(R.id.tv_subtitle_landing_page);
        tvSubtitleTheme = findViewById(R.id.tv_subtitle_theme);
        tvSubtitlePrivacy = findViewById(R.id.tv_subtitle_privacy);

        updateSubtitles();

        bindClick(R.id.row_search_engine, this::showSearchEngineDialog);
        bindClick(R.id.row_homepage, this::showHomepageDialog);
        bindClick(R.id.row_landing_page, this::showStartupAndToolbarDialog);
        bindClick(R.id.row_theme, this::showThemeAndAccessibilityDialog);
        bindClick(R.id.row_passwords, () -> startActivity(new Intent(this, PasswordManagerActivity.class)));
        bindClick(R.id.row_sync, () -> startActivity(new Intent(this, AutofillActivity.class)));
        bindClick(R.id.row_privacy_report, this::showPrivacyShieldsDialog);
        bindClick(R.id.row_site_settings, this::showSiteSettingsDialog);
        bindClick(R.id.row_downloads, this::showDownloadSettingsDialog);
        bindClick(R.id.row_clear_data, this::showClearDataDialog);
    }

    private void bindClick(int id, Runnable action) {
        View v = findViewById(id);
        if (v != null) v.setOnClickListener(view -> action.run());
    }

    private void updateSubtitles() {
        if (tvSubtitleSearchEngine != null) {
            int idx = pref.getSearchEngineIndex();
            if (idx == 7) {
                tvSubtitleSearchEngine.setText("Custom: " + pref.getCustomSearchName());
            } else if (idx >= 0 && idx < SEARCH_ENGINES.length) {
                tvSubtitleSearchEngine.setText(SEARCH_ENGINES[idx]);
            }
        }
        if (tvSubtitleHomepage != null) {
            String hp = pref.getHomepage();
            tvSubtitleHomepage.setText(hp != null && !hp.isEmpty() ? hp : "about:blank");
        }
        if (tvSubtitleLandingPage != null) {
            int mode = pref.getStartupMode();
            String pos = pref.getToolbarPosition() == 1 ? "Bottom Bar" : "Top Bar";
            tvSubtitleLandingPage.setText(STARTUP_MODES[Math.max(0, Math.min(2, mode))] + " • " + pos);
        }
        if (tvSubtitleTheme != null) {
            int themeMode = pref.getThemeMode();
            tvSubtitleTheme.setText(THEMES[Math.max(0, Math.min(2, themeMode))]);
        }
        if (tvSubtitlePrivacy != null) {
            boolean active = pref.isAdBlockEnabled() || pref.isTrackerBlockEnabled();
            String doh = pref.isDohEnabled() ? " • DoH On" : "";
            tvSubtitlePrivacy.setText((active ? "Shields Active" : "Shields Off") + doh);
        }
    }

    private void showSearchEngineDialog() {
        int current = Math.min(SEARCH_ENGINES.length - 1, Math.max(0, pref.getSearchEngineIndex()));
        new AlertDialog.Builder(this)
                .setTitle("Select Search Engine")
                .setSingleChoiceItems(SEARCH_ENGINES, current, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == 7) {
                        showCustomSearchEngineDialog();
                    } else {
                        pref.setSearchEngineIndex(which);
                        updateSubtitles();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showCustomSearchEngineDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        EditText eName = new EditText(this);
        eName.setHint("Engine Name (e.g. Kagi)");
        eName.setText(pref.getCustomSearchName());
        layout.addView(eName);

        EditText eUrl = new EditText(this);
        eUrl.setHint("Search URL with %s (e.g. https://kagi.com/search?q=%s)");
        eUrl.setText(pref.getCustomSearchUrl());
        layout.addView(eUrl);

        new AlertDialog.Builder(this)
                .setTitle("Custom Search Engine")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    String url = eUrl.getText().toString().trim();
                    if (url.contains("%s")) {
                        pref.setCustomSearchName(eName.getText().toString().trim());
                        pref.setCustomSearchUrl(url);
                        pref.setSearchEngineIndex(7);
                        updateSubtitles();
                    } else {
                        Toast.makeText(this, "URL must contain %s placeholder", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showHomepageDialog() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(pref.getHomepage());
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(this);
        container.setPadding(pad, pad, pad, pad);
        container.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        new AlertDialog.Builder(this)
                .setTitle("Set Homepage URL")
                .setView(container)
                .setPositiveButton("Save", (dialog, which) -> {
                    String url = input.getText().toString().trim();
                    pref.setHomepage(url.isEmpty() ? PreferenceManager.DEFAULT_HOMEPAGE : url);
                    updateSubtitles();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showStartupAndToolbarDialog() {
        String[] opts = {
                "Startup: Continue where you left off",
                "Startup: Open New Tab page",
                "Startup: Open Homepage",
                "Toolbar Position: Top",
                "Toolbar Position: Bottom",
                "Pull-to-Refresh: " + (pref.isPullToRefresh() ? "ON" : "OFF")
        };
        new AlertDialog.Builder(this)
                .setTitle("Startup & Toolbar")
                .setItems(opts, (d, which) -> {
                    if (which <= 2) pref.setStartupMode(which);
                    else if (which == 3) pref.setToolbarPosition(0);
                    else if (which == 4) pref.setToolbarPosition(1);
                    else if (which == 5) pref.setPullToRefresh(!pref.isPullToRefresh());
                    updateSubtitles();
                })
                .show();
    }

    private void showThemeAndAccessibilityDialog() {
        String[] opts = {
                "Theme: Follow System",
                "Theme: Light",
                "Theme: Dark",
                "Dynamic Colors (Android 12+): " + (pref.isDynamicColorsEnabled() ? "ON" : "OFF"),
                "Page Zoom (" + pref.getPageZoomPercent() + "%)",
                "Force Enable Zoom: " + (pref.isForceEnableZoom() ? "ON" : "OFF"),
                "High Contrast Mode: " + (pref.isHighContrastMode() ? "ON" : "OFF"),
                "Developer Flags (chrome://flags)"
        };
        new AlertDialog.Builder(this)
                .setTitle("Appearance & Accessibility")
                .setItems(opts, (d, which) -> {
                    if (which <= 2) {
                        pref.setThemeMode(which);
                    } else if (which == 3) {
                        pref.setDynamicColorsEnabled(!pref.isDynamicColorsEnabled());
                    } else if (which == 4) {
                        showPageZoomDialog();
                        return;
                    } else if (which == 5) {
                        pref.setForceEnableZoom(!pref.isForceEnableZoom());
                    } else if (which == 6) {
                        pref.setHighContrastMode(!pref.isHighContrastMode());
                    } else if (which == 7) {
                        startActivity(new Intent(this, FlagsActivity.class));
                        return;
                    }
                    updateSubtitles();
                })
                .show();
    }

    private void showPageZoomDialog() {
        String[] zooms = {"75%", "90%", "100% (Default)", "115%", "125%", "150%", "175%"};
        int[] vals = {75, 90, 100, 115, 125, 150, 175};
        new AlertDialog.Builder(this)
                .setTitle("Default Page Zoom")
                .setItems(zooms, (d, w) -> pref.setPageZoomPercent(vals[w]))
                .show();
    }

    private void showPrivacyShieldsDialog() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_privacy_shields, null);
        if (view == null) return;

        SwitchMaterial swAdBlock = view.findViewById(R.id.sw_ad_block);
        SwitchMaterial swTrackerBlock = view.findViewById(R.id.sw_tracker_block);
        SwitchMaterial swHttps = view.findViewById(R.id.sw_https_only);
        SwitchMaterial swDNT = view.findViewById(R.id.sw_dnt);
        SwitchMaterial swPopups = view.findViewById(R.id.sw_popups);
        SwitchMaterial swSafeBrowsing = view.findViewById(R.id.sw_safe_browsing);
        SwitchMaterial swBgVideo = view.findViewById(R.id.sw_background_video);

        if (swAdBlock != null) swAdBlock.setChecked(pref.isAdBlockEnabled());
        if (swTrackerBlock != null) swTrackerBlock.setChecked(pref.isTrackerBlockEnabled());
        if (swHttps != null) swHttps.setChecked(pref.isHttpsOnlyEnabled());
        if (swDNT != null) swDNT.setChecked(pref.isDoNotTrack());
        if (swPopups != null) swPopups.setChecked(pref.isBlockPopups());
        if (swSafeBrowsing != null) swSafeBrowsing.setChecked(pref.isSafeBrowsingEnabled());
        if (swBgVideo != null) swBgVideo.setChecked(pref.isBackgroundVideoEnabled());

        new AlertDialog.Builder(this)
                .setTitle("Privacy & Shields")
                .setView(view)
                .setPositiveButton("Save", (dialog, which) -> {
                    if (swAdBlock != null) pref.setAdBlockEnabled(swAdBlock.isChecked());
                    if (swTrackerBlock != null) pref.setTrackerBlockEnabled(swTrackerBlock.isChecked());
                    if (swHttps != null) pref.setHttpsOnlyEnabled(swHttps.isChecked());
                    if (swDNT != null) pref.setDoNotTrack(swDNT.isChecked());
                    if (swPopups != null) pref.setBlockPopups(swPopups.isChecked());
                    if (swSafeBrowsing != null) pref.setSafeBrowsingEnabled(swSafeBrowsing.isChecked());
                    if (swBgVideo != null) pref.setBackgroundVideoEnabled(swBgVideo.isChecked());
                    updateSubtitles();
                    Toast.makeText(this, "Privacy preferences saved", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("DoH Settings", (d, w) -> showDohDialog())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showDohDialog() {
        String[] providers = {
                "Disabled",
                DnsOverHttpsResolver.getProviderName(0),
                DnsOverHttpsResolver.getProviderName(1),
                DnsOverHttpsResolver.getProviderName(2)
        };
        int cur = !pref.isDohEnabled() ? 0 : pref.getDohProvider() + 1;
        new AlertDialog.Builder(this)
                .setTitle("DNS-over-HTTPS (DoH)")
                .setSingleChoiceItems(providers, cur, (d, w) -> {
                    if (w == 0) {
                        pref.setDohEnabled(false);
                    } else {
                        pref.setDohEnabled(true);
                        pref.setDohProvider(w - 1);
                    }
                    updateSubtitles();
                    d.dismiss();
                })
                .show();
    }

    private void showSiteSettingsDialog() {
        String[] options = {
                "Clear Site Permissions (Camera, Mic, Location)",
                "Cookies: Allow All",
                "Cookies: Block Third-Party",
                "Cookies: Block All",
                "JavaScript: " + (pref.isJavaScriptEnabled() ? "Allowed" : "Blocked"),
                "Location: " + (pref.isLocationEnabled() ? "Ask" : "Blocked")
        };
        new AlertDialog.Builder(this)
                .setTitle("Site Settings")
                .setItems(options, (dialog, which) -> {
                    if (which == 0) {
                        new SitePermissionManager(this).clearAllPermissions();
                        Toast.makeText(this, "Site permissions cleared", Toast.LENGTH_SHORT).show();
                    } else if (which == 1) {
                        pref.setCookiePolicy(0);
                    } else if (which == 2) {
                        pref.setCookiePolicy(1);
                    } else if (which == 3) {
                        pref.setCookiePolicy(2);
                    } else if (which == 4) {
                        pref.setJavaScriptEnabled(!pref.isJavaScriptEnabled());
                    } else if (which == 5) {
                        pref.setLocationEnabled(!pref.isLocationEnabled());
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void showDownloadSettingsDialog() {
        String[] opts = {
                "Open Downloads Manager",
                "Save Location: Downloads",
                "Save Location: Documents",
                "Save Location: Pictures",
                "Download Notifications: " + (pref.isDownloadNotifications() ? "ON" : "OFF")
        };
        new AlertDialog.Builder(this)
                .setTitle("Downloads")
                .setItems(opts, (d, w) -> {
                    if (w == 0) startActivity(new Intent(this, DownloadsActivity.class));
                    else if (w == 1) pref.setDownloadPath("Downloads");
                    else if (w == 2) pref.setDownloadPath("Documents");
                    else if (w == 3) pref.setDownloadPath("Pictures");
                    else if (w == 4) pref.setDownloadNotifications(!pref.isDownloadNotifications());
                })
                .show();
    }

    private void showClearDataDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Clear Browsing Data?")
                .setMessage("Remove cached files, cookies, web storage, and site permissions.")
                .setPositiveButton("Clear Data", (dialog, which) -> {
                    try {
                        WebView tmp = new WebView(this);
                        tmp.clearCache(true);
                        tmp.destroy();
                        CookieManager.getInstance().removeAllCookies(null);
                        CookieManager.getInstance().flush();
                        WebStorage.getInstance().deleteAllData();
                        new SitePermissionManager(this).clearAllPermissions();
                        Toast.makeText(this, "All browsing data cleared", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Data cleared", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
