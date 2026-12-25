package com.naveen.browser.ui.readinglist;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.ReadingListItem;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Reading List and Offline Pages manager.
 */
public class ReadingListActivity extends AppCompatActivity {

    private DatabaseHelper db;
    private final List<ReadingListItem> items = new ArrayList<>();
    private ReadingAdapter adapter;
    private TextView txtEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = DatabaseHelper.getInstance(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);

        TextView title = new TextView(this);
        title.setText("Reading List & Offline Pages");
        title.setTextSize(20);
        title.setPadding(pad, pad, pad, pad);
        root.addView(title);

        txtEmpty = new TextView(this);
        txtEmpty.setText("No saved reading list articles yet.");
        txtEmpty.setPadding(pad, pad, pad, pad);
        root.addView(txtEmpty);

        RecyclerView rv = new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ReadingAdapter();
        rv.setAdapter(adapter);
        root.addView(rv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        loadData();
    }

    private void loadData() {
        AppExecutors.getInstance().diskIO().execute(() -> {
            List<ReadingListItem> list = db.getReadingList();
            AppExecutors.getInstance().mainThread().execute(() -> {
                items.clear();
                items.addAll(list);
                adapter.notifyDataSetChanged();
                txtEmpty.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private class ReadingAdapter extends RecyclerView.Adapter<ReadingAdapter.VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LinearLayout row = new LinearLayout(parent.getContext());
            row.setOrientation(LinearLayout.VERTICAL);
            int p = (int) (14 * parent.getResources().getDisplayMetrics().density);
            row.setPadding(p, p, p, p);
            TextView tv1 = new TextView(parent.getContext()); tv1.setTextSize(15);
            TextView tv2 = new TextView(parent.getContext()); tv2.setTextSize(12);
            row.addView(tv1); row.addView(tv2);
            return new VH(row, tv1, tv2);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            ReadingListItem item = items.get(position);
            String badge = (item.getOfflineArchivePath() != null ? "[OFFLINE] " : "")
                    + (item.isRead() ? "[READ] " : "");
            holder.t1.setText(badge + item.getTitle());
            holder.t2.setText(item.getUrl());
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
                        .setItems(new String[]{item.isRead() ? "Mark Unread" : "Mark Read", "Delete"}, (d, w) -> {
                            AppExecutors.getInstance().diskIO().execute(() -> {
                                if (w == 0) db.markReadingListRead(item.getId(), !item.isRead());
                                else db.deleteReadingListItem(item.getId());
                                AppExecutors.getInstance().mainThread().execute(ReadingListActivity.this::loadData);
                            });
                        }).show();
                return true;
            });
        }

        @Override
        public int getItemCount() { return items.size(); }

        class VH extends RecyclerView.ViewHolder {
            final TextView t1, t2;
            VH(View v, TextView t1, TextView t2) { super(v); this.t1 = t1; this.t2 = t2; }
        }
    }
}
