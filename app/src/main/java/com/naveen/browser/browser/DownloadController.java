package com.naveen.browser.browser;

import android.app.DownloadManager;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.CookieManager;
import android.webkit.URLUtil;
import android.widget.Toast;

import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.DownloadItem;
import com.naveen.browser.utils.PreferenceManager;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Production Download Controller supporting Android 6.0 (API 23) – Android 15 (API 35).
 * Handles standard HTTP/HTTPS downloads via {@link DownloadManager}, Scoped Storage
 * {@link MediaStore} writes for data-URI images on API 29+, and download rename/retry/cancel.
 */
public class DownloadController {

    private final Context context;
    private final PreferenceManager prefManager;
    private final DatabaseHelper db;
    private final DownloadManager downloadManager;

    public DownloadController(Context context, PreferenceManager prefManager) {
        this.context = context.getApplicationContext();
        this.prefManager = prefManager;
        this.db = DatabaseHelper.getInstance(this.context);
        this.downloadManager = (DownloadManager) this.context.getSystemService(Context.DOWNLOAD_SERVICE);
    }

    public void startDownload(String url, String userAgent, String contentDisposition, String mimeType, String customFileName) {
        if (url == null || url.trim().isEmpty()) return;
        url = url.trim();

        if (url.startsWith("data:")) {
            saveDataUri(url);
            return;
        }

        try {
            String filename = (customFileName != null && !customFileName.trim().isEmpty())
                    ? customFileName.trim()
                    : URLUtil.guessFileName(url, contentDisposition, mimeType);
            if (filename == null || filename.isEmpty()) {
                filename = "download_" + System.currentTimeMillis();
            }

            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            if (mimeType != null && !mimeType.isEmpty()) {
                request.setMimeType(mimeType);
            }
            if (userAgent != null && !userAgent.isEmpty()) {
                request.addRequestHeader("User-Agent", userAgent);
            }
            String cookies = CookieManager.getInstance().getCookie(url);
            if (cookies != null && !cookies.isEmpty()) {
                request.addRequestHeader("Cookie", cookies);
            }

            request.setTitle(filename);
            request.setDescription("DeerOne Download");
            request.setNotificationVisibility(prefManager.isDownloadNotifications()
                    ? DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                    : DownloadManager.Request.VISIBILITY_HIDDEN);

            String subDir = Environment.DIRECTORY_DOWNLOADS;
            if ("Pictures".equalsIgnoreCase(prefManager.getDownloadPath())) {
                subDir = Environment.DIRECTORY_PICTURES;
            } else if ("Documents".equalsIgnoreCase(prefManager.getDownloadPath())) {
                subDir = Environment.DIRECTORY_DOCUMENTS;
            }
            request.setDestinationInExternalPublicDir(subDir, filename);

            if (downloadManager != null) {
                long sysId = downloadManager.enqueue(request);
                String finalUrl = url;
                String finalName = filename;
                String finalMime = mimeType != null ? mimeType : "*/*";
                AppExecutors.getInstance().diskIO().execute(() ->
                        db.insertDownload(new DownloadItem(sysId, sysId, finalName, finalUrl, 0, 0, 0,
                                DownloadItem.STATUS_RUNNING, null, finalMime, System.currentTimeMillis()))
                );
                Toast.makeText(context, "Downloading " + filename, Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(context, "Download failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    public void saveDataUri(String dataUri) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            try {
                int commaIdx = dataUri.indexOf(',');
                if (commaIdx == -1) return;
                String header = dataUri.substring(0, commaIdx);
                byte[] decoded = Base64.decode(dataUri.substring(commaIdx + 1), Base64.DEFAULT);

                String ext = "jpg";
                String mime = "image/jpeg";
                if (header.contains("image/png")) { ext = "png"; mime = "image/png"; }
                else if (header.contains("image/gif")) { ext = "gif"; mime = "image/gif"; }
                else if (header.contains("image/webp")) { ext = "webp"; mime = "image/webp"; }

                String filename = "DeerOne_" + System.currentTimeMillis() + "." + ext;

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Images.Media.DISPLAY_NAME, filename);
                    cv.put(MediaStore.Images.Media.MIME_TYPE, mime);
                    cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/DeerOne");
                    Uri uri = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                    if (uri != null) {
                        try (OutputStream os = context.getContentResolver().openOutputStream(uri)) {
                            if (os != null) os.write(decoded);
                        }
                    }
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "DeerOne");
                    if (!dir.exists()) dir.mkdirs();
                    File out = new File(dir, filename);
                    try (FileOutputStream fos = new FileOutputStream(out)) {
                        fos.write(decoded);
                    }
                    MediaScannerConnection.scanFile(context, new String[]{out.getAbsolutePath()}, null, null);
                }
                AppExecutors.getInstance().mainThread().execute(() ->
                        Toast.makeText(context, "Saved image: " + filename, Toast.LENGTH_SHORT).show());
            } catch (Exception e) {
                AppExecutors.getInstance().mainThread().execute(() ->
                        Toast.makeText(context, "Failed to save image", Toast.LENGTH_SHORT).show());
            }
        });
    }

    public List<DownloadItem> queryAllDownloads() {
        List<DownloadItem> list = new ArrayList<>();
        if (downloadManager == null) return list;
        try (Cursor cursor = downloadManager.query(new DownloadManager.Query())) {
            if (cursor == null) return list;
            int idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID);
            int titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE);
            int uriCol = cursor.getColumnIndex(DownloadManager.COLUMN_URI);
            int totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES);
            int currentCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR);
            int statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS);
            int localUriCol = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI);
            int mimeCol = cursor.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE);

            while (cursor.moveToNext()) {
                long id = idCol >= 0 ? cursor.getLong(idCol) : 0;
                String title = titleCol >= 0 ? cursor.getString(titleCol) : "Download";
                String customName = db.getCustomDownloadName(id);
                if (customName != null && !customName.isEmpty()) title = customName;
                String url = uriCol >= 0 ? cursor.getString(uriCol) : db.getDownloadUrl(id);
                long total = totalCol >= 0 ? cursor.getLong(totalCol) : 0;
                long current = currentCol >= 0 ? cursor.getLong(currentCol) : 0;
                int status = statusCol >= 0 ? cursor.getInt(statusCol) : 0;
                String localUri = localUriCol >= 0 ? cursor.getString(localUriCol) : null;
                String mime = mimeCol >= 0 ? cursor.getString(mimeCol) : "*/*";
                int progress = total > 0 ? (int) ((current * 100L) / total) : 0;

                list.add(new DownloadItem(id, id, title, url != null ? url : "", progress, total, current, status, localUri, mime, 0));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public void cancelOrDelete(long downloadId) {
        if (downloadManager != null) {
            downloadManager.remove(downloadId);
        }
        AppExecutors.getInstance().diskIO().execute(() -> db.deleteDownloadRecord(downloadId));
    }

    public void retryDownload(DownloadItem item) {
        if (item == null || item.getUrl() == null || item.getUrl().isEmpty()) {
            Toast.makeText(context, "Original URL unavailable for retry", Toast.LENGTH_SHORT).show();
            return;
        }
        cancelOrDelete(item.getId());
        startDownload(item.getUrl(), null, null, item.getMimeType(), item.getName());
    }

    public void renameDownload(long downloadId, String newName) {
        if (newName == null || newName.trim().isEmpty()) return;
        AppExecutors.getInstance().diskIO().execute(() -> db.updateDownloadRename(downloadId, newName.trim()));
    }
}
