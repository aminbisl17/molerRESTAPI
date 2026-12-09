package com.example.moler.publik;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.Locale;

/** Albanian formats for the offer PDF (and anything else that needs them). */
public final class OfertaFormat {

    private static final String[] MUAJT = {
            "janar", "shkurt", "mars", "prill", "maj", "qershor",
            "korrik", "gusht", "shtator", "tetor", "nëntor", "dhjetor"
    };

    private OfertaFormat() {
    }

    private static DecimalFormat format(String pattern) {
        DecimalFormatSymbols s = new DecimalFormatSymbols(Locale.ROOT);
        s.setGroupingSeparator('.');
        s.setDecimalSeparator(',');
        DecimalFormat f = new DecimalFormat(pattern, s);
        f.setRoundingMode(RoundingMode.HALF_UP);
        return f;
    }

    /** 2500 -> "2.500,00 €" */
    public static String para(BigDecimal v) {
        BigDecimal x = (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP);
        return format("#,##0.00").format(x) + " €";
    }

    /** 150.50 -> "150,5 m²", 120.00 -> "120 m²" */
    public static String m2(BigDecimal v) {
        if (v == null) {
            return "";
        }
        return format("#,##0.##").format(v) + " m²";
    }

    /** 18 -> "18%", 8.5 -> "8,5%" */
    public static String perqindja(BigDecimal v) {
        return format("0.##").format(v == null ? BigDecimal.ZERO : v) + "%";
    }

    /** "6 dhjetor 2026" (no timezone conversion) */
    public static String data(LocalDateTime d) {
        if (d == null) {
            return "";
        }
        return d.getDayOfMonth() + " " + MUAJT[d.getMonthValue() - 1] + " " + d.getYear();
    }

    /** "dhjetor 2026" */
    public static String muajiViti(java.time.LocalDate d) {
        if (d == null) {
            return "";
        }
        return MUAJT[d.getMonthValue() - 1] + " " + d.getYear();
    }

    /** "6 dhjetor 2026, 14:30" */
    public static String dataOra(LocalDateTime d) {
        if (d == null) {
            return "";
        }
        return data(d) + String.format(", %02d:%02d", d.getHour(), d.getMinute());
    }

    /** "Ëndrit Çeku" -> "Endrit-Ceku": ASCII only, max 40 characters, fallback "klienti". */
    public static String slug(String s) {
        if (s == null) {
            return "klienti";
        }
        String a = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        a = a.replaceAll("[^A-Za-z0-9]+", "-").replaceAll("^-+|-+$", "");
        if (a.length() > 40) {
            a = a.substring(0, 40).replaceAll("-+$", "");
        }
        return a.isEmpty() ? "klienti" : a;
    }

    /** Text for XHTML: escapes &amp; &lt; &gt; quotes, and drops characters XML can't hold. */
    public static String html(String s) {
        if (s == null) {
            return "";
        }
        StringBuilder b = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> b.append("&amp;");
                case '<' -> b.append("&lt;");
                case '>' -> b.append("&gt;");
                case '"' -> b.append("&quot;");
                case '\'' -> b.append("&#39;");
                default -> {
                    if (c >= 0x20 || c == '\n' || c == '\t') {
                        b.append(c);
                    }
                }
            }
        }
        return b.toString();
    }

    /** Escaped text with line breaks kept as &lt;br/&gt;. */
    public static String htmlMeRreshta(String s) {
        return html(s == null ? null : s.replace("\r\n", "\n").replace('\r', '\n'))
                .replace("\n", "<br/>");
    }
}
