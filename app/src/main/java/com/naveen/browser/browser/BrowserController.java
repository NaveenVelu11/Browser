package com.naveen.browser.browser;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Message;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;

import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.WebTab;
import com.naveen.browser.utils.NestedWebView;
import com.naveen.browser.utils.PreferenceManager;
import com.naveen.browser.utils.SitePermissionManager;
import com.naveen.browser.utils.WebEdgeGestureListener;
import com.naveen.browser.utils.WebUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Central Browser Controller mediating between the UI ({@link com.naveen.browser.MainActivity}),
 * {@link TabManager}, WebView engine ({@link WebViewFactory}), and storage layers.
 */
public class BrowserController {

    public interface UiCallbacks {
        void onTabAttached(WebTab tab);
        void onPageStarted(WebTab tab, String url);
        void onPageFinished(WebTab tab, String url, String title);
        void onUrlChanged(WebTab tab, String url, String title);
        void onProgressChanged(WebTab tab, int progress);
        void onTabCrashed(WebTab tab);
        void onShowFullscreenView(View view, WebChromeClient.CustomViewCallback callback);
        void onHideFullscreenView();
        void onLaunchFileChooser(Intent chooserIntent, ValueCallback<Uri[]> callback, Uri cameraUri);
        void onLongPressContextMenu(int hitType, String extra);
        void onScrollDirection(boolean scrollingDown, int scrollY);
        void onVisitRecorded(String title, String url);
    }

    private final Activity activity;
    private final PreferenceManager prefManager;
    private final SitePermissionManager sitePermissionManager;
    private final TabManager tabManager;
    private final DownloadController downloadController;
    private final OmniboxSuggestionProvider suggestionProvider;
    private final UiCallbacks ui;
    private boolean isPageLoading = false;

    public BrowserController(Activity activity, PreferenceManager prefManager, UiCallbacks ui) {
        this.activity = activity;
        this.prefManager = prefManager;
        this.sitePermissionManager = new SitePermissionManager(activity);
        this.tabManager = new TabManager(activity, prefManager);
        this.downloadController = new DownloadController(activity, prefManager);
        this.suggestionProvider = new OmniboxSuggestionProvider(activity);
        this.ui = ui;
        this.tabManager.setTabFactory(this::createConfiguredWebViewForTab);
    }

    public TabManager getTabManager() { return tabManager; }
    public DownloadController getDownloadController() { return downloadController; }
    public OmniboxSuggestionProvider getSuggestionProvider() { return suggestionProvider; }
    public boolean isPageLoading() { return isPageLoading; }

    public void handleStartup(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            createAndSelectTab(intent.getData().toString(), false);
            return;
        }
        int startupMode = prefManager.getStartupMode();
        if (startupMode == 0 && prefManager.isSessionRestoreEnabled() && tabManager.restoreSessionFromDisk()) {
            ui.onTabAttached(tabManager.getCurrentTab());
            return;
        }
        String startUrl = startupMode == 2 ? prefManager.getHomepage() : "about:blank";
        createAndSelectTab(startUrl, false);
    }

    public void handleNewIntent(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            createAndSelectTab(intent.getData().toString(), false);
        }
    }

    public WebTab createAndSelectTab(String url, boolean isPrivate) {
        String target = (url == null || url.trim().isEmpty()) ? "about:blank" : url;
        if (prefManager.isHttpsOnlyEnabled() && target.startsWith("http://")) {
            target = WebUtils.upgradeToHttps(target);
        }
        WebTab tab = tabManager.createTab("New Tab", target, isPrivate, prefManager.isDesktopMode());
        tabManager.selectTab(tabManager.getTabCount() - 1);
        ui.onTabAttached(tab);
        if (!"about:blank".equals(target)) {
            loadUrlOrSearch(target);
        }
        return tab;
    }

    public void selectTab(int index) {
        WebTab tab = tabManager.selectTab(index);
        if (tab != null) ui.onTabAttached(tab);
    }

    public void loadUrlOrSearch(String input) {
        String targetUrl = WebUtils.processUrlOrQuery(
                input, prefManager.getSearchEngineIndex(), prefManager.getCustomSearchUrl());
        if (prefManager.isHttpsOnlyEnabled()) {
            targetUrl = WebUtils.upgradeToHttps(targetUrl);
        }
        WebView web = tabManager.getCurrentWebView();
        if (web != null) {
            if ("about:blank".equals(targetUrl)) {
                web.loadUrl("about:blank");
            } else if (prefManager.isDoNotTrack()) {
                Map<String, String> headers = new HashMap<>();
                headers.put("DNT", "1");
                web.loadUrl(targetUrl, headers);
            } else {
                web.loadUrl(targetUrl);
            }
        }
        ui.onUrlChanged(tabManager.getCurrentTab(), targetUrl, "");
    }

    public boolean canGoBack() {
        WebView w = tabManager.getCurrentWebView();
        return w != null && w.canGoBack();
    }

    public boolean canGoForward() {
        WebView w = tabManager.getCurrentWebView();
        return w != null && w.canGoForward();
    }

    public void goBack() {
        WebView w = tabManager.getCurrentWebView();
        if (w != null && w.canGoBack()) w.goBack();
    }

    public void goForward() {
        WebView w = tabManager.getCurrentWebView();
        if (w != null && w.canGoForward()) w.goForward();
    }

    public void reloadOrStop() {
        WebView w = tabManager.getCurrentWebView();
        if (w == null) return;
        if (isPageLoading) w.stopLoading();
        else w.reload();
    }

    public boolean canWebViewScrollUp() {
        WebView w = tabManager.getCurrentWebView();
        return w != null && w.getScrollY() > 0;
    }

    public void toggleDesktopMode() {
        WebTab tab = tabManager.getCurrentTab();
        if (tab == null) return;
        boolean next = !tab.isDesktopMode();
        tab.setDesktopMode(next);
        if (tab.getWebView() != null) {
            WebUtils.setDesktopMode(tab.getWebView(), next);
            tab.getWebView().reload();
        }
    }

    public void reloadCrashedCurrentTab() {
        WebTab tab = tabManager.getCurrentTab();
        if (tab == null) return;
        String url = tab.getUrl();
        tabManager.suspendTab(tab);
        tabManager.selectTab(tabManager.getCurrentTabIndex());
        ui.onTabAttached(tab);
        if (url != null && !"about:blank".equals(url)) loadUrlOrSearch(url);
    }

    public void querySuggestions(String query, OmniboxSuggestionProvider.Callback callback) {
        WebTab tab = tabManager.getCurrentTab();
        boolean isPrivate = tab != null && tab.isIncognito();
        suggestionProvider.querySuggestions(query, prefManager.getSearchEngineIndex(), isPrivate, callback);
    }

    public List<WebTab> getTabs() { return tabManager.getTabs(); }

    public void onResume() {
        WebView current = tabManager.getCurrentWebView();
        WebTab tab = tabManager.getCurrentTab();
        if (current != null && tab != null) {
            WebViewFactory.applySettings(current.getSettings(), current, prefManager, tab.isIncognito(), tab.isDesktopMode());
            current.onResume();
            current.resumeTimers();
        }
    }

    public void onPause() {
        WebView current = tabManager.getCurrentWebView();
        if (current != null && !prefManager.isBackgroundVideoEnabled()) {
            current.onPause();
            current.pauseTimers();
        }
        if (prefManager.isSessionRestoreEnabled()) {
            AppExecutors.getInstance().diskIO().execute(tabManager::saveSessionToDisk);
        }
    }

    public void onDestroy() {
        if (!tabManager.hasIncognitoTabs()) {
            CookieManager.getInstance().flush();
        }
        tabManager.closeAllTabs(true);
    }

    @SuppressLint({"JavascriptInterface"})
    private WebView createConfiguredWebViewForTab(WebTab tab) {
        NestedWebView webView = WebViewFactory.createWebView(activity, prefManager, tab.isIncognito(), tab.isDesktopMode());

        webView.addJavascriptInterface(new Object() {
            @android.webkit.JavascriptInterface
            public void onLongPress(final String type, final String extra) {
                activity.runOnUiThread(() -> {
                    int hitType = WebView.HitTestResult.UNKNOWN_TYPE;
                    if ("image".equals(type)) hitType = WebView.HitTestResult.IMAGE_TYPE;
                    else if ("video".equals(type)) hitType = 99;
                    else if ("link".equals(type)) hitType = WebView.HitTestResult.SRC_ANCHOR_TYPE;
                    else if ("image_link".equals(type)) hitType = WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE;
                    ui.onLongPressContextMenu(hitType, extra);
                });
            }
        }, "AndroidLongPress");

        webView.setDownloadListener((url, userAgent, contentDisposition, mimetype, contentLength) ->
                downloadController.startDownload(url, userAgent, contentDisposition, mimetype, null));

        final WebEdgeGestureListener edgeListener = new WebEdgeGestureListener(activity, webView);
        webView.setOnTouchListener(edgeListener::onTouch);

        webView.setOnScrollDeltaListener((dx, dy, event) -> {
            if (event.getAction() == MotionEvent.ACTION_MOVE) {
                if (dy < -12 && webView.getScrollY() > 80) {
                    ui.onScrollDirection(true, webView.getScrollY());
                } else if (dy > 12 || webView.getScrollY() <= 10) {
                    ui.onScrollDirection(false, webView.getScrollY());
                }
            }
        });

        webView.setOnLongClickListener(v -> {
            WebView.HitTestResult res = webView.getHitTestResult();
            if (res != null && res.getType() != WebView.HitTestResult.UNKNOWN_TYPE && res.getExtra() != null) {
                ui.onLongPressContextMenu(res.getType(), res.getExtra());
                return true;
            }
            return false;
        });

        webView.setWebViewClient(new BrowserWebViewClient(activity, tab, prefManager,
                new BrowserWebViewClient.Callbacks() {
                    @Override public void onPageStarted(WebTab t, String url, Bitmap favicon) {
                        if (t == tabManager.getCurrentTab()) {
                            isPageLoading = true;
                            ui.onPageStarted(t, url);
                        }
                    }

                    @Override public void onPageFinished(WebTab t, String url, String title) {
                        if (t == tabManager.getCurrentTab()) {
                            isPageLoading = false;
                            ui.onPageFinished(t, url, title);
                        }
                        if (!t.isIncognito() && url != null && !"about:blank".equals(url)) {
                            ui.onVisitRecorded(title, url);
                        }
                    }

                    @Override public void onUrlChanged(WebTab t, String url, String title) {
                        if (t == tabManager.getCurrentTab()) ui.onUrlChanged(t, url, title);
                    }

                    @Override public void onBlockedCountChanged(WebTab t) {}

                    @Override public void onTabCrashed(WebTab t) {
                        if (t == tabManager.getCurrentTab()) ui.onTabCrashed(t);
                    }
                }));

        webView.setWebChromeClient(new BrowserWebChromeClient(activity, tab, prefManager, sitePermissionManager,
                new BrowserWebChromeClient.Callbacks() {
                    @Override public void onProgressChanged(WebTab t, int progress) {
                        if (t == tabManager.getCurrentTab()) ui.onProgressChanged(t, progress);
                    }

                    @Override public void onTitleChanged(WebTab t, String title) {
                        if (t == tabManager.getCurrentTab()) ui.onUrlChanged(t, t.getUrl(), title);
                    }

                    @Override public void onIconChanged(WebTab t, Bitmap icon) {}

                    @Override public boolean onCreatePopupWindow(WebTab parentTab, Message resultMsg) {
                        WebTab popupTab = tabManager.createTab("Popup", "about:blank", parentTab.isIncognito(), false);
                        tabManager.selectTab(tabManager.getTabCount() - 1);
                        ui.onTabAttached(popupTab);
                        WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                        if (transport != null && popupTab.getWebView() != null) {
                            transport.setWebView(popupTab.getWebView());
                            resultMsg.sendToTarget();
                            return true;
                        }
                        return false;
                    }

                    @Override public void onShowFullscreenView(View view, WebChromeClient.CustomViewCallback callback) {
                        ui.onShowFullscreenView(view, callback);
                    }

                    @Override public void onHideFullscreenView() {
                        ui.onHideFullscreenView();
                    }

                    @Override public void onLaunchFileChooser(Intent chooserIntent, ValueCallback<Uri[]> callback, Uri cameraUri) {
                        ui.onLaunchFileChooser(chooserIntent, callback, cameraUri);
                    }

                    @Override public void onConsoleLog(String level, String message, String source, int line) {}
                }));

        return webView;
    }
}
