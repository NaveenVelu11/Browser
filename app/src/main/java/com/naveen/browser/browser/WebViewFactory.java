package com.naveen.browser.browser;

import android.annotation.SuppressLint;
import android.content.Context;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.FrameLayout;

import androidx.webkit.ServiceWorkerClientCompat;
import androidx.webkit.ServiceWorkerControllerCompat;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import com.naveen.browser.utils.AdBlocker;
import com.naveen.browser.utils.NestedWebView;
import com.naveen.browser.utils.PreferenceManager;
import com.naveen.browser.utils.WebUtils;

/**
 * Configures {@link WebView} instances with modern AndroidX WebKit features,
 * Android 6.0 (API 23) – Android 15 (API 35) compatibility, Safe Browsing,
 * Service Worker ad-blocking, and proper Incognito isolation.
 */
public final class WebViewFactory {

    private static boolean serviceWorkerConfigured = false;
    private static boolean safeBrowsingStarted = false;

    private WebViewFactory() {}

    /**
     * Creates and configures a {@link NestedWebView} respecting all user preferences
     * and Android API level capabilities.
     */
    @SuppressLint({"SetJavaScriptEnabled"})
    public static NestedWebView createWebView(Context context, PreferenceManager pref,
                                              boolean isIncognito, boolean isDesktop) {
        NestedWebView webView = new NestedWebView(context);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        webView.setLayerType(pref.isHardwareAccelEnabled() ? View.LAYER_TYPE_NONE : View.LAYER_TYPE_SOFTWARE, null);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
            WebView.setWebContentsDebuggingEnabled(pref.isWebViewDebuggingEnabled());
        }

        initGlobalWebKitFeatures(context, pref);

        WebSettings settings = webView.getSettings();
        applySettings(settings, webView, pref, isIncognito, isDesktop);
        return webView;
    }

    private static synchronized void initGlobalWebKitFeatures(Context context, PreferenceManager pref) {
        if (!safeBrowsingStarted && pref.isSafeBrowsingEnabled()
                && WebViewFeature.isFeatureSupported(WebViewFeature.START_SAFE_BROWSING)) {
            safeBrowsingStarted = true;
            try {
                WebViewCompat.startSafeBrowsing(context.getApplicationContext(), value -> {});
            } catch (Exception ignored) {}
        }

        if (!serviceWorkerConfigured
                && WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)
                && WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)) {
            serviceWorkerConfigured = true;
            try {
                ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(new ServiceWorkerClientCompat() {
                    @Override
                    public android.webkit.WebResourceResponse shouldInterceptRequest(android.webkit.WebResourceRequest request) {
                        if (request != null && request.getUrl() != null) {
                            String url = request.getUrl().toString();
                            if ((pref.isAdBlockEnabled() || pref.isTrackerBlockEnabled())
                                    && AdBlocker.isAdOrTracker(url, null, pref)) {
                                return AdBlocker.createEmptyResource(url);
                            }
                        }
                        return null;
                    }
                });
            } catch (Exception ignored) {}
        }
    }

    /** Applies live settings to an existing {@link WebView} (used on creation and settings changes). */
    @SuppressLint("SetJavaScriptEnabled")
    public static void applySettings(WebSettings settings, WebView webView,
                                     PreferenceManager pref, boolean isIncognito, boolean isDesktop) {
        boolean enableJs = pref.isJavaScriptEnabled();
        settings.setJavaScriptEnabled(enableJs);
        settings.setDomStorageEnabled(!isIncognito && enableJs);
        settings.setDatabaseEnabled(!isIncognito && enableJs);

        // Security hardening: block file-to-file cross-origin leaks
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);

        settings.setTextZoom(pref.getPageZoomPercent());
        boolean loadImages = pref.isShowImages() && !pref.isDataSaverMode();
        settings.setLoadsImagesAutomatically(loadImages);
        settings.setBlockNetworkImage(!loadImages);

        settings.setMixedContentMode(pref.isHttpsOnlyEnabled()
                ? WebSettings.MIXED_CONTENT_NEVER_ALLOW
                : WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(pref.isSafeBrowsingEnabled());
            webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true);
        }

        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(settings, pref.isSafeBrowsingEnabled());
        }

        // Darkening / Night Mode via AndroidX WebKit
        if (pref.isNightMode() && pref.isForceDarkWebEnabled()) {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, true);
            } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                WebSettingsCompat.setForceDark(settings, WebSettingsCompat.FORCE_DARK_ON);
            }
        } else {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
                WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false);
            } else if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                WebSettingsCompat.setForceDark(settings, WebSettingsCompat.FORCE_DARK_OFF);
            }
        }

        // Zoom & Accessibility
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK_STRATEGY)) {
            // Keep default strategy
        }

        settings.setGeolocationEnabled(!isIncognito && pref.isLocationEnabled());
        settings.setJavaScriptCanOpenWindowsAutomatically(!pref.isBlockPopups());
        settings.setSupportMultipleWindows(true);
        settings.setMediaPlaybackRequiresUserGesture(!pref.isMediaAutoplay());
        settings.setOffscreenPreRaster(pref.isPreloadPages());

        if (isIncognito) {
            settings.setSaveFormData(false);
            settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
            // Do NOT disable global CookieManager.setAcceptCookie(false) as that breaks normal tabs.
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false);
        } else {
            settings.setCacheMode(pref.isDataSaverMode()
                    ? WebSettings.LOAD_CACHE_ELSE_NETWORK
                    : WebSettings.LOAD_DEFAULT);
            int cookiePolicy = pref.getCookiePolicy();
            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(cookiePolicy != 2);
            cm.setAcceptThirdPartyCookies(webView, cookiePolicy == 0);
        }

        applyUserAgent(settings, pref, isDesktop);
    }

    public static void applyUserAgent(WebSettings settings, PreferenceManager pref, boolean isDesktopForTab) {
        if (isDesktopForTab) {
            settings.setUserAgentString(WebUtils.DESKTOP_USER_AGENT);
            return;
        }
        switch (pref.getUserAgentIndex()) {
            case 1:
                settings.setUserAgentString(WebUtils.DESKTOP_USER_AGENT);
                break;
            case 2:
                settings.setUserAgentString(WebUtils.TABLET_USER_AGENT);
                break;
            case 3:
                String custom = pref.getCustomUserAgent();
                settings.setUserAgentString(!custom.isEmpty() ? custom : WebUtils.MOBILE_USER_AGENT);
                break;
            case 0:
            default:
                settings.setUserAgentString(WebUtils.MOBILE_USER_AGENT);
                break;
        }
    }
}
