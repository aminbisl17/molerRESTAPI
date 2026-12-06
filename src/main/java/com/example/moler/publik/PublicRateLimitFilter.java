package com.example.moler.publik;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Per-IP limit for the public offer link, before the tenant lookup:
 * 30 GET / minute, 10 PDF / minute (rendering costs more) and 5 POST / minute
 * (fixed one-minute windows, in memory).
 * Each app instance counts on its own, so with N instances the real limit is N times higher.
 */
@Component
public class PublicRateLimitFilter extends OncePerRequestFilter {

    static final int GET_PER_MINUTE = 30;
    static final int POST_PER_MINUTE = 5;
    static final int PDF_PER_MINUTE = 10;

    enum Lloji { GET, PDF, POST }

    private static final long WINDOW_MS = 60_000;
    private static final int CLEANUP_SIZE = 10_000;

    private record Dritarja(long fillimi, int numri) {}

    private final ConcurrentHashMap<String, Dritarja> dritaret = new ConcurrentHashMap<>();
    private final LongSupplier ora;

    public PublicRateLimitFilter() {
        this(System::currentTimeMillis);
    }

    PublicRateLimitFilter(LongSupplier ora) {
        this.ora = ora;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !PublicOfertaPaths.isPublic(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain)
            throws ServletException, IOException {

        Lloji lloji = "POST".equalsIgnoreCase(request.getMethod()) ? Lloji.POST
                : PublicOfertaPaths.isPdf(request.getRequestURI()) ? Lloji.PDF
                : Lloji.GET;

        if (!lejo(ip(request), lloji)) {
            PublicOfertaPages.headers(response);
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(
                    "{\"status\":429,\"message\":\"Shume kerkesa. Provoni perseri pas nje minute.\"}");
            return;
        }

        chain.doFilter(request, response);
    }

    boolean lejo(String ip, Lloji lloji) {

        long tani = ora.getAsLong();
        int limiti = switch (lloji) {
            case GET -> GET_PER_MINUTE;
            case PDF -> PDF_PER_MINUTE;
            case POST -> POST_PER_MINUTE;
        };
        String celesi = lloji.name() + "|" + ip;

        if (dritaret.size() > CLEANUP_SIZE) {
            dritaret.entrySet().removeIf(e -> tani - e.getValue().fillimi() >= WINDOW_MS);
        }

        Dritarja d = dritaret.compute(celesi, (k, v) ->
                v == null || tani - v.fillimi() >= WINDOW_MS
                        ? new Dritarja(tani, 1)
                        : new Dritarja(v.fillimi(), v.numri() + 1));

        return d.numri() <= limiti;
    }

    // Azure App Service appends the real client IP (with port) as the LAST
    // X-Forwarded-For entry; earlier entries can be sent by the client.
    static String ip(HttpServletRequest request) {

        String xff = request.getHeader("X-Forwarded-For");

        if (xff != null && !xff.isBlank()) {
            String[] pjeset = xff.split(",");
            String ip = pjeset[pjeset.length - 1].trim();

            // "1.2.3.4:5678" -> "1.2.3.4"; IPv6 "[::1]:5678" -> "::1"
            if (ip.startsWith("[") && ip.contains("]")) {
                return ip.substring(1, ip.indexOf(']'));
            }
            if (ip.indexOf(':') > 0 && ip.indexOf(':') == ip.lastIndexOf(':')) {
                return ip.substring(0, ip.indexOf(':'));
            }
            if (!ip.isEmpty()) {
                return ip;
            }
        }

        return request.getRemoteAddr();
    }
}
