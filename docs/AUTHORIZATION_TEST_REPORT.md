# Authorization và IDOR Security Test Report

**Ngày:** 17-12-2026<br>
**Nhánh:** `feature/codex-current`<br>
**Phạm vi:** API chưa đăng nhập, ranh giới ADMIN/MANAGER, thu hồi quyền, ID và quan hệ hộ–nhân khẩu–thanh toán, tính toàn vẹn dữ liệu khi bị từ chối, quyền tải báo cáo Excel. Không kiểm thử production; không sửa mã production.

## Phương pháp và môi trường

Chạy test HTTP Spring Boot với tài khoản/role được lưu trong MySQL 8.4 cô lập bằng `scripts/Test-ApartmentsMySql.ps1` (container tmpfs, cổng/credential tạm thời, không volume; runner dừng container trong `finally`). Test dùng session và CSRF thật. Các ca thay đổi dữ liệu bị từ chối được đối chiếu bằng snapshot hàng liên quan hoặc số dòng các bảng cư dân/thanh toán.

Lệnh chạy:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1 -Tests 'AccountSecurityTests,ResidentSecurityIntegrationTests,ReportingIntegrationTests#validationAndPermissionsAreEnforcedAtBackend+mandatoryPaymentsAndAdjustmentsStillRespectOutstandingDebt,HouseholdApiTests#activationRejectsMissingForeignAndInactiveHeadsWithoutChangingDraft,ResidentApiTests#createsListsUpdatesAndDeactivatesWithoutExposingIdentityNumber+rejectsUnknownHouseholdAndChecksAccessBeforeBindingBody,ResidentHeadSplitTests#rejectsForeignHeadIncompleteRelationsAndWholeHousehold'
```

## Test cases và kết quả

| ID | Test case | Kết quả mong đợi | Kết quả thực tế | Trạng thái |
|---|---|---|---|---|
| AZ-01 | Anonymous gọi API tài khoản/cư dân/thống kê và export | API bảo vệ từ chối; 401 | 401; kiểm tra gồm endpoint báo cáo Excel | PASS |
| AZ-02 | MANAGER gọi GET/PUT `/api/admin/users` | Từ chối 403; hồ sơ, trạng thái, role, `auth_version` mục tiêu không đổi | 403; snapshot DB trước/sau giống nhau | PASS |
| AZ-03 | Tài khoản không role gọi API và thay đổi quyền/trạng thái tài khoản đang đăng nhập | Không truy cập; sau thu hồi quyền/khóa/logout, phiên cũ mất hiệu lực | API từ chối; phiên cũ trả 401 với trạng thái LOCKED/PENDING/role bị thay đổi/logout | PASS |
| AZ-04 | VIEWER/anonymous gửi PUT/DELETE hợp lệ tới nhân khẩu đã tồn tại và kích hoạt hộ | Từ chối trước khi ghi; trạng thái hộ/nhân khẩu không đổi | Viewer: 403; anonymous: 401; snapshot hàng không đổi | PASS |
| AZ-05 | Dùng ID nhân khẩu thuộc hộ khác làm chủ hộ/khi tách hộ; giả mạo `householdId` khi cập nhật nhân khẩu | Từ chối quan hệ không hợp lệ; không đổi head/nhân khẩu/lịch sử | Foreign head/tách hộ: 409; hộ không tồn tại: 404; cập nhật quan hệ giả: 400; trạng thái liên quan giữ nguyên | PASS |
| AZ-06 | POST thanh toán với `householdFeeId=Long.MAX_VALUE` | Không tạo payment/adjustment; trả 404 | HTTP 404; số dòng `payments` và `payment_adjustments` không đổi | PASS |
| AZ-07 | Export debts/contributions/residents với anonymous, no-role, MANAGER, ADMIN | Anonymous/no-role bị từ chối; MANAGER/ADMIN được tải file XLSX thật | Anonymous/no-role 401; hai role hợp lệ 200, đúng MIME Excel và chữ ký ZIP `PK` | PASS |
| AZ-08 | MANAGER dùng API thống kê và bộ lọc sai | API thống kê được phép; input không hợp lệ bị từ chối | API hợp lệ 200; bộ lọc sai 400 | PASS |

## Kết quả tổng hợp

- Ma trận đầy đủ chạy cùng Authentication: **12 test, 11 PASS, 1 FAIL, 0 ERROR, 0 SKIPPED**; lỗi duy nhất thuộc AUTH-03 về throttling trong [Authentication Test Report](AUTHENTICATION_TEST_REPORT.md).
- Chạy riêng các ca không bao gồm probe throttling: **11/11 PASS**, `BUILD SUCCESS`; mọi test Authorization được chọn đều PASS.
- Minh chứng: Surefire `backend/target/surefire-reports/`; các lượt MySQL dùng database test riêng, runner đã dừng container. Mã test đối chiếu dữ liệu gồm [ResidentSecurityIntegrationTests.java](../backend/src/test/java/vn/bluemoon/resident/ResidentSecurityIntegrationTests.java), [HouseholdApiTests.java](../backend/src/test/java/vn/bluemoon/resident/HouseholdApiTests.java), [ResidentApiTests.java](../backend/src/test/java/vn/bluemoon/resident/ResidentApiTests.java), [ResidentHeadSplitTests.java](../backend/src/test/java/vn/bluemoon/resident/ResidentHeadSplitTests.java), [ReportingIntegrationTests.java](../backend/src/test/java/vn/bluemoon/reporting/ReportingIntegrationTests.java).

## Lỗ hổng, mức độ và giới hạn

- **Không phát hiện authorization bypass/IDOR trong các trường hợp đã chạy.** Endpoint Admin từ chối MANAGER; session bị thu hồi không tiếp tục truy cập; ID không tồn tại và các quan hệ hộ–nhân khẩu giả mạo bị từ chối; các export bị hạn chế đúng role.
- ADMIN/MANAGER được thiết kế truy cập nghiệp vụ toàn tòa nhà, không có quyền sở hữu dữ liệu riêng theo từng hộ giữa các tài khoản quản trị. Vì vậy kiểm thử không coi MANAGER xem hộ khác là IDOR; kiểm tra tập trung vào ID/quan hệ sai và quyền role.
- Phạm vi là test tích hợp có chọn lọc, không phải fuzzing/pentest toàn API. Một số phép so sánh dùng số dòng bảng; các ca ghi cụ thể có thêm snapshot trường dữ liệu liên quan.

## File liên quan

- [AccountSecurity.java](../backend/src/main/java/vn/bluemoon/account/AccountSecurity.java)
- [ResidentAccessAdapter.java](../backend/src/main/java/vn/bluemoon/account/ResidentAccessAdapter.java)
- [PaymentService.java](../backend/src/main/java/vn/bluemoon/payment/PaymentService.java)
- [ExcelReportController.java](../backend/src/main/java/vn/bluemoon/reporting/ExcelReportController.java)
- [Test-ApartmentsMySql.ps1](../scripts/Test-ApartmentsMySql.ps1)
