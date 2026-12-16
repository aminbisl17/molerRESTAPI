package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.example.moler.dto.Pagesa.PagesaResponse;
import com.example.moler.dto.Pagesa.PerditesoPagesenRequest;
import com.example.moler.dto.Pagesa.RegjistroPagesenRequest;
import com.example.moler.exception.KonfliktException;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.PagesaPuntorit;
import com.example.moler.model.puntori;
import com.example.moler.repository.PagesaPuntoritRepository;
import com.example.moler.repository.PuntoriRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

class PagesaPuntoritServiceTest {

    private final PagesaPuntoritRepository pagesaRepository = mock(PagesaPuntoritRepository.class);
    private final PuntoriRepository puntoriRepository = mock(PuntoriRepository.class);
    private final NotificationService notificationService = mock(NotificationService.class);
    private final com.example.moler.repository.MenaxheriRepository menaxheriRepository =
            mock(com.example.moler.repository.MenaxheriRepository.class);
    private final PagesaPuntoritService service =
            new PagesaPuntoritService(pagesaRepository, puntoriRepository, notificationService, menaxheriRepository);

    private final puntori puntor = new puntori();

    // Logged-in manager id 1
    private PagesaResponse regjistro(RegjistroPagesenRequest r) {
        return service.regjistro(r, 1L);
    }

    @BeforeEach
    void setUp() {
        com.example.moler.model.menaxheri m = new com.example.moler.model.menaxheri();
        m.setId(1L);
        m.setEmri("Besa");
        m.setMbiemri("Gashi");
        when(menaxheriRepository.findById(1L)).thenReturn(Optional.of(m));
        puntor.setId(7L);
        puntor.setEmri("Arben");
        puntor.setMbiemri("Krasniqi");
        when(puntoriRepository.findMeBllokimById(7L)).thenReturn(Optional.of(puntor));
        when(pagesaRepository.saveAndFlush(any(PagesaPuntorit.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void regjistro_normalizesMonthToFirstDay() {
        PagesaResponse r = regjistro(new RegjistroPagesenRequest(7L, null, null, LocalDate.of(2026, 12, 17), new BigDecimal("900"), new BigDecimal("12.5"), 45));

        assertEquals(LocalDate.of(2026, 12, 1), r.muaji());
        assertEquals(new BigDecimal("900.00"), r.pagesaBruto());
        assertEquals(new BigDecimal("12.50"), r.tap());
        assertEquals(45, r.kontributiPensionit());
        assertEquals("Arben", r.emri());
        verify(notificationService).dergo(any(), eq("Paga u leshua"), anyString(), any());
    }

    @Test
    void mesazhi_showsTapAndPensionOnlyWhenSet() {
        PagesaPuntorit p = new PagesaPuntorit();
        p.setMuaji(LocalDate.of(2026, 12, 1));
        p.setPagesaBruto(new BigDecimal("450"));

        assertEquals("Paga juaj per muajin dhjetor 2026 eshte leshuar. Totali bruto: 450,00 €.",
                PagesaPuntoritService.mesazhiIPages(p));

        p.setTap(new BigDecimal("20"));
        p.setKontributiPensionit(22);
        assertEquals("Paga juaj per muajin dhjetor 2026 eshte leshuar. Totali bruto: 450,00 €."
                        + " TAP: 20,00 €. Kontributi pensional: 22,00 €.",
                PagesaPuntoritService.mesazhiIPages(p));
    }

    @Test
    void regjistro_managerFromJwtAndDescription() {
        PagesaResponse r = regjistro(new RegjistroPagesenRequest(
                7L, null, "  Paga e nentorit  ", LocalDate.of(2026, 11, 1), new BigDecimal("900"), null, null));

        assertEquals(1L, r.idMenaxherit());
        assertEquals("Besa", r.emriMenaxherit());
        assertEquals("Gashi", r.mbiemriMenaxherit());
        assertEquals("Paga e nentorit", r.pershkrimi());
    }

    @Test
    void regjistro_unknownManager_notFound() {
        assertThrows(ResourceNotFoundException.class, () -> regjistro(new RegjistroPagesenRequest(
                7L, 42L, null, LocalDate.of(2026, 11, 1), new BigDecimal("900"), null, null)));
        assertThrows(IllegalArgumentException.class, () -> regjistro(new RegjistroPagesenRequest(
                7L, null, "x".repeat(501), LocalDate.of(2026, 11, 1), new BigDecimal("900"), null, null)));
    }

    @Test
    void regjistro_severalPaymentsInOneMonth() {
        regjistro(new RegjistroPagesenRequest(7L, null, null, LocalDate.of(2026, 12, 15), new BigDecimal("500"), null, null));
        regjistro(new RegjistroPagesenRequest(7L, null, null, LocalDate.of(2026, 12, 31), new BigDecimal("400"), null, null));

        verify(pagesaRepository, times(2)).saveAndFlush(any());
    }

    @Test
    void regjistro_doubleTap_conflict() {
        when(pagesaRepository.countTeNjejtaNeMinutenEFundit(
                7L, LocalDate.of(2026, 12, 1), new BigDecimal("900.00"))).thenReturn(1);

        assertThrows(KonfliktException.class, () -> regjistro(new RegjistroPagesenRequest(7L, null, null, LocalDate.of(2026, 12, 5), new BigDecimal("900"), null, null)));
        verify(pagesaRepository, never()).saveAndFlush(any());
        verifyNoInteractions(notificationService);
    }

    @Test
    void regjistro_validation() {
        assertThrows(ResourceNotFoundException.class, () -> regjistro(
                new RegjistroPagesenRequest(99L, null, null, LocalDate.of(2026, 12, 1), BigDecimal.TEN, null, null)));
        assertThrows(IllegalArgumentException.class, () -> regjistro(
                new RegjistroPagesenRequest(7L, null, null, LocalDate.of(2026, 12, 1), null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> regjistro(
                new RegjistroPagesenRequest(7L, null, null, LocalDate.of(2026, 12, 1), new BigDecimal("-1"), null, null)));
        assertThrows(IllegalArgumentException.class, () -> regjistro(
                new RegjistroPagesenRequest(7L, null, null, LocalDate.of(2026, 12, 1), new BigDecimal("1.234"), null, null)));
        assertThrows(IllegalArgumentException.class, () -> regjistro(
                new RegjistroPagesenRequest(7L, null, null, LocalDate.of(2026, 12, 1), BigDecimal.TEN, null, -5)));
    }

    @Test
    void perditeso_changesOnlySentFields() {
        PagesaPuntorit p = new PagesaPuntorit();
        p.setPuntori(puntor);
        p.setMuaji(LocalDate.of(2026, 11, 1));
        p.setPagesaBruto(new BigDecimal("800.00"));
        p.setTap(new BigDecimal("10.00"));
        p.setKontributiPensionit(40);
        when(pagesaRepository.findWithPuntoriById(3L)).thenReturn(Optional.of(p));

        p.setPershkrimi("paga e nentorit");
        when(pagesaRepository.findWithPuntoriById(3L)).thenReturn(Optional.of(p));

        PagesaResponse r = service.perditeso(3L, new PerditesoPagesenRequest(null, new BigDecimal("15"), null, null));

        assertEquals(new BigDecimal("800.00"), r.pagesaBruto());
        assertEquals(new BigDecimal("15.00"), r.tap());
        assertEquals(40, r.kontributiPensionit());
        assertEquals(LocalDate.of(2026, 11, 1), r.muaji());
        assertEquals("paga e nentorit", r.pershkrimi());
    }

    @Test
    void perditeso_pershkrimi_setTrimClear() {
        PagesaPuntorit p = new PagesaPuntorit();
        p.setPuntori(puntor);
        p.setMuaji(LocalDate.of(2026, 11, 1));
        p.setPagesaBruto(new BigDecimal("800.00"));
        when(pagesaRepository.findWithPuntoriById(3L)).thenReturn(Optional.of(p));

        PagesaResponse r = service.perditeso(3L, new PerditesoPagesenRequest(null, null, null, "  avans  "));
        assertEquals("avans", r.pershkrimi());
        assertEquals(new BigDecimal("800.00"), r.pagesaBruto());

        r = service.perditeso(3L, new PerditesoPagesenRequest(null, null, null, ""));
        assertNull(r.pershkrimi());

        assertThrows(IllegalArgumentException.class, () -> service.perditeso(3L,
                new PerditesoPagesenRequest(null, null, null, "x".repeat(501))));
    }

    @Test
    void perditeso_emptyBody_badRequest() {
        assertThrows(IllegalArgumentException.class,
                () -> service.perditeso(3L, new PerditesoPagesenRequest(null, null, null, null)));
    }

    @Test
    void fshi_missing_notFound() {
        when(pagesaRepository.findWithPuntoriById(5L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.fshi(5L));
    }
}
