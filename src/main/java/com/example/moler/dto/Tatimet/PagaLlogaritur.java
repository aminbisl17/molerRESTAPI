package com.example.moler.dto.Tatimet;

import java.math.BigDecimal;

/**
 * Pay for one period after taxes.
 * When the company has payroll disabled, every deduction is 0 and neto = bruto.
 */
public record PagaLlogaritur(
        boolean payrollAktiv,           // false = company does not withhold taxes (companyauth.payroll_enabled = 0)
        BigDecimal bruto,               // gross pay
        BigDecimal pensioniPuntori,     // employee pension, withheld from gross
        BigDecimal tap,                 // personal income tax on (bruto - pensioniPuntori)
        BigDecimal neto,                // paid to the worker
        BigDecimal pensioniPunedhenesi, // employer pension, extra cost on top of gross
        BigDecimal kostoTotale          // bruto + pensioniPunedhenesi
) {}
