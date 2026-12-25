package com.naveen.browser.model;

/**
 * Represents a managed download item in DeerOne Browser.
 */
public class DownloadItem {
    public static final int STATUS_PENDING = 1;
    public static final int STATUS_RUNNING = 2;
    public static final int STATUS_PAUSED = 4;
    public static final int STATUS_SUCCESSFUL = 8;
    public static final int STATUS_FAILED = 16;

    private long id;
    private long systemDownloadId;
    private String name;
    private String url;
    private int progress;
    private long totalSize;
    private long downloadedSize;
    private int status;
    private String localUri;
    private String mimeType;
    private long createdAt;

    public DownloadItem(long id, String name, int progress, long totalSize, long downloadedSize, int status, String localUri) {
        this(id, id, name, "", progress, totalSize, downloadedSize, status, localUri, "*/*", System.currentTimeMillis());
    }

    public DownloadItem(long id, long systemDownloadId, String name, String url, int progress,
                        long totalSize, long downloadedSize, int status, String localUri,
                        String mimeType, long createdAt) {
        this.id = id;
        this.systemDownloadId = systemDownloadId;
        this.name = name;
        this.url = url;
        this.progress = progress;
        this.totalSize = totalSize;
        this.downloadedSize = downloadedSize;
        this.status = status;
        this.localUri = localUri;
        this.mimeType = mimeType;
        this.createdAt = createdAt;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getSystemDownloadId() { return systemDownloadId; }
    public void setSystemDownloadId(long systemDownloadId) { this.systemDownloadId = systemDownloadId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public int getProgress() { return progress; }
    public void setProgress(int progress) { this.progress = progress; }

    public long getTotalSize() { return totalSize; }
    public void setTotalSize(long totalSize) { this.totalSize = totalSize; }

    public long getDownloadedSize() { return downloadedSize; }
    public void setDownloadedSize(long downloadedSize) { this.downloadedSize = downloadedSize; }

    public int getStatus() { return status; }
    public void setStatus(int status) { this.status = status; }

    public String getLocalUri() { return localUri; }
    public void setLocalUri(String localUri) { this.localUri = localUri; }

    public String getMimeType() { return mimeType; }
    public void setMimeType(String mimeType) { this.mimeType = mimeType; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
}
