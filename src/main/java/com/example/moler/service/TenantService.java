
package com.example.moler.service;

import java.security.SecureRandom;
import java.sql.*;
import java.util.*;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import com.example.moler.dto.TenantInfo;

@Service
public class TenantService {

    private static final Pattern SCHEMA_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_]{0,49}$");

    private static final Set<String> RESERVED_SCHEMAS =
            Set.of("dbo", "sys", "guest", "information_schema");

    private static final Pattern GO_LINE =
            Pattern.compile("(?im)^[ \\t]*GO[ \\t]*\\r?$");

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;

    public TenantService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public record RegisteredTenant(
            TenantInfo tenant,
            String dbUser,
            String dbPassword
    ) {}

    // --------------------------------------------------
    // REGISTER TENANT
    // --------------------------------------------------

    // tenant_key is generated here, never supplied by the caller
    public RegisteredTenant registerTenant(
            String name,
            String schemaName,
            String domain) {

        validate(name, schemaName);

        String tenantKey = generateTenantKey();

        checkNotTaken(tenantKey, schemaName, domain);

        String dbUser = schemaName + "_user";
        String password = generatePassword();

        List<String> batches = new ArrayList<>();

        batches.addAll(loadBatches(
                "db/TenantProvision.sql",
                schemaName,
                password
        ));

        batches.addAll(loadBatches(
                "db/TenantTemplate.sql",
                schemaName,
                password
        ));

        DataSource dataSource = jdbcTemplate.getDataSource();

        if (dataSource == null) {
            throw new IllegalStateException("DataSource is unavailable");
        }

        try (Connection con = dataSource.getConnection()) {

            boolean previousAutoCommit = con.getAutoCommit();
            con.setAutoCommit(false);

            try {

                try (Statement statement = con.createStatement()) {
                    for (String batch : batches) {
                        statement.execute(batch);
                    }
                }

                long id = insertTenantRow(
                        con,
                        name,
                        tenantKey,
                        schemaName,
                        domain
                );

                con.commit();

                return new RegisteredTenant(
                      new TenantInfo(
        id,
        tenantKey,
        schemaName,
        name,
        true,
        domain,
        false, // a new tenant has no company account yet: tax flags off
        false
),
                        dbUser,
                        password
                );

            } catch (SQLException | RuntimeException e) {

                con.rollback();

                throw new IllegalStateException(
                        "Failed to register tenant: " + e.getMessage(),
                        e
                );

            } finally {
                con.setAutoCommit(previousAutoCommit);
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Database error while registering tenant",
                    e
            );
        }
    }

    // --------------------------------------------------
    // VALIDATION
    // --------------------------------------------------

    private void validate(
            String name,
            String schemaName) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Tenant name is required"
            );
        }

        if (schemaName == null ||
                !SCHEMA_PATTERN.matcher(schemaName).matches()) {

            throw new IllegalArgumentException(
                    "Invalid schema name"
            );
        }

        if (RESERVED_SCHEMAS.contains(schemaName)
                || schemaName.startsWith("db_")) {

            throw new IllegalArgumentException(
                    "Reserved schema name"
            );
        }
    }

    // --------------------------------------------------
    // CHECK EXISTING TENANTS
    // --------------------------------------------------

    private void checkNotTaken(
            String tenantKey,
            String schemaName,
            String domain) {

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM dbo.tenants
                WHERE tenant_key = ?
                   OR schema_name = ?
                   OR (? IS NOT NULL AND domain = ?)
                """,
                Integer.class,
                tenantKey,
                schemaName,
                domain,
                domain
        );

        if (count != null && count > 0) {
            throw new IllegalArgumentException(
                    "Tenant key, schema or domain already exists"
            );
        }

        Integer schemaExists = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM sys.schemas
                WHERE name = ?
                """,
                Integer.class,
                schemaName
        );

        if (schemaExists != null && schemaExists > 0) {
            throw new IllegalArgumentException(
                    "Schema already exists"
            );
        }

        Integer userExists = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM sys.database_principals
                WHERE name = ?
                """,
                Integer.class,
                schemaName + "_user"
        );

        if (userExists != null && userExists > 0) {
            throw new IllegalArgumentException(
                    "Database user already exists"
            );
        }
    }

    // --------------------------------------------------
    // GENERATE TENANT KEY
    // --------------------------------------------------

    private static final String TENANT_KEY_ALPHABET =
            "abcdefghijklmnopqrstuvwxyz0123456789";

    // "t" + 15 random characters (~77 bits): unguessable, lowercase,
    // safe in headers and URLs, e.g. "tq3k9x0m2c7vb1az"
    private static final int TENANT_KEY_RANDOM_LENGTH = 15;

    private static final int TENANT_KEY_ATTEMPTS = 5;

    /**
     * Random tenant key not used by any tenant yet. The UNIQUE constraint on
     * dbo.tenants.tenant_key still guards against a concurrent insert.
     */
    private String generateTenantKey() {

        for (int attempt = 0; attempt < TENANT_KEY_ATTEMPTS; attempt++) {

            StringBuilder key = new StringBuilder("t");

            for (int i = 0; i < TENANT_KEY_RANDOM_LENGTH; i++) {
                key.append(TENANT_KEY_ALPHABET.charAt(
                        RANDOM.nextInt(TENANT_KEY_ALPHABET.length())
                ));
            }

            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM dbo.tenants WHERE tenant_key = ?",
                    Integer.class,
                    key.toString()
            );

            if (count == null || count == 0) {
                return key.toString();
            }
        }

        throw new IllegalStateException("Could not generate a unique tenant key");
    }

    // --------------------------------------------------
    // INSERT CENTRAL TENANT RECORD
    // --------------------------------------------------

    private long insertTenantRow(
            Connection con,
            String name,
            String tenantKey,
            String schemaName,
            String domain) throws SQLException {

        String sql = """
                INSERT INTO dbo.tenants
                    (schema_name, name, tenant_key, domain)
                OUTPUT INSERTED.id
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, schemaName);
            ps.setString(2, name);
            ps.setString(3, tenantKey);
            ps.setString(4, domain);

            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    // --------------------------------------------------
    // LOAD SQL SCRIPTS
    // --------------------------------------------------

    private List<String> loadBatches(
            String location,
            String schemaName,
            String password) {

        String script;

        try {
            ClassPathResource resource =
                    new ClassPathResource(location);

            try (var input = resource.getInputStream()) {
                script = new String(
                        input.readAllBytes(),
                        java.nio.charset.StandardCharsets.UTF_8
                );
            }

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Cannot read SQL file: " + location,
                    e
            );
        }

        script = script.replace("\uFEFF", "")
                .replace("{{SCHEMA}}", schemaName)
                .replace("{{PASSWORD}}", password);

        List<String> batches = new ArrayList<>();

        for (String part : GO_LINE.split(script)) {

            String batch = part.trim();

            if (!batch.isEmpty()) {
                batches.add(batch);
            }
        }

        return batches;
    }

    // --------------------------------------------------
    // GENERATE DATABASE PASSWORD
    // --------------------------------------------------

    private String generatePassword() {

        String upper = "ABCDEFGHJKLMNPQRSTUVWXYZ";
        String lower = "abcdefghijkmnpqrstuvwxyz";
        String digits = "23456789";
        String symbols = "!#$%*-_=+";

        String all = upper + lower + digits + symbols;

        List<Character> chars = new ArrayList<>();

        chars.add(upper.charAt(RANDOM.nextInt(upper.length())));
        chars.add(lower.charAt(RANDOM.nextInt(lower.length())));
        chars.add(digits.charAt(RANDOM.nextInt(digits.length())));
        chars.add(symbols.charAt(RANDOM.nextInt(symbols.length())));

        while (chars.size() < 24) {
            chars.add(all.charAt(RANDOM.nextInt(all.length())));
        }

        Collections.shuffle(chars, RANDOM);

        StringBuilder password = new StringBuilder();

        chars.forEach(password::append);

        return password.toString();
    }

    // --------------------------------------------------
    // FIND TENANT BY KEY
    // --------------------------------------------------
// Tenant row plus the company tax flags. LEFT JOIN: a tenant without a
// company account still resolves, with both flags off.
// UQ_companyauth_tenant guarantees at most one company row per tenant.
private static final String TENANT_SELECT = """
        SELECT t.id, t.tenant_key, t.schema_name, t.name, t.is_active, t.domain,
               ISNULL(c.tvsh_enabled, 0)    AS tvsh_enabled,
               ISNULL(c.payroll_enabled, 0) AS payroll_enabled
        FROM dbo.tenants t
        LEFT JOIN dbo.companyauth c ON c.TenantId = t.id
        """;

private static final RowMapper<TenantInfo> TENANT_MAPPER =
        (rs, rowNum) -> new TenantInfo(
                rs.getLong("id"),
                rs.getString("tenant_key"),
                rs.getString("schema_name"),
                rs.getString("name"),
                rs.getBoolean("is_active"),
                rs.getString("domain"),
                rs.getBoolean("tvsh_enabled"),
                rs.getBoolean("payroll_enabled")
        );

public TenantInfo findByKey(String tenantKey) {

    return jdbcTemplate.queryForObject(
            TENANT_SELECT + "WHERE t.tenant_key = ?",
            TENANT_MAPPER,
            tenantKey
    );
}
    // --------------------------------------------------
    // FIND TENANT BY DOMAIN
    // --------------------------------------------------

  public TenantInfo findByDomain(String domain) {

    return jdbcTemplate.queryForObject(
            TENANT_SELECT + "WHERE t.domain = ?",
            TENANT_MAPPER,
            domain
    );
}
    // --------------------------------------------------
    // DELETE TENANT (whole schema)
    // --------------------------------------------------

    public record DeletedTenant(
            String tenantKey,
            String schemaName,
            int droppedObjects
    ) {}

    /**
     * Permanently deletes a tenant: every object in its schema, the schema,
     * its database user (<schema>_user) and its rows in dbo.tenants,
     * dbo.companyauth and dbo.companyauth_codes. Cannot be undone.
     *
     * Only schemas registered in dbo.tenants can be deleted, and the caller
     * must repeat the schema name as confirmation. Everything runs in one
     * transaction: if any step fails, nothing is deleted.
     *
     * Not exposed by any endpoint. A server login with the same name (if the
     * provisioning script created one) is not removed.
     */
    public DeletedTenant deleteTenant(
            String tenantKey,
            String confirmSchemaName) {

        if (tenantKey == null || tenantKey.isBlank()) {
            throw new IllegalArgumentException("Tenant key is required");
        }

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                SELECT id, schema_name
                FROM dbo.tenants
                WHERE tenant_key = ?
                """,
                tenantKey.trim()
        );

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Tenant not found");
        }

        long tenantId = ((Number) rows.get(0).get("id")).longValue();
        String schemaName = (String) rows.get(0).get("schema_name");

        if (!schemaName.equals(confirmSchemaName)) {
            throw new IllegalArgumentException(
                    "Confirmation does not match the tenant's schema name"
            );
        }

        // Never touch system or shared schemas, whatever dbo.tenants says
        if (!SCHEMA_PATTERN.matcher(schemaName).matches()
                || RESERVED_SCHEMAS.contains(schemaName)
                || schemaName.startsWith("db_")) {

            throw new IllegalStateException(
                    "Refusing to drop protected schema: " + schemaName
            );
        }

        DataSource dataSource = jdbcTemplate.getDataSource();

        if (dataSource == null) {
            throw new IllegalStateException("DataSource is unavailable");
        }

        // Plain connection (not EXECUTE AS a tenant user), like registerTenant
        try (Connection con = dataSource.getConnection()) {

            boolean previousAutoCommit = con.getAutoCommit();
            con.setAutoCommit(false);

            try {

                List<String> statements = buildDropStatements(con, schemaName);

                try (Statement statement = con.createStatement()) {

                    for (String sql : statements) {
                        statement.execute(sql);
                    }

                    statement.execute(
                            "DROP SCHEMA IF EXISTS " + quoteName(schemaName)
                    );

                    statement.execute(
                            "DROP USER IF EXISTS " + quoteName(schemaName + "_user")
                    );
                }

                try (PreparedStatement ps = con.prepareStatement(
                        """
                        DELETE c
                        FROM dbo.companyauth_codes c
                        INNER JOIN dbo.companyauth a ON a.Id = c.CompanyAuthId
                        WHERE a.TenantId = ?
                        """)) {
                    ps.setLong(1, tenantId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM dbo.companyauth WHERE TenantId = ?")) {
                    ps.setLong(1, tenantId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = con.prepareStatement(
                        "DELETE FROM dbo.tenants WHERE id = ?")) {
                    ps.setLong(1, tenantId);
                    ps.executeUpdate();
                }

                con.commit();

                return new DeletedTenant(
                        tenantKey.trim(),
                        schemaName,
                        statements.size()
                );

            } catch (SQLException | RuntimeException e) {

                con.rollback();

                throw new IllegalStateException(
                        "Failed to delete tenant: " + e.getMessage(),
                        e
                );

            } finally {
                con.setAutoCommit(previousAutoCommit);
            }

        } catch (SQLException e) {

            throw new IllegalStateException(
                    "Database error while deleting tenant",
                    e
            );
        }
    }

    /**
     * DROP statements for every object in the schema, in an order that
     * respects dependencies: foreign keys, temporal versioning, views and
     * procedures, tables (their triggers go with them), then functions,
     * synonyms, sequences and user-defined types.
     * Names are quoted by SQL Server (QUOTENAME).
     */
    private List<String> buildDropStatements(
            Connection con,
            String schemaName) throws SQLException {

        // Another schema pointing into this one would lose its foreign key:
        // stop instead of changing another tenant's tables
        try (PreparedStatement ps = con.prepareStatement(
                """
                SELECT COUNT(*)
                FROM sys.foreign_keys fk
                WHERE SCHEMA_NAME(OBJECTPROPERTY(fk.referenced_object_id, 'SchemaId')) = ?
                  AND SCHEMA_NAME(OBJECTPROPERTY(fk.parent_object_id, 'SchemaId')) <> ?
                """)) {
            ps.setString(1, schemaName);
            ps.setString(2, schemaName);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) {
                    throw new IllegalStateException(
                            "Tables in other schemas reference " + schemaName
                                    + "; remove those foreign keys first"
                    );
                }
            }
        }

        List<String> statements = new ArrayList<>();

        // 1. Foreign keys of the schema's tables
        statements.addAll(queryStatements(con, schemaName,
                """
                SELECT 'ALTER TABLE ' + QUOTENAME(s.name) + '.' + QUOTENAME(t.name)
                     + ' DROP CONSTRAINT ' + QUOTENAME(fk.name)
                FROM sys.foreign_keys fk
                JOIN sys.tables t ON t.object_id = fk.parent_object_id
                JOIN sys.schemas s ON s.schema_id = t.schema_id
                WHERE s.name = ?
                """));

        // 2. Turn off system versioning so temporal tables can be dropped
        statements.addAll(queryStatements(con, schemaName,
                """
                SELECT 'ALTER TABLE ' + QUOTENAME(s.name) + '.' + QUOTENAME(t.name)
                     + ' SET (SYSTEM_VERSIONING = OFF)'
                FROM sys.tables t
                JOIN sys.schemas s ON s.schema_id = t.schema_id
                WHERE s.name = ? AND t.temporal_type = 2
                """));

        // 3. Views, procedures, tables, functions, synonyms, sequences
        statements.addAll(queryStatements(con, schemaName,
                """
                SELECT 'DROP '
                     + CASE o.type
                           WHEN 'V'  THEN 'VIEW'
                           WHEN 'P'  THEN 'PROCEDURE'
                           WHEN 'PC' THEN 'PROCEDURE'
                           WHEN 'U'  THEN 'TABLE'
                           WHEN 'SN' THEN 'SYNONYM'
                           WHEN 'SO' THEN 'SEQUENCE'
                           ELSE 'FUNCTION'
                       END
                     + ' ' + QUOTENAME(s.name) + '.' + QUOTENAME(o.name)
                FROM sys.objects o
                JOIN sys.schemas s ON s.schema_id = o.schema_id
                WHERE s.name = ?
                  AND o.is_ms_shipped = 0
                  AND o.type IN ('V', 'P', 'PC', 'U', 'FN', 'IF', 'TF', 'FS', 'FT', 'SN', 'SO')
                ORDER BY
                    CASE o.type
                        WHEN 'V'  THEN 1
                        WHEN 'P'  THEN 2
                        WHEN 'PC' THEN 2
                        WHEN 'U'  THEN 3
                        WHEN 'SN' THEN 5
                        WHEN 'SO' THEN 6
                        ELSE 4
                    END,
                    o.object_id DESC
                """));

        // 4. User-defined types (including table types)
        statements.addAll(queryStatements(con, schemaName,
                """
                SELECT 'DROP TYPE ' + QUOTENAME(s.name) + '.' + QUOTENAME(t.name)
                FROM sys.types t
                JOIN sys.schemas s ON s.schema_id = t.schema_id
                WHERE s.name = ? AND t.is_user_defined = 1
                """));

        return statements;
    }

    private List<String> queryStatements(
            Connection con,
            String schemaName,
            String sql) throws SQLException {

        List<String> statements = new ArrayList<>();

        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, schemaName);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    statements.add(rs.getString(1));
                }
            }
        }

        return statements;
    }

    // [name] with ] escaped, for identifiers built in Java
    private static String quoteName(String name) {
        return "[" + name.replace("]", "]]") + "]";
    }

    // --------------------------------------------------
    // GET SCHEMA NAME
    // --------------------------------------------------

    public String getSchemaName(String tenantKey) {

        try {
            return jdbcTemplate.queryForObject(
                    """
                    SELECT schema_name
                    FROM dbo.tenants
                    WHERE tenant_key = ?
                    AND is_active = 1
                    """,
                    String.class,
                    tenantKey
            );

        } catch (Exception e) {
            return null;
        }
    }
}
