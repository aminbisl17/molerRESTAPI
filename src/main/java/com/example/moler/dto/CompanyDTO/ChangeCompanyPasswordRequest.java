package com.example.moler.dto.CompanyDTO;

public record ChangeCompanyPasswordRequest(
        String currentPassword,
        String newPassword
) {}
