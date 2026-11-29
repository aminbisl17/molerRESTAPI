package com.example.moler.dto.CompanyDTO;

// Registering a company creates a new tenant (schema, DB login, tables);
// no X-Tenant-ID header is needed. The response returns the new tenantKey.
public record RegisterCompanyDTO(
        String company_name,
        String username,
        String password
) {}
