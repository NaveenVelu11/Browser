package com.naveen.browser;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.adapter.BookmarksAdapter;
import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.BookmarkItem;
import com.naveen.browser.ui.bookmarks.BookmarksViewModel;
import com.naveen.browser.utils.WebUtils;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Stack;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Full-featured Bookmarks Manager supporting nested folders, editing, sorting,
 * search, and Netscape HTML bookmark import/export.
 */
public class BookmarksActivity extends AppCompatActivity implements BookmarksAdapter.OnBookmarkClickListener {

    private DatabaseHelper dbHelper;
    private BookmarksViewModel viewModel;
    private BookmarksAdapter adapter;
    private View emptyStateView;
    private TextView txtToolbarTitle;
    private long currentParentId = 0;
    private final Stack<Long> folderStack = new Stack<>();
    private final Stack<String> folderTitleStack = new Stack<>();
    private String currentOrderBy = "timestamp DESC";
    private String currentQuery = "";

    private final ActivityResultLauncher<String[]> importLauncher = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri != null) importBookmarksHtml(uri);
            });

    private final ActivityResultLauncher<String> exportLauncher = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/html"), uri -> {
                if (uri != null) exportBookmarksHtml(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bookmarks);

        dbHelper = DatabaseHelper.getInstance(this);
        viewModel = new ViewModelProvider(this).get(BookmarksViewModel.class);

        ImageButton btnBack = findViewById(R.id.btn_back_bookmarks);
        txtToolbarTitle = findViewById(R.id.txt_bookmarks_title);
        EditText editSearch = findViewById(R.id.edit_search_bookmarks);
        RecyclerView recyclerView = findViewById(R.id.recycler_bookmarks);
        emptyStateView = findViewById(R.id.txt_empty_bookmarks);
        if (emptyStateView != null) {
            TextView title = emptyStateView.findViewById(R.id.txt_empty_title);
            TextView sub = emptyStateView.findViewById(R.id.txt_empty_subtitle);
            if (title != null) title.setText("No Bookmarks");
            if (sub != null) sub.setText(R.string.no_bookmarks);
        }
        ImageButton btnOpenAll = findViewById(R.id.btn_open_all_bookmarks);

        btnBack.setOnClickListener(v -> {
            if (!folderStack.isEmpty()) {
                currentParentId = folderStack.pop();
                if (!folderTitleStack.isEmpty()) folderTitleStack.pop();
                updateFolderTitle();
                loadBookmarks();
            } else {
                finish();
            }
        });

        btnOpenAll.setOnClickListener(v -> showBookmarksActionsMenu());

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new BookmarksAdapter(null, this);
        recyclerView.setAdapter(adapter);

        viewModel.getBookmarks().observe(this, list -> {
            adapter.updateData(list);
            if (emptyStateView != null) {
                emptyStateView.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
        loadBookmarks();

        editSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                currentQuery = s.toString();
                loadBookmarks();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    private void showBookmarksActionsMenu() {
        String[] actions = {
                "New Folder",
                "Sort: Newest First",
                "Sort: A–Z",
                "Open All in Tabs",
                "Import HTML Bookmarks",
                "Export HTML Bookmarks"
        };
        new AlertDialog.Builder(this)
                .setTitle("Bookmarks Options")
                .setItems(actions, (d, which) -> {
                    switch (which) {
                        case 0: showNewFolderDialog(); break;
                        case 1: currentOrderBy = "timestamp DESC"; loadBookmarks(); break;
                        case 2: currentOrderBy = "title COLLATE NOCASE ASC"; loadBookmarks(); break;
                        case 3: openAllBookmarks(); break;
                        case 4: importLauncher.launch(new String[]{"text/html", "text/plain"}); break;
                        case 5: exportLauncher.launch("deerone_bookmarks.html"); break;
                    }
                })
                .show();
    }

    private void openAllBookmarks() {
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<BookmarkItem> list = dbHelper.getBookmarksInFolder(currentParentId, null, currentOrderBy);
            AppExecutors.getInstance().mainThread().execute(() -> {
                StringBuilder sb = new StringBuilder();
                for (BookmarkItem item : list) {
                    if (!item.isFolder() && item.getUrl() != null && !item.getUrl().trim().isEmpty()) {
                        sb.append(item.getUrl()).append(";;;");
                    }
                }
                if (sb.length() == 0) {
                    Toast.makeText(this, "No bookmarks in this folder", Toast.LENGTH_SHORT).show();
                    return;
                }
                Intent data = new Intent();
                data.putExtra("urls", sb.toString());
                setResult(RESULT_OK, data);
                finish();
            });
        });
    }

    private void showNewFolderDialog() {
        EditText input = new EditText(this);
        input.setHint("Folder name");
        new AlertDialog.Builder(this)
                .setTitle("New Bookmark Folder")
                .setView(input)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) {
                        AppExecutors.getInstance().diskIO().execute(() -> {
                            dbHelper.addBookmark(new BookmarkItem(0, name, "", System.currentTimeMillis(), currentParentId, true, 0));
                            AppExecutors.getInstance().mainThread().execute(this::loadBookmarks);
                        });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void loadBookmarks() {
        viewModel.load(currentParentId, currentQuery, currentOrderBy);
    }

    @Override
    public void onBookmarkClick(BookmarkItem item) {
        if (item.isFolder()) {
            folderStack.push(currentParentId);
            folderTitleStack.push(item.getTitle());
            currentParentId = item.getId();
            updateFolderTitle();
            loadBookmarks();
            return;
        }
        Intent data = new Intent();
        data.putExtra("url", item.getUrl());
        setResult(RESULT_OK, data);
        finish();
    }

    @Override
    public void onBookmarkDelete(BookmarkItem item) {
        String[] options = {"Edit", "Delete"};
        new AlertDialog.Builder(this)
                .setTitle(item.getTitle())
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        showEditDialog(item);
                    } else {
                        AppExecutors.getInstance().diskIO().execute(() -> {
                            dbHelper.deleteBookmark(item.getId());
                            AppExecutors.getInstance().mainThread().execute(() -> {
                                Toast.makeText(this, R.string.bookmark_removed, Toast.LENGTH_SHORT).show();
                                loadBookmarks();
                            });
                        });
                    }
                })
                .show();
    }

    private void showEditDialog(BookmarkItem item) {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(40, 20, 40, 10);

        EditText editTitle = new EditText(this);
        editTitle.setText(item.getTitle());
        layout.addView(editTitle);

        EditText editUrl = new EditText(this);
        editUrl.setText(item.getUrl());
        if (item.isFolder()) editUrl.setVisibility(View.GONE);
        layout.addView(editUrl);

        new AlertDialog.Builder(this)
                .setTitle("Edit Bookmark")
                .setView(layout)
                .setPositiveButton("Save", (d, w) -> {
                    String newTitle = editTitle.getText().toString().trim();
                    String newUrl = editUrl.getText().toString().trim();
                    AppExecutors.getInstance().diskIO().execute(() -> {
                        dbHelper.updateBookmark(item.getId(), newTitle, newUrl, item.getParentId());
                        AppExecutors.getInstance().mainThread().execute(this::loadBookmarks);
                    });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void importBookmarksHtml(Uri uri) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            int count = 0;
            try (InputStream is = getContentResolver().openInputStream(uri);
                 BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                Pattern p = Pattern.compile("<A\\s+HREF=\"([^\"]+)\"[^>]*>([^<]*)</A>", Pattern.CASE_INSENSITIVE);
                String line;
                while ((line = br.readLine()) != null) {
                    Matcher m = p.matcher(line);
                    while (m.find()) {
                        String url = m.group(1);
                        String title = m.group(2);
                        if (url != null && !url.isEmpty()) {
                            dbHelper.addBookmark(new BookmarkItem(0, title, url, System.currentTimeMillis(), currentParentId, false, 0));
                            count++;
                        }
                    }
                }
            } catch (Exception ignored) {}
            int imported = count;
            AppExecutors.getInstance().mainThread().execute(() -> {
                Toast.makeText(this, "Imported " + imported + " bookmarks", Toast.LENGTH_SHORT).show();
                loadBookmarks();
            });
        });
    }

    private void exportBookmarksHtml(Uri uri) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<BookmarkItem> all = dbHelper.getAllBookmarks(null);
            StringBuilder html = new StringBuilder();
            html.append("<!DOCTYPE NETSCAPE-Bookmark-file-1>\n<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=UTF-8\">\n<TITLE>Bookmarks</TITLE>\n<H1>Bookmarks</H1>\n<DL><p>\n");
            for (BookmarkItem b : all) {
                if (!b.isFolder() && b.getUrl() != null) {
                    html.append("  <DT><A HREF=\"").append(WebUtils.escapeHtml(b.getUrl()))
                            .append("\">").append(WebUtils.escapeHtml(b.getTitle())).append("</A>\n");
                }
            }
            html.append("</DL><p>\n");
            boolean ok = false;
            try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                if (os != null) {
                    os.write(html.toString().getBytes(StandardCharsets.UTF_8));
                    ok = true;
                }
            } catch (Exception ignored) {}
            boolean finalOk = ok;
            AppExecutors.getInstance().mainThread().execute(() ->
                    Toast.makeText(this, finalOk ? "Bookmarks exported" : "Export failed", Toast.LENGTH_SHORT).show());
        });
    }

    private void updateFolderTitle() {
        if (txtToolbarTitle != null) {
            if (folderTitleStack.isEmpty()) txtToolbarTitle.setText(R.string.bookmarks);
            else txtToolbarTitle.setText(folderTitleStack.peek());
        }
    }

    @Override
    public void onBackPressed() {
        if (!folderStack.isEmpty()) {
            currentParentId = folderStack.pop();
            if (!folderTitleStack.isEmpty()) folderTitleStack.pop();
            updateFolderTitle();
            loadBookmarks();
        } else {
            super.onBackPressed();
        }
    }
}
