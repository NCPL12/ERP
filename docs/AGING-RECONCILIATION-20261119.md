# Aging screen and Excel reconciliation

The previous Aging table and main Excel report omitted future-due bills. They
also excluded retention, while overview tiles included it. Aging now retains
current, overdue and undated normal bills, with retention in a separate collection.
All not-yet-due bills (including due today) are included in 0-30, as requested.
The separate Current card, filter and Excel column have been removed.

The first sheet, Tile Reconciliation, shows 0-30 + 31-and-older + Undated normal
balances + Retention = Selected view total. Adding balances excluded by date
filters gives the full tile total from the same repository snapshot. Excluded
rows are not forced into the selected date range. Missing dates stay missing.
Customer/vendor normal detail and retention sheets remain separate. The screen
provides Undated, Retention and aging-range tabs and exact reconciliation
amounts. No SQL migration, new configuration or account reset is needed.

Ranges: 0-30, 31-60, 61-90, 91-120, 121-150, 151-180, 181-360, 361-720,
721-1200 days, plus an above-1200 bucket to retain older balances. One backend
definition drives detail labels and Excel columns; the cards and charts use the
same returned range amounts. All not-yet-due bills are in 0-30. All boundary endpoints
and older balances are covered by regression tests.

GST is enriched from exact Tally party ledgers using selected fields only.
The current party-master GST is shown with a checked timestamp and source/status;
missing, invalid and ambiguous registrations are flagged. No number is inferred
from another party or retention ledger. A cache scoped to endpoint/company at
data/party-gst-cache.json preserves saved registrations when Tally is unavailable,
with an explicit cached warning. Ordinary application-data backups include it.
No database columns, SQL migration or Tally writes are required.

Validation: all 140 Java tests passed. All 75 isolated packaged-app checks passed,
including API/Excel equality to retention-inclusive tiles and filter exclusions.
Both customer and vendor exports on a copied local H2 snapshot also produced
zero reconciliation differences. Invoice synchronization stayed disabled. GST enrichment uses a read-only party-ledger lookup or its saved cache. Workbooks were imported
and all changed layouts rendered and reviewed. The renderer displays an empty GST
shared-string cell as its internal string index; raw XLSX verification confirmed
the exported GST cells are empty, not those numbers. No production server update
or fresh production data reconciliation was performed during development.
