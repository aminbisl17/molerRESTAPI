package com.example.moler.service;

import com.example.moler.dto.CompanyDTO.ChangeCompanyPasswordRequest;
import com.example.moler.dto.CompanyDTO.CompanyResponse;
import com.example.moler.dto.CompanyDTO.UpdateCompanyRequest;
import com.example.moler.exception.ResourceNotFoundException;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * The company account (dbo.companyauth) of the logged-in company token.
 * JDBC only, like the rest of the dbo company tables.
 */
@Service
public class CompanyService {

    private final JdbcTemplate jdbcTemplate;
    private final BCryptPasswordEncoder passwordEncoder;

    public CompanyService(
            JdbcTemplate jdbcTemplate,
            BCryptPasswordEncoder passwordEncoder
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
    }

    public CompanyResponse getCompany(Long companyId) {

        List<CompanyResponse> rows = jdbcTemplate.query(
                """
                SELECT Id, company_name, Username, CreatedAt,
                       tvsh_enabled, payroll_enabled
                FROM dbo.companyauth
                WHERE Id = ?
                """,
                (rs, rowNum) -> {
                    Timestamp createdAt = rs.getTimestamp("CreatedAt");
                    return new CompanyResponse(
                            rs.getLong("Id"),
                            rs.getString("company_name"),
                            rs.getString("Username"),
                            createdAt == null ? null : createdAt.toLocalDateTime(),
                            rs.getBoolean("tvsh_enabled"),
                            rs.getBoolean("payroll_enabled")
                    );
                },
                companyId
        );

        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Kompania nuk ekziston.");
        }

        return rows.get(0);
    }

    /** Updates only the flags that are sent; returns the company after the update. */
    public CompanyResponse updateCompany(Long companyId, UpdateCompanyRequest request) {

        List<String> sets = new ArrayList<>();
        List<Object> params = new ArrayList<>();

        if (request != null && request.tvshEnabled() != null) {
            sets.add("tvsh_enabled = ?");
            params.add(request.tvshEnabled());
        }

        if (request != null && request.payrollEnabled() != null) {
            sets.add("payroll_enabled = ?");
            params.add(request.payrollEnabled());
        }

        if (sets.isEmpty()) {
            throw new IllegalArgumentException(
                    "Dergo te pakten nje fushe: tvshEnabled ose payrollEnabled."
            );
        }

        params.add(companyId);

        int updated = jdbcTemplate.update(
                "UPDATE dbo.companyauth SET " + String.join(", ", sets) + " WHERE Id = ?",
                params.toArray()
        );

        if (updated == 0) {
            throw new ResourceNotFoundException("Kompania nuk ekziston.");
        }

        return getCompany(companyId);
    }

    public void changePassword(Long companyId, ChangeCompanyPasswordRequest request) {

        if (request == null
                || request.currentPassword() == null || request.currentPassword().isBlank()
                || request.newPassword() == null || request.newPassword().isBlank()) {
            throw new IllegalArgumentException(
                    "Fjalekalimi aktual dhe fjalekalimi i ri jane te detyrueshem."
            );
        }

        if (request.newPassword().length() < 8) {
            throw new IllegalArgumentException(
                    "Fjalekalimi i ri duhet te kete te pakten 8 karaktere."
            );
        }

        List<String> hashes = jdbcTemplate.queryForList(
                "SELECT Password FROM dbo.companyauth WHERE Id = ?",
                String.class,
                companyId
        );

        if (hashes.isEmpty()) {
            throw new ResourceNotFoundException("Kompania nuk ekziston.");
        }

        if (!passwordEncoder.matches(request.currentPassword(), hashes.get(0))) {
            throw new IllegalArgumentException("Fjalekalimi aktual eshte i gabuar.");
        }

        jdbcTemplate.update(
                "UPDATE dbo.companyauth SET Password = ? WHERE Id = ?",
                passwordEncoder.encode(request.newPassword()),
                companyId
        );
    }
}
