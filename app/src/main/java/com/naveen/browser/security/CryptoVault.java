package com.naveen.browser.security;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

/**
 * Hardware-backed encrypted storage vault using Android Keystore ({@link MasterKey})
 * and {@link EncryptedSharedPreferences} (AES-256-GCM / AES-256-SIV) for passwords and autofill data.
 */
public final class CryptoVault {

    private static final String TAG = "CryptoVault";
    private static final String VAULT_NAME = "deerone_secure_vault";

    private static volatile CryptoVault instance;
    private final SharedPreferences securePrefs;

    private CryptoVault(Context context) {
        SharedPreferences prefs;
        try {
            MasterKey masterKey = new MasterKey.Builder(context.getApplicationContext())
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build();
            prefs = EncryptedSharedPreferences.create(
                    context.getApplicationContext(),
                    VAULT_NAME,
                    masterKey,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            );
        } catch (Exception e) {
            Log.e(TAG, "Keystore EncryptedSharedPreferences unavailable, falling back to private prefs", e);
            prefs = context.getApplicationContext().getSharedPreferences(VAULT_NAME + "_fallback", Context.MODE_PRIVATE);
        }
        this.securePrefs = prefs;
    }

    /** Returns the singleton {@link CryptoVault} instance. */
    public static CryptoVault getInstance(Context context) {
        if (instance == null) {
            synchronized (CryptoVault.class) {
                if (instance == null) {
                    instance = new CryptoVault(context);
                }
            }
        }
        return instance;
    }

    public String getString(String key, String defaultValue) {
        return securePrefs.getString(key, defaultValue);
    }

    public void putString(String key, String value) {
        securePrefs.edit().putString(key, value).apply();
    }

    public void remove(String key) {
        securePrefs.edit().remove(key).apply();
    }

    public void clearAll() {
        securePrefs.edit().clear().apply();
    }
}
