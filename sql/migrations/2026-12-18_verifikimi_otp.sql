-- verifikimi_otp: one-time codes sent by SMS / WhatsApp (Sent.dm) for changing the phone number
-- and for a forgotten password (OtpService).
-- Creates the table in every schema that has menaxheri. Re-runnable.
-- Ran by hand on 2026-12-18 in every tenant schema.
-- New tenants get it from src/main/resources/db/TenantPatches.sql.

DECLARE @schema SYSNAME, @t NVARCHAR(300), @sql NVARCHAR(MAX);

DECLARE schemas CURSOR LOCAL FAST_FORWARD FOR
    SELECT s.name
    FROM sys.tables t
    JOIN sys.schemas s ON s.schema_id = t.schema_id
    WHERE t.name = N'menaxheri';

OPEN schemas;
FETCH NEXT FROM schemas INTO @schema;

WHILE @@FETCH_STATUS = 0
BEGIN
    SET @t = QUOTENAME(@schema) + N'.[verifikimi_otp]';

    IF OBJECT_ID(@t, N'U') IS NULL
    BEGIN
        SET @sql = N'CREATE TABLE ' + @t + N' (
            [id]                [bigint] IDENTITY(1,1) NOT NULL PRIMARY KEY,
            [numri_telefonit]   [nvarchar](20)  NOT NULL,  -- where the code was sent
            [qellimi]           [char](2)       NOT NULL,  -- NT = change phone, HF = forgot password
            [lloji_perdoruesit] [char](2)       NOT NULL,  -- MN = menaxheri, PU = puntori
            [id_perdoruesit]    [bigint]        NOT NULL,
            [kodi_hash]         [nvarchar](255) NOT NULL,  -- BCrypt, never the plain code
            [tentativat]        [int]           NOT NULL DEFAULT 0,
            [data_krijimit]     [datetime2](7)  NOT NULL,
            [data_skadimit]     [datetime2](7)  NOT NULL,
            [data_perdorimit]   [datetime2](7)  NULL       -- set when verified, single use
        );';
        EXEC sp_executesql @sql;

        SET @sql = N'CREATE NONCLUSTERED INDEX IX_verifikimi_otp_telefoni
            ON ' + @t + N' (numri_telefonit, qellimi, data_krijimit);';
        EXEC sp_executesql @sql;
    END

    PRINT N'Done ' + @schema + N'.verifikimi_otp';
    FETCH NEXT FROM schemas INTO @schema;
END

CLOSE schemas;
DEALLOCATE schemas;
