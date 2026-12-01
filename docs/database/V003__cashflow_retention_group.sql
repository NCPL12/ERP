-- Existing ERP Cashflow installations: retain explicit Tally retention-group metadata.
-- Select the ERP database, back up, then test on a clone. Run V001/V002 first.
-- MySQL DDL auto-commits. These nullable columns do not invent or backfill classification.
SET @cashflow_ddl = IF((SELECT COUNT(*) FROM information_schema.columns
 WHERE table_schema=DATABASE() AND table_name='cashflow_invoices'
 AND column_name='retention_group_member')=0,
 'ALTER TABLE cashflow_invoices ADD COLUMN retention_group_member BOOLEAN NULL',
 'SELECT ''cashflow_invoices.retention_group_member already exists'' AS migration_status');
PREPARE cashflow_stmt FROM @cashflow_ddl;
EXECUTE cashflow_stmt;
DEALLOCATE PREPARE cashflow_stmt;

SET @cashflow_ddl = IF((SELECT COUNT(*) FROM information_schema.columns
 WHERE table_schema=DATABASE() AND table_name='cashflow_invoices'
 AND column_name='retention_balance_only')=0,
 'ALTER TABLE cashflow_invoices ADD COLUMN retention_balance_only BOOLEAN NULL',
 'SELECT ''cashflow_invoices.retention_balance_only already exists'' AS migration_status');
PREPARE cashflow_stmt FROM @cashflow_ddl;
EXECUTE cashflow_stmt;
DEALLOCATE PREPARE cashflow_stmt;
