package com.naveen.browser.model;

/**
 * Represents a saved Reading List / Offline Page entry.
 */
public class ReadingListItem {
    private long id;
    private String title;
    private String url;
    private String offlineArchivePath;
    private boolean isRead;
    private long createdAt;

    public ReadingListItem(long id, String title, String url, String offlineArchivePath, boolean isRead, long createdAt) {
        this.id = id;
        this.title = title;
        this.url = url;
        this.offlineArchivePath = offlineArchivePath;
        this.isRead = isRead;
        this.createdAt = createdAt;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getOfflineArchivePath() { return offlineArchivePath; }
    public void setOfflineArchivePath(String offlineArchivePath) { this.offlineArchivePath = offlineArchivePath; }

    public boolean isRead() { return isRead; }
    public void setRead(boolean read) { isRead = read; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}
