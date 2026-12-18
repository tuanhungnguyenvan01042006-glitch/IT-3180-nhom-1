# Authentication Security Test Report

**Ngày:** 17-12-2026<br>
**Nhánh:** `feature/codex-current`<br>
**Phạm vi:** kiểm thử đăng nhập, tài khoản chưa được duyệt/khóa/không quyền, brute-force cơ bản, dò tài khoản, và hiệu lực phiên sau đổi mật khẩu. Không kiểm thử production; không sửa mã production.

## Phương pháp và môi trường

Chạy test HTTP Spring Boot với MySQL 8.4 do `scripts/Test-ApartmentsMySql.ps1` tạo riêng: container dùng tmpfs, cổng và mật khẩu tạm thời, không gắn volume; script dừng container trong `finally`. Tài khoản và dữ liệu kiểm thử được sinh riêng trong database test. Kiểm tra dữ liệu sau request bằng truy vấn trực tiếp qua `JdbcTemplate`.

Lệnh chạy toàn bộ ma trận liên quan:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests 'AccountSecurityTests,ResidentSecurityIntegrationTests,ReportingIntegrationTests#validationAndPermissionsAreEnforcedAtBackend+mandatoryPaymentsAndAdjustmentsStillRespectOutstandingDebt,HouseholdApiTests#activationRejectsMissingForeignAndInactiveHeadsWithoutChangingDraft,ResidentApiTests#createsListsUpdatesAndDeactivatesWithoutExposingIdentityNumber+rejectsUnknownHouseholdAndChecksAccessBeforeBindingBody,ResidentHeadSplitTests#rejectsForeignHeadIncompleteRelationsAndWholeHousehold'
```

Sau đó chạy lại các ca còn lại, bỏ riêng phép thử throttling vốn được kỳ vọng FAIL:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests 'AccountSecurityTests#authenticationAuthorizationCsrfAndPasswordChange+passwordRejectionsExplainTheProblemWithoutChangingCredentials+loginErrorsDoNotRevealWhetherThePhoneNumberExists,ResidentSecurityIntegrationTests,ReportingIntegrationTests#validationAndPermissionsAreEnforcedAtBackend+mandatoryPaymentsAndAdjustmentsStillRespectOutstandingDebt,HouseholdApiTests#activationRejectsMissingForeignAndInactiveHeadsWithoutChangingDraft,ResidentApiTests#createsListsUpdatesAndDeactivatesWithoutExposingIdentityNumber+rejectsUnknownHouseholdAndChecksAccessBeforeBindingBody,ResidentHeadSplitTests#rejectsForeignHeadIncompleteRelationsAndWholeHousehold'
```

## Test cases và kết quả

| ID | Test case | Kết quả mong đợi | Kết quả thực tế | Trạng thái |
|---|---|---|---|---|
| AUTH-01 | Đăng nhập đúng và sai mật khẩu — `AccountSecurityTests#authenticationAuthorizationCsrfAndPasswordChange` | Mật khẩu đúng được phép; sai bị từ chối | Đúng: HTTP 200; sai: HTTP 401 | PASS |
| AUTH-02 | Tài khoản PENDING, LOCKED hoặc không có role | Không tạo phiên truy cập; HTTP 401 | Các trạng thái đều bị từ chối; test role/session tương ứng đạt | PASS |
| AUTH-03 | 10 lần đăng nhập sai liên tiếp — `AccountSecurityTests#repeatedFailedLoginsAreThrottledOrLockTheAccount` | Có throttling (429/423) hoặc tài khoản chuyển LOCKED | Cả 10 lần trả 401; tài khoản vẫn ACTIVE; không có dấu hiệu throttling/lockout | **FAIL** |
| AUTH-04 | Số điện thoại có tài khoản nhưng sai mật khẩu so với số không tồn tại — `AccountSecurityTests#loginErrorsDoNotRevealWhetherThePhoneNumberExists` | Cùng status và thông báo lỗi | Cả hai trả 401 và body giống hệt nhau | PASS |
| AUTH-05 | Phiên hiện tại và phiên khác sau khi đổi mật khẩu | Phiên cũ bị vô hiệu; mật khẩu mới dùng được | Hai phiên cũ trả 401; đăng nhập bằng mật khẩu mới trả 200 | PASS |
| AUTH-06 | Đổi mật khẩu bị từ chối do sai mật khẩu hiện tại/dữ liệu mới quá ngắn | Không đổi password hash hoặc `auth_version` | Giá trị DB giữ nguyên; thông báo không phản chiếu mật khẩu | PASS |

## Kết quả tổng hợp

- Ma trận đầy đủ: **12 test, 11 PASS, 1 FAIL, 0 ERROR, 0 SKIPPED**. Maven trả `BUILD FAILURE` vì assertion AUTH-03 phát hiện thiếu throttling/lockout; đây là kết quả kiểm thử, không phải lỗi build/compile.
- Chạy lại bỏ riêng AUTH-03: **11/11 PASS**, `BUILD SUCCESS`.
- Minh chứng đầu ra: container cô lập `bluemoon-us05-f60b4a688d24` cho lượt đầy đủ và `bluemoon-us05-619bd1ad0d52` cho lượt xác nhận; Surefire ghi kết quả ở `backend/target/surefire-reports/vn.bluemoon.AccountSecurityTests.txt`. Hai container do runner tạo và dừng; không dùng database production.
- Kiểm tra dò tài khoản chỉ so sánh status/body, **không** đo timing side-channel; đây không phải pentest toàn diện.

## Final Review – AUTH-04

- Map đạt 10.000 mục trước sửa làm người dùng hợp lệ nhận 429. Kết quả cũ AUTH-03 ở trên vẫn là mốc trước khi có limiter.
- Tài khoản đã đăng ký giữ giới hạn trên hàng MySQL qua V20. Số chưa đăng ký dùng map giới hạn RAM và giữ nguyên các mục còn hiệu lực. Kiểm tra mới bao phủ map đầy, đăng nhập hợp lệ, phiên đồng thời, thu hồi mục hết hạn, từ chối khi hết ngân sách và kết quả cũ không xóa cửa sổ mới. [Báo cáo sửa lỗi và rủi ro khóa mục tiêu](BUG_FIX_REPORT.md) · [Số liệu hồi quy](REGRESSION_TEST_REPORT.md)
- Lượt chuyên biệt đạt 14/14, gồm 5 ca của hai class limiter. Cả năm ca đạt lại trong lượt đầy đủ 170/170. [Báo cáo hồi quy](REGRESSION_TEST_REPORT.md)

## Phát hiện và đề xuất ở mốc ban đầu

Kết quả bên dưới là mốc trước sửa. AUTH-03 đã có giới hạn đăng nhập và regression trong [báo cáo sửa lỗi](BUG_FIX_REPORT.md).

1. **HIGH / P1 — Thiếu throttling hoặc lockout đăng nhập (CWE-307).** Bằng chứng: mười mật khẩu sai liên tiếp đều nhận 401 và tài khoản tiếp tục ACTIVE. Điều này cho phép thử mật khẩu lặp lại mà không có kiểm soát tần suất được quan sát trong kiểm thử. Đề xuất riêng cho công việc tiếp theo: áp dụng giới hạn tốc độ có ngưỡng theo IP và tài khoản, tăng thời gian chờ sau các lần sai; tránh khóa vĩnh viễn dễ bị lạm dụng và vẫn giữ phản hồi không tiết lộ tài khoản. **Chưa sửa mã production theo yêu cầu.**
2. Không phát hiện dò tài khoản qua nội dung phản hồi trong trường hợp đã kiểm tra; timing chưa được đánh giá.

## File liên quan

- [AccountSecurityTests.java](../backend/src/test/java/vn/bluemoon/AccountSecurityTests.java)
- [AccountController.java](../backend/src/main/java/vn/bluemoon/account/AccountController.java)
- [AccountSecurity.java](../backend/src/main/java/vn/bluemoon/account/AccountSecurity.java)
- [ResidentSecurityIntegrationTests.java](../backend/src/test/java/vn/bluemoon/resident/ResidentSecurityIntegrationTests.java)
- [Test-ApartmentsMySql.ps1](../scripts/Test-ApartmentsMySql.ps1)
