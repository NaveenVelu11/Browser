package com.naveen.browser.ui.main;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.naveen.browser.data.repository.BrowserRepository;
import com.naveen.browser.model.HistoryItem;
import com.naveen.browser.model.ShortcutItem;

import java.util.List;

/**
 * MVVM ViewModel for {@link com.naveen.browser.MainActivity}.
 * Exposes reactive UI state for shortcuts, recent history, current URL/progress, and bookmark status.
 */
public class BrowserViewModel extends AndroidViewModel {

    private final BrowserRepository repository;
    private final MutableLiveData<List<ShortcutItem>> shortcuts = new MutableLiveData<>();
    private final MutableLiveData<List<HistoryItem>> recentHistory = new MutableLiveData<>();
    private final MutableLiveData<Boolean> currentPageBookmarked = new MutableLiveData<>(false);

    public BrowserViewModel(@NonNull Application application) {
        super(application);
        this.repository = new BrowserRepository(application);
    }

    public LiveData<List<ShortcutItem>> getShortcuts() { return shortcuts; }
    public LiveData<List<HistoryItem>> getRecentHistory() { return recentHistory; }
    public LiveData<Boolean> getCurrentPageBookmarked() { return currentPageBookmarked; }

    public void refreshHomeData() {
        repository.loadShortcuts(shortcuts::postValue);
        repository.loadRecentHistory(6, recentHistory::postValue);
    }

    public void recordVisit(String title, String url) {
        repository.recordHistoryVisit(title, url, () ->
                repository.loadRecentHistory(6, recentHistory::postValue));
    }

    public void checkBookmarked(String url) {
        repository.isBookmarked(url, currentPageBookmarked::postValue);
    }

    public void toggleBookmark(String title, String url) {
        repository.toggleBookmark(title, url, currentPageBookmarked::postValue);
    }

    public void saveOfflineReadingList(String title, String url, String archivePath, Runnable onDone) {
        repository.saveToReadingList(title, url, archivePath, onDone);
    }
}
