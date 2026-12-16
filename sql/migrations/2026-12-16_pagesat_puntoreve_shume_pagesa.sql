-- pagesat_puntoreve: allows several payments per worker per month.
-- Drops UQ_pagesat_puntoreve_puntori_muaji and adds a normal index on the same columns
-- in every schema that has pagesat_puntoreve. No rows are changed.
-- Re-runnable.
-- New tenants get it from src/main/resources/db/TenantPatches.sql.

DECLARE @schema SYSNAME, @t NVARCHAR(300), @sql NVARCHAR(MAX);

DECLARE schemas CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.tables t
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    WHERE t.name = N'pagesat_puntoreve';

OPEN schemas;
FETCH NEXT FROM schemas INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @t = QUOTENAME(@schema) + N'.[pagesat_puntoreve]';

    SET @sql = N'ALTER TABLE ' + @t + N'
        DROP CONSTRAINT IF EXISTS UQ_pagesat_puntoreve_puntori_muaji;';
    EXEC sp_executesql @sql;

    IF NOT EXISTS (SELECT 1 FROM sys.indexes
                   WHERE object_id = OBJECT_ID(@t)
                     AND name = N'IX_pagesat_puntoreve_puntori_muaji')
    BEGIN
        SET @sql = N'CREATE NONCLUSTERED INDEX IX_pagesat_puntoreve_puntori_muaji
            ON ' + @t + N' (id_puntorit, muaji);';
        EXEC sp_executesql @sql;
    END

    PRINT N'Done ' + @schema + N'.pagesat_puntoreve';
    FETCH NEXT FROM schemas INTO @schema;
END

CLOSE schemas;
DEALLOCATE schemas;
