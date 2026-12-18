-- Runs after db/TenantTemplate.sql when a new tenant is created (TenantService.registerCompany).
-- Adds what the generated template is still missing (migrations made after the last SSMS export).
-- Every step checks first, so it is harmless once the template is re-exported and already has it.
-- Placeholder {{SCHEMA}}, batches split on GO lines.

-- ofertat: project link, status, dates (sql/migrations/2026-12-06_ofertat_statusi_projekti.sql)
IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'id_projektit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] ADD id_projektit BIGINT NULL;
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[FK_ofertat_projekti]', N'F') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] WITH CHECK
        ADD CONSTRAINT FK_ofertat_projekti FOREIGN KEY (id_projektit)
        REFERENCES [{{SCHEMA}}].[projekti] (id) ON DELETE SET NULL;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id = OBJECT_ID(N'[{{SCHEMA}}].[ofertat]') AND name = N'IX_ofertat_projekti')
    CREATE NONCLUSTERED INDEX IX_ofertat_projekti ON [{{SCHEMA}}].[ofertat] (id_projektit);
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'statusi') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat]
        ADD statusi CHAR(1) NOT NULL CONSTRAINT DF_ofertat_statusi DEFAULT ('d') WITH VALUES;
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[CK_ofertat_statusi]', N'C') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] WITH CHECK
        ADD CONSTRAINT CK_ofertat_statusi CHECK (statusi IN ('d', 's', 'a', 'r', 'e'));
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'data_skadimit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] ADD data_skadimit DATETIME2(0) NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'data_pranimit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] ADD data_pranimit DATETIME2(0) NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'data_anulimit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] ADD data_anulimit DATETIME2(0) NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'pershkrimi_anulimit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] ADD pershkrimi_anulimit NVARCHAR(MAX) NULL;
GO

CREATE OR ALTER TRIGGER [{{SCHEMA}}].[TR_ofertat_statusi_dates]
ON [{{SCHEMA}}].[ofertat]
AFTER INSERT, UPDATE
AS
BEGIN
    SET NOCOUNT ON;

    IF NOT UPDATE(statusi) RETURN;

    UPDATE o
    SET
        data_pranimit =
            CASE
                WHEN i.statusi = 'a' AND o.data_pranimit IS NULL THEN SYSDATETIME()
                WHEN i.statusi <> 'a'                            THEN NULL
                ELSE o.data_pranimit
            END,
        data_anulimit =
            CASE
                WHEN i.statusi = 'r' AND o.data_anulimit IS NULL THEN SYSDATETIME()
                WHEN i.statusi <> 'r'                            THEN NULL
                ELSE o.data_anulimit
            END
    FROM [{{SCHEMA}}].[ofertat] o
    INNER JOIN inserted i ON i.id = o.id;
END;
GO

-- ofertat: public link (sql/migrations/2026-12-06_ofertat_linku.sql)
IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'link_token') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] ADD link_token VARCHAR(64) NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'data_krijimit_linkut') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] ADD data_krijimit_linkut DATETIME2(0) NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[ofertat]', N'data_shikimit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[ofertat] ADD data_shikimit DATETIME2(0) NULL;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id = OBJECT_ID(N'[{{SCHEMA}}].[ofertat]') AND name = N'UX_ofertat_link_token')
    CREATE UNIQUE NONCLUSTERED INDEX UX_ofertat_link_token
        ON [{{SCHEMA}}].[ofertat] (link_token) WHERE link_token IS NOT NULL;
GO

-- pagesat_puntoreve: monthly worker payments (sql/migrations/2026-12-09_pagesat_puntoreve.sql)
IF OBJECT_ID(N'[{{SCHEMA}}].[pagesat_puntoreve]', N'U') IS NULL
    CREATE TABLE [{{SCHEMA}}].[pagesat_puntoreve] (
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
            REFERENCES [{{SCHEMA}}].[puntori] (id),
        CONSTRAINT UQ_pagesat_puntoreve_puntori_muaji UNIQUE (id_puntorit, muaji)
    );
GO

-- pagesat_puntoreve: description + manager (sql/migrations/2026-12-09_pagesat_puntoreve_menaxheri.sql)
IF COL_LENGTH(N'[{{SCHEMA}}].[pagesat_puntoreve]', N'pershkrimi') IS NULL
    ALTER TABLE [{{SCHEMA}}].[pagesat_puntoreve] ADD pershkrimi NVARCHAR(500) NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[pagesat_puntoreve]', N'id_menaxherit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[pagesat_puntoreve] ADD id_menaxherit BIGINT NULL;
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[FK_pagesat_puntoreve_menaxheri]', N'F') IS NULL
    ALTER TABLE [{{SCHEMA}}].[pagesat_puntoreve] WITH CHECK
        ADD CONSTRAINT FK_pagesat_puntoreve_menaxheri FOREIGN KEY (id_menaxherit)
        REFERENCES [{{SCHEMA}}].[menaxheri] (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id = OBJECT_ID(N'[{{SCHEMA}}].[pagesat_puntoreve]')
                 AND name = N'IX_pagesat_puntoreve_id_menaxherit')
    CREATE NONCLUSTERED INDEX IX_pagesat_puntoreve_id_menaxherit
        ON [{{SCHEMA}}].[pagesat_puntoreve] (id_menaxherit);
GO

-- pagesat_puntoreve: several payments per month (sql/migrations/2026-12-16_pagesat_puntoreve_shume_pagesa.sql)
ALTER TABLE [{{SCHEMA}}].[pagesat_puntoreve]
    DROP CONSTRAINT IF EXISTS UQ_pagesat_puntoreve_puntori_muaji;
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id = OBJECT_ID(N'[{{SCHEMA}}].[pagesat_puntoreve]')
                 AND name = N'IX_pagesat_puntoreve_puntori_muaji')
    CREATE NONCLUSTERED INDEX IX_pagesat_puntoreve_puntori_muaji
        ON [{{SCHEMA}}].[pagesat_puntoreve] (id_puntorit, muaji);
GO

-- projekti_detajet: amount paid (sql/migrations/2026-12-12_projekti_detajet_e_paguar.sql)
IF COL_LENGTH(N'[{{SCHEMA}}].[projekti_detajet]', N'e_paguar') IS NULL
    ALTER TABLE [{{SCHEMA}}].[projekti_detajet]
        ADD e_paguar DECIMAL(12,2) NOT NULL CONSTRAINT DF_projekti_detajet_e_paguar DEFAULT (0.0) WITH VALUES;
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[CK_projekti_detajet_e_paguar]', N'C') IS NULL
    ALTER TABLE [{{SCHEMA}}].[projekti_detajet] WITH CHECK
        ADD CONSTRAINT CK_projekti_detajet_e_paguar CHECK (e_paguar > -1);
GO

-- borxhet: money a worker owes the company (sql/migrations/2026-12-12_borxhet.sql)
IF OBJECT_ID(N'[{{SCHEMA}}].[borxhet]', N'U') IS NULL
    CREATE TABLE [{{SCHEMA}}].[borxhet] (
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
            REFERENCES [{{SCHEMA}}].[puntori] (id),
        CONSTRAINT FK_borxhet_menaxheri FOREIGN KEY (id_menaxherit)
            REFERENCES [{{SCHEMA}}].[menaxheri] (id),
        CONSTRAINT CK_borxhet_metoda_e_pageses CHECK (metoda_e_pageses IN (N'k', N't')),
        INDEX IX_borxhet_id_puntorit NONCLUSTERED (id_puntorit),
        INDEX IX_borxhet_id_menaxherit NONCLUSTERED (id_menaxherit)
    );
GO

-- borxhet: repaid amount, status, postponement, cancellation (sql/migrations/2026-12-12_borxhet_statusi.sql)
-- statusi: w = ne pritje, p = paguar, d = shtyre, c = anuluar
IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'paguar') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD paguar DECIMAL(18,2) NOT NULL CONSTRAINT DF_borxhet_paguar DEFAULT (0.0) WITH VALUES;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'statusi') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD statusi NVARCHAR(1) NOT NULL CONSTRAINT DF_borxhet_statusi DEFAULT (N'w') WITH VALUES;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'pershkrimi') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD pershkrimi NVARCHAR(500) NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'data_e_perfundimit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD data_e_perfundimit DATETIME2 NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'data_e_shtyrjes') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD data_e_shtyrjes DATE NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'pershkrimi_i_shtyrjes') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD pershkrimi_i_shtyrjes NVARCHAR(500) NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'data_e_anulimit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD data_e_anulimit DATETIME2 NULL;
GO

IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'pershkrimi_i_anulimit') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD pershkrimi_i_anulimit NVARCHAR(500) NULL;
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[CK_borxhet_paguar]', N'C') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] WITH CHECK
        ADD CONSTRAINT CK_borxhet_paguar CHECK (paguar >= 0 AND paguar <= shuma);
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[CK_borxhet_statusi]', N'C') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] WITH CHECK
        ADD CONSTRAINT CK_borxhet_statusi CHECK (statusi IN (N'w', N'p', N'd', N'c'));
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[CK_borxhet_data_e_perfundimit]', N'C') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] WITH CHECK
        ADD CONSTRAINT CK_borxhet_data_e_perfundimit CHECK ((statusi = N'p' AND data_e_perfundimit IS NOT NULL)
            OR (statusi <> N'p' AND data_e_perfundimit IS NULL));
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[CK_borxhet_data_e_anulimit]', N'C') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] WITH CHECK
        ADD CONSTRAINT CK_borxhet_data_e_anulimit CHECK ((statusi = N'c' AND data_e_anulimit IS NOT NULL)
            OR (statusi <> N'c' AND data_e_anulimit IS NULL));
GO

-- borxhet: optional link to the worker request (sql/migrations/2026-12-12_borxhet_kerkesa.sql)
IF COL_LENGTH(N'[{{SCHEMA}}].[borxhet]', N'id_kerkeses') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] ADD id_kerkeses BIGINT NULL;
GO

IF OBJECT_ID(N'[{{SCHEMA}}].[FK_borxhet_kerkesat]', N'F') IS NULL
    ALTER TABLE [{{SCHEMA}}].[borxhet] WITH CHECK
        ADD CONSTRAINT FK_borxhet_kerkesat FOREIGN KEY (id_kerkeses)
        REFERENCES [{{SCHEMA}}].[kerkesat] (id);
GO

-- One request can have only one debt that isn't cancelled
IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id = OBJECT_ID(N'[{{SCHEMA}}].[borxhet]') AND name = N'UX_borxhet_id_kerkeses')
    CREATE UNIQUE NONCLUSTERED INDEX UX_borxhet_id_kerkeses ON [{{SCHEMA}}].[borxhet] (id_kerkeses)
        WHERE id_kerkeses IS NOT NULL AND statusi <> N'c';
GO

-- verifikimi_otp: OTP codes for changing the phone number and for a forgotten password
-- (sql/migrations/2026-12-18_verifikimi_otp.sql)
IF OBJECT_ID(N'[{{SCHEMA}}].[verifikimi_otp]', N'U') IS NULL
    CREATE TABLE [{{SCHEMA}}].[verifikimi_otp] (
        [id]                [bigint] IDENTITY(1,1) NOT NULL PRIMARY KEY,
        [numri_telefonit]   [nvarchar](20)  NOT NULL,
        [qellimi]           [char](2)       NOT NULL,
        [lloji_perdoruesit] [char](2)       NOT NULL,
        [id_perdoruesit]    [bigint]        NOT NULL,
        [kodi_hash]         [nvarchar](255) NOT NULL,
        [tentativat]        [int]           NOT NULL DEFAULT 0,
        [data_krijimit]     [datetime2](7)  NOT NULL,
        [data_skadimit]     [datetime2](7)  NOT NULL,
        [data_perdorimit]   [datetime2](7)  NULL
    );
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes
               WHERE object_id = OBJECT_ID(N'[{{SCHEMA}}].[verifikimi_otp]') AND name = N'IX_verifikimi_otp_telefoni')
    CREATE NONCLUSTERED INDEX IX_verifikimi_otp_telefoni
        ON [{{SCHEMA}}].[verifikimi_otp] (numri_telefonit, qellimi, data_krijimit);
GO
