package com.example.moler.dto.Klienti;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** What a client still owes for completed projects. Calculated, not stored. */
public record KlientiBorxhiResponse(
        Long idKlientit,
        String emri,
        String mbiemri,
        String numriITelefonit,
        BigDecimal borxhiTotal,           // sum of projektet[].borxhi, 0.00 when nothing is owed
        List<ProjektiBorxhi> projektet    // only projects with a remaining amount, newest completion first
) {

    public record ProjektiBorxhi(
            Long idProjektit,
            String emriProjektit,
            String lokacioni,
            LocalDate dataPerfundimit,    // null if the project has no completion date
            BigDecimal pagesa,            // project price
            BigDecimal ePaguar,           // amount paid so far
            BigDecimal borxhi             // pagesa - ePaguar, always > 0
    ) {}
}
