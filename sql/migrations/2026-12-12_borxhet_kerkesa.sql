-- borxhet: optional link to the worker request (kerkesat) the debt was created from,
-- in every schema that has borxhet and kerkesat. Re-runnable.
-- Run it AFTER 2026-12-12_borxhet_statusi.sql (the index uses statusi) and BEFORE deploying the backend.
-- New tenants get it from src/main/resources/db/TenantPatches.sql.
--
-- One request can have only one debt that isn't cancelled (statusi <> 'c').

SET XACT_ABORT ON;

DECLARE @schema SYSNAME, @t NVARCHAR(300), @sql NVARCHAR(MAX);

DECLARE schemas CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.schemas s
    WHERE OBJECT_ID(QUOTENAME(s.name) + N'.[borxhet]', N'U') IS NOT NULL
      AND OBJECT_ID(QUOTENAME(s.name) + N'.[kerkesat]', N'U') IS NOT NULL;

OPEN schemas;
FETCH NEXT FROM schemas INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @t = QUOTENAME(@schema) + N'.[borxhet]';

    IF COL_LENGTH(@t, N'statusi') IS NULL
        THROW 50001, N'borxhet.statusi is missing: run 2026-12-12_borxhet_statusi.sql first.', 1;

    BEGIN TRANSACTION;

    SET @sql = REPLACE(N'
    IF COL_LENGTH(N''{T}'', N''id_kerkeses'') IS NULL
        ALTER TABLE {T} ADD id_kerkeses BIGINT NULL;', N'{T}', @t);
    EXEC sp_executesql @sql;

    -- Separate batch: the new column must exist before this compiles
    SET @sql = REPLACE(REPLACE(N'
    IF OBJECT_ID(N''{S}.[FK_borxhet_kerkesat]'', N''F'') IS NULL
        ALTER TABLE {T} WITH CHECK ADD CONSTRAINT FK_borxhet_kerkesat
            FOREIGN KEY (id_kerkeses) REFERENCES {S}.[kerkesat] (id);
    IF NOT EXISTS (SELECT 1 FROM sys.indexes
                   WHERE object_id = OBJECT_ID(N''{T}'') AND name = N''UX_borxhet_id_kerkeses'')
        CREATE UNIQUE NONCLUSTERED INDEX UX_borxhet_id_kerkeses ON {T} (id_kerkeses)
            WHERE id_kerkeses IS NOT NULL AND statusi <> N''c'';',
        N'{T}', @t), N'{S}', QUOTENAME(@schema));
    EXEC sp_executesql @sql;

    COMMIT TRANSACTION;

    PRINT N'Done ' + @schema + N'.borxhet';
    FETCH NEXT FROM schemas INTO @schema;
END

CLOSE schemas;
DEALLOCATE schemas;
