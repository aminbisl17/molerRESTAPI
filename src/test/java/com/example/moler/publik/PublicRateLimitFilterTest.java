package com.example.moler.publik;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.concurrent.atomic.AtomicLong;

class PublicRateLimitFilterTest {

    @Test
    void get30_post5_neMinute_pastajRivendoset() {
        AtomicLong ora = new AtomicLong(1_000_000);
        PublicRateLimitFilter f = new PublicRateLimitFilter(ora::get);

        for (int i = 0; i < 30; i++) assertTrue(f.lejo("1.1.1.1", false));
        assertFalse(f.lejo("1.1.1.1", false));

        for (int i = 0; i < 5; i++) assertTrue(f.lejo("1.1.1.1", true));
        assertFalse(f.lejo("1.1.1.1", true));

        // another IP has its own limit
        assertTrue(f.lejo("2.2.2.2", true));

        ora.addAndGet(60_000);
        assertTrue(f.lejo("1.1.1.1", true));
        assertTrue(f.lejo("1.1.1.1", false));
    }

    @Test
    void ip_merrHyrjenEFundit_teXForwardedFor() {
        MockHttpServletRequest r = new MockHttpServletRequest();
        r.setRemoteAddr("10.0.0.1");
        assertEquals("10.0.0.1", PublicRateLimitFilter.ip(r));

        r.addHeader("X-Forwarded-For", "9.9.9.9, 5.6.7.8:51234");
        assertEquals("5.6.7.8", PublicRateLimitFilter.ip(r));

        MockHttpServletRequest r6 = new MockHttpServletRequest();
        r6.addHeader("X-Forwarded-For", "[2001:db8::1]:443");
        assertEquals("2001:db8::1", PublicRateLimitFilter.ip(r6));
    }
}
