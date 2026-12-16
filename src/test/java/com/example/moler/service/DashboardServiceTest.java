package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.example.moler.model.PagesaPuntorit;
import com.example.moler.model.Tatim;
import com.example.moler.model.prezencapuntoreve;
import com.example.moler.repository.KerkesaRepository;
import com.example.moler.repository.KlientiRepository;
import com.example.moler.repository.PagesaPuntoritRepository;
import com.example.moler.repository.PrezencaPuntoreveRepository;
import com.example.moler.repository.ProjektiDetajetRepository;
import com.example.moler.repository.ProjektiRepository;
import com.example.moler.repository.PuntoriRepository;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

class DashboardServiceTest {

    /** pasqyra is the amount paid (e_paguar) of projects completed this month, and VAT is based on it. */
    @Test
    void pasqyra_usesAmountPaid() {
        ProjektiDetajetRepository detajetRepo = mock(ProjektiDetajetRepository.class);
        TatimService tatimService = mock(TatimService.class);
        when(detajetRepo.sumEPaguarByProjektiStatusiAndPeriudha(eq("cm"), any(), any()))
                .thenReturn(new BigDecimal("150.5"));

        var r = new DashboardService(mock(PuntoriRepository.class), mock(ProjektiRepository.class),
                mock(PrezencaPuntoreveRepository.class), detajetRepo, mock(KlientiRepository.class),
                mock(KerkesaRepository.class), tatimService,
                mock(PagesaPuntoritRepository.class)).getMenaxheriDashboard(1L);

        assertEquals(new BigDecimal("150.50"), r.pasqyra());
        verify(tatimService).llogaritTvsh(eq(new BigDecimal("150.50")), any());
    }

    private static com.example.moler.dto.Dashboard.PuntoriDashboardResponse puntori(
            PagaKalkulator kalkulator, String fituar, String... paguar) {
        PuntoriRepository puntoriRepo = mock(PuntoriRepository.class);
        PrezencaPuntoreveRepository prezencaRepo = mock(PrezencaPuntoreveRepository.class);
        PagesaPuntoritRepository pagesaRepo = mock(PagesaPuntoritRepository.class);
        TatimService tatimService = mock(TatimService.class);
        when(puntoriRepo.existsById(7L)).thenReturn(true);
        when(tatimService.kalkulatorIPages(any())).thenReturn(kalkulator);
        prezencapuntoreve dita = new prezencapuntoreve();
        dita.setLlojiOrarit("f");
        ReflectionTestUtils.setField(dita, "pagesaSot", new BigDecimal(fituar));
        when(prezencaRepo.findByPuntori_IdAndStatusiAndDitaBetween(eq(7L), eq("v"), any(), any()))
                .thenReturn(List.of(dita));
        List<PagesaPuntorit> pagesat = java.util.Arrays.stream(paguar).map(x -> {
            PagesaPuntorit p = new PagesaPuntorit();
            p.setPagesaBruto(new BigDecimal(x));
            return p;
        }).toList();
        when(pagesaRepo.findByPuntori_IdAndMuajiOrderByIdDesc(eq(7L), any())).thenReturn(pagesat);

        return new DashboardService(puntoriRepo, mock(ProjektiRepository.class), prezencaRepo,
                mock(ProjektiDetajetRepository.class), mock(KlientiRepository.class),
                mock(KerkesaRepository.class), tatimService, pagesaRepo).getPuntoriDashboard(7L);
    }

    /** The earned total never changes; the remaining amount goes down with every payment. */
    @Test
    void puntori_remainingAfterPayments() {
        var r = puntori(PagaKalkulator.paTatime(), "900", "300.00", "200.00");
        assertEquals(new BigDecimal("900.00"), r.rrogaEAkumuluar());
        assertEquals(new BigDecimal("500.00"), r.ePaguar());
        assertEquals(new BigDecimal("400.00"), r.mbetur());
        assertEquals(new BigDecimal("400.00"), r.mbeturNeto());

        assertEquals(new BigDecimal("0.00"), puntori(PagaKalkulator.paTatime(), "500", "500.00").mbetur());
        assertEquals(new BigDecimal("-100.00"), puntori(PagaKalkulator.paTatime(), "500", "600.00").mbetur());
    }

    /** 10 % TAP above 450: net(900) = 855, net(500) = 495, so 360 is left (not net(400) = 400). */
    @Test
    void puntori_remainingNet_usesWholeMonthBrackets() {
        Tatim ulet = new Tatim();
        ReflectionTestUtils.setField(ulet, "kufiriPoshtem", BigDecimal.ZERO);
        ReflectionTestUtils.setField(ulet, "kufiriSiperm", new BigDecimal("450"));
        ReflectionTestUtils.setField(ulet, "perqindja", BigDecimal.ZERO);
        Tatim larte = new Tatim();
        ReflectionTestUtils.setField(larte, "kufiriPoshtem", new BigDecimal("450"));
        ReflectionTestUtils.setField(larte, "perqindja", BigDecimal.TEN);

        var r = puntori(PagaKalkulator.meTatime(BigDecimal.ZERO, BigDecimal.ZERO, List.of(ulet, larte)),
                "900", "500.00");
        assertEquals(new BigDecimal("400.00"), r.mbetur());
        assertEquals(new BigDecimal("360.00"), r.mbeturNeto());
    }
}
