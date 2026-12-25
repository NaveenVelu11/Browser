package com.naveen.browser.browser;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Parcel;
import android.view.View;
import android.webkit.WebView;

import com.naveen.browser.model.WebTab;
import com.naveen.browser.utils.PreferenceManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Manages browser tabs with support for 100+ tabs via background WebView suspension,
 * disk-backed session persistence (preventing Binder TransactionTooLargeException),
 * pinned tabs, tab groups, undo-close stack, drag-reordering, and preview thumbnails.
 */
public class TabManager {

    private static final int MAX_LIVE_WEBVIEWS = 6;
    private static final int MAX_RECENTLY_CLOSED = 20;

    public static final class ClosedTabEntry {
        public final String title;
        public final String url;
        public final boolean isIncognito;
        public final boolean isDesktopMode;

        public ClosedTabEntry(String title, String url, boolean isIncognito, boolean isDesktopMode) {
            this.title = title;
            this.url = url;
            this.isIncognito = isIncognito;
            this.isDesktopMode = isDesktopMode;
        }
    }

    public interface TabFactory {
        WebView createConfiguredWebView(WebTab tab);
    }

    private final Context context;
    private final PreferenceManager prefManager;
    private final List<WebTab> tabs = new ArrayList<>();
    private final Deque<ClosedTabEntry> recentlyClosed = new ArrayDeque<>();
    private int currentTabIndex = -1;
    private TabFactory tabFactory;

    public TabManager(Context context, PreferenceManager prefManager) {
        this.context = context.getApplicationContext();
        this.prefManager = prefManager;
    }

    public void setTabFactory(TabFactory tabFactory) {
        this.tabFactory = tabFactory;
    }

    public List<WebTab> getTabs() {
        return tabs;
    }

    public int getTabCount() {
        return tabs.size();
    }

    public int getCurrentTabIndex() {
        return currentTabIndex;
    }

    public WebTab getCurrentTab() {
        if (currentTabIndex >= 0 && currentTabIndex < tabs.size()) {
            return tabs.get(currentTabIndex);
        }
        return null;
    }

    public WebView getCurrentWebView() {
        WebTab tab = getCurrentTab();
        return tab != null ? tab.getWebView() : null;
    }

    public List<ClosedTabEntry> getRecentlyClosed() {
        return new ArrayList<>(recentlyClosed);
    }

    public WebTab createTab(String title, String url, boolean isIncognito, boolean isDesktopMode) {
        WebTab tab = new WebTab(UUID.randomUUID().toString(), title, url, null, isIncognito);
        tab.setDesktopMode(isDesktopMode);
        if (tabFactory != null) {
            tab.setWebView(tabFactory.createConfiguredWebView(tab));
        }
        tabs.add(tab);
        prefManager.incrementTabsOpened();
        return tab;
    }

    public WebTab selectTab(int index) {
        if (index < 0 || index >= tabs.size()) return null;

        // Capture thumbnail of outgoing tab before switching
        WebTab previous = getCurrentTab();
        if (previous != null && previous != tabs.get(index)) {
            captureThumbnail(previous);
        }

        currentTabIndex = index;
        WebTab target = tabs.get(index);
        target.touch();

        // Wake up suspended or crashed tab transparently
        if (target.isSuspended() || target.getWebView() == null) {
            restoreSuspendedTab(target);
        }

        if (prefManager.isTabSuspensionEnabled()) {
            suspendExcessBackgroundTabs();
        }
        return target;
    }

    public WebTab duplicateTab(int index) {
        if (index < 0 || index >= tabs.size()) return null;
        WebTab src = tabs.get(index);
        WebTab copy = createTab(src.getTitle(), src.getUrl(), src.isIncognito(), src.isDesktopMode());
        copy.setGroupId(src.getGroupId());
        copy.setGroupName(src.getGroupName());
        copy.setGroupColor(src.getGroupColor());
        if (copy.getWebView() != null && src.getUrl() != null && !src.getUrl().equals("about:blank")) {
            copy.getWebView().loadUrl(src.getUrl());
        }
        return copy;
    }

    public void moveTab(int fromPosition, int toPosition) {
        if (fromPosition < 0 || fromPosition >= tabs.size()
                || toPosition < 0 || toPosition >= tabs.size() || fromPosition == toPosition) {
            return;
        }
        WebTab current = getCurrentTab();
        if (fromPosition < toPosition) {
            for (int i = fromPosition; i < toPosition; i++) {
                Collections.swap(tabs, i, i + 1);
            }
        } else {
            for (int i = fromPosition; i > toPosition; i--) {
                Collections.swap(tabs, i, i - 1);
            }
        }
        if (current != null) {
            currentTabIndex = tabs.indexOf(current);
        }
    }

    public ClosedTabEntry closeTab(int index) {
        if (index < 0 || index >= tabs.size()) return null;
        WebTab tab = tabs.get(index);
        ClosedTabEntry closedEntry = null;
        if (!tab.isIncognito()) {
            closedEntry = new ClosedTabEntry(tab.getTitle(), tab.getUrl(), false, tab.isDesktopMode());
            recentlyClosed.addFirst(closedEntry);
            while (recentlyClosed.size() > MAX_RECENTLY_CLOSED) {
                recentlyClosed.removeLast();
            }
        }
        destroyTabWebView(tab);
        deleteTabStateFile(tab.getId());
        tabs.remove(index);

        if (tabs.isEmpty()) {
            currentTabIndex = -1;
        } else if (currentTabIndex >= tabs.size()) {
            currentTabIndex = tabs.size() - 1;
        } else if (index < currentTabIndex) {
            currentTabIndex--;
        }
        return closedEntry;
    }

    public WebTab restoreLastClosedTab() {
        ClosedTabEntry entry = recentlyClosed.pollFirst();
        if (entry == null) return null;
        WebTab tab = createTab(entry.title, entry.url, entry.isIncognito, entry.isDesktopMode);
        if (tab.getWebView() != null && entry.url != null && !entry.url.equals("about:blank")) {
            tab.getWebView().loadUrl(entry.url);
        }
        return tab;
    }

    public void closeAllTabs(boolean includePinned) {
        List<WebTab> kept = new ArrayList<>();
        for (WebTab tab : tabs) {
            if (!includePinned && tab.isPinned()) {
                kept.add(tab);
            } else {
                destroyTabWebView(tab);
                deleteTabStateFile(tab.getId());
            }
        }
        tabs.clear();
        tabs.addAll(kept);
        currentTabIndex = tabs.isEmpty() ? -1 : 0;
    }

    public boolean hasIncognitoTabs() {
        for (WebTab t : tabs) {
            if (t.isIncognito()) return true;
        }
        return false;
    }

    public void captureThumbnail(WebTab tab) {
        if (tab == null || tab.getWebView() == null) return;
        WebView wv = tab.getWebView();
        if (wv.getWidth() <= 0 || wv.getHeight() <= 0) return;
        try {
            int targetW = 320;
            int targetH = Math.max(180, (int) (320f * wv.getHeight() / (float) wv.getWidth()));
            Bitmap bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565);
            Canvas canvas = new Canvas(bmp);
            float scale = targetW / (float) wv.getWidth();
            canvas.scale(scale, scale);
            wv.draw(canvas);
            tab.setThumbnail(bmp);
        } catch (Throwable ignored) {
            // Avoid OOM on low-RAM devices during thumbnail capture
        }
    }

    /** Suspends oldest inactive non-pinned WebViews when live count exceeds {@link #MAX_LIVE_WEBVIEWS}. */
    private void suspendExcessBackgroundTabs() {
        List<WebTab> liveInactive = new ArrayList<>();
        for (int i = 0; i < tabs.size(); i++) {
            if (i == currentTabIndex) continue;
            WebTab t = tabs.get(i);
            if (!t.isSuspended() && !t.isPinned() && t.getWebView() != null) {
                liveInactive.add(t);
            }
        }
        int totalLive = liveInactive.size() + (getCurrentTab() != null && getCurrentTab().getWebView() != null ? 1 : 0);
        if (totalLive <= MAX_LIVE_WEBVIEWS) return;

        Collections.sort(liveInactive, (a, b) -> Long.compare(a.getLastActiveTimestamp(), b.getLastActiveTimestamp()));
        int toSuspend = totalLive - MAX_LIVE_WEBVIEWS;
        for (int i = 0; i < toSuspend && i < liveInactive.size(); i++) {
            suspendTab(liveInactive.get(i));
        }
    }

    public void suspendTab(WebTab tab) {
        if (tab == null || tab.getWebView() == null || tab.isSuspended()) return;
        tab.setTitle(tab.getTitle());
        tab.setUrl(tab.getUrl());
        if (!tab.isIncognito()) {
            saveWebViewStateToFile(tab);
        }
        destroyTabWebView(tab);
        tab.setSuspended(true);
    }

    private void restoreSuspendedTab(WebTab tab) {
        if (tabFactory == null) return;
        WebView wv = tabFactory.createConfiguredWebView(tab);
        tab.setWebView(wv);
        tab.setSuspended(false);
        tab.setCrashed(false);
        boolean restored = !tab.isIncognito() && restoreWebViewStateFromFile(tab, wv);
        if (!restored && tab.getUrl() != null && !tab.getUrl().equals("about:blank")) {
            wv.loadUrl(tab.getUrl());
        }
    }

    private void destroyTabWebView(WebTab tab) {
        WebView wv = tab.getWebView();
        if (wv != null) {
            try {
                if (wv.getParent() instanceof android.view.ViewGroup) {
                    ((android.view.ViewGroup) wv.getParent()).removeView(wv);
                }
                wv.setWebChromeClient(null);
                wv.setWebViewClient(null);
                wv.stopLoading();
                wv.loadUrl("about:blank");
                wv.destroy();
            } catch (Exception ignored) {}
            tab.setWebView(null);
        }
    }

    // ==================== DISK SESSION PERSISTENCE ====================

    public void saveSessionToDisk() {
        try {
            JSONArray arr = new JSONArray();
            for (WebTab tab : tabs) {
                if (tab.isIncognito()) continue;
                JSONObject obj = new JSONObject();
                obj.put("id", tab.getId());
                obj.put("title", tab.getTitle());
                obj.put("url", tab.getUrl());
                obj.put("pinned", tab.isPinned());
                obj.put("desktop", tab.isDesktopMode());
                obj.put("muted", tab.isMuted());
                obj.put("groupId", tab.getGroupId());
                obj.put("groupName", tab.getGroupName());
                obj.put("groupColor", tab.getGroupColor());
                arr.put(obj);
                if (tab.getWebView() != null) {
                    saveWebViewStateToFile(tab);
                }
            }
            File sessionFile = new File(context.getFilesDir(), "session_tabs.json");
            try (FileOutputStream fos = new FileOutputStream(sessionFile)) {
                fos.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            }
            prefManager.setActiveTabIndex(Math.max(0, currentTabIndex));
        } catch (Exception ignored) {}
    }

    public boolean restoreSessionFromDisk() {
        File sessionFile = new File(context.getFilesDir(), "session_tabs.json");
        if (!sessionFile.exists()) return false;
        try {
            byte[] data;
            try (FileInputStream fis = new FileInputStream(sessionFile)) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = fis.read(buf)) > 0) baos.write(buf, 0, n);
                data = baos.toByteArray();
            }
            JSONArray arr = new JSONArray(new String(data, StandardCharsets.UTF_8));
            if (arr.length() == 0) return false;

            int activeIdx = Math.min(arr.length() - 1, Math.max(0, prefManager.getActiveTabIndex()));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                WebTab tab = new WebTab(
                        o.optString("id", UUID.randomUUID().toString()),
                        o.optString("title", "New Tab"),
                        o.optString("url", "about:blank"),
                        null,
                        false
                );
                tab.setPinned(o.optBoolean("pinned", false));
                tab.setDesktopMode(o.optBoolean("desktop", false));
                tab.setMuted(o.optBoolean("muted", false));
                tab.setGroupId(o.isNull("groupId") ? null : o.optString("groupId"));
                tab.setGroupName(o.isNull("groupName") ? null : o.optString("groupName"));
                tab.setGroupColor(o.optInt("groupColor", 0));
                tab.setSuspended(i != activeIdx);
                tabs.add(tab);
            }
            selectTab(activeIdx);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private File getTabStateDir() {
        File dir = new File(context.getCacheDir(), "tab_states");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    private void saveWebViewStateToFile(WebTab tab) {
        if (tab.getWebView() == null) return;
        try {
            Bundle bundle = new Bundle();
            tab.getWebView().saveState(bundle);
            Parcel parcel = Parcel.obtain();
            parcel.writeBundle(bundle);
            byte[] bytes = parcel.marshall();
            parcel.recycle();
            File f = new File(getTabStateDir(), tab.getId() + ".bin");
            try (FileOutputStream fos = new FileOutputStream(f)) {
                fos.write(bytes);
            }
        } catch (Exception ignored) {}
    }

    private boolean restoreWebViewStateFromFile(WebTab tab, WebView webView) {
        File f = new File(getTabStateDir(), tab.getId() + ".bin");
        if (!f.exists()) return false;
        try {
            byte[] bytes;
            try (FileInputStream fis = new FileInputStream(f)) {
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = fis.read(buf)) > 0) baos.write(buf, 0, n);
                bytes = baos.toByteArray();
            }
            Parcel parcel = Parcel.obtain();
            parcel.unmarshall(bytes, 0, bytes.length);
            parcel.setDataPosition(0);
            Bundle bundle = parcel.readBundle(getClass().getClassLoader());
            parcel.recycle();
            if (bundle != null) {
                return webView.restoreState(bundle) != null;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void deleteTabStateFile(String tabId) {
        File f = new File(getTabStateDir(), tabId + ".bin");
        if (f.exists()) f.delete();
    }
}
