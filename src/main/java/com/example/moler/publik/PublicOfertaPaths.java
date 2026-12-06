package com.example.moler.publik;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Paths of the public offer link (no JWT, no X-Tenant-ID):
 *   GET  /oferta/{token}                 HTML page
 *   GET  /public/oferta/{token}          JSON
 *   POST /public/oferta/{token}/prano
 *   POST /public/oferta/{token}/refuzo
 *   GET  /public/oferta/{token}/pdf
 * The token itself resolves the tenant (dbo.oferta_linket).
 */
public final class PublicOfertaPaths {

    public static final String HTML_PREFIX = "/oferta/";
    public static final String API_PREFIX = "/public/oferta/";

    // 32 random bytes, base64url without padding = 43 characters
    public static final String TOKEN_REGEX = "[A-Za-z0-9_-]{43}";

    private static final Pattern HTML_PATH =
            Pattern.compile("^/oferta/(" + TOKEN_REGEX + ")/?$");

    private static final Pattern API_PATH =
            Pattern.compile("^/public/oferta/(" + TOKEN_REGEX + ")(?:/(?:prano|refuzo|pdf))?/?$");

    private PublicOfertaPaths() {
    }

    public static boolean isPublic(String path) {
        return path != null && (path.startsWith(HTML_PREFIX) || path.startsWith(API_PREFIX));
    }

    public static boolean isPdf(String path) {
        return path != null && path.startsWith(API_PREFIX) && path.matches(".*/pdf/?$");
    }

    public static boolean isHtml(String path) {
        return path != null && path.startsWith(HTML_PREFIX);
    }

    /** The token in a public path, or null if the path doesn't have a valid one. */
    public static String token(String path) {

        if (path == null) {
            return null;
        }

        Matcher m = (isHtml(path) ? HTML_PATH : API_PATH).matcher(path);

        return m.matches() ? m.group(1) : null;
    }
}
