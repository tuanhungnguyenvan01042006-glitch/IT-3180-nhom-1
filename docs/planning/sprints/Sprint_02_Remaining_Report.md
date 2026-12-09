# Sprint 02 — Bàn giao 11 task còn lại

Ngày 2026-12-09. Nhánh `feature/sprint-02`, baseline `e5e1470e39b892b487780e69c4785567d00e4e32`.
Giữ nguyên merge/staged/unstaged changes có trước; không commit, merge, push, reset hoặc sửa migration đã áp dụng.

## Kết quả theo task

**11/11 task đã triển khai, kiểm thử cục bộ; chờ review.** Đây không phải trạng thái Done trên GitHub hoặc xác nhận nghiệm thu toàn Sprint. Thứ tự thực hiện: T09 → T10 → T14 → T19 → T20 → T21 → T22 → T15 → T16 → T17 → T18.

| Task | Trạng thái triển khai | Chức năng / bằng chứng |
|---|---|---|
| T09 | PASS cục bộ, chờ review | AND filter mã hộ/chủ hộ/căn hộ/trạng thái, prefix/contains, literal wildcard, allowlist sort, count/trang cuối, tiếng Việt MySQL; HouseholdSearchTests và regression hộ |
| T10 | PASS cục bộ, chờ review | Form 3 tiêu chí + trạng thái, reset trang/bộ lọc, total/headName/apartmentCode, loading/empty/error, abort/sequence; frontend test và browser thật |
| T14 | PASS cục bộ, chờ review | Danh sách theo hộ/trạng thái, sửa cá nhân/quan hệ hộ nháp, ngừng nhân khẩu hộ nháp, giữ CCCD khi bỏ field; ResidentApiTests, frontend và browser DOB/CCCD |
| T19 | PASS cục bộ, chờ review | V8 residence_records, FK RESTRICT/CHECK/index, nâng V7→V8 giữ resident, end NULL hợp lệ; schema + ResidenceApiTests |
| T20 | PASS cục bộ, chờ review | API list/detail/create/end/cancel; nhân khẩu/hộ hợp lệ; quyền thật trước binding/tại service; ResidenceApiTests |
| T21 | PASS cục bộ, chờ review | Clock Việt Nam, start=end, end NULL, biên timezone/ngày, mọi loại overlap, version/state, concurrent create; ResidenceApiTests trên H2/MySQL |
| T22 | PASS cục bộ, chờ review | Màn hình cư trú, bộ lọc/phân trang, hai loại, kết thúc/hủy kèm lý do/xác nhận; browser thật và layout 320px |
| T15 | PASS cục bộ, chờ review | V9 resident_changes, FK users thật, immutable history, snapshot tối thiểu, UQ command_key; upgrade V8→V9 và ResidentChangeSchemaTests |
| T16 | PASS cục bộ, chờ review | ADD/MOVE_IN/MOVE_OUT/TRANSFER giữ ID, actor thật, version/transaction/idempotency; 7 movement tests + rollback, race cùng key cùng/khác hộ và concurrent transfer |
| T17 | PASS cục bộ, chờ review | Đổi head, quan hệ toàn bộ, tách một phần kể cả head cũ chuyển đi; FK/transaction/audit nguyên tử; head/split tests + fault injection rollback |
| T18 | PASS cục bộ, chờ review | Form đủ sáu command, giữ request/key khi mất response, timeline trước/sau/actor/ngày/hộ và bộ lọc; frontend retry tests và browser thao tác đủ command |

## Kiểm thử thực tế

| Bộ kiểm thử | Kết quả |
|---|---|
| Backend đầy đủ H2 + Edge headless, `verify` | **90/90 PASS**, 0 failure/error/skipped; build JAR PASS |
| Backend đầy đủ MySQL **8.4.13** + Edge headless, `verify` | **90/90 PASS**, 0 failure/error/skipped; V1–V9 success; build JAR PASS |
| Frontend `npm.cmd test` | **21/21 PASS**, không skipped |
| Frontend `npm.cmd run lint`, `npm.cmd run build` | PASS, lint không cảnh báo |
| Bổ sung sau review: movement/head/split H2 | **12/12 PASS**, gồm tách hộ cạnh tranh đổi chủ hộ; stale membership trả 409 nguyên tử |
| Bổ sung MySQL + browser sau sửa 320px | **16/16 PASS**, 0 failure/error/skipped; MySQL 8.4.13, browser sáu command và clientWidth 320px |

90-test regression là hai lần chạy đầy đủ riêng biệt, không cộng các lần chạy targeted thành số test duy nhất. Bài cạnh tranh head/split mới được thêm sau bộ 90 và chạy cùng regression liên quan. H2 không thay kiểm tra MySQL/collation.

Bằng chứng local (gitignored):

- `backend/target/sprint02-final-h2.log`, `sprint02-final-mysql.log`: kết quả verify đầy đủ.
- `backend/target/sprint02-final-concurrency-h2.log`, `sprint02-final-concurrency-mysql.log`: kiểm tra bổ sung sau review.
- `backend/target/integration-browser/browser.log`, `residence-320.png`, `changes-320.png`: browser session/CSRF/API thật. Đã xem ảnh và sửa overflow do min-width tính cả scrollbar; assertion dùng clientWidth thực tế.
- `backend/target/surefire-reports`: XML/text chi tiết; các lần targeted thay report của lớp tương ứng, log từng lần ở trên giữ tổng chính xác.

Container MySQL test dùng tmpfs, port/credential ngẫu nhiên và dừng trong finally; không dùng volume/schema Compose local. Không clean/repair/outOfOrder, không chạy migration mới lên database dev đang phục vụ người dùng trong phiên này.

Các lỗi được phát hiện và sửa trong quá trình kiểm thử: MySQL REPEATABLE_READ giữ snapshot overlap cũ sau khóa; chuyển sang READ_COMMITTED. Test SQL CHECK trên MySQL trả DataAccessException khác lớp con H2; sửa assertion để kiểm ràng buộc thực. Browser chờ nút/request/status thật thay vì text có sẵn trong option. Stale tập thành viên sau split được phân loại 409 trước lỗi tập version. Các lần lỗi ban đầu không được tính PASS.

## Đối chiếu Sprint 01 và phần Sprint 02 trước đó

| Phạm vi | Bằng chứng regression / giới hạn |
|---|---|
| Sprint 01 tài khoản | Registration, BCrypt, account migration V1→V2→V3, login/logout, profile/password, ADMIN, ACCOUNTANT/MANAGER, pending/locked, CSRF/revoke; unit/integration và browser thật PASS |
| T01–T04 căn hộ | CRUD, code/area/floor boundary, duplicate và optimistic concurrency, FK/usage guard, browser keyboard/conflict/320px PASS |
| T05–T08 hộ | Draft/create/edit/ngừng, activation/head thuộc hộ, một hộ ACTIVE/căn, race/rollback, auth thật và browser PASS |
| T11–T13 nhân khẩu | CCCD optional/duplicate, DOB/enum, FK chủ hộ cùng hộ, HEAD/quan hệ và giới hạn CRUD, không lộ giấy tờ PASS |
| I01 mở rộng | Profile/session/CSRF/RBAC/actor thật xuyên cả các API cư trú/biến động; không mock runtime; ACCOUNTANT 403, anonymous 401; PASS trong phạm vi cư dân |
| T23 nghiệm thu | **PARTIAL**: bằng chứng chức năng/migration/auth/UI đã có; D10/producer-consumer Sprint 3 chưa chốt hoặc kiểm tra; chưa review/CI mới/merge/UAT nhóm, chưa đối chiếu Project riêng tư. Không xác nhận toàn Sprint hoàn tất |

Không có blocker còn lại làm thiếu implementation trong 11 task. Các gate review/triển khai/liên module ngoài phạm vi trên giữ nguyên, không đánh dấu Done thay nhóm.

## Thay đổi Backend, Frontend và Database

- **Backend tra cứu/cá nhân:** HouseholdController, HouseholdService, HouseholdRepository, HouseholdView; ResidentRequests/ResidentService/Resident cùng scalar membership query tránh entity cache cũ khi chuyển hộ đồng thời.
- **Backend mới:** ResidenceController/ResidenceService/ResidenceRecord/ResidenceRecordRepository; ResidentChangeController/ResidentChangeService/ResidentChange/ResidentChangeRepository; ResidenceRequests/ResidenceView/ChangeRequests/ChangeView/ResidentInput; ResidentTimeConfiguration và port AuthenticatedActor.
- **Tích hợp account/security:** ResidentAccessAdapter cung cấp actor ID thật/tên batch; ApartmentWebConfiguration bảo vệ routes mới; ResidentErrors tái sử dụng envelope. application.properties tắt logger SQL constraint có thể chứa CCCD. Không viết lại auth hoặc thêm dependency.
- **Database:** chỉ thêm `backend/src/main/resources/db/apartments/V8__residence_records.sql` và `V9__resident_changes.sql`; V1–V7 không đổi. Composite FK chủ hộ hiện có được giữ; upgrade có dữ liệu V7→V8→V9 và validate/no-op được kiểm tra.
- **Frontend mới:** `residence/residenceApi.ts`, `ResidencePage.tsx`; `changes/changeApi.ts`, `ChangesPage.tsx`; `households/ResidentPanel.tsx`, `ResidentSelector.tsx`. Sửa HouseholdPage/householdApi, App navigation, client chung hỗ trợ Idempotency-Key, CSS cùng phong cách và min-width để không tràn ngang 320px.
- **Kiểm thử mới:** HouseholdSearchTests, ResidenceApiTests, ResidentWorkflowTestSupport, ResidentMovementTests, ResidentHeadSplitTests, ResidentChangeRollbackTests, ResidentChangeSchemaTests; frontend changes.test.mjs/sprint02.test.mjs. Mở rộng ApartmentSchemaTests/ApartmentClosedTests/ResidentApiTests/ApartmentTestSupport/browser-smoke.
- **Công cụ/tài liệu:** Test-ApartmentsMySql.ps1 thêm MavenExecutable, readiness TCP tránh bắt nhầm MySQL bootstrap tạm, không che lỗi Maven khi chưa có schema. Start-BackendLocal.ps1 thêm MavenExecutable. README/STATE/CHANGELOG/DECISIONS/backlog/technical spec, task STATE và 11 task local; [contract API](../../api/Sprint_02_Resident_API.md).

## Quy tắc và quyết định triển khai

Theo đề xuất D05/D06 trong đặc tả kỹ thuật và phạm vi yêu cầu mới: ngày biến động chỉ hôm nay theo Asia/Ho_Chi_Minh, tách một phần hộ, cư trú chỉ cho người/hộ ACTIVE đã có; end NULL, khoảng đóng, cấm overlap mọi loại. Hồ sơ ACTIVE/SCHEDULED phải được xử lý trước chuyển người. Không tự xây temporal model, billing projection chưa được duyệt hoặc tính năng v2.0.

Thứ tự khóa apartment → household → resident → residence record, mỗi nhóm ID tăng. Mutation/audit cùng transaction READ_COMMITTED. FK source head được flush sang chủ hộ còn lại trước khi chuyển head cũ sang hộ mới. Cạnh tranh khác nhau trên cùng tập thành viên dùng phiên bản hiển thị để từ chối stale.

Idempotency-Key UUID bắt buộc, hash DTO chuẩn hóa + actor; unique command_key ở dòng audit đầu. Race rollback toàn giao dịch rồi replay trong transaction mới, kể cả hai hộ không liên quan. UI giữ payload/key qua mất response. Snapshot không CCCD/DOB, lịch sử không sửa/xóa qua API. Không có thay đổi kiến trúc/dependency; chi tiết ở DECISIONS và API.

## GitHub, Git và điều chưa thực hiện

Đã đọc danh sách Issue/PR công khai bằng GitHub REST API (gh chưa cài): chưa có Issue Sprint 02, PR #27 tài khoản đang mở tại thời điểm audit. Không tạo/cập nhật Issue/Project, gửi tin hoặc khẳng định GitHub Done. Project riêng tư chưa xác minh. Bộ task local vẫn gitignored theo cấu hình có trước; không force-add.

Nhánh giữ `feature/sprint-02`, merge Sprint 01 và index có trước giữ nguyên; các file mới/chỉnh sửa của phiên này chưa stage/commit/push. Không khởi động lại backend local đang chạy hoặc đổi dữ liệu/tài khoản thật; frontend dev có thể HMR source mới nhưng backend phải restart để dùng API mới. Chưa triển khai production, CI từ GitHub, UAT hoặc D10/Sprint 3.

## Khởi động và chạy lại kiểm thử

Môi trường theo README: Java 25, Node 24, MySQL 8.4, Maven wrapper 3.10.2. Giữ `.env` hiện có; chỉ sao chép `.env.example` nếu chưa có file, điền credential riêng và không commit.

Tại root: `docker compose up -d`; `./scripts/Start-BackendLocal.ps1`. Tại frontend: `npm.cmd ci` khi cần cài dependency, `npm.cmd run dev`; mở http://localhost:5173. Profile apartments tự nâng V1–V9, giữ Hibernate/Flyway validate; dùng database phát triển phù hợp và quy trình backup của nhóm. Không xóa volume hoặc dùng repair/outOfOrder.

PowerShell 5 tại môi trường kiểm thử gặp lỗi `.Target[0]` của wrapper; các test dùng đúng Maven đã tải bởi wrapper. Có thể chọn executable mà không thay dependency:

```powershell
$taskMaven = Get-ChildItem "$env:USERPROFILE/.m2/wrapper/dists/apache-maven-3.10.2" -Filter mvn.cmd -Recurse |
  Select-Object -First 1 -ExpandProperty FullName
# Root, khi cần fallback thay cho lệnh khởi động mặc định:
./scripts/Start-BackendLocal.ps1 -MavenExecutable $taskMaven
# Terminal khác, sau npm.cmd run build:
$env:APARTMENTS_UI_DIST = (Resolve-Path ./frontend/dist).Path
./scripts/Test-ApartmentsMySql.ps1 -MavenExecutable $taskMaven
# Trong backend, để chạy H2 đầy đủ cùng browser:
$env:APARTMENTS_UI_DIST = (Resolve-Path ../frontend/dist).Path
& $taskMaven --batch-mode verify
```

Frontend: `npm.cmd test`, `npm.cmd run lint`, `npm.cmd run build`. Test cụ thể: thêm `-Tests 'ResidentMovementTests,ResidentHeadSplitTests'` cho runner MySQL hoặc `'-Dtest=ResidentMovementTests,ResidentHeadSplitTests'` cho Maven. Browser cần Edge ở đường dẫn mặc định hoặc BROWSER_PATH. Credentials browser/DB test tự sinh, không dùng Admin local.

## Kiểm thử thủ công đủ chức năng mới

1. Đăng nhập ADMIN/MANAGER đã kích hoạt. Chuẩn bị căn hộ A/B/C; tạo hộ nháp ở A, thêm ít nhất ba người rồi chọn head/kích hoạt. Tạo hộ ACTIVE khác ở B, để C chưa có hộ ACTIVE.
2. Hộ gia đình: tra từng mã hộ/tên head/mã căn hộ, kết hợp ba tiêu chí và status; kiểm total, phân trang, không kết quả và Xóa bộ lọc. Mở hộ, xem nhân khẩu ACTIVE/INACTIVE.
3. Sửa tên/DOB/giới tính. DOB tương lai/CCCD sai/trùng phải lỗi và giữ form. Không chọn thay CCCD để giữ giá trị cũ; chọn thay để gửi mới hoặc để trống xóa. Trong hộ nháp sửa quan hệ/ngừng người; trong hộ ACTIVE không có chuyển hộ hoặc ngừng qua CRUD.
4. Tạm trú/tạm vắng: chọn hộ/người ACTIVE, đăng ký từng loại ở khoảng không chồng; thử start=end, end trống, đảo ngày, cùng biên và chồng khác loại. Request sai không tạo dòng mới. Hồ sơ tương lai SCHEDULED, trong khoảng ACTIVE.
5. Kết thúc hồ sơ ACTIVE bằng ngày hợp lệ không sau hôm nay; ngày hôm nay còn ACTIVE hết ngày. Hủy hồ sơ ACTIVE/SCHEDULED kèm lý do và xác nhận. ENDED/CANCELLED không có thao tác tiếp; lọc resident/type/status, phân trang, xóa bộ lọc. Hồ sơ lỗi version cần tải lại.
6. Biến động: chọn hộ ACTIVE, ADD một người có lý do. Chọn người không phải head, MOVE_OUT rồi MOVE_IN lại cùng ID; TRANSFER sang hộ B. Có hồ sơ cư trú hiện tại/tương lai thì phải kết thúc/hủy trước. Không chuyển head trực tiếp.
7. HEAD_CHANGE: chọn head mới trong hộ, điền quan hệ tất cả người còn lại; kiểm đúng một HEAD và headId của hộ. Thử người ngoài hộ hoặc thiếu quan hệ qua API để thấy 409, không đổi dữ liệu.
8. SPLIT: chọn một phần người trong hộ A, mã hộ mới, căn C, head hai bên và quan hệ còn lại. Kiểm ID người giữ nguyên, hộ mới ACTIVE, mỗi hộ đúng một head. Thử chọn toàn bộ/không chọn, căn đã có hộ ACTIVE, mã trùng; lỗi không để hộ hoặc history dở dang.
9. Lịch sử: lọc hộ/người/type/ngày, mở trước/sau để xem membership/head/quan hệ, lý do và actor. Đối chiếu danh sách hộ/người sau reload; không có giấy tờ trên timeline. Retry cùng Idempotency-Key/payload qua API phải trả operation cũ, không thêm dòng.
10. Đăng nhập ACCOUNTANT: không thấy navigation dân cư, gọi API mới bị 403. Logout/thu hồi phiên/khóa tài khoản phải ngăn API; thay mật khẩu cần login lại. Kiểm màn 320px, focus bằng Tab và lỗi không mất dữ liệu form.