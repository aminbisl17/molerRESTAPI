package com.example.moler.controller;

import com.example.moler.dto.Oferta.PublicOfertaResponse;
import com.example.moler.dto.Oferta.RefuzoOfertenPublicRequest;
import com.example.moler.publik.PublicOfertaPages;
import com.example.moler.service.OfertaPdfService;
import com.example.moler.service.PublicOfertaService;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Public offer link for the client (no account, no JWT, no X-Tenant-ID).
 * TenantFilter has already resolved the tenant from the token (unknown token -> 404 there);
 * PublicRateLimitFilter limits per IP. Permitted in SecurityConfig.
 */
@RestController
public class PublicOfertaController {

    private static final MediaType HTML = new MediaType("text", "html", java.nio.charset.StandardCharsets.UTF_8);

    private final PublicOfertaService publicOfertaService;
    private final OfertaPdfService ofertaPdfService;

    public PublicOfertaController(PublicOfertaService publicOfertaService, OfertaPdfService ofertaPdfService) {
        this.publicOfertaService = publicOfertaService;
        this.ofertaPdfService = ofertaPdfService;
    }

    // GET /public/oferta/{token}/pdf — read-only (no data_shikimit, no status change)
    @GetMapping("/public/oferta/{token}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable String token) {

        return pdfResponse(ofertaPdfService.pdfPublik(token));
    }

    /** application/pdf, attachment with an ASCII filename (+ filename* for strict clients). */
    public static ResponseEntity<byte[]> pdfResponse(OfertaPdfService.PdfOferte pdf) {

        String emri = pdf.emriSkedarit();
        String koduar = java.net.URLEncoder.encode(emri, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition",
                        "attachment; filename=\"" + emri + "\"; filename*=UTF-8''" + koduar)
                .header("Cache-Control", "no-store")
                .header("X-Robots-Tag", "noindex, nofollow")
                .header("Referrer-Policy", "no-referrer")
                .body(pdf.bytes());
    }

    // GET /oferta/{token} — the page; it loads the offer from the JSON endpoint below
    @GetMapping("/oferta/{token}")
    public ResponseEntity<String> faqja(@PathVariable String token, HttpServletResponse response) {

        PublicOfertaPages.headers(response);

        boolean ekziston = publicOfertaService.ekziston(token);

        return ResponseEntity.status(ekziston ? HttpStatus.OK : HttpStatus.NOT_FOUND)
                .contentType(HTML)
                .body(ekziston ? PublicOfertaPages.oferta() : PublicOfertaPages.notFound());
    }

    // GET /public/oferta/{token}
    @GetMapping("/public/oferta/{token}")
    public ResponseEntity<PublicOfertaResponse> merr(@PathVariable String token, HttpServletResponse response) {

        PublicOfertaPages.headers(response);

        return ResponseEntity.ok(publicOfertaService.merr(token));
    }

    // POST /public/oferta/{token}/prano
    @PostMapping("/public/oferta/{token}/prano")
    public ResponseEntity<PublicOfertaResponse> prano(@PathVariable String token, HttpServletResponse response) {

        PublicOfertaPages.headers(response);

        return ResponseEntity.ok(publicOfertaService.prano(token));
    }

    // POST /public/oferta/{token}/refuzo — {pershkrimiAnulimit?}
    @PostMapping("/public/oferta/{token}/refuzo")
    public ResponseEntity<PublicOfertaResponse> refuzo(
            @PathVariable String token,
            @RequestBody(required = false) RefuzoOfertenPublicRequest request,
            HttpServletResponse response) {

        PublicOfertaPages.headers(response);

        return ResponseEntity.ok(publicOfertaService.refuzo(
                token, request == null ? null : request.pershkrimiAnulimit()));
    }
}
