package com.naveen.browser.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.R;
import com.naveen.browser.model.WebTab;

import java.util.List;

/**
 * Adapter for Chrome-style Grid/List Tab Switcher with preview thumbnails,
 * group badges, pinned/muted indicators, and per-tab action menu.
 */
public class TabsAdapter extends RecyclerView.Adapter<TabsAdapter.ViewHolder> {

    public interface OnTabClickListener {
        void onTabSelect(int position);
        void onTabClose(int position);
        void onTabOptions(int position, View anchor);
    }

    private final List<WebTab> tabs;
    private final OnTabClickListener listener;
    private int activeTabIndex = 0;
    private boolean isGridMode = true;

    public TabsAdapter(List<WebTab> tabs, OnTabClickListener listener) {
        this.tabs = tabs;
        this.listener = listener;
    }

    public void setActiveTabIndex(int activeTabIndex) {
        this.activeTabIndex = activeTabIndex;
    }

    public void setGridMode(boolean gridMode) {
        this.isGridMode = gridMode;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_tab, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        WebTab tab = tabs.get(position);
        holder.txtTitle.setText(tab.getTitle());
        holder.txtUrl.setText(tab.isIncognito() ? "Incognito" : tab.getUrl());

        holder.imgThumbnail.setVisibility(isGridMode ? View.VISIBLE : View.GONE);
        if (isGridMode) {
            if (tab.getThumbnail() != null && !tab.getThumbnail().isRecycled()) {
                holder.imgThumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
                holder.imgThumbnail.setImageBitmap(tab.getThumbnail());
            } else {
                holder.imgThumbnail.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
                holder.imgThumbnail.setImageResource(tab.isIncognito() ? R.drawable.ic_incognito : R.drawable.ic_browser);
            }
        }

        holder.imgBadge.setImageResource(tab.isIncognito() ? R.drawable.ic_incognito : R.drawable.ic_browser);
        holder.cardRoot.setCardElevation(position == activeTabIndex ? 8f : 2f);

        if (tab.getGroupName() != null && !tab.getGroupName().isEmpty()) {
            holder.viewGroupIndicator.setVisibility(View.VISIBLE);
        } else {
            holder.viewGroupIndicator.setVisibility(View.GONE);
        }

        StringBuilder flags = new StringBuilder();
        if (tab.isPinned()) flags.append("PINNED ");
        if (tab.isMuted()) flags.append("MUTED ");
        if (tab.isDesktopMode()) flags.append("DESKTOP ");
        if (tab.getGroupName() != null) flags.append("[").append(tab.getGroupName()).append("]");
        if (flags.length() > 0) {
            holder.txtFlags.setVisibility(View.VISIBLE);
            holder.txtFlags.setText(flags.toString().trim());
        } else {
            holder.txtFlags.setVisibility(View.GONE);
        }

        if (tab.isIncognito()) {
            holder.cardRoot.setCardBackgroundColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.incognitoCard));
        }

        holder.itemView.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            if (listener != null && pos != RecyclerView.NO_POSITION) listener.onTabSelect(pos);
        });

        holder.btnClose.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            if (listener != null && pos != RecyclerView.NO_POSITION) listener.onTabClose(pos);
        });

        holder.btnMore.setOnClickListener(v -> {
            int pos = holder.getAdapterPosition();
            if (listener != null && pos != RecyclerView.NO_POSITION) listener.onTabOptions(pos, v);
        });
    }

    @Override
    public int getItemCount() {
        return tabs != null ? tabs.size() : 0;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        CardView cardRoot;
        View viewGroupIndicator;
        ImageView imgBadge, imgThumbnail;
        TextView txtTitle, txtUrl, txtFlags;
        ImageButton btnClose, btnMore;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardRoot = itemView.findViewById(R.id.card_tab_root);
            viewGroupIndicator = itemView.findViewById(R.id.view_group_indicator);
            imgBadge = itemView.findViewById(R.id.img_tab_badge);
            imgThumbnail = itemView.findViewById(R.id.img_tab_thumbnail);
            txtTitle = itemView.findViewById(R.id.txt_tab_title);
            txtUrl = itemView.findViewById(R.id.txt_tab_url);
            txtFlags = itemView.findViewById(R.id.txt_tab_flags);
            btnClose = itemView.findViewById(R.id.btn_close_item_tab);
            btnMore = itemView.findViewById(R.id.btn_tab_more);
        }
    }
}
