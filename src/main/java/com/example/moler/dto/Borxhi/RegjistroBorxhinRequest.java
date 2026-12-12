package com.example.moler.dto.Borxhi;

import java.math.BigDecimal;
import java.time.LocalDate;

// idPuntorit, shuma and metodaEPageses ("k" = kompensim i rroges, "t" = tjeter) are required.
// A new debt always starts with paguar 0 and statusi "w" (ne pritje).
// idKerkeses (optional): an approved request of the same worker, not used by another active debt.
// The manager is taken from the JWT; dataEAprovimit is set by the DB.
public record RegjistroBorxhinRequest(
        Long idPuntorit,
        BigDecimal shuma,
        String metodaEPageses,
        LocalDate dataEPlanifikuarEKthimit,
        String pershkrimi,
        Long idKerkeses
) {
}
