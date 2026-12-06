-- ofertat: link to a project, status, expiry / acceptance / rejection dates.
-- Runs on every schema that has ofertat + projekti (tenant schemas and the dbo copy).
-- Re-runnable, not run automatically. Run 2026-12-04_ofertat.sql first.
--
-- New columns:
--   id_projektit         BIGINT NULL, FK -> projekti(id) ON DELETE SET NULL.
--                        Not unique: many offers can point to the same project.
--   statusi              CHAR(1) NOT NULL DEFAULT 'd', CHECK IN ('d','s','a','r','e')
--                        d = draft, s = sent, a = accepted, r = rejected, e = expired.
--                        Existing rows get 'd'.
--   data_skadimit        DATETIME2(0) NULL  (expiry date, set by the app)
--   data_pranimit        DATETIME2(0) NULL  (set by trigger when statusi becomes 'a')
--   data_anulimit        DATETIME2(0) NULL  (set by trigger when statusi becomes 'r')
--   pershkrimi_anulimit  NVARCHAR(MAX) NULL (rejection reason)
--
-- Trigger TR_ofertat_statusi_dates (same pattern as TR_kerkesat_statusi_dates):
--   statusi -> 'a': data_pranimit = now (kept if already set); leaving 'a' clears it.
--   statusi -> 'r': data_anulimit = now (kept if already set); leaving 'r' clears it.
-- In Java map data_pranimit / data_anulimit as insertable=false, updatable=false.

DECLARE @schema SYSNAME,
        @tbl    NVARCHAR(600),
        @sql    NVARCHAR(MAX);

DECLARE schema_cursor CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.schemas AS s
    WHERE OBJECT_ID(QUOTENAME(s.name) + N'.[ofertat]',  N'U') IS NOT NULL
      AND OBJECT_ID(QUOTENAME(s.name) + N'.[projekti]', N'U') IS NOT NULL;

OPEN schema_cursor;
FETCH NEXT FROM schema_cursor INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @tbl = QUOTENAME(@schema) + N'.[ofertat]';
    PRINT N'== ' + @tbl;

    -- 1. id_projektit
    IF COL_LENGTH(@tbl, N'id_projektit') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD id_projektit BIGINT NULL;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + id_projektit';
    END

    IF OBJECT_ID(QUOTENAME(@schema) + N'.[FK_ofertat_projekti]', N'F') IS NULL
    BEGIN
        SET @sql = N'
ALTER TABLE ' + @tbl + N' WITH CHECK
    ADD CONSTRAINT FK_ofertat_projekti FOREIGN KEY (id_projektit)
    REFERENCES ' + QUOTENAME(@schema) + N'.[projekti] (id)
    ON DELETE SET NULL;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + FK_ofertat_projekti';
    END

    IF NOT EXISTS (SELECT 1 FROM sys.indexes
                   WHERE object_id = OBJECT_ID(@tbl) AND name = N'IX_ofertat_projekti')
    BEGIN
        SET @sql = N'CREATE NONCLUSTERED INDEX IX_ofertat_projekti ON ' + @tbl + N' (id_projektit);';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + IX_ofertat_projekti';
    END

    -- 2. statusi
    IF COL_LENGTH(@tbl, N'statusi') IS NULL
    BEGIN
        SET @sql = N'
ALTER TABLE ' + @tbl + N'
    ADD statusi CHAR(1) NOT NULL
        CONSTRAINT DF_ofertat_statusi DEFAULT (''d'') WITH VALUES;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + statusi';
    END

    IF OBJECT_ID(QUOTENAME(@schema) + N'.[CK_ofertat_statusi]', N'C') IS NULL
    BEGIN
        SET @sql = N'
ALTER TABLE ' + @tbl + N' WITH CHECK
    ADD CONSTRAINT CK_ofertat_statusi CHECK (statusi IN (''d'', ''s'', ''a'', ''r'', ''e''));';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + CK_ofertat_statusi';
    END

    -- 3. Dates and rejection reason
    IF COL_LENGTH(@tbl, N'data_skadimit') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD data_skadimit DATETIME2(0) NULL;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + data_skadimit';
    END

    IF COL_LENGTH(@tbl, N'data_pranimit') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD data_pranimit DATETIME2(0) NULL;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + data_pranimit';
    END

    IF COL_LENGTH(@tbl, N'data_anulimit') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD data_anulimit DATETIME2(0) NULL;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + data_anulimit';
    END

    IF COL_LENGTH(@tbl, N'pershkrimi_anulimit') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @tbl + N' ADD pershkrimi_anulimit NVARCHAR(MAX) NULL;';
        EXEC sys.sp_executesql @sql;
        PRINT N'  + pershkrimi_anulimit';
    END

    -- 4. Trigger: fills data_pranimit / data_anulimit from statusi
    --    (sp_executesql runs it as its own batch, so CREATE TRIGGER is allowed here)
    SET @sql = N'
CREATE OR ALTER TRIGGER ' + QUOTENAME(@schema) + N'.[TR_ofertat_statusi_dates]
ON ' + @tbl + N'
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    IF NOT UPDATE(statusi) RETURN;

    UPDATE o
    SET
        data_pranimit =
            CASE
                WHEN i.statusi = ''a'' AND o.data_pranimit IS NULL THEN SYSDATETIME()
                WHEN i.statusi <> ''a''                            THEN NULL
                ELSE o.data_pranimit
            END,
        data_anulimit =
            CASE
                WHEN i.statusi = ''r'' AND o.data_anulimit IS NULL THEN SYSDATETIME()
                WHEN i.statusi <> ''r''                            THEN NULL
                ELSE o.data_anulimit
            END
    FROM ' + @tbl + N' o
    INNER JOIN inserted i ON i.id = o.id;
END;';
    EXEC sys.sp_executesql @sql;
    PRINT N'  = TR_ofertat_statusi_dates';

    FETCH NEXT FROM schema_cursor INTO @schema;
END

CLOSE schema_cursor;
DEALLOCATE schema_cursor;

-- Check (replace <schema>):
-- SELECT id, statusi, data_skadimit, data_pranimit, data_anulimit, id_projektit FROM [<schema>].[ofertat];
