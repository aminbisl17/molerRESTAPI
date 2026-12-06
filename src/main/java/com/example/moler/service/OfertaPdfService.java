package com.example.moler.service;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.Oferta.PublicOfertaResponse;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Oferta;
import com.example.moler.publik.PdfLogger;
import com.example.moler.publik.PublicOfertaPages;
import com.example.moler.repository.OfertaRepository;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static com.example.moler.publik.OfertaFormat.*;

/**
 * Offer PDF (A4), rendered from HTML with OpenHTMLtoPDF and the embedded
 * DejaVu Sans font (has ë / ç). Built from {@link PublicOfertaResponse}, so it
 * can only contain what the public page shows; phone numbers are left out.
 * Read-only: never changes data_shikimit or the status.
 */
@Service
public class OfertaPdfService {

    public record PdfOferte(byte[] bytes, String emriSkedarit) {}

    private static final String FONT = "DejaVu Sans";
    private static final byte[] FONT_REGULAR = lexo("fonts/DejaVuSans.ttf");
    private static final byte[] FONT_BOLD = lexo("fonts/DejaVuSans-Bold.ttf");

    static {
        // OpenHTMLtoPDF logs INFO lines to stderr (shown as "Error" on Azure) -> SLF4J, WARN+
        PdfLogger.instalo();
    }

    private final OfertaRepository ofertaRepository;
    private final Clock ora;

    @Autowired
    public OfertaPdfService(OfertaRepository ofertaRepository) {
        this(ofertaRepository, Clock.system(ZoneId.of("Europe/Skopje")));
    }

    OfertaPdfService(OfertaRepository ofertaRepository, Clock ora) {
        this.ofertaRepository = ofertaRepository;
        this.ora = ora;
    }

    /** Public link: same token lookup as the public JSON (tenant already set by TenantFilter). */
    @Transactional(readOnly = true)
    public PdfOferte pdfPublik(String token) {
        Oferta o = ofertaRepository.findByLinkToken(token)
                .orElseThrow(() -> new ResourceNotFoundException(PublicOfertaPages.NOT_FOUND_MESSAGE));
        return pdf(o);
    }

    /** Manager endpoint GET /ofertat/{id}/pdf. */
    @Transactional(readOnly = true)
    public PdfOferte pdfPerMenaxher(Long id) {
        Oferta o = ofertaRepository.findWithDetajetById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Oferta me ID " + id + " nuk ekziston."));
        return pdf(o);
    }

    PdfOferte pdf(Oferta o) {
        PublicOfertaResponse r = PublicOfertaResponse.from(o, TenantContext.getTenantName());
        return new PdfOferte(render(ndertoHtml(r)), emriSkedarit(r));
    }

    /** Oferta-12-Endrit-Ceku-2026-12-06.pdf */
    static String emriSkedarit(PublicOfertaResponse r) {
        String klienti = r.klienti() == null ? null
                : (nvl(r.klienti().emri()) + " " + nvl(r.klienti().mbiemri())).trim();
        LocalDateTime d = r.dataKrijimit();
        String data = d == null ? "" : "-" + d.toLocalDate();
        return "Oferta-" + r.id() + "-" + slug(klienti) + data + ".pdf";
    }

    // Shown status: a d/s offer whose expiry date has passed is shown as expired
    // (only in the PDF; nothing is written)
    private String statusi(PublicOfertaResponse r) {
        String s = r.statusi();
        if (("d".equals(s) || "s".equals(s)) && r.dataSkadimit() != null
                && !r.dataSkadimit().isAfter(LocalDateTime.now(ora))) {
            return "e";
        }
        return s;
    }

    String ndertoHtml(PublicOfertaResponse r) {

        boolean kaTvsh = r.tvsh() != null && r.tvsh() > 0;
        String menaxheri = r.menaxheri() == null ? ""
                : (nvl(r.menaxheri().emri()) + " " + nvl(r.menaxheri().mbiemri())).trim();
        String klienti = r.klienti() == null ? ""
                : (nvl(r.klienti().emri()) + " " + nvl(r.klienti().mbiemri())).trim();
        String kompania = r.kompania() == null ? null : r.kompania().emri();

        StringBuilder h = new StringBuilder(8192);
        h.append("""
                <html lang="sq"><head><meta charset="UTF-8"/><title>Ofertë</title><style>
                @page { size: A4; margin: 36px 0 40px 0; }
                @page :first { margin-top: 0; }
                body { margin: 0; font-family: 'DejaVu Sans'; font-size: 12px; line-height: 1.45; color: #1d2733; }
                .bar { height: 8px; background: #1d2733; }
                .wrap { padding: 0 48px 0 48px; }
                table { border-collapse: collapse; width: 100%; }
                td, th { vertical-align: top; padding: 0; }
                .lbl { font-size: 9px; text-transform: uppercase; letter-spacing: 1.6px; font-weight: bold; color: #7b8594; }
                .muted { color: #7b8594; }
                .sec { color: #4a5563; }
                .title { font-size: 30px; font-weight: bold; letter-spacing: 8px; }
                .kv td { font-size: 11px; padding: 1px 0 1px 14px; text-align: right; }
                .kv .k { color: #7b8594; }
                .kv .v { font-weight: bold; color: #1d2733; }
                .status { margin-top: 2px; padding: 9px 12px; border: 1px solid; font-size: 11px; }
                .status b { letter-spacing: 1.2px; }
                .parties td { border-top: 1px solid #d9dee5; border-bottom: 1px solid #d9dee5; padding: 16px 16px 16px 0; width: 50%; }
                .parties td.r { border-left: 1px solid #d9dee5; padding-left: 24px; }
                .name { font-size: 15px; font-weight: bold; margin-top: 4px; }
                .items th { background: #f2f4f7; border-bottom: 1px solid #d9dee5; padding: 9px 12px; text-align: left; }
                .items td { padding: 14px 12px; border-bottom: 1px solid #e6e9ee; }
                .items .num { text-align: right; white-space: nowrap; }
                .item { font-size: 13px; font-weight: bold; }
                .tot td { padding: 7px 0; border-bottom: 1px solid #e6e9ee; }
                .tot .num { text-align: right; white-space: nowrap; }
                .grand { margin-top: 10px; background: #1d2733; color: #ffffff; }
                .grand td { padding: 12px 14px; vertical-align: middle; }
                .grand .lbl { color: #ffffff; white-space: nowrap; }
                .grand .num { text-align: right; font-size: 18px; font-weight: bold; white-space: nowrap; }
                .note { margin-top: 34px; padding: 12px 14px; background: #f7f8fa; border-left: 3px solid #1d2733; font-size: 11px; color: #4a5563; }
                .sig td.line { border-top: 1px solid #1d2733; padding-top: 6px; width: 45%; }
                .foot { margin-top: 36px; text-align: center; font-size: 10px; color: #9aa3af; }
                .keep { page-break-inside: avoid; }
                </style></head><body>
                <div class="bar"></div><div class="wrap">
                """);

        // Header
        h.append("<table><tr><td style=\"padding-top:34px;padding-bottom:26px;\">")
                .append("<div class=\"title\">OFERTË</div>")
                .append("<div class=\"muted\">Ofertë për punime</div></td>")
                .append("<td style=\"padding-top:34px;padding-bottom:26px;\"><table class=\"kv\" style=\"width:auto;margin-left:auto;\">");
        kv(h, "ID e ofertës", String.valueOf(r.id()));
        kv(h, "Data", dataOra(r.dataKrijimit()));
        if (r.dataSkadimit() != null) {
            kv(h, "E vlefshme deri më", data(r.dataSkadimit()));
        }
        h.append("</table></td></tr></table>");

        // Status (a / r / e only)
        switch (statusi(r)) {
            case "a" -> statusBox(h, "#2e9d5b", "#eaf6ef", "PRANUAR", dataOra(r.dataPranimit()), null);
            case "r" -> statusBox(h, "#c0392b", "#fbeceb", "REFUZUAR", dataOra(r.dataAnulimit()),
                    r.pershkrimiAnulimit());
            case "e" -> statusBox(h, "#e07b1f", "#fdf1e6", "SKADUAR", data(r.dataSkadimit()), null);
            default -> { }
        }

        // Parties (no phone numbers: this PDF comes from a public link)
        h.append("<table class=\"parties\" style=\"margin-top:20px;\"><tr><td>")
                .append("<div class=\"lbl\">Nga · Punëdhënësi</div>")
                .append("<div class=\"name\">").append(html(menaxheri.isEmpty() ? nvl(kompania) : menaxheri)).append("</div>");
        if (kompania != null && !kompania.isBlank() && !menaxheri.isEmpty()) {
            h.append("<div class=\"sec\">").append(html(kompania)).append("</div>");
        }
        h.append("</td><td class=\"r\">")
                .append("<div class=\"lbl\">Për · Klienti</div>")
                .append("<div class=\"name\">").append(html(klienti.isEmpty() ? "—" : klienti)).append("</div>")
                .append("</td></tr></table>");

        // Items
        h.append("<div class=\"lbl\" style=\"margin-top:30px;margin-bottom:10px;\">Detajet e punës</div>")
                .append("<table class=\"items\"><tr>")
                .append("<th class=\"lbl\">Përshkrimi</th>")
                .append("<th class=\"lbl num\" style=\"text-align:right;\">Sipërfaqja</th>")
                .append("<th class=\"lbl num\" style=\"text-align:right;\">Shuma</th></tr><tr><td>")
                .append("<div class=\"item\">Punime");
        if (r.ambienti() != null && !r.ambienti().isBlank()) {
            h.append(" · ").append(html(r.ambienti()));
        }
        h.append("</div>");
        if (r.lokacioni() != null && !r.lokacioni().isBlank()) {
            h.append("<div class=\"sec\">Lokacioni: ").append(html(r.lokacioni())).append("</div>");
        }
        if (r.pershkrimi() != null && !r.pershkrimi().isBlank()) {
            h.append("<div class=\"sec\" style=\"margin-top:4px;\">").append(htmlMeRreshta(r.pershkrimi())).append("</div>");
        }
        h.append("</td><td class=\"num\">").append(html(m2(r.siperfaqja())))
                .append("</td><td class=\"num\">").append(html(para(r.pagesa()))).append("</td></tr></table>");

        // Totals + note + signatures + footer stay together
        h.append("<div class=\"keep\">")
                .append("<table style=\"margin-top:16px;\"><tr><td></td><td style=\"width:270px;\">")
                .append("<table class=\"tot\">");
        tot(h, kaTvsh ? "Nëntotali (pa TVSH)" : "Nëntotali", para(r.pagesa()));
        if (kaTvsh) {
            tot(h, "TVSH (" + perqindja(BigDecimal.valueOf(r.tvsh())) + ")", para(r.tvshShuma()));
        }
        h.append("</table><table class=\"grand\"><tr><td class=\"lbl\">")
                .append(kaTvsh ? "Totali me TVSH" : "Totali")
                .append("</td><td class=\"num\">").append(html(para(r.totali()))).append("</td></tr></table>")
                .append("</td></tr></table>");

        if (!kaTvsh) {
            h.append("<div class=\"note\">Çmimi nuk përfshin TVSH.</div>");
        }

        h.append("<table class=\"sig\" style=\"margin-top:64px;\"><tr>")
                .append("<td class=\"line\"><div class=\"lbl\">Punëdhënësi</div></td>")
                .append("<td style=\"width:48px;\"></td>")
                .append("<td class=\"line\"><div class=\"lbl\">Klienti</div></td>")
                .append("</tr></table>");

        h.append("<div class=\"foot\">Oferta nr. ").append(r.id()).append(" · ")
                .append(html(dataOra(r.dataKrijimit()))).append("</div>")
                .append("</div></div></body></html>");

        return h.toString();
    }

    private static void kv(StringBuilder h, String k, String v) {
        h.append("<tr><td class=\"k\">").append(html(k)).append("</td><td class=\"v\">")
                .append(html(v)).append("</td></tr>");
    }

    private static void tot(StringBuilder h, String k, String v) {
        h.append("<tr><td class=\"sec\">").append(html(k)).append("</td><td class=\"num\">")
                .append(html(v)).append("</td></tr>");
    }

    private static void statusBox(StringBuilder h, String ngjyra, String sfondi, String teksti,
                                  String data, String arsyeja) {
        h.append("<div class=\"status\" style=\"border-color:").append(ngjyra)
                .append(";background:").append(sfondi).append(";color:").append(ngjyra).append(";\">")
                .append("<b>").append(teksti).append("</b>");
        if (data != null && !data.isEmpty()) {
            h.append(" · ").append(html(data));
        }
        if (arsyeja != null && !arsyeja.isBlank()) {
            h.append("<div style=\"color:#1d2733;margin-top:4px;\">Arsyeja: ")
                    .append(htmlMeRreshta(arsyeja)).append("</div>");
        }
        h.append("</div>");
    }

    static byte[] render(String html) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder b = new PdfRendererBuilder();
            b.useFastMode();
            b.useFont(() -> new ByteArrayInputStream(FONT_REGULAR), FONT, 400,
                    PdfRendererBuilder.FontStyle.NORMAL, true);
            b.useFont(() -> new ByteArrayInputStream(FONT_BOLD), FONT, 700,
                    PdfRendererBuilder.FontStyle.NORMAL, true);
            b.withHtmlContent(html, null);
            b.toStream(out);
            b.run();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not render offer PDF", e);
        }
    }

    private static byte[] lexo(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Missing " + path, e);
        }
    }

    private static String nvl(String s) {
        return s == null ? "" : s;
    }
}
