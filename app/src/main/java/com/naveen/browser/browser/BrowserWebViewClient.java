package com.naveen.browser.browser;

import android.app.Activity;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SafeBrowsingResponse;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.naveen.browser.R;
import com.naveen.browser.model.WebTab;
import com.naveen.browser.utils.AdBlocker;
import com.naveen.browser.utils.MediaSnifferEngine;
import com.naveen.browser.utils.PreferenceManager;
import com.naveen.browser.utils.WebUtils;

/**
 * Production {@link WebViewClient} handling Ad/Tracker blocking, HTTPS-Only upgrades,
 * SSL & Safe Browsing, main-frame error pages, and renderer crash recovery.
 */
public class BrowserWebViewClient extends WebViewClient {

    public interface Callbacks {
        void onPageStarted(WebTab tab, String url, Bitmap favicon);
        void onPageFinished(WebTab tab, String url, String title);
        void onUrlChanged(WebTab tab, String url, String title);
        void onBlockedCountChanged(WebTab tab);
        void onTabCrashed(WebTab tab);
    }

    private final Activity activity;
    private final WebTab tab;
    private final PreferenceManager prefManager;
    private final MediaSnifferEngine mediaSniffer;
    private final Callbacks callbacks;

    public BrowserWebViewClient(Activity activity, WebTab tab, PreferenceManager prefManager,
                                MediaSnifferEngine mediaSniffer, Callbacks callbacks) {
        this.activity = activity;
        this.tab = tab;
        this.prefManager = prefManager;
        this.mediaSniffer = mediaSniffer;
        this.callbacks = callbacks;
    }

    @Nullable
    @Override
    public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
        if (request == null || request.getUrl() == null) return null;
        String url = request.getUrl().toString();
        try {
            if (prefManager.isAdBlockEnabled() || prefManager.isTrackerBlockEnabled()) {
                String pageHost = tab.getUrl() != null ? Uri.parse(tab.getUrl()).getHost() : null;
                if (AdBlocker.isAdOrTracker(url, pageHost, prefManager)) {
                    tab.incrementBlockedCount();
                    if (callbacks != null) {
                        activity.runOnUiThread(() -> callbacks.onBlockedCountChanged(tab));
                    }
                    return AdBlocker.createEmptyResource(url);
                }
            }
            if (mediaSniffer != null) {
                mediaSniffer.inspectUrl(url);
            }
        } catch (Throwable ignored) {}
        return super.shouldInterceptRequest(view, request);
    }

    @Override
    public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        if (request == null || request.getUrl() == null) return false;
        String url = request.getUrl().toString();

        if (WebUtils.handleSpecialIntents(activity, url)) {
            return true;
        }

        if (prefManager.isHttpsOnlyEnabled() && url.startsWith("http://")) {
            String upgraded = WebUtils.upgradeToHttps(url);
            if (!upgraded.equals(url)) {
                view.loadUrl(upgraded);
                return true;
            }
        }
        return false;
    }

    @Override
    public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
        super.doUpdateVisitedHistory(view, url, isReload);
        tab.setUrl(url);
        if (callbacks != null) {
            callbacks.onUrlChanged(tab, url, view.getTitle());
        }
    }

    @Override
    public void onPageStarted(WebView view, String url, Bitmap favicon) {
        tab.setUrl(url);
        tab.setCrashed(false);
        if (callbacks != null) {
            callbacks.onPageStarted(tab, url, favicon);
        }
        if (url != null && !"about:blank".equals(url)) {
            if (prefManager.isAdBlockEnabled()) {
                view.evaluateJavascript(AdBlocker.getCosmeticAdBlockScript(), null);
            }
            if (prefManager.isFingerprintingProtectionEnabled()) {
                view.evaluateJavascript(WebUtils.getFingerprintingProtectionScript(), null);
            }
        }
    }

    @Override
    public void onPageFinished(WebView view, String url) {
        String title = view.getTitle();
        tab.setUrl(url);
        if (title != null && !title.isEmpty()) tab.setTitle(title);

        if (url != null && !"about:blank".equals(url)) {
            view.evaluateJavascript(WebUtils.getLongPressScript(), null);
            if (prefManager.isAdBlockEnabled()) {
                view.evaluateJavascript(AdBlocker.getCosmeticAdBlockScript(), null);
            }
            if (prefManager.isHighContrastMode()) {
                view.evaluateJavascript(WebUtils.getHighContrastScript(), null);
            }
            if (tab.isMuted()) {
                view.evaluateJavascript(WebUtils.getMuteMediaScript(true), null);
            }
        }

        if (callbacks != null) {
            callbacks.onPageFinished(tab, url, title);
        }
    }

    @Override
    public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
        if (request != null && request.isForMainFrame()) {
            String failingUrl = request.getUrl() != null ? request.getUrl().toString() : "";
            int code = error != null ? error.getErrorCode() : -1;
            String desc = error != null && error.getDescription() != null
                    ? error.getDescription().toString() : "Network error";

            String title = "Page Load Error";
            String msg = "Could not load this page (" + desc + ").";
            if (code == ERROR_HOST_LOOKUP || code == ERROR_CONNECT) {
                title = "No Internet Connection";
                msg = "You appear to be offline or the server DNS could not be resolved.";
            } else if (code == ERROR_TIMEOUT) {
                title = "Connection Timed Out";
                msg = "The server took too long to respond.";
            }
            view.loadDataWithBaseURL(failingUrl, WebUtils.getErrorHtml(title, msg, failingUrl),
                    "text/html", "UTF-8", failingUrl);
        }
    }

    @Override
    public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
        if (request != null && request.isForMainFrame() && errorResponse != null) {
            int status = errorResponse.getStatusCode();
            if (status >= 500) {
                String url = request.getUrl() != null ? request.getUrl().toString() : "";
                view.loadDataWithBaseURL(url,
                        WebUtils.getErrorHtml("Server Error (" + status + ")",
                                "The website encountered an internal server error.", url),
                        "text/html", "UTF-8", url);
            }
        }
    }

    @Override
    public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
        if (handler == null) return;
        if (prefManager.isStrictSslEnabled() || activity.isFinishing() || activity.isDestroyed()) {
            handler.cancel();
            return;
        }
        String host = error != null && error.getUrl() != null ? error.getUrl() : "this site";
        new AlertDialog.Builder(activity)
                .setTitle(R.string.ssl_error_title)
                .setMessage("The SSL certificate for " + host + " is not trusted. Proceeding may expose your data.")
                .setPositiveButton("Back to Safety", (d, w) -> handler.cancel())
                .setNegativeButton(R.string.proceed, (d, w) -> handler.proceed())
                .setOnCancelListener(d -> handler.cancel())
                .show();
    }

    @Override
    public void onSafeBrowsingHit(WebView view, WebResourceRequest request, int threatType, SafeBrowsingResponse callback) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && callback != null) {
            callback.backToSafety(true);
        }
    }

    @Override
    public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
        tab.setCrashed(true);
        if (callbacks != null) {
            activity.runOnUiThread(() -> callbacks.onTabCrashed(tab));
        }
        return true; // Prevent app process crash
    }
}
