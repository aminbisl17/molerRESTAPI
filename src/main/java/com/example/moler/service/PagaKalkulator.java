package com.example.moler.service;

import com.example.moler.dto.Tatimet.PagaLlogaritur;
import com.example.moler.model.Tatim;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Calculates pay with one fixed set of rates, so a report for many workers
 * reads dbo.tatimet only once. Get one from TatimService.kalkulatorIPages(date).
 *
 * Order: employee pension from gross -> TAP on (gross - employee pension) by
 * progressive brackets -> net. Employer pension is an extra cost.
 * A TAP bracket covers kufiriPoshtem < income <= kufiriSiperm (null = no upper limit).
 */
public final class PagaKalkulator {

    private static final BigDecimal NJEQIND = new BigDecimal("100");

    private final boolean payrollAktiv;
    private final BigDecimal pensioniPuntori;      // percentage
    private final BigDecimal pensioniPunedhenesi;  // percentage
    private final List<Tatim> tapKllapat;          // lowest first

    private PagaKalkulator(boolean payrollAktiv,
                           BigDecimal pensioniPuntori,
                           BigDecimal pensioniPunedhenesi,
                           List<Tatim> tapKllapat) {
        this.payrollAktiv = payrollAktiv;
        this.pensioniPuntori = pensioniPuntori;
        this.pensioniPunedhenesi = pensioniPunedhenesi;
        this.tapKllapat = tapKllapat;
    }

    /** Company does not withhold anything: net = gross. */
    public static PagaKalkulator paTatime() {
        return new PagaKalkulator(false, BigDecimal.ZERO, BigDecimal.ZERO, List.of());
    }

    public static PagaKalkulator meTatime(BigDecimal pensioniPuntori,
                                          BigDecimal pensioniPunedhenesi,
                                          List<Tatim> tapKllapat) {
        return new PagaKalkulator(true, pensioniPuntori, pensioniPunedhenesi, List.copyOf(tapKllapat));
    }

    public PagaLlogaritur llogarit(BigDecimal bruto) {

        BigDecimal b = rrumbullako(bruto == null ? BigDecimal.ZERO : bruto);

        if (!payrollAktiv) {
            BigDecimal zero = rrumbullako(BigDecimal.ZERO);
            return new PagaLlogaritur(false, b, zero, zero, b, zero, b);
        }

        BigDecimal pensioniP = perqindje(b, pensioniPuntori);
        BigDecimal tatueshme = b.subtract(pensioniP);
        BigDecimal tap = llogaritTap(tatueshme);
        BigDecimal neto = b.subtract(pensioniP).subtract(tap);
        BigDecimal pensioniPd = perqindje(b, pensioniPunedhenesi);

        return new PagaLlogaritur(true, b, pensioniP, tap, neto, pensioniPd, b.add(pensioniPd));
    }

    private BigDecimal llogaritTap(BigDecimal tatueshme) {

        BigDecimal shuma = BigDecimal.ZERO;

        for (Tatim k : tapKllapat) {
            BigDecimal poshte = k.getKufiriPoshtem() == null ? BigDecimal.ZERO : k.getKufiriPoshtem();

            if (tatueshme.compareTo(poshte) <= 0) {
                continue;
            }

            BigDecimal siper = k.getKufiriSiperm() == null || tatueshme.compareTo(k.getKufiriSiperm()) < 0
                    ? tatueshme
                    : k.getKufiriSiperm();

            shuma = shuma.add(siper.subtract(poshte).multiply(k.getPerqindja()).divide(NJEQIND));
        }

        return rrumbullako(shuma);
    }

    private static BigDecimal perqindje(BigDecimal shuma, BigDecimal perqindja) {
        return rrumbullako(shuma.multiply(perqindja).divide(NJEQIND));
    }

    private static BigDecimal rrumbullako(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}
