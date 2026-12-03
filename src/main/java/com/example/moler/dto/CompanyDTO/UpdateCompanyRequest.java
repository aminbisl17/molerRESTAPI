package com.example.moler.dto.CompanyDTO;

// Partial update: a null (or missing) field is left unchanged
public record UpdateCompanyRequest(
        Boolean tvshEnabled,
        Boolean payrollEnabled
) {}
