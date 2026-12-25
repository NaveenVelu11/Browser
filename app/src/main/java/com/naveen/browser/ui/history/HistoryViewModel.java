package com.naveen.browser.ui.history;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.HistoryItem;

import java.util.List;

/**
 * ViewModel for {@link com.naveen.browser.HistoryActivity}.
 */
public class HistoryViewModel extends AndroidViewModel {

    private final DatabaseHelper db;
    private final MutableLiveData<List<HistoryItem>> history = new MutableLiveData<>();

    public HistoryViewModel(@NonNull Application application) {
        super(application);
        this.db = DatabaseHelper.getInstance(application);
    }

    public LiveData<List<HistoryItem>> getHistory() { return history; }

    public void load(String query) {
        AppExecutors.getInstance().diskIO().execute(() ->
                history.postValue(db.getAllHistory(query)));
    }

    public void delete(long id, Runnable onDone) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            db.deleteHistory(id);
            if (onDone != null) AppExecutors.getInstance().mainThread().execute(onDone);
        });
    }
}
