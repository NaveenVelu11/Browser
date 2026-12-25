package com.naveen.browser.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import com.naveen.browser.model.BookmarkItem;
import com.naveen.browser.model.DownloadItem;
import com.naveen.browser.model.HistoryItem;
import com.naveen.browser.model.ReadingListItem;
import com.naveen.browser.model.ShortcutItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Thread-safe SQLite database helper for DeerOne Browser.
 * Uses Write-Ahead Logging (WAL), proper non-destructive schema migrations,
 * and keeps the shared {@link SQLiteDatabase} connection open across calls.
 */
public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "deerone_browser_db.db";
    private static final int DATABASE_VERSION = 3;

    // Bookmarks Table
    public static final String TABLE_BOOKMARKS = "bookmarks";
    private static final String COLUMN_BM_ID = "id";
    private static final String COLUMN_BM_TITLE = "title";
    private static final String COLUMN_BM_URL = "url";
    private static final String COLUMN_BM_TIMESTAMP = "timestamp";
    private static final String COLUMN_BM_PARENT_ID = "parent_id";
    private static final String COLUMN_BM_IS_FOLDER = "is_folder";
    private static final String COLUMN_BM_POSITION = "position";

    // History Table
    public static final String TABLE_HISTORY = "history";
    private static final String COLUMN_HIST_ID = "id";
    private static final String COLUMN_HIST_TITLE = "title";
    private static final String COLUMN_HIST_URL = "url";
    private static final String COLUMN_HIST_TIMESTAMP = "timestamp";
    private static final String COLUMN_HIST_VISITS = "visit_count";

    // Shortcuts Table
    public static final String TABLE_SHORTCUTS = "shortcuts";
    private static final String COLUMN_SC_ID = "id";
    private static final String COLUMN_SC_TITLE = "title";
    private static final String COLUMN_SC_URL = "url";

    // Reading List & Offline Pages Table
    public static final String TABLE_READING_LIST = "reading_list";
    private static final String COLUMN_RL_ID = "id";
    private static final String COLUMN_RL_TITLE = "title";
    private static final String COLUMN_RL_URL = "url";
    private static final String COLUMN_RL_ARCHIVE = "offline_archive_path";
    private static final String COLUMN_RL_IS_READ = "is_read";
    private static final String COLUMN_RL_CREATED = "created_at";

    // Downloads Metadata Table
    public static final String TABLE_DOWNLOADS = "downloads";
    private static final String COLUMN_DL_ID = "id";
    private static final String COLUMN_DL_SYS_ID = "system_download_id";
    private static final String COLUMN_DL_NAME = "name";
    private static final String COLUMN_DL_URL = "url";
    private static final String COLUMN_DL_LOCAL_URI = "local_uri";
    private static final String COLUMN_DL_MIME = "mime_type";
    private static final String COLUMN_DL_TOTAL = "total_size";
    private static final String COLUMN_DL_CURRENT = "downloaded_size";
    private static final String COLUMN_DL_STATUS = "status";
    private static final String COLUMN_DL_CREATED = "created_at";

    private static volatile DatabaseHelper instance;

    /** Returns the singleton {@link DatabaseHelper} instance. */
    public static DatabaseHelper getInstance(Context context) {
        if (instance == null) {
            synchronized (DatabaseHelper.class) {
                if (instance == null) {
                    instance = new DatabaseHelper(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    public DatabaseHelper(Context context) {
        super(context.getApplicationContext(), DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.enableWriteAheadLogging();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_BOOKMARKS + " (" +
                COLUMN_BM_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_BM_TITLE + " TEXT, " +
                COLUMN_BM_URL + " TEXT, " +
                COLUMN_BM_TIMESTAMP + " INTEGER, " +
                COLUMN_BM_PARENT_ID + " INTEGER DEFAULT 0, " +
                COLUMN_BM_IS_FOLDER + " INTEGER DEFAULT 0, " +
                COLUMN_BM_POSITION + " INTEGER DEFAULT 0)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_HISTORY + " (" +
                COLUMN_HIST_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_HIST_TITLE + " TEXT, " +
                COLUMN_HIST_URL + " TEXT, " +
                COLUMN_HIST_TIMESTAMP + " INTEGER, " +
                COLUMN_HIST_VISITS + " INTEGER DEFAULT 1)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SHORTCUTS + " (" +
                COLUMN_SC_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_SC_TITLE + " TEXT, " +
                COLUMN_SC_URL + " TEXT UNIQUE)");

        createV3TablesAndIndexes(db);
        insertInitialShortcuts(db);
    }

    private void createV3TablesAndIndexes(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_READING_LIST + " (" +
                COLUMN_RL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_RL_TITLE + " TEXT, " +
                COLUMN_RL_URL + " TEXT UNIQUE, " +
                COLUMN_RL_ARCHIVE + " TEXT, " +
                COLUMN_RL_IS_READ + " INTEGER DEFAULT 0, " +
                COLUMN_RL_CREATED + " INTEGER)");

        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_DOWNLOADS + " (" +
                COLUMN_DL_ID + " INTEGER PRIMARY KEY AUTOINCREMENT, " +
                COLUMN_DL_SYS_ID + " INTEGER, " +
                COLUMN_DL_NAME + " TEXT, " +
                COLUMN_DL_URL + " TEXT, " +
                COLUMN_DL_LOCAL_URI + " TEXT, " +
                COLUMN_DL_MIME + " TEXT, " +
                COLUMN_DL_TOTAL + " INTEGER DEFAULT 0, " +
                COLUMN_DL_CURRENT + " INTEGER DEFAULT 0, " +
                COLUMN_DL_STATUS + " INTEGER DEFAULT 1, " +
                COLUMN_DL_CREATED + " INTEGER)");

        db.execSQL("CREATE INDEX IF NOT EXISTS idx_bm_parent ON " + TABLE_BOOKMARKS + "(" + COLUMN_BM_PARENT_ID + ")");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_bm_url ON " + TABLE_BOOKMARKS + "(" + COLUMN_BM_URL + ")");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_hist_ts ON " + TABLE_HISTORY + "(" + COLUMN_HIST_TIMESTAMP + " DESC)");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_hist_url ON " + TABLE_HISTORY + "(" + COLUMN_HIST_URL + ")");
    }

    private void insertInitialShortcuts(SQLiteDatabase db) {
        String[][] initial = {
                {"Google", "https://www.google.com"},
                {"YouTube", "https://www.youtube.com"},
                {"Wikipedia", "https://www.wikipedia.org"},
                {"GitHub", "https://github.com"}
        };
        for (String[] sc : initial) {
            ContentValues cv = new ContentValues();
            cv.put(COLUMN_SC_TITLE, sc[0]);
            cv.put(COLUMN_SC_URL, sc[1]);
            db.insertWithOnConflict(TABLE_SHORTCUTS, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
        }
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 3) {
            safeAddColumn(db, TABLE_BOOKMARKS, COLUMN_BM_PARENT_ID, "INTEGER DEFAULT 0");
            safeAddColumn(db, TABLE_BOOKMARKS, COLUMN_BM_IS_FOLDER, "INTEGER DEFAULT 0");
            safeAddColumn(db, TABLE_BOOKMARKS, COLUMN_BM_POSITION, "INTEGER DEFAULT 0");
            safeAddColumn(db, TABLE_HISTORY, COLUMN_HIST_VISITS, "INTEGER DEFAULT 1");
            createV3TablesAndIndexes(db);
        }
    }

    private void safeAddColumn(SQLiteDatabase db, String table, String column, String definition) {
        try (Cursor c = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            while (c.moveToNext()) {
                String existing = c.getString(c.getColumnIndexOrThrow("name"));
                if (column.equalsIgnoreCase(existing)) return;
            }
        }
        db.execSQL("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
    }

    // ==================== BOOKMARKS & FOLDERS ====================

    public synchronized long addBookmark(BookmarkItem bookmark) {
        SQLiteDatabase db = this.getWritableDatabase();
        if (!bookmark.isFolder() && bookmark.getUrl() != null) {
            try (Cursor c = db.query(TABLE_BOOKMARKS, new String[]{COLUMN_BM_ID},
                    COLUMN_BM_URL + "=? AND " + COLUMN_BM_IS_FOLDER + "=0",
                    new String[]{bookmark.getUrl()}, null, null, null)) {
                if (c.moveToFirst()) {
                    long existingId = c.getLong(0);
                    ContentValues update = new ContentValues();
                    update.put(COLUMN_BM_TITLE, bookmark.getTitle());
                    update.put(COLUMN_BM_TIMESTAMP, bookmark.getTimestamp());
                    update.put(COLUMN_BM_PARENT_ID, bookmark.getParentId());
                    db.update(TABLE_BOOKMARKS, update, COLUMN_BM_ID + "=?", new String[]{String.valueOf(existingId)});
                    return existingId;
                }
            }
        }
        ContentValues values = new ContentValues();
        values.put(COLUMN_BM_TITLE, bookmark.getTitle());
        values.put(COLUMN_BM_URL, bookmark.getUrl());
        values.put(COLUMN_BM_TIMESTAMP, bookmark.getTimestamp());
        values.put(COLUMN_BM_PARENT_ID, bookmark.getParentId());
        values.put(COLUMN_BM_IS_FOLDER, bookmark.isFolder() ? 1 : 0);
        values.put(COLUMN_BM_POSITION, bookmark.getPosition());
        return db.insert(TABLE_BOOKMARKS, null, values);
    }

    public synchronized boolean updateBookmark(long id, String title, String url, long parentId) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_BM_TITLE, title);
        values.put(COLUMN_BM_URL, url);
        values.put(COLUMN_BM_PARENT_ID, parentId);
        return db.update(TABLE_BOOKMARKS, values, COLUMN_BM_ID + "=?", new String[]{String.valueOf(id)}) > 0;
    }

    public List<BookmarkItem> getBookmarksInFolder(long parentId, String query, String orderBy) {
        List<BookmarkItem> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();

        StringBuilder sel = new StringBuilder();
        List<String> args = new ArrayList<>();
        if (query != null && !query.trim().isEmpty()) {
            sel.append("(").append(COLUMN_BM_TITLE).append(" LIKE ? OR ").append(COLUMN_BM_URL).append(" LIKE ?)");
            args.add("%" + query.trim() + "%");
            args.add("%" + query.trim() + "%");
        } else {
            sel.append(COLUMN_BM_PARENT_ID).append("=?");
            args.add(String.valueOf(parentId));
        }

        String sort = COLUMN_BM_IS_FOLDER + " DESC, " + (orderBy != null ? orderBy : COLUMN_BM_TIMESTAMP + " DESC");
        try (Cursor cursor = db.query(TABLE_BOOKMARKS, null, sel.toString(),
                args.toArray(new String[0]), null, null, sort)) {
            while (cursor.moveToNext()) {
                list.add(readBookmarkCursor(cursor));
            }
        }
        return list;
    }

    public List<BookmarkItem> getAllBookmarks(String query) {
        List<BookmarkItem> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        String selection = null;
        String[] selectionArgs = null;
        if (query != null && !query.trim().isEmpty()) {
            selection = COLUMN_BM_TITLE + " LIKE ? OR " + COLUMN_BM_URL + " LIKE ?";
            selectionArgs = new String[]{"%" + query.trim() + "%", "%" + query.trim() + "%"};
        }
        try (Cursor cursor = db.query(TABLE_BOOKMARKS, null, selection, selectionArgs,
                null, null, COLUMN_BM_IS_FOLDER + " DESC, " + COLUMN_BM_TIMESTAMP + " DESC")) {
            while (cursor.moveToNext()) {
                list.add(readBookmarkCursor(cursor));
            }
        }
        return list;
    }

    public List<BookmarkItem> getBookmarkFolders() {
        List<BookmarkItem> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_BOOKMARKS, null, COLUMN_BM_IS_FOLDER + "=1",
                null, null, null, COLUMN_BM_TITLE + " ASC")) {
            while (cursor.moveToNext()) {
                list.add(readBookmarkCursor(cursor));
            }
        }
        return list;
    }

    private BookmarkItem readBookmarkCursor(Cursor cursor) {
        long id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_BM_ID));
        String title = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_BM_TITLE));
        String url = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_BM_URL));
        long timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_BM_TIMESTAMP));
        long parentId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_BM_PARENT_ID));
        boolean isFolder = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_BM_IS_FOLDER)) == 1;
        int position = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_BM_POSITION));
        return new BookmarkItem(id, title, url, timestamp, parentId, isFolder, position);
    }

    public boolean isBookmarked(String url) {
        if (url == null || url.isEmpty()) return false;
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_BOOKMARKS, new String[]{COLUMN_BM_ID},
                COLUMN_BM_URL + "=? AND " + COLUMN_BM_IS_FOLDER + "=0",
                new String[]{url}, null, null, null)) {
            return cursor.getCount() > 0;
        }
    }

    public synchronized boolean deleteBookmark(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        // Move child items up to root if deleting a folder
        ContentValues reparent = new ContentValues();
        reparent.put(COLUMN_BM_PARENT_ID, 0);
        db.update(TABLE_BOOKMARKS, reparent, COLUMN_BM_PARENT_ID + "=?", new String[]{String.valueOf(id)});
        return db.delete(TABLE_BOOKMARKS, COLUMN_BM_ID + "=?", new String[]{String.valueOf(id)}) > 0;
    }

    public synchronized boolean deleteBookmarkByUrl(String url) {
        if (url == null) return false;
        SQLiteDatabase db = this.getWritableDatabase();
        return db.delete(TABLE_BOOKMARKS, COLUMN_BM_URL + "=?", new String[]{url}) > 0;
    }

    // ==================== HISTORY ====================

    public synchronized void addHistory(HistoryItem history) {
        if (history == null || history.getUrl() == null || history.getUrl().equals("about:blank")) return;
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_HIST_TITLE, history.getTitle());
        values.put(COLUMN_HIST_URL, history.getUrl());
        values.put(COLUMN_HIST_TIMESTAMP, history.getTimestamp());
        values.put(COLUMN_HIST_VISITS, Math.max(1, history.getVisitCount()));
        db.insert(TABLE_HISTORY, null, values);
    }

    public List<HistoryItem> getAllHistory(String query) {
        return getHistory(query, 500);
    }

    public List<HistoryItem> getHistory(String query, int limit) {
        List<HistoryItem> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        String selection = null;
        String[] selectionArgs = null;
        if (query != null && !query.trim().isEmpty()) {
            selection = COLUMN_HIST_TITLE + " LIKE ? OR " + COLUMN_HIST_URL + " LIKE ?";
            selectionArgs = new String[]{"%" + query.trim() + "%", "%" + query.trim() + "%"};
        }
        String limitStr = limit > 0 ? String.valueOf(limit) : null;
        try (Cursor cursor = db.query(TABLE_HISTORY, null, selection, selectionArgs,
                null, null, COLUMN_HIST_TIMESTAMP + " DESC", limitStr)) {
            while (cursor.moveToNext()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_HIST_ID));
                String title = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_HIST_TITLE));
                String url = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_HIST_URL));
                long timestamp = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_HIST_TIMESTAMP));
                int visits = cursor.getInt(cursor.getColumnIndexOrThrow(COLUMN_HIST_VISITS));
                list.add(new HistoryItem(id, title, url, timestamp, visits));
            }
        }
        return list;
    }

    public synchronized boolean deleteHistory(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        return db.delete(TABLE_HISTORY, COLUMN_HIST_ID + "=?", new String[]{String.valueOf(id)}) > 0;
    }

    public synchronized void clearHistorySince(long sinceTimestamp) {
        SQLiteDatabase db = this.getWritableDatabase();
        if (sinceTimestamp <= 0) {
            db.delete(TABLE_HISTORY, null, null);
        } else {
            db.delete(TABLE_HISTORY, COLUMN_HIST_TIMESTAMP + ">=?", new String[]{String.valueOf(sinceTimestamp)});
        }
    }

    public synchronized void clearAllHistory() {
        clearHistorySince(0);
    }

    // ==================== SHORTCUTS ====================

    public synchronized boolean addShortcut(ShortcutItem shortcut) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(COLUMN_SC_TITLE, shortcut.getTitle());
        values.put(COLUMN_SC_URL, shortcut.getUrl());
        return db.insertWithOnConflict(TABLE_SHORTCUTS, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1;
    }

    public List<ShortcutItem> getAllShortcuts() {
        List<ShortcutItem> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor cursor = db.query(TABLE_SHORTCUTS, null, null, null, null, null, COLUMN_SC_ID + " ASC")) {
            while (cursor.moveToNext()) {
                long id = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_SC_ID));
                String title = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_SC_TITLE));
                String url = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_SC_URL));
                list.add(new ShortcutItem(id, title, url));
            }
        }
        return list;
    }

    public synchronized boolean deleteShortcut(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        return db.delete(TABLE_SHORTCUTS, COLUMN_SC_ID + "=?", new String[]{String.valueOf(id)}) > 0;
    }

    // ==================== READING LIST ====================

    public synchronized long addReadingListItem(String title, String url, String archivePath) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COLUMN_RL_TITLE, title);
        cv.put(COLUMN_RL_URL, url);
        cv.put(COLUMN_RL_ARCHIVE, archivePath);
        cv.put(COLUMN_RL_IS_READ, 0);
        cv.put(COLUMN_RL_CREATED, System.currentTimeMillis());
        return db.insertWithOnConflict(TABLE_READING_LIST, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public List<ReadingListItem> getReadingList() {
        List<ReadingListItem> list = new ArrayList<>();
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.query(TABLE_READING_LIST, null, null, null, null, null,
                COLUMN_RL_IS_READ + " ASC, " + COLUMN_RL_CREATED + " DESC")) {
            while (c.moveToNext()) {
                list.add(new ReadingListItem(
                        c.getLong(c.getColumnIndexOrThrow(COLUMN_RL_ID)),
                        c.getString(c.getColumnIndexOrThrow(COLUMN_RL_TITLE)),
                        c.getString(c.getColumnIndexOrThrow(COLUMN_RL_URL)),
                        c.getString(c.getColumnIndexOrThrow(COLUMN_RL_ARCHIVE)),
                        c.getInt(c.getColumnIndexOrThrow(COLUMN_RL_IS_READ)) == 1,
                        c.getLong(c.getColumnIndexOrThrow(COLUMN_RL_CREATED))
                ));
            }
        }
        return list;
    }

    public synchronized void markReadingListRead(long id, boolean isRead) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COLUMN_RL_IS_READ, isRead ? 1 : 0);
        db.update(TABLE_READING_LIST, cv, COLUMN_RL_ID + "=?", new String[]{String.valueOf(id)});
    }

    public synchronized void deleteReadingListItem(long id) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_READING_LIST, COLUMN_RL_ID + "=?", new String[]{String.valueOf(id)});
    }

    // ==================== DOWNLOADS METADATA ====================

    public synchronized long insertDownload(DownloadItem item) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COLUMN_DL_SYS_ID, item.getSystemDownloadId());
        cv.put(COLUMN_DL_NAME, item.getName());
        cv.put(COLUMN_DL_URL, item.getUrl());
        cv.put(COLUMN_DL_LOCAL_URI, item.getLocalUri());
        cv.put(COLUMN_DL_MIME, item.getMimeType());
        cv.put(COLUMN_DL_TOTAL, item.getTotalSize());
        cv.put(COLUMN_DL_CURRENT, item.getDownloadedSize());
        cv.put(COLUMN_DL_STATUS, item.getStatus());
        cv.put(COLUMN_DL_CREATED, item.getCreatedAt());
        return db.insert(TABLE_DOWNLOADS, null, cv);
    }

    public synchronized void updateDownloadRename(long systemDownloadId, String newName) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COLUMN_DL_NAME, newName);
        db.update(TABLE_DOWNLOADS, cv, COLUMN_DL_SYS_ID + "=?", new String[]{String.valueOf(systemDownloadId)});
    }

    public synchronized void updateDownloadStatus(long systemDownloadId, int status, long current, long total, String localUri) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put(COLUMN_DL_STATUS, status);
        cv.put(COLUMN_DL_CURRENT, current);
        cv.put(COLUMN_DL_TOTAL, total);
        if (localUri != null) cv.put(COLUMN_DL_LOCAL_URI, localUri);
        db.update(TABLE_DOWNLOADS, cv, COLUMN_DL_SYS_ID + "=?", new String[]{String.valueOf(systemDownloadId)});
    }

    public synchronized void deleteDownloadRecord(long systemDownloadId) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete(TABLE_DOWNLOADS, COLUMN_DL_SYS_ID + "=?", new String[]{String.valueOf(systemDownloadId)});
    }

    public String getCustomDownloadName(long systemDownloadId) {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.query(TABLE_DOWNLOADS, new String[]{COLUMN_DL_NAME},
                COLUMN_DL_SYS_ID + "=?", new String[]{String.valueOf(systemDownloadId)}, null, null, null)) {
            if (c.moveToFirst()) return c.getString(0);
        }
        return null;
    }

    public String getDownloadUrl(long systemDownloadId) {
        SQLiteDatabase db = this.getReadableDatabase();
        try (Cursor c = db.query(TABLE_DOWNLOADS, new String[]{COLUMN_DL_URL},
                COLUMN_DL_SYS_ID + "=?", new String[]{String.valueOf(systemDownloadId)}, null, null, null)) {
            if (c.moveToFirst()) return c.getString(0);
        }
        return null;
    }
}
