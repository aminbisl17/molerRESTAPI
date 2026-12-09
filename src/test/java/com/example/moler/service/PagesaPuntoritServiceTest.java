package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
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
    private final PagesaPuntoritService service = new PagesaPuntoritService(pagesaRepository, puntoriRepository);

    private final puntori puntor = new puntori();

    @BeforeEach
    void setUp() {
        puntor.setId(7L);
        puntor.setEmri("Arben");
        puntor.setMbiemri("Krasniqi");
        when(puntoriRepository.findById(7L)).thenReturn(Optional.of(puntor));
        when(pagesaRepository.saveAndFlush(any(PagesaPuntorit.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void regjistro_normalizesMonthToFirstDay() {
        PagesaResponse r = service.regjistro(new RegjistroPagesenRequest(
                7L, LocalDate.of(2026, 12, 17), new BigDecimal("900"), new BigDecimal("12.5"), 45));

        assertEquals(LocalDate.of(2026, 12, 1), r.muaji());
        assertEquals(new BigDecimal("900.00"), r.pagesaBruto());
        assertEquals(new BigDecimal("12.50"), r.tap());
        assertEquals(45, r.kontributiPensionit());
        assertEquals("Arben", r.emri());
    }

    @Test
    void regjistro_sameMonthTwice_conflict() {
        when(pagesaRepository.existsByPuntori_IdAndMuaji(7L, LocalDate.of(2026, 12, 1))).thenReturn(true);

        assertThrows(KonfliktException.class, () -> service.regjistro(new RegjistroPagesenRequest(
                7L, LocalDate.of(2026, 12, 5), new BigDecimal("900"), null, null)));
        verify(pagesaRepository, never()).saveAndFlush(any());
    }

    @Test
    void regjistro_validation() {
        assertThrows(ResourceNotFoundException.class, () -> service.regjistro(
                new RegjistroPagesenRequest(99L, LocalDate.of(2026, 12, 1), BigDecimal.TEN, null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.regjistro(
                new RegjistroPagesenRequest(7L, LocalDate.of(2026, 12, 1), null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.regjistro(
                new RegjistroPagesenRequest(7L, LocalDate.of(2026, 12, 1), new BigDecimal("-1"), null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.regjistro(
                new RegjistroPagesenRequest(7L, LocalDate.of(2026, 12, 1), new BigDecimal("1.234"), null, null)));
        assertThrows(IllegalArgumentException.class, () -> service.regjistro(
                new RegjistroPagesenRequest(7L, LocalDate.of(2026, 12, 1), BigDecimal.TEN, null, -5)));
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

        PagesaResponse r = service.perditeso(3L, new PerditesoPagesenRequest(null, new BigDecimal("15"), null));

        assertEquals(new BigDecimal("800.00"), r.pagesaBruto());
        assertEquals(new BigDecimal("15.00"), r.tap());
        assertEquals(40, r.kontributiPensionit());
        assertEquals(LocalDate.of(2026, 11, 1), r.muaji());
    }

    @Test
    void perditeso_emptyBody_badRequest() {
        assertThrows(IllegalArgumentException.class,
                () -> service.perditeso(3L, new PerditesoPagesenRequest(null, null, null)));
    }

    @Test
    void fshi_missing_notFound() {
        when(pagesaRepository.findWithPuntoriById(5L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.fshi(5L));
    }
}
