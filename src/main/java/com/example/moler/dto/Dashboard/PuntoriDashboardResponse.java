package com.example.moler.dto.Dashboard;

import com.example.moler.dto.Tatimet.PagaLlogaritur;

import java.math.BigDecimal;

public record PuntoriDashboardResponse(
        double pjesmarrjetEVerifikuara, // verified days worked this month (a half day "h" counts 0.5)
        BigDecimal rrogaEAkumuluar,    // gross pay earned this month: sum of pagesa_sot of the verified days
        long nrKerkesave,              // own requests still waiting ("w")
        PagaLlogaritur paga,           // rrogaEAkumuluar after taxes; neto = bruto when payroll is off
        BigDecimal ePaguar,            // gross already paid for this month (pagesat_puntoreve)
        BigDecimal mbetur,             // rrogaEAkumuluar - ePaguar; negative = paid in advance
        BigDecimal mbeturNeto          // net of the earned pay - net of the paid gross; = mbetur when payroll is off
) {}
