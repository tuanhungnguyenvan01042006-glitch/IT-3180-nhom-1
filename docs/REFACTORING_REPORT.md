# Refactoring report

## Excel report refactoring

### Scope

Refactored the Excel report implementation without changing its HTTP endpoints, public `ExcelReportService` method signatures, database queries, report columns, or workbook formatting.

### Changes

- `backend/src/main/java/vn/bluemoon/reporting/ExcelReportService.java` is now a read-only facade delegating debt, contribution, and resident exports to dedicated generators.
- Added `DebtExcelReportGenerator.java`, `ContributionExcelReportGenerator.java`, and `ResidentExcelReportGenerator.java` to keep each report's query, filtering, row mapping, and sheet generation together.
- Added `ExcelReportWorkbook.java` for the shared workbook lifecycle, header styles, column sizing, date/money/text cell writing, LIKE escaping, text sanitization, serialization, and existing report-specific error wrapping.
- Kept the resident report's two-sheet output and resident/change label mapping in its generator.

### Verification

Both runs used the repository's isolated MySQL runner, not H2:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests ReportingIntegrationTests
```

| Run | Database | Tests | Result |
|---|---|---:|---|
| Before refactor | Isolated MySQL 8.4.13; Flyway migrated schema through V19 | 12; 0 failures; 0 errors; 1 skipped | PASS — `BUILD SUCCESS` |
| After refactor | Isolated MySQL 8.4.13; Flyway migrated schema through V19 | 12; 0 failures; 0 errors; 1 skipped | PASS — `BUILD SUCCESS` |

The skipped test is `browserStatisticsAndContributionWorkflow`, gated by `APARTMENTS_UI_DIST`; that browser flow was not verified in these runs.

The executed suite exercised the report API and exports, including debt and contribution filters, exact decimal text, formula-safe Unicode text, workbook style count, current residence selection, and omission of identity numbers. No migration or database schema changes were made.

### Result

The same reporting integration suite passed before and after the refactor with identical counts. API signatures, report data contract, and formatting remain unchanged according to the exercised integration assertions. Browser-level verification remains outstanding because the UI distribution path was not configured.

## HouseholdPage refactoring

### Scope

Separated household list and create/search dialog presentation from `HouseholdPage`; kept its CSS, API calls, page layout, and business rules unchanged.

### Changes

- `frontend/src/households/HouseholdPage.tsx` remains the page orchestrator and supplies state/actions to the extracted components.
- Added `HouseholdList.tsx`, `HouseholdSearchDialog.tsx`, and `HouseholdCreateDialog.tsx` for their respective presentation responsibilities.
- Added `householdPageModel.ts` with `createHouseholdCloseCommand` to build the Vietnam-effective date, normalized reason, expected versions, request path, and stable signature used for idempotent close requests.
- Added a regression test in `frontend/tests/households.test.mjs` before changing the production page code.

### Verification

Commands were run from `frontend`:

```powershell
node --test tests/households.test.mjs tests/sprint02.test.mjs tests/changes.test.mjs
npm.cmd run lint
npm.cmd run build
```

| Run | Tests | Result |
|---|---:|---|
| Before refactor | 9; 0 failures | PASS |
| After refactor, including the added close-command test | 10; 0 failures | PASS |
| Lint | — | PASS |
| TypeScript/Vite build | — | PASS |

The new test was added before implementation; it failed while the extracted model module was not yet present, then passed after implementation. No browser interaction or visual check was run. The refactor moved existing markup without changing CSS or introducing a new interaction.

### Result

The related household/resident-change tests passed before and after, and the post-refactor lint and build passed. Existing validation/API tests and the extracted close-command behavior are covered; component interactions were not independently exercised in a browser.

## PaymentPage refactoring

### Scope

Separated payment presentation components from `PaymentPage` while preserving its API calls, financial validation, idempotency handling, markup, CSS classes, and user-facing labels.

### Changes

- `frontend/src/payments/PaymentPage.tsx` remains responsible for loading receivables/history, payment submission, adjustment/cancellation, receipt retrieval/printing, and orchestration.
- Added `PaymentEntryDialog.tsx` for the payment-entry dialog and its native dialog lifecycle; added `ReceivableFiltersDialog.tsx` for receivable filters; moved the receivable table into `ReceivableList.tsx`.
- Added `PaymentReceipt.tsx` and `PaymentIcon.tsx` for receipt and icon presentation. Moved `formatRecordedAt` into `paymentApi.ts` alongside the existing display formatters.
- Updated `paymentApi.ts` to use the explicit `../api.ts` import extension so the repository's Node test runner can load the existing API module directly; this does not change the Vite runtime contract.
- Added `frontend/tests/payment-page.test.mjs` before refactoring to cover exact-decimal partial-payment validation, preservation of decimal strings and idempotency key on writes, and mandatory-source history filters.

### Verification

Commands were run from `frontend`:

```powershell
node --test tests/payment-page.test.mjs tests/fees.test.mjs
npm.cmd test
npm.cmd run lint
npm.cmd run build
```

| Run | Tests | Result |
|---|---:|---|
| Before refactor (new payment tests plus fee regression test) | 4; 0 failures | PASS |
| After refactor (same targeted set) | 4; 0 failures | PASS |
| Full frontend suite after refactor | 27; 0 failures | PASS |
| Lint | — | PASS |
| TypeScript/Vite production build | — | PASS |

No component-rendering test framework is configured in the frontend, so the new tests verify the payment API/model contracts rather than DOM interactions. No browser-level visual or interaction check was run.

### Result

Payment entry, receivable filters/list, receipt presentation, and icons now have separate presentation components. The same targeted tests passed before and after; the complete frontend suite, lint, and production build also passed after refactoring. Payment adjustment and history workflows remain orchestrated by `PaymentPage`; no API, database, or backend changes were made for this refactor.

## Statistics report model

`UnifiedStatisticsPage.tsx` now imports `getReportRows`, `outstanding`, `minorUnits`, `sumMoney` and the row type from `frontend/src/statistics/statisticsReportModel.ts`. The extraction preserved the calculations, grouping rules and page call sites. Node can import the model directly without loading React or a browser.

The recorded post-refactor run passed all 12 frontend unit cases and the TypeScript `--noEmit` check. Cases UI-07 through UI-10 verify exact decimal totals, building-wide rows, household obligations and voluntary totals with cancelled receipts excluded. A separate pre-extraction baseline was not recorded. [Unit test evidence](UNIT_TEST_REPORT.md#kết-quả-lần-chạy-cuối)
