# Tổng kết kiểm thử và sửa lỗi BlueMoon v1.0

**Ngày 17/12/2026 · Nhánh `feature/codex-current`**

## Refactoring và kiểm thử phần mềm

- Excel được tách thành bộ sinh công nợ, đóng góp và nhân khẩu, dùng chung logic workbook. Trang hộ và thanh toán tách dialog, hiển thị danh sách, biên nhận và logic xử lý dữ liệu. Phần thống kê có model riêng để kiểm thử cách tổng hợp và định dạng. [Refactoring](REFACTORING_REPORT.md) · [Unit](UNIT_TEST_REPORT.md)
- Integration kiểm tra luồng từ tài khoản tới tài chính và nâng cấp schema có dữ liệu mẫu. System/E2E thực thi 16 kịch bản nghiệp vụ, gồm ba báo cáo Excel tải từ browser và đối chiếu bằng POI. Báo cáo nghiệm thu ghi nhận kiểm tra US28, còn sign-off của đại diện nghiệp vụ chưa được ghi nhận. [Integration](INTEGRATION_TEST_REPORT.md) · [System/E2E](E2E_TEST_REPORT.md) · [Acceptance](ACCEPTANCE_TEST_REPORT.md)
- Hồi quy toàn hệ thống đã phát hiện hai điểm phụ thuộc vào dữ liệu dùng chung trong ca browser cư dân và thống kê. Đã chỉnh tra cứu/phân trang, cấp tháng riêng và cố định ngày giao dịch thử. [Sửa lỗi](BUG_FIX_REPORT.md) · [Hồi quy](REGRESSION_TEST_REPORT.md)
- Mốc trước Final Review đạt **167/167 backend**, gồm **4/4 ca browser** trên MySQL cô lập, và **34/34 frontend**. Không có ca bị bỏ qua. Frontend lint/build và Maven `verify` đều thành công. [Kết quả từng lượt](REGRESSION_TEST_REPORT.md)
- Final Review đạt **170/170 backend** và **34/34 frontend**, 0 SKIP, frontend lint/build và Maven `verify` thành công. Edge/MySQL đạt 4/4 ca, gồm 16 kịch bản nghiệp vụ và ca XSS riêng. Lượt 169/170 trước đó được giữ lại cùng nguyên nhân đếm migration. [Kết quả cuối](REGRESSION_TEST_REPORT.md)

## Kết quả của sáu nhóm bảo mật

| Nhóm | Kết luận và phạm vi |
| --- | --- |
| [Authentication](AUTHENTICATION_TEST_REPORT.md) | AUTH-03 và AUTH-04 đã có bản sửa. Tài khoản đã đăng ký dùng MySQL. Số chưa đăng ký dùng map RAM giới hạn dung lượng. Phản hồi thất bại cho số tồn tại và không tồn tại được kiểm tra bằng fixture. Chưa đo timing thống kê. |
| [Authorization](AUTHORIZATION_TEST_REPORT.md) | Các ca phân quyền Admin/Manager, người chưa xác thực, tài khoản thu hồi vai trò, định danh hộ/nhân khẩu và quyền xuất qua các phép thử đã chọn. |
| [Input Validation](INPUT_VALIDATION_SECURITY_TEST_REPORT.md) | Các ca hiện có cho tham số truy vấn, hiển thị dữ liệu và Excel được đưa vào hồi quy. Hai lỗi luồng browser rộng được xử lý ở lớp test. |
| [Session & CSRF](SESSION_CSRF_TEST_REPORT.md) | Các ca xoay phiên, thu hồi, timeout, token và dữ liệu sau yêu cầu bị từ chối. Profile production local được kiểm tra cờ cookie và xác minh không đăng ký bootstrap demo hay tạo hai tài khoản demo. |
| [Sensitive Data Protection](SENSITIVE_DATA_TEST_REPORT.md) | Kiểm tra BCrypt, DTO, cache, log trong phạm vi chọn, quyền và dữ liệu Excel. Tín hiệu đăng ký trùng và bảo vệ dữ liệu lưu trữ/backup còn mở. |
| [Dependency & Security Configuration](DEPENDENCY_SECURITY_TEST_REPORT.md) | Tắt Swagger/bootstrap demo trong production và nâng Tomcat 11.0.30. Đã đối chiếu advisory công khai theo phiên bản và luồng dùng. SCA toàn cây dependency còn thiếu. |

## Phân loại phát hiện

| Mức | Lỗ hổng hoặc rủi ro | Phân loại và trạng thái |
| --- | --- | --- |
| Critical | Không có phát hiện BlueMoon đã xác nhận ở mức này trong phạm vi đã kiểm tra. | Advisory upstream có thể xếp Critical cho tính năng hoặc phiên bản khác. Phạm vi toàn cây dependency còn chưa kiểm chứng. |
| High | AUTH-03 · Thiếu giới hạn đăng nhập liên tiếp. | Lỗ hổng đã xác nhận trên app, đã sửa và bổ sung regression. Hiệu lực nhiều replica chưa kiểm chứng. |
| High | AUTH-04 · Map đăng nhập đầy làm tài khoản hợp lệ không đăng nhập được. | Lỗi sẵn sàng xác nhận bằng baseline 429 khi gửi thông tin hợp lệ. Đã sửa và thêm hồi quy sức chứa, đồng thời, hết hạn. |
| High | DC-05 · Cookie có thể thiếu Secure khi triển khai với cấu hình dùng chung. | Rủi ro cấu hình đã xử lý trong profile production. Chưa kiểm chứng HTTPS và cấu hình hiệu lực tại staging. |
| Medium | SD-06 · API đăng ký tiết lộ tín hiệu số điện thoại đã đăng ký. | Hành vi xác nhận qua mã và hợp đồng 201/409. Còn mở vì thay hợp đồng đăng ký để loại bỏ tín hiệu. |
| Medium | SD-07 · Bảo vệ CCCD trong DB và backup phụ thuộc môi trường. | Rủi ro cấu hình. Mã hóa, quyền vận hành và lưu trữ chưa kiểm chứng. |
| Medium | DC-06 · Swagger/OpenAPI công khai khi bật và cấu hình demo cần được cách ly. | Rủi ro cấu hình đã xử lý trong profile production. |
| Medium | Cố ý làm một tài khoản hết lượt. | Rủi ro còn tồn tại. Người thử sai có thể làm một số điện thoại đã biết tạm mất khả năng đăng nhập. Yêu cầu bị từ chối không kéo dài cửa sổ, không đổi trạng thái tài khoản và không hủy phiên hiện có. |
| Low | DC-01 / DC-02 · Phiên bản Tomcat và POI trong dải advisory. | Tomcat đã nâng lên 11.0.30. Luồng nhập OOXML cần cho advisory POI chưa thấy trong runtime BlueMoon, nên giữ phiên bản. |

## Quyết định phát hành

**GO cho commit/push nhánh feature để review.** Hồi quy cục bộ đã đạt, `git diff --check` sạch và các thay đổi kế thừa vẫn còn trong working tree. Danh sách toàn bộ trạng thái Git cục bộ ở `backend/target/login-review-working-tree.txt`.

**NO-GO cho production.** Còn thiếu kiểm chứng TLS/proxy, giới hạn tại ingress và bảo vệ DB/backup ở staging, quét dependency đầy đủ, quyết định SD-06 và sign-off nghiệp vụ. DB là nguồn trạng thái chung của tài khoản đã đăng ký. Hồi quy xác minh giao dịch đồng thời và truy cập cùng DB từ hai đối tượng service, còn topology nhiều backend thật chưa được kiểm tra.

## File thay đổi trong Final Review

- Backend và migration gồm [AccountController.java](../backend/src/main/java/vn/bluemoon/account/AccountController.java), [LoginAttemptLimiter.java](../backend/src/main/java/vn/bluemoon/account/LoginAttemptLimiter.java), [AccountLoginAttempts.java](../backend/src/main/java/vn/bluemoon/account/AccountLoginAttempts.java) và [V20__account_login_attempts.sql](../backend/src/main/resources/db/migration/V20__account_login_attempts.sql).
- Test gồm [LoginAttemptLimiterTests.java](../backend/src/test/java/vn/bluemoon/account/LoginAttemptLimiterTests.java), [LoginCapacityIntegrationTests.java](../backend/src/test/java/vn/bluemoon/account/LoginCapacityIntegrationTests.java), [AccountMigrationTests.java](../backend/src/test/java/vn/bluemoon/AccountMigrationTests.java), [ApartmentSchemaTests.java](../backend/src/test/java/vn/bluemoon/resident/ApartmentSchemaTests.java) và [SessionSecurityTests.java](../backend/src/test/java/vn/bluemoon/SessionSecurityTests.java).
- Báo cáo cập nhật gồm tổng kết này và [Session/CSRF](SESSION_CSRF_TEST_REPORT.md), [Input Validation](INPUT_VALIDATION_SECURITY_TEST_REPORT.md), [Acceptance](ACCEPTANCE_TEST_REPORT.md), [Authentication](AUTHENTICATION_TEST_REPORT.md), [Regression](REGRESSION_TEST_REPORT.md) và [Bug Fix](BUG_FIX_REPORT.md).
- Tài liệu dự án gồm [STATE.md](STATE.md), [CHANGELOG.md](../CHANGELOG.md), [DECISIONS.md](DECISIONS.md), [README.md](../README.md) và [hướng dẫn local](Huong_Dan_Cai_Dat_Local.md). Các thay đổi kế thừa về refactoring, browser, báo cáo và runner vẫn nằm trong working tree.
