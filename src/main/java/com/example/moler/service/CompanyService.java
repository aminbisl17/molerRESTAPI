package com.example.moler.service;

import com.example.moler.dto.CompanyDTO.ChangeCompanyPasswordRequest;
import com.example.moler.dto.CompanyDTO.CompanyResponse;
import com.example.moler.dto.CompanyDTO.UpdateCompanyRequest;
import com.example.moler.exception.ResourceNotFoundException;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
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
    private final TatimService tatimService;

    private static final BigDecimal NJEQIND = new BigDecimal("100");

    public CompanyService(
            JdbcTemplate jdbcTemplate,
            BCryptPasswordEncoder passwordEncoder,
            TatimService tatimService
    ) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.tatimService = tatimService;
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
                tatimService.normatEKompanise(companyId, LocalDate.now())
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

        boolean rivendos = request != null && Boolean.TRUE.equals(request.rivendosNormat());

        norma(sets, params, "tvsh_perqindja",
                request == null ? null : request.tvshPerqindja(), "tvshPerqindja", rivendos);
        norma(sets, params, "pensioni_puntori_perqindja",
                request == null ? null : request.pensioniPuntoriPerqindja(), "pensioniPuntoriPerqindja", rivendos);
        norma(sets, params, "pensioni_punedhenesi_perqindja",
                request == null ? null : request.pensioniPunedhenesiPerqindja(), "pensioniPunedhenesiPerqindja", rivendos);

        if (sets.isEmpty()) {
            throw new IllegalArgumentException(
                    "Dergo te pakten nje fushe: tvshEnabled, payrollEnabled, tvshPerqindja, "
                            + "pensioniPuntoriPerqindja, pensioniPunedhenesiPerqindja ose rivendosNormat."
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

    // Sent rate -> set it; not sent + rivendos -> back to the legal rate (NULL); else unchanged
    private static void norma(List<String> sets, List<Object> params, String kolona,
                              BigDecimal vlera, String fusha, boolean rivendos) {

        if (vlera == null) {
            if (rivendos) {
                sets.add(kolona + " = NULL");
            }
            return;
        }

        if (vlera.signum() < 0 || vlera.compareTo(NJEQIND) > 0) {
            throw new IllegalArgumentException(fusha + " duhet te jete nga 0 deri ne 100.");
        }

        if (vlera.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException(fusha + " mund te kete te shumten 2 decimale.");
        }

        sets.add(kolona + " = ?");
        params.add(vlera);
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
