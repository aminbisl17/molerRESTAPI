package com.example.moler.dto.Borxhi;

import java.math.BigDecimal;
import java.time.LocalDate;

// Only these fields can change; null = unchanged, at least one must be sent.
// hiqDatenEKthimit: true removes the planned return date.
// The worker, the manager and dataEAprovimit can't be changed.
public record PerditesoBorxhinRequest(
        BigDecimal shuma,
        String metodaEPageses,
        LocalDate dataEPlanifikuarEKthimit,
        Boolean hiqDatenEKthimit
) {
}
