-- projekti_detajet: adds e_paguar DECIMAL(12,2) NOT NULL DEFAULT 0.0 (amount paid by the client)
-- with CHECK (e_paguar > -1) in every schema that has projekti_detajet.
-- Re-runnable. (Already applied by hand in every tenant schema; kept as the record of the change.)
-- New tenants get it from src/main/resources/db/TenantPatches.sql.

DECLARE @schema SYSNAME, @t NVARCHAR(300), @sql NVARCHAR(MAX);

DECLARE schemas CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.tables t
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    WHERE t.name = N'projekti_detajet';

OPEN schemas;
FETCH NEXT FROM schemas INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @t = QUOTENAME(@schema) + N'.[projekti_detajet]';

    IF COL_LENGTH(@t, N'e_paguar') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @t + N' ADD e_paguar DECIMAL(12,2) NOT NULL
            CONSTRAINT DF_projekti_detajet_e_paguar DEFAULT (0.0) WITH VALUES;';
        EXEC sp_executesql @sql;
    END

    IF OBJECT_ID(QUOTENAME(@schema) + N'.[CK_projekti_detajet_e_paguar]', N'C') IS NULL
    BEGIN
        SET @sql = N'ALTER TABLE ' + @t + N' WITH CHECK
            ADD CONSTRAINT CK_projekti_detajet_e_paguar CHECK (e_paguar > -1);';
        EXEC sp_executesql @sql;
    END

    PRINT N'Done ' + @schema + N'.projekti_detajet';
    FETCH NEXT FROM schemas INTO @schema;
END

CLOSE schemas;
DEALLOCATE schemas;
