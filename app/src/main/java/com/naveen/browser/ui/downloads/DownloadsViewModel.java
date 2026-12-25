package com.naveen.browser.ui.downloads;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.naveen.browser.browser.DownloadController;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.DownloadItem;
import com.naveen.browser.utils.PreferenceManager;

import java.util.List;

/**
 * ViewModel for {@link com.naveen.browser.DownloadsActivity}.
 */
public class DownloadsViewModel extends AndroidViewModel {

    private final DownloadController controller;
    private final MutableLiveData<List<DownloadItem>> downloads = new MutableLiveData<>();

    public DownloadsViewModel(@NonNull Application application) {
        super(application);
        this.controller = new DownloadController(application, new PreferenceManager(application));
    }

    public LiveData<List<DownloadItem>> getDownloads() { return downloads; }

    public void refresh() {
        AppExecutors.getInstance().diskIO().execute(() ->
                downloads.postValue(controller.queryAllDownloads()));
    }

    public void cancelOrDelete(long id) {
        controller.cancelOrDelete(id);
        refresh();
    }

    public void retry(DownloadItem item) {
        controller.retryDownload(item);
        refresh();
    }

    public void rename(long id, String newName) {
        controller.renameDownload(id, newName);
        refresh();
    }
}
