# Input Validation, SQL Injection and XSS Test Report

**Date:** 2026-12-17<br>
**Branch:** `feature/codex-current`<br>
**Environment:** isolated MySQL 8.4 test container (tmpfs, random local port, no shared volumes); browser tests use the local test backend and built frontend. No production system or data was accessed. No production code was changed in this round.

## Scope and method

Selected existing API, validation, and export tests, then added a focused real-browser stored/reflected XSS case because the prior SSR-only test did not exercise the rendered UI. Inputs were sent to household search, report filters/exports, account registration, and apartment validation. Database counts/state and generated XLSX cell types/values were checked where applicable.

## Test cases

| ID | Test | Expected | Actual | Status |
|---|---|---|---|---|
| IV-01 | Apartment invalid fields and boundaries — `ApartmentValidationTests` | Reject blank/invalid codes, wrong field types, out-of-range values and excess precision; accept exact documented boundaries | 27 parameterized and boundary cases passed | PASS |
| IV-02 | Registration invalid/blank values and phone formats — `RegistrationTests#invalidInputsAreRejected+phoneNumberIsRequiredValidAndUnique` | Reject missing, blank, malformed and invalid-length inputs without creating an account | HTTP 400 for invalid submissions; duplicate phone remains rejected | PASS |
| IV-03 | Apartment malformed list/write requests — `ApartmentApiTests#listAndMalformedRequestsUseContract+invalidWritesDoNotChangePersistedData` | Reject invalid pagination/sort/body/write fields and preserve stored state | Both selected tests passed; invalid writes left persisted data unchanged | PASS |
| IV-04 | Household search filter validation — `HouseholdSearchTests` | Treat values literally; reject invalid/repeated filters and preserve correct counts/pages | 2 tests passed | PASS |
| IV-05 | SQL injection in report/search/export filters — `ReportingIntegrationTests#searchAndExportFiltersTreatSqlPayloadAsLiteral` | SQL-looking search stays literal; malformed numeric IDs are rejected; no data changes | Debt/resident exports returned only the expected rows; receivables returned no matches; invalid IDs returned 400; payment/obligation counts unchanged | PASS |
| IV-06 | Statistics query validation — `ReportingIntegrationTests#validationAndPermissionsAreEnforcedAtBackend` | Reject invalid dates, reversed ranges, unknown grouping/status, negative IDs and repeated parameters | Invalid inputs returned 400; selected valid report endpoints remained available to authorized roles | PASS |
| IV-07 | Excel Formula Injection across debt, contribution and resident exports — `ReportingIntegrationTests#excelFormulaInjectionIsNeutralizedAcrossAllExports` | Formula prefixes must be emitted as text, neutralized, and not evaluated | `=`, `+`, `-`, `@`, leading tab, and CR/LF cases were strings with the expected escaped values in all three exports | PASS |
| IV-08 | Stored XSS in household head name — `ApartmentBrowserTests#browserStoredAndReflectedXssRemainInert` | Persisted payload displays as escaped text; event handler never executes | Browser found escaped text, no matching active `<img>` element, and execution flag stayed false | PASS |
| IV-09 | Reflected XSS through household search — same focused browser test | Search payload does not create executable markup or run an event handler | Empty result displayed; no injected `<svg onload>` appeared and execution flag stayed false | PASS |
| IV-10 | Existing SSR XSS regression — `frontend/tests/xss.test.mjs` | User-provided name is rendered as text | 1 test passed | PASS |
| IV-11 | Full unrelated browser CRUD/statistics flows attempted during exploration | Existing full flows complete | The broad CRUD run failed waiting for an apartment row before its XSS section; the statistics browser flow failed its amount-text wait. These failures are outside the focused security cases and are not represented as security-test passes | FAIL |

## Execution evidence

The isolated MySQL validation/injection run completed **36 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests 'ApartmentValidationTests,RegistrationTests#invalidInputsAreRejected+phoneNumberIsRequiredValidAndUnique,ApartmentApiTests#listAndMalformedRequestsUseContract+invalidWritesDoNotChangePersistedData,HouseholdSearchTests,ReportingIntegrationTests#validationAndPermissionsAreEnforcedAtBackend+searchAndExportFiltersTreatSqlPayloadAsLiteral+excelFormulaInjectionIsNeutralizedAcrossAllExports'
```

Focused browser XSS test completed **1/1 PASS** on isolated MySQL:

```powershell
$env:APARTMENTS_UI_DIST = (Resolve-Path .\frontend\dist).Path
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests 'ApartmentBrowserTests#browserStoredAndReflectedXssRemainInert'
```

Additional checks: `npm.cmd run build` **PASS**; `npm.cmd run lint -- tests/browser-smoke.mjs` **PASS**; `node --check .\frontend\tests\browser-smoke.mjs` **PASS**; from `frontend`, `node --test .\tests\xss.test.mjs` **1/1 PASS**. Every MySQL container created by these test runs was stopped/removed by the runner and verified absent.

## Findings and residual coverage

The Final Review regression included the existing input and workbook checks. All four Edge cases passed, including the focused XSS case. The IV-11 failures remain recorded in the original test table. [Regression report](REGRESSION_TEST_REPORT.md)

**No confirmed exploitable input-validation, SQL injection, stored/reflected XSS, or Excel Formula Injection issue was observed in the tested scope.** Production code was not changed.

Remaining coverage gaps: SQL injection cases do not enumerate every dynamic query endpoint; browser XSS covers household head-name/search rendering rather than every user-controlled field and page; workbook checks cover tested report rows/cells rather than every exported column in a spreadsheet application. The follow-up for the two broader browser flows is recorded in [the bug fix report](BUG_FIX_REPORT.md) and [the regression report](REGRESSION_TEST_REPORT.md).

## Relevant files

- [ReportingIntegrationTests.java](../backend/src/test/java/vn/bluemoon/reporting/ReportingIntegrationTests.java)
- [HouseholdSearchTests.java](../backend/src/test/java/vn/bluemoon/resident/HouseholdSearchTests.java)
- [ApartmentValidationTests.java](../backend/src/test/java/vn/bluemoon/resident/ApartmentValidationTests.java)
- [RegistrationTests.java](../backend/src/test/java/vn/bluemoon/RegistrationTests.java)
- [ApartmentApiTests.java](../backend/src/test/java/vn/bluemoon/resident/ApartmentApiTests.java)
- [ApartmentBrowserTests.java](../backend/src/test/java/vn/bluemoon/resident/ApartmentBrowserTests.java)
- [browser-smoke.mjs](../frontend/tests/browser-smoke.mjs)
- [xss.test.mjs](../frontend/tests/xss.test.mjs)
- [Test-ApartmentsMySql.ps1](../scripts/Test-ApartmentsMySql.ps1)
