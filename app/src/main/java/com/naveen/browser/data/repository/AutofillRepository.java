package com.naveen.browser.data.repository;

import android.content.Context;

import com.naveen.browser.model.AutofillProfile;
import com.naveen.browser.security.CryptoVault;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Encrypted repository for user Autofill profiles (contacts, addresses, payment cards).
 */
public class AutofillRepository {

    private static final String KEY_PROFILES = "autofill_profiles_v1";
    private final CryptoVault vault;

    public AutofillRepository(Context context) {
        this.vault = CryptoVault.getInstance(context);
    }

    public synchronized List<AutofillProfile> getAll() {
        List<AutofillProfile> list = new ArrayList<>();
        String raw = vault.getString(KEY_PROFILES, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                list.add(new AutofillProfile(
                        o.optString("id"),
                        o.optString("type", AutofillProfile.TYPE_CONTACT),
                        o.optString("label"),
                        o.optString("fullName"),
                        o.optString("email"),
                        o.optString("phone"),
                        o.optString("addressLine"),
                        o.optString("city"),
                        o.optString("postalCode"),
                        o.optString("country"),
                        o.optString("cardNumber"),
                        o.optString("cardExpiry")
                ));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public synchronized void save(AutofillProfile profile) {
        List<AutofillProfile> all = getAll();
        List<AutofillProfile> updated = new ArrayList<>();
        boolean replaced = false;
        for (AutofillProfile p : all) {
            if (p.getId().equals(profile.getId())) {
                updated.add(profile);
                replaced = true;
            } else {
                updated.add(p);
            }
        }
        if (!replaced) updated.add(0, profile);
        persist(updated);
    }

    public synchronized void delete(String id) {
        List<AutofillProfile> all = getAll();
        List<AutofillProfile> remaining = new ArrayList<>();
        for (AutofillProfile p : all) {
            if (!p.getId().equals(id)) remaining.add(p);
        }
        persist(remaining);
    }

    public synchronized void clearAll() {
        vault.remove(KEY_PROFILES);
    }

    private void persist(List<AutofillProfile> list) {
        JSONArray arr = new JSONArray();
        for (AutofillProfile p : list) {
            try {
                JSONObject o = new JSONObject();
                o.put("id", p.getId());
                o.put("type", p.getType());
                o.put("label", p.getLabel());
                o.put("fullName", p.getFullName());
                o.put("email", p.getEmail());
                o.put("phone", p.getPhone());
                o.put("addressLine", p.getAddressLine());
                o.put("city", p.getCity());
                o.put("postalCode", p.getPostalCode());
                o.put("country", p.getCountry());
                o.put("cardNumber", p.getCardNumber());
                o.put("cardExpiry", p.getCardExpiry());
                arr.put(o);
            } catch (Exception ignored) {}
        }
        vault.putString(KEY_PROFILES, arr.toString());
    }
}
