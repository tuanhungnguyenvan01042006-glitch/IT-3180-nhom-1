# Báo cáo kiểm thử hồi quy BlueMoon v1.0

**Ngày 17/12/2026 · Nhánh `feature/codex-current`**

## Môi trường và lệnh

Windows, Temurin JDK 25, Maven 3.10.2, Node.js 24.22.0, Vite 8.4.2 và Edge headless. Runner dùng MySQL 8.4.13 trên Docker Engine 29.9.1, schema test riêng, cổng loopback ngẫu nhiên, tmpfs và tài khoản tạm. Browser dùng frontend đã build, proxy test cùng origin và endpoint backend thật. Một số ca unit/wiring không cần DB. Ca HTTP bảo mật dùng dữ liệu tổng hợp.

```powershell
Push-Location frontend
npm.cmd run lint
npm.cmd test
npm.cmd run build
Pop-Location
$env:APARTMENTS_UI_DIST = (Resolve-Path .\frontend\dist).Path
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\Test-ApartmentsMySql.ps1
```

Lượt Windows dùng `-MavenExecutable` với Maven 3.10.2 do wrapper đã tải. Runner gọi `verify` với mặc định toàn bộ test Surefire, đồng thời thực hiện backend build, migration, test phân quyền, tính phí, thanh toán nhiều lần, điều chỉnh/hủy, idempotency, đồng thời và rollback.

## Các lượt thực thi

| Lượt | Kết quả |
| --- | --- |
| Baseline browser trước sửa | 4 PASS, 0 FAIL, 0 SKIP, `BUILD SUCCESS`. Có ba luồng E2E nghiệp vụ và một ca browser XSS chuyên biệt. |
| Full đầu, trước chỉnh fixture browser và nâng Tomcat | 167 ca, 165 PASS, 2 FAIL, 0 ERROR, 0 SKIP. Thống kê dùng chung tháng 01/2033; cư dân tìm hộ đã sửa ở trang đầu sau khi xóa bộ lọc. `BUILD FAILURE` ở Surefire. |
| **Full trước Final Review với Tomcat 11.0.30** | **167 PASS, 0 FAIL, 0 ERROR, 0 SKIP.** Maven `BUILD SUCCESS` và đóng gói lại JAR Spring Boot. 70 ca unit, 93 ca tích hợp/API/migration/wiring và 4 ca browser, gồm 16 kịch bản nghiệp vụ cùng một ca XSS chuyên biệt. |
| Frontend | Lint PASS, test 34 PASS, 0 FAIL, 0 SKIP, build TypeScript/Vite PASS. Các ca client dùng mock tại biên mạng, browser thật nằm trong lượt Maven. |

Ở mốc 167 ca, `AccountSecurityTests` 5/5, `LoginAttemptLimiterTests` 2/2, `SessionSecurityTests` 2/2, `ResidentSecurityIntegrationTests` 2/2. Các ca quyền và an toàn workbook trong `ReportingIntegrationTests` đi qua trong lượt 15/15 của class này. Ba bộ browser nghiệp vụ và ca XSS riêng đều chạy với `APARTMENTS_UI_DIST`.

## Final Review – AUTH-04

| Lượt | Kết quả |
| --- | --- |
| Baseline sức chứa | 1 ca, 0 PASS, 1 FAIL. Sau khi lấp map bằng fixture, đăng nhập hợp lệ trả 429 thay vì 200. Log `login-capacity-before.log`. |
| Lượt xác minh đầu | Lỗi biên dịch test vì Java suy ra `Object` cho các `Callable`; Maven dừng trước Surefire. Đã khai báo kiểu kết quả, giữ assertion. Log `login-capacity-after.log`. |
| Hồi quy chuyên biệt MySQL | 14 PASS, 0 FAIL, 0 ERROR, 0 SKIP, `BUILD SUCCESS`. Gồm 2 ca limiter RAM, 3 ca tích hợp sức chứa và đồng thời, 3 ca migration, 5 ca tài khoản và 1 ca xác minh production không bootstrap demo. Log `login-capacity-verified.log`. |
| Full đầu với V20 | 170 ca, 169 PASS, 1 FAIL, 0 ERROR, 0 SKIP. `ApartmentSchemaTests` đếm sáu migration tới V19 trên lệnh migrate tới latest; V20 làm số thực tế là bảy. Đã giữ assertion sáu bước ở đích V19, thêm assertion riêng một bước V19 → V20, kiểm tra version, dữ liệu tài khoản và chạy lại không áp dụng lặp. Log `login-review-full-mysql.log`. |
| **Full cuối Final Review** | **170 PASS, 0 FAIL, 0 ERROR, 0 SKIP**, `BUILD SUCCESS`. 70 unit, 96 tích hợp/API/migration/wiring và 4 ca Edge gồm 16 kịch bản nghiệp vụ và ca XSS riêng. MySQL 8.4.13 xác minh nâng cấp V19 → V20, build đóng gói JAR thành công và cả hai ca phiên/production demo đều PASS. Log `login-review-final-mysql.log`. |
| Frontend sau Final Review | 34 PASS, 0 FAIL, 0 SKIP. Lint và build đều PASS. Log test `login-review-frontend-test.log`. |

Các log ở `backend/target/`. Ca mới bao phủ map đạt dung lượng, phục hồi dung lượng đúng hạn, tài khoản hợp lệ khi map đầy, các phiên đồng thời dùng cùng giới hạn, yêu cầu bị từ chối không kéo dài thời hạn và reset trễ không làm mất giới hạn của cửa sổ mới. Kiểm tra phụ trên một hàng H2 trong bộ nhớ xác nhận cú pháp và giá trị mặc định của V20. Toàn bộ hồi quy dữ liệu dùng MySQL cô lập.

## Minh chứng và giới hạn

- Log cục bộ dưới `backend/target/` gồm `baseline-browser.log`, `regression-mysql.log`, `regression-final-mysql.log`, `regression-frontend-test.log`, XML Surefire và log từng browser. Browser lưu workbook mẫu nợ, đóng góp và nhân khẩu để đọc lại bằng POI.
- Kiểm tra JAR cuối xác nhận có `application-production.properties` và cả ba module Tomcat nhúng ở 11.0.30. Sau lượt cuối, Docker không liệt kê container nào với tiền tố của runner MySQL thử nghiệm.
- Các phép thử cấu hình production chạy cục bộ: cờ cookie được đọc từ header thật, thời gian hết hạn được kiểm tra với override một phút cho test. Phiên mặc định 30 phút theo mã cấu hình.
- Flyway cảnh báo MySQL 8.4 mới hơn phiên bản mà dependency hiện tại ghi đã xác minh. Migration của dự án, fixture nâng cấp và các kiểm tra toàn vẹn vẫn đạt trong lượt MySQL 8.4.13 này.
- Chưa xác minh TLS/HSTS và proxy staging, mã hóa dữ liệu/backup, toàn bộ cây advisory, phiên phân tán nhiều replica, in vật lý và trình duyệt ngoài Edge. SD-06 (tín hiệu tồn tại tài khoản qua đăng ký công khai) còn mở. Chi tiết ở [báo cáo dữ liệu nhạy cảm](SENSITIVE_DATA_TEST_REPORT.md) và [báo cáo cấu hình/dependency](DEPENDENCY_SECURITY_TEST_REPORT.md).
