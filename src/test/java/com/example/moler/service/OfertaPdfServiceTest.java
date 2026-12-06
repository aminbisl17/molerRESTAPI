package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.moler.configuration.TenantContext;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Oferta;
import com.example.moler.model.klienti;
import com.example.moler.model.menaxheri;
import com.example.moler.repository.OfertaRepository;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.imageio.ImageIO;
import java.io.File;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Optional;

class OfertaPdfServiceTest {

    private static final String TOKEN = "t".repeat(43);
    private static final ZoneId ZONA = ZoneId.of("Europe/Skopje");
    private static final LocalDateTime TANI = LocalDateTime.of(2026, 12, 6, 15, 0);

    private final OfertaRepository repo = mock(OfertaRepository.class);
    private final OfertaPdfService service = new OfertaPdfService(
            repo, Clock.fixed(TANI.atZone(ZONA).toInstant(), ZONA));

    // Set -Dpdf.out=<dir> to save the generated PDFs and PNG previews
    private static final String OUT = System.getProperty("pdf.out");

    @BeforeEach
    void tenant() {
        TenantContext.setTenantName("Çati Dekor Aban");
    }

    @AfterEach
    void clear() {
        TenantContext.clear();
    }

    private Oferta oferta(String statusi) {
        Oferta o = new Oferta();
        ReflectionTestUtils.setField(o, "id", 12L);
        ReflectionTestUtils.setField(o, "dataKrijimit", LocalDateTime.of(2026, 12, 6, 14, 30));
        o.setStatusi(statusi);
        o.setLokacioni("Rr. Nënë Tereza 5, Prishtinë");
        o.setSiperfaqja(new BigDecimal("150.50"));
        o.setAmbienti("Dhoma e ndenjes");
        o.setPershkrimi("Lyerje me dy shtresa.\nRiparim i çarjeve <i>në mur</i> & tavan.");
        o.setPagesa(new BigDecimal("2500.00"));
        o.setTvsh(18);
        o.setLinkToken(TOKEN);

        klienti k = new klienti();
        k.setId(2L);
        k.setEmri("Ëndrit");
        k.setMbiemri("Çeku");
        k.setNumriITelefonit("+38344111222");
        o.setKlienti(k);

        menaxheri m = new menaxheri();
        m.setId(3L);
        m.setEmri("Arbër");
        m.setMbiemri("Gashi");
        m.setNumriTelefonit("+38349999888");
        o.setMenaxheri(m);
        return o;
    }

    private String tekst(byte[] pdf) throws Exception {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return new PDFTextStripper().getText(d);
        }
    }

    private int faqe(byte[] pdf) throws Exception {
        try (PDDocument d = Loader.loadPDF(pdf)) {
            return d.getNumberOfPages();
        }
    }

    private void ruaj(String emri, byte[] pdf) throws Exception {
        if (OUT == null) return;
        File dir = new File(OUT);
        dir.mkdirs();
        java.nio.file.Files.write(new File(dir, emri + ".pdf").toPath(), pdf);
        try (PDDocument d = Loader.loadPDF(pdf)) {
            PDFRenderer r = new PDFRenderer(d);
            for (int i = 0; i < d.getNumberOfPages(); i++) {
                ImageIO.write(r.renderImageWithDPI(i, 80), "png", new File(dir, emri + "-" + (i + 1) + ".png"));
            }
        }
    }

    private OfertaPdfService.PdfOferte pdf(Oferta o) {
        when(repo.findByLinkToken(TOKEN)).thenReturn(Optional.of(o));
        return service.pdfPublik(TOKEN);
    }

    @Test
    void permbajtja_tvsh_shkronjatShqip_paTelefona() throws Exception {
        OfertaPdfService.PdfOferte p = pdf(oferta("s"));
        ruaj("oferta-s-tvsh", p.bytes());

        assertTrue(new String(p.bytes(), 0, 5).startsWith("%PDF"));
        assertEquals("Oferta-12-Endrit-Ceku-2026-12-06.pdf", p.emriSkedarit());

        String t = tekst(p.bytes());
        String pa = t.replaceAll("\\s+", "");
        assertTrue(pa.contains("OFERTË"), t);
        assertTrue(t.contains("ID e ofertës"), t);
        assertTrue(t.contains("12"));
        assertTrue(t.contains("Ëndrit Çeku"), t);
        assertTrue(t.contains("Arbër Gashi"), t);
        assertTrue(t.contains("Çati Dekor Aban"), t);
        assertTrue(t.contains("6 dhjetor 2026, 14:30"), t);
        assertTrue(t.contains("150,5 m²"), t);
        assertTrue(t.contains("2.500,00 €"), t);
        assertTrue(t.contains("TVSH (18%)"), t);
        assertTrue(t.contains("450,00 €"), t);
        assertTrue(t.contains("2.950,00 €"), t);
        assertTrue(t.contains("<i>në mur</i> & tavan"), t); // escaped, shown as text
        assertTrue(t.contains("Riparim i çarjeve"), t);
        assertFalse(t.contains("Çmimi nuk përfshin TVSH"));
        assertFalse(t.contains("PRANUAR") || t.contains("REFUZUAR") || t.contains("SKADUAR"));

        // no phone numbers, no token
        assertFalse(t.contains("38344111222") || t.contains("38349999888"), t);
        assertFalse(t.contains(TOKEN));
    }

    @Test
    void paTvsh_shenimi() throws Exception {
        Oferta o = oferta("d");
        o.setTvsh(null);
        o.setAmbienti(null);
        o.setPershkrimi(null);
        byte[] b = pdf(o).bytes();
        ruaj("oferta-d-pa-tvsh", b);

        String t = tekst(b);
        assertTrue(t.contains("Çmimi nuk përfshin TVSH."), t);
        assertFalse(t.contains("TVSH (")); 
        assertTrue(t.replaceAll("\\s+", "").contains("TOTALI2.500,00€"), t);
        assertTrue(t.contains("Punime"));
        assertFalse(t.contains("Punime ·"));
    }

    @Test
    void statuset() throws Exception {
        Oferta a = oferta("a");
        ReflectionTestUtils.setField(a, "dataPranimit", LocalDateTime.of(2026, 12, 7, 9, 12));
        byte[] pa = pdf(a).bytes();
        ruaj("oferta-a", pa);
        assertTrue(tekst(pa).contains("7 dhjetor 2026, 09:12"));
        assertTrue(tekst(pa).replaceAll("\\s+", "").contains("PRANUAR"));

        Oferta r = oferta("r");
        ReflectionTestUtils.setField(r, "dataAnulimit", LocalDateTime.of(2026, 12, 8, 10, 0));
        r.setPershkrimiAnulimit("Çmimi shumë i lartë");
        byte[] pr = pdf(r).bytes();
        ruaj("oferta-r", pr);
        String tr = tekst(pr);
        assertTrue(tr.replaceAll("\\s+", "").contains("REFUZUAR"), tr);
        assertTrue(tr.contains("Arsyeja: Çmimi shumë i lartë"), tr);

        Oferta r2 = oferta("r");
        assertFalse(tekst(pdf(r2).bytes()).contains("Arsyeja"));

        Oferta e = oferta("e");
        e.setDataSkadimit(LocalDateTime.of(2026, 12, 1, 0, 0));
        byte[] pe = pdf(e).bytes();
        ruaj("oferta-e", pe);
        String te = tekst(pe);
        assertTrue(te.replaceAll("\\s+", "").contains("SKADUAR"), te);
        assertTrue(te.contains("E vlefshme deri më"), te);

        // sent but past its expiry date: shown as expired, nothing written
        Oferta s = oferta("s");
        s.setDataSkadimit(LocalDateTime.of(2026, 12, 5, 0, 0));
        assertTrue(tekst(pdf(s).bytes()).replaceAll("\\s+", "").contains("SKADUAR"));
        assertEquals("s", s.getStatusi());
    }

    @Test
    void pershkrimIGjate_kalonNeFaqenEDyte() throws Exception {
        Oferta o = oferta("s");
        o.setPershkrimi(("Rresht i gjatë përshkrimi për punimet, me ë dhe ç. ".repeat(4) + System.lineSeparator()).repeat(60));
        byte[] b = pdf(o).bytes();
        ruaj("oferta-gjate", b);

        assertTrue(faqe(b) >= 2);
        String t = tekst(b);
        assertTrue(t.contains("2.950,00 €"));
        assertTrue(t.contains("Oferta nr. 12"));
    }

    @Test
    void tokenIGabuar_404_dheAsgjeNukShkruhet() {
        when(repo.findByLinkToken(any())).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.pdfPublik(TOKEN));
        verify(repo, never()).shenoShikimin(any(), any());
        verify(repo, never()).markoSkaduar(any(), any());
        verify(repo, never()).save(any());
    }

    @Test
    void pdf_nukShenonShikimin() {
        pdf(oferta("s"));
        verify(repo, never()).shenoShikimin(any(), any());
        verify(repo, never()).markoSkaduar(any(), any());
        verify(repo, never()).pergjigjuNeLink(any(), any(), any(), any());
    }
}
