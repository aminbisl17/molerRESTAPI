package com.example.moler.publik;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * dbo.oferta_linket (token -> tenant, offer), read/written with the app login.
 *
 * The DataSource is wrapped on purpose: inside a JPA transaction a plain
 * JdbcTemplate would reuse the transaction's connection, which runs as the
 * tenant user (EXECUTE AS) and has no access to dbo.oferta_linket. The wrapper
 * always takes its own pool connection, which commits right away.
 */
@Component
public class OfertaLinkuRegjistri {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private final JdbcTemplate jdbc;

    public OfertaLinkuRegjistri(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(new DelegatingDataSource(dataSource));
    }

    /** 32 random bytes, base64url without padding (43 characters). Never derived from the id. */
    public static String tokenIRi() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public void shto(String token, long tenantId, long ofertaId) {
        jdbc.update(
                "INSERT INTO dbo.oferta_linket (token, tenant_id, oferta_id) VALUES (?, ?, ?)",
                token, tenantId, ofertaId);
    }

    /** Adds the row if it is missing (repairs a link created before a failure). */
    public void sigurohu(String token, long tenantId, long ofertaId) {
        jdbc.update("""
                IF NOT EXISTS (SELECT 1 FROM dbo.oferta_linket WHERE token = ?)
                    INSERT INTO dbo.oferta_linket (token, tenant_id, oferta_id) VALUES (?, ?, ?)
                """,
                token, token, tenantId, ofertaId);
    }

    public void fshi(String token) {
        jdbc.update("DELETE FROM dbo.oferta_linket WHERE token = ?", token);
    }

    public void fshiPerOferten(long tenantId, long ofertaId) {
        jdbc.update(
                "DELETE FROM dbo.oferta_linket WHERE tenant_id = ? AND oferta_id = ?",
                tenantId, ofertaId);
    }
}
