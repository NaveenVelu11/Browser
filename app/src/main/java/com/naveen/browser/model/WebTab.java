package com.naveen.browser.model;

import android.graphics.Bitmap;
import android.webkit.WebView;

/**
 * Represents a browser tab with support for incognito mode, pinning, tab groups,
 * audio muting, desktop mode, background suspension, crash state, and preview thumbnails.
 */
public class WebTab {
    private final String id;
    private String title;
    private String url;
    private WebView webView;
    private boolean isIncognito;
    private int blockedCount = 0;
    private boolean isDesktopMode = false;
    private boolean isPinned = false;
    private boolean isMuted = false;
    private boolean isSuspended = false;
    private boolean isCrashed = false;
    private String groupId;
    private String groupName;
    private int groupColor;
    private Bitmap thumbnail;
    private long lastActiveTimestamp;

    public WebTab(String id, String title, String url, WebView webView, boolean isIncognito) {
        this.id = id;
        this.title = title;
        this.url = url;
        this.webView = webView;
        this.isIncognito = isIncognito;
        this.lastActiveTimestamp = System.currentTimeMillis();
    }

    public String getId() { return id; }

    public String getTitle() {
        if (webView != null) {
            String webTitle = webView.getTitle();
            if (webTitle != null && !webTitle.isEmpty()) {
                return webTitle;
            }
        }
        return title != null && !title.isEmpty() ? title : "New Tab";
    }

    public void setTitle(String title) { this.title = title; }

    public String getUrl() {
        if (webView != null) {
            String webUrl = webView.getUrl();
            if (webUrl != null && !webUrl.isEmpty()) {
                return webUrl;
            }
        }
        return url != null ? url : "about:blank";
    }

    public void setUrl(String url) { this.url = url; }

    public WebView getWebView() { return webView; }
    public void setWebView(WebView webView) { this.webView = webView; }

    public boolean isIncognito() { return isIncognito; }
    public void setIncognito(boolean incognito) { isIncognito = incognito; }

    public int getBlockedCount() { return blockedCount; }
    public void setBlockedCount(int blockedCount) { this.blockedCount = blockedCount; }
    public void incrementBlockedCount() { this.blockedCount++; }

    public boolean isDesktopMode() { return isDesktopMode; }
    public void setDesktopMode(boolean desktopMode) { isDesktopMode = desktopMode; }

    public boolean isPinned() { return isPinned; }
    public void setPinned(boolean pinned) { isPinned = pinned; }

    public boolean isMuted() { return isMuted; }
    public void setMuted(boolean muted) { isMuted = muted; }

    public boolean isSuspended() { return isSuspended; }
    public void setSuspended(boolean suspended) { isSuspended = suspended; }

    public boolean isCrashed() { return isCrashed; }
    public void setCrashed(boolean crashed) { isCrashed = crashed; }

    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }

    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }

    public int getGroupColor() { return groupColor; }
    public void setGroupColor(int groupColor) { this.groupColor = groupColor; }

    public Bitmap getThumbnail() { return thumbnail; }
    public void setThumbnail(Bitmap thumbnail) { this.thumbnail = thumbnail; }

    public long getLastActiveTimestamp() { return lastActiveTimestamp; }
    public void touch() { this.lastActiveTimestamp = System.currentTimeMillis(); }
}
