package com.naveen.browser.model;

/**
 * Represents a browsing history entry.
 */
public class HistoryItem {
    private long id;
    private String title;
    private String url;
    private long timestamp;
    private int visitCount;

    public HistoryItem(String title, String url, long timestamp) {
        this(0, title, url, timestamp, 1);
    }

    public HistoryItem(long id, String title, String url, long timestamp) {
        this(id, title, url, timestamp, 1);
    }

    public HistoryItem(long id, String title, String url, long timestamp, int visitCount) {
        this.id = id;
        this.title = title;
        this.url = url;
        this.timestamp = timestamp;
        this.visitCount = visitCount;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public int getVisitCount() { return visitCount; }
    public void setVisitCount(int visitCount) { this.visitCount = visitCount; }
}
