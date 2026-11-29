-- ==================================================
-- Tax settings per company + central tax rates
-- Run once on the database (dbo schema). Safe to re-run.
-- ==================================================

-- 1. Company flags on dbo.companyauth
--    tvsh_enabled    = company charges VAT (TVSH) on services
--    payroll_enabled = company withholds pension + TAP from wages
IF COL_LENGTH('dbo.companyauth', 'tvsh_enabled') IS NULL
    ALTER TABLE dbo.companyauth
        ADD tvsh_enabled BIT NOT NULL
            CONSTRAINT DF_companyauth_tvsh_enabled DEFAULT 0;
GO

IF COL_LENGTH('dbo.companyauth', 'payroll_enabled') IS NULL
    ALTER TABLE dbo.companyauth
        ADD payroll_enabled BIT NOT NULL
            CONSTRAINT DF_companyauth_payroll_enabled DEFAULT 0;
GO

-- 2. One company account per tenant (the tenant lookup joins on TenantId).
--    Fails if duplicates already exist: remove them first.
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'UQ_companyauth_tenant'
      AND object_id = OBJECT_ID('dbo.companyauth')
)
    ALTER TABLE dbo.companyauth
        ADD CONSTRAINT UQ_companyauth_tenant UNIQUE (TenantId);
GO

-- 3. Tax rates, shared by all tenants (set by law)
--    lloji: 'tvsh', 'pensioni_puntori', 'pensioni_punedhenesi', 'tap'
--    Flat rates (tvsh, pension): one row, bracket limits NULL.
--    TAP: one row per bracket (kufiri_poshtem .. kufiri_siperm, NULL = no upper limit).
--    When the law changes: set data_mbarimit on the old rows and insert new ones.
IF OBJECT_ID('dbo.tatimet', 'U') IS NULL
    CREATE TABLE dbo.tatimet (
        id              BIGINT IDENTITY(1,1) PRIMARY KEY,
        lloji           VARCHAR(30)    NOT NULL
            CONSTRAINT CK_tatimet_lloji
                CHECK (lloji IN ('tvsh', 'pensioni_puntori', 'pensioni_punedhenesi', 'tap')),
        perqindja       DECIMAL(5,2)   NOT NULL
            CONSTRAINT CK_tatimet_perqindja CHECK (perqindja BETWEEN 0 AND 100),
        kufiri_poshtem  DECIMAL(12,2)  NULL,
        kufiri_siperm   DECIMAL(12,2)  NULL,
        data_fillimit   DATE           NOT NULL,
        data_mbarimit   DATE           NULL,
        data_krijimit   DATETIME2      NOT NULL
            CONSTRAINT DF_tatimet_data_krijimit DEFAULT SYSUTCDATETIME(),
        CONSTRAINT CK_tatimet_kufijte
            CHECK (kufiri_siperm IS NULL OR kufiri_poshtem IS NULL OR kufiri_siperm > kufiri_poshtem),
        CONSTRAINT CK_tatimet_datat
            CHECK (data_mbarimit IS NULL OR data_mbarimit >= data_fillimit),
        CONSTRAINT UQ_tatimet UNIQUE (lloji, kufiri_poshtem, data_fillimit)
    );
GO

-- 4. Every tenant DB user must be able to read the rates, because tenant
--    connections run as <schema>_user. Repeat for each tenant, e.g.:
-- GRANT SELECT ON dbo.tatimet TO moler_test_user;
GO

-- 5. Rates: fill in the official values (confirm with an accountant), e.g.:
-- INSERT INTO dbo.tatimet (lloji, perqindja, kufiri_poshtem, kufiri_siperm, data_fillimit)
-- VALUES ('tvsh', <rate>, NULL, NULL, '2026-01-01');
