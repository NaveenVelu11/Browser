package com.naveen.browser;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.adapter.DownloadsAdapter;
import com.naveen.browser.browser.DownloadController;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.DownloadItem;
import com.naveen.browser.utils.PreferenceManager;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Download Manager Activity with off-main-thread polling, Open, Cancel, Delete,
 * Retry, and Rename support.
 */
public class DownloadsActivity extends AppCompatActivity {

    private DownloadController downloadController;
    private DownloadsAdapter adapter;
    private LinearLayout layoutEmpty;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refreshRunnable = new Runnable() {
        @Override
        public void run() {
            loadDownloads();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_downloads);

        downloadController = new DownloadController(this, new PreferenceManager(this));

        ImageButton btnBack = findViewById(R.id.btn_back_downloads);
        RecyclerView recyclerView = findViewById(R.id.recycler_downloads);
        layoutEmpty = findViewById(R.id.layout_empty_downloads);

        btnBack.setOnClickListener(v -> finish());

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DownloadsAdapter(new ArrayList<>(), new DownloadsAdapter.OnDownloadItemClickListener() {
            @Override
            public void onCancel(long downloadId) {
                downloadController.cancelOrDelete(downloadId);
                loadDownloads();
                Toast.makeText(DownloadsActivity.this, "Download cancelled", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onOpen(DownloadItem item) {
                openDownloadedFile(item);
            }

            @Override
            public void onDelete(long downloadId) {
                downloadController.cancelOrDelete(downloadId);
                loadDownloads();
                Toast.makeText(DownloadsActivity.this, "Download deleted", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onRetry(DownloadItem item) {
                downloadController.retryDownload(item);
                loadDownloads();
            }

            @Override
            public void onRename(DownloadItem item) {
                showRenameDialog(item);
            }
        });
        recyclerView.setAdapter(adapter);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(refreshRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refreshRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(refreshRunnable);
    }

    private void loadDownloads() {
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<DownloadItem> list = downloadController.queryAllDownloads();
            AppExecutors.getInstance().mainThread().execute(() -> {
                adapter.updateData(list);
                if (layoutEmpty != null) {
                    layoutEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                }
            });
        });
    }

    private void showRenameDialog(DownloadItem item) {
        EditText input = new EditText(this);
        input.setText(item.getName());
        new AlertDialog.Builder(this)
                .setTitle("Rename Download")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    downloadController.renameDownload(item.getId(), input.getText().toString());
                    loadDownloads();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void openDownloadedFile(DownloadItem item) {
        if (item.getLocalUri() == null) {
            Toast.makeText(this, "Local path not found", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            Uri fileUri = Uri.parse(item.getLocalUri());
            if ("file".equals(fileUri.getScheme()) && fileUri.getPath() != null) {
                File file = new File(fileUri.getPath());
                fileUri = FileProvider.getUriForFile(this, "com.naveen.browser.fileprovider", file);
            }
            String mimeType = getContentResolver().getType(fileUri);
            if (mimeType == null) {
                String ext = MimeTypeMap.getFileExtensionFromUrl(item.getLocalUri());
                if (ext != null) {
                    mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.toLowerCase());
                }
            }
            if (mimeType == null) mimeType = "*/*";

            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(fileUri, mimeType);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "No app found to open this file type.", Toast.LENGTH_SHORT).show();
        }
    }
}
