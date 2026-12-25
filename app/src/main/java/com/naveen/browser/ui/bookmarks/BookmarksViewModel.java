package com.naveen.browser.ui.bookmarks;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.naveen.browser.data.repository.BrowserRepository;
import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.BookmarkItem;

import java.util.List;

/**
 * ViewModel for {@link com.naveen.browser.BookmarksActivity}.
 */
public class BookmarksViewModel extends AndroidViewModel {

    private final BrowserRepository repository;
    private final DatabaseHelper db;
    private final MutableLiveData<List<BookmarkItem>> bookmarks = new MutableLiveData<>();

    public BookmarksViewModel(@NonNull Application application) {
        super(application);
        this.repository = new BrowserRepository(application);
        this.db = DatabaseHelper.getInstance(application);
    }

    public LiveData<List<BookmarkItem>> getBookmarks() { return bookmarks; }

    public void load(long parentId, String query, String orderBy) {
        repository.loadBookmarks(parentId, query, orderBy, bookmarks::postValue);
    }

    public void createFolder(String name, long parentId, Runnable onDone) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            db.addBookmark(new BookmarkItem(0, name, "", System.currentTimeMillis(), parentId, true, 0));
            if (onDone != null) AppExecutors.getInstance().mainThread().execute(onDone);
        });
    }

    public void update(long id, String title, String url, long parentId, Runnable onDone) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            db.updateBookmark(id, title, url, parentId);
            if (onDone != null) AppExecutors.getInstance().mainThread().execute(onDone);
        });
    }

    public void delete(long id, Runnable onDone) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            db.deleteBookmark(id);
            if (onDone != null) AppExecutors.getInstance().mainThread().execute(onDone);
        });
    }
}
