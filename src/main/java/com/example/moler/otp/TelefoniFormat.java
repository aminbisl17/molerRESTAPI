package com.example.moler.otp;

import java.util.regex.Pattern;

/**
 * Brings a phone number to E.164 form (+38345123456), which Sent.dm needs and which is saved in
 * verifikimi_otp. Numbers saved in menaxheri / puntori may be in any form (045..., +383 45 ...),
 * so they are compared after this too.
 */
public final class TelefoniFormat {

    private static final Pattern E164 = Pattern.compile("^\\+[1-9]\\d{7,14}$");
    private static final Pattern NDARESIT = Pattern.compile("[\\s\\-./()]");

    private TelefoniFormat() {
    }

    /**
     * @param numri            what the user typed or what is saved
     * @param prefiksiIShtetit country code without "+", e.g. "383", added to local numbers
     * @return E.164 number, or null if it can't be one
     */
    public static String normalizo(String numri, String prefiksiIShtetit) {
        if (numri == null) {
            return null;
        }

        String n = NDARESIT.matcher(numri.trim()).replaceAll("");

        if (n.isEmpty()) {
            return null;
        }

        if (n.startsWith("+")) {
            // already international
        } else if (n.startsWith("00")) {
            n = "+" + n.substring(2);
        } else if (n.startsWith("0")) {
            n = "+" + prefiksiIShtetit + n.substring(1);
        } else if (n.startsWith(prefiksiIShtetit) && n.length() > prefiksiIShtetit.length() + 7) {
            n = "+" + n;
        } else {
            n = "+" + prefiksiIShtetit + n;
        }

        return E164.matcher(n).matches() ? n : null;
    }

    /** Same number after normalizing (false if either can't be normalized). */
    public static boolean teNjejte(String a, String b, String prefiksiIShtetit) {
        String na = normalizo(a, prefiksiIShtetit);
        return na != null && na.equals(normalizo(b, prefiksiIShtetit));
    }
}
