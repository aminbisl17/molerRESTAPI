-- Permanently deletes ONE tenant (same steps as TenantService.deleteTenant).
-- Run in SSMS on the app database (moler). Set both variables to the SAME schema name.
-- Everything in the schema is lost. Step 2 (drop the login) must run on master.

DECLARE @SchemaName SYSNAME = N'<schema_name>';   -- e.g. moleri_endrit_x7q2
DECLARE @Confirm    SYSNAME = N'<schema_name>';   -- type it again to confirm

SET XACT_ABORT ON;
SET NOCOUNT ON;

IF @SchemaName <> @Confirm
    THROW 50001, 'Confirmation does not match the schema name.', 1;

IF @SchemaName IN (N'dbo', N'sys', N'guest', N'INFORMATION_SCHEMA') OR @SchemaName LIKE N'db[_]%'
    THROW 50002, 'Refusing to drop a protected schema.', 1;

DECLARE @TenantId BIGINT = (SELECT id FROM dbo.tenants WHERE schema_name = @SchemaName);
IF @TenantId IS NULL
    THROW 50003, 'No dbo.tenants row for this schema.', 1;

IF SCHEMA_ID(@SchemaName) IS NOT NULL AND EXISTS (
    SELECT 1 FROM sys.foreign_keys fk
    WHERE fk.referenced_object_id IN (SELECT object_id FROM sys.objects WHERE schema_id = SCHEMA_ID(@SchemaName))
      AND OBJECT_SCHEMA_NAME(fk.parent_object_id) <> @SchemaName)
    THROW 50004, 'Another schema has foreign keys into this schema. Aborting.', 1;

DECLARE @s NVARCHAR(MAX), @q NVARCHAR(300) = QUOTENAME(@SchemaName);

BEGIN TRANSACTION;

IF SCHEMA_ID(@SchemaName) IS NOT NULL
BEGIN
    -- 1. Foreign keys
    SET @s = N'';
    SELECT @s += N'ALTER TABLE ' + @q + N'.' + QUOTENAME(OBJECT_NAME(parent_object_id))
              + N' DROP CONSTRAINT ' + QUOTENAME(name) + N';' + CHAR(10)
    FROM sys.foreign_keys WHERE schema_id = SCHEMA_ID(@SchemaName);
    EXEC sys.sp_executesql @s;

    -- 2. Temporal tables: versioning off
    SET @s = N'';
    SELECT @s += N'ALTER TABLE ' + @q + N'.' + QUOTENAME(name) + N' SET (SYSTEM_VERSIONING = OFF);' + CHAR(10)
    FROM sys.tables WHERE schema_id = SCHEMA_ID(@SchemaName) AND temporal_type = 2;
    EXEC sys.sp_executesql @s;

    -- 3. Views, procedures, functions, tables (triggers go with their tables), synonyms, sequences
    SET @s = N'';
    SELECT @s += CASE type
                    WHEN 'V'  THEN N'DROP VIEW '
                    WHEN 'P'  THEN N'DROP PROCEDURE '
                    WHEN 'U'  THEN N'DROP TABLE '
                    WHEN 'SN' THEN N'DROP SYNONYM '
                    WHEN 'SO' THEN N'DROP SEQUENCE '
                    ELSE N'DROP FUNCTION '
                 END + @q + N'.' + QUOTENAME(name) + N';' + CHAR(10)
    FROM sys.objects
    WHERE schema_id = SCHEMA_ID(@SchemaName)
      AND type IN ('V', 'P', 'U', 'FN', 'IF', 'TF', 'SN', 'SO')
    ORDER BY CASE type WHEN 'V' THEN 1 WHEN 'P' THEN 2 WHEN 'U' THEN 3 WHEN 'SN' THEN 5 WHEN 'SO' THEN 6 ELSE 4 END;
    EXEC sys.sp_executesql @s;

    -- 4. User-defined types
    SET @s = N'';
    SELECT @s += N'DROP TYPE ' + @q + N'.' + QUOTENAME(name) + N';' + CHAR(10)
    FROM sys.types WHERE schema_id = SCHEMA_ID(@SchemaName) AND is_user_defined = 1;
    EXEC sys.sp_executesql @s;

    -- 5. Schema
    SET @s = N'DROP SCHEMA ' + @q + N';';
    EXEC sys.sp_executesql @s;
END

-- 6. DB user
SET @s = N'DROP USER IF EXISTS ' + QUOTENAME(@SchemaName + N'_user') + N';';
EXEC sys.sp_executesql @s;

-- 7. dbo rows (children first: this was the FK_companyauth_codes_companyauth error)
DELETE c
FROM dbo.companyauth_codes c
INNER JOIN dbo.companyauth a ON a.Id = c.CompanyAuthId
WHERE a.TenantId = @TenantId;

IF OBJECT_ID(N'dbo.oferta_linket', N'U') IS NOT NULL
    DELETE FROM dbo.oferta_linket WHERE tenant_id = @TenantId;

DELETE FROM dbo.companyauth WHERE TenantId = @TenantId;
DELETE FROM dbo.tenants     WHERE id = @TenantId;

COMMIT TRANSACTION;

PRINT N'Deleted tenant ' + CAST(@TenantId AS NVARCHAR(20)) + N' (' + @SchemaName + N').';
PRINT N'Now run on master:  DROP LOGIN ' + QUOTENAME(@SchemaName + N'_user') + N';';
GO

-- Step 2, connected to the master database (Azure SQL: new query window on master):
-- DROP LOGIN [<schema_name>_user];
