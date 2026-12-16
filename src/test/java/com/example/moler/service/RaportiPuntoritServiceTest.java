package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Borxhi;
import com.example.moler.model.Kerkesa;
import com.example.moler.model.PagesaPuntorit;
import com.example.moler.model.menaxheri;
import com.example.moler.model.prezencapuntoreve;
import com.example.moler.repository.BorxhiRepository;
import com.example.moler.repository.PagesaPuntoritRepository;
import com.example.moler.repository.PrezencaPuntoreveRepository;
import com.example.moler.repository.PuntoriRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

class RaportiPuntoritServiceTest {

    private final PuntoriRepository puntoriRepo = mock(PuntoriRepository.class);
    private final PrezencaPuntoreveRepository prezencaRepo = mock(PrezencaPuntoreveRepository.class);
    private final PagesaPuntoritRepository pagesaRepo = mock(PagesaPuntoritRepository.class);
    private final BorxhiRepository borxhiRepo = mock(BorxhiRepository.class);
    private final RaportiPuntoritService service =
            new RaportiPuntoritService(puntoriRepo, prezencaRepo, pagesaRepo, borxhiRepo);

    private final menaxheri m = new menaxheri();

    @BeforeEach
    void setUp() {
        when(puntoriRepo.existsById(7L)).thenReturn(true);
        m.setId(5L); m.setEmri("Besa"); m.setMbiemri("Gashi");
    }

    private static prezencapuntoreve dita(String lloji, String pagesa) {
        prezencapuntoreve p = new prezencapuntoreve();
        p.setLlojiOrarit(lloji);
        ReflectionTestUtils.setField(p, "pagesaSot", pagesa == null ? null : new BigDecimal(pagesa));
        return p;
    }

    @Test
    void raporti_ditetPagesatBorxhet() {
        when(prezencaRepo.findByPuntori_IdAndStatusiAndDitaBetween(
                7L, "v", LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)))
                .thenReturn(List.of(dita("f", "40"), dita("h", "20"), dita("f", null)));

        PagesaPuntorit pagesa = new PagesaPuntorit();
        ReflectionTestUtils.setField(pagesa, "id", 3L);
        pagesa.setMenaxheri(m);
        pagesa.setPagesaBruto(new BigDecimal("800.00"));
        pagesa.setTap(new BigDecimal("12.50"));
        pagesa.setKontributiPensionit(null);
        LocalDateTime leshuar = LocalDateTime.of(2026, 12, 2, 9, 0);
        ReflectionTestUtils.setField(pagesa, "dataLeshimit", leshuar);
        when(pagesaRepo.findByPuntori_IdAndMuajiOrderByIdDesc(7L, LocalDate.of(2026, 11, 1)))
                .thenReturn(List.of(pagesa));

        Kerkesa k = new Kerkesa();
        LocalDateTime kerkuar = LocalDateTime.of(2026, 11, 3, 8, 0);
        ReflectionTestUtils.setField(k, "dataKrijimit", kerkuar);
        Borxhi meKerkese = new Borxhi();
        meKerkese.setMenaxheri(m);
        meKerkese.setKerkesa(k);
        meKerkese.setShuma(new BigDecimal("200.00"));
        meKerkese.setPaguar(new BigDecimal("50.00"));
        meKerkese.setMetodaEPageses("k");
        LocalDateTime aprovuar = LocalDateTime.of(2026, 11, 4, 10, 0);
        ReflectionTestUtils.setField(meKerkese, "dataEAprovimit", aprovuar);
        Borxhi paKerkese = new Borxhi();
        paKerkese.setMetodaEPageses("t");
        paKerkese.setStatusi("p");
        LocalDateTime aprovuar2 = LocalDateTime.of(2026, 11, 10, 10, 0);
        ReflectionTestUtils.setField(paKerkese, "dataEAprovimit", aprovuar2);
        paKerkese.setDataEPerfundimit(LocalDateTime.of(2026, 11, 20, 12, 0));
        when(borxhiRepo.findTeMuajitPaTeAnuluara(7L,
                LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0)))
                .thenReturn(List.of(meKerkese, paKerkese));

        var r = service.raporti(7L, 11, 2026);

        assertEquals(11, r.muaji());
        assertEquals(2026, r.viti());
        assertEquals(2.5, r.ditetEPunes());
        assertEquals(new BigDecimal("60.00"), r.pagaEAkumuluar());
        assertEquals(new BigDecimal("800.00"), r.ePaguar());
        assertEquals(new BigDecimal("-740.00"), r.mbetur()); // paid in advance

        var p = r.pagesat().getFirst();
        assertEquals(3L, p.idPageses());
        assertTrue(p.kaTap());
        assertFalse(p.kaPension());
        assertEquals(leshuar, p.dataLeshimit());
        assertEquals(5L, p.idMenaxherit());
        assertEquals("Besa", p.emriMenaxherit());

        var b1 = r.borxhet().get(0);
        assertEquals(new BigDecimal("200.00"), b1.shumaEKerkuar());
        assertEquals(new BigDecimal("50.00"), b1.ePaguar());
        assertEquals(kerkuar, b1.dataEKerkeses());
        assertNull(b1.dataEPageses());
        assertEquals("k", b1.lloji());
        assertEquals("Gashi", b1.mbiemriMenaxherit());

        var b2 = r.borxhet().get(1);
        assertEquals(aprovuar2, b2.dataEKerkeses()); // no request: approval date
        assertEquals(LocalDateTime.of(2026, 11, 20, 12, 0), b2.dataEPageses());
        assertNull(b2.idMenaxherit());
        assertEquals("t", b2.lloji());
    }

    @Test
    void raporti_paParametra_muajiAktual() {
        var r = service.raporti(7L, null, null);
        var tani = java.time.YearMonth.now(java.time.ZoneId.of("Europe/Skopje"));
        assertEquals(tani.getMonthValue(), r.muaji());
        assertEquals(tani.getYear(), r.viti());
        assertEquals(0.0, r.ditetEPunes());
        assertEquals(new BigDecimal("0.00"), r.pagaEAkumuluar());
        assertEquals(new BigDecimal("0.00"), r.ePaguar());
        assertEquals(new BigDecimal("0.00"), r.mbetur());
        assertTrue(r.pagesat().isEmpty());
        assertTrue(r.borxhet().isEmpty());
    }

    @Test
    void raporti_muajiGabim_400() {
        assertThrows(IllegalArgumentException.class, () -> service.raporti(7L, 13, 2026));
        assertThrows(IllegalArgumentException.class, () -> service.raporti(7L, 0, 2026));
        assertThrows(IllegalArgumentException.class, () -> service.raporti(7L, 5, 1999));
    }

    @Test
    void raporti_puntoriMungon_404() {
        assertThrows(ResourceNotFoundException.class, () -> service.raporti(99L, 1, 2026));
        verify(borxhiRepo, never()).findTeMuajitPaTeAnuluara(eq(99L), any(), any());
    }
}
