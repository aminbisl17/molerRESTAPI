-- ofertat (offers) in every tenant schema. Re-runnable, not run automatically.
-- New tenants get it from db/TenantTemplate.sql; this is for existing ones.
--
-- Creates the table if missing, adds the pershkrimi column if missing, and adds the FKs to menaxheri / klienti
-- (ON DELETE CASCADE). An earlier script pointed the FKs at menaxheret /
-- klientet, which don't exist, so the FKs were silently skipped: this adds them.
--
-- Only schemas that have both menaxheri and klienti are touched (tenant schemas
-- and the dbo copy). Adding an FK fails if a row already points to a missing
-- manager/client: fix or delete those rows first (query at the bottom).

DECLARE @schema SYSNAME,
        @tbl    NVARCHAR(600),
        @sql    NVARCHAR(MAX);

DECLARE schema_cursor CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.schemas AS s
    WHERE OBJECT_ID(QUOTENAME(s.name) + N'.[menaxheri]', N'U') IS NOT NULL
      AND OBJECT_ID(QUOTENAME(s.name) + N'.[klienti]',   N'U') IS NOT NULL;

OPEN schema_cursor;
FETCH NEXT FROM schema_cursor INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @tbl = QUOTENAME(@schema) + N'.[ofertat]';

    -- 1. Table
    IF OBJECT_ID(@tbl, N'U') IS NULL
    BEGIN
        SET @sql = N'
CREATE TABLE ' + @tbl + N' (
    id             BIGINT IDENTITY(1,1) NOT NULL,
    id_menaxherit  BIGINT         NULL,
    id_klientit    BIGINT         NULL,
    lokacioni      NVARCHAR(255)  NOT NULL,
    siperfaqja     DECIMAL(10,2)  NOT NULL,
    ambienti       NVARCHAR(255)  NULL,
    pagesa         DECIMAL(18,2)  NOT NULL,
    TVSH           INT            NULL,
    data_krijimit  DATETIME2(0)   NOT NULL
        CONSTRAINT DF_ofertat_data_krijimit DEFAULT SYSDATETIME(),
    pershkrimi     NVARCHAR(MAX)  NULL,
    CONSTRAINT PK_ofertat PRIMARY KEY CLUSTERED (id)
);';
        EXEC sys.sp_executesql @sql;
        PRINT N'Created ' + @tbl;
    END

    -- 1b. pershkrimi (added after the first version of the table)
    IF COL_LENGTH(@tbl, N'pershkrimi') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD pershkrimi NVARCHAR(MAX) NULL;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + pershkrimi on ' + @tbl;
    END

    -- 2. FK to managers
    IF OBJECT_ID(QUOTENAME(@schema) + N'.[FK_ofertat_menaxheri]', N'F') IS NULL
    BEGIN
        SET @sql = N'
ALTER TABLE ' + @tbl + N' WITH CHECK
    ADD CONSTRAINT FK_ofertat_menaxheri FOREIGN KEY (id_menaxherit)
    REFERENCES ' + QUOTENAME(@schema) + N'.[menaxheri] (id)
    ON DELETE CASCADE;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + FK_ofertat_menaxheri on ' + @tbl;
    END

    -- 3. FK to clients
    IF OBJECT_ID(QUOTENAME(@schema) + N'.[FK_ofertat_klienti]', N'F') IS NULL
    BEGIN
        SET @sql = N'
ALTER TABLE ' + @tbl + N' WITH CHECK
    ADD CONSTRAINT FK_ofertat_klienti FOREIGN KEY (id_klientit)
    REFERENCES ' + QUOTENAME(@schema) + N'.[klienti] (id)
    ON DELETE CASCADE;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + FK_ofertat_klienti on ' + @tbl;
    END

    FETCH NEXT FROM schema_cursor INTO @schema;
END

CLOSE schema_cursor;
DEALLOCATE schema_cursor;

-- If an FK fails, find the bad rows in that schema (replace <schema>):
-- SELECT o.* FROM [<schema>].[ofertat] o
-- WHERE (o.id_menaxherit IS NOT NULL AND NOT EXISTS (SELECT 1 FROM [<schema>].[menaxheri] m WHERE m.id = o.id_menaxherit))
--    OR (o.id_klientit   IS NOT NULL AND NOT EXISTS (SELECT 1 FROM [<schema>].[klienti]   k WHERE k.id = o.id_klientit));
