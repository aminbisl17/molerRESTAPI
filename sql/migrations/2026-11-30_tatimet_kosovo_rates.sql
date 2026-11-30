-- ==================================================
-- Kosovo tax rates for dbo.tatimet
-- Run once on the database (dbo schema). Safe to re-run.
-- Requires 2026-11-29_tatimet.sql.
--
-- VERIFY WITH AN ACCOUNTANT / ATK BEFORE USING IN PRODUCTION.
--   TVSH (VAT) standard rate ........ 18%
--   Pension (Trusti), employee ...... 5% of gross
--   Pension (Trusti), employer ...... 5% of gross
--   TAP (personal income tax), monthly, primary employer:
--     0.00   - 250.00  ->  0%
--     250.00 - 450.00  ->  8%
--     450.00 - no limit -> 10%
--   (= annual 0-3,000 / 3,000-5,400 / 5,400+)
--
-- Brackets are progressive: each rate applies only to the part of the
-- taxable income (gross - employee pension) inside that bracket.
-- Treat a bracket as  kufiri_poshtem < income <= kufiri_siperm.
--
-- Not covered by this table design: the reduced 8% VAT rate,
-- and the flat 10% TAP on income from a secondary employer.
-- ==================================================

DECLARE @fillimi DATE = '2026-01-01';

-- TVSH
IF NOT EXISTS (SELECT 1 FROM dbo.tatimet
               WHERE lloji = 'tvsh' AND kufiri_poshtem IS NULL AND data_fillimit = @fillimi)
    INSERT INTO dbo.tatimet (lloji, perqindja, kufiri_poshtem, kufiri_siperm, data_fillimit)
    VALUES ('tvsh', 18.00, NULL, NULL, @fillimi);

-- Pension, employee share
IF NOT EXISTS (SELECT 1 FROM dbo.tatimet
               WHERE lloji = 'pensioni_puntori' AND kufiri_poshtem IS NULL AND data_fillimit = @fillimi)
    INSERT INTO dbo.tatimet (lloji, perqindja, kufiri_poshtem, kufiri_siperm, data_fillimit)
    VALUES ('pensioni_puntori', 5.00, NULL, NULL, @fillimi);

-- Pension, employer share
IF NOT EXISTS (SELECT 1 FROM dbo.tatimet
               WHERE lloji = 'pensioni_punedhenesi' AND kufiri_poshtem IS NULL AND data_fillimit = @fillimi)
    INSERT INTO dbo.tatimet (lloji, perqindja, kufiri_poshtem, kufiri_siperm, data_fillimit)
    VALUES ('pensioni_punedhenesi', 5.00, NULL, NULL, @fillimi);

-- TAP brackets (monthly)
IF NOT EXISTS (SELECT 1 FROM dbo.tatimet
               WHERE lloji = 'tap' AND kufiri_poshtem = 0.00 AND data_fillimit = @fillimi)
    INSERT INTO dbo.tatimet (lloji, perqindja, kufiri_poshtem, kufiri_siperm, data_fillimit)
    VALUES ('tap', 0.00, 0.00, 250.00, @fillimi);

IF NOT EXISTS (SELECT 1 FROM dbo.tatimet
               WHERE lloji = 'tap' AND kufiri_poshtem = 250.00 AND data_fillimit = @fillimi)
    INSERT INTO dbo.tatimet (lloji, perqindja, kufiri_poshtem, kufiri_siperm, data_fillimit)
    VALUES ('tap', 8.00, 250.00, 450.00, @fillimi);

IF NOT EXISTS (SELECT 1 FROM dbo.tatimet
               WHERE lloji = 'tap' AND kufiri_poshtem = 450.00 AND data_fillimit = @fillimi)
    INSERT INTO dbo.tatimet (lloji, perqindja, kufiri_poshtem, kufiri_siperm, data_fillimit)
    VALUES ('tap', 10.00, 450.00, NULL, @fillimi);
GO

SELECT lloji, perqindja, kufiri_poshtem, kufiri_siperm, data_fillimit, data_mbarimit
FROM dbo.tatimet
ORDER BY lloji, kufiri_poshtem;
