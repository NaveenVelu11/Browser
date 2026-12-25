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
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.adapter.DownloadsAdapter;
import com.naveen.browser.model.DownloadItem;
import com.naveen.browser.ui.downloads.DownloadsViewModel;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Download Manager Activity with off-main-thread polling, Open, Cancel, Delete,
 * Retry, and Rename support.
 */
public class DownloadsActivity extends AppCompatActivity {

    private DownloadsViewModel viewModel;
    private DownloadsAdapter adapter;
    private View layoutEmpty;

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

        viewModel = new ViewModelProvider(this).get(DownloadsViewModel.class);

        ImageButton btnBack = findViewById(R.id.btn_back_downloads);
        RecyclerView recyclerView = findViewById(R.id.recycler_downloads);
        layoutEmpty = findViewById(R.id.layout_empty_downloads);
        if (layoutEmpty != null) {
            TextView title = layoutEmpty.findViewById(R.id.txt_empty_title);
            TextView sub = layoutEmpty.findViewById(R.id.txt_empty_subtitle);
            if (title != null) title.setText("No Downloads");
            if (sub != null) sub.setText("Files you download will appear here.");
        }

        btnBack.setOnClickListener(v -> finish());

        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DownloadsAdapter(new ArrayList<>(), new DownloadsAdapter.OnDownloadItemClickListener() {
            @Override
            public void onCancel(long downloadId) {
                viewModel.cancelOrDelete(downloadId);
                Toast.makeText(DownloadsActivity.this, "Download cancelled", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onOpen(DownloadItem item) {
                openDownloadedFile(item);
            }

            @Override
            public void onDelete(long downloadId) {
                viewModel.cancelOrDelete(downloadId);
                Toast.makeText(DownloadsActivity.this, "Download deleted", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onRetry(DownloadItem item) {
                viewModel.retry(item);
            }

            @Override
            public void onRename(DownloadItem item) {
                showRenameDialog(item);
            }
        });
        recyclerView.setAdapter(adapter);

        viewModel.getDownloads().observe(this, list -> {
            adapter.updateData(list);
            if (layoutEmpty != null) {
                layoutEmpty.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });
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
        viewModel.refresh();
    }

    private void showRenameDialog(DownloadItem item) {
        EditText input = new EditText(this);
        input.setText(item.getName());
        new AlertDialog.Builder(this)
                .setTitle("Rename Download")
                .setView(input)
                .setPositiveButton("Save", (d, w) -> {
                    viewModel.rename(item.getId(), input.getText().toString());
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
