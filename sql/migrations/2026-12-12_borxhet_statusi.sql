-- borxhet: amount repaid, status, postponement, cancellation and descriptions,
-- in every schema that has borxhet. Re-runnable. Existing debts get paguar = 0.0 and statusi = 'w'.
-- Run it BEFORE deploying the backend version that reads these columns.
-- New tenants get it from src/main/resources/db/TenantPatches.sql.
--
-- statusi: w = ne pritje, p = paguar, d = shtyre, c = anuluar
-- data_e_perfundimit is set only while statusi = 'p', data_e_anulimit only while statusi = 'c'
-- (filled by the backend, enforced by the CHECKs).

SET XACT_ABORT ON;

DECLARE @schema SYSNAME, @t NVARCHAR(300), @sql NVARCHAR(MAX);

DECLARE schemas CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.tables t
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    WHERE t.name = N'borxhet';

OPEN schemas;
FETCH NEXT FROM schemas INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @t = QUOTENAME(@schema) + N'.[borxhet]';

    BEGIN TRANSACTION;

    -- 1. Columns
    SET @sql = REPLACE(N'
    IF COL_LENGTH(N''{T}'', N''paguar'') IS NULL
        ALTER TABLE {T} ADD paguar DECIMAL(18,2) NOT NULL CONSTRAINT DF_borxhet_paguar DEFAULT (0.0) WITH VALUES;
    IF COL_LENGTH(N''{T}'', N''statusi'') IS NULL
        ALTER TABLE {T} ADD statusi NVARCHAR(1) NOT NULL CONSTRAINT DF_borxhet_statusi DEFAULT (N''w'') WITH VALUES;
    IF COL_LENGTH(N''{T}'', N''pershkrimi'') IS NULL
        ALTER TABLE {T} ADD pershkrimi NVARCHAR(500) NULL;
    IF COL_LENGTH(N''{T}'', N''data_e_perfundimit'') IS NULL
        ALTER TABLE {T} ADD data_e_perfundimit DATETIME2 NULL;
    IF COL_LENGTH(N''{T}'', N''data_e_shtyrjes'') IS NULL
        ALTER TABLE {T} ADD data_e_shtyrjes DATE NULL;
    IF COL_LENGTH(N''{T}'', N''pershkrimi_i_shtyrjes'') IS NULL
        ALTER TABLE {T} ADD pershkrimi_i_shtyrjes NVARCHAR(500) NULL;
    IF COL_LENGTH(N''{T}'', N''data_e_anulimit'') IS NULL
        ALTER TABLE {T} ADD data_e_anulimit DATETIME2 NULL;
    IF COL_LENGTH(N''{T}'', N''pershkrimi_i_anulimit'') IS NULL
        ALTER TABLE {T} ADD pershkrimi_i_anulimit NVARCHAR(500) NULL;', N'{T}', @t);
    EXEC sp_executesql @sql;

    -- 2. Constraints (separate batch: the new columns must exist before this compiles)
    SET @sql = REPLACE(REPLACE(N'
    IF OBJECT_ID(N''{S}.[CK_borxhet_paguar]'', N''C'') IS NULL
        ALTER TABLE {T} WITH CHECK ADD CONSTRAINT CK_borxhet_paguar
            CHECK (paguar >= 0 AND paguar <= shuma);
    IF OBJECT_ID(N''{S}.[CK_borxhet_statusi]'', N''C'') IS NULL
        ALTER TABLE {T} WITH CHECK ADD CONSTRAINT CK_borxhet_statusi
            CHECK (statusi IN (N''w'', N''p'', N''d'', N''c''));
    IF OBJECT_ID(N''{S}.[CK_borxhet_data_e_perfundimit]'', N''C'') IS NULL
        ALTER TABLE {T} WITH CHECK ADD CONSTRAINT CK_borxhet_data_e_perfundimit
            CHECK ((statusi = N''p'' AND data_e_perfundimit IS NOT NULL)
                OR (statusi <> N''p'' AND data_e_perfundimit IS NULL));
    IF OBJECT_ID(N''{S}.[CK_borxhet_data_e_anulimit]'', N''C'') IS NULL
        ALTER TABLE {T} WITH CHECK ADD CONSTRAINT CK_borxhet_data_e_anulimit
            CHECK ((statusi = N''c'' AND data_e_anulimit IS NOT NULL)
                OR (statusi <> N''c'' AND data_e_anulimit IS NULL));',
        N'{T}', @t), N'{S}', QUOTENAME(@schema));
    EXEC sp_executesql @sql;

    COMMIT TRANSACTION;

    PRINT N'Done ' + @schema + N'.borxhet';
    FETCH NEXT FROM schemas INTO @schema;
END

CLOSE schemas;
DEALLOCATE schemas;
