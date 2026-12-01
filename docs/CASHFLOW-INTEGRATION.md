# Cashflow inside ERP

Start with [the latest Cashflow report and deployment guide](CASHFLOW-LATEST-20261201.md).
This feature runs inside the existing ERP WAR, using ERP login, port, context path
and role permissions. It does not install the standalone application or replace
ERP users. Graphs navigation is hidden; its routes and pages are retained.

For a local test, first prepare the schema described in the latest guide, verify
the local datasource, and stop any existing ERP process on that port. Then run:

```powershell
mvn clean package
mvn spring-boot:run "-Dspring-boot.run.profiles=dev,cashflow-test"
```

The cashflow-test profile disables scheduled Cashflow reads, PO exports and stock
freezing. It does not provide a datasource or select a Tally company for you.
Do not use it to override a live production installation without the deployment
team's review. No scheduled job is enabled by the steps above.

Open `<ERP-context>/cashflow-analyzer/overview` with an authorized ERP login.
The five Cashflow tables are cashflow_invoices, cashflow_recurring_transactions,
cashflow_tally_sync_status, cashflow_finance_plan_entries and
cashflow_finance_plan_settings. V001/V002 prepare older schemas; V003 adds the
two nullable retention metadata columns. Merging code does not copy standalone
Finance data into ERP.

See [the complete deployment guide](README-CASHFLOW.md) for external settings,
backups, review and rollback. Generated installers, builds and local runtime data
are excluded from Git.
