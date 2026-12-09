# Báo cáo giải quyết conflict Sprint 1 → Sprint 2

Ngày kiểm tra: 2026-12-09. Phạm vi: giải quyết conflict, kiểm tra dependency và xác minh tích hợp; không phát triển tính năng hoặc refactor.

## Trạng thái Git và cách xử lý

- Nhánh hiện tại: `feature/sprint-02`; HEAD ban đầu `e5e1470e39b892b487780e69c4785567d00e4e32`.
- `MERGE_HEAD` và `origin/sprint-01` cùng trỏ tới `7875970ed97f5f0b4b5bea9466bc7837d2ab24a5`. Không fetch hoặc thay đổi đầu nhánh trong lần xử lý này.
- Ban đầu có 4 file unmerged. Các thay đổi đã stage khác là kết quả merge sẵn có, được giữ nguyên.

| File | Số vùng conflict | Kết quả |
|---|---:|---|
| `CHANGELOG.md` | 1 | Giữ nội dung Sprint 1 trong vùng conflict; thêm ghi nhận lần tích hợp này. |
| `docs/STATE.md` | 2 | Giữ nội dung Sprint 1 trong cả hai vùng; thêm trạng thái xác minh hiện tại. |
| `frontend/src/App.css` | 1 | Giữ CSS Incoming Change. Toàn bộ nội dung file ban đầu nằm trong một vùng conflict. |
| `frontend/src/App.tsx` | 2 | Giữ import và thân App của Incoming Change; bảo toàn các import component Sprint 2 ngoài vùng conflict và UserEditor. |

Chỉ thay thế từng vùng conflict, không dùng checkout toàn file từ nhánh incoming. Trước khi bổ sung ghi chú tài liệu, đã so sánh với bản sao ban đầu và xác nhận toàn bộ byte ngoài vùng conflict của cả 4 file không đổi. Hai file frontend vẫn đúng kết quả này sau bàn giao. Đã đối chiếu thêm 55 file nguồn, test và migration Sprint 2 với HEAD theo chuẩn hóa xuống dòng của Git: không thay đổi.

Phần điều hướng căn hộ/hộ của Sprint 2 nằm trong vùng conflict của App nên được thay bằng App Sprint 1 theo yêu cầu. Các component, API client, CSS riêng, backend và migration Sprint 2 vẫn được giữ. Chưa nối chúng vào điều hướng tài khoản Sprint 1.

## Dependency và lỗi tích hợp

1. `pom.xml` nhận Spring Security từ Sprint 1, sử dụng phiên bản do Spring Boot hiện tại quản lý. Frontend không thay đổi `package.json` hoặc lockfile trong lần merge; `npm.cmd ls --depth=0` thành công với các dependency đã cài. Không thêm hoặc nâng dependency.
2. Chuỗi migration production gồm V1–V3 tại `db/migration` và V4–V7 tại `db/apartments`, không trùng phiên bản. Profile `apartments` đã tham chiếu đúng hai location này. Kiểm tra độc lập bằng Flyway đạt trên H2 và MySQL cho schema sạch và nâng cấp V1 → V2 → V7, giữ dữ liệu đánh dấu ở V1 và tài khoản PENDING ở V2, kiểm tra auth_version, roles, validate và chạy lại không phát sinh migration.
3. Test Sprint 2 còn nạp `db/sprint1-fixture` cùng `db/migration`: V2/V3 fixture trùng migration thật vừa nhận. Flyway báo `Found more than one migration with version 2`, gây lỗi khởi tạo context và 29 test errors. Không xóa fixture hoặc sửa cấu hình test ngoài conflict trong lần xử lý này.
4. `BluemoonApplicationTests.apartmentApiIsNotRegisteredByDefault` kỳ vọng 404, nhưng request chưa đăng nhập được Spring Security Sprint 1 trả 401. `ApartmentClosedTests.runtimeProfileRequiresActualSprintOneMigrationsBeforeDatabaseWork` vẫn kỳ vọng thiếu V2/V3, trong khi hai file thật đã tồn tại. Đây là hai assertion failures của lượt verify.
5. `ApartmentAccess` chưa có adapter production; bật API Sprint 2 vẫn cần contract quyền đọc/ghi/PII. Fixture `X-Test-Access` và CSRF trong test không thay thế session/CSRF thật của Sprint 1. Hai frontend client cùng dùng endpoint CSRF và headerName/token, nhưng luồng CRUD với phiên thật chưa được xác minh. Không mở API bằng mock hoặc bỏ kiểm tra quyền.
6. Giữ Incoming Change ở thân App khiến hai import không conflict `ApartmentPage` và `HouseholdPage` không còn được dùng. `noUnusedLocals` phát sinh TS6133, chặn build frontend. Giữ nguyên các dòng ngoài conflict theo yêu cầu; chưa tự chọn cách nối điều hướng hoặc xóa import.

## Kết quả chạy thực tế

Môi trường: Temurin Java 25.0.5.1, Node 24.19.0, MySQL image `mysql:8.4` trong container kiểm thử riêng. Maven Wrapper chạy được ngoài sandbox; lần chạy trong sandbox không khởi động được wrapper. Dùng `npm.cmd` vì PowerShell chặn `npm.ps1`; không đổi ExecutionPolicy.

| Lệnh / kiểm tra | Kết quả | Giới hạn |
|---|---|---|
| `frontend: npm.cmd run lint` | Exit 0, 2 cảnh báo unused import | Cùng hai import chặn TypeScript build. |
| `frontend: npm.cmd test` | PASS 13/13 | API client/validation và render XSS; không phải E2E với backend thật. |
| `frontend: npm.cmd run build` | FAIL | TS6133 ở App.tsx cho ApartmentPage và HouseholdPage. |
| `backend: .\mvnw.cmd --batch-mode verify` với H2 mặc định | FAIL: 67 tests, 35 passed, 2 failures, 29 errors, 1 skipped | Lỗi chi tiết tại mục dependency; browser test thủ công bị bỏ qua. |
| `backend: .\mvnw.cmd --batch-mode '-Dtest=AccountSecurityTests,RegistrationTests,AccountMigrationTests' test` với TEST_DB_* trỏ MySQL tạm | PASS 6/6 | 4 test auth/registration dùng MySQL; 2 AccountMigrationTests vẫn dùng H2 cố định trong mã test. |
| Probe Flyway chỉ dùng location production V1–V7 | PASS 4 kịch bản | H2 sạch/nâng cấp và MySQL sạch/nâng cấp; không thay thế kiểm thử CRUD, concurrency hoặc JPA với auth thật. |
| `backend: .\mvnw.cmd --batch-mode '-DskipTests' package` | BUILD SUCCESS | Chứng minh compile/package; toàn bộ verify vẫn FAIL như trên. |
| `npm.cmd ls --depth=0 --prefix frontend` | PASS | Sử dụng node_modules hiện có; không chạy lại npm ci. |
| Quét conflict marker trong toàn bộ file tracked và mã nguồn | PASS, không còn marker | Kiểm tra working tree; Git index được đánh dấu resolved riêng. |
| `git diff --check` | PASS | Kiểm tra lại cả staged diff khi bàn giao. |

MySQL dùng container tên ngẫu nhiên `bluemoon-merge-check-*`, bind loopback với port ngẫu nhiên, dữ liệu tmpfs và mật khẩu sinh tạm không ghi vào tài liệu. Container đã stop và tự xóa sau kiểm tra; database/volume MySQL phát triển không bị thay đổi. Probe Java chỉ nằm trong thư mục TEMP, không thêm vào mã dự án.

Bằng chứng cục bộ: `%TEMP%\bluemoon-merge-resolution-HIuA3y\`, gồm bản sao 4 file conflict trước xử lý, manifest số vùng, `h2-verify.log`, `h2-surefire-reports`, `mysql-account-tests.log`, `mysql-account-surefire-reports`, `h2-production-migrations.log`, `mysql-production-migrations.log`, `backend-package.log` và `MergeMigrationProbe.java`. Bộ report trong `backend/target/surefire-reports` chứa kết quả lượt chạy gần nhất; dùng bản sao `h2-surefire-reports` để truy vết đầy đủ lượt 67 test.

## Việc còn lại và bàn giao

- Conflict đã được xử lý theo chính sách Incoming Change; build frontend và toàn bộ backend verify chưa đạt. Chưa xác nhận tích hợp I01 hoàn tất.
- Cần xử lý cấu hình migration fixture và hai kỳ vọng test đã cũ, thống nhất adapter quyền production, entity/repository giữa hai module và điều hướng frontend, rồi chạy lại verify cùng browser CRUD với session thật. Các điểm chưa có test chạy thành công không được coi là đã tích hợp.
- API GitHub công khai tại thời điểm kiểm tra: [PR #27](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/pull/27) vẫn open, chưa merge; [Issue #28](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/28) vẫn open. Chưa xác minh Project riêng tư; không cập nhật Issue/Project hoặc gửi bình luận.
- Chỉ stage các file giải quyết conflict và báo cáo bàn giao, giữ trạng thái merge chờ người dùng. Không commit, push hoặc merge vào main.
