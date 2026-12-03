package com.example.moler.service;

import com.example.moler.dto.CompanyDTO.ChangeCompanyPasswordRequest;
import com.example.moler.dto.CompanyDTO.CompanyResponse;
import com.example.moler.dto.CompanyDTO.KllapaTap;
import com.example.moler.dto.CompanyDTO.TatimetEKompanise;
import com.example.moler.dto.CompanyDTO.UpdateCompanyRequest;
import com.example.moler.exception.ResourceNotFoundException;
import com.example.moler.model.Tatim;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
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
                            rs.getBoolean("payroll_enabled"),
                            null
                    );
                },
                companyId
        );

        if (rows.isEmpty()) {
            throw new ResourceNotFoundException("Kompania nuk ekziston.");
        }

        CompanyResponse c = rows.get(0);

        return new CompanyResponse(
                c.id(), c.companyName(), c.username(), c.createdAt(),
                c.tvshEnabled(), c.payrollEnabled(),
                tatimetLigjore(LocalDate.now())
        );
    }

    /** Updates only the fields that are sent; returns the company after the update. */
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

    /**
     * Legal rates from dbo.tatimet valid on the date (read-only for companies).
     * JDBC on the app login, not the tenant connection, so it does not depend
     * on the tenant user's GRANT SELECT ON dbo.tatimet.
     */
    private TatimetEKompanise tatimetLigjore(LocalDate data) {

        Date d = Date.valueOf(data);
        List<Tatim> normat = jdbcTemplate.query(
                """
                SELECT lloji, perqindja, kufiri_poshtem, kufiri_siperm
                FROM dbo.tatimet
                WHERE data_fillimit <= ?
                  AND (data_mbarimit IS NULL OR data_mbarimit >= ?)
                ORDER BY lloji, CASE WHEN kufiri_poshtem IS NULL THEN 0 ELSE 1 END, kufiri_poshtem
                """,
                (rs, n) -> {
                    Tatim t = new Tatim();
                    t.setLloji(rs.getString("lloji"));
                    t.setPerqindja(rs.getBigDecimal("perqindja"));
                    t.setKufiriPoshtem(rs.getBigDecimal("kufiri_poshtem"));
                    t.setKufiriSiperm(rs.getBigDecimal("kufiri_siperm"));
                    return t;
                },
                d, d
        );

        List<KllapaTap> tap = normat.stream()
                .filter(t -> Tatim.TAP.equals(t.getLloji()))
                .map(t -> new KllapaTap(t.getKufiriPoshtem(), t.getKufiriSiperm(), t.getPerqindja()))
                .toList();

        return new TatimetEKompanise(
                normaFikse(normat, Tatim.TVSH),
                normaFikse(normat, Tatim.PENSIONI_PUNTORI),
                normaFikse(normat, Tatim.PENSIONI_PUNEDHENESI),
                tap
        );
    }

    private static BigDecimal normaFikse(List<Tatim> normat, String lloji) {
        return normat.stream()
                .filter(t -> lloji.equals(t.getLloji()))
                .map(Tatim::getPerqindja)
                .findFirst()
                .orElse(null);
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
