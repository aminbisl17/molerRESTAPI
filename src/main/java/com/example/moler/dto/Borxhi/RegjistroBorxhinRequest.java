package com.example.moler.dto.Borxhi;

import java.math.BigDecimal;
import java.time.LocalDate;

// idPuntorit, shuma and metodaEPageses ("k" = kompensim i rroges, "t" = tjeter) are required.
// The manager is taken from the JWT; dataEAprovimit is set by the DB.
public record RegjistroBorxhinRequest(
        Long idPuntorit,
        BigDecimal shuma,
        String metodaEPageses,
        LocalDate dataEPlanifikuarEKthimit
) {
}
