-- borxhet: money a worker owes the company (advance / loan).
-- Creates the table in every schema that has puntori and menaxheri and doesn't have it yet.
-- Re-runnable. (Applied by hand on 2026-12-12; kept as the record of the change.)
-- New tenants get it from src/main/resources/db/TenantPatches.sql.

DECLARE @schema SYSNAME, @sql NVARCHAR(MAX);

DECLARE schemas CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.schemas s
    WHERE OBJECT_ID(QUOTENAME(s.name) + N'.[puntori]', N'U') IS NOT NULL
      AND OBJECT_ID(QUOTENAME(s.name) + N'.[menaxheri]', N'U') IS NOT NULL
      AND OBJECT_ID(QUOTENAME(s.name) + N'.[borxhet]', N'U') IS NULL;

OPEN schemas;
FETCH NEXT FROM schemas INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @sql = N'
    CREATE TABLE ' + QUOTENAME(@schema) + N'.[borxhet] (
        id                           BIGINT IDENTITY(1,1) NOT NULL,
        id_puntorit                  BIGINT        NULL,
        id_menaxherit                BIGINT        NULL,
        shuma                        DECIMAL(18,2) NOT NULL
            CONSTRAINT DF_borxhet_shuma DEFAULT (0.0),
        metoda_e_pageses             NVARCHAR(1)   NOT NULL, -- k = kompensim i rroges, t = tjeter
        data_e_aprovimit             DATETIME2     NOT NULL
            CONSTRAINT DF_borxhet_data_e_aprovimit DEFAULT (SYSDATETIME()),
        data_e_planifikuar_e_kthimit DATE          NULL,
        CONSTRAINT PK_borxhet PRIMARY KEY (id),
        CONSTRAINT FK_borxhet_puntori FOREIGN KEY (id_puntorit)
            REFERENCES ' + QUOTENAME(@schema) + N'.[puntori] (id),
        CONSTRAINT FK_borxhet_menaxheri FOREIGN KEY (id_menaxherit)
            REFERENCES ' + QUOTENAME(@schema) + N'.[menaxheri] (id),
        CONSTRAINT CK_borxhet_metoda_e_pageses CHECK (metoda_e_pageses IN (N''k'', N''t'')),
        INDEX IX_borxhet_id_puntorit NONCLUSTERED (id_puntorit),
        INDEX IX_borxhet_id_menaxherit NONCLUSTERED (id_menaxherit)
    );';

    EXEC sp_executesql @sql;
    PRINT N'Created ' + @schema + N'.borxhet';

    FETCH NEXT FROM schemas INTO @schema;
END

CLOSE schemas;
DEALLOCATE schemas;
