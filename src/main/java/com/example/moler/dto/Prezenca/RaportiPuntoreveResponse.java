package com.example.moler.dto.Prezenca;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Workers report for the current month (GET /prezenca/raporti-puntoreve).
 * Counts only verified attendance ("v"); a half day ("h") counts 0.5 days.
 */
public record RaportiPuntoreveResponse(
        LocalDate muaji,               // first day of the current month
        long nrPuntoreve,              // workers with at least one verified day this month
        BigDecimal pagatEAkumuluara,   // sum of pagesa_sot of all those days (gross)
        double ditetGjithsej,          // all workers' days together
        boolean tap,                   // true = company has payroll on: TAP applies (the app calculates it)
        BigDecimal pensioniPuntori,    // employee pension % valid on the 1st of the month (e.g. 5.00); null when payroll is off
        List<PuntoriRaport> puntoret,
        List<MuajPaPaguar> muajtPaPaguar   // earlier months with pay still owed, newest month first
) {

    public record PuntoriRaport(
            Long idPuntorit,
            String emri,
            String mbiemri,
            String pozita,             // "p", "nm" or "m"
            double ditetEPunes,        // this worker's days this month
            BigDecimal pagesaTotale,   // this worker's sum of pagesa_sot
            List<DitaPunes> ditet,     // oldest day first
            List<PagesaData> pagesat,  // all registered payments (pagesat_puntoreve), newest month first
            BigDecimal ePaguar,        // gross already paid for this month
            BigDecimal mbetur          // pagesaTotale - ePaguar; negative = paid in advance
    ) {}

    // One worker's earlier month that isn't (fully) paid. The worker may have no days this
    // month, so they can be missing from puntoret.
    public record MuajPaPaguar(
            Long idPuntorit,
            String emri,
            String mbiemri,
            String pozita,
            LocalDate muaji,           // first day of that month
            double ditetEPunes,        // verified days, half day = 0.5
            BigDecimal pagesaTotale,   // sum of pagesa_sot (gross)
            BigDecimal ePaguar,        // gross already paid for that month (0 = nothing yet)
            BigDecimal mbetur          // pagesaTotale - ePaguar, always > 0
    ) {}

    public record PagesaData(
            Long idPageses,
            LocalDate muaji,               // first day of the month the payment is for
            LocalDateTime dataLeshimit,    // when the payment was registered
            BigDecimal pagesaBruto,
            BigDecimal tap,                // null if not set
            Integer kontributiPensionit    // null if not set
    ) {}

    public record DitaPunes(
            Long idPrezences,
            LocalDate dita,
            String llojiOrarit,        // "f" full day or "h" half day
            BigDecimal pagesaSot,      // gross pay for that day
            List<ProjektiData> projektet
    ) {}

    public record ProjektiData(
            Long idProjektit,
            String emriProjektit
    ) {}
}
