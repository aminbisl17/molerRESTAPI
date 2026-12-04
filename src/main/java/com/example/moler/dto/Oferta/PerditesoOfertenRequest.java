package com.example.moler.dto.Oferta;

import java.math.BigDecimal;

// Fields left null are not changed.
// numriITelefonit changes the client's phone number (empty string removes it).
// ambienti / pershkrimi sent as an empty string removes it.
public record PerditesoOfertenRequest(
        String numriITelefonit,
        String lokacioni,
        BigDecimal siperfaqja,
        String ambienti,
        String pershkrimi,
        BigDecimal pagesa,
        Integer tvsh
) {
}
