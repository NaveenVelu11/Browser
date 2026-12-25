package com.naveen.browser.security;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * DNS-over-HTTPS (DoH) resolver supporting Cloudflare, Google, and Quad9 JSON endpoints.
 * Caches resolved A-records in memory with a bounded TTL to avoid repeated lookups.
 */
public final class DnsOverHttpsResolver {

    public static final int PROVIDER_CLOUDFLARE = 0;
    public static final int PROVIDER_GOOGLE = 1;
    public static final int PROVIDER_QUAD9 = 2;

    private static final long CACHE_TTL_MS = 5 * 60 * 1000L;
    private static final int MAX_CACHE_ENTRIES = 256;

    private static final class CacheEntry {
        final String ip;
        final long expiresAt;

        CacheEntry(String ip, long expiresAt) {
            this.ip = ip;
            this.expiresAt = expiresAt;
        }
    }

    private static final Map<String, CacheEntry> CACHE = new ConcurrentHashMap<>();

    private DnsOverHttpsResolver() {}

    /** Resolves {@code host} over HTTPS using the selected DoH provider. */
    public static String resolve(String host, int provider) {
        if (host == null || host.isEmpty()) return null;
        String cleanHost = host.toLowerCase();
        CacheEntry cached = CACHE.get(cleanHost);
        long now = System.currentTimeMillis();
        if (cached != null && cached.expiresAt > now) {
            return cached.ip;
        }

        String endpoint;
        switch (provider) {
            case PROVIDER_GOOGLE:
                endpoint = "https://dns.google/resolve?type=A&name=";
                break;
            case PROVIDER_QUAD9:
                endpoint = "https://dns.quad9.net:5053/dns-query?type=A&name=";
                break;
            case PROVIDER_CLOUDFLARE:
            default:
                endpoint = "https://cloudflare-dns.com/dns-query?type=A&name=";
                break;
        }

        HttpURLConnection conn = null;
        try {
            URL url = new URL(endpoint + URLEncoder.encode(cleanHost, "UTF-8"));
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(3000);
            conn.setRequestProperty("Accept", "application/dns-json");
            if (conn.getResponseCode() == 200) {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                JSONObject json = new JSONObject(sb.toString());
                JSONArray answers = json.optJSONArray("Answer");
                if (answers != null && answers.length() > 0) {
                    for (int i = 0; i < answers.length(); i++) {
                        JSONObject ans = answers.getJSONObject(i);
                        if (ans.optInt("type") == 1) {
                            String ip = ans.optString("data");
                            if (!ip.isEmpty()) {
                                if (CACHE.size() >= MAX_CACHE_ENTRIES) {
                                    CACHE.clear();
                                }
                                CACHE.put(cleanHost, new CacheEntry(ip, now + CACHE_TTL_MS));
                                return ip;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    public static String getProviderName(int provider) {
        switch (provider) {
            case PROVIDER_GOOGLE: return "Google (dns.google)";
            case PROVIDER_QUAD9: return "Quad9 (dns.quad9.net)";
            default: return "Cloudflare (1.1.1.1)";
        }
    }
}
