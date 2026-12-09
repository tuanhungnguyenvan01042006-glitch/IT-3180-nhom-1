# Sprint 2 — Bàn giao Quản lý căn hộ (US05)

Ngày: 2026-12-09. Nhánh `feature/sprint-02`, baseline `e85c38f656b8968ee0eb6186059c4a4944009f2b`. Không commit, push, merge, tạo PR hoặc triển khai task hộ/nhân khẩu. Giữ nguyên `.gitignore` và `note.md` có sẵn từ trước P00.

Người dùng đã xác nhận phần US05 và kế hoạch kiểm thử cô lập trong phiên này. Xác nhận áp dụng mã trim/uppercase ASCII, 1–32 ký tự `[A-Z0-9][A-Z0-9-]*`; tầng 1–100; area DECIMAL(10,2) > 0; mã bất biến; xóa là vô hiệu hóa; `/api/apartments`, ID/area chuỗi; V4 chỉ áp dụng runtime sau V2/V3 thật; API mặc định đóng, giả lập quyền chỉ trong test. Các quyết định P00 ngoài US05 vẫn chưa duyệt.

## Trạng thái và acceptance

| Task | Trạng thái | Bằng chứng |
|---|---|---|
| S02-T01 | DONE | Entity/repository, UQ/CHECK/index; MySQL schema mới và nâng cấp V1 → fixture V2/V3 → V4, dữ liệu marker còn nguyên; validate/no-op; H2 và MySQL persistence/area/UTC round-trip. |
| S02-T02 | DONE trong phạm vi cô lập đã duyệt | CRUD HTTP thật qua controller/service/repository; 400/404/409; default không đăng ký API, bật thiếu adapter fail startup; chặn quyền bằng fixture test-only, không có adapter giả trong production. |
| S02-T04 | DONE | 25 unit/parameterized tests, request lỗi không đổi DB, mã bất biến và giữ sau vô hiệu hóa, race tạo 201/409, race update 200/409 trên MySQL. |
| S02-T03 | DONE trong phạm vi cô lập đã duyệt | UI gọi API thật, CSRF, form/list/confirm/pagination; 8 frontend tests PASS, lint/build PASS; browser CRUD với MySQL + fixture quyền/CSRF PASS. |

T01 → T02 → T04 → T03 được thực hiện đúng thứ tự; cập nhật STATE sau các gate: T01 MySQL/H2 5 tests; T02 H2 11 tests; T04 MySQL 39 tests. DONE ở đây không thay nghiệm thu tích hợp tài khoản thật qua I01. Không đóng Issue/Project thay nhóm.

## Database và bảo vệ runtime

- [V4__apartments.sql](../../../backend/src/main/resources/db/apartments/V4__apartments.sql) ở `db/apartments`, ngoài location Flyway mặc định. Không sửa V1, không tạo V2/V3/users trong main source. V4 dùng BIGINT ID, code VARCHAR(32), floor SMALLINT, area DECIMAL(10,2), ACTIVE/INACTIVE, version và DATETIME(6) UTC; UQ(code), CHECK area/floor/status và index(status,floor,id). Code được chuẩn hóa ASCII ở request; collation DB hiện có được kế thừa, không tự đổi collation của toàn DB.
- Profile `apartments` bật entity/repository và thêm migration location. Kiểm tra V2/V3 thật trên classpath trước khi bắt đầu thao tác DB; V4 còn kiểm tra users.auth_version trước DDL. Profile không tự bật API. Nhánh hiện tại thiếu V2/V3 thật nên profile cố ý từ chối khởi động; không chạy nó trên DB dev để thử vượt gate.
- Cấu hình JPA mặc định giữ các package module đã có; cấu hình resident chỉ thêm entity/repository khi `bluemoon.apartments.data-enabled=true`. Không dùng ddl-auto create/update, clean/repair/outOfOrder hoặc xóa volume.
- API chỉ đăng ký khi `bluemoon.apartments.api-enabled=true` và có service/data + bean `ApartmentAccess` do Sprint 1 cung cấp. Không có adapter mặc định cho phép, không hardcode token/user/role. Interceptor kiểm tra quyền trước bind body/lookup, service kiểm tra lại; adapter tương lai phải kiểm authenticated, ACTIVE và quyền từng thao tác. CSRF/filter/session vẫn do Sprint 1 quản lý.
- DELETE không chạy SQL DELETE; giữ ID/mã/diện tích và chuyển INACTIVE. `ApartmentUsageGuard` là điểm nối cho module sở hữu tham chiếu; task hộ chưa triển khai nên chỉ có guard fixture trong test, chưa kiểm chứng với household thật. Module hộ sau này phải đăng ký guard và khóa apartment khi liên kết để phối hợp với khóa vô hiệu hóa.
- PUT/DELETE khóa dòng và kiểm version; DTO không nhận actor/role/status/mã sửa. UQ DB xử lý race tạo trùng. Không tính phí hoặc sửa lịch sử tài chính trong US05.

## REST contract đã triển khai

| Method | URL | Body / kết quả |
|---|---|---|
| GET | `/api/apartments?page=0&size=20&sort=id,asc` | `{items,page,size,totalElements,totalPages}`; size 1–100; sort id/code/floor/area, asc/desc, có ID tie-breaker; từ chối tham số lạ/lặp. |
| GET | `/api/apartments/{id}` | `{id:"1",code:"A-201",floor:2,area:"75.50",status:"ACTIVE",version:0}`. |
| POST | `/api/apartments` | `{code:"a-201",floor:2,area:"75.50"}` → 201 + Location, mã A-201. |
| PUT | `/api/apartments/{id}` | `{floor:3,area:"80.25",version:0}` → 200; không nhận code. |
| DELETE | `/api/apartments/{id}?expectedVersion=1` | 204, vô hiệu hóa; đang được tham chiếu/stale version → 409. |

ID positive BIGINT dưới dạng chuỗi, area chuỗi thập phân không nhận exponent/float JSON hoặc quá scale; không làm tròn âm thầm. Version là JSON integer không âm trong khoảng số nguyên an toàn JavaScript. Error `{code,message,fieldErrors,traceId}`; không trả SQL/raw exception. Các lỗi chính: VALIDATION_ERROR (400), UNAUTHENTICATED (401), ACCESS_DENIED (403), NOT_FOUND (404), DUPLICATE_CODE/STALE_VERSION/APARTMENT_IN_USE/INVALID_STATE (409). OpenAPI chỉ xuất API căn hộ khi module API đã được bật hợp lệ; scope error advice chỉ áp dụng controller căn hộ.

Frontend có shared `api.ts` vì baseline chưa có API client. Write lấy CSRF từ `/api/auth/csrf`, gửi cùng-origin cookie và header từ server; không tự tạo token/actor. Khi S01 merge phải thống nhất client này với `accountApi.ts` của PR #27, tránh giữ hai quy ước lỗi. Không sửa/reimplement account module trong lượt này. Vite proxy `/api` tới localhost:8080 phù hợp ứng viên Sprint 1.

## Kiểm thử và giới hạn

| Bộ kiểm tra | Kết quả đã xác minh |
|---|---|
| Baseline trước sửa | Maven verify JDK25/H2: 2/2 PASS. |
| T01 | H2 5/5 và MySQL 8.4.13 5/5 PASS. H2 từng lỗi lifecycle CHECK khi dùng connection Flyway trực tiếp; đã sửa test dùng pooled datasource như ứng dụng, giữ CHECK và xác nhận lại. |
| T02 | H2 11/11 PASS, gồm HTTP/permission fixture/default mapping/missing adapter. |
| T04 | MySQL 39/39 PASS, 0 failure/error/skipped. |
| Frontend snapshot | `npm.cmd ci --no-audit --no-fund` (29 packages), `npm.cmd test`: 8/8 PASS; `npm.cmd run lint`: exit 0, không cảnh báo; `npm.cmd run build`: exit 0, tsc + Vite 8.4.2. Không thêm/nâng dependency hoặc thay package-lock. |
| H2 cuối + browser | Maven verify 41/41 PASS, 0 failure/error/skipped. |
| MySQL cuối + browser | Maven verify 41/41 PASS, 0 failure/error/skipped, BUILD SUCCESS (43.736s), MySQL 8.4.13; container test đã dọn. |
| Browser thực chạy | Edge headless, frontend build + HTTP Spring + MySQL 8.4.13 thật; tạo, trùng mã 409 giữ form, sửa area, code readonly, vô hiệu hóa và đọc lại status INACTIVE/area 80.25, keyboard Tab và màn hình 320px không tràn ngang toàn trang. Quyền/CSRF là fixture; empty/loading là response fixture UI. |
| Chưa chạy/chưa thể xác minh | Login/logout/session revoke/role thật S01, nâng cấp từ **migration S01 đã merge thật**, household reference thật, browser đăng nhập thật, production deployment, người dùng tự thao tác thủ công. Không gọi các mục này PASS. |

Test SQL V2/V3 chỉ là schema snapshot trong `src/test/resources/db/sprint1-fixture`, ghi rõ nguồn PR #27 commit 4caba441; không phải migration account sản xuất được Sprint 2 triển khai. Test Access/CSRF/header X-Test-Access chỉ ở test source và test proxy; không được đóng gói vào production bundle/JAR main.

Frontend được build/test tại `%TEMP%\bluemoon-us05-frontend` vì node_modules repo đã bị native binding khóa ở P00; không dừng tiến trình của người dùng. Đã đối chiếu hash source: 0 khác biệt so với snapshot. Kiểm cuối git diff --check PASS và rà 44 file liên quan: không link local hỏng/whitespace cuối dòng; main source không có permitAll/header test/users giả hoặc migration bypass. DB dev đọc lại vẫn chỉ V1 checksum -1152188377; không còn container test us05. Log/report/screenshot tạo dưới `backend/target` và bị ignore: `us05-final-h2.log`, `us05-final-mysql.log`, `surefire-reports`, `us05-browser/browser.log`, `apartments-desktop.png`, `apartments-mobile.png`, `apartments-form.png`. H2/MySQL report Surefire được ghi đè theo lần chạy cuối; hai log riêng giữ kết quả từng backend.

## Kiểm thử lại và review thủ công trên local

Yêu cầu: JDK25, Node24/npm.cmd, Docker Engine và Edge (hoặc đặt BROWSER_PATH tới Chromium tương thích). Không cần cài MySQL host. Script chỉ tạo container tên ngẫu nhiên với data tmpfs/cổng loopback ngẫu nhiên, ba DB test riêng, mật khẩu ngẫu nhiên, tự stop/remove sau test. Không đụng Compose DB dev hay mysql_data.

Trong workspace hiện tại, frontend snapshot đã build sẵn:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot'
$env:APARTMENTS_UI_DIST = Join-Path $env:TEMP 'bluemoon-us05-frontend/dist'
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test-ApartmentsMySql.ps1
```

Nếu build từ checkout mới, chạy `npm.cmd ci`, `npm.cmd test`, `npm.cmd run lint`, `npm.cmd run build` trong frontend, rồi đặt APARTMENTS_UI_DIST tới đường dẫn tuyệt đối `frontend/dist`. Nếu node_modules đang khóa, dùng snapshot nguồn/config/lock/.gitignore riêng trong TEMP, không tự xóa native binding hoặc kill process của người khác. `npm test` là Node built-in runner, không cần thư viện test mới.

Để mở phiên review thao tác **trên DB test và quyền giả lập tường minh**, đặt thời gian giữ server (tối đa 600 giây) trước khi chạy browser test:

```powershell
$env:APARTMENTS_MANUAL_REVIEW_SECONDS = '300'
powershell -NoProfile -ExecutionPolicy Bypass -File scripts/Test-ApartmentsMySql.ps1 -Tests ApartmentBrowserTests
```

Sau khi smoke tự động xong, từ terminal thứ hai tại repo root:

```powershell
$reviewUrl = Get-Content backend/target/us05-browser/review-url.txt
Start-Process $reviewUrl
```

Chỉ mở URL khi `browser.log` của lượt đang chạy đã ghi `Manual review for ...` để tránh URL cũ. Test giữ server/container 300 giây rồi tự dọn; nhánh tùy chọn giữ server dành cho người dùng tự review, chưa có người dùng thực hiện ở lượt bàn giao này. Xóa biến APARTMENTS_MANUAL_REVIEW_SECONDS sau review để các lần test sau không chờ. Đây là harness trong test, không phải chế độ bỏ qua bảo mật production.

Thử lần lượt: tạo A-201/tầng 2/area 75.50; tạo lại với `a-201` để thấy conflict; area 0, âm, 3 số lẻ hoặc floor 0/101 để thấy validation; sửa area giữ ID và mã readonly; hủy dialog rồi xác nhận ngừng sử dụng; bản ghi vẫn hiện INACTIVE và nút ghi bị khóa. Thử màn hình nhỏ, Tab qua form và retry khi mất kết nối. Chặn tham chiếu hộ đã có fixture HTTP test, chưa có hộ thật để thao tác manual.

Để test production flow sau này: người dùng đồng bộ S01 đã review (không tự merge ở lượt này), xác nhận DDL/adapter/quyền/CSRF, bật profile apartments rồi bật `BLUEMOON_APARTMENTS_API_ENABLED=true` khi adapter thật đã có. Dùng đăng nhập thật theo hướng dẫn S01; kiểm 401/403/pending/locked và CRUD. Hiện không cung cấp token hoặc tài khoản giả để mở API runtime.

## File thay đổi trong giai đoạn US05

File P00 đã có trước lượt này: Sprint_02_Preflight.md (giữ nguyên), Sprint_02_Technical_Spec.md (bổ sung xác nhận US05). `.gitignore`/note.md giữ nguyên. Các file mới/sửa của US05:

```text
backend/src/main/java/vn/bluemoon/BluemoonApplication.java
backend/src/main/java/vn/bluemoon/resident/ApartmentDataConfiguration.java
backend/src/main/java/vn/bluemoon/resident/ApartmentWebConfiguration.java
backend/src/main/java/vn/bluemoon/resident/api/ApartmentAccess.java
backend/src/main/java/vn/bluemoon/resident/api/ApartmentUsageGuard.java
backend/src/main/java/vn/bluemoon/resident/controller/ApartmentController.java
backend/src/main/java/vn/bluemoon/resident/controller/ApartmentErrors.java
backend/src/main/java/vn/bluemoon/resident/dto/ApartmentRequests.java
backend/src/main/java/vn/bluemoon/resident/dto/ApartmentView.java
backend/src/main/java/vn/bluemoon/resident/entity/Apartment.java
backend/src/main/java/vn/bluemoon/resident/repository/ApartmentRepository.java
backend/src/main/java/vn/bluemoon/resident/service/ApartmentException.java
backend/src/main/java/vn/bluemoon/resident/service/ApartmentService.java
backend/src/main/resources/application-apartments.properties
backend/src/main/resources/db/apartments/V4__apartments.sql
backend/src/test/java/vn/bluemoon/BluemoonApplicationTests.java
backend/src/test/java/vn/bluemoon/resident/ApartmentApiTests.java
backend/src/test/java/vn/bluemoon/resident/ApartmentBrowserTests.java
backend/src/test/java/vn/bluemoon/resident/ApartmentClosedTests.java
backend/src/test/java/vn/bluemoon/resident/ApartmentPersistenceTests.java
backend/src/test/java/vn/bluemoon/resident/ApartmentSchemaTests.java
backend/src/test/java/vn/bluemoon/resident/ApartmentTestSupport.java
backend/src/test/java/vn/bluemoon/resident/ApartmentValidationTests.java
backend/src/test/resources/db/sprint1-fixture/V2__account_registration.sql
backend/src/test/resources/db/sprint1-fixture/V3__account_security.sql
frontend/package.json
frontend/vite.config.ts
frontend/src/App.tsx
frontend/src/api.ts
frontend/src/apartments/ApartmentPage.tsx
frontend/src/apartments/apartmentApi.ts
frontend/src/apartments/apartments.css
frontend/tests/apartments.test.mjs
frontend/tests/browser-smoke.mjs
scripts/Test-ApartmentsMySql.ps1
docs/planning/sprints/Sprint_02_Technical_Spec.md
docs/planning/sprints/Sprint_02_US05_Report.md
docs/planning/architecture.md
docs/DECISIONS.md
docs/STATE.md
CHANGELOG.md
task/sprint-02/01-INTEGRATION-CONTRACT.md
task/sprint-02/STATE.md
```

`task/` vẫn bị ignore theo thay đổi có sẵn, nên STATE/contract local không tự vào PR; không force-add hoặc đổi ignore. Không thay pom/dependency/CI/compose/schema account main.

## Tiến độ và công việc còn lại

**4/23 task gốc Sprint 2** (US05) hoàn tất trong phạm vi kiểm thử cô lập đã duyệt; P00 là task bổ sung đã xong, I01 chưa làm, 19 task gốc còn lại chưa triển khai. Auth/S01 integration là dependency mở, không coi Sprint 2 đã hoàn tất. Đã xem screenshot desktop/form/mobile; không thấy chồng lấn, field error/focus rõ và mobile dùng vùng cuộn bảng riêng. Dừng ở giai đoạn căn hộ để người dùng review; không bắt đầu T05 hoặc tự tạo PR/commit.
