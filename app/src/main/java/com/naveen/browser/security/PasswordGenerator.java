package com.naveen.browser.security;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * Cryptographically secure password generator, strength evaluator,
 * and k-anonymity breach/leak checker (SHA-1 prefix query).
 */
public final class PasswordGenerator {

    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "!@#$%^&*()-_=+[]{}";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordGenerator() {}

    /**
     * Generates a strong random password guaranteeing at least one character
     * from each enabled character class.
     */
    public static String generate(int length, boolean useUpper, boolean useDigits, boolean useSymbols) {
        int safeLen = Math.max(8, Math.min(64, length));
        StringBuilder pool = new StringBuilder(LOWER);
        StringBuilder out = new StringBuilder(safeLen);

        out.append(LOWER.charAt(RANDOM.nextInt(LOWER.length())));
        if (useUpper) {
            pool.append(UPPER);
            out.append(UPPER.charAt(RANDOM.nextInt(UPPER.length())));
        }
        if (useDigits) {
            pool.append(DIGITS);
            out.append(DIGITS.charAt(RANDOM.nextInt(DIGITS.length())));
        }
        if (useSymbols) {
            pool.append(SYMBOLS);
            out.append(SYMBOLS.charAt(RANDOM.nextInt(SYMBOLS.length())));
        }

        while (out.length() < safeLen) {
            out.append(pool.charAt(RANDOM.nextInt(pool.length())));
        }

        // Fisher-Yates shuffle
        char[] chars = out.toString().toCharArray();
        for (int i = chars.length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        return new String(chars);
    }

    /** Computes SHA-1 hex digest (uppercase) for k-anonymity leak checking. */
    public static String sha1Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format(Locale.US, "%02X", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * Checks whether a password appears in public breach corpora using k-anonymity
     * (only the first 5 hex characters of the SHA-1 hash are sent over HTTPS).
     * Must be called on a background thread.
     */
    public static boolean isPasswordLeaked(String password) {
        if (password == null || password.isEmpty()) return false;
        String hash = sha1Hex(password);
        if (hash.length() < 40) return false;
        String prefix = hash.substring(0, 5);
        String suffix = hash.substring(5);

        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://api.pwnedpasswords.com/range/" + prefix);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            conn.setRequestProperty("Add-Padding", "true");
            if (conn.getResponseCode() == 200) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        int colon = line.indexOf(':');
                        if (colon > 0) {
                            String candidate = line.substring(0, colon).trim();
                            if (candidate.equalsIgnoreCase(suffix)) {
                                return true;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // Network unavailable or timeout — fail open gracefully.
        } finally {
            if (conn != null) conn.disconnect();
        }
        return false;
    }
}
