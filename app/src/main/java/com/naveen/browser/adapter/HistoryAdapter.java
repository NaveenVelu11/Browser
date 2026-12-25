package com.naveen.browser.adapter;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.R;
import com.naveen.browser.model.HistoryItem;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * RecyclerView adapter for browsing history with automatic day-grouping headers
 * ("Today", "Yesterday", or formatted date).
 */
public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {

    public interface OnHistoryClickListener {
        void onHistoryClick(HistoryItem item);
        void onHistoryDelete(HistoryItem item);
    }

    private List<HistoryItem> items;
    private final OnHistoryClickListener listener;
    private final SimpleDateFormat dayFormat = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault());

    public HistoryAdapter(List<HistoryItem> items, OnHistoryClickListener listener) {
        this.items = items;
        this.listener = listener;
    }

    public void updateData(List<HistoryItem> newItems) {
        this.items = newItems;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HistoryItem item = items.get(position);
        holder.txtTitle.setText(item.getTitle() != null && !item.getTitle().isEmpty() ? item.getTitle() : item.getUrl());
        holder.txtUrl.setText(item.getUrl());

        String currentLabel = formatDayLabel(item.getTimestamp());
        String prevLabel = position > 0 ? formatDayLabel(items.get(position - 1).getTimestamp()) : "";
        if (!currentLabel.equals(prevLabel)) {
            holder.txtDayHeader.setVisibility(View.VISIBLE);
            holder.txtDayHeader.setText(currentLabel);
        } else {
            holder.txtDayHeader.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onHistoryClick(item);
        });

        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) listener.onHistoryDelete(item);
        });
    }

    private String formatDayLabel(long timestamp) {
        if (DateUtils.isToday(timestamp)) return "Today";
        if (DateUtils.isToday(timestamp + DateUtils.DAY_IN_MILLIS)) return "Yesterday";
        return dayFormat.format(new Date(timestamp));
    }

    @Override
    public int getItemCount() {
        return items != null ? items.size() : 0;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView txtDayHeader, txtTitle, txtUrl;
        ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtDayHeader = itemView.findViewById(R.id.txt_history_day_header);
            txtTitle = itemView.findViewById(R.id.txt_history_title);
            txtUrl = itemView.findViewById(R.id.txt_history_url);
            btnDelete = itemView.findViewById(R.id.btn_delete_history);
        }
    }
}
