package com.example.moler.publik;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

class OfertaFormatTest {

    @Test
    void para() {
        assertEquals("2.500,00 €", OfertaFormat.para(new BigDecimal("2500")));
        assertEquals("0,00 €", OfertaFormat.para(null));
        assertEquals("450,01 €", OfertaFormat.para(new BigDecimal("450.005")));
    }

    @Test
    void m2_dhePerqindja() {
        assertEquals("150,5 m²", OfertaFormat.m2(new BigDecimal("150.50")));
        assertEquals("120 m²", OfertaFormat.m2(new BigDecimal("120.00")));
        assertEquals("1.200,25 m²", OfertaFormat.m2(new BigDecimal("1200.25")));
        assertEquals("18%", OfertaFormat.perqindja(new BigDecimal("18")));
        assertEquals("8,5%", OfertaFormat.perqindja(new BigDecimal("8.50")));
    }

    @Test
    void datat() {
        LocalDateTime d = LocalDateTime.of(2026, 12, 6, 14, 30, 59);
        assertEquals("6 dhjetor 2026", OfertaFormat.data(d));
        assertEquals("6 dhjetor 2026, 14:30", OfertaFormat.dataOra(d));
        assertEquals("1 nëntor 2026, 09:05", OfertaFormat.dataOra(LocalDateTime.of(2026, 11, 1, 9, 5)));
        assertEquals("", OfertaFormat.data(null));
    }

    @Test
    void slug() {
        assertEquals("Endrit-Ceku", OfertaFormat.slug("Ëndrit Çeku"));
        assertEquals("Arta-Krasniqi", OfertaFormat.slug("  Arta   Krasniqi!! "));
        assertEquals("eee", OfertaFormat.slug("ëëë?"));
        assertEquals("klienti", OfertaFormat.slug("???"));
        assertEquals("klienti", OfertaFormat.slug(null));
        assertEquals("klienti", OfertaFormat.slug("---"));
        String gjate = OfertaFormat.slug("Aaaaaaaaaa Bbbbbbbbbb Cccccccccc Dddddddddd Eeeee");
        assertTrue(gjate.length() <= 40, gjate);
        assertFalse(gjate.endsWith("-"));
    }

    @Test
    void html_escape() {
        assertEquals("&lt;b&gt;A &amp; B&lt;/b&gt; &quot;x&quot; &#39;y&#39;", OfertaFormat.html("<b>A & B</b> \"x\" 'y'"));
        assertEquals("a<br/>b<br/>&lt;c&gt;", OfertaFormat.htmlMeRreshta("a\r\nb\n<c>"));
        assertEquals("ab", OfertaFormat.html("a\u0001b"));
    }
}
