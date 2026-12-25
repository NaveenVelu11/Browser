package com.naveen.browser.browser;

import android.content.Context;

import com.naveen.browser.db.DatabaseHelper;
import com.naveen.browser.di.AppExecutors;
import com.naveen.browser.model.BookmarkItem;
import com.naveen.browser.model.HistoryItem;
import com.naveen.browser.utils.WebUtils;

import org.json.JSONArray;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Provides Chrome-style Omnibox suggestions combining local Bookmarks, History,
 * and remote Search Engine autocomplete on background threads.
 */
public class OmniboxSuggestionProvider {

    public static final class Suggestion {
        public static final int TYPE_SEARCH = 0;
        public static final int TYPE_HISTORY = 1;
        public static final int TYPE_BOOKMARK = 2;

        public final int type;
        public final String title;
        public final String url;

        public Suggestion(int type, String title, String url) {
            this.type = type;
            this.title = title;
            this.url = url;
        }
    }

    public interface Callback {
        void onSuggestions(String query, List<Suggestion> suggestions);
    }

    private final DatabaseHelper db;
    private final AppExecutors executors;

    public OmniboxSuggestionProvider(Context context) {
        this.db = DatabaseHelper.getInstance(context);
        this.executors = AppExecutors.getInstance();
    }

    public void querySuggestions(String query, int searchEngineIndex, boolean isIncognito, Callback callback) {
        if (query == null || query.trim().isEmpty()) {
            callback.onSuggestions("", new ArrayList<>());
            return;
        }
        String trimmed = query.trim();
        executors.networkIO().execute(() -> {
            List<Suggestion> results = new ArrayList<>();
            Set<String> seenUrls = new LinkedHashSet<>();

            // 1. Bookmarks
            List<BookmarkItem> bookmarks = db.getAllBookmarks(trimmed);
            for (int i = 0; i < Math.min(3, bookmarks.size()); i++) {
                BookmarkItem b = bookmarks.get(i);
                if (!b.isFolder() && b.getUrl() != null && seenUrls.add(b.getUrl())) {
                    results.add(new Suggestion(Suggestion.TYPE_BOOKMARK, b.getTitle(), b.getUrl()));
                }
            }

            // 2. History
            List<HistoryItem> history = db.getHistory(trimmed, 4);
            for (HistoryItem h : history) {
                if (h.getUrl() != null && seenUrls.add(h.getUrl())) {
                    results.add(new Suggestion(Suggestion.TYPE_HISTORY, h.getTitle(), h.getUrl()));
                }
            }

            // 3. Remote Search Suggestions (skip in Incognito for zero-leak privacy)
            if (!isIncognito && trimmed.length() >= 2) {
                List<String> remote = fetchRemoteSuggestions(trimmed, searchEngineIndex);
                for (int i = 0; i < Math.min(5, remote.size()); i++) {
                    String s = remote.get(i);
                    results.add(new Suggestion(Suggestion.TYPE_SEARCH, s, s));
                }
            }

            executors.mainThread().execute(() -> callback.onSuggestions(trimmed, results));
        });
    }

    private List<String> fetchRemoteSuggestions(String query, int engineIndex) {
        List<String> out = new ArrayList<>();
        HttpURLConnection conn = null;
        try {
            URL url = new URL(WebUtils.getSuggestionsUrl(query, engineIndex));
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(2000);
            conn.setReadTimeout(2000);
            conn.setRequestProperty("User-Agent", WebUtils.MOBILE_USER_AGENT);
            if (conn.getResponseCode() == 200) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                JSONArray root = new JSONArray(sb.toString());
                if (root.length() >= 2) {
                    JSONArray suggestions = root.getJSONArray(1);
                    for (int i = 0; i < suggestions.length(); i++) {
                        out.add(suggestions.getString(i));
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return out;
    }
}
