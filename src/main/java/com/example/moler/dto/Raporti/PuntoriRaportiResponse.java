package com.example.moler.dto.Raporti;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** GET /puntori/raportet: the logged-in worker's month (payments, verified days, debts). */
public record PuntoriRaportiResponse(
        int muaji,                   // 1-12
        int viti,
        double ditetEPunes,          // verified days in the month, half day = 0.5
        BigDecimal pagaEAkumuluar,   // sum of pagesa_sot of those days (gross)
        List<Pagesa> pagesat,        // payments for this month, newest first
        List<Borxh> borxhet,         // debts recorded this month (not cancelled), newest first
        BigDecimal ePaguar,          // gross paid for this month (sum of pagesat)
        BigDecimal mbetur            // pagaEAkumuluar - ePaguar; negative = paid in advance
) {

    public record Pagesa(
            Long idPageses,
            BigDecimal pagesaBruto,
            boolean kaTap,                // TAP was withheld (amount > 0)
            BigDecimal tap,               // null if not set
            boolean kaPension,            // pension contribution was withheld (> 0)
            Integer kontributiPensionit,  // null if not set
            LocalDateTime dataLeshimit,
            Long idMenaxherit,            // manager who issued it; null if not set
            String emriMenaxherit,
            String mbiemriMenaxherit,
            String pershkrimi
    ) {}

    public record Borxh(
            Long idBorxhit,
            BigDecimal shumaEKerkuar,     // shuma
            BigDecimal ePaguar,           // repaid so far
            Long idMenaxherit,            // manager who recorded it; null if not set
            String emriMenaxherit,
            String mbiemriMenaxherit,
            LocalDateTime dataEKerkeses,  // creation date of the linked request, else the debt's approval date
            LocalDateTime dataEAprovimit, // when the debt was recorded
            LocalDateTime dataEPageses,   // when it was marked paid (statusi "p"), else null
            LocalDate dataEPlanifikuarEKthimit,
            String lloji,                 // "k" = kompensim i rroges, "t" = tjeter
            String statusi                // "w", "p", "d"
    ) {}
}
