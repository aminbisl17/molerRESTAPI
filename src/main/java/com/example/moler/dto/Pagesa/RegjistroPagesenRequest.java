package com.example.moler.dto.Pagesa;

import java.math.BigDecimal;
import java.time.LocalDate;

// muaji: any day of the month, e.g. "2026-12-01" (stored as the 1st of that month).
// pagesaBruto is required; tap, kontributiPensionit and pershkrimi (max 500) are optional.
// idMenaxherit: manager the payment is linked to; if missing, the logged-in manager.
public record RegjistroPagesenRequest(
        Long idPuntorit,
        Long idMenaxherit,
        String pershkrimi,
        LocalDate muaji,
        BigDecimal pagesaBruto,
        BigDecimal tap,
        Integer kontributiPensionit
) {
}
