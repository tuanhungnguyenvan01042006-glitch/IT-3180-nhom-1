# Sprint 02 — Báo cáo preflight P00

Ngày kiểm tra: **2026-12-09 (Asia/Bangkok)**. Phạm vi: audit và tài liệu; không triển khai T01–T23/I01, không đổi dependency/schema/business code, không commit/push/merge/fetch/checkout.

**P00: DONE ở phạm vi audit/tài liệu, chờ người dùng review. Baseline nền tảng: PASS với các giới hạn dưới đây. Sprint 2 chưa được phép nghiệm thu nghiệp vụ; contract nhóm chưa được phê duyệt.** Acceptance P00 cho phép ghi rõ NOT RUN nếu thiếu môi trường; lần này đã chạy được H2, MySQL riêng và frontend snapshot. Không suy diễn test nền tảng thành kiểm thử Sprint 1/2.

## Baseline Git và phạm vi bảo toàn

| Hạng mục | Bằng chứng |
|---|---|
| Nhánh hiện tại | `feature/sprint-02`, tracking `origin/feature/sprint-02`. |
| HEAD | `e85c38f656b8968ee0eb6186059c4a4944009f2b` — Document team collaboration rules. |
| Main local/remote | Cùng e85c38f tại thời điểm `git ls-remote --heads origin` thành công; remote refs local ban đầu chỉ biết main/sprint-02. Không fetch nên không thêm remote-tracking branch. |
| Remote | `origin`: https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1.git |
| Working tree trước P00 | `.gitignore` modified (thêm `note`, `task`), `note.md` untracked. Giữ nguyên nội dung và không stage. Không đọc/ghi note cá nhân. |
| Bộ task | `task/sprint-02/*` tồn tại local nhưng bị ignore bởi `.gitignore:11:task`, chưa tracked. Cập nhật contract/STATE local theo yêu cầu; không tự sửa ignore hoặc force-add. Bằng chứng và đặc tả được lưu trong docs để bàn giao cùng PR sau này. |
| Nhánh S01 chưa tích hợp | `feature/s01-us01-registration` tại d6c1169bbebd67d42a06836b10f7f8306ba15f8a; `feature/s01-us02-us04-account-management` tại 4caba44188bc656b1abc0a172d4ffb07c8b78fcd. Đọc qua GitHub API/raw theo commit, không merge/chạy code nhánh này. |

Đã đọc AGENTS, README, CONTRIBUTING, docs/STATE, quy tắc nhóm, release plan, DECISIONS, requirements/use cases/architecture/ERD, kế hoạch bốn người, backlog S01/S02 và bộ quy tắc/contract/STATE/P00; đối chiếu dependency/acceptance của 23 task và I01. Các yêu cầu chi tiết chưa được nguồn gốc xác nhận giữ là đề xuất trong [đặc tả](Sprint_02_Technical_Spec.md), không tự đổi phạm vi.

## Inventory code, kiến trúc và database

| Thành phần | Hiện có ở HEAD / còn thiếu |
|---|---|
| Backend | `backend/pom.xml`: Java 25, Spring Boot 4.0.10, WebMVC/JPA/Validation/Flyway/MySQL, springdoc 3.2.1; H2 test-scope và starter test. Maven Wrapper 3.3.4 tải Maven 3.10.2. Chưa có Spring Security dependency tại HEAD. |
| Java packages | `vn.bluemoon.BluemoonApplication`; account/resident/fee/payment/reporting chỉ có package-info. Không controller/service/repository/entity/DTO nghiệp vụ, không actor adapter. Modular monolith mới ở mức khung, chưa chứng minh phân quyền. |
| Flyway | Một file `backend/src/main/resources/db/migration/V1__baseline.sql`: SELECT 1, chưa bảng nghiệp vụ/users. `ddl-auto=validate`, `open-in-view=false`, Flyway enabled; DB_URL/DB_USERNAME/DB_PASSWORD bắt buộc. |
| DB đang chạy (chỉ đọc) | Compose container `it-3180-nhom-1-mysql-1`, MySQL 8.4.13, healthy, bind 127.0.0.1:3306, volume mysql_data. SHOW TABLES chỉ có flyway_schema_history; version=1, baseline, checksum=-1152188377, success=1. Không có users hoặc bảng Sprint 2. Không thay dữ liệu/volume này. |
| Frontend | React/ReactDOM ^19.3.1; TypeScript ~7.0.2; Vite ^8.4.0; plugin-react ^6.3.0; oxlint ^1.94.0 theo package.json, package-lock là nguồn phiên bản cài. Build snapshot dùng Vite 8.4.2. App.tsx layout quản trị tiếng Việt; App.css/index.css responsive. Chưa router/auth context/API client/module nghiệp vụ ở HEAD. |
| CI | `.github/workflows/ci.yml`: Java 25, MySQL 8.4 service + TEST_DB_* chạy wrapper verify; Node 24 chạy npm ci/lint/build. Chưa có frontend test script/E2E hay test nghiệp vụ. Không xác nhận lại trạng thái run CI mới từ lượt này. |
| Test config | `BluemoonApplicationTests`: contextLoads và GET /v3/api-docs=200. Default H2 MODE=MySQL; đổi DB bằng TEST_DB_URL/TEST_DB_USERNAME/TEST_DB_PASSWORD. Không có Maven/Spring profile integration riêng; không bịa tên profile. |

## Sprint 1 và trạng thái phối hợp

[Issues công khai](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues) còn mở các task EP02. GitHub API xác nhận #11/#15/#19/#22 đều open, assigned `tuanhungnguyenvan01042006-glitch`. Có [PR #27](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/pull/27) mở từ nhánh account-management tại 4caba441; chưa có bằng chứng phê duyệt/merge. Không có issue mở tên P00/S02- trong kết quả API đã kiểm tra. Project riêng tư chưa đọc được, không khẳng định trạng thái cột hoặc đã cập nhật. Không tạo/gán Issue hay gửi bình luận trong lượt này; người dùng/đầu mối cập nhật sau review.

Đã đọc DDL/security/controller/client từ commit PR #27 (ứng viên, **không phải contract đã merge**):

| Điểm tích hợp | Bằng chứng ứng viên / khoảng cách với Sprint 2 |
|---|---|
| User ID/status | V2 có users.id BIGINT signed auto_increment, PENDING/ACTIVE/LOCKED, roles/user_roles; V3 thêm auth_version và ADMIN/ACCOUNTANT/MANAGER. Không có ở schema local. |
| Actor | Session giữ accountId Long/authVersion; principal username; AccountSecurity package-private. Chưa có interface lấy actor ID cho module khác; cần người phụ trách S01 #15/#22 xuất adapter, không sao chép logic session vào resident. |
| Auth | Session cookie, CSRF endpoint, ACTIVE/auth_version/role check mỗi request; `/api/admin/**` ADMIN, các path khác yêu cầu authenticated. Chưa có phân quyền read/write/PII cho API Sprint 2. |
| HTTP/client | Prefix /api, ID số, account DTO full_name, registration lỗi {message}, một số lỗi framework/sendError. accountApi.ts lấy CSRF trước write, hardcode 409=trùng username; chưa xử lý fieldErrors nghiệp vụ Sprint 2. |
| Frontend | PR sửa App.tsx/App.css và Vite proxy /api; thêm accountApi, điều hướng state; chưa router/auth context công khai. Không tích hợp theo giả định layout HEAD sẽ giữ nguyên. |
| Migration | V2/V3 đã xuất hiện trên nhánh S01/PR đang mở; không cấp hai số đó cho Sprint 2. Đề xuất chờ merge users/security trước và cấp B–G từ V4, cần xác nhận registry. |

Đối chiếu [đặc tả §11](Sprint_02_Technical_Spec.md#11-quyết-định-cần-duyệt-và-đầu-mối): D01–D10 còn OPEN. Không có người xác nhận/commit/PR xác nhận contract chung. Nguồn đã xác lập chỉ gồm phạm vi v1.0, kiến trúc, BigDecimal/DECIMAL, bảo toàn lịch sử và backend authorization trong AGENTS/DECISIONS; không coi các tham số mới là quyết định đã duyệt.

## Môi trường và kết quả baseline thực chạy

| Kiểm tra / lệnh | Kết quả và giới hạn |
|---|---|
| `java -version` / JAVA_HOME ban đầu | Java 24.0.2, JAVA_HOME jdk-24, không đúng pom Java 25. Tìm thấy Temurin `C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot`; đặt JAVA_HOME **chỉ trong process test**, thực chạy Java 25.0.5.1. Không sửa cấu hình máy/repo. |
| Node/npm | Node v24.19.0, npm.cmd 11.17.0. `npm` PowerShell bị ExecutionPolicy chặn; dùng npm.cmd, không đổi ExecutionPolicy. |
| Docker | Client/server 29.10.1, Compose v5.8.1. Sandbox ban đầu denied config/pipe; kiểm tra ngoài sandbox thành công. com.docker.service Stopped không có nghĩa engine Desktop không chạy. Không cài MySQL hay khởi động lại Docker. |
| `.env`/DB env | `.env` đã có, không in/đổi giá trị; DB_URL/DB_USERNAME/DB_PASSWORD chưa export trong shell ban đầu. Spring không tự đọc .env. Test dùng TEST_DB_* riêng, không lấy credentials dev đưa vào tài liệu. |
| `git ls-remote --heads origin` | Sandbox mất kết nối; chạy ngoài sandbox PASS, phát hiện các nhánh S01 mới. `gh` và mysql CLI host không tìm thấy trên PATH; đọc GitHub API public/MySQL CLI trong container. |
| `docker compose config --quiet` | PASS, exit 0 khi có quyền đọc cấu hình. Không xuất config có secrets. |
| `docker compose ps` / SHOW TABLES/history | PASS, healthy, trạng thái schema V1 như inventory; chỉ truy vấn đọc. |
| `backend: .\mvnw.cmd --batch-mode verify` với JDK 25, H2 mặc định | PASS: 2 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS, 26.226s. Lần sandbox đầu wrapper không khởi động được; ngoài sandbox chạy thành công, không sửa wrapper. |
| Cùng lệnh với TEST_DB_* MySQL riêng | PASS: 2 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS, 12.722s. Container `bluemoon-p00-62aee7b95277`, mysql:8.4 thực tế 8.4.13, port ngẫu nhiên loopback, DB bluemoon_p00, data tmpfs, credentials ngẫu nhiên không lưu/in. Flyway clean schema áp dụng V1 thành công, checksum -1152188377, success 1; container --rm đã stop và xác minh không còn. |
| MySQL nâng cấp schema Sprint 1/2 | **NOT RUN**: không có migration nghiệp vụ tại HEAD; không chạy DDL chưa review từ PR khác. P00 chỉ xác minh baseline V1 sạch và đọc schema V1 dev; chưa chứng minh nâng cấp V2+ hoặc bất kỳ FK nghiệp vụ. |
| `frontend: npm.cmd ci --no-audit --no-fund` tại repo | Bị EPERM, đầu tiên sandbox rmdir @oxlint, ngoài sandbox unlink rolldown native binding; port 5173 đã có listener. Không dừng process hoặc xóa node_modules để lách. Lệnh ci có thể đã thay đổi một phần dependencies local trước khi lỗi, không coi môi trường node_modules repo đã được cài sạch. |
| Snapshot frontend trong TEMP, cùng package-lock/source/config/.gitignore; `npm.cmd ci --no-audit --no-fund`, `npm.cmd run lint`, `npm.cmd run build` | PASS: ci cài 29 packages, lint exit 0, build exit 0, tsc + Vite 8.4.2 tạo bundle (17 modules). Snapshot: `%TEMP%\bluemoon-p00-frontend-86e7d80a891a4b1c924f18a1ad9f1f36`. Lần snapshot đầu thiếu .gitignore làm lint quét node_modules và fail; đã bổ sung đúng .gitignore của repo và chạy lại PASS, không sửa rule/source để che lỗi. Snapshot được giữ để truy vết, không phải artifact cần commit. |
| Browser/manual nghiệp vụ | **NOT RUN**: không có chức năng Sprint 2 tại HEAD. Không dùng dev server đang chạy để khẳng định UI/auth thật. App startup + OpenAPI HTTP đã được hai test backend kiểm tra; chưa chạy standalone spring-boot:run dùng DB dev. |
| Test nghiệp vụ / quyền / cạnh tranh Sprint 2 | **NOT RUN**: chưa triển khai; matrix trong đặc tả là kế hoạch, không phải test đã pass. |
| `git diff --check` + kiểm tra tài liệu | PASS; đã kiểm thêm cả sáu file mới/sửa/ignored: 0 link local hỏng, 0 whitespace cuối dòng; mapping đúng 23/23 task, 23 ID duy nhất. `git diff --exit-code HEAD -- backend frontend compose.yaml .github AGENTS.md CONTRIBUTING.md README.md docs/DECISIONS.md` exit 0. Không chỉ dựa vào diff tracked vốn không bao gồm file mới/ignored. |

Để tái lập backend: trong PowerShell đặt JAVA_HOME tới JDK25 nêu trên rồi chạy wrapper verify tại backend. H2 không cần DB env. Với MySQL chỉ đặt TEST_DB_URL/USERNAME/PASSWORD cho **DB test riêng**, không dùng DB dev chung; không có profile bổ sung. Frontend cần source/config/.gitignore giống repo và npm ci từ lock; nếu native binding đang bị process khác giữ thì dùng snapshot TEMP riêng như lượt này.

Cảnh báo không làm fail build: metadata Maven repo flyway-community trả 401 nhưng artifact cần thiết lấy được; Flyway cảnh báo MySQL 8.4 mới hơn mức đã verify 8.1; Mockito dynamic agent warning. Không tự nâng dependency để xử lý cảnh báo trong P00; migration nghiệp vụ sau này vẫn phải test MySQL thật.

## Acceptance P00 và bước tiếp theo

| Acceptance | Kết quả / bằng chứng |
|---|---|
| Audit baseline/branch/file/test thực, không business code | Đạt ở phạm vi tài liệu; inventory và bảng lệnh trên; không đổi backend/frontend/compose/CI/migration. |
| Đặc tả đủ 23 task, schema/API/permission/dependency, câu hỏi có chủ sở hữu | Đạt: đặc tả §1–11, mapping đúng T01–T23, ma trận test và D01–D10. Chủ trì là đề xuất theo kế hoạch; S01 issues có assignee đã xác minh, S02 chưa được gán. |
| Flyway an toàn, quyết định trước code rõ | Đạt: §8 + phát hiện V2/V3 trên PR #27; thứ tự logic, registry cần duyệt, không giả users/FK và không sửa migration cũ. |
| Không fake account/public API; cập nhật STATE | Đạt: chỉ thay tài liệu, cập nhật cả STATE dự án và STATE bộ task local. Fail closed mới là thiết kế, chưa tuyên bố đã test guard runtime. |

Đề nghị review **D01–D10**, ưu tiên D01/D02/D07/D08 và đồng bộ S01 sau PR được duyệt. Người 1/đầu mối S01 (`tuanhungnguyenvan01042006-glitch` trên #11/#15/#19/#22) xác nhận actor/security/version; người 2 và Ban quản trị chốt nghiệp vụ; người 3 duyệt projection/precision/ngày chốt phí. Người dùng quyết định đưa task local vào quản lý Git hay giữ riêng, không tự sửa ignore. Task tiếp theo dự kiến T01 **chỉ sau khi được giao riêng và gate liên quan được duyệt**; P00 dừng tại bàn giao này.
