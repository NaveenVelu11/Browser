package com.naveen.browser.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.naveen.browser.R;
import com.naveen.browser.browser.OmniboxSuggestionProvider.Suggestion;

import java.util.ArrayList;
import java.util.List;

/**
 * RecyclerView adapter for Chrome-style Omnibox autocomplete suggestions.
 */
public class OmniboxSuggestionsAdapter extends RecyclerView.Adapter<OmniboxSuggestionsAdapter.ViewHolder> {

    public interface OnSuggestionClickListener {
        void onSuggestionClick(Suggestion suggestion);
        void onSuggestionFill(Suggestion suggestion);
    }

    private final List<Suggestion> items = new ArrayList<>();
    private final OnSuggestionClickListener listener;

    public OmniboxSuggestionsAdapter(OnSuggestionClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<Suggestion> newItems) {
        items.clear();
        if (newItems != null) items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_omnibox_suggestion, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Suggestion s = items.get(position);
        holder.txtTitle.setText(s.title != null && !s.title.isEmpty() ? s.title : s.url);
        if (s.type == Suggestion.TYPE_SEARCH) {
            holder.txtUrl.setVisibility(View.GONE);
            holder.imgIcon.setImageResource(R.drawable.ic_search);
        } else {
            holder.txtUrl.setVisibility(View.VISIBLE);
            holder.txtUrl.setText(s.url);
            holder.imgIcon.setImageResource(s.type == Suggestion.TYPE_BOOKMARK
                    ? R.drawable.ic_bookmark : R.drawable.ic_history);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) listener.onSuggestionClick(s);
        });
        holder.btnFill.setOnClickListener(v -> {
            if (listener != null) listener.onSuggestionFill(s);
        });
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView imgIcon, btnFill;
        TextView txtTitle, txtUrl;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            imgIcon = itemView.findViewById(R.id.img_suggestion_icon);
            btnFill = itemView.findViewById(R.id.btn_suggestion_fill);
            txtTitle = itemView.findViewById(R.id.txt_suggestion_title);
            txtUrl = itemView.findViewById(R.id.txt_suggestion_url);
        }
    }
}
