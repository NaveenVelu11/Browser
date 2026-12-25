package com.naveen.browser;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.adapter.HistoryAdapter;
import com.naveen.browser.data.repository.AutofillRepository;
import com.naveen.browser.data.repository.PasswordRepository;
import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.HistoryItem;
import com.naveen.browser.ui.history.HistoryViewModel;
import com.naveen.browser.utils.SitePermissionManager;

import java.util.List;

/**
 * Browsing History activity with asynchronous SQLite search and Chrome-style
 * Clear Browsing Data dialog (time range + granular data categories).
 */
public class HistoryActivity extends AppCompatActivity implements HistoryAdapter.OnHistoryClickListener {

    private DatabaseHelper dbHelper;
    private HistoryViewModel viewModel;
    private HistoryAdapter adapter;
    private View emptyStateView;
    private String currentQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        dbHelper = DatabaseHelper.getInstance(this);
        viewModel = new ViewModelProvider(this).get(HistoryViewModel.class);

        ImageButton btnBack = findViewById(R.id.btn_back_history);
        ImageButton btnClear = findViewById(R.id.btn_clear_history);
        EditText editSearch = findViewById(R.id.edit_search_history);
        RecyclerView recyclerView = findViewById(R.id.recycler_history);
        emptyStateView = findViewById(R.id.txt_empty_history);
        if (emptyStateView != null) {
            TextView title = emptyStateView.findViewById(R.id.txt_empty_title);
            TextView sub = emptyStateView.findViewById(R.id.txt_empty_subtitle);
            if (title != null) title.setText("No History");
            if (sub != null) sub.setText(R.string.no_history);
        }

        btnBack.setOnClickListener(v -> finish());
        btnClear.setOnClickListener(v -> showClearBrowsingDataDialog());

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter(null, this);
        recyclerView.setAdapter(adapter);

        viewModel.getHistory().observe(this, list -> {
            adapter.updateData(list);
            if (emptyStateView != null) {
                emptyStateView.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
        loadHistory();

        editSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s.toString();
                loadHistory();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void loadHistory() {
        viewModel.load(currentQuery);
    }

    private void showClearBrowsingDataDialog() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(48, 24, 48, 12);

        Spinner spinnerRange = new Spinner(this);
        String[] ranges = {"Last hour", "Last 24 hours", "Last 7 days", "All time"};
        spinnerRange.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, ranges));
        spinnerRange.setSelection(3);
        layout.addView(spinnerRange);

        CheckBox cbHistory = new CheckBox(this); cbHistory.setText("Browsing history"); cbHistory.setChecked(true);
        CheckBox cbCookies = new CheckBox(this); cbCookies.setText("Cookies & site data"); cbCookies.setChecked(true);
        CheckBox cbCache = new CheckBox(this); cbCache.setText("Cached images & files"); cbCache.setChecked(true);
        CheckBox cbPasswords = new CheckBox(this); cbPasswords.setText("Saved passwords"); cbPasswords.setChecked(false);
        CheckBox cbAutofill = new CheckBox(this); cbAutofill.setText("Autofill form data"); cbAutofill.setChecked(false);
        CheckBox cbPermissions = new CheckBox(this); cbPermissions.setText("Site permissions"); cbPermissions.setChecked(false);

        layout.addView(cbHistory);
        layout.addView(cbCookies);
        layout.addView(cbCache);
        layout.addView(cbPasswords);
        layout.addView(cbAutofill);
        layout.addView(cbPermissions);

        new AlertDialog.Builder(this)
                .setTitle("Clear browsing data")
                .setView(layout)
                .setPositiveButton("Clear data", (dialog, which) -> {
                    int rangeIdx = spinnerRange.getSelectedItemPosition();
                    long since = 0;
                    long now = System.currentTimeMillis();
                    if (rangeIdx == 0) since = now - 3600_000L;
                    else if (rangeIdx == 1) since = now - 86400_000L;
                    else if (rangeIdx == 2) since = now - 7L * 86400_000L;

                    long finalSince = since;
                    boolean clearHist = cbHistory.isChecked();
                    boolean clearCookies = cbCookies.isChecked();
                    boolean clearCache = cbCache.isChecked();
                    boolean clearPass = cbPasswords.isChecked();
                    boolean clearAuto = cbAutofill.isChecked();
                    boolean clearPerms = cbPermissions.isChecked();

                    if (clearCookies) {
                        CookieManager.getInstance().removeAllCookies(null);
                        CookieManager.getInstance().flush();
                        WebStorage.getInstance().deleteAllData();
                    }
                    if (clearCache) {
                        try {
                            WebView tmp = new WebView(this);
                            tmp.clearCache(true);
                            tmp.destroy();
                        } catch (Exception ignored) {}
                    }

                    AppExecutors.getInstance().diskIO().execute(() -> {
                        if (clearHist) dbHelper.clearHistorySince(finalSince);
                        if (clearPass) new PasswordRepository(this).clearAll();
                        if (clearAuto) new AutofillRepository(this).clearAll();
                        if (clearPerms) new SitePermissionManager(this).clearAllPermissions();
                        AppExecutors.getInstance().mainThread().execute(() -> {
                            loadHistory();
                            Toast.makeText(this, "Selected browsing data cleared", Toast.LENGTH_SHORT).show();
                        });
                    });
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    @Override
    public void onHistoryClick(HistoryItem item) {
        Intent data = new Intent();
        data.putExtra("url", item.getUrl());
        setResult(RESULT_OK, data);
        finish();
    }

    @Override
    public void onHistoryDelete(HistoryItem item) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            dbHelper.deleteHistory(item.getId());
            AppExecutors.getInstance().mainThread().execute(this::loadHistory);
        });
    }
}
