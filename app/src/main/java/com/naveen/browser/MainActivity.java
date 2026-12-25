package com.naveen.browser;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.app.PictureInPictureParams;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.net.Uri;
import android.net.http.SslCertificate;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Rational;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;
import com.naveen.browser.adapter.OmniboxSuggestionsAdapter;
import com.naveen.browser.adapter.ShortcutsAdapter;
import com.naveen.browser.adapter.TabsAdapter;
import com.naveen.browser.browser.BrowserWebChromeClient;
import com.naveen.browser.browser.BrowserWebViewClient;
import com.naveen.browser.browser.DownloadController;
import com.naveen.browser.browser.OmniboxSuggestionProvider;
import com.naveen.browser.browser.ReaderModeEngine;
import com.naveen.browser.browser.TabManager;
import com.naveen.browser.browser.WebViewFactory;
import com.naveen.browser.data.repository.PasswordRepository;
import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.dialog.BottomSheetContextMenuDialog;
import com.naveen.browser.model.SavedCredential;
import com.naveen.browser.model.ShortcutItem;
import com.naveen.browser.model.WebTab;
import com.naveen.browser.ui.autofill.AutofillActivity;
import com.naveen.browser.ui.devtools.FlagsActivity;
import com.naveen.browser.ui.devtools.QrScannerActivity;
import com.naveen.browser.ui.devtools.QrTools;
import com.naveen.browser.ui.devtools.ViewSourceActivity;
import com.naveen.browser.ui.main.BrowserViewModel;
import com.naveen.browser.ui.passwords.PasswordManagerActivity;
import com.naveen.browser.ui.readinglist.ReadingListActivity;
import com.naveen.browser.utils.AdBlocker;
import com.naveen.browser.utils.MediaSnifferEngine;
import com.naveen.browser.utils.NestedWebView;
import com.naveen.browser.utils.PreferenceManager;
import com.naveen.browser.utils.SitePermissionManager;
import com.naveen.browser.utils.WebEdgeGestureListener;
import com.naveen.browser.utils.WebUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Primary browser coordinator Activity.
 * Delegates tab management, WebView configuration, downloads, omnibox suggestions,
 * and persistence to dedicated MVVM/Clean Architecture components.
 */
public class MainActivity extends AppCompatActivity {

    private static final int REQUEST_PERMISSIONS = 101;
    private static final int REQUEST_FILE_CHOOSER = 102;
    private static final int REQUEST_BOOKMARKS = 103;
    private static final int REQUEST_HISTORY = 104;
    private static final int REQUEST_VOICE_SEARCH = 110;
    private static final int REQUEST_QR_SCAN = 111;
    private static final int REQUEST_READING_LIST = 112;

    private BrowserViewModel viewModel;
    private PreferenceManager prefManager;
    private DatabaseHelper dbHelper;
    private SitePermissionManager sitePermissionManager;
    private TabManager tabManager;
    private DownloadController downloadController;
    private OmniboxSuggestionProvider suggestionProvider;
    private final MediaSnifferEngine mediaSnifferEngine = new MediaSnifferEngine();

    // Views
    private FrameLayout webViewContainer;
    private FrameLayout customViewContainer;
    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressBar;
    private EditText editUrl;
    private ImageView btnClearUrl;
    private ImageView btnSslLock;
    private ImageView btnRefresh;
    private ImageView btnReaderIndicator;
    private TextView txtTabCount;
    private View homeScreenLayout;
    private View topBarContainer;
    private View centerContainer;
    private View layoutTabCrashed;
    private View layoutOmniboxDropdown;
    private TextView btnOmniboxPasteGo;
    private TextView btnOmniboxCopyUrl;
    private RecyclerView recyclerOmniboxSuggestions;
    private OmniboxSuggestionsAdapter suggestionsAdapter;

    private RecyclerView recyclerCustomShortcuts;
    private View layoutHomeEmptyState;
    private ShortcutsAdapter shortcutsAdapter;
    private final List<ShortcutItem> shortcutsList = new ArrayList<>();

    private ValueCallback<Uri[]> filePathCallback;
    private Uri cameraPhotoUri;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private View customView;
    private ObjectAnimator progressAnimator;
    private boolean isPageLoading = false;
    private boolean isBarsHidden = false;
    private long backPressedTime = 0;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSuggestionRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefManager = new PreferenceManager(this);
        dbHelper = DatabaseHelper.getInstance(this);
        sitePermissionManager = new SitePermissionManager(this);
        downloadController = new DownloadController(this, prefManager);
        suggestionProvider = new OmniboxSuggestionProvider(this);
        viewModel = new ViewModelProvider(this).get(BrowserViewModel.class);

        setContentView(R.layout.activity_main);
        initViews();
        initTabManager();
        observeViewModel();
        applyToolbarPosition();
        requestPermissionsIfNecessary();

        handleStartupNavigation(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            createAndSelectTab(intent.getData().toString(), false);
        }
    }

    private void handleStartupNavigation(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            createAndSelectTab(intent.getData().toString(), false);
            return;
        }

        int startupMode = prefManager.getStartupMode();
        if (startupMode == 0 && prefManager.isSessionRestoreEnabled() && tabManager.restoreSessionFromDisk()) {
            attachCurrentTabWebView();
            return;
        }

        String startUrl = startupMode == 2 ? prefManager.getHomepage() : "about:blank";
        createAndSelectTab(startUrl, false);
    }

    private void initViews() {
        webViewContainer = findViewById(R.id.webview_container);
        customViewContainer = findViewById(R.id.custom_view_container);
        swipeRefresh = findViewById(R.id.swipe_refresh);
        progressBar = findViewById(R.id.progress_bar);
        editUrl = findViewById(R.id.edit_url);
        btnClearUrl = findViewById(R.id.btn_clear_url);
        btnSslLock = findViewById(R.id.btn_ssl_lock);
        btnRefresh = findViewById(R.id.btn_refresh);
        btnReaderIndicator = findViewById(R.id.btn_reader_indicator);
        txtTabCount = findViewById(R.id.txt_tab_count);
        homeScreenLayout = findViewById(R.id.home_screen_layout);
        topBarContainer = findViewById(R.id.top_bar_container);
        centerContainer = findViewById(R.id.center_container);
        layoutTabCrashed = findViewById(R.id.layout_tab_crashed);
        layoutOmniboxDropdown = findViewById(R.id.layout_omnibox_dropdown);
        btnOmniboxPasteGo = findViewById(R.id.btn_omnibox_paste_go);
        btnOmniboxCopyUrl = findViewById(R.id.btn_omnibox_copy_url);
        recyclerOmniboxSuggestions = findViewById(R.id.recycler_omnibox_suggestions);

        if (swipeRefresh != null) {
            swipeRefresh.setEnabled(prefManager.isPullToRefresh());
            swipeRefresh.setColorSchemeResources(R.color.colorAccent);
            swipeRefresh.setOnRefreshListener(() -> {
                WebView web = tabManager.getCurrentWebView();
                if (web != null) web.reload();
                else swipeRefresh.setRefreshing(false);
            });
        }

        View btnReloadCrashed = findViewById(R.id.btn_reload_crashed_tab);
        if (btnReloadCrashed != null) {
            btnReloadCrashed.setOnClickListener(v -> reloadCrashedTab());
        }

        if (btnSslLock != null) btnSslLock.setOnClickListener(v -> showPrivacyDashboard());
        if (btnReaderIndicator != null) btnReaderIndicator.setOnClickListener(v -> showReaderModeDialog());

        View btnHome = findViewById(R.id.btn_home);
        if (btnHome != null) {
            btnHome.setOnClickListener(v -> loadUrl(prefManager.getHomepage()));
        }

        if (btnRefresh != null) {
            btnRefresh.setOnClickListener(v -> {
                WebView web = tabManager.getCurrentWebView();
                if (web == null) return;
                if (isPageLoading) web.stopLoading();
                else web.reload();
            });
        }

        FrameLayout btnTabsLayout = findViewById(R.id.btn_tabs_layout);
        if (btnTabsLayout != null) btnTabsLayout.setOnClickListener(v -> showTabsManagerDialog());

        View btnOverflow = findViewById(R.id.btn_overflow);
        if (btnOverflow != null) btnOverflow.setOnClickListener(v -> showOverflowMenu());

        View restoreHandle = findViewById(R.id.fullscreen_restore_handle);
        if (restoreHandle != null) {
            restoreHandle.setOnClickListener(v -> showTopHeaderBar());
        }

        setupOmnibox();
        setupHomeScreenContent();
    }

    private void setupOmnibox() {
        if (recyclerOmniboxSuggestions != null) {
            recyclerOmniboxSuggestions.setLayoutManager(new LinearLayoutManager(this));
            suggestionsAdapter = new OmniboxSuggestionsAdapter(new OmniboxSuggestionsAdapter.OnSuggestionClickListener() {
                @Override
                public void onSuggestionClick(OmniboxSuggestionProvider.Suggestion suggestion) {
                    hideOmniboxDropdown();
                    loadUrl(suggestion.url);
                }

                @Override
                public void onSuggestionFill(OmniboxSuggestionProvider.Suggestion suggestion) {
                    if (editUrl != null) {
                        editUrl.setText(suggestion.url);
                        editUrl.setSelection(editUrl.getText().length());
                    }
                }
            });
            recyclerOmniboxSuggestions.setAdapter(suggestionsAdapter);
        }

        if (btnOmniboxPasteGo != null) {
            btnOmniboxPasteGo.setOnClickListener(v -> {
                String clip = getClipboardText();
                if (clip != null && !clip.isEmpty()) {
                    hideOmniboxDropdown();
                    loadUrl(clip);
                }
            });
        }

        if (btnOmniboxCopyUrl != null) {
            btnOmniboxCopyUrl.setOnClickListener(v -> {
                WebView web = tabManager.getCurrentWebView();
                if (web != null && web.getUrl() != null) {
                    copyToClipboard("URL", web.getUrl());
                    Toast.makeText(this, R.string.url_copied, Toast.LENGTH_SHORT).show();
                }
                hideOmniboxDropdown();
            });
        }

        View btnQr = findViewById(R.id.btn_omnibox_qr);
        if (btnQr != null) {
            btnQr.setOnClickListener(v -> {
                hideOmniboxDropdown();
                startActivityForResult(new Intent(this, QrScannerActivity.class), REQUEST_QR_SCAN);
            });
        }

        if (editUrl != null) {
            editUrl.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_GO
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    String input = editUrl.getText().toString().trim();
                    hideOmniboxDropdown();
                    loadUrl(input);
                    return true;
                }
                return false;
            });

            editUrl.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    WebView web = tabManager.getCurrentWebView();
                    if (web != null && web.getUrl() != null && !"about:blank".equals(web.getUrl())) {
                        editUrl.setText(web.getUrl());
                        editUrl.selectAll();
                    }
                    if (btnClearUrl != null) btnClearUrl.setVisibility(View.VISIBLE);
                    showOmniboxDropdown();
                } else {
                    if (btnClearUrl != null) btnClearUrl.setVisibility(View.GONE);
                    uiHandler.postDelayed(this::hideOmniboxDropdown, 150);
                }
            });

            editUrl.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                    if (!editUrl.hasFocus()) return;
                    if (pendingSuggestionRunnable != null) uiHandler.removeCallbacks(pendingSuggestionRunnable);
                    String q = s.toString();
                    pendingSuggestionRunnable = () -> {
                        WebTab tab = tabManager.getCurrentTab();
                        boolean incog = tab != null && tab.isIncognito();
                        suggestionProvider.querySuggestions(q, prefManager.getSearchEngineIndex(), incog, (query, list) -> {
                            if (suggestionsAdapter != null) suggestionsAdapter.submitList(list);
                        });
                    };
                    uiHandler.postDelayed(pendingSuggestionRunnable, 120);
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        if (btnClearUrl != null && editUrl != null) {
            btnClearUrl.setOnClickListener(v -> editUrl.setText(""));
        }
    }

    private void showOmniboxDropdown() {
        if (layoutOmniboxDropdown == null) return;
        layoutOmniboxDropdown.setVisibility(View.VISIBLE);
        String clip = getClipboardText();
        if (btnOmniboxPasteGo != null) {
            btnOmniboxPasteGo.setVisibility(clip != null && !clip.isEmpty() ? View.VISIBLE : View.GONE);
        }
        WebView web = tabManager.getCurrentWebView();
        boolean hasUrl = web != null && web.getUrl() != null && !"about:blank".equals(web.getUrl());
        if (btnOmniboxCopyUrl != null) {
            btnOmniboxCopyUrl.setVisibility(hasUrl ? View.VISIBLE : View.GONE);
        }
    }

    private void hideOmniboxDropdown() {
        if (layoutOmniboxDropdown != null) layoutOmniboxDropdown.setVisibility(View.GONE);
        if (editUrl != null) {
            editUrl.clearFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(editUrl.getWindowToken(), 0);
        }
    }

    private void initTabManager() {
        tabManager = new TabManager(this, prefManager);
        tabManager.setTabFactory(this::createConfiguredWebViewForTab);
    }

    private void observeViewModel() {
        viewModel.getShortcuts().observe(this, items -> {
            shortcutsList.clear();
            if (items != null) shortcutsList.addAll(items);
            if (shortcutsAdapter != null) shortcutsAdapter.notifyDataSetChanged();
            updateHomeEmptyState();
        });
        viewModel.getRecentHistory().observe(this, items -> updateHomeEmptyState());
        viewModel.refreshHomeData();
    }

    private void updateHomeEmptyState() {
        if (layoutHomeEmptyState != null) {
            layoutHomeEmptyState.setVisibility(shortcutsList.isEmpty() ? View.VISIBLE : View.GONE);
        }
    }

    private void applyToolbarPosition() {
        if (topBarContainer == null || centerContainer == null) return;
        boolean bottom = prefManager.getToolbarPosition() == 1;
        RelativeLayout.LayoutParams barParams = (RelativeLayout.LayoutParams) topBarContainer.getLayoutParams();
        RelativeLayout.LayoutParams centerParams = (RelativeLayout.LayoutParams) centerContainer.getLayoutParams();

        barParams.removeRule(RelativeLayout.ALIGN_PARENT_TOP);
        barParams.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        centerParams.removeRule(RelativeLayout.BELOW);
        centerParams.removeRule(RelativeLayout.ABOVE);

        if (bottom) {
            barParams.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            centerParams.addRule(RelativeLayout.ABOVE, R.id.top_bar_container);
        } else {
            barParams.addRule(RelativeLayout.ALIGN_PARENT_TOP);
            centerParams.addRule(RelativeLayout.BELOW, R.id.top_bar_container);
        }
        topBarContainer.setLayoutParams(barParams);
        centerContainer.setLayoutParams(centerParams);
    }

    @SuppressLint({"JavascriptInterface"})
    private WebView createConfiguredWebViewForTab(WebTab tab) {
        NestedWebView webView = WebViewFactory.createWebView(this, prefManager, tab.isIncognito(), tab.isDesktopMode());

        webView.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public void onLongPress(final String type, final String extra) {
                runOnUiThread(() -> {
                    int hitType = WebView.HitTestResult.UNKNOWN_TYPE;
                    if ("image".equals(type)) hitType = WebView.HitTestResult.IMAGE_TYPE;
                    else if ("video".equals(type)) hitType = 99;
                    else if ("link".equals(type)) hitType = WebView.HitTestResult.SRC_ANCHOR_TYPE;
                    else if ("image_link".equals(type)) hitType = WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE;
                    showContextMenuBottomSheet(hitType, extra);
                });
            }
        }, "AndroidLongPress");

        webView.setDownloadListener((url, userAgent, contentDisposition, mimetype, contentLength) ->
                downloadController.startDownload(url, userAgent, contentDisposition, mimetype, null));

        final WebEdgeGestureListener edgeListener = new WebEdgeGestureListener(this, webView);
        webView.setOnTouchListener((v, event) -> edgeListener.onTouch(v, event));

        webView.setOnScrollDeltaListener((dx, dy, event) -> {
            if (prefManager.isHeaderHiddenManual()) return;
            if (webView.getScrollY() <= 10 && isBarsHidden) {
                showTopHeaderBar();
                return;
            }
            if (event.getAction() == android.view.MotionEvent.ACTION_MOVE) {
                if (dy > 10 && isBarsHidden) showTopHeaderBar();
                else if (dy < -10 && !isBarsHidden && webView.getScrollY() > 80) hideTopHeaderBar();
            }
        });

        webView.setOnLongClickListener(v -> {
            WebView.HitTestResult res = webView.getHitTestResult();
            if (res != null && res.getType() != WebView.HitTestResult.UNKNOWN_TYPE && res.getExtra() != null) {
                showContextMenuBottomSheet(res.getType(), res.getExtra());
                return true;
            }
            return false;
        });

        webView.setWebViewClient(new BrowserWebViewClient(this, tab, prefManager, mediaSnifferEngine,
                new BrowserWebViewClient.Callbacks() {
                    @Override
                    public void onPageStarted(WebTab t, String url, Bitmap favicon) {
                        if (t == tabManager.getCurrentTab()) {
                            isPageLoading = true;
                            updateRefreshStopIcon();
                            mediaSnifferEngine.clearDetectedMedia();
                            checkHomeScreenVisibility(url);
                            updateAddressBarDisplay(url, t.getTitle());
                            if (layoutTabCrashed != null) layoutTabCrashed.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onPageFinished(WebTab t, String url, String title) {
                        if (t == tabManager.getCurrentTab()) {
                            isPageLoading = false;
                            updateRefreshStopIcon();
                            if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
                            updateAddressBarDisplay(url, title);
                            viewModel.checkBookmarked(url);
                        }
                        if (!t.isIncognito() && url != null && !"about:blank".equals(url)) {
                            viewModel.recordVisit(title, url);
                        }
                    }

                    @Override
                    public void onUrlChanged(WebTab t, String url, String title) {
                        if (t == tabManager.getCurrentTab()) {
                            updateAddressBarDisplay(url, title);
                            checkHomeScreenVisibility(url);
                        }
                    }

                    @Override
                    public void onBlockedCountChanged(WebTab t) {}

                    @Override
                    public void onTabCrashed(WebTab t) {
                        if (t == tabManager.getCurrentTab() && layoutTabCrashed != null) {
                            layoutTabCrashed.setVisibility(View.VISIBLE);
                        }
                    }
                }));

        webView.setWebChromeClient(new BrowserWebChromeClient(this, tab, prefManager, sitePermissionManager,
                new BrowserWebChromeClient.Callbacks() {
                    @Override
                    public void onProgressChanged(WebTab t, int progress) {
                        if (t == tabManager.getCurrentTab()) updateProgressBar(progress);
                    }

                    @Override
                    public void onTitleChanged(WebTab t, String title) {
                        if (t == tabManager.getCurrentTab()) updateAddressBarDisplay(t.getUrl(), title);
                    }

                    @Override
                    public void onIconChanged(WebTab t, Bitmap icon) {}

                    @Override
                    public boolean onCreatePopupWindow(WebTab parentTab, Message resultMsg) {
                        WebTab popupTab = tabManager.createTab("Popup", "about:blank", parentTab.isIncognito(), false);
                        tabManager.selectTab(tabManager.getTabCount() - 1);
                        attachCurrentTabWebView();
                        WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                        if (transport != null && popupTab.getWebView() != null) {
                            transport.setWebView(popupTab.getWebView());
                            resultMsg.sendToTarget();
                            return true;
                        }
                        return false;
                    }

                    @Override
                    public void onShowFullscreenView(View view, WebChromeClient.CustomViewCallback callback) {
                        if (customView != null) {
                            callback.onCustomViewHidden();
                            return;
                        }
                        customView = view;
                        customViewCallback = callback;
                        getWindow().getDecorView().setSystemUiVisibility(
                                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                        if (topBarContainer != null) topBarContainer.setVisibility(View.GONE);
                        if (customViewContainer != null) {
                            customViewContainer.addView(view);
                            customViewContainer.setVisibility(View.VISIBLE);
                        }
                        if (webViewContainer != null) webViewContainer.setVisibility(View.GONE);
                    }

                    @Override
                    public void onHideFullscreenView() {
                        if (customView == null) return;
                        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
                        if (customViewContainer != null) {
                            customViewContainer.removeView(customView);
                            customViewContainer.setVisibility(View.GONE);
                        }
                        if (webViewContainer != null) webViewContainer.setVisibility(View.VISIBLE);
                        if (topBarContainer != null) topBarContainer.setVisibility(View.VISIBLE);
                        if (customViewCallback != null) customViewCallback.onCustomViewHidden();
                        customView = null;
                        customViewCallback = null;
                    }

                    @Override
                    public void onLaunchFileChooser(Intent chooserIntent, ValueCallback<Uri[]> callback, Uri camUri) {
                        if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                        filePathCallback = callback;
                        cameraPhotoUri = camUri;
                        startActivityForResult(chooserIntent, REQUEST_FILE_CHOOSER);
                    }

                    @Override
                    public void onConsoleLog(String level, String message, String source, int line) {}
                }));

        return webView;
    }

    private void createAndSelectTab(String url, boolean isIncognito) {
        String target = (url == null || url.trim().isEmpty()) ? "about:blank" : url;
        if (prefManager.isHttpsOnlyEnabled() && target.startsWith("http://")) {
            target = WebUtils.upgradeToHttps(target);
        }
        WebTab tab = tabManager.createTab("New Tab", target, isIncognito, prefManager.isDesktopMode());
        tabManager.selectTab(tabManager.getTabCount() - 1);
        attachCurrentTabWebView();
        if (!"about:blank".equals(target)) {
            loadUrl(target);
        }
    }

    private void attachCurrentTabWebView() {
        if (webViewContainer == null) return;
        webViewContainer.removeAllViews();
        WebTab tab = tabManager.getCurrentTab();
        if (tab == null) return;
        WebView web = tab.getWebView();
        if (web != null) {
            if (web.getParent() instanceof android.view.ViewGroup) {
                ((android.view.ViewGroup) web.getParent()).removeView(web);
            }
            webViewContainer.addView(web);
            updateAddressBarDisplay(tab.getUrl(), tab.getTitle());
            checkHomeScreenVisibility(tab.getUrl());
        }
        if (layoutTabCrashed != null) {
            layoutTabCrashed.setVisibility(tab.isCrashed() ? View.VISIBLE : View.GONE);
        }
        updateTabCount();
    }

    private void reloadCrashedTab() {
        WebTab tab = tabManager.getCurrentTab();
        if (tab == null) return;
        String url = tab.getUrl();
        tabManager.suspendTab(tab);
        tabManager.selectTab(tabManager.getCurrentTabIndex());
        attachCurrentTabWebView();
        if (url != null && !"about:blank".equals(url)) loadUrl(url);
    }

    private void loadUrl(String input) {
        String targetUrl = WebUtils.processUrlOrQuery(
                input, prefManager.getSearchEngineIndex(), prefManager.getCustomSearchUrl());
        if (prefManager.isHttpsOnlyEnabled()) {
            targetUrl = WebUtils.upgradeToHttps(targetUrl);
        }

        checkHomeScreenVisibility(targetUrl);
        showTopHeaderBar();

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
        updateAddressBarDisplay(targetUrl, "");
    }

    private void updateProgressBar(int newProgress) {
        if (progressBar == null) return;
        if (newProgress < 100) {
            progressBar.setVisibility(View.VISIBLE);
            progressBar.setAlpha(1f);
        }
        if (progressAnimator != null) progressAnimator.cancel();
        progressAnimator = ObjectAnimator.ofInt(progressBar, "progress", progressBar.getProgress(), newProgress);
        progressAnimator.setDuration(160);
        progressAnimator.setInterpolator(new DecelerateInterpolator());
        progressAnimator.start();
        if (newProgress == 100) {
            progressBar.animate().alpha(0f).setDuration(220).withEndAction(() -> {
                progressBar.setVisibility(View.GONE);
                progressBar.setProgress(0);
            }).start();
        }
    }

    private void updateRefreshStopIcon() {
        if (btnRefresh != null) {
            btnRefresh.setImageResource(isPageLoading ? R.drawable.ic_close : R.drawable.ic_refresh);
        }
    }

    private void updateTabCount() {
        if (txtTabCount != null) {
            txtTabCount.setText(String.valueOf(tabManager.getTabCount()));
        }
    }

    private void checkHomeScreenVisibility(String url) {
        boolean isHome = url == null || url.trim().isEmpty() || "about:blank".equalsIgnoreCase(url);
        if (homeScreenLayout != null) homeScreenLayout.setVisibility(isHome ? View.VISIBLE : View.GONE);
        if (swipeRefresh != null) swipeRefresh.setVisibility(isHome ? View.GONE : View.VISIBLE);
        if (btnReaderIndicator != null) btnReaderIndicator.setVisibility(isHome ? View.GONE : View.VISIBLE);
        if (isHome) viewModel.refreshHomeData();
    }

    private void updateAddressBarDisplay(String url, String title) {
        if (editUrl == null || editUrl.hasFocus()) return;
        if (url == null || url.trim().isEmpty() || "about:blank".equalsIgnoreCase(url)) {
            editUrl.setText("");
            updateSslIcon("about:blank");
            return;
        }
        String text = prefManager.isShowUrlScheme() ? url : WebUtils.formatUrlForDisplay(url);
        editUrl.setText(text);
        updateSslIcon(url);
    }

    private void updateSslIcon(String url) {
        if (btnSslLock == null) return;
        if (url == null || url.isEmpty() || "about:blank".equals(url)) {
            btnSslLock.setVisibility(View.GONE);
            return;
        }
        btnSslLock.setVisibility(View.VISIBLE);
        if (url.startsWith("https://")) {
            btnSslLock.setImageResource(R.drawable.ic_lock);
            btnSslLock.setColorFilter(ContextCompat.getColor(this, R.color.colorSuccess));
        } else {
            btnSslLock.setImageResource(R.drawable.ic_warning);
            btnSslLock.setColorFilter(ContextCompat.getColor(this, R.color.colorError));
        }
    }

    // ==================== HOME SCREEN ====================

    private void setupHomeScreenContent() {
        if (homeScreenLayout == null) return;
        View cardHomeSearch = homeScreenLayout.findViewById(R.id.card_home_search);
        if (cardHomeSearch != null) {
            cardHomeSearch.setOnClickListener(v -> {
                if (editUrl != null) {
                    editUrl.requestFocus();
                    InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showSoftInput(editUrl, InputMethodManager.SHOW_IMPLICIT);
                }
            });
        }

        ImageView btnHomeVoice = homeScreenLayout.findViewById(R.id.btn_home_voice);
        if (btnHomeVoice != null) {
            btnHomeVoice.setOnClickListener(v -> launchVoiceSearch());
        }

        View sBookmarks = homeScreenLayout.findViewById(R.id.shortcut_bookmarks);
        View sHistory = homeScreenLayout.findViewById(R.id.shortcut_history);
        View sDownloads = homeScreenLayout.findViewById(R.id.shortcut_downloads);
        View sSettings = homeScreenLayout.findViewById(R.id.shortcut_settings);

        if (sBookmarks != null) sBookmarks.setOnClickListener(v -> startActivityForResult(new Intent(this, BookmarksActivity.class), REQUEST_BOOKMARKS));
        if (sHistory != null) sHistory.setOnClickListener(v -> startActivityForResult(new Intent(this, HistoryActivity.class), REQUEST_HISTORY));
        if (sDownloads != null) sDownloads.setOnClickListener(v -> startActivity(new Intent(this, DownloadsActivity.class)));
        if (sSettings != null) sSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        View btnAddShortcut = homeScreenLayout.findViewById(R.id.btn_add_custom_shortcut);
        if (btnAddShortcut != null) btnAddShortcut.setOnClickListener(v -> showAddShortcutDialog());

        recyclerCustomShortcuts = homeScreenLayout.findViewById(R.id.recycler_custom_shortcuts);
        layoutHomeEmptyState = homeScreenLayout.findViewById(R.id.layout_home_empty_state);

        if (recyclerCustomShortcuts != null) {
            recyclerCustomShortcuts.setLayoutManager(new GridLayoutManager(this, 4));
            shortcutsAdapter = new ShortcutsAdapter(shortcutsList, new ShortcutsAdapter.OnShortcutClickListener() {
                @Override public void onShortcutClick(ShortcutItem item) { loadUrl(item.getUrl()); }
                @Override public void onShortcutLongClick(ShortcutItem item) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Remove Shortcut?")
                            .setMessage("Remove " + item.getTitle() + "?")
                            .setPositiveButton("Remove", (d, w) -> AppExecutors.getInstance().diskIO().execute(() -> {
                                dbHelper.deleteShortcut(item.getId());
                                viewModel.refreshHomeData();
                            }))
                            .setNegativeButton("Cancel", null)
                            .show();
                }
            });
            recyclerCustomShortcuts.setAdapter(shortcutsAdapter);
        }
    }

    private void showAddShortcutDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);
        EditText editTitle = new EditText(this); editTitle.setHint("Name"); layout.addView(editTitle);
        EditText editShortcutUrl = new EditText(this); editShortcutUrl.setHint("URL"); layout.addView(editShortcutUrl);
        new AlertDialog.Builder(this)
                .setTitle("Add Quick Shortcut")
                .setView(layout)
                .setPositiveButton("Add", (d, w) -> {
                    String t = editTitle.getText().toString().trim();
                    String u = editShortcutUrl.getText().toString().trim();
                    if (!t.isEmpty() && !u.isEmpty()) {
                        String full = WebUtils.processUrlOrQuery(u, prefManager.getSearchEngineIndex(), prefManager.getCustomSearchUrl());
                        AppExecutors.getInstance().diskIO().execute(() -> {
                            dbHelper.addShortcut(new ShortcutItem(t, full));
                            viewModel.refreshHomeData();
                        });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void launchVoiceSearch() {
        try {
            Intent voiceIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            voiceIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            voiceIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Search DeerOne...");
            startActivityForResult(voiceIntent, REQUEST_VOICE_SEARCH);
        } catch (Exception e) {
            Toast.makeText(this, "Voice search unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    // ==================== TAB SWITCHER ====================

    private void showTabsManagerDialog() {
        if (isFinishing() || isDestroyed()) return;
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_tabs, null);
        dialog.setContentView(view);

        RecyclerView recyclerTabs = view.findViewById(R.id.recycler_tabs);
        TextView btnToggleLayout = view.findViewById(R.id.btn_toggle_tab_layout);
        TextView btnRecentlyClosed = view.findViewById(R.id.btn_recently_closed);
        ImageButton btnAdd = view.findViewById(R.id.btn_dialog_add_tab);
        ImageButton btnClose = view.findViewById(R.id.btn_dialog_close_tabs);
        View btnCloseAll = view.findViewById(R.id.btn_close_all_tabs);
        View btnIncognito = view.findViewById(R.id.btn_new_incognito_tab);

        boolean[] isGrid = {prefManager.getTabViewMode() == 0};
        recyclerTabs.setLayoutManager(isGrid[0] ? new GridLayoutManager(this, 2) : new LinearLayoutManager(this));

        final TabsAdapter[] adapterHolder = new TabsAdapter[1];
        TabsAdapter adapter = new TabsAdapter(tabManager.getTabs(), new TabsAdapter.OnTabClickListener() {
            @Override
            public void onTabSelect(int position) {
                tabManager.selectTab(position);
                attachCurrentTabWebView();
                dialog.dismiss();
            }

            @Override
            public void onTabClose(int position) {
                closeTabWithUndo(position, view);
                if (tabManager.getTabCount() == 0) {
                    createAndSelectTab("about:blank", false);
                    dialog.dismiss();
                } else {
                    adapterHolder[0].notifyDataSetChanged();
                    updateTabCount();
                }
            }

            @Override
            public void onTabOptions(int position, View anchor) {
                showTabItemOptions(position, anchor, () -> adapterHolder[0].notifyDataSetChanged());
            }
        });
        adapter.setActiveTabIndex(tabManager.getCurrentTabIndex());
        adapter.setGridMode(isGrid[0]);
        adapterHolder[0] = adapter;
        recyclerTabs.setAdapter(adapter);

        ItemTouchHelper touchHelper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT,
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder target) {
                int from = vh.getAdapterPosition();
                int to = target.getAdapterPosition();
                tabManager.moveTab(from, to);
                adapter.notifyItemMoved(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                int pos = vh.getAdapterPosition();
                closeTabWithUndo(pos, view);
                if (tabManager.getTabCount() == 0) {
                    createAndSelectTab("about:blank", false);
                    dialog.dismiss();
                } else {
                    adapter.notifyDataSetChanged();
                    updateTabCount();
                }
            }
        });
        touchHelper.attachToRecyclerView(recyclerTabs);

        btnToggleLayout.setText(isGrid[0] ? "List" : "Grid");
        btnToggleLayout.setOnClickListener(v -> {
            isGrid[0] = !isGrid[0];
            prefManager.setTabViewMode(isGrid[0] ? 0 : 1);
            recyclerTabs.setLayoutManager(isGrid[0] ? new GridLayoutManager(this, 2) : new LinearLayoutManager(this));
            adapter.setGridMode(isGrid[0]);
            btnToggleLayout.setText(isGrid[0] ? "List" : "Grid");
        });

        btnRecentlyClosed.setOnClickListener(v -> showRecentlyClosedDialog(dialog));
        btnAdd.setOnClickListener(v -> { createAndSelectTab("about:blank", false); dialog.dismiss(); });
        btnClose.setOnClickListener(v -> dialog.dismiss());
        if (btnCloseAll != null) {
            btnCloseAll.setOnClickListener(v -> {
                tabManager.closeAllTabs(false);
                if (tabManager.getTabCount() == 0) createAndSelectTab("about:blank", false);
                else attachCurrentTabWebView();
                dialog.dismiss();
            });
        }
        if (btnIncognito != null) {
            btnIncognito.setOnClickListener(v -> {
                createAndSelectTab("about:blank", true);
                dialog.dismiss();
            });
        }
        dialog.show();
    }

    private void closeTabWithUndo(int position, View anchorView) {
        TabManager.ClosedTabEntry closed = tabManager.closeTab(position);
        if (tabManager.getTabCount() > 0) attachCurrentTabWebView();
        if (closed != null) {
            Snackbar.make(anchorView, "Tab closed", Snackbar.LENGTH_LONG)
                    .setAction("UNDO", v -> {
                        WebTab restored = tabManager.restoreLastClosedTab();
                        if (restored != null) {
                            tabManager.selectTab(tabManager.getTabCount() - 1);
                            attachCurrentTabWebView();
                        }
                    }).show();
        }
    }

    private void showRecentlyClosedDialog(BottomSheetDialog parentDialog) {
        List<TabManager.ClosedTabEntry> list = tabManager.getRecentlyClosed();
        if (list.isEmpty()) {
            Toast.makeText(this, "No recently closed tabs", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] titles = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            titles[i] = list.get(i).title + " — " + WebUtils.formatUrlForDisplay(list.get(i).url);
        }
        new AlertDialog.Builder(this)
                .setTitle("Recently Closed Tabs")
                .setItems(titles, (d, which) -> {
                    TabManager.ClosedTabEntry entry = list.get(which);
                    createAndSelectTab(entry.url, entry.isIncognito);
                    parentDialog.dismiss();
                })
                .show();
    }

    private void showTabItemOptions(int position, View anchor, Runnable onUpdated) {
        if (position < 0 || position >= tabManager.getTabCount()) return;
        WebTab tab = tabManager.getTabs().get(position);
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, tab.isPinned() ? "Unpin Tab" : "Pin Tab");
        menu.getMenu().add(0, 2, 1, tab.isMuted() ? "Unmute Tab" : "Mute Tab");
        menu.getMenu().add(0, 3, 2, "Duplicate Tab");
        menu.getMenu().add(0, 4, 3, tab.getGroupName() == null ? "Add to Tab Group" : "Remove from Group");
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    tab.setPinned(!tab.isPinned());
                    onUpdated.run();
                    return true;
                case 2:
                    tab.setMuted(!tab.isMuted());
                    if (tab.getWebView() != null) {
                        tab.getWebView().evaluateJavascript(WebUtils.getMuteMediaScript(tab.isMuted()), null);
                    }
                    onUpdated.run();
                    return true;
                case 3:
                    tabManager.duplicateTab(position);
                    tabManager.selectTab(tabManager.getTabCount() - 1);
                    attachCurrentTabWebView();
                    onUpdated.run();
                    return true;
                case 4:
                    if (tab.getGroupName() != null) {
                        tab.setGroupId(null);
                        tab.setGroupName(null);
                        onUpdated.run();
                    } else {
                        EditText input = new EditText(this);
                        input.setHint("Group name (e.g. Work)");
                        new AlertDialog.Builder(this)
                                .setTitle("Tab Group")
                                .setView(input)
                                .setPositiveButton("Assign", (d, w) -> {
                                    String name = input.getText().toString().trim();
                                    if (!name.isEmpty()) {
                                        tab.setGroupId(UUID.randomUUID().toString());
                                        tab.setGroupName(name);
                                        onUpdated.run();
                                    }
                                })
                                .setNegativeButton("Cancel", null)
                                .show();
                    }
                    return true;
            }
            return false;
        });
        menu.show();
    }

    // ==================== OVERFLOW MENU & ACTIONS ====================

    private void showOverflowMenu() {
        if (isFinishing() || isDestroyed()) return;
        BottomSheetDialog bottomSheet = new BottomSheetDialog(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_menu_overflow, null);
        bottomSheet.setContentView(dialogView);

        WebView currentWeb = tabManager.getCurrentWebView();
        WebTab currentTab = tabManager.getCurrentTab();

        TextView txtMenuTitle = dialogView.findViewById(R.id.txt_menu_title);
        if (txtMenuTitle != null && currentTab != null) {
            txtMenuTitle.setText(currentTab.getTitle());
        }

        View menuBack = dialogView.findViewById(R.id.menu_nav_back);
        if (menuBack != null) {
            boolean canBack = currentWeb != null && currentWeb.canGoBack();
            menuBack.setEnabled(canBack);
            menuBack.setAlpha(canBack ? 1f : 0.4f);
            menuBack.setOnClickListener(v -> { bottomSheet.dismiss(); if (canBack) currentWeb.goBack(); });
        }

        View menuForward = dialogView.findViewById(R.id.menu_nav_forward);
        if (menuForward != null) {
            boolean canFwd = currentWeb != null && currentWeb.canGoForward();
            menuForward.setEnabled(canFwd);
            menuForward.setAlpha(canFwd ? 1f : 0.4f);
            menuForward.setOnClickListener(v -> { bottomSheet.dismiss(); if (canFwd) currentWeb.goForward(); });
        }

        View menuHome = dialogView.findViewById(R.id.menu_nav_home);
        if (menuHome != null) {
            menuHome.setOnClickListener(v -> { bottomSheet.dismiss(); loadUrl(prefManager.getHomepage()); });
        }

        View menuRefresh = dialogView.findViewById(R.id.menu_nav_refresh);
        if (menuRefresh != null) {
            menuRefresh.setOnClickListener(v -> { bottomSheet.dismiss(); if (currentWeb != null) currentWeb.reload(); });
        }

        SwitchCompat switchDesktop = dialogView.findViewById(R.id.switch_desktop_site);
        if (switchDesktop != null && currentTab != null) switchDesktop.setChecked(currentTab.isDesktopMode());

        SwitchCompat switchNight = dialogView.findViewById(R.id.switch_night_mode);
        if (switchNight != null) switchNight.setChecked(prefManager.isNightMode());

        bindClick(dialogView, R.id.menu_action_new_tab, () -> { bottomSheet.dismiss(); createAndSelectTab("about:blank", false); });
        bindClick(dialogView, R.id.menu_action_incognito, () -> { bottomSheet.dismiss(); createAndSelectTab("about:blank", true); });
        bindClick(dialogView, R.id.menu_action_add_bookmark, () -> {
            bottomSheet.dismiss();
            if (currentWeb != null && currentWeb.getUrl() != null) {
                viewModel.toggleBookmark(currentWeb.getTitle(), currentWeb.getUrl());
                Toast.makeText(this, R.string.bookmark_added, Toast.LENGTH_SHORT).show();
            }
        });
        bindClick(dialogView, R.id.menu_action_share, () -> { bottomSheet.dismiss(); showShareOptionsDialog(); });
        bindClick(dialogView, R.id.menu_action_bookmarks, () -> { bottomSheet.dismiss(); startActivityForResult(new Intent(this, BookmarksActivity.class), REQUEST_BOOKMARKS); });
        bindClick(dialogView, R.id.menu_action_history, () -> { bottomSheet.dismiss(); startActivityForResult(new Intent(this, HistoryActivity.class), REQUEST_HISTORY); });
        bindClick(dialogView, R.id.menu_action_downloads, () -> { bottomSheet.dismiss(); startActivity(new Intent(this, DownloadsActivity.class)); });
        bindClick(dialogView, R.id.menu_action_desktop_site, () -> {
            bottomSheet.dismiss();
            if (currentTab != null) {
                boolean next = !currentTab.isDesktopMode();
                currentTab.setDesktopMode(next);
                if (currentTab.getWebView() != null) {
                    WebUtils.setDesktopMode(currentTab.getWebView(), next);
                    currentTab.getWebView().reload();
                }
            }
        });
        bindClick(dialogView, R.id.menu_action_night_mode, () -> {
            prefManager.setNightMode(!prefManager.isNightMode());
            bottomSheet.dismiss();
            recreate();
        });
        bindClick(dialogView, R.id.menu_action_settings, () -> { bottomSheet.dismiss(); startActivity(new Intent(this, SettingsActivity.class)); });

        // Extra Chrome Tools row via long-press or "More Tools" on title
        if (txtMenuTitle != null) {
            txtMenuTitle.setOnClickListener(v -> {
                bottomSheet.dismiss();
                showMoreBrowserToolsDialog();
            });
        }

        bottomSheet.show();
    }

    private void showMoreBrowserToolsDialog() {
        WebView web = tabManager.getCurrentWebView();
        String[] tools = {
                "Find in Page",
                "Reader Mode",
                "Save to Reading List & Offline",
                "Reading List",
                "Translate Page",
                "Print / Save as PDF",
                "Share QR Code",
                "Add to Home Screen",
                "Password Manager",
                "Autofill Profiles",
                "View Page Source",
                "Developer Console Logs",
                "Experimental Flags"
        };
        new AlertDialog.Builder(this)
                .setTitle("Browser Tools")
                .setItems(tools, (d, which) -> {
                    switch (which) {
                        case 0: showFindInPageDialog(); break;
                        case 1: showReaderModeDialog(); break;
                        case 2: saveCurrentPageOffline(); break;
                        case 3: startActivityForResult(new Intent(this, ReadingListActivity.class), REQUEST_READING_LIST); break;
                        case 4: if (web != null && web.getUrl() != null) web.loadUrl(WebUtils.getTranslateUrl(web.getUrl())); break;
                        case 5: printOrSavePdf(); break;
                        case 6: if (web != null && web.getUrl() != null) QrTools.showQrShareDialog(this, web.getUrl()); break;
                        case 7: if (web != null && web.getUrl() != null) WebUtils.createPwaShortcut(this, web.getTitle(), web.getUrl(), web.getFavicon()); break;
                        case 8: startActivity(new Intent(this, PasswordManagerActivity.class)); break;
                        case 9: startActivity(new Intent(this, AutofillActivity.class)); break;
                        case 10: openViewSource(); break;
                        case 11: showConsoleLogsDialog(); break;
                        case 12: startActivity(new Intent(this, FlagsActivity.class)); break;
                    }
                })
                .show();
    }

    private void showShareOptionsDialog() {
        WebView web = tabManager.getCurrentWebView();
        if (web == null || web.getUrl() == null || "about:blank".equals(web.getUrl())) return;
        String url = web.getUrl();
        String[] opts = {"Share Link", "Share QR Code", "Copy Link", "Print / Save PDF", "Open in External App"};
        new AlertDialog.Builder(this)
                .setTitle("Share")
                .setItems(opts, (d, which) -> {
                    switch (which) {
                        case 0:
                            Intent share = new Intent(Intent.ACTION_SEND);
                            share.setType("text/plain");
                            share.putExtra(Intent.EXTRA_TEXT, url);
                            startActivity(Intent.createChooser(share, "Share Page"));
                            break;
                        case 1: QrTools.showQrShareDialog(this, url); break;
                        case 2: copyToClipboard("URL", url); Toast.makeText(this, R.string.url_copied, Toast.LENGTH_SHORT).show(); break;
                        case 3: printOrSavePdf(); break;
                        case 4: startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); break;
                    }
                })
                .show();
    }

    private void printOrSavePdf() {
        WebView web = tabManager.getCurrentWebView();
        if (web == null) return;
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (pm != null) {
            String jobName = "DeerOne_" + (web.getTitle() != null ? web.getTitle() : "Page");
            PrintDocumentAdapter adapter = web.createPrintDocumentAdapter(jobName);
            pm.print(jobName, adapter, new PrintAttributes.Builder().build());
        }
    }

    private void showReaderModeDialog() {
        WebView web = tabManager.getCurrentWebView();
        if (web == null) return;
        web.evaluateJavascript(ReaderModeEngine.buildReaderScript(
                prefManager.getReaderFontSize(), prefManager.getReaderTheme()), null);

        String[] opts = {"Text Smaller (-)", "Text Larger (+)", "Theme: Light", "Theme: Sepia", "Theme: Dark", "Save Offline"};
        new AlertDialog.Builder(this)
                .setTitle("Reader Mode")
                .setItems(opts, (d, w) -> {
                    if (w == 0) prefManager.setReaderFontSize(Math.max(12, prefManager.getReaderFontSize() - 2));
                    else if (w == 1) prefManager.setReaderFontSize(Math.min(30, prefManager.getReaderFontSize() + 2));
                    else if (w == 2) prefManager.setReaderTheme(ReaderModeEngine.THEME_LIGHT);
                    else if (w == 3) prefManager.setReaderTheme(ReaderModeEngine.THEME_SEPIA);
                    else if (w == 4) prefManager.setReaderTheme(ReaderModeEngine.THEME_DARK);
                    else if (w == 5) { saveCurrentPageOffline(); return; }
                    web.evaluateJavascript(ReaderModeEngine.buildReaderScript(
                            prefManager.getReaderFontSize(), prefManager.getReaderTheme()), null);
                })
                .show();
    }

    private void saveCurrentPageOffline() {
        WebView web = tabManager.getCurrentWebView();
        if (web == null || web.getUrl() == null || "about:blank".equals(web.getUrl())) return;
        String title = web.getTitle();
        String url = web.getUrl();
        ReaderModeEngine.saveOfflineArchive(this, web, title, path ->
                viewModel.saveOfflineReadingList(title, url, path, () ->
                        Toast.makeText(this, "Saved to Reading List & Offline", Toast.LENGTH_SHORT).show()));
    }

    private void openViewSource() {
        WebView web = tabManager.getCurrentWebView();
        if (web == null) return;
        String url = web.getUrl();
        web.evaluateJavascript("document.documentElement.outerHTML", value -> {
            String unescaped = value != null ? value.replace("\\u003C", "<").replace("\\n", "\n").replace("\\\"", "\"") : "";
            Intent intent = new Intent(this, ViewSourceActivity.class);
            intent.putExtra(ViewSourceActivity.EXTRA_SOURCE, unescaped);
            intent.putExtra(ViewSourceActivity.EXTRA_URL, url);
            startActivity(intent);
        });
    }

    private void showConsoleLogsDialog() {
        List<String> logs = BrowserWebChromeClient.getConsoleLogsSnapshot();
        String msg = logs.isEmpty() ? "No console messages recorded." : TextUtils.join("\n\n", logs);
        new AlertDialog.Builder(this)
                .setTitle("JS Console Logs")
                .setMessage(msg)
                .setPositiveButton("Close", null)
                .setNeutralButton("Clear", (d, w) -> BrowserWebChromeClient.clearConsoleLogs())
                .show();
    }

    private void showFindInPageDialog() {
        if (isFinishing() || isDestroyed()) return;
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_find_in_page, null);
        AlertDialog dialog = new AlertDialog.Builder(this).setView(dialogView).create();

        EditText editQuery = dialogView.findViewById(R.id.edit_find_query);
        TextView txtCount = dialogView.findViewById(R.id.txt_find_count);
        ImageButton btnPrev = dialogView.findViewById(R.id.btn_find_prev);
        ImageButton btnNext = dialogView.findViewById(R.id.btn_find_next);
        ImageButton btnClose = dialogView.findViewById(R.id.btn_find_close);

        WebView currentWeb = tabManager.getCurrentWebView();
        if (currentWeb != null) {
            currentWeb.setFindListener((active, count, done) -> {
                if (count > 0) {
                    txtCount.setVisibility(View.VISIBLE);
                    txtCount.setText((active + 1) + "/" + count);
                } else {
                    txtCount.setVisibility(View.GONE);
                }
            });
        }

        editQuery.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (currentWeb != null) currentWeb.findAllAsync(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnPrev.setOnClickListener(v -> { if (currentWeb != null) currentWeb.findNext(false); });
        btnNext.setOnClickListener(v -> { if (currentWeb != null) currentWeb.findNext(true); });
        btnClose.setOnClickListener(v -> {
            if (currentWeb != null) {
                currentWeb.clearMatches();
                currentWeb.setFindListener(null);
            }
            dialog.dismiss();
        });
        dialog.show();
    }

    private void showPrivacyDashboard() {
        if (isFinishing() || isDestroyed()) return;
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_privacy_dashboard, null);
        dialog.setContentView(view);

        TextView txtHostname = view.findViewById(R.id.txt_dashboard_hostname);
        ImageView imgSecurityStatus = view.findViewById(R.id.img_security_status);
        TextView txtSecurityTitle = view.findViewById(R.id.txt_security_title);
        TextView txtSecurityDesc = view.findViewById(R.id.txt_security_desc);
        TextView txtBlockedCurrent = view.findViewById(R.id.txt_blocked_current);
        TextView txtBlockedLifetime = view.findViewById(R.id.txt_blocked_lifetime);
        LinearLayout layoutCertInfo = view.findViewById(R.id.layout_certificate_info);
        TextView txtCertSubject = view.findViewById(R.id.txt_cert_subject);
        TextView txtCertIssuer = view.findViewById(R.id.txt_cert_issuer);
        TextView txtCertValidity = view.findViewById(R.id.txt_cert_validity);
        ImageView btnClose = view.findViewById(R.id.btn_close_dashboard);
        if (btnClose != null) btnClose.setOnClickListener(v -> dialog.dismiss());

        WebView currentWeb = tabManager.getCurrentWebView();
        WebTab currentTab = tabManager.getCurrentTab();
        String url = currentWeb != null ? currentWeb.getUrl() : "";
        String host = WebUtils.formatUrlForDisplay(url);
        if (txtHostname != null) txtHostname.setText(host.isEmpty() ? "DeerOne Home" : host);

        int siteAds = AdBlocker.getBlockedAdsCount(host);
        int siteTrackers = AdBlocker.getBlockedTrackersCount(host);
        int currentBlocked = (currentTab != null ? currentTab.getBlockedCount() : 0) + siteAds + siteTrackers;
        int lifetimeBlocked = prefManager.getLifetimeBlockedAds() + prefManager.getLifetimeBlockedTrackers();
        if (txtBlockedCurrent != null) txtBlockedCurrent.setText(String.valueOf(currentBlocked));
        if (txtBlockedLifetime != null) txtBlockedLifetime.setText(String.valueOf(lifetimeBlocked));

        if (url != null && url.startsWith("https://")) {
            if (imgSecurityStatus != null) {
                imgSecurityStatus.setImageResource(R.drawable.ic_lock);
                imgSecurityStatus.setColorFilter(ContextCompat.getColor(this, R.color.colorSuccess));
            }
            if (txtSecurityTitle != null) txtSecurityTitle.setText("Connection is Secure");
            if (txtSecurityDesc != null) txtSecurityDesc.setText("Traffic is encrypted via HTTPS.");
            if (layoutCertInfo != null) layoutCertInfo.setVisibility(View.VISIBLE);
            if (currentWeb != null && currentWeb.getCertificate() != null) {
                SslCertificate cert = currentWeb.getCertificate();
                if (txtCertSubject != null) txtCertSubject.setText("Issued To: " + cert.getIssuedTo().getDName());
                if (txtCertIssuer != null) txtCertIssuer.setText("Issued By: " + cert.getIssuedBy().getDName());
                if (txtCertValidity != null && cert.getValidNotAfterDate() != null) {
                    txtCertValidity.setText("Valid Until: " + new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cert.getValidNotAfterDate()));
                }
            }
        } else {
            if (txtSecurityTitle != null) txtSecurityTitle.setText("Connection Not Encrypted");
            if (txtSecurityDesc != null) txtSecurityDesc.setText("You are viewing a local or unencrypted page.");
            if (layoutCertInfo != null) layoutCertInfo.setVisibility(View.GONE);
        }

        dialog.show();
    }

    private void showContextMenuBottomSheet(int type, String extra) {
        if (extra == null || extra.isEmpty() || isFinishing() || isDestroyed()) return;
        BottomSheetContextMenuDialog dialog = BottomSheetContextMenuDialog.newInstance("Link / Media", extra);
        dialog.setOnContextMenuActionListener(new BottomSheetContextMenuDialog.OnContextMenuActionListener() {
            @Override public void onOpenInNewTab(String url) { createAndSelectTab(url, false); }
            @Override public void onCopyLink(String url) {
                copyToClipboard("URL", url);
                Toast.makeText(MainActivity.this, R.string.url_copied, Toast.LENGTH_SHORT).show();
            }
            @Override public void onDownloadMedia(String url) {
                String mime = (type == WebView.HitTestResult.IMAGE_TYPE || type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE) ? "image/*" : null;
                downloadController.startDownload(url, null, null, mime, null);
            }
            @Override public void onShareMedia(String url) {
                Intent share = new Intent(Intent.ACTION_SEND);
                share.setType("text/plain");
                share.putExtra(Intent.EXTRA_TEXT, url);
                startActivity(Intent.createChooser(share, "Share"));
            }
        });
        dialog.show(getSupportFragmentManager(), "ContextMenu");
    }

    private void bindClick(View root, int id, Runnable action) {
        View v = root.findViewById(id);
        if (v != null) v.setOnClickListener(view -> action.run());
    }

    private void copyToClipboard(String label, String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, text));
    }

    private String getClipboardText() {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
            CharSequence cs = cm.getPrimaryClip().getItemAt(0).getText();
            return cs != null ? cs.toString().trim() : null;
        }
        return null;
    }

    private void showTopHeaderBar() {
        isBarsHidden = false;
        if (topBarContainer != null) topBarContainer.animate().translationY(0).setDuration(150).start();
    }

    private void hideTopHeaderBar() {
        if (topBarContainer == null) return;
        isBarsHidden = true;
        topBarContainer.animate().translationY(-topBarContainer.getHeight()).setDuration(150).start();
    }

    private void requestPermissionsIfNecessary() {
        List<String> perms = new ArrayList<>();
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.CAMERA);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (!perms.isEmpty()) {
            ActivityCompat.requestPermissions(this, perms.toArray(new String[0]), REQUEST_PERMISSIONS);
        }
    }

    // ==================== LIFECYCLE & RESULTS ====================

    @Override
    protected void onResume() {
        super.onResume();
        applyToolbarPosition();
        if (swipeRefresh != null) swipeRefresh.setEnabled(prefManager.isPullToRefresh());
        WebView current = tabManager.getCurrentWebView();
        WebTab tab = tabManager.getCurrentTab();
        if (current != null && tab != null) {
            WebViewFactory.applySettings(current.getSettings(), current, prefManager, tab.isIncognito(), tab.isDesktopMode());
            current.onResume();
            current.resumeTimers();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        WebView current = tabManager.getCurrentWebView();
        if (current != null && !prefManager.isBackgroundVideoEnabled()) {
            current.onPause();
            current.pauseTimers();
        }
        if (prefManager.isSessionRestoreEnabled()) {
            AppExecutors.getInstance().diskIO().execute(() -> tabManager.saveSessionToDisk());
        }
    }

    @Override
    protected void onDestroy() {
        uiHandler.removeCallbacksAndMessages(null);
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (webViewContainer != null) webViewContainer.removeAllViews();
        if (!tabManager.hasIncognitoTabs()) {
            CookieManager.getInstance().flush();
        }
        tabManager.closeAllTabs(true);
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_FILE_CHOOSER) {
            if (filePathCallback != null) {
                filePathCallback.onReceiveValue(
                        BrowserWebChromeClient.extractFileChooserResults(resultCode, data, cameraPhotoUri));
                filePathCallback = null;
                cameraPhotoUri = null;
            }
        } else if ((requestCode == REQUEST_BOOKMARKS || requestCode == REQUEST_HISTORY || requestCode == REQUEST_READING_LIST)
                && resultCode == RESULT_OK && data != null) {
            String urls = data.getStringExtra("urls");
            if (urls != null && !urls.isEmpty()) {
                for (String u : urls.split(";;;")) {
                    if (!u.trim().isEmpty()) createAndSelectTab(u.trim(), false);
                }
            } else {
                String url = data.getStringExtra("url");
                if (url != null) loadUrl(url);
            }
        } else if (requestCode == REQUEST_VOICE_SEARCH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) loadUrl(matches.get(0));
        } else if (requestCode == REQUEST_QR_SCAN && resultCode == RESULT_OK && data != null) {
            String qr = data.getStringExtra(QrScannerActivity.EXTRA_QR_RESULT);
            if (qr != null && !qr.isEmpty()) loadUrl(qr);
        }
    }

    @Override
    public void onBackPressed() {
        if (layoutOmniboxDropdown != null && layoutOmniboxDropdown.getVisibility() == View.VISIBLE) {
            hideOmniboxDropdown();
            return;
        }
        if (customView != null) {
            WebView web = tabManager.getCurrentWebView();
            if (web != null && web.getWebChromeClient() != null) {
                web.getWebChromeClient().onHideCustomView();
            }
            return;
        }
        WebView current = tabManager.getCurrentWebView();
        if (current != null && current.canGoBack()) {
            current.goBack();
            return;
        }
        if (current != null && current.getUrl() != null && !"about:blank".equals(current.getUrl())) {
            loadUrl("about:blank");
            return;
        }
        if (backPressedTime + 2000 > System.currentTimeMillis()) {
            super.onBackPressed();
        } else {
            Toast.makeText(this, "Press back again to exit DeerOne", Toast.LENGTH_SHORT).show();
            backPressedTime = System.currentTimeMillis();
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && prefManager.isAutoPipEnabled()) {
            if (customViewContainer != null && customViewContainer.getVisibility() == View.VISIBLE) {
                try {
                    PictureInPictureParams params = new PictureInPictureParams.Builder()
                            .setAspectRatio(new Rational(16, 9))
                            .build();
                    enterPictureInPictureMode(params);
                } catch (Exception ignored) {}
            }
        }
    }

    @Override
    public void onPictureInPictureModeChanged(boolean isInPictureInPictureMode, Configuration newConfig) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig);
        if (topBarContainer != null) {
            topBarContainer.setVisibility(isInPictureInPictureMode || customView != null ? View.GONE : View.VISIBLE);
        }
    }
}
