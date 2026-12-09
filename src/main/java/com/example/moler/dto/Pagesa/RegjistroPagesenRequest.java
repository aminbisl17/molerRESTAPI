package com.example.moler.dto.Pagesa;

import java.math.BigDecimal;
import java.time.LocalDate;

// muaji: any day of the month, e.g. "2026-12-01" (stored as the 1st of that month).
// pagesaBruto is required; tap and kontributiPensionit are optional.
public record RegjistroPagesenRequest(
        Long idPuntorit,
        LocalDate muaji,
        BigDecimal pagesaBruto,
        BigDecimal tap,
        Integer kontributiPensionit
) {
}
