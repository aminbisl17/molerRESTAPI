package com.example.moler.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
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

    /** One legal rate row from dbo.tatimet. */
    public record NormaLigjore(
            String lloji,
            BigDecimal perqindja,
            BigDecimal kufiriPoshtem,
            BigDecimal kufiriSiperm
    ) {}

    /**
     * All legal rates valid on the date, TAP brackets lowest first. Runs on the
     * app's own login (not the tenant user), so it works even for a tenant
     * whose DB user has no SELECT on dbo.tatimet.
     */
    public List<NormaLigjore> normatLigjore(LocalDate data) {
        Date d = Date.valueOf(data);
        return jdbcTemplate.query(
                """
                SELECT lloji, perqindja, kufiri_poshtem, kufiri_siperm
                FROM dbo.tatimet
                WHERE data_fillimit <= ?
                  AND (data_mbarimit IS NULL OR data_mbarimit >= ?)
                ORDER BY lloji, CASE WHEN kufiri_poshtem IS NULL THEN 0 ELSE 1 END, kufiri_poshtem
                """,
                (rs, n) -> new NormaLigjore(
                        rs.getString("lloji"),
                        rs.getBigDecimal("perqindja"),
                        rs.getBigDecimal("kufiri_poshtem"),
                        rs.getBigDecimal("kufiri_siperm")
                ),
                d, d
        );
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
