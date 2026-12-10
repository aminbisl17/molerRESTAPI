package com.example.moler.dto.Pagesa;

import java.math.BigDecimal;

// Only these fields can change; null = unchanged, at least one must be sent.
// pershkrimi: trimmed, max 500, "" (or blank) removes it.
// The worker, the month and the manager can't be changed (delete and register again instead).
public record PerditesoPagesenRequest(
        BigDecimal pagesaBruto,
        BigDecimal tap,
        Integer kontributiPensionit,
        String pershkrimi
) {
}
