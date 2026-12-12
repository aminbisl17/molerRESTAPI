package com.example.moler.dto.Borxhi;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record BorxhiResponse(
        Long id,
        Long idPuntorit,                     // worker fields: null if the row has no worker
        String emri,
        String mbiemri,
        Long idMenaxherit,                   // manager fields: null if the row has no manager
        String emriMenaxherit,
        String mbiemriMenaxherit,
        BigDecimal shuma,
        String metodaEPageses,               // "k" = kompensim i rroges, "t" = tjeter
        LocalDateTime dataEAprovimit,        // set by the DB on insert
        LocalDate dataEPlanifikuarEKthimit   // null if not set
) {
}
