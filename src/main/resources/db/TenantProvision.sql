-- ==================================================
-- Tenant provisioning: schema + database user + permissions.
-- Run by TenantService.registerCompany BEFORE TenantTemplate.sql,
-- inside one transaction on the app's own database.
--
-- The server login [{{SCHEMA}}_user] is created before this, in the
-- master database (Azure SQL: CREATE LOGIN only works there, outside a
-- transaction). This script maps a database user to that login.
--
-- The app itself never logs in as this user: it runs
-- EXECUTE AS USER = '<schema>_user' on each connection
-- (SchemaMultiTenantConnectionProvider).
--
-- Placeholder (replaced in Java): {{SCHEMA}}
-- Batches are separated by GO on its own line.
-- ==================================================

CREATE SCHEMA [{{SCHEMA}}] AUTHORIZATION [dbo];
GO

CREATE USER [{{SCHEMA}}_user] FOR LOGIN [{{SCHEMA}}_user]
    WITH DEFAULT_SCHEMA = [{{SCHEMA}}];
GO

-- Full data access to its own schema only
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE
    ON SCHEMA::[{{SCHEMA}}] TO [{{SCHEMA}}_user];
GO

-- Shared tax rates (Tatim entity, read through Hibernate as the tenant user).
-- Requires sql/migrations/2026-11-29_tatimet.sql to have been run.
GRANT SELECT ON [dbo].[tatimet] TO [{{SCHEMA}}_user];
GO
