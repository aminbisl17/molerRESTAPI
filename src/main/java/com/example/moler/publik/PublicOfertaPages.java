package com.example.moler.publik;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** The public offer HTML pages (classpath public-oferta/) and their response headers. */
public final class PublicOfertaPages {

    public static final String NOT_FOUND_MESSAGE =
            "Oferta nuk u gjet ose linku nuk është më i vlefshëm.";

    private static final String OFERTA = load("public-oferta/oferta.html");
    private static final String NOT_FOUND = load("public-oferta/oferta-404.html");

    private PublicOfertaPages() {
    }

    public static String oferta() {
        return OFERTA;
    }

    public static String notFound() {
        return NOT_FOUND;
    }

    /** No caching, no referrer (the token is in the URL), no indexing, inline CSS/JS only. */
    public static void headers(HttpServletResponse response) {
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("X-Robots-Tag", "noindex, nofollow");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Content-Security-Policy",
                "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; "
                        + "connect-src 'self'; img-src 'self' data:; base-uri 'none'; "
                        + "form-action 'none'; frame-ancestors 'none'");
    }

    /** Writes the 404 for a public path: friendly HTML page or JSON. */
    public static void writeNotFound(HttpServletResponse response, boolean html) throws IOException {

        headers(response);
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());

        if (html) {
            response.setContentType("text/html;charset=UTF-8");
            response.getWriter().write(NOT_FOUND);
        } else {
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write(
                    "{\"status\":404,\"message\":\"" + NOT_FOUND_MESSAGE + "\"}");
        }
    }

    private static String load(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Missing " + path, e);
        }
    }
}
