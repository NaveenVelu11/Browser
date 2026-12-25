package com.naveen.browser;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.app.PictureInPictureParams;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.net.Uri;
import android.net.http.SslCertificate;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Rational;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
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
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.naveen.browser.adapter.OmniboxSuggestionsAdapter;
import com.naveen.browser.adapter.ShortcutsAdapter;
import com.naveen.browser.adapter.TabsAdapter;
import com.naveen.browser.browser.BrowserController;
import com.naveen.browser.browser.BrowserWebChromeClient;
import com.naveen.browser.browser.OmniboxSuggestionProvider;
import com.naveen.browser.browser.TabManager;
import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.dialog.BottomSheetContextMenuDialog;
import com.naveen.browser.model.ShortcutItem;
import com.naveen.browser.model.WebTab;
import com.naveen.browser.ui.main.BrowserViewModel;
import com.naveen.browser.ui.navigation.BrowserNavigator;
import com.naveen.browser.utils.AdBlocker;
import com.naveen.browser.utils.PreferenceManager;
import com.naveen.browser.utils.WebUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Primary Browser UI Activity.
 * Pure UI coordinator delegating all browser engine, tab, download, and navigation
 * logic to {@link BrowserController} and {@link BrowserViewModel}.
 */
public class MainActivity extends AppCompatActivity implements BrowserController.UiCallbacks {

    private static final int REQUEST_PERMISSIONS = 101;
    private static final int REQUEST_FILE_CHOOSER = 102;
    private static final int REQUEST_BOOKMARKS = 103;
    private static final int REQUEST_HISTORY = 104;
    private static final int REQUEST_VOICE_SEARCH = 110;

    private BrowserViewModel viewModel;
    private PreferenceManager prefManager;
    private BrowserController controller;

    // Toolbar & Content Views
    private FrameLayout webViewContainer;
    private FrameLayout customViewContainer;
    private SwipeRefreshLayout swipeRefresh;
    private ProgressBar progressBar;
    private EditText editUrl;
    private ImageButton btnBack;
    private ImageButton btnForward;
    private ImageView btnClearUrl;
    private ImageView btnSslLock;
    private ImageView btnRefresh;
    private TextView txtTabCount;
    private View homeScreenLayout;
    private View topBarContainer;
    private View toolbarAddressBar;
    private View layoutFindInPage;
    private View centerContainer;
    private View layoutTabCrashed;

    // Omnibox Dropdown
    private View layoutOmniboxDropdown;
    private TextView btnOmniboxPasteGo;
    private TextView btnOmniboxCopyUrl;
    private OmniboxSuggestionsAdapter suggestionsAdapter;

    // Home Screen
    private ShortcutsAdapter shortcutsAdapter;
    private View layoutHomeEmptyState;
    private final List<ShortcutItem> shortcutsList = new ArrayList<>();

    // Transient Activity State
    private ValueCallback<Uri[]> filePathCallback;
    private Uri cameraPhotoUri;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private View customView;
    private ObjectAnimator progressAnimator;
    private boolean isBarsHidden = false;
    private long backPressedTime = 0;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingSuggestionRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefManager = new PreferenceManager(this);
        viewModel = new ViewModelProvider(this).get(BrowserViewModel.class);
        controller = new BrowserController(this, prefManager, this);

        setContentView(R.layout.activity_main);
        initViews();
        observeViewModel();
        applyToolbarPosition();
        requestPermissionsIfNecessary();

        controller.handleStartup(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        controller.handleNewIntent(intent);
    }

    private void initViews() {
        webViewContainer = findViewById(R.id.webview_container);
        customViewContainer = findViewById(R.id.custom_view_container);
        swipeRefresh = findViewById(R.id.swipe_refresh);
        progressBar = findViewById(R.id.progress_bar);
        editUrl = findViewById(R.id.edit_url);
        btnBack = findViewById(R.id.btn_back);
        btnForward = findViewById(R.id.btn_forward);
        btnClearUrl = findViewById(R.id.btn_clear_url);
        btnSslLock = findViewById(R.id.btn_ssl_lock);
        btnRefresh = findViewById(R.id.btn_refresh);
        txtTabCount = findViewById(R.id.txt_tab_count);
        homeScreenLayout = findViewById(R.id.home_screen_layout);
        topBarContainer = findViewById(R.id.top_bar_container);
        toolbarAddressBar = findViewById(R.id.toolbar_address_bar);
        layoutFindInPage = findViewById(R.id.layout_find_in_page);
        centerContainer = findViewById(R.id.center_container);
        layoutTabCrashed = findViewById(R.id.layout_tab_crashed);
        layoutOmniboxDropdown = findViewById(R.id.layout_omnibox_dropdown);
        btnOmniboxPasteGo = findViewById(R.id.btn_omnibox_paste_go);
        btnOmniboxCopyUrl = findViewById(R.id.btn_omnibox_copy_url);

        if (swipeRefresh != null) {
            swipeRefresh.setEnabled(prefManager.isPullToRefresh());
            swipeRefresh.setColorSchemeResources(R.color.colorAccent);
            // Prevent accidental pull-to-refresh while scrolling up inside a webpage
            swipeRefresh.setOnChildScrollUpCallback((parent, child) -> controller.canWebViewScrollUp());
            swipeRefresh.setOnRefreshListener(() -> {
                WebView web = controller.getTabManager().getCurrentWebView();
                if (web != null) web.reload();
                else swipeRefresh.setRefreshing(false);
            });
        }

        if (btnBack != null) btnBack.setOnClickListener(v -> controller.goBack());
        if (btnForward != null) btnForward.setOnClickListener(v -> controller.goForward());
        if (btnRefresh != null) btnRefresh.setOnClickListener(v -> controller.reloadOrStop());
        if (btnSslLock != null) btnSslLock.setOnClickListener(v -> showPrivacyDashboard());

        View btnReloadCrashed = findViewById(R.id.btn_reload_crashed_tab);
        if (btnReloadCrashed != null) btnReloadCrashed.setOnClickListener(v -> controller.reloadCrashedCurrentTab());

        View btnTabs = findViewById(R.id.btn_tabs_layout);
        if (btnTabs != null) btnTabs.setOnClickListener(v -> showTabsManagerDialog());

        View btnOverflow = findViewById(R.id.btn_overflow);
        if (btnOverflow != null) btnOverflow.setOnClickListener(v -> showBraveMenu());

        setupOmnibox();
        setupHomeScreen();
    }

    private void setupOmnibox() {
        RecyclerView rvSuggestions = findViewById(R.id.recycler_omnibox_suggestions);
        if (rvSuggestions != null) {
            rvSuggestions.setLayoutManager(new LinearLayoutManager(this));
            suggestionsAdapter = new OmniboxSuggestionsAdapter(new OmniboxSuggestionsAdapter.OnSuggestionClickListener() {
                @Override public void onSuggestionClick(OmniboxSuggestionProvider.Suggestion s) {
                    hideOmniboxDropdown();
                    controller.loadUrlOrSearch(s.url);
                }

                @Override public void onSuggestionFill(OmniboxSuggestionProvider.Suggestion s) {
                    if (editUrl != null) {
                        editUrl.setText(s.url);
                        editUrl.setSelection(editUrl.getText().length());
                    }
                }
            });
            rvSuggestions.setAdapter(suggestionsAdapter);
        }

        if (btnOmniboxPasteGo != null) {
            btnOmniboxPasteGo.setOnClickListener(v -> {
                String clip = getClipboardText();
                if (clip != null && !clip.isEmpty()) {
                    hideOmniboxDropdown();
                    controller.loadUrlOrSearch(clip);
                }
            });
        }

        if (btnOmniboxCopyUrl != null) {
            btnOmniboxCopyUrl.setOnClickListener(v -> {
                WebView web = controller.getTabManager().getCurrentWebView();
                if (web != null && web.getUrl() != null) {
                    copyToClipboard("URL", web.getUrl());
                    Toast.makeText(this, R.string.url_copied, Toast.LENGTH_SHORT).show();
                }
                hideOmniboxDropdown();
            });
        }

        if (editUrl != null) {
            editUrl.setOnEditorActionListener((v, actionId, event) -> {
                if (actionId == EditorInfo.IME_ACTION_GO
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                    String input = editUrl.getText().toString().trim();
                    hideOmniboxDropdown();
                    controller.loadUrlOrSearch(input);
                    return true;
                }
                return false;
            });

            editUrl.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) {
                    WebView web = controller.getTabManager().getCurrentWebView();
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
                    pendingSuggestionRunnable = () -> controller.querySuggestions(q, (query, list) -> {
                        if (suggestionsAdapter != null) suggestionsAdapter.submitList(list);
                    });
                    uiHandler.postDelayed(pendingSuggestionRunnable, 120);
                }
                @Override public void afterTextChanged(Editable s) {}
            });
        }

        if (btnClearUrl != null && editUrl != null) {
            btnClearUrl.setOnClickListener(v -> editUrl.setText(""));
        }
    }

    private void observeViewModel() {
        viewModel.getShortcuts().observe(this, items -> {
            shortcutsList.clear();
            if (items != null) shortcutsList.addAll(items);
            if (shortcutsAdapter != null) shortcutsAdapter.notifyDataSetChanged();
            if (layoutHomeEmptyState != null) {
                layoutHomeEmptyState.setVisibility(shortcutsList.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
        viewModel.refreshHomeData();
    }

    private void applyToolbarPosition() {
        if (topBarContainer == null || centerContainer == null || layoutOmniboxDropdown == null) return;
        boolean bottom = prefManager.getToolbarPosition() == 1;

        RelativeLayout.LayoutParams barParams = (RelativeLayout.LayoutParams) topBarContainer.getLayoutParams();
        RelativeLayout.LayoutParams centerParams = (RelativeLayout.LayoutParams) centerContainer.getLayoutParams();
        RelativeLayout.LayoutParams dropParams = (RelativeLayout.LayoutParams) layoutOmniboxDropdown.getLayoutParams();

        barParams.removeRule(RelativeLayout.ALIGN_PARENT_TOP);
        barParams.removeRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        centerParams.removeRule(RelativeLayout.BELOW);
        centerParams.removeRule(RelativeLayout.ABOVE);
        dropParams.removeRule(RelativeLayout.BELOW);
        dropParams.removeRule(RelativeLayout.ABOVE);

        if (bottom) {
            barParams.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            centerParams.addRule(RelativeLayout.ABOVE, R.id.top_bar_container);
            dropParams.addRule(RelativeLayout.ABOVE, R.id.top_bar_container);
        } else {
            barParams.addRule(RelativeLayout.ALIGN_PARENT_TOP);
            centerParams.addRule(RelativeLayout.BELOW, R.id.top_bar_container);
            dropParams.addRule(RelativeLayout.BELOW, R.id.top_bar_container);
        }
        topBarContainer.setLayoutParams(barParams);
        centerContainer.setLayoutParams(centerParams);
        layoutOmniboxDropdown.setLayoutParams(dropParams);
    }

    // ==================== BrowserController.UiCallbacks ====================

    @Override
    public void onTabAttached(WebTab tab) {
        if (webViewContainer == null || tab == null) return;
        webViewContainer.removeAllViews();
        WebView web = tab.getWebView();
        if (web != null) {
            if (web.getParent() instanceof ViewGroup) {
                ((ViewGroup) web.getParent()).removeView(web);
            }
            webViewContainer.addView(web);
            updateAddressBar(tab.getUrl());
            updateHomeVisibility(tab.getUrl());
        }
        if (layoutTabCrashed != null) {
            layoutTabCrashed.setVisibility(tab.isCrashed() ? View.VISIBLE : View.GONE);
        }
        applyPrivateToolbarTheme(tab.isIncognito());
        updateNavButtons();
        updateTabCount();
    }

    private void applyPrivateToolbarTheme(boolean isPrivate) {
        if (toolbarAddressBar == null) return;
        if (isPrivate) {
            toolbarAddressBar.setBackgroundColor(ContextCompat.getColor(this, R.color.incognitoBackground));
        } else {
            android.util.TypedValue tv = new android.util.TypedValue();
            getTheme().resolveAttribute(R.attr.colorSurfaceBackground, tv, true);
            toolbarAddressBar.setBackgroundColor(tv.data);
        }
    }

    @Override
    public void onPageStarted(WebTab tab, String url) {
        updateRefreshStopIcon();
        updateHomeVisibility(url);
        updateAddressBar(url);
        updateNavButtons();
        if (layoutTabCrashed != null) layoutTabCrashed.setVisibility(View.GONE);
    }

    @Override
    public void onPageFinished(WebTab tab, String url, String title) {
        updateRefreshStopIcon();
        if (swipeRefresh != null) swipeRefresh.setRefreshing(false);
        updateAddressBar(url);
        updateNavButtons();
        viewModel.checkBookmarked(url);
    }

    @Override
    public void onUrlChanged(WebTab tab, String url, String title) {
        updateAddressBar(url);
        updateHomeVisibility(url);
        updateNavButtons();
    }

    @Override
    public void onProgressChanged(WebTab tab, int newProgress) {
        if (progressBar == null) return;
        if (newProgress < 100) {
            progressBar.setVisibility(View.VISIBLE);
            progressBar.setAlpha(1f);
        }
        if (progressAnimator != null) progressAnimator.cancel();
        progressAnimator = ObjectAnimator.ofInt(progressBar, "progress", progressBar.getProgress(), newProgress);
        progressAnimator.setDuration(150);
        progressAnimator.setInterpolator(new DecelerateInterpolator());
        progressAnimator.start();
        if (newProgress == 100) {
            progressBar.animate().alpha(0f).setDuration(200).withEndAction(() -> {
                progressBar.setVisibility(View.GONE);
                progressBar.setProgress(0);
            }).start();
        }
    }

    @Override
    public void onTabCrashed(WebTab tab) {
        if (layoutTabCrashed != null) layoutTabCrashed.setVisibility(View.VISIBLE);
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
    public void onLaunchFileChooser(Intent chooserIntent, ValueCallback<Uri[]> callback, Uri cameraUri) {
        if (filePathCallback != null) filePathCallback.onReceiveValue(null);
        filePathCallback = callback;
        cameraPhotoUri = cameraUri;
        startActivityForResult(chooserIntent, REQUEST_FILE_CHOOSER);
    }

    @Override
    public void onLongPressContextMenu(int hitType, String extra) {
        if (extra == null || extra.isEmpty() || isFinishing() || isDestroyed()) return;
        boolean isImage = hitType == WebView.HitTestResult.IMAGE_TYPE || hitType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE;
        BottomSheetContextMenuDialog dialog = BottomSheetContextMenuDialog.newInstance("Link", extra, isImage);
        dialog.setOnContextMenuActionListener(new BottomSheetContextMenuDialog.OnContextMenuActionListener() {
            @Override public void onOpenLink(String url) { controller.loadUrlOrSearch(url); }
            @Override public void onOpenInNewTab(String url) { controller.createAndSelectTab(url, false); }
            @Override public void onOpenInPrivateTab(String url) { controller.createAndSelectTab(url, true); }
            @Override public void onCopyLink(String url) {
                copyToClipboard("URL", url);
                Toast.makeText(MainActivity.this, R.string.url_copied, Toast.LENGTH_SHORT).show();
            }
            @Override public void onDownloadMedia(String url) {
                String mime = isImage ? "image/*" : null;
                controller.getDownloadController().startDownload(url, null, null, mime, null);
            }
            @Override public void onShareMedia(String url) { shareUrl(url); }
        });
        dialog.show(getSupportFragmentManager(), "ContextMenu");
    }

    @Override
    public void onScrollDirection(boolean scrollingDown, int scrollY) {
        if (topBarContainer == null || prefManager.isHeaderHiddenManual()) return;
        if (scrollingDown && !isBarsHidden) {
            isBarsHidden = true;
            float offset = prefManager.getToolbarPosition() == 1 ? topBarContainer.getHeight() : -topBarContainer.getHeight();
            topBarContainer.animate().translationY(offset).setDuration(150).start();
        } else if (!scrollingDown && isBarsHidden) {
            isBarsHidden = false;
            topBarContainer.animate().translationY(0).setDuration(150).start();
        }
    }

    @Override
    public void onVisitRecorded(String title, String url) {
        viewModel.recordVisit(title, url);
    }

    // ==================== UI Helpers ====================

    private void updateNavButtons() {
        if (btnBack != null) {
            boolean canBack = controller.canGoBack();
            btnBack.setEnabled(canBack);
            btnBack.setAlpha(canBack ? 1f : 0.35f);
        }
        if (btnForward != null) {
            boolean canFwd = controller.canGoForward();
            btnForward.setEnabled(canFwd);
            btnForward.setAlpha(canFwd ? 1f : 0.35f);
        }
    }

    private void updateRefreshStopIcon() {
        if (btnRefresh != null) {
            btnRefresh.setImageResource(controller.isPageLoading() ? R.drawable.ic_close : R.drawable.ic_refresh);
        }
    }

    private void updateTabCount() {
        if (txtTabCount != null) {
            txtTabCount.setText(String.valueOf(controller.getTabManager().getTabCount()));
        }
    }

    private void updateHomeVisibility(String url) {
        boolean isHome = url == null || url.trim().isEmpty() || "about:blank".equalsIgnoreCase(url);
        if (homeScreenLayout != null) {
            homeScreenLayout.setVisibility(isHome ? View.VISIBLE : View.GONE);
            if (isHome) {
                WebTab cur = controller.getTabManager().getCurrentTab();
                boolean isPriv = cur != null && cur.isIncognito();
                View reg = homeScreenLayout.findViewById(R.id.layout_ntp_regular);
                View priv = homeScreenLayout.findViewById(R.id.layout_ntp_private);
                if (reg != null) reg.setVisibility(isPriv ? View.GONE : View.VISIBLE);
                if (priv != null) priv.setVisibility(isPriv ? View.VISIBLE : View.GONE);
            }
        }
        if (swipeRefresh != null) swipeRefresh.setVisibility(isHome ? View.GONE : View.VISIBLE);
        if (isHome) {
            isBarsHidden = false;
            if (topBarContainer != null) topBarContainer.animate().translationY(0).setDuration(120).start();
            viewModel.refreshHomeData();
        }
    }

    private void updateAddressBar(String url) {
        if (editUrl == null || editUrl.hasFocus()) return;
        if (url == null || url.trim().isEmpty() || "about:blank".equalsIgnoreCase(url)) {
            editUrl.setText("");
            updateSslIcon("about:blank");
            return;
        }
        editUrl.setText(prefManager.isShowUrlScheme() ? url : WebUtils.formatUrlForDisplay(url));
        updateSslIcon(url);
    }

    private void updateSslIcon(String url) {
        if (btnSslLock == null) return;
        if (url == null || url.isEmpty() || "about:blank".equals(url)) {
            btnSslLock.setVisibility(View.GONE);
            return;
        }
        btnSslLock.setVisibility(View.VISIBLE);
        boolean secure = url.startsWith("https://");
        btnSslLock.setImageResource(secure ? R.drawable.ic_lock : R.drawable.ic_warning);
        btnSslLock.setColorFilter(ContextCompat.getColor(this, secure ? R.color.colorSuccess : R.color.colorError));
    }

    private void showOmniboxDropdown() {
        if (layoutOmniboxDropdown == null) return;
        layoutOmniboxDropdown.setVisibility(View.VISIBLE);
        String clip = getClipboardText();
        if (btnOmniboxPasteGo != null) {
            btnOmniboxPasteGo.setVisibility(clip != null && !clip.isEmpty() ? View.VISIBLE : View.GONE);
        }
        WebView web = controller.getTabManager().getCurrentWebView();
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

    // ==================== Brave-Style Menu ====================

    private void showBraveMenu() {
        if (isFinishing() || isDestroyed()) return;
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = getLayoutInflater().inflate(R.layout.dialog_menu_overflow, null);
        sheet.setContentView(v);

        WebTab currentTab = controller.getTabManager().getCurrentTab();
        WebView currentWeb = controller.getTabManager().getCurrentWebView();
        String currentUrl = currentWeb != null ? currentWeb.getUrl() : null;

        SwitchCompat switchDesktop = v.findViewById(R.id.switch_desktop_site);
        if (switchDesktop != null && currentTab != null) {
            switchDesktop.setChecked(currentTab.isDesktopMode());
        }

        View qFwd = v.findViewById(R.id.menu_quick_forward);
        if (qFwd != null) {
            boolean canFwd = controller.canGoForward();
            qFwd.setEnabled(canFwd);
            qFwd.setAlpha(canFwd ? 1f : 0.35f);
            qFwd.setOnClickListener(view -> { sheet.dismiss(); controller.goForward(); });
        }
        bindClick(v, R.id.menu_quick_bookmark, () -> {
            sheet.dismiss();
            if (currentWeb != null && currentUrl != null && !"about:blank".equals(currentUrl)) {
                viewModel.toggleBookmark(currentWeb.getTitle(), currentUrl);
                Toast.makeText(this, R.string.bookmark_added, Toast.LENGTH_SHORT).show();
            }
        });
        bindClick(v, R.id.menu_quick_download, () -> { sheet.dismiss(); BrowserNavigator.openDownloads(this); });
        bindClick(v, R.id.menu_quick_refresh, () -> { sheet.dismiss(); if (currentWeb != null) currentWeb.reload(); });

        bindClick(v, R.id.menu_new_tab, () -> { sheet.dismiss(); controller.createAndSelectTab("about:blank", false); });
        bindClick(v, R.id.menu_new_private_tab, () -> { sheet.dismiss(); controller.createAndSelectTab("about:blank", true); });
        bindClick(v, R.id.menu_bookmarks, () -> { sheet.dismiss(); BrowserNavigator.openBookmarks(this); });
        bindClick(v, R.id.menu_history, () -> { sheet.dismiss(); BrowserNavigator.openHistory(this); });
        bindClick(v, R.id.menu_downloads, () -> { sheet.dismiss(); BrowserNavigator.openDownloads(this); });
        bindClick(v, R.id.menu_share, () -> { sheet.dismiss(); if (currentUrl != null && !"about:blank".equals(currentUrl)) shareUrl(currentUrl); });
        bindClick(v, R.id.menu_find_in_page, () -> { sheet.dismiss(); showInlineFindInPage(); });
        bindClick(v, R.id.menu_add_to_home, () -> {
            sheet.dismiss();
            if (currentWeb != null && currentUrl != null && !"about:blank".equals(currentUrl)) {
                WebUtils.createPwaShortcut(this, currentWeb.getTitle(), currentUrl, currentWeb.getFavicon());
                Toast.makeText(this, "Added to Home Screen", Toast.LENGTH_SHORT).show();
            }
        });
        bindClick(v, R.id.menu_desktop_site, () -> { sheet.dismiss(); controller.toggleDesktopMode(); });
        bindClick(v, R.id.menu_translate, () -> {
            sheet.dismiss();
            if (currentWeb != null && currentUrl != null && !"about:blank".equals(currentUrl)) {
                currentWeb.loadUrl(WebUtils.getTranslateUrl(currentUrl));
            }
        });
        bindClick(v, R.id.menu_print, () -> { sheet.dismiss(); printCurrentPage(); });
        bindClick(v, R.id.menu_settings, () -> { sheet.dismiss(); BrowserNavigator.openSettings(this); });

        sheet.show();
    }

    private void printCurrentPage() {
        WebView web = controller.getTabManager().getCurrentWebView();
        if (web == null) return;
        PrintManager pm = (PrintManager) getSystemService(Context.PRINT_SERVICE);
        if (pm != null) {
            String jobName = "DeerOne_" + (web.getTitle() != null ? web.getTitle() : "Page");
            PrintDocumentAdapter adapter = web.createPrintDocumentAdapter(jobName);
            pm.print(jobName, adapter, new PrintAttributes.Builder().build());
        }
    }

    // ==================== Home Screen ====================

    private void setupHomeScreen() {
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

        View btnHomeVoice = homeScreenLayout.findViewById(R.id.btn_home_voice);
        if (btnHomeVoice != null) btnHomeVoice.setOnClickListener(v -> launchVoiceSearch());

        bindClick(homeScreenLayout, R.id.shortcut_bookmarks, () -> startActivityForResult(new Intent(this, BookmarksActivity.class), REQUEST_BOOKMARKS));
        bindClick(homeScreenLayout, R.id.shortcut_history, () -> startActivityForResult(new Intent(this, HistoryActivity.class), REQUEST_HISTORY));
        bindClick(homeScreenLayout, R.id.shortcut_downloads, () -> startActivity(new Intent(this, DownloadsActivity.class)));
        bindClick(homeScreenLayout, R.id.shortcut_settings, () -> startActivity(new Intent(this, SettingsActivity.class)));
        bindClick(homeScreenLayout, R.id.btn_add_custom_shortcut, this::showAddShortcutDialog);

        RecyclerView rvShortcuts = homeScreenLayout.findViewById(R.id.recycler_custom_shortcuts);
        layoutHomeEmptyState = homeScreenLayout.findViewById(R.id.layout_home_empty_state);
        if (rvShortcuts != null) {
            rvShortcuts.setLayoutManager(new GridLayoutManager(this, 4));
            shortcutsAdapter = new ShortcutsAdapter(shortcutsList, new ShortcutsAdapter.OnShortcutClickListener() {
                @Override public void onShortcutClick(ShortcutItem item) { controller.loadUrlOrSearch(item.getUrl()); }
                @Override public void onShortcutLongClick(ShortcutItem item) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle("Remove Shortcut?")
                            .setMessage("Remove " + item.getTitle() + "?")
                            .setPositiveButton("Remove", (d, w) -> AppExecutors.getInstance().diskIO().execute(() -> {
                                DatabaseHelper.getInstance(MainActivity.this).deleteShortcut(item.getId());
                                viewModel.refreshHomeData();
                            }))
                            .setNegativeButton("Cancel", null)
                            .show();
                }
            });
            rvShortcuts.setAdapter(shortcutsAdapter);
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
                            DatabaseHelper.getInstance(this).addShortcut(new ShortcutItem(t, full));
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
            voiceIntent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Search...");
            startActivityForResult(voiceIntent, REQUEST_VOICE_SEARCH);
        } catch (Exception e) {
            Toast.makeText(this, "Voice search unavailable", Toast.LENGTH_SHORT).show();
        }
    }

    // ==================== Tab Switcher ====================

    private void showTabsManagerDialog() {
        if (isFinishing() || isDestroyed()) return;
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_tabs, null);
        dialog.setContentView(view);

        TabManager tabManager = controller.getTabManager();
        RecyclerView recyclerTabs = view.findViewById(R.id.recycler_tabs);
        TextView btnFilterAll = view.findViewById(R.id.tab_filter_all);
        TextView btnFilterPrivate = view.findViewById(R.id.tab_filter_private);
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
            @Override public void onTabSelect(int position) {
                controller.selectTab(position);
                dialog.dismiss();
            }

            @Override public void onTabClose(int position) {
                closeTabWithUndo(position, view);
                if (tabManager.getTabCount() == 0) {
                    controller.createAndSelectTab("about:blank", false);
                    dialog.dismiss();
                } else {
                    adapterHolder[0].notifyDataSetChanged();
                    updateTabCount();
                }
            }

            @Override public void onTabOptions(int position, View anchor) {
                showTabItemOptions(position, anchor, () -> adapterHolder[0].notifyDataSetChanged());
            }
        });
        adapter.setActiveTabIndex(tabManager.getCurrentTabIndex());
        adapter.setGridMode(isGrid[0]);
        adapterHolder[0] = adapter;
        recyclerTabs.setAdapter(adapter);

        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN | ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT,
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder target) {
                int from = vh.getAdapterPosition();
                int to = target.getAdapterPosition();
                tabManager.moveTab(from, to);
                adapter.notifyItemMoved(from, to);
                return true;
            }

            @Override public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int dir) {
                closeTabWithUndo(vh.getAdapterPosition(), view);
                if (tabManager.getTabCount() == 0) {
                    controller.createAndSelectTab("about:blank", false);
                    dialog.dismiss();
                } else {
                    adapter.notifyDataSetChanged();
                    updateTabCount();
                }
            }
        }).attachToRecyclerView(recyclerTabs);

        btnToggleLayout.setText(isGrid[0] ? "List" : "Grid");
        btnToggleLayout.setOnClickListener(v -> {
            isGrid[0] = !isGrid[0];
            prefManager.setTabViewMode(isGrid[0] ? 0 : 1);
            recyclerTabs.setLayoutManager(isGrid[0] ? new GridLayoutManager(this, 2) : new LinearLayoutManager(this));
            adapter.setGridMode(isGrid[0]);
            btnToggleLayout.setText(isGrid[0] ? "List" : "Grid");
        });

        if (btnFilterAll != null && btnFilterPrivate != null) {
            btnFilterAll.setOnClickListener(v -> {
                btnFilterAll.setTextColor(ContextCompat.getColor(this, R.color.colorAccent));
                btnFilterPrivate.setTextColor(ContextCompat.getColor(this, R.color.textSecondary));
                for (int i = 0; i < tabManager.getTabCount(); i++) {
                    if (!tabManager.getTabs().get(i).isIncognito()) {
                        recyclerTabs.scrollToPosition(i);
                        break;
                    }
                }
            });
            btnFilterPrivate.setOnClickListener(v -> {
                btnFilterPrivate.setTextColor(ContextCompat.getColor(this, R.color.incognito_accent));
                btnFilterAll.setTextColor(ContextCompat.getColor(this, R.color.textSecondary));
                boolean found = false;
                for (int i = 0; i < tabManager.getTabCount(); i++) {
                    if (tabManager.getTabs().get(i).isIncognito()) {
                        recyclerTabs.scrollToPosition(i);
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    controller.createAndSelectTab("about:blank", true);
                    dialog.dismiss();
                }
            });
        }

        btnRecentlyClosed.setOnClickListener(v -> showRecentlyClosedDialog(dialog));
        btnAdd.setOnClickListener(v -> { controller.createAndSelectTab("about:blank", false); dialog.dismiss(); });
        btnClose.setOnClickListener(v -> dialog.dismiss());
        if (btnCloseAll != null) {
            btnCloseAll.setOnClickListener(v -> {
                tabManager.closeAllTabs(false);
                if (tabManager.getTabCount() == 0) controller.createAndSelectTab("about:blank", false);
                else onTabAttached(tabManager.getCurrentTab());
                dialog.dismiss();
            });
        }
        if (btnIncognito != null) {
            btnIncognito.setOnClickListener(v -> {
                controller.createAndSelectTab("about:blank", true);
                dialog.dismiss();
            });
        }
        dialog.show();
    }

    private void closeTabWithUndo(int position, View anchorView) {
        TabManager tabManager = controller.getTabManager();
        TabManager.ClosedTabEntry closed = tabManager.closeTab(position);
        if (tabManager.getTabCount() > 0) onTabAttached(tabManager.getCurrentTab());
        if (closed != null) {
            Snackbar.make(anchorView, "Tab closed", Snackbar.LENGTH_LONG)
                    .setAction("UNDO", v -> {
                        WebTab restored = tabManager.restoreLastClosedTab();
                        if (restored != null) {
                            controller.selectTab(tabManager.getTabCount() - 1);
                        }
                    }).show();
        }
    }

    private void showRecentlyClosedDialog(BottomSheetDialog parentDialog) {
        List<TabManager.ClosedTabEntry> list = controller.getTabManager().getRecentlyClosed();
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
                    controller.createAndSelectTab(entry.url, entry.isIncognito);
                    parentDialog.dismiss();
                }).show();
    }

    private void showTabItemOptions(int position, View anchor, Runnable onUpdated) {
        TabManager tabManager = controller.getTabManager();
        if (position < 0 || position >= tabManager.getTabCount()) return;
        WebTab tab = tabManager.getTabs().get(position);
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add(0, 1, 0, tab.isPinned() ? "Unpin Tab" : "Pin Tab");
        menu.getMenu().add(0, 2, 1, tab.isMuted() ? "Unmute Tab" : "Mute Tab");
        menu.getMenu().add(0, 3, 2, "Duplicate Tab");
        menu.getMenu().add(0, 4, 3, tab.getGroupName() == null ? "Add to Tab Group" : "Remove from Group");
        menu.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: tab.setPinned(!tab.isPinned()); onUpdated.run(); return true;
                case 2:
                    tab.setMuted(!tab.isMuted());
                    if (tab.getWebView() != null) {
                        tab.getWebView().evaluateJavascript(WebUtils.getMuteMediaScript(tab.isMuted()), null);
                    }
                    onUpdated.run();
                    return true;
                case 3:
                    tabManager.duplicateTab(position);
                    controller.selectTab(tabManager.getTabCount() - 1);
                    onUpdated.run();
                    return true;
                case 4:
                    if (tab.getGroupName() != null) {
                        tab.setGroupId(null);
                        tab.setGroupName(null);
                        onUpdated.run();
                    } else {
                        EditText input = new EditText(this);
                        input.setHint("Group name");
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

    // ==================== Find & Shields Dialogs ====================

    private void showInlineFindInPage() {
        if (layoutFindInPage == null || toolbarAddressBar == null) return;
        toolbarAddressBar.setVisibility(View.GONE);
        layoutFindInPage.setVisibility(View.VISIBLE);

        EditText editQuery = layoutFindInPage.findViewById(R.id.edit_find_query);
        TextView txtCount = layoutFindInPage.findViewById(R.id.txt_find_count);
        ImageButton btnPrev = layoutFindInPage.findViewById(R.id.btn_find_prev);
        ImageButton btnNext = layoutFindInPage.findViewById(R.id.btn_find_next);
        ImageButton btnClose = layoutFindInPage.findViewById(R.id.btn_find_close);

        WebView currentWeb = controller.getTabManager().getCurrentWebView();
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

        editQuery.setText("");
        editQuery.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.showSoftInput(editQuery, InputMethodManager.SHOW_IMPLICIT);

        editQuery.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (currentWeb != null) currentWeb.findAllAsync(s.toString());
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        btnPrev.setOnClickListener(v -> { if (currentWeb != null) currentWeb.findNext(false); });
        btnNext.setOnClickListener(v -> { if (currentWeb != null) currentWeb.findNext(true); });
        btnClose.setOnClickListener(v -> closeInlineFindInPage());
    }

    private void closeInlineFindInPage() {
        if (layoutFindInPage == null || toolbarAddressBar == null) return;
        WebView currentWeb = controller.getTabManager().getCurrentWebView();
        if (currentWeb != null) {
            currentWeb.clearMatches();
            currentWeb.setFindListener(null);
        }
        layoutFindInPage.setVisibility(View.GONE);
        toolbarAddressBar.setVisibility(View.VISIBLE);
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(layoutFindInPage.getWindowToken(), 0);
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

        WebView currentWeb = controller.getTabManager().getCurrentWebView();
        WebTab currentTab = controller.getTabManager().getCurrentTab();
        String url = currentWeb != null ? currentWeb.getUrl() : "";
        String host = WebUtils.formatUrlForDisplay(url);
        if (txtHostname != null) txtHostname.setText(host.isEmpty() ? "New Tab" : host);

        SwitchMaterial swSiteShields = view.findViewById(R.id.sw_site_shields);
        if (swSiteShields != null) {
            swSiteShields.setEnabled(!host.isEmpty());
            swSiteShields.setChecked(!prefManager.isSiteShieldsDisabled(host));
            swSiteShields.setOnCheckedChangeListener((btn, isChecked) -> {
                prefManager.setSiteShieldsDisabled(host, !isChecked);
                if (currentWeb != null) currentWeb.reload();
            });
        }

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

    // ==================== Utilities & Lifecycle ====================

    private void shareUrl(String url) {
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_TEXT, url);
        startActivity(Intent.createChooser(share, "Share Page"));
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

    @Override
    protected void onResume() {
        super.onResume();
        applyToolbarPosition();
        if (swipeRefresh != null) swipeRefresh.setEnabled(prefManager.isPullToRefresh());
        controller.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        controller.onPause();
    }

    @Override
    protected void onDestroy() {
        uiHandler.removeCallbacksAndMessages(null);
        if (filePathCallback != null) {
            filePathCallback.onReceiveValue(null);
            filePathCallback = null;
        }
        if (webViewContainer != null) webViewContainer.removeAllViews();
        controller.onDestroy();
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
        } else if ((requestCode == REQUEST_BOOKMARKS || requestCode == REQUEST_HISTORY)
                && resultCode == RESULT_OK && data != null) {
            String urls = data.getStringExtra("urls");
            if (urls != null && !urls.isEmpty()) {
                for (String u : urls.split(";;;")) {
                    if (!u.trim().isEmpty()) controller.createAndSelectTab(u.trim(), false);
                }
            } else {
                String url = data.getStringExtra("url");
                if (url != null) controller.loadUrlOrSearch(url);
            }
        } else if (requestCode == REQUEST_VOICE_SEARCH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) controller.loadUrlOrSearch(matches.get(0));
        }
    }

    @Override
    public void onBackPressed() {
        if (layoutFindInPage != null && layoutFindInPage.getVisibility() == View.VISIBLE) {
            closeInlineFindInPage();
            return;
        }
        if (layoutOmniboxDropdown != null && layoutOmniboxDropdown.getVisibility() == View.VISIBLE) {
            hideOmniboxDropdown();
            return;
        }
        if (customView != null) {
            WebView web = controller.getTabManager().getCurrentWebView();
            if (web != null && web.getWebChromeClient() != null) {
                web.getWebChromeClient().onHideCustomView();
            }
            return;
        }
        if (controller.canGoBack()) {
            controller.goBack();
            return;
        }
        WebView current = controller.getTabManager().getCurrentWebView();
        if (current != null && current.getUrl() != null && !"about:blank".equals(current.getUrl())) {
            controller.loadUrlOrSearch("about:blank");
            return;
        }
        if (backPressedTime + 2000 > System.currentTimeMillis()) {
            super.onBackPressed();
        } else {
            Toast.makeText(this, "Press back again to exit", Toast.LENGTH_SHORT).show();
            backPressedTime = System.currentTimeMillis();
        }
    }

    @Override
    protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && prefManager.isAutoPipEnabled()) {
            if (customViewContainer != null && customViewContainer.getVisibility() == View.VISIBLE) {
                try {
                    enterPictureInPictureMode(new PictureInPictureParams.Builder()
                            .setAspectRatio(new Rational(16, 9)).build());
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
