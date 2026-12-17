package com.example.moler.service;

import java.security.SecureRandom;
import java.sql.*;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;

import com.example.moler.dto.TenantInfo;

@Service
public class TenantService {

    private static final Logger log = LoggerFactory.getLogger(TenantService.class);

    private static final Pattern SCHEMA_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_]{0,49}$");

    private static final Set<String> RESERVED_SCHEMAS =
            Set.of("dbo", "sys", "guest", "information_schema");

    private static final Pattern GO_LINE =
            Pattern.compile("(?im)^[ \\t]*GO[ \\t]*\\r?$");

    // ;database=x or ;databaseName=x in a JDBC SQL Server URL
    private static final Pattern URL_DATABASE =
            Pattern.compile("(?i)(;\\s*(?:database|databaseName)\\s*=)[^;]*");

    private static final SecureRandom RANDOM = new SecureRandom();

    private final JdbcTemplate jdbcTemplate;
    private final String datasourceUrl;
    private final String datasourceUsername;
    private final String datasourcePassword;

    public TenantService(
            JdbcTemplate jdbcTemplate,
            @Value("${spring.datasource.url}") String datasourceUrl,
            @Value("${spring.datasource.username:}") String datasourceUsername,
            @Value("${spring.datasource.password:}") String datasourcePassword) {

        this.jdbcTemplate = jdbcTemplate;
        this.datasourceUrl = datasourceUrl;
        this.datasourceUsername = datasourceUsername;
        this.datasourcePassword = datasourcePassword;
    }

    public record RegisteredCompany(
            TenantInfo tenant,
            long companyId,
            String dbLogin
    ) {}

    // --------------------------------------------------
    // REGISTER COMPANY (= new tenant)
    // --------------------------------------------------

    /**
     * Creates a whole new tenant for a company:
     *   1. server login <schema>_user in master (Azure SQL only allows
     *      CREATE LOGIN there, outside a transaction),
     *   2. in one transaction on the app database: schema, database user for
     *      that login, permissions (db/TenantProvision.sql), all tenant tables
     *      and triggers (db/TenantTemplate.sql), the dbo.tenants row and the
     *      dbo.companyauth row.
     * If step 2 fails it is rolled back and the login is dropped again.
     *
     * tenant_key and schema name are generated here. The login password is
     * random and not stored or returned: the app never logs in as this login
     * (it uses EXECUTE AS USER); a DBA can reset it with ALTER LOGIN.
     *
     * @param passwordHash BCrypt hash of the company account password
     */
    public RegisteredCompany registerCompany(
            String companyName,
            String companyUsername,
            String passwordHash) {

        if (companyName == null || companyName.isBlank()) {
            throw new IllegalArgumentException("Company name is required");
        }

        String name = companyName.trim();
        String tenantKey = generateTenantKey();
        String schemaName = generateSchemaName(name);
        String dbLogin = schemaName + "_user";

        validateSchema(schemaName);
        checkNotTaken(tenantKey, schemaName, null);

        List<String> batches = new ArrayList<>();
        batches.addAll(loadBatches("db/TenantProvision.sql", schemaName));
        batches.addAll(loadBatches("db/TenantTemplate.sql", schemaName));
        // Migrations newer than the last template export (idempotent)
        batches.addAll(loadBatches("db/TenantPatches.sql", schemaName));

        DataSource dataSource = jdbcTemplate.getDataSource();

        if (dataSource == null) {
            throw new IllegalStateException("DataSource is unavailable");
        }

        createLogin(dbLogin, generatePassword());

        try (Connection con = dataSource.getConnection()) {

            boolean previousAutoCommit = con.getAutoCommit();
            con.setAutoCommit(false);

            try {

                try (Statement statement = con.createStatement()) {
                    for (String batch : batches) {
                        statement.execute(batch);
                    }
                }

                long tenantId = insertTenantRow(con, name, tenantKey, schemaName, null);

                long companyId = insertCompanyRow(
                        con, tenantId, name, companyUsername, passwordHash
                );

                con.commit();

                return new RegisteredCompany(
                        new TenantInfo(
                                tenantId,
                                tenantKey,
                                schemaName,
                                name,
                                true,
                                null,
                                false, // tax flags start off
                                false
                        ),
                        companyId,
                        dbLogin
                );

            } catch (SQLException | RuntimeException e) {

                con.rollback();
                throw e;

            } finally {
                con.setAutoCommit(previousAutoCommit);
            }

        } catch (SQLException | RuntimeException e) {

            dropLoginQuietly(dbLogin);

            if (e instanceof IllegalArgumentException iae) {
                throw iae;
            }

            throw new IllegalStateException(
                    "Failed to register company: " + e.getMessage(),
                    e
            );
        }
    }

    // --------------------------------------------------
    // VALIDATION
    // --------------------------------------------------

    private void validateSchema(String schemaName) {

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

        if (schemaTaken(schemaName)) {
            throw new IllegalArgumentException(
                    "Schema or database user already exists"
            );
        }
    }

    // schema, database user or server login with this name already exists
    private boolean schemaTaken(String schemaName) {

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT (SELECT COUNT(*) FROM sys.schemas WHERE name = ?)
                     + (SELECT COUNT(*) FROM sys.database_principals WHERE name = ?)
                """,
                Integer.class,
                schemaName,
                schemaName + "_user"
        );

        return (count != null && count > 0) || loginExists(schemaName + "_user");
    }

    // --------------------------------------------------
    // SERVER LOGIN (master database)
    // --------------------------------------------------

    /**
     * Connection to the master database of the same server, with the app's
     * own credentials. On Azure SQL that login must be the server admin or a
     * member of the loginmanager role in master.
     */
    private Connection openMaster() throws SQLException {

        Matcher m = URL_DATABASE.matcher(datasourceUrl);

        String masterUrl = m.find()
                ? m.replaceAll("$1master")
                : datasourceUrl + (datasourceUrl.endsWith(";") ? "" : ";") + "databaseName=master";

        Properties props = new Properties();

        if (datasourceUsername != null && !datasourceUsername.isBlank()) {
            props.setProperty("user", datasourceUsername);
        }

        if (datasourcePassword != null && !datasourcePassword.isBlank()) {
            props.setProperty("password", datasourcePassword);
        }

        return DriverManager.getConnection(masterUrl, props);
    }

    private boolean loginExists(String login) {

        try (Connection con = openMaster();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT COUNT(*) FROM sys.sql_logins WHERE name = ?")) {

            ps.setString(1, login);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Cannot reach the master database: " + e.getMessage(), e
            );
        }
    }

    // Name comes from validateSchema, password from generatePassword (no quotes)
    private void createLogin(String login, String password) {

        try (Connection con = openMaster();
             Statement statement = con.createStatement()) {

            statement.execute(
                    "CREATE LOGIN " + quoteName(login)
                            + " WITH PASSWORD = '" + password + "'"
            );

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Failed to create database login: " + e.getMessage(), e
            );
        }
    }

    private boolean dropLoginQuietly(String login) {

        try (Connection con = openMaster();
             Statement statement = con.createStatement()) {

            statement.execute(
                    "IF EXISTS (SELECT 1 FROM sys.sql_logins WHERE name = N'"
                            + login.replace("'", "''") + "') DROP LOGIN " + quoteName(login)
            );

            return true;

        } catch (SQLException e) {
            log.warn("Could not drop login {}: {}", login, e.getMessage());
            return false;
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

    private static String randomChars(int length) {

        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < length; i++) {
            sb.append(TENANT_KEY_ALPHABET.charAt(
                    RANDOM.nextInt(TENANT_KEY_ALPHABET.length())
            ));
        }

        return sb.toString();
    }

    /**
     * Random tenant key not used by any tenant yet. The UNIQUE constraint on
     * dbo.tenants.tenant_key still guards against a concurrent insert.
     */
    private String generateTenantKey() {

        for (int attempt = 0; attempt < TENANT_KEY_ATTEMPTS; attempt++) {

            String key = "t" + randomChars(TENANT_KEY_RANDOM_LENGTH);

            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM dbo.tenants WHERE tenant_key = ?",
                    Integer.class,
                    key
            );

            if (count == null || count == 0) {
                return key;
            }
        }

        throw new IllegalStateException("Could not generate a unique tenant key");
    }

    // --------------------------------------------------
    // GENERATE SCHEMA NAME
    // --------------------------------------------------

    /**
     * Readable, unique schema name from the company name:
     * "Moleri Ëndrit Sh.p.k." -> "moleri_endrit_sh_p_k_x7q2".
     */
    private String generateSchemaName(String companyName) {

        String slug = Normalizer.normalize(companyName, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");

        if (slug.length() > 30) {
            slug = slug.substring(0, 30).replaceAll("_+$", "");
        }

        if (slug.isEmpty() || !Character.isLetter(slug.charAt(0))
                || slug.startsWith("db_") || RESERVED_SCHEMAS.contains(slug)) {
            slug = "c_" + slug;
        }

        for (int attempt = 0; attempt < TENANT_KEY_ATTEMPTS; attempt++) {

            String candidate = slug.replaceAll("_+$", "") + "_" + randomChars(4);

            Integer inTenants = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM dbo.tenants WHERE schema_name = ?",
                    Integer.class,
                    candidate
            );

            if ((inTenants == null || inTenants == 0) && !schemaTaken(candidate)) {
                return candidate;
            }
        }

        throw new IllegalStateException("Could not generate a unique schema name");
    }

    // --------------------------------------------------
    // INSERT CENTRAL RECORDS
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

    private long insertCompanyRow(
            Connection con,
            long tenantId,
            String companyName,
            String username,
            String passwordHash) throws SQLException {

        String sql = """
                INSERT INTO dbo.companyauth
                    (TenantId, company_name, Username, Password)
                OUTPUT INSERTED.Id
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setLong(1, tenantId);
            ps.setString(2, companyName);
            ps.setString(3, username);
            ps.setString(4, passwordHash);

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
            String schemaName) {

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

        script = script.replace("﻿", "")
                .replace("{{SCHEMA}}", schemaName);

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
    /** All active tenants (for scheduled jobs that run for every company). */
    public List<TenantInfo> findActive() {
        return jdbcTemplate.query(TENANT_SELECT + "WHERE t.is_active = 1", TENANT_MAPPER);
    }

    // --------------------------------------------------
    // FIND TENANT BY PUBLIC OFFER LINK TOKEN (dbo.oferta_linket)
    // --------------------------------------------------

    /** Tenant of a public offer link, or null if the token is unknown. */
    public TenantInfo findByOfertaLinkToken(String token) {

        List<TenantInfo> rows = jdbcTemplate.query(
                TENANT_SELECT + "INNER JOIN dbo.oferta_linket l ON l.tenant_id = t.id WHERE l.token = ?",
                TENANT_MAPPER,
                token
        );

        return rows.isEmpty() ? null : rows.get(0);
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
            int droppedObjects,
            boolean loginDropped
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
     * After the commit the server login <schema>_user is dropped from master.
     * If that fails the tenant is still gone; loginDropped is then false and
     * the login must be dropped by hand.
     *
     * Not exposed by any endpoint.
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

        // Plain connection (not EXECUTE AS a tenant user), like registerCompany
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
                        "IF OBJECT_ID(N'dbo.oferta_linket', N'U') IS NOT NULL "
                                + "DELETE FROM dbo.oferta_linket WHERE tenant_id = ?")) {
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
                        statements.size(),
                        dropLoginQuietly(schemaName + "_user")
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
    // COMPANY BELONGS TO TENANT
    // --------------------------------------------------

    /** True when the company account exists and owns this tenant. */
    public boolean companyOwnsTenant(Long companyId, Long tenantId) {

        if (companyId == null || tenantId == null) {
            return false;
        }

        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM dbo.companyauth
                WHERE Id = ? AND TenantId = ?
                """,
                Integer.class,
                companyId,
                tenantId
        );

        return count != null && count > 0;
    }
}
