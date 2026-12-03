package com.example.moler.dto.CompanyDTO;

import java.math.BigDecimal;

// Partial update: a null (or missing) field is left unchanged.
// Rates are percentages 0-100 with at most 2 decimals (e.g. 18 or 8.5).
// rivendosNormat = true sets every rate not sent in this request back to the legal rate.
public record UpdateCompanyRequest(
        Boolean tvshEnabled,
        Boolean payrollEnabled,
        BigDecimal tvshPerqindja,
        BigDecimal pensioniPuntoriPerqindja,
        BigDecimal pensioniPunedhenesiPerqindja,
        Boolean rivendosNormat
) {}
