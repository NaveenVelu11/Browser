package com.naveen.browser.ui.readinglist;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.R;
import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.ReadingListItem;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Reading List and Offline Pages manager using unified subpage toolbar and row components.
 */
public class ReadingListActivity extends AppCompatActivity {

    private DatabaseHelper db;
    private final List<ReadingListItem> items = new ArrayList<>();
    private ReadingAdapter adapter;
    private View emptyView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_list_screen);

        db = DatabaseHelper.getInstance(this);

        ImageButton btnBack = findViewById(R.id.btn_toolbar_back);
        TextView txtTitle = findViewById(R.id.txt_toolbar_title);
        RecyclerView rv = findViewById(R.id.recycler_list);
        emptyView = findViewById(R.id.view_empty);

        if (txtTitle != null) txtTitle.setText("Reading List");
        if (btnBack != null) btnBack.setOnClickListener(v -> finish());
        if (emptyView != null) {
            TextView t = emptyView.findViewById(R.id.txt_empty_title);
            TextView s = emptyView.findViewById(R.id.txt_empty_subtitle);
            if (t != null) t.setText("Reading List is empty");
            if (s != null) s.setText("Pages saved for offline reading will appear here.");
        }

        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ReadingAdapter();
        rv.setAdapter(adapter);
        loadData();
    }

    private void loadData() {
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<ReadingListItem> list = db.getReadingList();
            AppExecutors.getInstance().mainThread().execute(() -> {
                items.clear();
                items.addAll(list);
                adapter.notifyDataSetChanged();
                if (emptyView != null) emptyView.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private class ReadingAdapter extends RecyclerView.Adapter<ReadingAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View row = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_setting_row, parent, false);
            return new VH(row);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ReadingListItem item = items.get(position);
            holder.icon.setImageResource(R.drawable.ic_reader);
            String badge = (item.getOfflineArchivePath() != null ? "[Offline] " : "")
                    + (item.isRead() ? "[Read] " : "");
            holder.title.setText(badge + item.getTitle());
            holder.sub.setVisibility(View.VISIBLE);
            holder.sub.setText(item.getUrl());
            holder.itemView.setOnClickListener(v -> {
                String target = item.getOfflineArchivePath() != null && new File(item.getOfflineArchivePath()).exists()
                        ? "file://" + item.getOfflineArchivePath() : item.getUrl();
                Intent data = new Intent();
                data.putExtra("url", target);
                setResult(RESULT_OK, data);
                finish();
            });
            holder.itemView.setOnLongClickListener(v -> {
                new AlertDialog.Builder(ReadingListActivity.this)
                        .setTitle(item.getTitle())
                        .setItems(new String[]{item.isRead() ? "Mark Unread" : "Mark Read", "Delete"}, (d, w) ->
                                AppExecutors.getInstance().diskIO().execute(() -> {
                                    if (w == 0) db.markReadingListRead(item.getId(), !item.isRead());
                                    else db.deleteReadingListItem(item.getId());
                                    AppExecutors.getInstance().mainThread().execute(ReadingListActivity.this::loadData);
                                })).show();
                return true;
            });
        }

        @Override
        public int getItemCount() { return items.size(); }

        class VH extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView title, sub;
            VH(View v) {
                super(v);
                icon = v.findViewById(R.id.img_setting_icon);
                title = v.findViewById(R.id.txt_setting_title);
                sub = v.findViewById(R.id.txt_setting_subtitle);
            }
        }
    }
}
