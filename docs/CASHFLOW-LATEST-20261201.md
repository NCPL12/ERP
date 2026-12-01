# Latest Cashflow reports in ERP

Branch: `features/cashflow-latest-20261201`, targeting `development`.
The branch brings the existing ERP Cashflow integration from main (`07bd3b8`)
into development (`e3a5783`) and adds the latest local Finance reports. It does
not merge unrelated main-branch ERP changes or replace ERP's login.

## Included behavior

- Graphs navigation is hidden by CSS. Pages, routes and scripts remain present.
- Overview receivable/payable tiles include retention. Normal detail tables,
  normal exports and normal Finance Cash Plan exclude retention; retention
  remains separately selectable and exported.
- Retention follows the Tally retention-group hierarchy, including separately
  labelled unallocated retention ledger balances with no invented invoice/date.
- Customer and vendor aging use overdue days from the saved due date. The first
  0–30 bucket also includes all not-yet-due bills and bills due today, as requested.
  There is no separate Current filter/card/Excel column. Remaining ranges are
  31–60, 61–90, 91–120, 121–150, 151–180, 181–360, 361–720, 721–1200 and above 1200.
- Aging screens and Excel reconcile normal aging, undated balances and separate
  retention to the main tile from the same invoice population. Date filters
  retain their own scope; excluded balances are shown in the reconciliation.
- GST comes from the exact Tally party ledger, with source/check status and an
  explicit cached warning when appropriate. Missing or ambiguous GST is flagged.
- Detailed Cash Plan Excel includes party/bill names, monthly amounts, manual
  rows, commissioning splits and separate retention data.
- Payables Excel includes project/cost-centre names and source/status/review
  columns. Unresolved or cached mappings are flagged; no bill is silently removed
  or assigned a project by guesswork.
- Payment-term/commissioning splits affect Finance Cash Plan only. Amounts
  without a collection date remain outside monthly totals and are shown separately.

No further aging-basis change was made after the discussion handoff. The range
is not invoice-date age or a historical accounting snapshot. Two independent
browser API calls can still straddle a background sync; an individual aging
response reconciles its own snapshot and does not invent historical balances.

## Deploy and configure

1. Review and merge the PR into `development`. Back up the target ERP database,
   deployed WAR, configuration and runtime `data` folder before installing.
2. Use `docs/database/V001__cashflow_tables.sql` for the five Cashflow tables and
   `V002__cashflow_existing_columns.sql` for older installations. Run the repeatable
   `V003__cashflow_retention_group.sql` for the two nullable retention columns.
   Fresh V001 tables already contain those columns. Select the intended database;
   MySQL DDL auto-commits. Existing rows are neither deleted nor reclassified.
3. Keep the existing ERP datasource and login. Do not install the standalone
   bootstrap, H2 installer, user-management replacement or standalone security chain.
   Keep `cashflow.standalone=false`. ERP admin/super-admin or
   `CASHFLOW_ANALYZER_VIEW` authority is required; grant Cashflow view through the
   existing role-permission UI for other authorized users. ERP CSRF remains required.
4. Configure the actual Tally endpoint and exact company externally:

   ```properties
   cashflow.standalone=false
   cashflow.tally.server.url=http://<TALLY-HOST>:9000
   cashflow.tally.company-name=<exact loaded company name>
   cashflow.tally.sync.enabled=false
   tally.po.sync.enabled=false
   ```

   Keep both sync jobs disabled during initial deployment checks. The PO setting
   is shown to prevent a review session from inadvertently enabling PO writes;
   this branch does not change its schedule or existing production configuration.
   Enable Cashflow's read-only synchronization only after confirming the target
   company. Tally must be reachable from the ERP process, not just the user's browser.
5. Build with the project's Java 8-compatible toolchain using `mvn clean package`.
   Deploy the complete ERP WAR using the existing Tomcat process and restart ERP.
   Refresh the browser so it loads the updated CSS/JS.
6. Log into ERP and open `<ERP-context>/cashflow-analyzer/overview` from the new
   Cashflow menu. Check that Graphs is hidden, ERP pages still render normally,
   customer/vendor aging downloads reconcile, and Cash Plan/payables exports
   include party/project data. Compare a fresh approved Tally snapshot after sync;
   old imported rows retain their previous metadata until refreshed.

Runtime caches `data/payable-project-cache.json` and `data/party-gst-cache.json`
are scoped to endpoint/company. Back them up with runtime data and ensure the
ERP service account can write that directory. No credentials, caches, workbooks,
installers, WARs, ZIPs or production data are included in this feature commit.

The classpath `cash-plan-payment-terms.json` is an empty rule list so a new ERP
installation works without a laptop-specific configuration file. Existing
Finance-approved overrides can be supplied externally through
`cashflow.finance-plan.payment-terms-file`. Automatic narration rules remain
scoped to the exact matched Tally invoice and Finance Cash Plan. Preserve
`data/cash-plan-payment-term-cache.json` with runtime backups as well.

## Rollback and validation

Restore the previous WAR/config and preserved data folder if rollback is needed.
The two additional nullable columns can remain; do not delete Finance rows.
Do not drop the Cashflow tables as a routine rollback.

Tests run with mocks and isolated in-memory H2 databases. Production Tally and
ERP data are not used. Integration checks cover ERP login/CSRF, template routing,
retention persistence, aging reconciliation and export endpoints. This is source
delivery for developer review, not a claim of production deployment or acceptance.

Validation on 1 December 2026: all 185 relevant Java tests passed with no test
failures, errors or skips. JavaScript syntax checks passed for 13 static files
and 20 inline scripts. Standalone-only login/bootstrap and removed-page tests
are not imported into ERP; ERP-specific role, CSRF and retained-page tests are
included instead. The legacy full-ERP H2 mappings log table-drop messages during
test shutdown; those concern the isolated test database, not a production server.
