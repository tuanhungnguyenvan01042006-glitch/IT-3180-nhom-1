# Báo cáo Integration Testing BlueMoon

**Nhánh** `feature/codex-current` · **Ngày chạy** 16/12/2026 · **Backlog** [S06-T06](planning/sprints/Sprint_06_Backlog.md)

## Phạm vi và môi trường

- Backend dùng JDK 25, Maven Wrapper/Surefire, JUnit Jupiter, Spring Boot, Flyway và MySQL 8.4.13. Docker client/server đều là 29.9.1. Runner dùng image `mysql:8.4`, tạo container riêng, cổng loopback ngẫu nhiên, thông tin đăng nhập tạm và `tmpfs`. Các lượt được báo cáo dùng JDBC MySQL, không chạy H2. Runner dừng container sau mỗi lượt.
- Các ca HTTP và persistence bao phủ tài khoản, căn hộ, hộ, nhân khẩu, cư trú, khoản thu, thanh toán, công nợ và Excel. Flyway chạy với dữ liệu mẫu từ các mốc schema trước. Các ca rollback gây lỗi có kiểm soát ở tầng lưu dữ liệu hoặc trước commit. Ba ca `ApartmentClosedTests` kiểm tra wiring Spring và không kết nối DB.
- Frontend dùng Node.js 24.22.0 và Node test runner. Ghép API client với `request` và giả lập `fetch` ở ranh giới mạng. Không gọi backend thật khi chạy nhóm này.

## Lệnh thực thi

Từ thư mục gốc, kiểm tra Docker rồi chạy runner MySQL. Execution policy chỉ áp dụng cho tiến trình PowerShell con.

```powershell
docker version --format 'Client={{.Client.Version}} Server={{.Server.Version}}'
$env:APARTMENTS_UI_DIST = $null
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests '*Tests,!*UnitTests,!ApartmentValidationTests,!*BrowserTests'
```

Từ thư mục `frontend`:

```powershell
node --test '--test-name-pattern=^(password rejection|account writes|resident session expiry|write obtains|apartment filters|API preserves|network failure|deactivation accepts|commands preserve|fee actions|household write|adding a draft|resident list pagination|payment recording|payment history filters|search encodes|editing personal|residence sends)' tests/account-client.test.mjs tests/apartments.test.mjs tests/changes.test.mjs tests/fees.test.mjs tests/households.test.mjs tests/payment-page.test.mjs tests/sprint02.test.mjs
```

## Tổng kết lần chạy cuối

| Nhóm | Tổng | PASS | FAIL | SKIPPED |
| --- | ---: | ---: | ---: | ---: |
| Backend dùng MySQL thật | 83 | 83 | 0 | 0 |
| Backend wiring Spring, không kết nối DB | 3 | 3 | 0 | 0 |
| Kịch bản trình duyệt có điều kiện | 1 | 0 | 0 | 1 |
| Frontend dùng mock `fetch` | 21 | 21 | 0 | 0 |
| **Tổng** | **108** | **107** | **0** | **1** |

Surefire ghi nhận **87 ca backend**: 86 PASS, 0 FAIL, 1 SKIPPED; không có lỗi thực thi. Maven trả `BUILD SUCCESS`. Node runner ghi nhận 21 PASS, 0 FAIL.

## Ca backend

Các case có ID `BE` lấy từ XML của Maven Surefire. Cột thực tế phản ánh trạng thái chạy của từng test. Trường hợp pass nghĩa là các assertion trong test đạt.

| ID | Chức năng | Điều kiện | Mong đợi | Thực tế | Kết quả |
| --- | --- | --- | --- | --- | --- |
| BE-01 | `AccountMigrationTests.convertsExistingAccountantsWithoutDuplicatingManagerAndRevokesSessions` | Nâng từ V12 với tài khoản ACCOUNTANT và tài khoản có cả hai quyền | Chuyển quyền không trùng, tăng auth_version | Assertion đạt | PASS |
| BE-02 | `AccountMigrationTests.upgradesBaselineWithoutLosingExistingData` | Nâng từ V1 có bảng dữ liệu mẫu | Giữ dòng dữ liệu mẫu | Assertion đạt | PASS |
| BE-03 | `AccountMigrationTests.upgradesRegisteredAccountsFromVersionTwo` | Nâng từ V2 có tài khoản PENDING | Giữ tài khoản, thêm trường tương thích | Assertion đạt | PASS |
| BE-04 | `AccountSecurityTests.authenticationAuthorizationCsrfAndPasswordChange` | Luồng HTTP tài khoản, cấp quyền và đổi mật khẩu | Thực thi hợp đồng phiên, quyền và CSRF | Assertion đạt | PASS |
| BE-05 | `AccountSecurityTests.passwordRejectionsExplainTheProblemWithoutChangingCredentials` | Gửi yêu cầu đổi mật khẩu không hợp lệ | Thông báo đúng lỗi, mật khẩu cũ vẫn hoạt động | Assertion đạt | PASS |
| BE-06 | `BluemoonApplicationTests.apartmentApiIsNotRegisteredByDefault` | Gọi API căn hộ ở cấu hình mặc định | API căn hộ chưa được đăng ký | Assertion đạt | PASS |
| BE-07 | `BluemoonApplicationTests.contextLoads` | Khởi động app với cấu hình mặc định và MySQL | Spring context khởi động | Assertion đạt | PASS |
| BE-08 | `BluemoonApplicationTests.openApiIsAvailable` | Gọi tài liệu OpenAPI | Tài liệu API truy cập được | Assertion đạt | PASS |
| BE-09 | `FeeIntegrationTests.typesAndCollectionsEnforceRolesAndSeparateVoluntaryContributions` | Tạo loại phí/kỳ, preview và phát hành, yêu cầu trùng đồng thời | Giữ cách tính, tách phí tự nguyện, chỉ một lần phát hành | Assertion đạt | PASS |
| BE-10 | `FeeMigrationTests.upgradePreservesExistingVoluntaryFees` | Nâng schema khoản thu từ V15 | Giữ dữ liệu đóng góp cũ và nhận ràng buộc mới | Assertion đạt | PASS |
| BE-11 | `RegistrationTests.registrationStoresPendingWithoutRolesAndHashesPassword` | Đăng ký tài khoản hợp lệ | Lưu PENDING, mật khẩu băm, không có quyền | Assertion đạt | PASS |
| BE-12 | `RegistrationTests.concurrentRegistrationsCannotCreateDuplicatePhone` | Đồng thời đăng ký hai username cùng số điện thoại | Chỉ một tài khoản được tạo | Assertion đạt | PASS |
| BE-13 | `RegistrationTests.invalidInputsAreRejected` | Đăng ký với trường không hợp lệ | API từ chối các đầu vào sai | Assertion đạt | PASS |
| BE-14 | `RegistrationTests.phoneNumberIsRequiredValidAndUnique` | Điện thoại thiếu, sai hoặc trùng | Từ chối số không hợp lệ hoặc trùng | Assertion đạt | PASS |
| BE-15 | `RegistrationTests.concurrentRegistrationsCannotCreateDuplicate` | Đồng thời đăng ký cùng username | Chỉ một tài khoản được tạo | Assertion đạt | PASS |
| BE-16 | `ReportingIntegrationTests.timeBucketsUseVietnamCalendarAndExcludeCancelledPayments` | Thanh toán ở hai bên nửa đêm Việt Nam và giao dịch hủy | Chia kỳ đúng múi giờ, không cộng tiền đã hủy | Assertion đạt | PASS |
| BE-17 | `ReportingIntegrationTests.concurrentMandatoryPaymentsCannotExceedRemainingDebt` | Còn 50, hai request khác khóa nộp 40 đồng thời | HTTP 201 và 409, thêm một giao dịch, thu 90 và còn 10 | 201 và 409, đúng một giao dịch 40.00, đã thu 90.00 và còn 10.00. | PASS |
| BE-18 | `ReportingIntegrationTests.voluntaryReceiptsHaveNoDebtAndPreserveAdjustmentHistory` | Ghi tiền tự nguyện, replay, điều chỉnh, hủy và Excel | Không tạo nợ, giữ lịch sử và tổng đúng | Assertion đạt | PASS |
| BE-19 | `ReportingIntegrationTests.mandatoryPaymentsAndAdjustmentsStillRespectOutstandingDebt` | Nộp bắt buộc, gửi lại khóa, điều chỉnh và hủy | Không ghi lặp, công nợ và audit đúng | Assertion đạt | PASS |
| BE-20 | `ReportingIntegrationTests.excelPreservesPrecisionFiltersAndSafeUnicodeText` | Tham số Excel, số tiền chính xác và văn bản Unicode | Workbook giữ số tiền, lọc và văn bản đúng | Assertion đạt | PASS |
| BE-21 | `ReportingIntegrationTests.totalsMatchSourceWithoutRepeatingObligations` | Nhiều giao dịch cho cùng nghĩa vụ | Tổng không nhân đôi nghĩa vụ | Assertion đạt | PASS |
| BE-22 | `ReportingIntegrationTests.newContributionsArePublishedAtomicallyAndEndInTheFuture` | Tạo đợt tự nguyện hợp lệ/sai ngày | Phát hành ngay với hạn tương lai, từ chối dữ liệu sai | Assertion đạt | PASS |
| BE-23 | `ReportingIntegrationTests.residentExportUsesOneCurrentRecordAndOmitsIdentityNumbers` | Xuất danh sách cư dân có nhiều lịch sử | Một dòng hiện hành và không xuất CCCD | Assertion đạt | PASS |
| BE-24 | `ReportingIntegrationTests.validationAndPermissionsAreEnforcedAtBackend` | Bộ lọc báo cáo sai và quyền HTTP | Backend từ chối theo hợp đồng | Assertion đạt | PASS |
| BE-25 | `ReportingIntegrationTests.contributionWindowsHistoryTotalsAndReplayAreConsistent` | Đợt theo mốc thời gian, lịch sử, replay và tổng | Đúng điều kiện ghi nhận, lịch sử và tổng đối soát | Assertion đạt | PASS |
| BE-26 | `ReportingIntegrationTests.concurrentDuplicateContributionRecordsOnePayment` | Hai request đóng góp dùng cùng khóa | Cả hai trả 201, chỉ một giao dịch | Assertion đạt | PASS |
| BE-27 | `ReportingIntegrationTests.receivablesUseDeadlinesAndSortBeforePagination` | Hạn thu, trạng thái, thứ tự và trang phải thu | Xác định hạn và sắp xếp trước khi phân trang | Assertion đạt | PASS |
| BE-28 | `ReportingIntegrationTests.browserStatisticsAndContributionWorkflow` | Kịch bản có trình duyệt, APARTMENTS_UI_DIST không được thiết lập | Bỏ qua theo phạm vi | Surefire bỏ qua vì thiếu APARTMENTS_UI_DIST. | SKIPPED |
| BE-29 | `ReportingMigrationTests.upgradesVersion18PreservingPaymentHistoryAndEnforcingSourceConstraints` | Nâng V18 lên V19 với lịch sử thanh toán | Giữ 120.35 và áp dụng ràng buộc nguồn | Giữ 120.35, chặn nguồn không hợp lệ và xóa nghĩa vụ đang tham chiếu. | PASS |
| BE-30 | `ApartmentApiTests.permissionChecksPrecedeValidationAndLookup` | Thiếu quyền với đầu vào hoặc ID sai | Kiểm tra quyền trước validation và truy vấn | Assertion đạt | PASS |
| BE-31 | `ApartmentApiTests.invalidWritesDoNotChangePersistedData` | Gửi yêu cầu ghi căn hộ không hợp lệ | Dữ liệu DB giữ nguyên | Assertion đạt | PASS |
| BE-32 | `ApartmentApiTests.concurrentUpdatesRejectStaleVersion` | Hai request cập nhật cùng phiên bản | Một request thành công, request còn lại bị báo stale | Assertion đạt | PASS |
| BE-33 | `ApartmentApiTests.crudKeepsIdentityAndDeactivationHistory` | Tạo, sửa, ngừng căn hộ qua API | Giữ ID và lịch sử | Assertion đạt | PASS |
| BE-34 | `ApartmentApiTests.concurrentDuplicateCreatesCommitExactlyOnce` | Hai request tạo cùng căn hộ | Chỉ một request ghi thành công | Assertion đạt | PASS |
| BE-35 | `ApartmentApiTests.listAndMalformedRequestsUseContract` | Gọi danh sách và gửi payload sai định dạng | Trả nội dung và mã lỗi đúng hợp đồng | Assertion đạt | PASS |
| BE-36 | `ApartmentApiTests.referencesBlockDeactivationWithoutDeletingAnything` | Ngừng căn hộ đang có bản ghi tham chiếu | Trả lỗi, giữ dữ liệu | Assertion đạt | PASS |
| BE-37 | `ApartmentClosedTests.enablingWebWithoutRealAdapterFailsClosed` | Bật HTTP cư dân mà thiếu adapter quyền | Khởi động bị từ chối | Assertion đạt | PASS |
| BE-38 | `ApartmentClosedTests.householdControllerIsNotRegisteredByDefault` | Context tối thiểu dùng cấu hình mặc định | Không đăng ký controller hộ | Assertion đạt | PASS |
| BE-39 | `ApartmentClosedTests.residenceAndChangesAreNotRegisteredByDefault` | Context tối thiểu dùng cấu hình mặc định | Không đăng ký cư trú và biến động | Assertion đạt | PASS |
| BE-40 | `ApartmentMigrationGuardTests.refusesInvalidLegacyApartmentsBeforeChangingSchema` | V10 có căn hộ cũ ngoài giới hạn tầng | Từ chối nâng V11, giữ hàng và cấu trúc cũ | Assertion đạt | PASS |
| BE-41 | `ApartmentNumberIntegrationTests.numbersLimitsSearchAndPermissions` | Số căn hộ, biên dữ liệu, tra cứu và quyền | Đúng hợp đồng qua HTTP và DB | Assertion đạt | PASS |
| BE-42 | `ApartmentPersistenceTests.deactivationPreservesRowAndCode` | Ngừng sử dụng căn hộ | Hàng dữ liệu và mã giữ nguyên | Assertion đạt | PASS |
| BE-43 | `ApartmentPersistenceTests.savesExactAreaAndStableIdentity` | Lưu và truy vấn căn hộ với diện tích thập phân | Giữ diện tích chính xác và ID | Assertion đạt | PASS |
| BE-44 | `ApartmentSchemaTests.createsAndUpgradesWithoutLosingExistingData` | Nâng lần lượt các mốc Flyway, thêm dữ liệu cũ và kiểm tra schema | Giữ dữ liệu cũ và áp dụng FK/CHECK/unique | Assertion đạt | PASS |
| BE-45 | `HouseholdActivationRollbackTests.rollsBackHeadRelationWhenHouseholdWriteFails` | Gây lỗi khi ghi hộ sau cập nhật quan hệ | Rollback quan hệ chủ hộ và trạng thái hộ | Assertion đạt | PASS |
| BE-46 | `HouseholdApiTests.createsReadsUpdatesAndDeactivatesDraftWithoutChangingIdentity` | Hộ nháp cũ được dựng qua repository, sau đó đọc, cập nhật và ngừng qua HTTP | Giữ ID, mã và lịch sử trạng thái | Assertion đạt | PASS |
| BE-47 | `HouseholdApiTests.accessIsCheckedBeforeInvalidBodyAndUnknownIds` | Gọi API hộ với quyền thiếu, body sai hoặc ID lạ | Kiểm tra quyền trước thao tác | Assertion đạt | PASS |
| BE-48 | `HouseholdApiTests.activatesDraftAndSynchronizesHeadRelationAtomically` | Kích hoạt hộ nháp và gán chủ hộ | Hộ hoạt động, quan hệ HEAD đồng bộ | Assertion đạt | PASS |
| BE-49 | `HouseholdApiTests.activationRejectsMissingForeignAndInactiveHeadsWithoutChangingDraft` | Chủ hộ thiếu, khác hộ hoặc ngừng hoạt động | Từ chối, giữ trạng thái nháp | Assertion đạt | PASS |
| BE-50 | `HouseholdApiTests.householdCannotBeDeactivatedWhileAnActiveResidentExists` | Ngừng hộ có nhân khẩu đang hoạt động | Từ chối | Assertion đạt | PASS |
| BE-51 | `HouseholdApiTests.apartmentCannotBeDeactivatedWhileDraftHouseholdUsesIt` | Ngừng căn hộ đang được hộ nháp tham chiếu | Từ chối và giữ liên kết | Assertion đạt | PASS |
| BE-52 | `HouseholdApiTests.concurrentActivationsForOneApartmentAllowOnlyOneActiveHousehold` | Kích hoạt hai hộ cùng căn hộ | Chỉ một hộ hoạt động | Assertion đạt | PASS |
| BE-53 | `HouseholdApiTests.officialCreationRejectsLegacyCodeAndEnforcesApartmentAvailability` | POST theo hợp đồng hộ chính thức hiện hành | Từ chối `code` do client gửi, chặn hộ ACTIVE thứ hai/căn hộ, xử lý apartment không tồn tại/INACTIVE và sai kiểu ID | Các mã HTTP và mã lỗi khớp hợp đồng | PASS |
| BE-54 | `HouseholdPersistenceTests.databaseRejectsDuplicateCode` | Hai hộ dùng cùng mã | DB từ chối mã trùng | Assertion đạt | PASS |
| BE-55 | `HouseholdPersistenceTests.databaseRejectsMissingApartment` | Lưu hộ gắn căn hộ không tồn tại | DB từ chối FK | Assertion đạt | PASS |
| BE-56 | `HouseholdPersistenceTests.draftHouseholdReferencesExistingApartmentAndHasNoHead` | Lưu hộ nháp gắn căn hộ thật | Có FK hợp lệ, chủ hộ rỗng | Assertion đạt | PASS |
| BE-57 | `HouseholdSearchTests.rejectsInvalidAndRepeatedFiltersAndUnauthorizedQueries` | Bộ lọc sai, lặp và request thiếu quyền | Trả mã lỗi tương ứng | Assertion đạt | PASS |
| BE-58 | `HouseholdSearchTests.filtersCombineWithCorrectCountsLiteralWildcardsAndStablePages` | Lọc kết hợp, ký tự wildcard nhập tay, phân trang | Kết quả/mẫu lọc và tổng trang chính xác | Assertion đạt | PASS |
| BE-59 | `OfficialHouseholdApiTests.createsHeadAndRejectsDuplicateOrMissingHead` | Tạo hộ có chủ hộ, thử đầu vào thiếu/trùng, đóng hộ và gửi lại khóa | Tạo H0001 và H0002 đúng thứ tự, giữ lịch sử, replay không ghi lặp | Assertion đạt | PASS |
| BE-60 | `ResidenceApiTests.registersBothTypesComputesBoundaryStatusesFiltersAndPreservesHistory` | Tạm trú/vắng, mốc ngày, kết thúc/hủy và bộ lọc | Trạng thái đúng ngày, giữ lịch sử | Assertion đạt | PASS |
| BE-61 | `ResidenceApiTests.concurrentOverlappingRegistrationsCommitExactlyOneRecord` | Hai yêu cầu có khoảng cư trú giao nhau | Chỉ một bản ghi được lưu | Assertion đạt | PASS |
| BE-62 | `ResidenceApiTests.databaseRejectsInvalidDatesOrphanReferencesAndCancellationWithoutReason` | Ngày đảo, FK mồ côi và hủy thiếu lý do | DB chặn dữ liệu sai | Assertion đạt | PASS |
| BE-63 | `ResidenceApiTests.invalidInputsAndUnauthorizedCallsNeverCreateRecords` | Đầu vào cư trú sai và yêu cầu trái quyền | Không tạo bản ghi | Assertion đạt | PASS |
| BE-64 | `ResidentApiTests.draftCannotHaveAHeadOrEditRelationshipThroughPersonalCrud` | Thử gán chủ hộ nháp hoặc đổi quan hệ qua CRUD cá nhân | Từ chối và giữ quan hệ | Assertion đạt | PASS |
| BE-65 | `ResidentApiTests.acceptsOptionalIdentityAndRejectsDuplicateOrInvalidPersonalData` | Định danh rỗng, trùng và dữ liệu cá nhân sai | Chấp nhận khi được phép và từ chối dữ liệu sai | Assertion đạt | PASS |
| BE-66 | `ResidentApiTests.rejectsUnknownHouseholdAndChecksAccessBeforeBindingBody` | Hộ không tồn tại và yêu cầu không đủ quyền | Trả lỗi hợp đồng tương ứng | Assertion đạt | PASS |
| BE-67 | `ResidentApiTests.createsListsUpdatesAndDeactivatesWithoutExposingIdentityNumber` | Tạo, xem, cập nhật, ngừng nhân khẩu | Giữ lịch sử và hợp đồng hiển thị định danh | Assertion đạt | PASS |
| BE-68 | `ResidentChangeRollbackTests.failedAuditInsertRollsBackAddedResident` | Insert audit của thao tác thêm nhân khẩu lỗi | Rollback nhân khẩu mới | Assertion đạt | PASS |
| BE-69 | `ResidentChangeRollbackTests.failureAfterFirstHistoryRowRollsBackSplitHeadsMembershipAndNewHousehold` | Gây lỗi sau dòng lịch sử đầu tiên khi tách hộ | Rollback đầu hộ, thành viên, lịch sử và hộ mới | Assertion đạt | PASS |
| BE-70 | `ResidentChangeSchemaTests.realActorAndResidentForeignKeysPreserveAppendOnlyHistoryAcrossPersonalChanges` | Thay đổi hồ sơ sau khi ghi lịch sử và thử xóa dữ liệu có tham chiếu | FK người thực hiện/nhân khẩu bảo vệ lịch sử | Assertion đạt | PASS |
| BE-71 | `ResidentHeadSplitTests.splittingDepartingOriginalHeadPreservesCompositeFkResidentIdsAndBothHeads` | Tách hộ với chủ hộ cũ chuyển sang hộ mới | Giữ ID và FK, hai hộ có chủ hộ hợp lệ | Assertion đạt | PASS |
| BE-72 | `ResidentHeadSplitTests.headChangeUpdatesAllRelationshipsAndAppendsCompleteBeforeAfter` | Đổi chủ hộ cùng toàn bộ quan hệ | Cập nhật quan hệ và lưu snapshot trước/sau | Assertion đạt | PASS |
| BE-73 | `ResidentHeadSplitTests.rejectsForeignHeadIncompleteRelationsAndWholeHousehold` | Chủ hộ ngoài hộ, thiếu quan hệ hoặc tách hết hộ | Từ chối thao tác | Assertion đạt | PASS |
| BE-74 | `ResidentHeadSplitTests.concurrentSplitAndHeadChangeRejectTheStaleCommandAtomically` | Tách hộ và đổi chủ hộ đồng thời | Lệnh stale bị từ chối nguyên tử | Assertion đạt | PASS |
| BE-75 | `ResidentHeadSplitTests.concurrentHeadChangesCommitOneConsistentSetOfRelationships` | Hai lần đổi chủ hộ đồng thời | Chỉ một tập quan hệ nhất quán được ghi | Assertion đạt | PASS |
| BE-76 | `ResidentMovementTests.rejectsHeadInvalidDateMissingKeyForbiddenActorAndDuplicateIdentityWithoutMutation` | Thao tác sai chủ hộ, ngày, khóa, người thực hiện hoặc định danh | Từ chối, không đổi dữ liệu | Assertion đạt | PASS |
| BE-77 | `ResidentMovementTests.deniesAllCommandRoutesBeforeBindingAndRequiresCsrf` | Gọi các route biến động thiếu quyền hoặc CSRF | Từ chối theo hợp đồng HTTP | Assertion đạt | PASS |
| BE-78 | `ResidentMovementTests.concurrentTransfersCannotMoveTheSameResidentTwice` | Hai lần chuyển cùng một người đồng thời | Chỉ một lần chuyển được ghi | Assertion đạt | PASS |
| BE-79 | `ResidentMovementTests.addMoveOutMoveInTransferPreserveIdentityAndHistoryWithRealActor` | Thêm, ra, vào và chuyển hộ qua API | Giữ ID và lưu lịch sử có người thực hiện | Assertion đạt | PASS |
| BE-80 | `ResidentMovementTests.concurrentIdenticalKeyReplaysOnceAndOtherActorCannotReplay` | Đồng thời cùng khóa, rồi tài khoản khác dùng lại | Chỉ ghi một lần, từ chối tài khoản khác | Assertion đạt | PASS |
| BE-81 | `ResidentMovementTests.scheduledResidenceBlocksMovementUntilCancelled` | Chuyển nhân khẩu còn hồ sơ cư trú sắp tới | Chặn đến khi hủy hồ sơ | Assertion đạt | PASS |
| BE-82 | `ResidentMovementTests.concurrentKeyAcrossUnrelatedHouseholdsRollsBackLosingMutation` | Hai hộ dùng chung khóa đồng thời | Rollback thay đổi ở yêu cầu thua | Assertion đạt | PASS |
| BE-83 | `ResidentPersistenceTests.allowsMultipleResidentsWithoutOptionalIdentityNumber` | Lưu nhiều nhân khẩu không có CCCD | DB chấp nhận NULL ở nhiều hàng | Assertion đạt | PASS |
| BE-84 | `ResidentPersistenceTests.databaseRejectsDuplicateIdentityNumber` | Lưu số CCCD đã tồn tại | DB từ chối | Assertion đạt | PASS |
| BE-85 | `ResidentPersistenceTests.databaseRejectsResidentWithoutHousehold` | Nhân khẩu không có hộ hợp lệ | DB từ chối | Assertion đạt | PASS |
| BE-86 | `ResidentSecurityIntegrationTests.realRolesProtectEveryResidentRouteBeforeBindingAndLeaveDataUnchanged` | HTTP cư dân với vai trò được phép/bị từ chối | Áp dụng quyền trước binding, yêu cầu bị từ chối không ghi | Assertion đạt | PASS |
| BE-87 | `ResidentSecurityIntegrationTests.lockedPendingRoleRevocationAndLogoutCannotReuseResidentAccess` | Tài khoản khóa/chờ, thu hồi quyền và đăng xuất | Phiên cũ mất quyền truy cập cư dân | Assertion đạt | PASS |

## Ca frontend dùng mock

| ID | Test | Điều kiện | Mong đợi | Thực tế | Kết quả |
| --- | --- | --- | --- | --- | --- |
| FE-01 | `account-client.test.mjs` | Đổi mật khẩu bị máy chủ từ chối | Giữ lý do từ API và không phát sự kiện hết phiên | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-02 | `account-client.test.mjs` | Ghi thông tin tài khoản/logout trả 200 rỗng | Gửi credential/CSRF và chấp nhận body rỗng | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-03 | `account-client.test.mjs` | API trả 401, 403 và 401 tại login | Chỉ phát sự kiện hết phiên cho 401 phù hợp | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-04 | `apartments.test.mjs` | Cập nhật căn hộ có ID lớn, diện tích thập phân và version | Giữ nguyên chuỗi ID, diện tích, version và CSRF | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-05 | `apartments.test.mjs` | Nhiều bộ lọc căn hộ | Mã hóa và gửi mọi tham số bộ lọc | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-06 | `apartments.test.mjs` | Response 400 với fieldErrors | Giữ HTTP 400 và trường lỗi | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-07 | `apartments.test.mjs` | Response 401 với fieldErrors | Giữ HTTP 401 và trường lỗi | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-08 | `apartments.test.mjs` | Response 403 với fieldErrors | Giữ HTTP 403 và trường lỗi | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-09 | `apartments.test.mjs` | Response 409 với fieldErrors | Giữ HTTP 409 và trường lỗi | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-10 | `apartments.test.mjs` | Fetch lỗi mạng và 2xx trả HTML | Phân biệt lỗi mạng và body thành công sai định dạng | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-11 | `apartments.test.mjs` | Ngừng sử dụng căn hộ trả 204 rỗng | Chấp nhận phản hồi rỗng | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-12 | `changes.test.mjs` | Ghi biến động có version và ID BIGINT | Giữ chuỗi ID, CSRF và khóa, không gửi actor từ client | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-13 | `fees.test.mjs` | Sửa, xóa, phát hành và lấy thông báo thu | HTTP method, ID và preview đúng qua request chung | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-14 | `households.test.mjs` | Kích hoạt hộ với ID lớn và version | Giữ ID, version, cookie và CSRF | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-15 | `households.test.mjs` | Thêm nhân khẩu vào hộ nháp | Chỉ gửi trường định danh thuộc luồng hộ nháp | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-16 | `households.test.mjs` | Phân trang nhân khẩu trong hộ được chọn | Mọi trang giữ cùng bộ lọc hộ và trạng thái | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-17 | `payment-page.test.mjs` | Ghi nhận thanh toán với ID và decimal lớn | Payload giữ chuỗi tiền và khóa chống lặp | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-18 | `payment-page.test.mjs` | Lọc lịch sử nộp tiền bắt buộc | Giữ nguồn bắt buộc, lọc hộ/ngày/khoản và thứ tự | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-19 | `sprint02.test.mjs` | Tra cứu hộ với nhiều bộ lọc và signal | Mã hóa tham số, số trang và truyền tín hiệu hủy | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-20 | `sprint02.test.mjs` | Cập nhật nhân khẩu với dữ liệu không hiển thị | Không ghi đè định danh và quan hệ khi không chỉnh | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |
| FE-21 | `sprint02.test.mjs` | Tạo/hủy hồ sơ cư trú với ngày kết thúc rỗng | Gửi ngày null, dùng CSRF và giữ lý do/version khi hủy | Mock trả phản hồi và các assertion về hợp đồng đều đạt | PASS |

## Sai lệch, xử lý và giới hạn

- Lượt MySQL đầu chạy 87 ca, đạt 77, lỗi 9 và bỏ qua 1. Bảy ca dùng chung bước tạo hộ nháp qua endpoint hiện yêu cầu chủ hộ. Một ca hộ chính thức trùng CCCD fixture vì dùng chung schema. Ca khoản thu còn đếm ba bản ghi dù chuỗi yêu cầu chỉ tạo thành công hai. Đã dựng hộ nháp trực tiếp qua repository cho các ca cần trạng thái có sẵn, cô lập fixture tạo hộ chính thức và kiểm tra chính xác hai ID phí cùng hai kỳ tương ứng.
- Ca FAIL trước đó là assertion lỗi thời trong `HouseholdApiTests.rejectsDuplicateCodeAndMissingOrInactiveApartment`: test dùng POST cũ có `code` client cấp, không có `head`, rồi kỳ vọng lỗi trùng mã. Hợp đồng hiện hành yêu cầu `head`, backend tự sinh mã và chỉ cho phép một hộ ACTIVE trên mỗi căn hộ ([quyết định](DECISIONS.md#tạo-hộ-cùng-chủ-hộ), [API](api/Sprint_02_Resident_API.md)). Không có lỗi nghiệp vụ trong service; HTTP 400 là đúng cho payload cũ. Đã thay test để xác minh hợp đồng hiện hành: từ chối trường `code`, trả 409 khi căn hộ đã có hộ ACTIVE hoặc bị INACTIVE, 404 khi căn hộ không tồn tại, và 400 khi `apartmentId` sai kiểu. `HouseholdApiTests` PASS 8/8 trên MySQL; `ResidentPersistenceTests` liên quan CCCD vẫn PASS 3/3 và không cần sửa.
- Bổ sung một ca cạnh tranh thanh toán bắt buộc với hai khóa khác nhau. Nó kiểm tra HTTP, số bản ghi thực tế và số dư báo cáo sau khi hai request hoàn tất. Các ca concurrency/rollback/idempotency còn lại tái sử dụng test hiện có.
- Các assertion về quyền và CSRF nằm trong hợp đồng HTTP của suite tích hợp hiện có. Phạm vi này chưa gồm E2E, Acceptance, Security Testing chuyên biệt, hay kết nối từ frontend chạy trong trình duyệt tới backend. Các class browser được loại khỏi selector, còn ca browser nằm trong suite báo cáo được Surefire ghi nhận là skipped.
- [Báo cáo refactoring](REFACTORING_REPORT.md#statistics-report-model) đã ghi nhận lần tách module thống kê và dẫn tới kết quả unit test/TypeScript sau thay đổi. Không có số liệu baseline riêng cho lần tách module đó.
