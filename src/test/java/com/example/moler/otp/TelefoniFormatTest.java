package com.example.moler.otp;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TelefoniFormatTest {

    private static String n(String s) {
        return TelefoniFormat.normalizo(s, "383");
    }

    @Test
    void format_teNdryshme_njeRezultat() {
        assertEquals("+38345380871", n("045380871"));
        assertEquals("+38345380871", n("045 380 871"));
        assertEquals("+38345380871", n("045-380-871"));
        assertEquals("+38345380871", n("+383 45 380 871"));
        assertEquals("+38345380871", n("0038345380871"));
        assertEquals("+38345380871", n("38345380871"));
        assertEquals("+38345380871", n("45380871"));
        assertEquals("+38970123456", n("+389 70 123 456"));
    }

    @Test
    void jovalid_null() {
        assertNull(n(null));
        assertNull(n(""));
        assertNull(n("abc"));
        assertNull(n("12"));
        assertNull(n("+0123456789"));
    }

    @Test
    void teNjejte() {
        assertTrue(TelefoniFormat.teNjejte("045380871", "+38345380871", "383"));
        assertFalse(TelefoniFormat.teNjejte("045380871", "044380871", "383"));
        assertFalse(TelefoniFormat.teNjejte(null, "044380871", "383"));
    }
}
