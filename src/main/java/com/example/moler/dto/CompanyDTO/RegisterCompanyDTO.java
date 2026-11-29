package com.example.moler.dto.CompanyDTO;

// The tenant is not sent in the body: it comes from the X-Tenant-ID header
// (or Origin domain) resolved by TenantFilter
public record RegisterCompanyDTO(
        String company_name,
        String username,
        String password
) {}
