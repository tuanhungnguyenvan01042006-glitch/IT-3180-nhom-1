# Session Management and CSRF Test Report

**Date:** 2026-12-17<br>
**Branch:** `feature/codex-current`<br>
**Environment:** isolated MySQL 8.4 test container (tmpfs, random local port, no shared volumes). No production system or data was accessed. No production code was changed in this round.

## Scope and method

Used focused Spring Boot HTTP integration tests with real test sessions and CSRF tokens. Verified cookie flags, session-ID rotation/replay, expiry, logout/password-change invalidation, and missing/forged/cross-session tokens. Database state was checked after rejected mutations. A one-minute test timeout was used because the servlet session timeout setting has minute-level granularity; application configuration remains 30 minutes.

## Test cases

| ID | Test | Expected | Actual | Status |
|---|---|---|---|---|
| SC-01 | Development cookie flags — `AccountSecurityTests#authenticationAuthorizationCsrfAndPasswordChange` | `HttpOnly`, `SameSite=Lax`; no `Secure` under the development override | Cookie matched the expected development flags | PASS |
| SC-02 | Secure cookie override — `SessionSecurityTests#secureCookieSessionFixationReplayAndTimeout` | `HttpOnly`, `SameSite=Lax`, and `Secure` when configured | All flags present with the secure test override | PASS |
| SC-03 | Session fixation and pre-login ID replay | Login rotates the session ID; previous ID cannot authenticate | ID changed; replay returned 401 | PASS |
| SC-04 | Session timeout | Expired session cannot access an authenticated endpoint | After the isolated 1-minute test timeout, the old session returned 401 | PASS |
| SC-05 | Missing, forged and cross-session CSRF on profile update | Reject with 403 and do not modify profile data | Requests returned 403; profile remained unchanged | PASS |
| SC-06 | Missing/forged CSRF on logout and password change | Reject with 403; do not invalidate/change the authenticated account | Requests returned 403; session, password hash and auth version remained unchanged | PASS |
| SC-07 | Valid password change and logout | Revoke existing sessions after password change/logout | Current and second session returned 401 after password change; session returned 401 after logout | PASS |
| SC-08 | CSRF on contribution write | Reject invalid token without recording payment | Missing/forged token returned 403; payment count unchanged | PASS |
| SC-09 | Production deployment cookie/timeout configuration | Verify effective flags and expiry in the actual production profile/deployment | No separate production profile/deployment configuration was available to test; only the property override was verified | SKIPPED |

## Execution evidence

Authentication/CSRF plus session tests completed **2 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests 'AccountSecurityTests#authenticationAuthorizationCsrfAndPasswordChange,SessionSecurityTests'
```

The contribution-CSRF case was run with the validation/export integration cases; that selected MySQL run completed **36 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests 'ApartmentValidationTests,RegistrationTests#invalidInputsAreRejected+phoneNumberIsRequiredValidAndUnique,ApartmentApiTests#listAndMalformedRequestsUseContract+invalidWritesDoNotChangePersistedData,HouseholdSearchTests,ReportingIntegrationTests#validationAndPermissionsAreEnforcedAtBackend+searchAndExportFiltersTreatSqlPayloadAsLiteral+excelFormulaInjectionIsNeutralizedAcrossAllExports'
```

The test runner used ephemeral MySQL containers with no shared volumes and removed them in `finally`; all containers created for this round were verified stopped/removed.

## Final Review follow-up

The final isolated MySQL run passed both `SessionSecurityTests` with the packaged `production` profile alongside `local-demo`. The regression tests check the Secure, HttpOnly and SameSite flags, rotation, expiry and cookie-only tracking. The production check confirms that the demo bootstrap bean is absent, the two demo accounts are absent, and the three documentation URLs return 404. Demo accounts are for a disposable loopback MySQL database only. [Regression run](REGRESSION_TEST_REPORT.md)

## Findings and recommendations from the original run

The finding below records the pre-fix baseline. The packaged `production` profile and its local verification are documented in the [dependency and configuration report](DEPENDENCY_SECURITY_TEST_REPORT.md).

**No confirmed session-management or CSRF vulnerability was observed in the tested cases.**

Deployment-dependent configuration risk remains unverified: [application.properties](../backend/src/main/resources/application.properties) defaults `SESSION_COOKIE_SECURE` to `false`; ensure production sets it to `true` behind HTTPS and verify the effective production cookie. This is not recorded as a confirmed production finding because deployment configuration was unavailable. The production 30-minute timeout was inspected in configuration but not waited out in a production-like deployment.

Recommended follow-up: add a deployment-profile/configuration test that asserts `Secure` is enabled in production, and extend CSRF coverage to the complete set of state-changing routes and production proxy/TLS behavior. No production code was changed.

## Relevant files

- [AccountSecurityTests.java](../backend/src/test/java/vn/bluemoon/AccountSecurityTests.java)
- [SessionSecurityTests.java](../backend/src/test/java/vn/bluemoon/SessionSecurityTests.java)
- [ReportingIntegrationTests.java](../backend/src/test/java/vn/bluemoon/reporting/ReportingIntegrationTests.java)
- [application.properties](../backend/src/main/resources/application.properties)
- [Test-ApartmentsMySql.ps1](../scripts/Test-ApartmentsMySql.ps1)
