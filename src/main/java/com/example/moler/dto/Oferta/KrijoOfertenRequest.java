package com.example.moler.dto.Oferta;

import java.math.BigDecimal;

// The manager comes from the JWT. ambienti, pershkrimi and tvsh are optional.
public record KrijoOfertenRequest(
        Long idKlientit,
        String lokacioni,
        BigDecimal siperfaqja,
        String ambienti,
        String pershkrimi,
        BigDecimal pagesa,
        Integer tvsh
) {
}
