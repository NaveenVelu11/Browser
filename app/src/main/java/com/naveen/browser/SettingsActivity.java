package com.naveen.browser;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.naveen.browser.security.DnsOverHttpsResolver;
import com.naveen.browser.ui.autofill.AutofillActivity;
import com.naveen.browser.ui.devtools.FlagsActivity;
import com.naveen.browser.ui.passwords.PasswordManagerActivity;
import com.naveen.browser.utils.PreferenceManager;
import com.naveen.browser.utils.SitePermissionManager;

/**
 * Brave-style hierarchical Settings Activity.
 * Root -> Category -> Sub-screen / Radio Selection -> Controls,
 * using unified BrowserSettingRow, BrowserSwitchRow, BrowserRadioRow, and BrowserSectionHeader components.
 */
public class SettingsActivity extends AppCompatActivity {

    private TextView txtTitle;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        txtTitle = findViewById(R.id.txt_settings_title);
        ImageButton btnBack = findViewById(R.id.btn_back_settings);
        if (btnBack != null) btnBack.setOnClickListener(v -> onBackPressed());

        getSupportFragmentManager().addOnBackStackChangedListener(this::updateToolbarTitle);

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.settings_container, new RootCategoryFragment())
                    .commit();
        }
        updateToolbarTitle();
    }

    public void openScreen(Fragment fragment, String title) {
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(
                        R.anim.slide_in_right, R.anim.slide_out_left,
                        R.anim.slide_in_left, R.anim.slide_out_right)
                .replace(R.id.settings_container, fragment)
                .addToBackStack(title)
                .commit();
    }

    private void updateToolbarTitle() {
        int count = getSupportFragmentManager().getBackStackEntryCount();
        if (txtTitle != null) {
            if (count == 0) txtTitle.setText(R.string.settings);
            else txtTitle.setText(getSupportFragmentManager().getBackStackEntryAt(count - 1).getName());
        }
    }

    // ==================== Reusable Design System Base Fragment ====================

    public abstract static class BaseSettingsFragment extends Fragment {
        protected PreferenceManager pref;
        protected LinearLayout listContainer;

        @Nullable
        @Override
        public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
            pref = new PreferenceManager(requireContext());
            ScrollView scroll = new ScrollView(requireContext());
            scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
            listContainer = new LinearLayout(requireContext());
            listContainer.setOrientation(LinearLayout.VERTICAL);
            listContainer.setPadding(0, dp(4), 0, dp(24));
            scroll.addView(listContainer, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            buildItems();
            return scroll;
        }

        protected abstract void buildItems();

        protected void addSectionHeader(String title) {
            if (listContainer.getChildCount() > 0) {
                View div = LayoutInflater.from(requireContext()).inflate(R.layout.item_setting_divider, listContainer, false);
                listContainer.addView(div);
            }
            View v = LayoutInflater.from(requireContext()).inflate(R.layout.item_setting_section, listContainer, false);
            TextView tv = v.findViewById(R.id.txt_section_header);
            tv.setText(title);
            listContainer.addView(v);
        }

        protected void addNavRow(@DrawableRes int iconRes, String title, String subtitle, boolean showChevron, Runnable onClick) {
            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_setting_row, listContainer, false);
            ImageView icon = row.findViewById(R.id.img_setting_icon);
            TextView tvTitle = row.findViewById(R.id.txt_setting_title);
            TextView tvSub = row.findViewById(R.id.txt_setting_subtitle);
            ImageView chevron = row.findViewById(R.id.img_setting_chevron);

            if (iconRes != 0) {
                icon.setImageResource(iconRes);
                icon.setVisibility(View.VISIBLE);
            } else {
                icon.setVisibility(View.GONE);
            }
            tvTitle.setText(title);
            if (subtitle != null && !subtitle.isEmpty()) {
                tvSub.setText(subtitle);
                tvSub.setVisibility(View.VISIBLE);
            }
            chevron.setVisibility(showChevron ? View.VISIBLE : View.GONE);
            row.setOnClickListener(v -> onClick.run());
            listContainer.addView(row);
        }

        protected void addSwitchRow(@DrawableRes int iconRes, String title, String subtitle, boolean checked, SwitchCallback cb) {
            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_setting_switch, listContainer, false);
            ImageView icon = row.findViewById(R.id.img_setting_icon);
            TextView tvTitle = row.findViewById(R.id.txt_setting_title);
            TextView tvSub = row.findViewById(R.id.txt_setting_subtitle);
            SwitchMaterial sw = row.findViewById(R.id.switch_setting);

            if (iconRes != 0) {
                icon.setImageResource(iconRes);
                icon.setVisibility(View.VISIBLE);
            } else {
                icon.setVisibility(View.GONE);
            }
            tvTitle.setText(title);
            if (subtitle != null && !subtitle.isEmpty()) {
                tvSub.setText(subtitle);
                tvSub.setVisibility(View.VISIBLE);
            }
            sw.setChecked(checked);
            sw.setOnCheckedChangeListener((btn, isChecked) -> cb.onChanged(isChecked));
            row.setOnClickListener(v -> sw.toggle());
            listContainer.addView(row);
        }

        protected void addRadioRow(String title, String subtitle, boolean checked, Runnable onSelect) {
            View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_setting_radio, listContainer, false);
            RadioButton rb = row.findViewById(R.id.radio_setting);
            TextView tvTitle = row.findViewById(R.id.txt_setting_title);
            TextView tvSub = row.findViewById(R.id.txt_setting_subtitle);

            rb.setChecked(checked);
            tvTitle.setText(title);
            if (subtitle != null && !subtitle.isEmpty()) {
                tvSub.setText(subtitle);
                tvSub.setVisibility(View.VISIBLE);
            }
            row.setOnClickListener(v -> onSelect.run());
            listContainer.addView(row);
        }

        protected void refresh() {
            if (listContainer != null) {
                listContainer.removeAllViews();
                buildItems();
            }
        }

        protected SettingsActivity host() {
            return (SettingsActivity) requireActivity();
        }

        protected int dp(int v) {
            return (int) (v * getResources().getDisplayMetrics().density);
        }

        protected interface SwitchCallback {
            void onChanged(boolean checked);
        }
    }

    // ==================== 1. Root Settings ====================

    public static class RootCategoryFragment extends BaseSettingsFragment {
        private static final String[] ENGINES = {
                "Google", "DuckDuckGo", "Bing", "Brave Search", "Yahoo", "Ecosia", "Startpage", "Custom"
        };

        @Override
        protected void buildItems() {
            addSectionHeader("Basics");
            addNavRow(R.drawable.ic_home, "General", "Homepage and startup behavior", true, () ->
                    host().openScreen(new GeneralFragment(), "General"));

            int seIdx = Math.max(0, Math.min(ENGINES.length - 1, pref.getSearchEngineIndex()));
            String seSub = seIdx == 7 && !pref.getCustomSearchName().isEmpty() ? pref.getCustomSearchName() : ENGINES[seIdx];
            addNavRow(R.drawable.ic_search, "Search Engine", seSub, true, () ->
                    host().openScreen(new SearchEngineFragment(), "Search Engine"));

            addNavRow(R.drawable.ic_browser, "Appearance", "Theme, toolbar position, font size", true, () ->
                    host().openScreen(new AppearanceFragment(), "Appearance"));

            addNavRow(R.drawable.ic_tabs, "Tabs", "Tab layout, restore tabs, memory", true, () ->
                    host().openScreen(new TabsFragment(), "Tabs"));

            addSectionHeader("Privacy & Security");
            addNavRow(R.drawable.ic_shield_check, "Privacy & Security", "Shields, DoH, Safe Browsing, Clear data", true, () ->
                    host().openScreen(new PrivacyFragment(), "Privacy & Security"));

            addNavRow(R.drawable.ic_lock, "Site Settings", "Permissions, cookies, storage", true, () ->
                    host().openScreen(new SiteSettingsFragment(), "Site Settings"));

            addNavRow(R.drawable.ic_lock, "Passwords", "Saved logins & breach check", true, () ->
                    startActivity(new Intent(requireContext(), PasswordManagerActivity.class)));

            addNavRow(R.drawable.ic_settings, "Autofill", "Addresses, emails, payment cards", true, () ->
                    startActivity(new Intent(requireContext(), AutofillActivity.class)));

            addSectionHeader("System");
            addNavRow(R.drawable.ic_download, "Downloads", "Save location & notifications", true, () ->
                    host().openScreen(new DownloadsFragment(), "Downloads"));

            addNavRow(R.drawable.ic_settings, "Accessibility", "Text scaling, force zoom, high contrast", true, () ->
                    host().openScreen(new AccessibilityFragment(), "Accessibility"));

            addNavRow(R.drawable.ic_settings, "Advanced", "Pull-to-refresh, User Agent, flags", true, () ->
                    host().openScreen(new AdvancedFragment(), "Advanced"));
        }

        @Override
        public void onResume() {
            super.onResume();
            refresh();
        }
    }

    // ==================== 2. General ====================

    public static class GeneralFragment extends BaseSettingsFragment {
        private static final String[] STARTUPS = {"Continue where you left off", "Open New Tab page", "Open Homepage"};

        @Override
        protected void buildItems() {
            addNavRow(R.drawable.ic_home, "Homepage", pref.getHomepage(), true, this::showHomepageEditor);

            int sIdx = Math.max(0, Math.min(2, pref.getStartupMode()));
            addNavRow(R.drawable.ic_browser, "On Startup", STARTUPS[sIdx], true, () ->
                    host().openScreen(new StartupSelectionFragment(), "On Startup"));
        }

        private void showHomepageEditor() {
            TextInputLayout til = new TextInputLayout(requireContext(), null, com.google.android.material.R.attr.textInputOutlinedStyle);
            til.setHint("Homepage URL");
            TextInputEditText input = new TextInputEditText(til.getContext());
            input.setSingleLine(true);
            input.setText(pref.getHomepage());
            til.addView(input);

            LinearLayout box = new LinearLayout(requireContext());
            box.setPadding(dp(20), dp(14), dp(20), dp(4));
            box.addView(til, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            new AlertDialog.Builder(requireContext())
                    .setTitle("Homepage")
                    .setView(box)
                    .setPositiveButton("Save", (d, w) -> {
                        String url = input.getText() != null ? input.getText().toString().trim() : "";
                        pref.setHomepage(url.isEmpty() ? PreferenceManager.DEFAULT_HOMEPAGE : url);
                        refresh();
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }

        @Override public void onResume() { super.onResume(); refresh(); }
    }

    public static class StartupSelectionFragment extends BaseSettingsFragment {
        private static final String[] STARTUPS = {"Continue where you left off", "Open New Tab page", "Open Homepage"};

        @Override
        protected void buildItems() {
            int cur = Math.max(0, Math.min(2, pref.getStartupMode()));
            for (int i = 0; i < STARTUPS.length; i++) {
                final int idx = i;
                addRadioRow(STARTUPS[i], null, cur == i, () -> {
                    pref.setStartupMode(idx);
                    pref.setSessionRestoreEnabled(idx == 0);
                    getParentFragmentManager().popBackStack();
                });
            }
        }
    }

    // ==================== 3. Search Engine (Radio Screen) ====================

    public static class SearchEngineFragment extends BaseSettingsFragment {
        private static final String[] ENGINES = {
                "Google", "DuckDuckGo", "Bing", "Brave Search", "Yahoo", "Ecosia", "Startpage"
        };

        @Override
        protected void buildItems() {
            addSectionHeader("Default Search Engine");
            int cur = pref.getSearchEngineIndex();
            for (int i = 0; i < ENGINES.length; i++) {
                final int idx = i;
                addRadioRow(ENGINES[i], null, cur == i, () -> {
                    pref.setSearchEngineIndex(idx);
                    getParentFragmentManager().popBackStack();
                });
            }
            addSectionHeader("Custom");
            addRadioRow("Custom Search Engine",
                    pref.getCustomSearchUrl().isEmpty() ? "Tap to configure (%s)" : pref.getCustomSearchName() + " — " + pref.getCustomSearchUrl(),
                    cur == 7, this::showCustomEngineDialog);
        }

        private void showCustomEngineDialog() {
            LinearLayout layout = new LinearLayout(requireContext());
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setPadding(dp(20), dp(14), dp(20), dp(4));

            TextInputLayout tilName = new TextInputLayout(requireContext(), null, com.google.android.material.R.attr.textInputOutlinedStyle);
            tilName.setHint("Engine Name");
            TextInputEditText eName = new TextInputEditText(tilName.getContext());
            eName.setText(pref.getCustomSearchName());
            tilName.addView(eName);
            layout.addView(tilName);

            TextInputLayout tilUrl = new TextInputLayout(requireContext(), null, com.google.android.material.R.attr.textInputOutlinedStyle);
            tilUrl.setHint("Search URL (use %s for query)");
            tilUrl.setPadding(0, dp(10), 0, 0);
            TextInputEditText eUrl = new TextInputEditText(tilUrl.getContext());
            eUrl.setText(pref.getCustomSearchUrl());
            tilUrl.addView(eUrl);
            layout.addView(tilUrl);

            new AlertDialog.Builder(requireContext())
                    .setTitle("Custom Search Engine")
                    .setView(layout)
                    .setPositiveButton("Save", (d, w) -> {
                        String u = eUrl.getText() != null ? eUrl.getText().toString().trim() : "";
                        String n = eName.getText() != null ? eName.getText().toString().trim() : "";
                        if (u.contains("%s")) {
                            pref.setCustomSearchName(n);
                            pref.setCustomSearchUrl(u);
                            pref.setSearchEngineIndex(7);
                            getParentFragmentManager().popBackStack();
                        } else {
                            Toast.makeText(requireContext(), "URL must contain %s", Toast.LENGTH_SHORT).show();
                        }
                    })
                    .setNegativeButton("Cancel", null)
                    .show();
        }
    }

    // ==================== 4. Appearance ====================

    public static class AppearanceFragment extends BaseSettingsFragment {
        private static final String[] THEMES = {"Follow System", "Light", "Dark"};

        @Override
        protected void buildItems() {
            int tIdx = Math.max(0, Math.min(2, pref.getThemeMode()));
            addNavRow(R.drawable.ic_browser, "Theme", THEMES[tIdx], true, () ->
                    host().openScreen(new ThemeSelectionFragment(), "Theme"));

            addNavRow(R.drawable.ic_settings, "Toolbar Position",
                    pref.getToolbarPosition() == 1 ? "Bottom (One-Handed)" : "Top", true, () ->
                    host().openScreen(new ToolbarPositionFragment(), "Toolbar Position"));

            addNavRow(R.drawable.ic_settings, "Page Zoom", pref.getPageZoomPercent() + "%", true, () ->
                    host().openScreen(new PageZoomSelectionFragment(), "Page Zoom"));

            addSwitchRow(R.drawable.ic_browser, "Dynamic Colors", "Adapt palette on Android 12+",
                    pref.isDynamicColorsEnabled(), pref::setDynamicColorsEnabled);

            addSwitchRow(R.drawable.ic_search, "Show Full URL Scheme", "Display https:// in address bar",
                    pref.isShowUrlScheme(), pref::setShowUrlScheme);
        }

        @Override public void onResume() { super.onResume(); refresh(); }
    }

    public static class ThemeSelectionFragment extends BaseSettingsFragment {
        private static final String[] THEMES = {"Follow System", "Light", "Dark"};
        @Override protected void buildItems() {
            int cur = Math.max(0, Math.min(2, pref.getThemeMode()));
            for (int i = 0; i < THEMES.length; i++) {
                final int idx = i;
                addRadioRow(THEMES[i], null, cur == i, () -> {
                    pref.setThemeMode(idx);
                    getParentFragmentManager().popBackStack();
                });
            }
        }
    }

    public static class ToolbarPositionFragment extends BaseSettingsFragment {
        @Override protected void buildItems() {
            int cur = pref.getToolbarPosition();
            addRadioRow("Top Toolbar", "Classic browser address bar at top", cur == 0, () -> {
                pref.setToolbarPosition(0);
                getParentFragmentManager().popBackStack();
            });
            addRadioRow("Bottom Toolbar", "Ergonomic one-handed address bar at bottom", cur == 1, () -> {
                pref.setToolbarPosition(1);
                getParentFragmentManager().popBackStack();
            });
        }
    }

    // ==================== 5. Tabs ====================

    public static class TabsFragment extends BaseSettingsFragment {
        @Override
        protected void buildItems() {
            addNavRow(R.drawable.ic_tabs, "Tab Switcher Layout",
                    pref.getTabViewMode() == 0 ? "Grid View" : "List View", true, () ->
                    host().openScreen(new TabLayoutSelectionFragment(), "Tab Switcher Layout"));

            addSwitchRow(R.drawable.ic_tabs, "Background Tab Suspension",
                    "Hibernate inactive tabs to save RAM on 50+ tabs",
                    pref.isTabSuspensionEnabled(), pref::setTabSuspensionEnabled);
        }

        @Override public void onResume() { super.onResume(); refresh(); }
    }

    public static class TabLayoutSelectionFragment extends BaseSettingsFragment {
        @Override protected void buildItems() {
            int cur = pref.getTabViewMode();
            addRadioRow("Grid View", "Preview cards with thumbnails", cur == 0, () -> {
                pref.setTabViewMode(0);
                getParentFragmentManager().popBackStack();
            });
            addRadioRow("List View", "Compact single-column list", cur == 1, () -> {
                pref.setTabViewMode(1);
                getParentFragmentManager().popBackStack();
            });
        }
    }

    // ==================== 6. Privacy & Security ====================

    public static class PrivacyFragment extends BaseSettingsFragment {
        @Override
        protected void buildItems() {
            addSectionHeader("Shields & Tracking Protection");
            addSwitchRow(R.drawable.ic_shield_check, "Block Ads", "Network and cosmetic ad blocking", pref.isAdBlockEnabled(), pref::setAdBlockEnabled);
            addSwitchRow(R.drawable.ic_shield_check, "Block Trackers", "Block analytics and tracking scripts", pref.isTrackerBlockEnabled(), pref::setTrackerBlockEnabled);
            addSwitchRow(R.drawable.ic_shield_check, "Fingerprinting Protection", "Normalize device hardware signals", pref.isFingerprintingProtectionEnabled(), pref::setFingerprintingProtectionEnabled);
            addSwitchRow(R.drawable.ic_lock, "HTTPS-Only Mode", "Upgrade HTTP requests to HTTPS", pref.isHttpsOnlyEnabled(), pref::setHttpsOnlyEnabled);
            addSwitchRow(R.drawable.ic_lock, "Strict SSL", "Block untrusted certificates", pref.isStrictSslEnabled(), pref::setStrictSslEnabled);
            addSwitchRow(R.drawable.ic_shield_check, "Safe Browsing", "Protect against dangerous sites", pref.isSafeBrowsingEnabled(), pref::setSafeBrowsingEnabled);
            addSwitchRow(R.drawable.ic_shield_check, "Do Not Track", "Send DNT: 1 header", pref.isDoNotTrack(), pref::setDoNotTrack);

            addSectionHeader("Network & Data");
            String dohSub = pref.isDohEnabled() ? DnsOverHttpsResolver.getProviderName(pref.getDohProvider()) : "Disabled";
            addNavRow(R.drawable.ic_lock, "DNS-over-HTTPS (DoH)", dohSub, true, () ->
                    host().openScreen(new DohSelectionFragment(), "DNS-over-HTTPS"));

            addNavRow(R.drawable.ic_lock, "Site Settings", "Permissions, cookies, storage", true, () ->
                    host().openScreen(new SiteSettingsFragment(), "Site Settings"));

            addNavRow(R.drawable.ic_delete, "Clear Browsing Data", "Clear history, cookies, cache, storage", true, () ->
                    startActivity(new Intent(requireContext(), HistoryActivity.class)));
        }

        @Override public void onResume() { super.onResume(); refresh(); }
    }

    public static class DohSelectionFragment extends BaseSettingsFragment {
        @Override protected void buildItems() {
            int cur = !pref.isDohEnabled() ? 0 : pref.getDohProvider() + 1;
            String[] names = {"Disabled", DnsOverHttpsResolver.getProviderName(0),
                    DnsOverHttpsResolver.getProviderName(1), DnsOverHttpsResolver.getProviderName(2)};
            for (int i = 0; i < names.length; i++) {
                final int idx = i;
                addRadioRow(names[i], null, cur == i, () -> {
                    if (idx == 0) pref.setDohEnabled(false);
                    else { pref.setDohEnabled(true); pref.setDohProvider(idx - 1); }
                    getParentFragmentManager().popBackStack();
                });
            }
        }
    }

    // ==================== 7. Site Settings (Chrome/Brave Hierarchy) ====================

    public static class SiteSettingsFragment extends BaseSettingsFragment {
        @Override
        protected void buildItems() {
            addSectionHeader("Permissions");
            addNavRow(R.drawable.ic_lock, "Location", pref.isLocationEnabled() ? "Ask first" : "Blocked", true, () ->
                    host().openScreen(SitePermissionDetailFragment.newInstance("geolocation", "Location"), "Location"));
            addNavRow(R.drawable.ic_lock, "Camera", "Ask before allowing sites to use camera", true, () ->
                    host().openScreen(SitePermissionDetailFragment.newInstance("camera", "Camera"), "Camera"));
            addNavRow(R.drawable.ic_mic, "Microphone", "Ask before allowing sites to use microphone", true, () ->
                    host().openScreen(SitePermissionDetailFragment.newInstance("microphone", "Microphone"), "Microphone"));
            addNavRow(R.drawable.ic_browser, "Notifications", "Sites can ask to send notifications", true, () ->
                    host().openScreen(SitePermissionDetailFragment.newInstance("notifications", "Notifications"), "Notifications"));
            addNavRow(R.drawable.ic_settings, "JavaScript", pref.isJavaScriptEnabled() ? "Allowed" : "Blocked", true, () ->
                    host().openScreen(SitePermissionDetailFragment.newInstance("javascript", "JavaScript"), "JavaScript"));
            addNavRow(R.drawable.ic_browser, "Pop-ups and redirects", pref.isBlockPopups() ? "Blocked" : "Allowed", true, () ->
                    host().openScreen(SitePermissionDetailFragment.newInstance("popups", "Pop-ups and redirects"), "Pop-ups and redirects"));
            addNavRow(R.drawable.ic_refresh, "Background sync", "Allow recently closed sites to finish tasks", true, () ->
                    host().openScreen(SitePermissionDetailFragment.newInstance("background_sync", "Background sync"), "Background sync"));
            addNavRow(R.drawable.ic_download, "Automatic downloads", "Manage site download permissions", true, () ->
                    host().openScreen(SitePermissionDetailFragment.newInstance("downloads", "Automatic downloads"), "Automatic downloads"));

            addSectionHeader("Storage");
            String[] cookieOpts = {"Allow All Cookies", "Block Third-Party Cookies", "Block All Cookies"};
            int cIdx = Math.max(0, Math.min(2, pref.getCookiePolicy()));
            addNavRow(R.drawable.ic_lock, "Cookies", cookieOpts[cIdx], true, () ->
                    host().openScreen(new CookieSelectionFragment(), "Cookies"));

            addNavRow(R.drawable.ic_delete, "Cached Images & Files", "Free up cached web storage", true, () ->
                    host().openScreen(StorageDetailFragment.newInstance("cache", "Cached Images & Files"), "Cache"));

            addNavRow(R.drawable.ic_delete, "Site Data", "Clear cookies, web storage, and permissions", true, () ->
                    host().openScreen(StorageDetailFragment.newInstance("site_data", "Site Data"), "Site Data"));
        }

        @Override public void onResume() { super.onResume(); refresh(); }
    }

    public static class SitePermissionDetailFragment extends BaseSettingsFragment {
        private static final String ARG_KEY = "key";
        private static final String ARG_TITLE = "title";

        public static SitePermissionDetailFragment newInstance(String key, String title) {
            SitePermissionDetailFragment f = new SitePermissionDetailFragment();
            Bundle b = new Bundle();
            b.putString(ARG_KEY, key);
            b.putString(ARG_TITLE, title);
            f.setArguments(b);
            return f;
        }

        @Override
        protected void buildItems() {
            String key = getArguments() != null ? getArguments().getString(ARG_KEY, "") : "";
            String title = getArguments() != null ? getArguments().getString(ARG_TITLE, "") : "";

            if ("geolocation".equals(key)) {
                addSwitchRow(R.drawable.ic_lock, title, "Ask before allowing sites to know your location",
                        pref.isLocationEnabled(), pref::setLocationEnabled);
            } else if ("javascript".equals(key)) {
                addSwitchRow(R.drawable.ic_settings, title, "Allow sites to run JavaScript",
                        pref.isJavaScriptEnabled(), pref::setJavaScriptEnabled);
            } else if ("popups".equals(key)) {
                addSwitchRow(R.drawable.ic_browser, "Block Pop-ups and Redirects", "Recommended for security",
                        pref.isBlockPopups(), pref::setBlockPopups);
            } else if ("downloads".equals(key)) {
                addSwitchRow(R.drawable.ic_download, "Ask before downloading", "Confirm file downloads",
                        pref.isAskBeforeDownload(), pref::setAskBeforeDownload);
            } else {
                addSectionHeader("Site Grants");
                addNavRow(R.drawable.ic_delete, "Reset " + title + " Decisions",
                        "Clear all remembered site allow/block choices", false, () -> {
                    new SitePermissionManager(requireContext()).clearAllPermissions();
                    Toast.makeText(requireContext(), title + " permissions reset", Toast.LENGTH_SHORT).show();
                });
            }
        }
    }

    public static class CookieSelectionFragment extends BaseSettingsFragment {
        @Override protected void buildItems() {
            int cur = Math.max(0, Math.min(2, pref.getCookiePolicy()));
            addRadioRow("Allow All Cookies", "Sites can use cookies to remember sign-in", cur == 0, () -> {
                pref.setCookiePolicy(0);
                getParentFragmentManager().popBackStack();
            });
            addRadioRow("Block Third-Party Cookies", "Recommended privacy balance", cur == 1, () -> {
                pref.setCookiePolicy(1);
                getParentFragmentManager().popBackStack();
            });
            addRadioRow("Block All Cookies", "May break sign-in on many websites", cur == 2, () -> {
                pref.setCookiePolicy(2);
                getParentFragmentManager().popBackStack();
            });
        }
    }

    public static class StorageDetailFragment extends BaseSettingsFragment {
        private static final String ARG_MODE = "mode";
        private static final String ARG_TITLE = "title";

        public static StorageDetailFragment newInstance(String mode, String title) {
            StorageDetailFragment f = new StorageDetailFragment();
            Bundle b = new Bundle();
            b.putString(ARG_MODE, mode);
            b.putString(ARG_TITLE, title);
            f.setArguments(b);
            return f;
        }

        @Override
        protected void buildItems() {
            String mode = getArguments() != null ? getArguments().getString(ARG_MODE, "cache") : "cache";
            if ("cache".equals(mode)) {
                addNavRow(R.drawable.ic_delete, "Clear Cached Images & Files",
                        "Frees storage without signing you out of websites", false, () -> {
                    try {
                        WebView tmp = new WebView(requireContext());
                        tmp.clearCache(true);
                        tmp.destroy();
                        Toast.makeText(requireContext(), R.string.cache_cleared, Toast.LENGTH_SHORT).show();
                    } catch (Exception ignored) {}
                });
            } else {
                addNavRow(R.drawable.ic_delete, "Clear All Site Data",
                        "Removes all cookies, local storage, and site permissions", false, () -> {
                    CookieManager.getInstance().removeAllCookies(null);
                    CookieManager.getInstance().flush();
                    WebStorage.getInstance().deleteAllData();
                    new SitePermissionManager(requireContext()).clearAllPermissions();
                    Toast.makeText(requireContext(), "All site data cleared", Toast.LENGTH_SHORT).show();
                });
            }
        }
    }

    // ==================== 8. Downloads, Accessibility, Advanced ====================

    public static class DownloadsFragment extends BaseSettingsFragment {
        @Override
        protected void buildItems() {
            addNavRow(R.drawable.ic_download, "Downloads Manager", "View active and completed downloads", true, () ->
                    startActivity(new Intent(requireContext(), DownloadsActivity.class)));

            addNavRow(R.drawable.ic_settings, "Save Location", pref.getDownloadPath(), true, () ->
                    host().openScreen(new DownloadLocationFragment(), "Save Location"));

            addSwitchRow(R.drawable.ic_download, "Download Notifications", "Show progress and completion alerts",
                    pref.isDownloadNotifications(), pref::setDownloadNotifications);
        }

        @Override public void onResume() { super.onResume(); refresh(); }
    }

    public static class DownloadLocationFragment extends BaseSettingsFragment {
        @Override protected void buildItems() {
            String[] dirs = {"Downloads", "Documents", "Pictures"};
            String cur = pref.getDownloadPath();
            for (String d : dirs) {
                addRadioRow(d, null, d.equalsIgnoreCase(cur), () -> {
                    pref.setDownloadPath(d);
                    getParentFragmentManager().popBackStack();
                });
            }
        }
    }

    public static class AccessibilityFragment extends BaseSettingsFragment {
        @Override
        protected void buildItems() {
            addNavRow(R.drawable.ic_settings, "Default Page Zoom", pref.getPageZoomPercent() + "%", true, () ->
                    host().openScreen(new PageZoomSelectionFragment(), "Default Page Zoom"));
            addSwitchRow(R.drawable.ic_settings, "Force Enable Zoom", "Override website zoom restrictions",
                    pref.isForceEnableZoom(), pref::setForceEnableZoom);
            addSwitchRow(R.drawable.ic_browser, "High Contrast Mode", "Increase webpage contrast",
                    pref.isHighContrastMode(), pref::setHighContrastMode);
        }

        @Override public void onResume() { super.onResume(); refresh(); }
    }

    public static class PageZoomSelectionFragment extends BaseSettingsFragment {
        @Override protected void buildItems() {
            int[] vals = {75, 90, 100, 115, 125, 150, 175};
            int cur = pref.getPageZoomPercent();
            for (int z : vals) {
                addRadioRow(z + "%", z == 100 ? "Default" : null, cur == z, () -> {
                    pref.setPageZoomPercent(z);
                    getParentFragmentManager().popBackStack();
                });
            }
        }
    }

    public static class AdvancedFragment extends BaseSettingsFragment {
        private static final String[] UAS = {"Android Mobile", "Desktop", "Tablet", "Custom"};

        @Override
        protected void buildItems() {
            addSwitchRow(R.drawable.ic_refresh, "Pull-to-Refresh", "Swipe down at top of page to reload",
                    pref.isPullToRefresh(), pref::setPullToRefresh);
            addSwitchRow(R.drawable.ic_browser, "Load Images", "Display images on webpages",
                    pref.isShowImages(), pref::setShowImages);
            addSwitchRow(R.drawable.ic_settings, "Data Saver", "Prefer cached pages and reduce image usage",
                    pref.isDataSaverMode(), pref::setDataSaverMode);
            addSwitchRow(R.drawable.ic_settings, "Hardware Acceleration", "Use GPU rendering for smooth scrolling",
                    pref.isHardwareAccelEnabled(), pref::setHardwareAccelEnabled);

            int uaIdx = Math.max(0, Math.min(3, pref.getUserAgentIndex()));
            addNavRow(R.drawable.ic_desktop, "Default User Agent", UAS[uaIdx], true, () ->
                    host().openScreen(new UserAgentSelectionFragment(), "User Agent"));

            addNavRow(R.drawable.ic_settings, "Developer Flags", "Experimental WebView & browser flags", true, () ->
                    startActivity(new Intent(requireContext(), FlagsActivity.class)));
        }

        @Override public void onResume() { super.onResume(); refresh(); }
    }

    public static class UserAgentSelectionFragment extends BaseSettingsFragment {
        private static final String[] UAS = {"Android Mobile", "Desktop", "Tablet", "Custom"};

        @Override protected void buildItems() {
            int cur = Math.max(0, Math.min(3, pref.getUserAgentIndex()));
            for (int i = 0; i < UAS.length; i++) {
                final int idx = i;
                addRadioRow(UAS[i], null, cur == i, () -> {
                    pref.setUserAgentIndex(idx);
                    getParentFragmentManager().popBackStack();
                });
            }
        }
    }
}
