package com.example.moler.dto.Oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// The manager comes from the JWT. ambienti, pershkrimi, tvsh, idProjektit and
// dataSkadimit are optional. statusi is optional: "d" (draft, default) or "s" (sent).
public record KrijoOfertenRequest(
        Long idKlientit,
        String lokacioni,
        BigDecimal siperfaqja,
        String ambienti,
        String pershkrimi,
        BigDecimal pagesa,
        Integer tvsh,
        Long idProjektit,
        LocalDateTime dataSkadimit,
        String statusi
) {
}
