package com.example.moler.dto;

public record TenantInfo(
        Long id,
        String tenantKey,
        String schemaName,
        String name,
        boolean active,
        String domain,
        boolean tvshEnabled,     // dbo.companyauth.tvsh_enabled (false if no company account)
        boolean payrollEnabled   // dbo.companyauth.payroll_enabled (false if no company account)
) {
}
