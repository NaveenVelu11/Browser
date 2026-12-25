package com.naveen.browser.utils;

import android.net.Uri;
import android.webkit.WebResourceResponse;

import java.io.ByteArrayInputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * High-performance Ad & Tracker Blocker using O(1) host-suffix lookup,
 * bounded per-site counters, and safe cosmetic filtering.
 */
public final class AdBlocker {

    private static final Set<String> BLOCKED_ADS = new HashSet<>();
    private static final Set<String> BLOCKED_TRACKERS = new HashSet<>();

    private static final int MAX_SITE_STATS = 128;
    private static final Map<String, AtomicInteger> SITE_ADS_BLOCKED = Collections.synchronizedMap(
            new LinkedHashMap<String, AtomicInteger>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, AtomicInteger> eldest) {
                    return size() > MAX_SITE_STATS;
                }
            });
    private static final Map<String, AtomicInteger> SITE_TRACKERS_BLOCKED = Collections.synchronizedMap(
            new LinkedHashMap<String, AtomicInteger>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, AtomicInteger> eldest) {
                    return size() > MAX_SITE_STATS;
                }
            });

    private static final AtomicInteger PENDING_ADS_FLUSH = new AtomicInteger(0);
    private static final AtomicInteger PENDING_TRACKERS_FLUSH = new AtomicInteger(0);

    static {
        String[] ads = {
                "doubleclick.net", "googlesyndication.com", "googleadservices.com",
                "adservice.google.com", "pagead2.googlesyndication.com", "pagead.googlesyndication.com",
                "amazon-adsystem.com", "adnxs.com", "criteo.com", "outbrain.com", "taboola.com",
                "popads.net", "popcash.net", "adform.net", "rubiconproject.com", "pubmatic.com",
                "moatads.com", "openx.net", "exponential.com", "adcolony.com", "vungle.com",
                "inmobi.com", "unityads.unity3d.com", "adkey.biz", "adsterra.com", "propellerads.com",
                "exoclick.com", "juicyads.com", "clickadu.com", "adcash.com", "adroll.com",
                "mgid.com", "revcontent.com", "applovin.com", "ironsrc.com", "chartboost.com",
                "fyber.com", "leadbolt.com", "adtop.net", "bidswitch.net", "casalemedia.com",
                "contextweb.com", "indexww.com", "liadm.com", "media.net", "smartadserver.com",
                "yieldmo.com", "zemanta.com", "ad-delivery.net", "adhigh.net", "adsystem.ru",
                "aniview.com", "beop.io", "brid.tv", "cootlogix.com", "media.admob.com",
                "googleads.g.doubleclick.net", "static.doubleclick.net"
        };
        Collections.addAll(BLOCKED_ADS, ads);

        String[] trackers = {
                "google-analytics.com", "analytics.google.com", "googletagmanager.com",
                "scorecardresearch.com", "connect.facebook.net", "analytics.tiktok.com",
                "ads.twitter.com", "quantserve.com", "mixpanel.com", "segment.io",
                "hotjar.com", "bugsnag.com", "clarity.ms", "newrelic.com", "sentry.io",
                "amplitude.com", "appsflyer.com", "adjust.com", "branch.io", "omtrdc.net",
                "demdex.net", "everesttech.net", "krxd.net", "bluekai.com", "mathtag.com",
                "tns-counter.ru", "statcounter.com"
        };
        Collections.addAll(BLOCKED_TRACKERS, trackers);
    }

    private AdBlocker() {}

    /** Checks if {@code url} is an ad or tracker in O(labels) host-suffix time. */
    public static boolean isAdOrTracker(String url) {
        return isAdOrTracker(url, null, null);
    }

    /** Checks if {@code url} should be blocked given the current page host and preferences. */
    public static boolean isAdOrTracker(String url, String pageHost, PreferenceManager prefManager) {
        if (url == null || url.isEmpty()) return false;
        if (pageHost != null && prefManager != null && prefManager.isSiteShieldsDisabled(pageHost)) {
            return false;
        }

        boolean blockAds = prefManager == null || prefManager.isAdBlockEnabled();
        boolean blockTrackers = prefManager == null || prefManager.isTrackerBlockEnabled();
        if (!blockAds && !blockTrackers) return false;

        String host = extractHost(url);
        if (host != null) {
            if (blockTrackers && matchesDomainSet(host, BLOCKED_TRACKERS)) {
                recordBlockedTracker(pageHost, prefManager);
                return true;
            }
            if (blockAds && matchesDomainSet(host, BLOCKED_ADS)) {
                recordBlockedAd(pageHost, prefManager);
                return true;
            }
        }

        if (blockAds) {
            String lowerUrl = url.toLowerCase();
            if (lowerUrl.contains("/pagead/") || lowerUrl.contains("/googleads")
                    || lowerUrl.contains("ad_status") || lowerUrl.contains("video_ad_")
                    || lowerUrl.contains("ad_banner") || lowerUrl.contains("/popunder")
                    || lowerUrl.contains("/ad-provider/") || lowerUrl.contains("show_ad.js")
                    || lowerUrl.contains("/api/stats/ads") || lowerUrl.contains("get_midroll_info")
                    || lowerUrl.contains("gtag/js") || lowerUrl.contains("fbevents.js")) {
                recordBlockedAd(pageHost, prefManager);
                return true;
            }
        }

        return false;
    }

    private static String extractHost(String url) {
        try {
            String host = Uri.parse(url).getHost();
            return host != null ? host.toLowerCase() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** Walks domain labels right-to-left for O(1) exact/subdomain matching. */
    static boolean matchesDomainSet(String host, Set<String> domainSet) {
        String current = host;
        while (current != null && !current.isEmpty()) {
            if (domainSet.contains(current)) return true;
            int dot = current.indexOf('.');
            if (dot < 0 || dot == current.length() - 1) break;
            current = current.substring(dot + 1);
        }
        return false;
    }

    private static void recordBlockedAd(String host, PreferenceManager prefManager) {
        if (host != null) {
            String cleanHost = host.toLowerCase().replace("www.", "");
            synchronized (SITE_ADS_BLOCKED) {
                AtomicInteger counter = SITE_ADS_BLOCKED.get(cleanHost);
                if (counter == null) {
                    counter = new AtomicInteger(0);
                    SITE_ADS_BLOCKED.put(cleanHost, counter);
                }
                counter.incrementAndGet();
            }
        }
        if (prefManager != null && PENDING_ADS_FLUSH.incrementAndGet() >= 5) {
            int batch = PENDING_ADS_FLUSH.getAndSet(0);
            if (batch > 0) prefManager.incrementLifetimeBlockedAds(batch);
        }
    }

    private static void recordBlockedTracker(String host, PreferenceManager prefManager) {
        if (host != null) {
            String cleanHost = host.toLowerCase().replace("www.", "");
            synchronized (SITE_TRACKERS_BLOCKED) {
                AtomicInteger counter = SITE_TRACKERS_BLOCKED.get(cleanHost);
                if (counter == null) {
                    counter = new AtomicInteger(0);
                    SITE_TRACKERS_BLOCKED.put(cleanHost, counter);
                }
                counter.incrementAndGet();
            }
        }
        if (prefManager != null && PENDING_TRACKERS_FLUSH.incrementAndGet() >= 5) {
            int batch = PENDING_TRACKERS_FLUSH.getAndSet(0);
            if (batch > 0) prefManager.incrementLifetimeBlockedTrackers(batch);
        }
    }

    public static int getBlockedAdsCount(String host) {
        if (host == null) return 0;
        String cleanHost = host.toLowerCase().replace("www.", "");
        AtomicInteger count = SITE_ADS_BLOCKED.get(cleanHost);
        return count != null ? count.get() : 0;
    }

    public static int getBlockedTrackersCount(String host) {
        if (host == null) return 0;
        String cleanHost = host.toLowerCase().replace("www.", "");
        AtomicInteger count = SITE_TRACKERS_BLOCKED.get(cleanHost);
        return count != null ? count.get() : 0;
    }

    public static void resetSiteStats(String host) {
        if (host == null) return;
        String cleanHost = host.toLowerCase().replace("www.", "");
        SITE_ADS_BLOCKED.remove(cleanHost);
        SITE_TRACKERS_BLOCKED.remove(cleanHost);
    }

    /**
     * Safe cosmetic CSS filter avoiding broad wildcard substrings like [class*="ad-"]
     * that break legitimate layouts (e.g. "head-", "read-", "load-"), and without
     * infinite background polling timers.
     */
    public static String getCosmeticAdBlockScript() {
        return "(function(){" +
                "if(document.getElementById('deerone-cosmetic-adblock')) return;" +
                "var s=document.createElement('style');" +
                "s.id='deerone-cosmetic-adblock';" +
                "s.textContent='ins.adsbygoogle,.adsbygoogle,.ad-container,.ad-slot,.ad-wrapper," +
                "[id^=\"google_ads_\"],.sponsored-post,.sponsored-ad,.ytp-ad-module," +
                ".ytp-ad-overlay-container,#player-ads,ytd-promoted-sparkles-web-renderer," +
                "ytd-display-ad-renderer,ytd-action-companion-ad-renderer{display:none!important;}';" +
                "(document.head||document.documentElement).appendChild(s);" +
                "})();";
    }

    public static WebResourceResponse createEmptyResource(String url) {
        String mime = "text/plain";
        if (url != null) {
            String lower = url.toLowerCase();
            if (lower.endsWith(".js") || lower.contains(".js?")) mime = "application/javascript";
            else if (lower.endsWith(".css") || lower.contains(".css?")) mime = "text/css";
            else if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".gif") || lower.endsWith(".webp")) {
                mime = "image/png";
            }
        }
        return new WebResourceResponse(mime, "utf-8", new ByteArrayInputStream(new byte[0]));
    }
}
