
package com.example.moler.dto.Projekti;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record UpdateProjektiRequest(

        String emri,

        String lokacioni,

        String kerkesa,

        String statusi,

        String prioriteti,

        String ambienti,

        LocalDate dataFillimitTePlanifikuar,

        LocalDate dataPerfundimitTePlanifikuar,

        // Cancellation description
        String pershkrimiAnulimit,

        // The client cannot be changed after creation.
        // Accepted only if it matches the current client (e.g. a resent form).
        Long idKlientit,

        List<Long> menaxheret,

        List<Long> puntoret,

        List<MaterialRequest> materialet,

        @Valid DetajetRequest detajet

) {

    public record MaterialRequest(
            Long idMaterialit,
            BigDecimal sasia
    ) {}

    public record DetajetRequest(
            BigDecimal m2,
            BigDecimal pagesa,
            String pershkrimi,
            // Optional: amount paid, unchanged when not sent
            @DecimalMin(value = "-1", inclusive = false,
                    message = "Shuma e paguar duhet te jete me e madhe se -1.")
            @Digits(integer = 10, fraction = 2,
                    message = "Shuma e paguar mund te kete me se shumti 10 shifra dhe 2 decimale.")
            BigDecimal ePaguar
    ) {}
}
