package com.example.moler.dto.CompanyDTO;

import java.time.LocalDateTime;

public record CompanyResponse(
        Long id,
        String companyName,
        String username,
        LocalDateTime createdAt,
        boolean tvshEnabled,
        boolean payrollEnabled,
        TatimetEKompanise tatimet
) {}
