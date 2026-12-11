# Finance reporting update — 17 November 2026

The local application now provides a detailed Cash Plan Excel workbook, project
names in payables exports, and vendor aging analysis. See the opening README
section for field definitions and update steps.

Validation:

- Full Maven regression suite: 113 tests passed, no failures/errors/skips.
- Seven affected report tests rerun after final Excel wrapping/layout changes:
  passed. Generated Cash Plan workbook opened successfully in Microsoft Excel.
- Packaged app with fresh H2 storage and mock Tally: 67 checks passed, including
  the new downloads, party names, summary/detail reconciliation, vendor detail
  separation and matched payable project names.
- Both aging-page and modal scripts passed vendor/customer behavior checks,
  including selected summary values, party escaping and download query.
- Update script tested on an isolated installation: previous application backup
  created, payload SHA256 matched, H2 data and config unchanged byte-for-byte.
- Release ZIP integrity and PowerShell syntax checks passed.

No production Tally or installed Finance database was changed. Project names
require an unambiguous originating voucher with cost-centre allocations in Tally.
Unavailable, missing and ambiguous mappings are visible in the exported status
column. No project is inferred from vendor names or narration. If a bill spans
multiple cost centres their names share one row and the bill amount is not repeated.

No new database fields or manual SQL migration are needed for these three changes.

Cost Centres source correction: the Excel now uses the same accounting-category
allocation fields as the existing Cost Centres screen. Supplier + originating
bill reference are matched, including New Ref entries in journal/custom vouchers.
Settlement-only references are excluded. The hierarchy supplies Project Name;
the original allocation names and matched Tally voucher are exported separately.
Direct allocations to an existing project/site are recognised as valid.

Project exports always include all payable bills and amounts, even if Tally is
busy or a project is unresolved. The lookup waits up to 60 seconds for another
Tally operation. If unavailable, previously checked project names are preserved
and flagged `Cached - verify` with their original checked time. Rows without a
saved match, ambiguous matches and multiple projects are flagged for review.
The Excel includes `Project Review Flag` and `Project Data Checked` columns.

The automatically created `data/payable-project-cache.json` belongs in normal
application-data backups. Its mappings are scoped to the Tally endpoint and
company, exact supplier, bill reference and invoice date. Successful fresh reads
replace prior mappings, including allocations removed in Tally. No SQL migration
is required. Optional `cashflow.tally.project-export.wait-ms` controls the wait
(default 60000, maximum 120000 milliseconds).

Full regression after this mapping change: 117 tests passed. Final hierarchy
correction: 22 affected/regression tests passed. The live read-only probe recovered
L&T-IISC-Billable for a bill whose earlier narrow field lookup returned no centre.

18 November validation: all 125 regression tests passed with no failures, errors
or skips, including seven persistent-cache, concurrency and failure-fallback
checks. The outstanding-export JavaScript passed its syntax check.

Follow-up exception trace: GST Journal headers without a bill-allocation reference
can identify a project when supplier, invoice reference and date match exactly
(within the existing two-day tolerance), with only one originating voucher.
Journal Against Ref entries and payment headers remain excluded from this fallback.
This fixes Xinergy invoice XINSER/2026/1034 without assigning a settlement project
to Prm Enterprises invoice 016/26-2027. Conflicting originating-voucher matches
remain flagged. All Tally tracing was read-only.

Final journal-header regression: all 128 tests passed, no failures/errors/skips.
