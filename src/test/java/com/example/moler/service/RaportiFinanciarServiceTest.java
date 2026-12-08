package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.moler.dto.Raporti.RaportiFinanciarResponse;
import com.example.moler.dto.Tatimet.TvshLlogaritur;
import com.example.moler.model.klienti;
import com.example.moler.model.projekti;
import com.example.moler.model.projektidetajet;
import com.example.moler.repository.PrezencaPuntoreveRepository;
import com.example.moler.repository.ProjektiDetajetRepository;
import com.example.moler.repository.ProjektiMaterialiRepository;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

class RaportiFinanciarServiceTest {

    private final ProjektiDetajetRepository detajetRepo = mock(ProjektiDetajetRepository.class);
    private final ProjektiMaterialiRepository materialiRepo = mock(ProjektiMaterialiRepository.class);
    private final PrezencaPuntoreveRepository prezencaRepo = mock(PrezencaPuntoreveRepository.class);
    private final TatimService tatimService = mock(TatimService.class);
    private final RaportiFinanciarService service =
            new RaportiFinanciarService(detajetRepo, materialiRepo, prezencaRepo, tatimService);

    private static BigDecimal bd(String v) { return new BigDecimal(v); }

    private static projektidetajet projekt(long id, String pagesa) {
        klienti k = new klienti();
        k.setId(7L); k.setEmri("Arta"); k.setMbiemri("Krasniqi");
        projekti p = new projekti();
        p.setId(id); p.setEmri("P" + id); p.setLokacioni("Prishtine"); p.setStatusi("cm"); p.setKlienti(k);
        projektidetajet d = new projektidetajet();
        d.setProjekti(p); d.setPagesa(bd(pagesa));
        d.setDitaPerfundimit(LocalDateTime.of(2026, 11, 20, 10, 0));
        return d;
    }

    @Test
    void sumsCosts_splitsSharedDay_addsVat() {
        when(detajetRepo.findPerfunduara()).thenReturn(List.of(projekt(1, "1000"), projekt(2, "500")));
        when(materialiRepo.findKostoMaterialevePerProjektPerfunduar())
                .thenReturn(List.<Object[]>of(new Object[]{1L, bd("150.00")}));
        // day 10: 40 on project 1 only; day 11: 60 split over projects 1 and 3 (3 is not completed)
        when(prezencaRepo.findPagesatPerProjektPerfunduar()).thenReturn(List.of(
                new Object[]{10L, bd("40.00"), 1L},
                new Object[]{11L, bd("60.00"), 1L},
                new Object[]{11L, bd("60.00"), 3L}));
        when(tatimService.llogaritTvsh(any(), any())).thenReturn(
                new TvshLlogaritur(true, bd("100.00"), bd("18.00"), bd("18.00"), bd("118.00")));

        RaportiFinanciarResponse r = service.raporti(null, null);

        var p1 = r.projektet().get(0);
        assertEquals(bd("70.00"), p1.kostoPuntoreve());
        assertEquals(bd("150.00"), p1.kostoMaterialeve());
        assertEquals(bd("180.00"), p1.tvsh());
        assertEquals(bd("1180.00"), p1.totali());
        assertEquals(bd("780.00"), p1.fitimi());
        assertTrue(p1.tvshAktiv());
        assertEquals(7L, p1.idKlientit());

        var p2 = r.projektet().get(1);
        assertEquals(bd("0.00"), p2.kostoPuntoreve());
        assertEquals(bd("0.00"), p2.kostoMaterialeve());
        assertEquals(bd("500.00"), p2.fitimi());

        assertEquals(2, r.projektet().size());
        assertEquals(LocalDate.of(2026, 11, 20), p1.dataPerfundimit());
        assertEquals(java.time.LocalTime.of(10, 0), p1.oraPerfundimit());
        // rate read once for the shared completion date
        verify(tatimService, times(1)).llogaritTvsh(any(), any());
    }

    @Test
    void vatOff_zeroVat() {
        when(detajetRepo.findPerfunduara()).thenReturn(List.of(projekt(1, "1000")));
        when(tatimService.llogaritTvsh(any(), any())).thenReturn(
                new TvshLlogaritur(false, bd("100.00"), bd("0.00"), bd("0.00"), bd("100.00")));

        var p = service.raporti(null, null).projektet().get(0);

        assertFalse(p.tvshAktiv());
        assertEquals(bd("0.00"), p.tvsh());
        assertEquals(bd("1000.00"), p.totali());
    }

    @Test
    void dateFilter_usesPeriodQuery_andRejectsReversedRange() {
        service.raporti(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        verify(detajetRepo).findPerfunduaraNePeriudhe(
                LocalDateTime.of(2026, 11, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 0, 0));

        assertThrows(IllegalArgumentException.class,
                () -> service.raporti(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1)));
    }
}
