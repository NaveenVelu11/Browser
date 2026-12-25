package com.naveen.browser.utils;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.text.TextUtils;
import android.webkit.URLUtil;
import android.webkit.WebSettings;
import android.webkit.WebView;

import com.naveen.browser.MainActivity;
import com.naveen.browser.R;

import java.net.URLEncoder;
import java.util.regex.Pattern;

/**
 * Web URL, User-Agent, Reader, Error-page, and Intent utilities for DeerOne Browser.
 */
public final class WebUtils {

    public static final String MOBILE_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36";

    public static final String DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

    public static final String TABLET_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 13; Tablet) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

    private static final Pattern WEB_URL_PATTERN = Pattern.compile(
            "^(https?://)?(([a-zA-Z0-9\\-]+\\.)+[a-zA-Z]{2,}|localhost|\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})(:\\d+)?(/.*)?$"
    );

    private WebUtils() {}

    public static String formatUrlForDisplay(String url) {
        if (url == null || url.trim().isEmpty() || url.equalsIgnoreCase("about:blank")) return "";
        try {
            Uri uri = Uri.parse(url);
            String host = uri.getHost();
            if (host != null && !host.isEmpty()) {
                return host.startsWith("www.") ? host.substring(4) : host;
            }
        } catch (Exception ignored) {}
        return url;
    }

    public static void setDesktopMode(WebView webView, boolean enable) {
        if (webView == null) return;
        WebSettings settings = webView.getSettings();
        if (enable) {
            settings.setUserAgentString(DESKTOP_USER_AGENT);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
        } else {
            settings.setUserAgentString(MOBILE_USER_AGENT);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);
        }
    }

    public static String processUrlOrQuery(String input, int searchEngineIndex) {
        return processUrlOrQuery(input, searchEngineIndex, null);
    }

    /**
     * Resolves user omnibox input into a loadable URL or search engine query URL.
     * Supports standard URLs, localhost/IPs, search engines (0-6), and custom "%s" engines (7).
     */
    public static String processUrlOrQuery(String input, int searchEngineIndex, String customSearchUrl) {
        if (input == null || input.trim().isEmpty()) {
            return PreferenceManager.DEFAULT_HOMEPAGE;
        }
        String trimmed = input.trim();
        if (trimmed.equalsIgnoreCase("about:blank") || trimmed.startsWith("javascript:")
                || trimmed.startsWith("data:") || trimmed.startsWith("file://")
                || trimmed.startsWith("content://")) {
            return trimmed;
        }

        if (!trimmed.contains(" ") && (trimmed.startsWith("http://") || trimmed.startsWith("https://")
                || WEB_URL_PATTERN.matcher(trimmed).matches())) {
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                return "https://" + trimmed;
            }
            return trimmed;
        }

        try {
            String q = URLEncoder.encode(trimmed, "UTF-8");
            if (searchEngineIndex == 7 && customSearchUrl != null && customSearchUrl.contains("%s")) {
                return customSearchUrl.replace("%s", q);
            }
            switch (searchEngineIndex) {
                case 1: return "https://duckduckgo.com/?q=" + q;
                case 2: return "https://www.bing.com/search?q=" + q;
                case 3: return "https://search.brave.com/search?q=" + q;
                case 4: return "https://search.yahoo.com/search?p=" + q;
                case 5: return "https://www.ecosia.org/search?q=" + q;
                case 6: return "https://www.startpage.com/sp/search?query=" + q;
                default: return "https://www.google.com/search?q=" + q;
            }
        } catch (Exception e) {
            return "https://www.google.com/search?q=" + Uri.encode(trimmed);
        }
    }

    public static String getSuggestionsUrl(String query, int searchEngineIndex) {
        String q = Uri.encode(query);
        if (searchEngineIndex == 1) {
            return "https://duckduckgo.com/ac/?q=" + q + "&type=list";
        }
        return "https://suggestqueries.google.com/complete/search?client=firefox&q=" + q;
    }

    public static String upgradeToHttps(String url) {
        if (url != null && url.startsWith("http://")) {
            // Do not upgrade local/LAN hosts to HTTPS
            try {
                String host = java.net.URI.create(url).getHost();
                if (host != null && (host.equals("localhost") || host.equals("127.0.0.1") || host.startsWith("192.168.") || host.startsWith("10."))) {
                    return url;
                }
            } catch (Exception ignored) {}
            return "https://" + url.substring(7);
        }
        return url;
    }

    public static String getTranslateUrl(String url) {
        try {
            return "https://translate.google.com/translate?sl=auto&tl=en&u="
                    + URLEncoder.encode(url, "UTF-8");
        } catch (Exception e) {
            return "https://translate.google.com/translate?u=" + Uri.encode(url);
        }
    }

    public static boolean handleSpecialIntents(Context context, String url) {
        if (url == null) return false;
        if (url.startsWith("tel:") || url.startsWith("mailto:") || url.startsWith("geo:")
                || url.startsWith("whatsapp:") || url.startsWith("intent:") || url.startsWith("market:")) {
            try {
                Intent intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                    return true;
                }
            } catch (Exception e) {
                try {
                    Intent fallback = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(fallback);
                    return true;
                } catch (Exception ignored) {}
            }
        }
        return false;
    }

    public static void createPwaShortcut(Context context, String title, String url, Bitmap favicon) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ShortcutManager sm = context.getSystemService(ShortcutManager.class);
            if (sm != null && sm.isRequestPinShortcutSupported()) {
                Intent intent = new Intent(context, MainActivity.class);
                intent.setAction(Intent.ACTION_VIEW);
                intent.setData(Uri.parse(url));
                Icon icon = favicon != null
                        ? Icon.createWithBitmap(favicon)
                        : Icon.createWithResource(context, R.drawable.ic_browser);
                ShortcutInfo info = new ShortcutInfo.Builder(context, "pwa_" + url.hashCode())
                        .setShortLabel(title != null && !title.isEmpty() ? title : "Shortcut")
                        .setIcon(icon)
                        .setIntent(intent)
                        .build();
                sm.requestPinShortcut(info, null);
            }
        }
    }

    public static String getLongPressScript() {
        return "(function(){" +
                "if(window.__deerOneLpBound) return; window.__deerOneLpBound=true;" +
                "window.addEventListener('contextmenu', function(e){" +
                "  var elem = e.target;" +
                "  if(!elem) return;" +
                "  var tag = elem.tagName ? elem.tagName.toLowerCase() : '';" +
                "  var extra = ''; var type = 'unknown';" +
                "  if(tag === 'img'){ type = 'image'; extra = elem.src; }" +
                "  else if(tag === 'video' || tag === 'audio'){" +
                "    type = 'video'; extra = elem.src || (elem.querySelector('source') ? elem.querySelector('source').src : '');" +
                "  } else if(elem.closest && elem.closest('a')){" +
                "    var anchor = elem.closest('a');" +
                "    var imgInside = anchor.querySelector('img');" +
                "    if(imgInside){ type = 'image_link'; extra = JSON.stringify({link: anchor.href, img: imgInside.src}); }" +
                "    else { type = 'link'; extra = anchor.href; }" +
                "  }" +
                "  if(type !== 'unknown' && extra && window.AndroidLongPress){" +
                "    window.AndroidLongPress.onLongPress(type, extra);" +
                "  }" +
                "});" +
                "})();";
    }

    public static String getMuteMediaScript(boolean mute) {
        String val = mute ? "true" : "false";
        return "(function(){var m=document.querySelectorAll('video,audio');" +
                "for(var i=0;i<m.length;i++){m[i].muted=" + val + ";}})();";
    }

    public static String getFingerprintingProtectionScript() {
        return "(function(){" +
                "try{" +
                "Object.defineProperty(navigator,'hardwareConcurrency',{get:function(){return 4;}});" +
                "Object.defineProperty(navigator,'deviceMemory',{get:function(){return 4;}});" +
                "if(navigator.doNotTrack!=='1'){Object.defineProperty(navigator,'doNotTrack',{get:function(){return '1';}});}" +
                "}catch(e){}" +
                "})();";
    }

    public static String getHighContrastScript() {
        return "(function(){" +
                "if(document.getElementById('deerone-high-contrast')) return;" +
                "var s=document.createElement('style');s.id='deerone-high-contrast';" +
                "s.textContent='html{filter:contrast(1.35)!important;}';" +
                "(document.head||document.documentElement).appendChild(s);" +
                "})();";
    }

    public static String getOpenSearchDetectScript() {
        return "(function(){" +
                "var l=document.querySelector('link[rel=\"search\"][type=\"application/opensearchdescription+xml\"]');" +
                "return l ? JSON.stringify({title:l.title||document.title,href:l.href}) : '';" +
                "})();";
    }

    /** Escapes HTML special characters to prevent XSS in generated error/reader pages. */
    public static String escapeHtml(String text) {
        if (text == null) return "";
        StringBuilder sb = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default: sb.append(c); break;
            }
        }
        return sb.toString();
    }

    public static String getErrorHtml(String title, String message, String failedUrl) {
        String safeTitle = escapeHtml(title);
        String safeMsg = escapeHtml(message);
        String safeUrl = escapeHtml(failedUrl);
        return "<!DOCTYPE html><html><head><meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">" +
                "<style>" +
                "body{font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;" +
                "background:#202124;color:#F1F3F4;display:flex;flex-direction:column;align-items:center;" +
                "justify-content:center;min-height:100vh;margin:0;padding:24px;box-sizing:border-box;text-align:center;}" +
                ".card{background:#292A2D;border:1px solid #3C4043;border-radius:20px;padding:28px 22px;max-width:380px;width:100%;}" +
                "h2{color:#8AB4F8;margin:12px 0 8px;font-size:20px;}" +
                "p{color:#9AA0A6;font-size:14px;line-height:1.5;margin:0 0 20px;}" +
                ".btn{background:#1A73E8;color:#fff;border:none;padding:11px 26px;border-radius:24px;" +
                "font-size:14px;font-weight:600;cursor:pointer;display:inline-block;text-decoration:none;}" +
                ".url{font-size:11px;color:#5F6368;word-break:break-all;margin-top:16px;}" +
                "</style></head><body><div class=\"card\">" +
                "<svg width=\"56\" height=\"56\" viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"#8AB4F8\" stroke-width=\"2\" stroke-linecap=\"round\" stroke-linejoin=\"round\">" +
                "<circle cx=\"12\" cy=\"12\" r=\"10\"></circle><line x1=\"12\" y1=\"8\" x2=\"12\" y2=\"12\"></line><line x1=\"12\" y1=\"16\" x2=\"12.01\" y2=\"16\"></line></svg>" +
                "<h2>" + safeTitle + "</h2><p>" + safeMsg + "</p>" +
                "<button class=\"btn\" onclick=\"location.reload()\">Reload</button>" +
                "<div class=\"url\">" + safeUrl + "</div></div></body></html>";
    }
}
