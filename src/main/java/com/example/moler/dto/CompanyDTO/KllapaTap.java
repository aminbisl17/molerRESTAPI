package com.example.moler.dto.CompanyDTO;

import java.math.BigDecimal;

/** One TAP (income tax) bracket: kufiriPoshtem < income <= kufiriSiperm (null = no upper limit). */
public record KllapaTap(
        BigDecimal kufiriPoshtem,
        BigDecimal kufiriSiperm,
        BigDecimal perqindja
) {}
