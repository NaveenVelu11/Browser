package com.naveen.browser.utils;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link WebUtils} URL processing, HTTPS upgrades, and XSS escaping.
 */
public class WebUtilsTest {

    @Test
    public void processUrlOrQuery_addsHttpsToBareDomain() {
        assertEquals("https://example.com", WebUtils.processUrlOrQuery("example.com", 0));
    }

    @Test
    public void processUrlOrQuery_encodesSearchQueryForGoogle() {
        String result = WebUtils.processUrlOrQuery("android browser architecture", 0);
        assertEquals("https://www.google.com/search?q=android+browser+architecture", result);
    }

    @Test
    public void processUrlOrQuery_supportsCustomSearchEngine() {
        String result = WebUtils.processUrlOrQuery("kotlin", 7, "https://kagi.com/search?q=%s");
        assertEquals("https://kagi.com/search?q=kotlin", result);
    }

    @Test
    public void upgradeToHttps_upgradesRemoteHttpButKeepsLocalhost() {
        assertEquals("https://example.org/test", WebUtils.upgradeToHttps("http://example.org/test"));
        assertEquals("http://localhost:8080/app", WebUtils.upgradeToHttps("http://localhost:8080/app"));
        assertEquals("http://127.0.0.1:3000", WebUtils.upgradeToHttps("http://127.0.0.1:3000"));
    }

    @Test
    public void getErrorHtml_escapesScriptInjection() {
        String html = WebUtils.getErrorHtml("Err", "Msg", "https://x.com/<script>alert(1)</script>");
        assertFalse(html.contains("<script>alert(1)</script>"));
    }
}
