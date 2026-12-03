package com.example.moler.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.moler.configuration.TenantContext;
import com.example.moler.dto.Tatimet.PagaLlogaritur;
import com.example.moler.dto.Tatimet.TvshLlogaritur;
import com.example.moler.exception.TatimetMungojneException;
import com.example.moler.model.Tatim;
import com.example.moler.repository.NormatEKompaniseRepository;
import com.example.moler.repository.NormatEKompaniseRepository.NormatEKompanise;
import com.example.moler.repository.TatimRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Kosovo rates: pension 5% + 5%, TAP 0% to 250, 8% to 450, 10% above; VAT 18%. */
class TatimServiceTest {

    private static final LocalDate DATA = LocalDate.of(2026, 11, 1);

    private final TatimRepository repo = mock(TatimRepository.class);
    private final NormatEKompaniseRepository normatRepo = mock(NormatEKompaniseRepository.class);
    private final TatimService service = new TatimService(repo, normatRepo);

    @BeforeEach
    void setUp() {
        // By default the company has no rates of its own
        when(normatRepo.perTenant(any())).thenReturn(NormatEKompanise.ASNJE);
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    private static Tatim norma(String lloji, String perqindja, String poshte, String siper) {
        Tatim t = new Tatim();
        t.setLloji(lloji);
        t.setPerqindja(new BigDecimal(perqindja));
        t.setKufiriPoshtem(poshte == null ? null : new BigDecimal(poshte));
        t.setKufiriSiperm(siper == null ? null : new BigDecimal(siper));
        t.setDataFillimit(LocalDate.of(2026, 1, 1));
        return t;
    }

    private void normatEKosoves() {
        when(repo.findValideNeDate(Tatim.TVSH, DATA))
                .thenReturn(List.of(norma(Tatim.TVSH, "18.00", null, null)));
        when(repo.findValideNeDate(Tatim.PENSIONI_PUNTORI, DATA))
                .thenReturn(List.of(norma(Tatim.PENSIONI_PUNTORI, "5.00", null, null)));
        when(repo.findValideNeDate(Tatim.PENSIONI_PUNEDHENESI, DATA))
                .thenReturn(List.of(norma(Tatim.PENSIONI_PUNEDHENESI, "5.00", null, null)));
        when(repo.findValideNeDate(Tatim.TAP, DATA)).thenReturn(List.of(
                norma(Tatim.TAP, "0.00", "0.00", "250.00"),
                norma(Tatim.TAP, "8.00", "250.00", "450.00"),
                norma(Tatim.TAP, "10.00", "450.00", null)));
    }

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void payrollOff_noDeductions_andRatesNotRead() {
        TenantContext.setPayrollEnabled(false);

        PagaLlogaritur p = service.llogaritPagen(bd("600"), DATA);

        assertFalse(p.payrollAktiv());
        assertEquals(bd("600.00"), p.neto());
        assertEquals(bd("0.00"), p.pensioniPuntori());
        assertEquals(bd("0.00"), p.tap());
        assertEquals(bd("0.00"), p.pensioniPunedhenesi());
        assertEquals(bd("600.00"), p.kostoTotale());
        verify(repo, never()).findValideNeDate(any(), any());
    }

    @Test
    void payrollOn_600Gross() {
        TenantContext.setPayrollEnabled(true);
        normatEKosoves();

        PagaLlogaritur p = service.llogaritPagen(bd("600"), DATA);

        // pension 30 -> taxable 570 -> TAP 200*8% + 120*10% = 28 -> net 542
        assertTrue(p.payrollAktiv());
        assertEquals(bd("30.00"), p.pensioniPuntori());
        assertEquals(bd("28.00"), p.tap());
        assertEquals(bd("542.00"), p.neto());
        assertEquals(bd("30.00"), p.pensioniPunedhenesi());
        assertEquals(bd("630.00"), p.kostoTotale());
    }

    @Test
    void payrollOn_incomeInsideFirstBrackets() {
        TenantContext.setPayrollEnabled(true);
        normatEKosoves();

        // taxable 190 -> no TAP
        assertEquals(bd("0.00"), service.llogaritPagen(bd("200"), DATA).tap());
        // taxable 380 -> (380-250)*8% = 10.40
        assertEquals(bd("10.40"), service.llogaritPagen(bd("400"), DATA).tap());
        // zero pay
        assertEquals(bd("0.00"), service.llogaritPagen(BigDecimal.ZERO, DATA).neto());
    }

    @Test
    void payrollOn_missingRates_throws() {
        TenantContext.setPayrollEnabled(true);
        when(repo.findValideNeDate(any(), any())).thenReturn(List.of());

        assertThrows(TatimetMungojneException.class, () -> service.llogaritPagen(bd("600"), DATA));
    }

    @Test
    void tvshOff_noVat() {
        TenantContext.setTvshEnabled(false);

        TvshLlogaritur t = service.llogaritTvsh(bd("1000"), DATA);

        assertFalse(t.tvshAktiv());
        assertEquals(bd("0.00"), t.tvsh());
        assertEquals(bd("1000.00"), t.meTvsh());
        verify(repo, never()).findValideNeDate(any(), any());
    }

    @Test
    void tvshOn_adds18Percent() {
        TenantContext.setTvshEnabled(true);
        normatEKosoves();

        TvshLlogaritur t = service.llogaritTvsh(bd("1000"), DATA);

        assertTrue(t.tvshAktiv());
        assertEquals(bd("180.00"), t.tvsh());
        assertEquals(bd("1180.00"), t.meTvsh());
    }

    @Test
    void tvshOn_companyRateReplacesLegalRate() {
        TenantContext.setTvshEnabled(true);
        normatEKosoves();
        when(normatRepo.perTenant(any()))
                .thenReturn(new NormatEKompanise(bd("8.00"), null, null));

        TvshLlogaritur t = service.llogaritTvsh(bd("1000"), DATA);

        assertEquals(bd("8.00"), t.perqindja());
        assertEquals(bd("80.00"), t.tvsh());
    }

    @Test
    void payrollOn_companyPensionRates_tapStillLegal() {
        TenantContext.setPayrollEnabled(true);
        normatEKosoves();
        when(normatRepo.perTenant(any()))
                .thenReturn(new NormatEKompanise(null, bd("10.00"), bd("7.00")));

        PagaLlogaritur p = service.llogaritPagen(bd("600"), DATA);

        // pension 60 -> taxable 540 -> TAP 200*8% + 90*10% = 25 -> net 515
        assertEquals(bd("60.00"), p.pensioniPuntori());
        assertEquals(bd("25.00"), p.tap());
        assertEquals(bd("515.00"), p.neto());
        assertEquals(bd("42.00"), p.pensioniPunedhenesi());
    }
}
