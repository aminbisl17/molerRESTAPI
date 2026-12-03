package com.example.moler.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

/**
 * The company's own tax rates (dbo.companyauth.*_perqindja).
 * A null rate means the company uses the legal rate from dbo.tatimet.
 */
@Repository
public class NormatEKompaniseRepository {

    public record NormatEKompanise(
            BigDecimal tvsh,
            BigDecimal pensioniPuntori,
            BigDecimal pensioniPunedhenesi
    ) {
        public static final NormatEKompanise ASNJE = new NormatEKompanise(null, null, null);
    }

    private final JdbcTemplate jdbcTemplate;

    public NormatEKompaniseRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Rates of the company that owns the tenant; ASNJE if none (or no company row). */
    public NormatEKompanise perTenant(Long tenantId) {
        if (tenantId == null) {
            return NormatEKompanise.ASNJE;
        }
        return first(jdbcTemplate.query(
                SELECT + "WHERE TenantId = ?",
                (rs, n) -> map(rs),
                tenantId
        ));
    }

    /** Rates of a company account by its companyauth id. */
    public NormatEKompanise perKompani(Long companyId) {
        return first(jdbcTemplate.query(
                SELECT + "WHERE Id = ?",
                (rs, n) -> map(rs),
                companyId
        ));
    }

    private static final String SELECT = """
            SELECT tvsh_perqindja, pensioni_puntori_perqindja, pensioni_punedhenesi_perqindja
            FROM dbo.companyauth
            """;

    private static NormatEKompanise map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new NormatEKompanise(
                rs.getBigDecimal("tvsh_perqindja"),
                rs.getBigDecimal("pensioni_puntori_perqindja"),
                rs.getBigDecimal("pensioni_punedhenesi_perqindja")
        );
    }

    private static NormatEKompanise first(List<NormatEKompanise> rows) {
        return rows.isEmpty() ? NormatEKompanise.ASNJE : rows.get(0);
    }
}
