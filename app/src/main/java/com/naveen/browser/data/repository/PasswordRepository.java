package com.naveen.browser.data.repository;

import android.content.Context;

import com.naveen.browser.model.SavedCredential;
import com.naveen.browser.security.CryptoVault;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Encrypted repository for saved website logins backed by {@link CryptoVault}.
 */
public class PasswordRepository {

    private static final String KEY_CREDENTIALS = "saved_credentials_v1";
    private final CryptoVault vault;

    public PasswordRepository(Context context) {
        this.vault = CryptoVault.getInstance(context);
    }

    public synchronized List<SavedCredential> getAll() {
        List<SavedCredential> list = new ArrayList<>();
        String raw = vault.getString(KEY_CREDENTIALS, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                list.add(new SavedCredential(
                        obj.optString("id"),
                        obj.optString("host"),
                        obj.optString("username"),
                        obj.optString("password"),
                        obj.optLong("updatedAt"),
                        obj.optBoolean("compromised", false)
                ));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public synchronized List<SavedCredential> findForHost(String host) {
        List<SavedCredential> matches = new ArrayList<>();
        if (host == null || host.isEmpty()) return matches;
        String cleanHost = host.toLowerCase().replace("www.", "");
        for (SavedCredential cred : getAll()) {
            if (cred.getOriginHost().toLowerCase().replace("www.", "").equals(cleanHost)) {
                matches.add(cred);
            }
        }
        return matches;
    }

    public synchronized void save(String originHost, String username, String password) {
        if (originHost == null || username == null || password == null) return;
        String cleanHost = originHost.toLowerCase();
        List<SavedCredential> all = getAll();
        List<SavedCredential> updated = new ArrayList<>();
        boolean replaced = false;
        for (SavedCredential c : all) {
            if (c.getOriginHost().equalsIgnoreCase(cleanHost) && c.getUsername().equals(username)) {
                updated.add(new SavedCredential(c.getId(), cleanHost, username, password, System.currentTimeMillis(), false));
                replaced = true;
            } else {
                updated.add(c);
            }
        }
        if (!replaced) {
            updated.add(0, new SavedCredential(UUID.randomUUID().toString(), cleanHost, username, password, System.currentTimeMillis(), false));
        }
        persist(updated);
    }

    public synchronized void markCompromised(String id, boolean compromised) {
        List<SavedCredential> all = getAll();
        for (SavedCredential c : all) {
            if (c.getId().equals(id)) {
                c.setCompromised(compromised);
            }
        }
        persist(all);
    }

    public synchronized void delete(String id) {
        List<SavedCredential> all = getAll();
        List<SavedCredential> remaining = new ArrayList<>();
        for (SavedCredential c : all) {
            if (!c.getId().equals(id)) remaining.add(c);
        }
        persist(remaining);
    }

    public synchronized void clearAll() {
        vault.remove(KEY_CREDENTIALS);
    }

    private void persist(List<SavedCredential> list) {
        JSONArray arr = new JSONArray();
        for (SavedCredential c : list) {
            try {
                JSONObject obj = new JSONObject();
                obj.put("id", c.getId());
                obj.put("host", c.getOriginHost());
                obj.put("username", c.getUsername());
                obj.put("password", c.getPassword());
                obj.put("updatedAt", c.getUpdatedAt());
                obj.put("compromised", c.isCompromised());
                arr.put(obj);
            } catch (Exception ignored) {}
        }
        vault.putString(KEY_CREDENTIALS, arr.toString());
    }
}
