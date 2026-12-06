-- Public offer link (v0.2.21). Re-runnable, not run automatically.
-- Run AFTER 2026-12-06_ofertat_statusi_projekti.sql.
--
-- 1. dbo.oferta_linket: shared lookup token -> tenant, so a public request
--    (no X-Tenant-ID, no JWT) can find its tenant. Only the app login reads it
--    (tenant users get no grant on it). No FK to dbo.tenants on purpose:
--    TenantService.deleteTenant deletes the tenant's rows itself.
-- 2. Every schema with ofertat gets link_token (unique when set),
--    data_krijimit_linkut and data_shikimit.

-- 1. Lookup table in dbo -----------------------------------------------------
IF OBJECT_ID(N'dbo.oferta_linket', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.oferta_linket (
        token          VARCHAR(64)  NOT NULL,
        tenant_id      BIGINT       NOT NULL,
        oferta_id      BIGINT       NOT NULL,
        data_krijimit  DATETIME2(0) NOT NULL
            CONSTRAINT DF_oferta_linket_data_krijimit DEFAULT SYSDATETIME(),
        CONSTRAINT PK_oferta_linket PRIMARY KEY CLUSTERED (token)
    );
    CREATE NONCLUSTERED INDEX IX_oferta_linket_tenant_oferta
        ON dbo.oferta_linket (tenant_id, oferta_id);
    PRINT N'Created dbo.oferta_linket';
END
GO

-- 2. Columns in every schema that has ofertat --------------------------------
DECLARE @schema SYSNAME,
        @tbl    NVARCHAR(600),
        @sql    NVARCHAR(MAX);

DECLARE schema_cursor CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.schemas AS s
    WHERE OBJECT_ID(QUOTENAME(s.name) + N'.[ofertat]', N'U') IS NOT NULL;

OPEN schema_cursor;
FETCH NEXT FROM schema_cursor INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @tbl = QUOTENAME(@schema) + N'.[ofertat]';
    PRINT N'== ' + @tbl;

    IF COL_LENGTH(@tbl, N'link_token') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD link_token VARCHAR(64) NULL;';
        EXEC sys.sp_executesql @sql;
    END

    IF COL_LENGTH(@tbl, N'data_krijimit_linkut') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD data_krijimit_linkut DATETIME2(0) NULL;';
        EXEC sys.sp_executesql @sql;
    END

    IF COL_LENGTH(@tbl, N'data_shikimit') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD data_shikimit DATETIME2(0) NULL;';
        EXEC sys.sp_executesql @sql;
    END

    -- Unique only among offers that have a token
    IF NOT EXISTS (SELECT 1 FROM sys.indexes
                   WHERE object_id = OBJECT_ID(@tbl) AND name = N'UX_ofertat_link_token')
    BEGIN
        SET @sql = N'CREATE UNIQUE NONCLUSTERED INDEX UX_ofertat_link_token ON ' + @tbl
                 + N' (link_token) WHERE link_token IS NOT NULL;';
        EXEC sys.sp_executesql @sql;
    END

    PRINT N'   done';
    FETCH NEXT FROM schema_cursor INTO @schema;
END

CLOSE schema_cursor;
DEALLOCATE schema_cursor;
