# Sửa tích hợp Sprint 1 và Sprint 2 — 2026-12-09

**Kết quả: DONE trong phạm vi các chức năng đã triển khai.** Backend/MySQL local khởi động thành công; regression H2 và MySQL đều 68/68 PASS, không skipped. Frontend 15/15 PASS, lint/build PASS; browser chạy với tài khoản và security thật. Không coi toàn Sprint 2 hoặc T23 đã hoàn thành.

Nhánh `feature/sprint-02`, HEAD `e5e1470e39b892b487780e69c4785567d00e4e32`; trạng thái merge và các thay đổi staged có sẵn được giữ nguyên. Không commit, push, merge, reset index hoặc xóa database/volume Compose.

## Nguyên nhân và sửa đổi

| Hiện tượng | Nguyên nhân kiểm chứng | Giải pháp |
|---|---|---|
| GET apartments 404 khi có quyền | Controller/service có điều kiện; mặc định hai cờ tắt. Profile apartments cũ chỉ bật data, không bật API. | Profile hiện bật cả api-enabled/data-enabled và hai Flyway locations production. Không bật profile vẫn đóng resident. Với security Sprint 1, request anonymous trả 401 trước khi tới mapping. |
| Bật API thiếu ApartmentAccess | Sprint 1 chưa cung cấp implementation runtime; implementation cũ chỉ trong ApartmentTestSupport. | Thêm account.ResidentAccessAdapter dùng Authentication của SessionAccountFilter. ACTIVE/auth_version/roles vẫn được filter đối chiếu DB mỗi request; không làm lại đăng nhập, không đọc role từ request. |
| Frontend không mở được Sprint 2 | App giữ màn hình Sprint 1 sau merge, chỉ import ApartmentPage/HouseholdPage mà không render. Build TypeScript lỗi unused imports. | Nối lại hai màn hình với navigation/guard ADMIN và MANAGER; ACCOUNTANT không có navigation và backend từ chối đọc/ghi. Ma trận do người dùng xác nhận trong phiên này. |
| Regression lỗi migration/auth | Test cũ nạp cả V2/V3 production và fixture trùng version; auth fixture/header không tương thích Spring Security thật; một số kỳ vọng 403/404 đã cũ. | Chỉ nạp migrations production; test account đăng ký/đăng nhập qua HTTP, dùng BCrypt, session/cookie và CSRF thật. Cập nhật các kỳ vọng phù hợp; kiểm tra default mapping qua OpenAPI thay vì anonymous request. |
| Client nhận lỗi khi account API thành công | Client Sprint 2 đòi JSON cả khi API Sprint 1 trả 200 body rỗng. | Client chung chấp nhận body rỗng, giữ cookie/CSRF; accountApi bọc client này và giữ thông báo login/register riêng. 401 thông báo App kết thúc phiên, 403 giữ phiên và báo lỗi. |
| Runner MySQL dừng trước khi có kết quả | Windows PowerShell với ErrorActionPreference=Stop coi cảnh báo stderr JVM/Mockito là lỗi khi redirect log. | Tạm dùng Continue riêng lúc gọi Maven, kiểm tra exit code rồi khôi phục preference. Không bỏ qua lỗi Maven. |

EntityScan/EnableJpaRepositories của resident đã có cấu hình riêng đúng điều kiện; giữ phạm vi scan. Bỏ guard kiểm tra file Sprint 1 chỉ dành cho trước merge; Flyway validate và Hibernate ddl-auto=validate giữ nguyên. Loại bỏ auto-configuration tạo user in-memory mặc định không được dùng, giữ SecurityFilterChain và SessionAccountFilter thật. Không sửa SQL migration V1–V7, không dùng clean/repair/outOfOrder.

## Kiểm thử thực tế

| Kiểm tra/lệnh | Kết quả |
|---|---|
| Maven test tập trung ApartmentApiTests, HouseholdApiTests, ResidentApiTests, ApartmentClosedTests, AccountSecurityTests | 22/22 PASS trước regression. |
| backend: `APARTMENTS_UI_DIST=<frontend/dist>` và `.\mvnw.cmd --batch-mode verify` | H2: **68 tests, 0 failure/error/skipped**, BUILD SUCCESS; gồm browser thật. |
| root: đặt APARTMENTS_UI_DIST rồi `.\scripts\Test-ApartmentsMySql.ps1` | MySQL **8.4.13**: **68 tests, 0 failure/error/skipped**, BUILD SUCCESS; gồm browser thật. Container test tmpfs riêng đã dừng. |
| frontend: `npm.cmd test`, `npm.cmd run lint`, `npm.cmd run build` | **15/15 PASS**, lint không cảnh báo, TypeScript/Vite build PASS. |
| root: `.\scripts\Start-BackendLocal.ps1` | Backend thật port **8080**, kết nối MySQL Compose **3306**, Hibernate validate PASS. Database local trước chạy chỉ có V1; Flyway áp dụng V2–V7 thành công, history cả 7 migration success=1. |
| OpenAPI local | Có đủ `/api/apartments`, `/api/households`, `/api/residents` và các operation đã triển khai. |
| Vite đang chạy port **5173** | `/api/auth/csrf` trả **200**, có CSRF token và Set-Cookie JSESSIONID. Anonymous apartments trả **401** qua cả Vite và backend. |

Phạm vi các test:

- Account regression: đăng ký, trùng tài khoản/request cạnh tranh, mật khẩu và BCrypt, login sai/đúng, pending/locked/no-role, profile, quản lý tài khoản, đổi mật khẩu, logout, CSRF và thu hồi nhiều phiên.
- Adapter thật: ADMIN/MANAGER vượt guard trên cả ba nhóm API; ACCOUNTANT bị 403 ở GET/POST/PUT/DELETE và activate, anonymous 401, malformed body không vượt guard, thiếu CSRF bị 403. Đổi vai trò/status qua Admin API làm phiên manager cũ bị từ chối, request lỗi không ghi dữ liệu.
- API/JPA: CRUD căn hộ/hộ/nhân khẩu đã triển khai, vô hiệu hóa giữ ID/lịch sử, precision BigDecimal, duplicate/version conflicts, tham chiếu/FK, activation/head, activation cạnh tranh và rollback. Spy chỉ dùng tạo lỗi flush trong test rollback; không mock xác thực/phân quyền.
- Migration: production V1–V7 trên schema sạch; nâng từ baseline, account V2, Sprint 1 V3 và dữ liệu căn hộ V4; account/marker/area cũ được giữ, constraints/FK được kiểm tra, validate và migrate lại không đổi dữ liệu. Hai AccountMigrationTests nay thực sự chạy trên MySQL khi dùng runner, không còn âm thầm dùng H2.
- Browser Edge headless với **H2 và MySQL thật**: form login manager/admin, căn hộ create/read/edit/deactivate/duplicate, mã bất biến/decimal; tạo/sửa ghi chú hộ nháp, thêm nhân khẩu, activation chủ hộ, vô hiệu hóa hộ nháp rỗng; ACCOUNTANT không có navigation và API trả 403; pending/locked không đăng nhập; phiên hết về login; Admin mở quản lý tài khoản; ảnh desktop và kiểm tra 320px không tràn trang.
- Browser dùng frontend build và proxy chỉ chuyển tiếp cookie/header, không thêm authorization. Probe Vite local kiểm tra proxy thật riêng. Không tuyên bố browser CRUD đã chạy trên database Compose của người dùng: dữ liệu CRUD/tài khoản tổng hợp nằm trong DB test riêng.

Bằng chứng local (ignored, không đưa vào Git): `backend/target-integration-h2.log`, `backend/target-integration-mysql.log`, `backend/target-local-startup.log`, `backend/target/integration-evidence/{h2,mysql}/TEST-*.xml`, ảnh/log trong các thư mục `browser`, và `backend/target/integration-evidence/local-probe.json`. Token/mật khẩu không ghi vào probe hoặc tài liệu.

Lượt H2 đầu thất bại một browser test do harness chọn nút navigation Đăng nhập thay vì submit; đã sửa và chạy lại PASS. Lượt MySQL đầu bị runner PowerShell dừng bởi stderr warning; kết quả 68/68 bên trên là lượt chạy lại sau sửa runner, không suy diễn từ lượt bị dừng.

## File thay đổi trong lượt sửa tích hợp

Các file dưới đây là thay đổi bổ sung trên nội dung sau merge; không liệt kê toàn bộ mã Sprint 1 staged có sẵn.

- `backend/src/main/java/vn/bluemoon/BluemoonApplication.java`
- `backend/src/main/java/vn/bluemoon/account/ResidentAccessAdapter.java` (mới)
- `backend/src/main/java/vn/bluemoon/resident/ApartmentDataConfiguration.java`
- `backend/src/main/resources/application-apartments.properties`
- `backend/src/test/java/vn/bluemoon/AccountMigrationTests.java`
- `backend/src/test/java/vn/bluemoon/BluemoonApplicationTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ApartmentApiTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ApartmentBrowserTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ApartmentClosedTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ApartmentPersistenceTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ApartmentSchemaTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ApartmentTestSupport.java`
- `backend/src/test/java/vn/bluemoon/resident/HouseholdActivationRollbackTests.java`
- `backend/src/test/java/vn/bluemoon/resident/HouseholdApiTests.java`
- `backend/src/test/java/vn/bluemoon/resident/HouseholdPersistenceTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ResidentApiTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ResidentPersistenceTests.java`
- `backend/src/test/java/vn/bluemoon/resident/ResidentSecurityIntegrationTests.java` (mới)
- `frontend/src/App.tsx`, `frontend/src/accountApi.ts`, `frontend/src/api.ts`
- `frontend/tests/browser-smoke.mjs`, `frontend/tests/account-client.test.mjs` (mới)
- `scripts/Start-BackendLocal.ps1` (mới), `scripts/Test-ApartmentsMySql.ps1`
- `README.md`, `CHANGELOG.md`, `docs/STATE.md`, `docs/DECISIONS.md`, báo cáo này; cập nhật ghi chú local `task/sprint-02/STATE.md` (thư mục task hiện bị Git ignore).

## Giới hạn và bàn giao

- Database Compose local hiện **0 tài khoản**, không tự tạo tài khoản/mật khẩu mặc định. Đăng ký bằng UI rồi bootstrap Admin theo README; sau đó dùng Admin UI kích hoạt và cấp MANAGER/ADMIN cho tài khoản cần kiểm thử. Login/browser regression dùng tài khoản tổng hợp trong DB test qua cơ chế xác thực production.
- Không còn blocker kỹ thuật trong phạm vi tích hợp các chức năng hiện có. Chưa nghiệm thu toàn Sprint 2: search/màn hình nhân khẩu riêng, biến động, chuyển/tách hộ, lịch sử actor và cư trú thuộc các task chưa triển khai; không mở rộng trong lượt này. Không có chức năng v2.0.
- Cảnh báo thư viện về Flyway chưa liệt kê MySQL 8.4 trong dải verified và Mockito self-attach vẫn xuất hiện; thực tế migrate/validate/CRUD/concurrency/rollback trên MySQL 8.4.13 đều PASS. Không nâng dependency ngoài phạm vi.
- Đã đọc GitHub Issues công khai: #15/#19/#22/#26 và PR #27 vẫn mở tại thời điểm kiểm tra. Không có gh CLI; không xác minh được Project riêng tư, không tạo/cập nhật Issue/Project hoặc gửi bình luận. Theo dõi liên quan: https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/26 và https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/pull/27 .
- Review/commit merge vẫn do người dùng/nhóm thực hiện. Báo cáo này chỉ xác nhận kết quả local của mã hiện có.

## Khởi động từ root

Chuẩn bị Java 25, Node 24, Docker và `.env` theo `.env.example`. Mỗi nhóm lệnh chạy trong terminal riêng:

```powershell
docker compose up -d
```

```powershell
.\scripts\Start-BackendLocal.ps1
```

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev -- --port 5173 --strictPort
```

Mở http://localhost:5173 ; backend http://localhost:8080 ; Swagger http://localhost:8080/swagger-ui/index.html . Trong phiên bàn giao backend và Vite đã chạy; không mở thêm backend thứ hai chiếm port 8080. Cách chạy trực tiếp không dùng script, cấu hình env và bootstrap Admin xem README.

## Bổ sung: thông báo đổi mật khẩu — 2026-12-09

- Người dùng báo UI chỉ hiển thị “Không thể thực hiện yêu cầu” sau khi bấm Đổi mật khẩu. AccountController đã phát lý do bằng ResponseStatusException nhưng response mặc định của Spring Boot loại bỏ message: test trước sửa tái hiện HTTP 400 chỉ có timestamp/status/error/path. Ảnh không đủ xác định người dùng đã nhập sai trường nào.
- Thêm AccountErrors chỉ áp dụng cho AccountController: trả message nghiệp vụ cố định và thông báo validation mật khẩu; không trả rejected value, password/hash hoặc lỗi SQL. Không đổi cơ chế xác minh mật khẩu hiện tại, BCrypt, CSRF hoặc thu hồi phiên.
- AccountSecurityTests bổ sung ca sai mật khẩu/thiếu độ dài: request bị từ chối không đổi auth_version, phiên và mật khẩu cũ vẫn dùng được; response không chứa mật khẩu. Test trước sửa FAIL đúng phần message; sau sửa H2 AccountSecurityTests/RegistrationTests **5/5 PASS**.
- MySQL 8.4.13 cô lập: AccountSecurityTests/RegistrationTests/ApartmentBrowserTests **6/6 PASS**, không skipped. Browser xác minh thông báo sai mật khẩu hiện tại, sửa đầu vào đúng rồi đổi mật khẩu thành công và đăng nhập lại; regression navigation/role/CRUD cũ cùng browser PASS. Frontend **16/16 PASS**, lint/build PASS. Không chạy lại toàn bộ 69 test vì phạm vi sửa chỉ response lỗi tài khoản.
- Kiểm thử dùng tài khoản tổng hợp trong DB test riêng, không đổi/reset mật khẩu Admin local. Backend local được khởi động lại để nạp bản sửa; người dùng cần đăng nhập lại.
- File bổ sung: backend/src/main/java/vn/bluemoon/account/AccountErrors.java; cập nhật AccountSecurityTests.java, frontend/tests/account-client.test.mjs, frontend/tests/browser-smoke.mjs, CHANGELOG.md, docs/STATE.md và mục báo cáo này. Bằng chứng: backend/target-password-error-before.log, target-password-error-after.log, target-password-mysql.log và target/integration-browser/browser.log. Không commit/push.