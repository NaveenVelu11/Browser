package com.naveen.browser.model;

/**
 * Represents a bookmark or bookmark folder in DeerOne Browser.
 */
public class BookmarkItem {
    private long id;
    private String title;
    private String url;
    private long timestamp;
    private long parentId; // 0 = root folder
    private boolean isFolder;
    private int position;

    public BookmarkItem(String title, String url, long timestamp) {
        this(0, title, url, timestamp, 0, false, 0);
    }

    public BookmarkItem(long id, String title, String url, long timestamp) {
        this(id, title, url, timestamp, 0, false, 0);
    }

    public BookmarkItem(long id, String title, String url, long timestamp, long parentId, boolean isFolder, int position) {
        this.id = id;
        this.title = title;
        this.url = url;
        this.timestamp = timestamp;
        this.parentId = parentId;
        this.isFolder = isFolder;
        this.position = position;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public long getParentId() { return parentId; }
    public void setParentId(long parentId) { this.parentId = parentId; }

    public boolean isFolder() { return isFolder; }
    public void setFolder(boolean folder) { isFolder = folder; }

    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
}
