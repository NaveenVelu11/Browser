package com.naveen.browser.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

import androidx.appcompat.app.AppCompatDelegate;

import java.util.HashSet;
import java.util.Set;

/**
 * Central preference store for DeerOne Browser.
 * Holds all General, Privacy, Security, Accessibility, Download, Appearance,
 * Search, and Developer/Experimental flag settings.
 */
public class PreferenceManager {
    private static final String PREF_NAME = "browser_preferences";
    private static final String TAG = "PreferenceManager";

    // --- General & Startup ---
    private static final String KEY_HOMEPAGE          = "homepage_url";
    private static final String KEY_STARTUP_MODE      = "startup_mode"; // 0=Restore, 1=NewTab, 2=Homepage
    private static final String KEY_SEARCH_ENGINE     = "search_engine";
    private static final String KEY_CUSTOM_SEARCH_NAME= "custom_search_name";
    private static final String KEY_CUSTOM_SEARCH_URL = "custom_search_url";
    private static final String KEY_USER_AGENT        = "user_agent_index";
    private static final String KEY_CUSTOM_USER_AGENT = "custom_user_agent";
    private static final String KEY_THEME_MODE        = "theme_mode"; // 0=System, 1=Light, 2=Dark
    private static final String KEY_DYNAMIC_COLORS    = "dynamic_colors";
    private static final String KEY_TEXT_SIZE         = "text_size_index";
    private static final String KEY_PAGE_ZOOM         = "page_zoom_percent";
    private static final String KEY_FORCE_ZOOM        = "force_enable_zoom";
    private static final String KEY_HIGH_CONTRAST     = "high_contrast_mode";
    private static final String KEY_SHOW_IMAGES       = "show_images";
    private static final String KEY_OPEN_LINKS_NEW_TAB= "open_links_new_tab";
    private static final String KEY_PULL_REFRESH      = "pull_to_refresh";
    private static final String KEY_HEADER_HIDDEN_MANUAL = "header_hidden_manual";
    private static final String KEY_LANGUAGE          = "app_language";

    // --- Privacy & Security ---
    private static final String KEY_AD_BLOCK          = "ad_block_enabled";
    private static final String KEY_TRACKER_BLOCK     = "tracker_block_enabled";
    private static final String KEY_FINGERPRINT_PROT  = "fingerprinting_protection";
    private static final String KEY_HTTPS_ONLY        = "https_only_enabled";
    private static final String KEY_STRICT_SSL        = "strict_ssl_enabled";
    private static final String KEY_DO_NOT_TRACK      = "do_not_track";
    private static final String KEY_SAFE_BROWSING     = "safe_browsing";
    private static final String KEY_BLOCK_POPUPS      = "block_popups";
    private static final String KEY_COOKIE_POLICY     = "cookie_policy"; // 0=Allow all, 1=Block 3P, 2=Block all
    private static final String KEY_DOH_ENABLED       = "doh_enabled";
    private static final String KEY_DOH_PROVIDER      = "doh_provider"; // 0=Cloudflare, 1=Google, 2=Quad9
    private static final String KEY_BIOMETRIC_PASS    = "biometric_passwords";

    // --- Browsing ---
    private static final String KEY_DESKTOP_MODE      = "desktop_mode";
    private static final String KEY_SESSION_RESTORE   = "session_restore_enabled";
    private static final String KEY_AUTOFILL          = "autofill_enabled";
    private static final String KEY_SAVE_PASSWORDS    = "save_passwords_enabled";
    private static final String KEY_JAVASCRIPT        = "javascript_enabled";
    private static final String KEY_LOCATION          = "location_enabled";
    private static final String KEY_MEDIA_AUTOPLAY    = "media_autoplay";
    private static final String KEY_READER_FONT_SIZE  = "reader_font_size";
    private static final String KEY_READER_THEME      = "reader_theme"; // 0=Light, 1=Sepia, 2=Dark

    // --- Performance ---
    private static final String KEY_DATA_SAVER        = "data_saver_mode";
    private static final String KEY_PRELOAD_PAGES     = "preload_pages";
    private static final String KEY_HARDWARE_ACCEL    = "hardware_accel";
    private static final String KEY_TAB_SUSPENSION    = "background_tab_suspension";

    // --- Downloads ---
    private static final String KEY_DOWNLOAD_PATH     = "download_path";
    private static final String KEY_DOWNLOAD_NOTIFY   = "download_notifications";
    private static final String KEY_ASK_BEFORE_DL     = "ask_before_download";

    // --- Appearance ---
    private static final String KEY_SHOW_TAB_COUNT    = "show_tab_count";
    private static final String KEY_SHOW_URL_SCHEME   = "show_url_scheme";
    private static final String KEY_TOOLBAR_POSITION  = "toolbar_position"; // 0=Top, 1=Bottom
    private static final String KEY_TAB_VIEW_MODE     = "tab_view_mode"; // 0=Grid, 1=List

    // --- Developer & Experimental Flags ---
    private static final String KEY_WEBVIEW_DEBUG     = "webview_remote_debugging";
    private static final String KEY_FLAG_DARK_WEB     = "flag_force_dark_web";
    private static final String KEY_FLAG_PIP_AUTO     = "flag_pip_auto";

    // --- Session & Stats ---
    private static final String KEY_SAVED_SESSIONS    = "saved_sessions_urls";
    private static final String KEY_ACTIVE_TAB_INDEX  = "active_tab_index";
    private static final String KEY_FIRST_LAUNCH      = "first_launch";
    private static final String KEY_LIFETIME_BLOCKED  = "lifetime_blocked_ads";
    private static final String KEY_LIFETIME_SAVED_MB = "lifetime_saved_mb";
    private static final String KEY_TOTAL_TABS_OPENED = "total_tabs_opened";
    private static final String KEY_BACKGROUND_VIDEO  = "background_video_enabled";
    private static final String KEY_LANDING_PAGE_MODE = "landing_page_mode";
    private static final String KEY_DISABLED_SHIELD_DOMAINS = "disabled_shield_domains";
    private static final String KEY_LIFETIME_TRACKERS_BLOCKED = "lifetime_trackers_blocked";

    public static final String DEFAULT_HOMEPAGE = "about:blank";

    private final SharedPreferences prefs;

    public PreferenceManager(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    // ==================== GENERAL & STARTUP ====================
    public String getHomepage() { return prefs.getString(KEY_HOMEPAGE, DEFAULT_HOMEPAGE); }
    public void setHomepage(String h) { prefs.edit().putString(KEY_HOMEPAGE, h).apply(); }

    public int getStartupMode() { return prefs.getInt(KEY_STARTUP_MODE, 0); }
    public void setStartupMode(int mode) { prefs.edit().putInt(KEY_STARTUP_MODE, mode).apply(); }

    public int getSearchEngineIndex() { return prefs.getInt(KEY_SEARCH_ENGINE, 0); }
    public void setSearchEngineIndex(int i) { prefs.edit().putInt(KEY_SEARCH_ENGINE, i).apply(); }

    public String getCustomSearchName() { return prefs.getString(KEY_CUSTOM_SEARCH_NAME, "Custom"); }
    public void setCustomSearchName(String name) { prefs.edit().putString(KEY_CUSTOM_SEARCH_NAME, name).apply(); }

    public String getCustomSearchUrl() { return prefs.getString(KEY_CUSTOM_SEARCH_URL, ""); }
    public void setCustomSearchUrl(String url) { prefs.edit().putString(KEY_CUSTOM_SEARCH_URL, url).apply(); }

    public int getUserAgentIndex() { return prefs.getInt(KEY_USER_AGENT, 0); }
    public void setUserAgentIndex(int i) { prefs.edit().putInt(KEY_USER_AGENT, i).apply(); }

    public String getCustomUserAgent() { return prefs.getString(KEY_CUSTOM_USER_AGENT, ""); }
    public void setCustomUserAgent(String ua) { prefs.edit().putString(KEY_CUSTOM_USER_AGENT, ua).apply(); }

    public int getTextSizeIndex() { return prefs.getInt(KEY_TEXT_SIZE, 1); }
    public void setTextSizeIndex(int i) {
        prefs.edit().putInt(KEY_TEXT_SIZE, i).apply();
        int zoom = 100;
        if (i == 0) zoom = 85;
        else if (i == 2) zoom = 125;
        else if (i == 3) zoom = 150;
        setPageZoomPercent(zoom);
    }

    public int getPageZoomPercent() { return prefs.getInt(KEY_PAGE_ZOOM, 100); }
    public void setPageZoomPercent(int zoom) {
        int clamped = Math.max(50, Math.min(200, zoom));
        prefs.edit().putInt(KEY_PAGE_ZOOM, clamped).apply();
    }

    public int getTextZoomPercent() { return getPageZoomPercent(); }

    public boolean isForceEnableZoom() { return prefs.getBoolean(KEY_FORCE_ZOOM, false); }
    public void setForceEnableZoom(boolean b) { prefs.edit().putBoolean(KEY_FORCE_ZOOM, b).apply(); }

    public boolean isHighContrastMode() { return prefs.getBoolean(KEY_HIGH_CONTRAST, false); }
    public void setHighContrastMode(boolean b) { prefs.edit().putBoolean(KEY_HIGH_CONTRAST, b).apply(); }

    public boolean isShowImages() { return prefs.getBoolean(KEY_SHOW_IMAGES, true); }
    public void setShowImages(boolean b) { prefs.edit().putBoolean(KEY_SHOW_IMAGES, b).apply(); }

    public boolean isOpenLinksNewTab() { return prefs.getBoolean(KEY_OPEN_LINKS_NEW_TAB, false); }
    public void setOpenLinksNewTab(boolean b) { prefs.edit().putBoolean(KEY_OPEN_LINKS_NEW_TAB, b).apply(); }

    public boolean isPullToRefresh() { return prefs.getBoolean(KEY_PULL_REFRESH, true); }
    public void setPullToRefresh(boolean b) { prefs.edit().putBoolean(KEY_PULL_REFRESH, b).apply(); }

    public String getLanguage() { return prefs.getString(KEY_LANGUAGE, "System Default"); }
    public void setLanguage(String lang) { prefs.edit().putString(KEY_LANGUAGE, lang).apply(); }

    // ==================== THEME ====================
    /** @return 0 = Follow System, 1 = Light, 2 = Dark */
    public int getThemeMode() { return prefs.getInt(KEY_THEME_MODE, 0); }

    public void setThemeMode(int m) {
        prefs.edit().putInt(KEY_THEME_MODE, m).apply();
        applyTheme();
    }

    public void applyTheme() {
        try {
            int mode = getThemeMode();
            int targetNightMode;
            if (mode == 2) {
                targetNightMode = AppCompatDelegate.MODE_NIGHT_YES;
            } else if (mode == 1) {
                targetNightMode = AppCompatDelegate.MODE_NIGHT_NO;
            } else {
                targetNightMode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
                        ? AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                        : AppCompatDelegate.MODE_NIGHT_AUTO_BATTERY;
            }
            if (AppCompatDelegate.getDefaultNightMode() != targetNightMode) {
                AppCompatDelegate.setDefaultNightMode(targetNightMode);
            }
        } catch (Exception e) {
            Log.w(TAG, "Error applying theme", e);
        }
    }

    public boolean isDynamicColorsEnabled() { return prefs.getBoolean(KEY_DYNAMIC_COLORS, true); }
    public void setDynamicColorsEnabled(boolean b) { prefs.edit().putBoolean(KEY_DYNAMIC_COLORS, b).apply(); }

    public boolean isNightMode() { return getThemeMode() == 2; }
    public void setNightMode(boolean b) { setThemeMode(b ? 2 : 1); }

    // ==================== PRIVACY & SECURITY ====================
    public boolean isAdBlockEnabled() { return prefs.getBoolean(KEY_AD_BLOCK, true); }
    public void setAdBlockEnabled(boolean b) { prefs.edit().putBoolean(KEY_AD_BLOCK, b).apply(); }

    public boolean isTrackerBlockEnabled() { return prefs.getBoolean(KEY_TRACKER_BLOCK, true); }
    public void setTrackerBlockEnabled(boolean b) { prefs.edit().putBoolean(KEY_TRACKER_BLOCK, b).apply(); }

    public boolean isFingerprintingProtectionEnabled() { return prefs.getBoolean(KEY_FINGERPRINT_PROT, true); }
    public void setFingerprintingProtectionEnabled(boolean b) { prefs.edit().putBoolean(KEY_FINGERPRINT_PROT, b).apply(); }

    public boolean isHttpsOnlyEnabled() { return prefs.getBoolean(KEY_HTTPS_ONLY, true); }
    public void setHttpsOnlyEnabled(boolean b) { prefs.edit().putBoolean(KEY_HTTPS_ONLY, b).apply(); }

    public boolean isStrictSslEnabled() { return prefs.getBoolean(KEY_STRICT_SSL, false); }
    public void setStrictSslEnabled(boolean b) { prefs.edit().putBoolean(KEY_STRICT_SSL, b).apply(); }

    public boolean isDoNotTrack() { return prefs.getBoolean(KEY_DO_NOT_TRACK, true); }
    public void setDoNotTrack(boolean b) { prefs.edit().putBoolean(KEY_DO_NOT_TRACK, b).apply(); }

    public boolean isSafeBrowsingEnabled() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            return prefs.getBoolean(KEY_SAFE_BROWSING, true);
        }
        return false;
    }
    public void setSafeBrowsingEnabled(boolean b) { prefs.edit().putBoolean(KEY_SAFE_BROWSING, b).apply(); }

    public boolean isBlockPopups() { return prefs.getBoolean(KEY_BLOCK_POPUPS, true); }
    public void setBlockPopups(boolean b) { prefs.edit().putBoolean(KEY_BLOCK_POPUPS, b).apply(); }

    /** @return 0 = Allow all, 1 = Block third-party, 2 = Block all */
    public int getCookiePolicy() { return prefs.getInt(KEY_COOKIE_POLICY, 1); }
    public void setCookiePolicy(int p) { prefs.edit().putInt(KEY_COOKIE_POLICY, p).apply(); }

    public boolean isDohEnabled() { return prefs.getBoolean(KEY_DOH_ENABLED, false); }
    public void setDohEnabled(boolean b) { prefs.edit().putBoolean(KEY_DOH_ENABLED, b).apply(); }

    /** @return 0 = Cloudflare, 1 = Google, 2 = Quad9 */
    public int getDohProvider() { return prefs.getInt(KEY_DOH_PROVIDER, 0); }
    public void setDohProvider(int p) { prefs.edit().putInt(KEY_DOH_PROVIDER, p).apply(); }

    public boolean isBiometricPasswordsEnabled() { return prefs.getBoolean(KEY_BIOMETRIC_PASS, true); }
    public void setBiometricPasswordsEnabled(boolean b) { prefs.edit().putBoolean(KEY_BIOMETRIC_PASS, b).apply(); }

    // ==================== BROWSING & READER ====================
    public boolean isDesktopMode() { return prefs.getBoolean(KEY_DESKTOP_MODE, false); }
    public void setDesktopMode(boolean b) { prefs.edit().putBoolean(KEY_DESKTOP_MODE, b).apply(); }

    public boolean isSessionRestoreEnabled() { return prefs.getBoolean(KEY_SESSION_RESTORE, true); }
    public void setSessionRestoreEnabled(boolean b) { prefs.edit().putBoolean(KEY_SESSION_RESTORE, b).apply(); }

    public boolean isAutofillEnabled() { return prefs.getBoolean(KEY_AUTOFILL, true); }
    public void setAutofillEnabled(boolean b) { prefs.edit().putBoolean(KEY_AUTOFILL, b).apply(); }

    public boolean isSavePasswordsEnabled() { return prefs.getBoolean(KEY_SAVE_PASSWORDS, true); }
    public void setSavePasswordsEnabled(boolean b) { prefs.edit().putBoolean(KEY_SAVE_PASSWORDS, b).apply(); }

    public boolean isJavaScriptEnabled() { return prefs.getBoolean(KEY_JAVASCRIPT, true); }
    public void setJavaScriptEnabled(boolean b) { prefs.edit().putBoolean(KEY_JAVASCRIPT, b).apply(); }

    public boolean isLocationEnabled() { return prefs.getBoolean(KEY_LOCATION, true); }
    public void setLocationEnabled(boolean b) { prefs.edit().putBoolean(KEY_LOCATION, b).apply(); }

    public boolean isMediaAutoplay() { return prefs.getBoolean(KEY_MEDIA_AUTOPLAY, false); }
    public void setMediaAutoplay(boolean b) { prefs.edit().putBoolean(KEY_MEDIA_AUTOPLAY, b).apply(); }

    public int getReaderFontSize() { return prefs.getInt(KEY_READER_FONT_SIZE, 18); }
    public void setReaderFontSize(int sp) { prefs.edit().putInt(KEY_READER_FONT_SIZE, sp).apply(); }

    /** @return 0 = Light, 1 = Sepia, 2 = Dark */
    public int getReaderTheme() { return prefs.getInt(KEY_READER_THEME, 0); }
    public void setReaderTheme(int t) { prefs.edit().putInt(KEY_READER_THEME, t).apply(); }

    // ==================== PERFORMANCE ====================
    public boolean isDataSaverMode() { return prefs.getBoolean(KEY_DATA_SAVER, false); }
    public void setDataSaverMode(boolean b) { prefs.edit().putBoolean(KEY_DATA_SAVER, b).apply(); }

    public boolean isPreloadPages() { return prefs.getBoolean(KEY_PRELOAD_PAGES, false); }
    public void setPreloadPages(boolean b) { prefs.edit().putBoolean(KEY_PRELOAD_PAGES, b).apply(); }

    public boolean isHardwareAccelEnabled() { return prefs.getBoolean(KEY_HARDWARE_ACCEL, true); }
    public void setHardwareAccelEnabled(boolean b) { prefs.edit().putBoolean(KEY_HARDWARE_ACCEL, b).apply(); }

    public boolean isTabSuspensionEnabled() { return prefs.getBoolean(KEY_TAB_SUSPENSION, true); }
    public void setTabSuspensionEnabled(boolean b) { prefs.edit().putBoolean(KEY_TAB_SUSPENSION, b).apply(); }

    // ==================== DOWNLOADS ====================
    public String getDownloadPath() { return prefs.getString(KEY_DOWNLOAD_PATH, "Downloads"); }
    public void setDownloadPath(String path) { prefs.edit().putString(KEY_DOWNLOAD_PATH, path).apply(); }

    public boolean isAskBeforeDownload() { return prefs.getBoolean(KEY_ASK_BEFORE_DL, false); }
    public void setAskBeforeDownload(boolean b) { prefs.edit().putBoolean(KEY_ASK_BEFORE_DL, b).apply(); }

    public boolean isDownloadNotifications() { return prefs.getBoolean(KEY_DOWNLOAD_NOTIFY, true); }
    public void setDownloadNotifications(boolean b) { prefs.edit().putBoolean(KEY_DOWNLOAD_NOTIFY, b).apply(); }

    // ==================== APPEARANCE ====================
    public boolean isShowTabCount() { return prefs.getBoolean(KEY_SHOW_TAB_COUNT, true); }
    public void setShowTabCount(boolean b) { prefs.edit().putBoolean(KEY_SHOW_TAB_COUNT, b).apply(); }

    public boolean isShowUrlScheme() { return prefs.getBoolean(KEY_SHOW_URL_SCHEME, false); }
    public void setShowUrlScheme(boolean b) { prefs.edit().putBoolean(KEY_SHOW_URL_SCHEME, b).apply(); }

    /** @return 0 = Top, 1 = Bottom */
    public int getToolbarPosition() { return prefs.getInt(KEY_TOOLBAR_POSITION, 0); }
    public void setToolbarPosition(int pos) { prefs.edit().putInt(KEY_TOOLBAR_POSITION, pos).apply(); }

    /** @return 0 = Grid, 1 = List */
    public int getTabViewMode() { return prefs.getInt(KEY_TAB_VIEW_MODE, 0); }
    public void setTabViewMode(int mode) { prefs.edit().putInt(KEY_TAB_VIEW_MODE, mode).apply(); }

    // ==================== DEVELOPER & FLAGS ====================
    public boolean isWebViewDebuggingEnabled() { return prefs.getBoolean(KEY_WEBVIEW_DEBUG, false); }
    public void setWebViewDebuggingEnabled(boolean b) { prefs.edit().putBoolean(KEY_WEBVIEW_DEBUG, b).apply(); }

    public boolean isForceDarkWebEnabled() { return prefs.getBoolean(KEY_FLAG_DARK_WEB, true); }
    public void setForceDarkWebEnabled(boolean b) { prefs.edit().putBoolean(KEY_FLAG_DARK_WEB, b).apply(); }

    public boolean isAutoPipEnabled() { return prefs.getBoolean(KEY_FLAG_PIP_AUTO, true); }
    public void setAutoPipEnabled(boolean b) { prefs.edit().putBoolean(KEY_FLAG_PIP_AUTO, b).apply(); }

    // ==================== SESSION & STATS ====================
    public String getSavedSessions() { return prefs.getString(KEY_SAVED_SESSIONS, ""); }
    public void setSavedSessions(String s) { prefs.edit().putString(KEY_SAVED_SESSIONS, s).apply(); }

    public int getActiveTabIndex() { return prefs.getInt(KEY_ACTIVE_TAB_INDEX, 0); }
    public void setActiveTabIndex(int idx) { prefs.edit().putInt(KEY_ACTIVE_TAB_INDEX, idx).apply(); }

    public boolean isFirstLaunch() { return prefs.getBoolean(KEY_FIRST_LAUNCH, true); }
    public void setFirstLaunch(boolean b) { prefs.edit().putBoolean(KEY_FIRST_LAUNCH, b).apply(); }

    public int getLifetimeBlockedAds() { return prefs.getInt(KEY_LIFETIME_BLOCKED, 0); }
    public void incrementLifetimeBlockedAds(int n) {
        prefs.edit().putInt(KEY_LIFETIME_BLOCKED, getLifetimeBlockedAds() + n).apply();
    }

    public int getLifetimeSavedMb() { return prefs.getInt(KEY_LIFETIME_SAVED_MB, 0); }
    public void addLifetimeSavedMb(int mb) {
        prefs.edit().putInt(KEY_LIFETIME_SAVED_MB, getLifetimeSavedMb() + mb).apply();
    }

    public int getTotalTabsOpened() { return prefs.getInt(KEY_TOTAL_TABS_OPENED, 0); }
    public void incrementTabsOpened() {
        prefs.edit().putInt(KEY_TOTAL_TABS_OPENED, getTotalTabsOpened() + 1).apply();
    }

    public void clearAllData() {
        prefs.edit().remove(KEY_SAVED_SESSIONS).remove(KEY_ACTIVE_TAB_INDEX).apply();
    }

    public boolean isHeaderHiddenManual() { return prefs.getBoolean(KEY_HEADER_HIDDEN_MANUAL, false); }
    public void setHeaderHiddenManual(boolean b) { prefs.edit().putBoolean(KEY_HEADER_HIDDEN_MANUAL, b).apply(); }

    public boolean isBackgroundVideoEnabled() { return prefs.getBoolean(KEY_BACKGROUND_VIDEO, true); }
    public void setBackgroundVideoEnabled(boolean b) { prefs.edit().putBoolean(KEY_BACKGROUND_VIDEO, b).apply(); }

    public int getLandingPageMode() { return prefs.getInt(KEY_LANDING_PAGE_MODE, 0); }
    public void setLandingPageMode(int mode) { prefs.edit().putInt(KEY_LANDING_PAGE_MODE, mode).apply(); }

    public String getLandingPageUrl() {
        int mode = getLandingPageMode();
        if (mode == 1) return "https://www.google.com";
        if (mode == 2) return getHomepage();
        return "about:blank";
    }

    public int getLifetimeBlockedTrackers() { return prefs.getInt(KEY_LIFETIME_TRACKERS_BLOCKED, 0); }
    public void incrementLifetimeBlockedTrackers(int n) {
        prefs.edit().putInt(KEY_LIFETIME_TRACKERS_BLOCKED, getLifetimeBlockedTrackers() + n).apply();
    }

    public boolean isSiteShieldsDisabled(String host) {
        if (host == null || host.isEmpty()) return false;
        String cleanHost = host.toLowerCase().replace("www.", "");
        Set<String> set = prefs.getStringSet(KEY_DISABLED_SHIELD_DOMAINS, new HashSet<>());
        return set.contains(cleanHost);
    }

    public void setSiteShieldsDisabled(String host, boolean disabled) {
        if (host == null || host.isEmpty()) return;
        String cleanHost = host.toLowerCase().replace("www.", "");
        Set<String> set = new HashSet<>(prefs.getStringSet(KEY_DISABLED_SHIELD_DOMAINS, new HashSet<>()));
        if (disabled) {
            set.add(cleanHost);
        } else {
            set.remove(cleanHost);
        }
        prefs.edit().putStringSet(KEY_DISABLED_SHIELD_DOMAINS, set).apply();
    }
}
