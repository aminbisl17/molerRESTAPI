-- ==================================================
-- Per-company tax rates on dbo.companyauth
-- NULL = use the legal rate from dbo.tatimet.
-- Changed by PATCH /company/me. Run once on the database (dbo). Safe to re-run.
-- Run BEFORE deploying v0.2.13: tax calculations read these columns.
-- ==================================================

IF COL_LENGTH('dbo.companyauth', 'tvsh_perqindja') IS NULL
    ALTER TABLE dbo.companyauth
        ADD tvsh_perqindja DECIMAL(5,2) NULL
            CONSTRAINT CK_companyauth_tvsh_perqindja
                CHECK (tvsh_perqindja BETWEEN 0 AND 100);
GO

IF COL_LENGTH('dbo.companyauth', 'pensioni_puntori_perqindja') IS NULL
    ALTER TABLE dbo.companyauth
        ADD pensioni_puntori_perqindja DECIMAL(5,2) NULL
            CONSTRAINT CK_companyauth_pensioni_puntori_perqindja
                CHECK (pensioni_puntori_perqindja BETWEEN 0 AND 100);
GO

IF COL_LENGTH('dbo.companyauth', 'pensioni_punedhenesi_perqindja') IS NULL
    ALTER TABLE dbo.companyauth
        ADD pensioni_punedhenesi_perqindja DECIMAL(5,2) NULL
            CONSTRAINT CK_companyauth_pensioni_punedhenesi_perqindja
                CHECK (pensioni_punedhenesi_perqindja BETWEEN 0 AND 100);
GO
