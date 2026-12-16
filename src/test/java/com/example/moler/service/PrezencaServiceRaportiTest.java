package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.example.moler.repository.PagesaPuntoritRepository;
import com.example.moler.repository.PrezencaPuntoreveRepository;
import com.example.moler.repository.ProjektiPrezencaMenaxheretRepository;
import com.example.moler.repository.ProjektiPrezencaPuntoretRepository;
import com.example.moler.repository.ProjektiRepository;
import com.example.moler.repository.PuntoriRepository;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

class PrezencaServiceRaportiTest {

    private static Object[] fituar(long id, int muaji, String shuma) {
        return new Object[]{id, "Emri" + id, "Mbiemri", "p", 2026, muaji, 7.5, new BigDecimal(shuma)};
    }

    /** Earlier months show until fully paid, also for workers without a day this month. */
    @Test
    void raportiPuntoreve_earlierUnpaidMonths() {
        PrezencaPuntoreveRepository prezencaRepo = mock(PrezencaPuntoreveRepository.class);
        PagesaPuntoritRepository pagesaRepo = mock(PagesaPuntoritRepository.class);
        when(prezencaRepo.findPagatMujorePara(any())).thenReturn(List.of(
                fituar(1, 11, "300"),    // nothing paid for November
                fituar(2, 11, "300"),    // partly paid
                fituar(3, 11, "300"),    // fully paid
                fituar(4, 11, "300"),    // paid too much
                fituar(5, 11, "0"),      // nothing earned
                fituar(1, 10, "200")));  // October paid: must not count for November
        when(pagesaRepo.sumBrutoPerMuajPara(any())).thenReturn(List.of(
                new Object[]{2L, LocalDate.of(2026, 11, 1), new BigDecimal("100.00")},
                new Object[]{3L, LocalDate.of(2026, 11, 1), new BigDecimal("300.00")},
                new Object[]{4L, LocalDate.of(2026, 11, 1), new BigDecimal("350.00")},
                new Object[]{1L, LocalDate.of(2026, 10, 1), new BigDecimal("200.00")}));

        var r = new PrezencaService(prezencaRepo, mock(ProjektiRepository.class), mock(PuntoriRepository.class),
                mock(ProjektiPrezencaPuntoretRepository.class), mock(ProjektiPrezencaMenaxheretRepository.class),
                mock(NotificationService.class), mock(TatimService.class), pagesaRepo).getRaportiPuntoreve();

        assertEquals(0, r.puntoret().size());
        assertEquals(2, r.muajtPaPaguar().size());

        var m = r.muajtPaPaguar().get(0);
        assertEquals(1L, m.idPuntorit());
        assertEquals(LocalDate.of(2026, 11, 1), m.muaji());
        assertEquals(7.5, m.ditetEPunes());
        assertEquals(new BigDecimal("0.00"), m.ePaguar());
        assertEquals(new BigDecimal("300.00"), m.mbetur());

        assertEquals(2L, r.muajtPaPaguar().get(1).idPuntorit());
        assertEquals(new BigDecimal("200.00"), r.muajtPaPaguar().get(1).mbetur());
    }
}
