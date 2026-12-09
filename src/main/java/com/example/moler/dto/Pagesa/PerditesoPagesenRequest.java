package com.example.moler.dto.Pagesa;

import java.math.BigDecimal;

// Only these three fields can change; null = unchanged, at least one must be sent.
// The worker and the month can't be changed (delete and register again instead).
public record PerditesoPagesenRequest(
        BigDecimal pagesaBruto,
        BigDecimal tap,
        Integer kontributiPensionit
) {
}
