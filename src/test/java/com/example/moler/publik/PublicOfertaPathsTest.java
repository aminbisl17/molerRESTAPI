package com.example.moler.publik;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

class PublicOfertaPathsTest {

    private static final String T = "abcDEF0123456789_-abcDEF0123456789_-abcdefg"; // 43

    @Test
    void tokenIRi_43KaraktereBase64Url_unik() {
        Set<String> te = new HashSet<>();
        for (int i = 0; i < 2000; i++) {
            String t = OfertaLinkuRegjistri.tokenIRi();
            assertTrue(t.matches(PublicOfertaPaths.TOKEN_REGEX), t);
            assertTrue(te.add(t), "duplicate token");
        }
    }

    @Test
    void token_ngaPathi() {
        assertEquals(43, T.length());
        assertEquals(T, PublicOfertaPaths.token("/oferta/" + T));
        assertEquals(T, PublicOfertaPaths.token("/public/oferta/" + T));
        assertEquals(T, PublicOfertaPaths.token("/public/oferta/" + T + "/prano"));
        assertEquals(T, PublicOfertaPaths.token("/public/oferta/" + T + "/refuzo"));

        assertEquals(T, PublicOfertaPaths.token("/public/oferta/" + T + "/pdf"));
        assertTrue(PublicOfertaPaths.isPdf("/public/oferta/" + T + "/pdf"));
        assertFalse(PublicOfertaPaths.isPdf("/public/oferta/" + T));
        assertNull(PublicOfertaPaths.token("/oferta/" + T + "/pdf"));
        assertNull(PublicOfertaPaths.token("/oferta/" + T + "/prano"));
        assertNull(PublicOfertaPaths.token("/public/oferta/" + T + "/fshi"));
        assertNull(PublicOfertaPaths.token("/oferta/shkurt"));
        assertNull(PublicOfertaPaths.token("/oferta/" + T + "x"));
        assertNull(PublicOfertaPaths.token("/oferta/../" + T));

        assertTrue(PublicOfertaPaths.isPublic("/oferta/x"));
        assertFalse(PublicOfertaPaths.isPublic("/ofertat/5"));
    }
}
