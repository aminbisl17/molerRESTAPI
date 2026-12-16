package com.example.moler.dto.Prezenca;

import com.example.moler.dto.Tatimet.PagaLlogaritur;

import java.math.BigDecimal;

public record RaportiMujorResponse(
        Long id,
        String emri,
        String mbiemri,
        double ditetEPunes,        // verified days this month (half day "h" = 0.5), e.g. 23.5
        BigDecimal shumaEKalkuluar, // sum of pagesa_sot for those days (gross)
        PagaLlogaritur paga,       // shumaEKalkuluar after taxes; no deductions if payroll is off
        BigDecimal ePaguar,        // gross already paid for this month
        BigDecimal mbetur          // shumaEKalkuluar - ePaguar; negative = paid in advance
) {}
