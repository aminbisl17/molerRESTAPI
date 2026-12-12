package com.example.moler.dto.Borxhi;

import java.math.BigDecimal;
import java.time.LocalDate;

// Only these fields can change; null = unchanged, at least one must be sent.
// hiqDatenEKthimit: true removes the planned return date.
// hiqDatenEShtyrjes: true removes the postponement date. "" removes a description.
// statusi: "w" / "p" / "d" / "c"; dataEPerfundimit (p) and dataEAnulimit (c) are set by the server.
// pershkrimiIAnulimit is accepted only when the debt is (or becomes) "c".
// idKerkeses: same rules as when creating; hiqKerkesen: true removes the link.
// The worker, the manager and dataEAprovimit can't be changed.
public record PerditesoBorxhinRequest(
        BigDecimal shuma,
        String metodaEPageses,
        LocalDate dataEPlanifikuarEKthimit,
        Boolean hiqDatenEKthimit,
        BigDecimal paguar,
        String statusi,
        String pershkrimi,
        LocalDate dataEShtyrjes,
        Boolean hiqDatenEShtyrjes,
        String pershkrimiIShtyrjes,
        String pershkrimiIAnulimit,
        Long idKerkeses,
        Boolean hiqKerkesen
) {
}
