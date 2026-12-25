package com.naveen.browser.data.repository;

import android.content.Context;

import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.BookmarkItem;
import com.naveen.browser.model.HistoryItem;
import com.naveen.browser.model.ReadingListItem;
import com.naveen.browser.model.ShortcutItem;

import java.util.List;

/**
 * Asynchronous repository mediating between UI/ViewModels and SQLite {@link DatabaseHelper}.
 */
public class BrowserRepository {

    public interface Callback<T> {
        void onResult(T result);
    }

    private final DatabaseHelper db;
    private final AppExecutors executors;

    public BrowserRepository(Context context) {
        this.db = DatabaseHelper.getInstance(context);
        this.executors = AppExecutors.getInstance();
    }

    public void loadShortcuts(Callback<List<ShortcutItem>> callback) {
        executors.diskIO().execute(() -> {
            List<ShortcutItem> items = db.getAllShortcuts();
            executors.mainThread().execute(() -> callback.onResult(items));
        });
    }

    public void loadRecentHistory(int limit, Callback<List<HistoryItem>> callback) {
        executors.diskIO().execute(() -> {
            List<HistoryItem> items = db.getHistory(null, limit);
            executors.mainThread().execute(() -> callback.onResult(items));
        });
    }

    public void recordHistoryVisit(String title, String url, Runnable onDone) {
        executors.diskIO().execute(() -> {
            db.addHistory(new HistoryItem(title, url, System.currentTimeMillis()));
            if (onDone != null) {
                executors.mainThread().execute(onDone);
            }
        });
    }

    public void loadBookmarks(long parentId, String query, String orderBy, Callback<List<BookmarkItem>> callback) {
        executors.diskIO().execute(() -> {
            List<BookmarkItem> items = db.getBookmarksInFolder(parentId, query, orderBy);
            executors.mainThread().execute(() -> callback.onResult(items));
        });
    }

    public void isBookmarked(String url, Callback<Boolean> callback) {
        executors.diskIO().execute(() -> {
            boolean bookmarked = db.isBookmarked(url);
            executors.mainThread().execute(() -> callback.onResult(bookmarked));
        });
    }

    public void toggleBookmark(String title, String url, Callback<Boolean> callback) {
        executors.diskIO().execute(() -> {
            boolean exists = db.isBookmarked(url);
            if (exists) {
                db.deleteBookmarkByUrl(url);
                executors.mainThread().execute(() -> callback.onResult(false));
            } else {
                db.addBookmark(new BookmarkItem(title, url, System.currentTimeMillis()));
                executors.mainThread().execute(() -> callback.onResult(true));
            }
        });
    }

    public void saveToReadingList(String title, String url, String archivePath, Runnable onDone) {
        executors.diskIO().execute(() -> {
            db.addReadingListItem(title, url, archivePath);
            if (onDone != null) executors.mainThread().execute(onDone);
        });
    }

    public void loadReadingList(Callback<List<ReadingListItem>> callback) {
        executors.diskIO().execute(() -> {
            List<ReadingListItem> items = db.getReadingList();
            executors.mainThread().execute(() -> callback.onResult(items));
        });
    }
}
