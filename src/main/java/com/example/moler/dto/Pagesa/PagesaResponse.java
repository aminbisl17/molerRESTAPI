package com.example.moler.dto.Pagesa;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PagesaResponse(
        Long id,
        Long idPuntorit,
        String emri,
        String mbiemri,
        Long idMenaxherit,            // null if the payment has no manager
        String emriMenaxherit,        // null if the payment has no manager
        String mbiemriMenaxherit,     // null if the payment has no manager
        String pershkrimi,            // null if not set
        LocalDate muaji,              // first day of the month
        BigDecimal pagesaBruto,
        BigDecimal tap,               // null if not set
        Integer kontributiPensionit,  // null if not set
        LocalDateTime dataLeshimit    // set by the DB on insert
) {
}
