-- dbo.tenants.domain: allow many NULLs, keep non-NULL domains unique.
-- A plain UNIQUE constraint in SQL Server allows only ONE NULL, so after the first tenant
-- without a domain every POST /auth/company/register failed with
-- "Violation of UNIQUE KEY constraint 'UQ_tenants_domain' ... duplicate key value is (<NULL>)".
-- Re-runnable. Run once on the app DB (dbo only).

-- 1. Drop the old constraint (if it is a UNIQUE constraint)
IF EXISTS (
    SELECT 1 FROM sys.key_constraints
    WHERE name = 'UQ_tenants_domain' AND parent_object_id = OBJECT_ID('dbo.tenants')
)
    ALTER TABLE dbo.tenants DROP CONSTRAINT UQ_tenants_domain;
GO

-- 2. Drop it if it exists as a plain unique index that is not filtered yet
IF EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'UQ_tenants_domain' AND object_id = OBJECT_ID('dbo.tenants') AND has_filter = 0
)
    DROP INDEX UQ_tenants_domain ON dbo.tenants;
GO

-- 3. Filtered unique index: unique only where a domain is set
IF NOT EXISTS (
    SELECT 1 FROM sys.indexes
    WHERE name = 'UQ_tenants_domain' AND object_id = OBJECT_ID('dbo.tenants')
)
    CREATE UNIQUE NONCLUSTERED INDEX UQ_tenants_domain
        ON dbo.tenants (domain)
        WHERE domain IS NOT NULL;
GO
