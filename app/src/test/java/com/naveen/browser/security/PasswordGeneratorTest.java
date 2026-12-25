package com.naveen.browser.security;

import org.junit.Test;

import static org.junit.Assert.*;

/**
 * Unit tests for {@link PasswordGenerator}.
 */
public class PasswordGeneratorTest {

    @Test
    public void generate_respectsLengthBounds() {
        assertEquals(8, PasswordGenerator.generate(3, true, true, true).length());
        assertEquals(24, PasswordGenerator.generate(24, true, true, true).length());
        assertEquals(64, PasswordGenerator.generate(128, true, true, true).length());
    }

    @Test
    public void sha1Hex_producesStandard40CharUppercaseDigest() {
        String hash = PasswordGenerator.sha1Hex("password");
        assertEquals("5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8", hash);
    }
}
