-- pagesat_puntoreve: one payment record per worker per month.
-- Creates the table in every schema that has a puntori table and doesn't have it yet.
-- Re-runnable. (Already applied by hand on 2026-12-09; kept as the record of the change.)
-- New tenants get it from src/main/resources/db/TenantPatches.sql.

DECLARE @schema SYSNAME, @sql NVARCHAR(MAX);

DECLARE schemas CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.tables t
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    WHERE t.name = N'puntori'
      AND OBJECT_ID(QUOTENAME(s.name) + N'.[pagesat_puntoreve]', N'U') IS NULL;

OPEN schemas;
FETCH NEXT FROM schemas INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @sql = N'
    CREATE TABLE ' + QUOTENAME(@schema) + N'.[pagesat_puntoreve] (
        id                   BIGINT IDENTITY(1,1) NOT NULL,
        id_puntorit          BIGINT        NOT NULL,
        muaji                DATE          NOT NULL,
        pagesa_bruto         DECIMAL(18,2) NOT NULL,
        TAP                  DECIMAL(18,2) NULL,
        kontributi_pensionit INT           NULL,
        data_leshimit        DATETIME2     NOT NULL
            CONSTRAINT DF_pagesat_puntoreve_data_leshimit DEFAULT (SYSDATETIME()),
        CONSTRAINT PK_pagesat_puntoreve PRIMARY KEY (id),
        CONSTRAINT FK_pagesat_puntoreve_puntori FOREIGN KEY (id_puntorit)
            REFERENCES ' + QUOTENAME(@schema) + N'.[puntori] (id),
        CONSTRAINT UQ_pagesat_puntoreve_puntori_muaji UNIQUE (id_puntorit, muaji)
    );';

    EXEC sp_executesql @sql;
    PRINT N'Created ' + @schema + N'.pagesat_puntoreve';

    FETCH NEXT FROM schemas INTO @schema;
END

CLOSE schemas;
DEALLOCATE schemas;
