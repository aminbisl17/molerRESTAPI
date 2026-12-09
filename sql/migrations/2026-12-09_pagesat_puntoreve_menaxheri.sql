-- pagesat_puntoreve: adds pershkrimi NVARCHAR(500) NULL and id_menaxherit BIGINT NULL
-- (FK -> menaxheri, index) in every schema that has pagesat_puntoreve.
-- Re-runnable. (Already applied by hand on 2026-12-09; kept as the record of the change.)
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

    IF COL_LENGTH(@t, N'pershkrimi') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @t + N' ADD pershkrimi NVARCHAR(500) NULL;';
        EXEC sp_executesql @sql;
    END

    IF COL_LENGTH(@t, N'id_menaxherit') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @t + N' ADD id_menaxherit BIGINT NULL;';
        EXEC sp_executesql @sql;
    END

    IF OBJECT_ID(QUOTENAME(@schema) + N'.[FK_pagesat_puntoreve_menaxheri]', N'F') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @t + N' WITH CHECK ADD CONSTRAINT FK_pagesat_puntoreve_menaxheri
            FOREIGN KEY (id_menaxherit) REFERENCES ' + QUOTENAME(@schema) + N'.[menaxheri] (id);';
        EXEC sp_executesql @sql;
    END

    IF NOT EXISTS (SELECT 1 FROM sys.indexes
                   WHERE object_id = OBJECT_ID(@t) AND name = N'IX_pagesat_puntoreve_id_menaxherit')
    BEGIN
        SET @sql = N'CREATE NONCLUSTERED INDEX IX_pagesat_puntoreve_id_menaxherit ON ' + @t + N' (id_menaxherit);';
        EXEC sp_executesql @sql;
    END

    PRINT N'Done ' + @schema + N'.pagesat_puntoreve';
    FETCH NEXT FROM schemas INTO @schema;
END

CLOSE schemas;
DEALLOCATE schemas;
