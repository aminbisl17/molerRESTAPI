package com.example.moler.dto.Pagesa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PagesaResponse(
        Long id,
        Long idPuntorit,
        String emri,
        String mbiemri,
        LocalDate muaji,              // first day of the month
        BigDecimal pagesaBruto,
        BigDecimal tap,               // null if not set
        Integer kontributiPensionit,  // null if not set
        LocalDateTime dataLeshimit    // set by the DB on insert
) {
}
