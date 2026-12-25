package com.naveen.browser.utils;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link AdBlocker} host-suffix matching and safe cosmetic CSS.
 */
public class AdBlockerTest {

    @Test
    public void matchesDomainSet_matchesExactAndSubdomainsOnly() {
        Set<String> set = new HashSet<>();
        set.add("doubleclick.net");

        assertTrue(AdBlocker.matchesDomainSet("doubleclick.net", set));
        assertTrue(AdBlocker.matchesDomainSet("ad.g.doubleclick.net", set));
        assertFalse(AdBlocker.matchesDomainSet("notdoubleclick.net", set));
        assertFalse(AdBlocker.matchesDomainSet("example.com", set));
    }

    @Test
    public void cosmeticScript_avoidsBroadWildcardFalsePositives() {
        String css = AdBlocker.getCosmeticAdBlockScript();
        assertFalse(css.contains("[class*=\"ad-\"]"));
        assertFalse(css.contains("setInterval"));
    }
}
