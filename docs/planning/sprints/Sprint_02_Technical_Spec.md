# Sprint 02 — Đặc tả kỹ thuật trước triển khai (P00)

Ngày: 2026-12-09. Baseline: `e85c38f656b8968ee0eb6186059c4a4944009f2b`, nhánh `feature/sprint-02`.

**Xác nhận bổ sung US05 ngày 2026-12-09:** người dùng đã chọn “Chấp thuận phần US05 và kế hoạch cô lập trên” trong phiên triển khai. Chấp thuận mã trim/uppercase ASCII 32 ký tự, tầng 1–100, area DECIMAL(10,2) dương, mã bất biến, xóa bằng vô hiệu hóa, `/api/apartments` với ID/area chuỗi, default fail closed và mock chỉ trong test; V4 được test DB riêng, chỉ áp dụng runtime sau V2/V3 thật. Xác nhận này giải quyết phần US05 của D01/D02/D07/D08/D09, không xác nhận phần hộ/nhân khẩu hoặc contract account/Sprint 3. Không có commit/PR mới vì người dùng yêu cầu không tạo. Chi tiết triển khai và bằng chứng sẽ ghi tại `Sprint_02_US05_Report.md`.

**Duyệt contract hộ/nhân khẩu ngày 2026-12-09:** người dùng chấp thuận đề xuất D02/D03/D04/D07/D08/D09 cho phạm vi T05–T08, T11–T13. Migration tiếp tục V5 households, V6 residents, V7 FK chủ hộ; API dùng `/api`, ID BIGINT dạng chuỗi và version; hộ DRAFT/ACTIVE/INACTIVE, tối đa một hộ ACTIVE/căn hộ, head phải thuộc hộ; DOB bắt buộc, CCCD tùy chọn đúng 12 chữ số; không triển khai auth và API vẫn fail-closed tới khi có adapter Sprint 1; giữ App/client hiện tại, không thêm dependency. D01/D05/D06/D10 và contract account/Sprint 3 vẫn chưa được duyệt. Các chi tiết lựa chọn ở §§2,4,5,6,8 là contract triển khai đã duyệt cho giai đoạn này; không mở rộng sang biến động/cư trú.

**Trạng thái: ĐỀ XUẤT CHỜ REVIEW.** P00 chỉ tạo tài liệu. Không có DDL, API, quyền hay quyết định nghiệp vụ mới nào trong tài liệu này đã được nhóm phê duyệt. Người xác nhận và commit/PR xác nhận: **chưa có**. Các điều đã được nguồn gốc xác lập và hiện trạng kiểm chứng được tách tại [báo cáo preflight](Sprint_02_Preflight.md). Mọi ký hiệu D01–D10 là gate cần duyệt trước phần code tương ứng.

Nguồn: [release plan](../Release_Plan_v1.0.md), [backlog Sprint 2](Sprint_02_Backlog.md), [ERD logic](../erd_v1.0.md), [kiến trúc](../architecture.md), [yêu cầu](../requirements_v1.0.md), [phân công](../Ke_Hoach_Cong_Viec_4_Nguoi.md) và bộ task local `task/sprint-02`. Người 1/2/3 là đầu mối đề xuất trong kế hoạch, chưa phải người đã nhận việc. Không triển khai bảng/chức năng v2.0.

## 1. Ranh giới và quy ước đề xuất

- Giữ `vn.bluemoon.resident`; khi triển khai tách `controller`, `service`, `repository`, `entity`, `dto` và `api` (interface công khai liên module). Không tạo lại nền tảng hoặc account module.
- Module resident sở hữu đúng năm bảng dưới đây. Controller chỉ nhận DTO; service kiểm tra quyền, validation nhiều hàng và transaction; repository nội bộ. Không trả entity/JPA association ra HTTP.
- PK/FK dùng Java `Long` và MySQL `BIGINT` có dấu; PK sinh `AUTO_INCREMENT`, ID dương. JSON ID đề xuất dùng chuỗi số để frontend không mất chính xác BIGINT; TypeScript dùng `string`. PR Sprint 1 #27 hiện trả ID số/TypeScript number: đây là khác biệt contract cần người 1/2 duyệt ở D02, không tự đổi account API.
- Diện tích Java `BigDecimal`, SQL `DECIMAL(10,2)`, JSON chuỗi thập phân (`"75.50"`); không nhận quá hai chữ số lẻ, không âm thầm làm tròn. Tiền/đơn giá thuộc Sprint 3, không thêm vào schema Sprint 2.
- Ngày lịch `DATE`/`LocalDate`/`YYYY-MM-DD`; timestamp `DATETIME(6)` quy ước UTC, Java `Instant`, JSON ISO-8601 có `Z`. Cấu hình JVM/JDBC UTC khi triển khai, test round-trip. Ngày “hôm nay” lấy `Clock` và múi giờ nghiệp vụ `Asia/Ho_Chi_Minh` (D05/D06), không phụ thuộc timezone máy.
- InnoDB, `utf8mb4`; tên người tìm kiếm dự kiến `utf8mb4_0900_ai_ci` (không phân biệt hoa/thường/dấu); mã và giấy tờ dùng `ascii_bin` sau chuẩn hóa. D01/D02 phải duyệt collation và kỳ vọng tìm kiếm tiếng Việt.
- Mọi FK `ON DELETE RESTRICT ON UPDATE RESTRICT`; không cascade delete, không tái sử dụng mã/CCCD sau vô hiệu hóa. Dùng DTO allowlist chống sửa ID, actor, timestamp và trạng thái bằng mass assignment.

## 2. Schema vật lý đề xuất — US05–US10

Ký hiệu: `NN` = NOT NULL, `UQ` = UNIQUE, `?` = nullable. Các bảng mutable (`apartments`, `households`, `residents`, `residence_records`) cùng có `id BIGINT PK`, `version BIGINT NN DEFAULT 0`, `created_at DATETIME(6) NN`, `updated_at DATETIME(6) NN`. `version` dùng optimistic locking cho cập nhật thông thường. `resident_changes` bất biến, chỉ có `id` và `recorded_at`, không sửa/xóa lịch sử. Enum dùng `VARCHAR` + CHECK, không dùng MySQL ENUM.

| Bảng / US / task schema | Cột nghiệp vụ đề xuất | Constraint / index |
|---|---|---|
| `apartments` / US05 / T01 | `code VARCHAR(32) NN`, `floor SMALLINT NN`, `area DECIMAL(10,2) NN`, `status VARCHAR(16) NN` | UQ(code); CHECK area > 0, floor 1..100 (D01), status ACTIVE/INACTIVE; index(status, floor, id). |
| `households` / US06–07 / T05 | `code VARCHAR(32) NN`, `apartment_id BIGINT NN FK apartments`, `head_resident_id BIGINT ? FK residents` (thêm sau), `status VARCHAR(16) NN`, `started_on DATE ?`, `ended_on DATE ?`, `note VARCHAR(500) ?` | UQ(code); index(apartment_id,status,id), index(head_resident_id); CHECK status DRAFT/ACTIVE/INACTIVE; ACTIVE đòi head/start và end NULL; end >= start khi đủ ngày. Thuộc chính hộ và số hộ hoạt động kiểm tra transaction. |
| `residents` / US08 / T11 | `household_id BIGINT NN FK households`, `full_name VARCHAR(120) NN`, `date_of_birth DATE NN`, `gender VARCHAR(16) NN`, `identity_number VARCHAR(12) ?`, `relationship VARCHAR(24) NN`, `status VARCHAR(16) NN` | UQ(identity_number), cho nhiều NULL; CHECK gender MALE/FEMALE/OTHER/UNSPECIFIED, relationship HEAD/SPOUSE/CHILD/PARENT/SIBLING/GRANDPARENT/GRANDCHILD/OTHER, status ACTIVE/INACTIVE; index(household_id,status,id), index(full_name,id). |
| `resident_changes` / US09 / T15 | `resident_id BIGINT NN FK residents`, `change_type VARCHAR(24) NN`, `effective_on DATE NN`, `from_household_id BIGINT ? FK households`, `to_household_id BIGINT ? FK households`, `recorded_by BIGINT NN FK users`, `recorded_at DATETIME(6) NN`, `reason VARCHAR(500) NN`, `before_state JSON ?`, `after_state JSON NN`, `operation_id CHAR(36) NN`, `command_key CHAR(36) ?`, `request_hash CHAR(64) NN` | Type ADD/MOVE_IN/MOVE_OUT/TRANSFER/HEAD_CHANGE/SPLIT; UQ(command_key), UQ(operation_id,resident_id,change_type); index(resident_id,effective_on,id), index(from_household_id,effective_on), index(to_household_id,effective_on), index(recorded_by). D05/D08 phải duyệt thiết kế chống lặp bên dưới. |
| `residence_records` / US10 / T19 | `resident_id BIGINT NN FK residents`, `household_id BIGINT NN FK households` (ảnh chụp tại đăng ký), `type VARCHAR(24) NN`, `start_date DATE NN`, `end_date DATE ?`, `cancelled_at DATETIME(6) ?`, `cancel_reason VARCHAR(500) ?`, `note VARCHAR(500) ?` | Type TEMPORARY_STAY/TEMPORARY_ABSENCE; CHECK end NULL hoặc end >= start, hủy có lý do và ngược lại; index(resident_id,start_date,end_date), index(household_id,type,start_date). Trạng thái thời gian được tính, không lưu enum trạng thái tự hết hạn. |

`users` là dependency ngoại module, không phải bảng thứ sáu do Sprint 2 sở hữu; kiểu/signedness PK phải khớp DDL thật trước T15. Các JSON history chỉ chứa ID, mã hộ/căn hộ cần thiết, trạng thái và quan hệ trước/sau, không sao chép CCCD, ngày sinh, mật khẩu hoặc toàn bộ entity. Tách hộ lưu một dòng cho mỗi người bị ảnh hưởng, chung `operation_id`; thay quan hệ do đổi chủ hộ cũng phải có history.

```mermaid
erDiagram
    apartments ||--o{ households : apartment_id
    households ||--o{ residents : household_id
    residents o|--o{ households : head_resident_id
    residents ||--o{ resident_changes : resident_id
    households o|--o{ resident_changes : from_and_to
    users ||--o{ resident_changes : recorded_by_external
    residents ||--o{ residence_records : resident_id
    households ||--o{ residence_records : household_snapshot
```

### Quan hệ vòng, vòng đời và validation (D01/D03/D04)

1. T05 tạo households với `head_resident_id` nullable, chưa FK head. T11 tạo residents rồi migration kế tiếp thêm FK head. Không tạo resident hay user giả để thỏa FK.
2. T06 chỉ tạo hộ DRAFT; căn hộ ACTIVE phải tồn tại. T12 thêm nhân khẩu ban đầu vào DRAFT; T13 chưa cho client tự gán HEAD. T07 khóa hộ/căn hộ và gán head + quan hệ HEAD + ngày bắt đầu + ACTIVE nguyên tử. Mỗi hộ ACTIVE có đúng một head ACTIVE thuộc chính hộ; không phụ thuộc FK đơn thuần để bảo vệ điều này.
3. Đề xuất chỉ một hộ ACTIVE mỗi căn hộ, cho nhiều hộ DRAFT/INACTIVE để giữ lịch sử. Mọi activation/tách/chuyển căn hộ phải khóa dòng apartment rồi đọc lại hộ ACTIVE; test cạnh tranh hai request. ERD cho phép nhiều hộ theo thời gian, chưa xác lập giới hạn đồng thời: D03 là blocker trước T05/T07, không tự mặc định nghiệp vụ.
4. Mã trim + uppercase ASCII, regex `[A-Z0-9][A-Z0-9-]{0,31}`, bất biến sau tạo; floor nguyên 1..100, chưa cho tầng hầm/0; area 0.01..99999999.99. Đây là đề xuất cần D01, không phải giới hạn từ đề bài.
5. Họ tên trim, Unicode, 1..120; DOB không tương lai, không đặt tuổi tối đa/tuổi chủ hộ nếu chưa duyệt. CCCD optional: trim, rỗng => NULL, nếu có đúng 12 chữ số ASCII, không đổi thành số gây mất số 0. D04 cần xác nhận có hỗ trợ giấy tờ khác hay cư dân chưa có DOB.
6. Đề xuất CRUD DELETE là vô hiệu hóa; căn hộ có hộ ACTIVE/DRAFT => 409. Hộ có resident ACTIVE hoặc head => 409; rời đi/đóng hộ qua command, không xóa lịch sử. Resident ACTIVE trong hộ ACTIVE không được DELETE để thay chuyển đi; head không được vô hiệu hóa qua CRUD. DRAFT resident có thể vô hiệu hóa; sau activation thêm người/chuyển hộ/chủ hộ thuộc T16/T17.
7. Không sửa `household_id`, `head_resident_id`, `status`, `relationship=HEAD` trực tiếp bằng form update. Chuyển căn hộ của hộ ACTIVE cần lịch sử theo thời gian chưa có mô hình được duyệt: đề xuất từ chối 409, chỉ sửa apartment của hộ DRAFT. D03/D05 phải xác nhận cách đáp ứng nhu cầu di chuyển sau này.

## 3. Transaction và lịch sử — US06/08/09/10

- Cập nhật thường dùng expected `version`; sai phiên bản => 409 `STALE_VERSION`. Unique code/CCCD bảo vệ tại DB, ánh xạ lỗi constraint xác định thành 409 (không trả SQL/giấy tờ). Validation thất bại không ghi DB.
- Lệnh kích hoạt/chuyển/tách/đổi head dùng `@Transactional`; lấy actor và quyền server-side trước ghi. Thứ tự khóa: apartment theo ID tăng → household theo ID tăng → resident theo ID tăng → residence record; đọc lại invariant sau khóa. Khi khám phá đích mới phải tính toàn bộ tập khóa trước cập nhật. Deadlock/lock timeout trả conflict có thể thử lại, không retry mù lệnh chưa có idempotency.
- T16: ADD tạo người mới vào hộ ACTIVE và history cùng transaction; MOVE_IN kích hoạt lại ID INACTIVE hiện có; MOVE_OUT giữ `household_id` cuối cùng để bảo toàn định danh, chuyển resident INACTIVE và log nguồn; TRANSFER giữ ID, đổi household và quan hệ, log nguồn/đích. Resident đang là head phải đổi head/đóng hộ bằng lệnh phù hợp trước, không để hộ ACTIVE thiếu head. Resident có record tạm trú/vắng đang hiệu lực => đề xuất 409 cho đến khi kết thúc/hủy record (D05/D06).
- T17: đổi head nhận newHeadId và ánh xạ quan hệ của toàn bộ thành viên ACTIVE còn lại; kiểm tra đủ/không dư ID, new head cùng hộ, không có HEAD khác. Tách hộ nhận tập người không rỗng, mã hộ mới, căn hộ đích, head/quan hệ hai bên; tạo hộ đích, chuyển nguyên ID và log nguyên tử. Đề xuất chỉ tách một phần, hộ nguồn phải còn head; tách toàn bộ/để hộ nguồn rỗng chờ D05.
- Ngày hiệu lực biến động: đề xuất chỉ hôm nay (không backdate/future khi chưa có temporal model); tạm trú/vắng cho phép lịch tương lai. D05 phải được duyệt trước T16, đặc biệt yêu cầu thống kê lịch sử và tính phí quá khứ.
- Chống request lặp T16/T17: client gửi UUID `Idempotency-Key` (không phải actor); `operation_id` chung cho các dòng, đúng một dòng đầu có `command_key=operation_id`, các dòng còn lại NULL. UQ(command_key) là cổng chống cùng key ngay cả hai lệnh tác động các hộ khác nhau. `request_hash` băm payload chuẩn hóa + loại lệnh + actor, không lưu payload PII nguyên văn. Kiểm tra key trước thực hiện; race unique => rollback toàn transaction rồi đọc kết quả đã commit ở transaction mới. Cùng key/hash/actor trả operation cũ, key khác nội dung => 409; không trả history của actor khác. Toàn bộ nhóm history và thay đổi cùng commit; không được giữ mutation khi ghi log lỗi. D08 phải duyệt và test replay/race/mất kết nối, không tự thêm bảng thứ sáu.
- US10: trạng thái tính tại ngày nghiệp vụ: CANCELLED nếu bị hủy; SCHEDULED nếu hôm nay < start; ACTIVE nếu start <= hôm nay và end NULL hoặc hôm nay <= end; ENDED nếu hôm nay > end. Khoảng ngày đóng hai đầu; bằng nhau hợp lệ; end NULL là vô hạn. Đề xuất cấm mọi overlap record chưa hủy của cùng resident, kể cả khác loại; chặn hai request đăng ký bằng khóa resident và query overlap. Kết thúc cập nhật end hợp lệ; hủy giữ dòng + lý do. T20/T21 kiểm tra resident ACTIVE/hộ hợp lệ, không tự chuyển household hoặc tính phí từ temporary stay. D06 duyệt policy cư dân ngoài hộ trước code.

## 4. DTO và API đề xuất — D02

Nhánh local chưa có prefix, lỗi hay phân trang runtime; không coi bảng sau là API đã triển khai. Đề xuất dùng prefix `/api` theo PR Sprint 1 #27 (chưa merge), không tự thêm version prefix khác. ID chuỗi vẫn cần giải quyết khác biệt account ID số. DTO write không chứa actor/role/timestamp; unknown hoặc forbidden fields => 400. PUT dùng `version`, trả DTO mới. Ngày/area theo mục 1. 201 + Location cho tạo; 200 cho đọc/sửa/command; DELETE vô hiệu hóa thành công => 204; lỗi 400/401/403/404/409. Kiểm tra quyền trước lookup để tránh lộ tồn tại dữ liệu.

| US / task | Endpoint đề xuất | Input / output chính |
|---|---|---|
| US05 / T02/T04 | GET/POST `/apartments`, GET/PUT/DELETE `/apartments/{id}` | Create{code,floor,area}; Update{floor,area,version}; ApartmentView{id,code,floor,area,status,version}. DELETE nhận expectedVersion qua query. |
| US06 / T06/T07 | GET/POST `/households`, GET/PUT/DELETE `/households/{id}`, POST `/households/{id}/activate` | Create{code,apartmentId,note?}; Update{apartmentId?,note?,version} chỉ cho đổi căn hộ DRAFT; Activate{headResidentId,startedOn,version}. HouseholdDetail gồm summary, members tối thiểu và version. |
| US07 / T09 | GET `/households?code=&headName=&apartmentCode=&status=&page=&size=&sort=` | Các filter kết hợp AND, headName tìm chứa, mã tìm prefix; escape `%`/`_`, query có bind params. Summary{id,code,status,apartmentId,apartmentCode,headResidentId,headName,memberCount,version}; không CCCD/DOB. |
| US08 / T12/T13 | GET/POST `/residents`, GET/PUT/DELETE `/residents/{id}` | GET lọc householdId,status; Create{householdId,fullName,dateOfBirth,gender,identityNumber?,relationship}; Update{fullName,dateOfBirth,gender,identityNumber?,relationship,version}; HEAD/chuyển hộ bị chặn. Tạo ở hộ ACTIVE phải qua US09. |
| US08 / T12 | GET `/residents/{id}/identity` | Chỉ permission PII trả identityNumber; list/detail thường không trả giấy tờ, lỗi không echo giá trị. Response nhạy cảm `Cache-Control: no-store`. |
| US09 / T16 | POST `/resident-changes/add`, `/resident-changes/move-in`, `/resident-changes/move-out`, `/resident-changes/transfer` | Common{effectiveOn,reason,expectedVersions}; ADD có dữ liệu người mới + toHouseholdId; MOVE_IN{residentId,toHouseholdId,relationship}; MOVE_OUT{residentId,fromHouseholdId}; TRANSFER{residentId,fromHouseholdId,toHouseholdId,relationship}. Header Idempotency-Key bắt buộc. |
| US09 / T17 | POST `/households/{id}/change-head`, `/households/{id}/split` | ChangeHead{newHeadResidentId,relationships,version,effectiveOn,reason}; Split{residentIds,newHouseholdCode,apartmentId,sourceHeadId,targetHeadId,sourceRelationships,targetRelationships,expectedVersions,effectiveOn,reason}. Idempotency-Key; trả OperationView{operationId,affectedResidentIds,sourceHouseholdId,targetHouseholdId?}. |
| US09 / T18 | GET `/resident-changes?residentId=&householdId=&type=&fromDate=&toDate=&page=&size=` | HistoryView{id,operationId,residentId,type,effectiveOn,fromHouseholdId,toHouseholdId,actorDisplayName,recordedAt,reason,before,after}; không expose request_hash/command_key. |
| US10 / T20/T21 | GET/POST `/residence-records`, GET `/residence-records/{id}`, POST `/residence-records/{id}/end`, `/residence-records/{id}/cancel` | Create{residentId,type,startDate,endDate?,note?}; End{endDate,version}; Cancel{reason,version}; View gồm ID, household snapshot, type, dates, derivedStatus, version. GET lọc residentId,householdId,type,status,fromDate,toDate. Không DELETE lịch sử. |

Page response `{items,page,size,totalElements,totalPages}`; mặc định page=0,size=20, max=100; số âm, size=0/quá 100, filter/enum sai => 400. Sort allowlist: apartment code/floor/area/id; household code/headName/apartmentCode/id; resident fullName/dateOfBirth/id; history effectiveOn/recordedAt/id; residence startDate/endDate/id. Mặc định id ASC (history recordedAt DESC,id DESC), luôn thêm ID tie-breaker; sort khác => 400. Count truy vấn household không bị nhân hàng bởi join members. Tìm tên theo collation đã duyệt, không suy diễn index thường tăng tốc `%name%`.

Error DTO đề xuất `{code,message,fieldErrors:[{field,code,message}],traceId}`; message tiếng Việt, không raw exception/SQL/CCCD. 400 VALIDATION_ERROR/INVALID_FILTER; 401 UNAUTHENTICATED; 403 ACCESS_DENIED; 404 NOT_FOUND; 409 DUPLICATE_CODE/DUPLICATE_IDENTITY/INVALID_STATE/HEAD_REQUIRED/STALE_VERSION/RESIDENCE_OVERLAP/IDEMPOTENCY_CONFLICT. PR #27 registration đang trả `{message}`, account dùng lỗi framework/sendError và API client hardcode 409 là trùng tên đăng nhập: chưa có envelope chung. D02/D09 phải giải quyết các khác biệt này cùng người 1, không tự sửa account hoặc tạo client thứ hai để lách.

## 5. Ma trận quyền và fail closed — D07

Tên capability dưới đây chỉ đề xuất, không phải role string của Sprint 1. Multi-role lấy hợp quyền được cấp; không mặc nhiên Admin kế thừa quyền cư dân. Tài khoản pending/locked bị backend từ chối bất kể role. Không có chức năng xuất PII mới trong Sprint 2.

| Capability / US | Ban quản trị ACTIVE | Kế toán ACTIVE | Admin chỉ có quyền tài khoản | Chưa login / pending / locked |
|---|---|---|---|---|
| `residence.read` — đọc căn hộ/hộ/nhân khẩu/lịch sử/cư trú, US05–10 | Đề xuất cho phép | Không, ngoài projection tính phí tối thiểu | Không, cần cấp thêm quyền | Từ chối |
| `residence.write` — CRUD/lifecycle, US05/06/08/10 | Đề xuất cho phép | Không | Không | Từ chối |
| `residence.change` — command biến động/chủ hộ/tách, US09 | Đề xuất cho phép | Không | Không | Từ chối |
| `residence.pii.read` — giấy tờ cá nhân, US08 | Cần cấp tường minh | Không | Không | Từ chối |
| `billing.household.read` — projection US06 → S03-T14 | Theo quyền được cấp | Đề xuất cho phép | Không mặc nhiên | Từ chối |

`AuthenticatedActor.requireId()` (tên interface đề xuất) do account adapter cung cấp từ principal đã xác thực, ID BIGINT thật; thiếu principal/ID/status/quyền => từ chối, không fallback. Không nhận actorId/role từ request, không hardcode user hoặc token.

**Cách fail closed trước security thật:** thiết kế production controller chỉ được đăng ký qua cấu hình tích hợp tường minh, mặc định disabled. Điều kiện chỉ bật khi có actor + authorization adapter thật từ Sprint 1; thiếu adapter phải không khởi động được cấu hình enabled. Không có adapter fake/default-allow trong main source, không permitAll cho API cư dân. Logic service/DTO có thể test với test doubles trong test source, MVC test đăng ký controller trong test context. Contract tests bắt buộc chứng minh default runtime không có mapping nghiệp vụ; enabled thiếu adapter thất bại; security thật cho 401/403 và account locked/pending không truy cập. UI mock nếu cần chỉ dev + flag tường minh, mặc định tắt; flag UI không có quyền bật backend. Cơ chế này là thiết kế cần D07 trước T02, chưa được triển khai/kiểm chứng tại P00.

PR #27 tại `4caba44188bc656b1abc0a172d4ffb07c8b78fcd` dùng session cookie, CSRF (`/api/auth/csrf`), kiểm ACTIVE/auth_version mỗi request và ROLE_ADMIN/ROLE_ACCOUNTANT/ROLE_MANAGER; chưa merge nên chỉ là contract ứng viên. Principal hiện chứa username, session giữ accountId; AccountSecurity package-private, chưa có actor interface liên module. Không đọc session attribute bằng cách sao chép hằng chuỗi vào resident; yêu cầu người 1 xuất adapter đã thống nhất. Rule `anyRequest().authenticated()` của PR chưa đủ cho quyền nghiệp vụ Sprint 2: phải thêm authorization cụ thể, không coi login là đủ. Giữ CSRF cho write, không tắt đại trà; CORS còn cần xác nhận, origin allowlist theo môi trường. I01 phải kiểm tra auth thật trên mọi verb/path (kể cả identity, lifecycle, history), logout/revoke, pending/locked và thay role.

## 6. UI đề xuất theo US

Nhánh local có layout `App.tsx`; PR #27 cũng sửa App/CSS/Vite và thêm `accountApi.ts`, điều hướng bằng state nội bộ, chưa có router/auth context công khai. D09 phải review layout sau đồng bộ, chọn cách gắn màn hình mới và tái sử dụng client session/CSRF; không ghi đè App/CSS theo baseline cũ, không tự thêm dependency. Vị trí dự kiến `frontend/src/features/residence`; route dưới đây chờ D02/D09.

| US / task | Route / luồng | Trường và trạng thái cần có |
|---|---|---|
| US05 / T03 | `/apartments` list + form create/edit | Mã, tầng, diện tích m²; mã readonly khi edit; giải thích xóa là vô hiệu hóa, confirm, conflict khi có hộ. |
| US06 / T08 | `/households`, `/households/:id` | Hiển thị DRAFT/ACTIVE/INACTIVE; tạo nháp → thêm thành viên → chọn head cùng hộ → kích hoạt; không mô phỏng kích hoạt thành công khi backend thiếu. |
| US07 / T10 | Filter trong danh sách hộ | Mã hộ, tên head, mã apartment; kết hợp/reset filter về page 0, debounce/cancel request cũ; tổng và trang cuối đúng. |
| US08 / T14 | `/households/:id/residents` | Form họ tên, DOB, giới tính, quan hệ, CCCD optional; giấy tờ chỉ hiện khi có quyền; không chọn chuyển hộ trong form sửa. |
| US09 / T18 | `/resident-changes`, action từ hộ/resident | Timeline trước/sau tối thiểu, actor và hai loại ngày; command dialog lý do/ngày/head/đích; giữ idempotency key khi retry, success chỉ sau API commit. |
| US10 / T22 | `/residence-records` | Loại, resident, start/end optional, trạng thái từ backend; kết thúc/hủy có xác nhận; giải thích lỗi overlap/ngày biên. |

Mỗi màn hình có loading, empty, error + retry, validation field, 401 hết phiên, 403 không có quyền, 404 và 409 cạnh tranh. Giữ dữ liệu form khi lỗi; chặn double submit; bảng responsive ở 320px; nhãn tiếng Việt, tab/focus, lỗi liên kết input bằng aria; không dùng màu đơn thuần biểu thị status. Mock không được xem là smoke tích hợp thật.

## 7. Interface đọc cho Sprint 3 — D10

Đề xuất interface Java ở `vn.bluemoon.resident.api`, gọi trong modular monolith, không tạo HTTP endpoint nội bộ công khai. Projection immutable `BillingHouseholdView(householdId,householdCode,apartmentId,apartmentCode,area:BigDecimal,householdVersion,apartmentVersion,startedOn)`; tuyệt đối không CCCD, DOB hay repository/JPA entity.

Đề xuất `findCurrentEligibleHouseholds(afterHouseholdId,limit)` phân trang ổn định ID, limit 1..100, chỉ hộ ACTIVE có head hợp lệ và apartment ACTIVE/area > 0. Không tự hỗ trợ `asOf` quá khứ khi chưa có lịch sử diện tích/căn hộ; S03-T14 phải duyệt tiêu chí hộ, ngày chốt kỳ, xử lý rời đi/tách hộ, nhiều hộ cùng căn và retry.

S03-T16 phải đọc lại version/điều kiện trong transaction phát hành, phối hợp thứ tự khóa với resident; nếu dữ liệu đổi từ preview => conflict và preview lại. Sprint 3 lưu `area_snapshot` + đơn giá và amount tại phát hành; Sprint 2 không sửa khoản thu cũ khi sửa area/chuyển/tách hộ. Nếu cần thu hồi tố, nhóm phải thiết kế temporal data trước, không dùng area hiện tại để khẳng định lịch sử đúng. Không xây fee/payment module trong P00.

## 8. Flyway và phối hợp merge — D08

Nhánh hiện tại chỉ `V1__baseline.sql` chứa SELECT 1; schema local xác minh trong báo cáo. PR #27 đã có `V2__account_registration.sql` và `V3__account_security.sql`; nhánh registration cũng có V2. Không dùng V2/V3 cho Sprint 2, không sửa V1. Dự kiến B=V4, C=V5, D=V6, E=V7, F=V8, G=V9, Sprint 3 từ V10 nếu manifest không đổi; **đây chưa phải dải được đăng ký/duyệt**. Người 1 phải kiểm tra lại toàn bộ PR/branch trước khi cấp số. Các nhãn dưới đây mô tả thứ tự dependency:

| Thứ tự | Nội dung / chủ sở hữu | Gate |
|---|---|---|
| A | users/roles/user_roles — người 1, S01-T11 | DDL PK và version đã review; ưu tiên merge trước migration Sprint 2. |
| B | apartments — người 2, T01 | D01; đăng ký version sau main mới nhất. |
| C | households (head nullable chưa FK head) — người 2, T05 | B, D03. |
| D | residents — người 2, T11 | C, D04. |
| E | ALTER households ADD FK head — người 2, T11 | C+D, kiểm tra dữ liệu cũ orphan trước FK; T07 không chạy trước E. |
| F | residence_records — người 2, T19 | D, D06; có thể làm trước history đúng thứ tự task. |
| G | resident_changes — người 2, T15 | A+D, FK users thật; D05/D08. |
| H | fee_types/fees/household_fees và các bảng Sprint 3 — người 3 | Version sau dependency của Sprint 2 cần thiết; không triển khai tại P00. |

Nếu A chưa sẵn: B–F chỉ được chọn version và merge sau khi người 1 xác nhận không có migration thấp hơn sẽ tới muộn. Không tự giữ V2 cho users rồi áp dụng V3+ và sau đó bật outOfOrder. Ưu tiên merge A sớm; nếu không thể, thống nhất cấp version liên tiếp tại thời điểm merge và bảo đảm G đứng sau A. Không chạy migration có FK users trong runtime trước khi có A; fixture users chỉ trong test source/DB test riêng. Không tạo file migration G giả/rỗng để đổi checksum về sau.

Người 1 điều phối registry version trong Issue/PR (cần kiểm tra nhánh/PR đang mở trước mỗi migration); người 2 cung cấp manifest B–G, người 3 xác nhận thứ tự H. Trước merge: DB test MySQL sạch chạy cả chuỗi; DB test từ V1 + users rồi nâng B–G; các bước C→D→E và F→G; seed tổng hợp có dữ liệu và chứng minh ID/history còn nguyên. Chạy lại validate/no-op, kiểm checksum, FK/CHECK/UQ/index và khả năng Hibernate validate. MySQL DDL có thể commit từng bước: precheck + backup trước nâng cấp thực tế, lỗi thì dừng và dùng migration sửa mới theo review. Không clean/repair/outOfOrder, không sửa migration đã áp dụng, không xóa volume dev để vượt gate.

## 9. Mapping 23 task, dependency và khả năng cô lập

**Snapshot tại P00:** chưa thực hiện T01–T23/I01. Sau P00, người dùng đã duyệt US05 và T01/T02/T04/T03 đã triển khai; trạng thái mới xem STATE và báo cáo US05. “Cô lập” trong bảng dưới mô tả điều kiện phát triển/test, không phải trạng thái READY/DONE. Mọi API/UI phải qua I01 để nghiệm thu runtime auth thật. Baseline test không thay test matrix nghiệp vụ.

| Task | US / phần đặc tả | Phụ thuộc task | Cô lập được / gate còn chờ |
|---|---|---|---|
| S02-T01 | US05 / §1–2,8 | P00 | Schema/test riêng; chờ D01,D08 và MySQL. |
| S02-T02 | US05 / §4–5 | T01 | Service/MVC test; D02,D07; runtime chờ S01/I01. |
| S02-T03 | US05 / §6 | T02,T04 | UI dev mock tường minh; D09 và auth/client thật. |
| S02-T04 | US05 / §2–3 | T02 | Unit/MVC/DB race; D01. |
| S02-T05 | US06 / §2,8 | T01 | Schema; D03,D08. |
| S02-T06 | US06 / §2–5 | T05 | CRUD nháp/test; D02,D03,D07; không ACTIVE trước T07. |
| S02-T07 | US06 / §2–3 | T06,T11,T12,T13 | Transaction/locking test; D03; FK E và I01. |
| S02-T08 | US06 / §6 | T07 | UI mock; D09; smoke thật chờ I01. |
| S02-T09 | US07 / §4 | T07 | Search/count/DB test; D01,D02 và dữ liệu hộ hợp lệ. |
| S02-T10 | US07 / §6 | T08,T09 | UI search/pagination; auth/client và dữ liệu thật qua I01. |
| S02-T11 | US08 / §2,8 | T05 | Schema residents+FK head; D04,D08. |
| S02-T12 | US08 / §2,4–5 | T11,T06 | CRUD nháp/PII test; D04,D07; active ADD chờ T16. |
| S02-T13 | US08 / §2–3 | T12 | Quan hệ/draft invariants; D04 và T07 kiểm tích hợp. |
| S02-T14 | US08 / §6 | T07,T12,T13 | UI mock; D09; runtime I01. |
| S02-T15 | US09 / §2–3,8 | T11,S01-T11 | Thiết kế/test fixture users chỉ test; D05,D08. FK users thật chưa có => PARTIAL/BLOCKED. |
| S02-T16 | US09 / §3–5 | T15,T07,T12 | Service actor test double; D05,D08; thiếu users/security thật không DONE. |
| S02-T17 | US09 / §3–5 | T16,T13,T07 | Transaction/lock/idempotency test; D03,D05,D08; gate thật I01. |
| S02-T18 | US09 / §6 | T16,T17 | UI/history mock; D09; actor/auth/DB thật I01. |
| S02-T19 | US10 / §2–3,8 | T11 | Schema không cần users; D06,D08. |
| S02-T20 | US10 / §3–5 | T19,T12 | Service/MVC test; D02,D06,D07; runtime I01. |
| S02-T21 | US10 / §3 | T20 | Clock/overlap/race test; D06. |
| S02-T22 | US10 / §6 | T20,T21 | UI lifecycle mock; D09; smoke thật I01. |
| S02-T23 | US05–10 / §10 | T01–T22,I01 | Phải MySQL/auth/UI thật; không nghiệm thu bằng mock/H2. |

Giữ thứ tự bộ task: P00 → T01/T02/T04/T03 → T05/T06/T11/T12/T13/T07/T08 → T09/T10/T14 → T19/T20/T21/T22 → T15/T16/T17/T18 → I01/T23. Thứ tự task không cấp trước version Flyway. Phát hiện phụ thuộc ẩn: CRUD nhân khẩu/hộ ACTIVE và thao tác vô hiệu hóa không được thay thế T16/T17; đến trước các task này chỉ hỗ trợ nháp, ghi giới hạn, không tuyên bố CRUD ACTIVE hoàn tất. Quyền và FK actor vẫn là gate thật, không thể giải quyết bằng mock runtime.

## 10. Test matrix dự kiến (tất cả NOT RUN ở P00)

| Nhóm / US / task | Kịch bản bắt buộc và kỳ vọng | Lớp kiểm thử / gate |
|---|---|---|
| Schema / US05–10 / T01,T05,T11,T15,T19 | MySQL sạch/nâng cấp; head vòng; orphan FK; CHECK area/date/enum; mã/CCCD duplicate; nhiều CCCD NULL; không cascade; checksum/no-op và seed cũ giữ nguyên | MySQL repository + Flyway; fixture users và users thật ghi riêng; I01 yêu cầu users thật. |
| Căn hộ / US05 / T02,T04 | Mã rỗng/case/space/update trùng và hai request trùng; floor biên; area 0/âm/scale 3/overflow; invalid request không đổi DB; vô hiệu hóa có tham chiếu 409 | Unit + MVC + MySQL concurrency. |
| Hộ/head / US06,08 / T06,T07,T12,T13 | Draft thiếu head không ACTIVE; head khác hộ/không tồn tại/INACTIVE; đúng một HEAD; hai activation cùng apartment; stale version; rollback; không sửa membership/head qua CRUD | Service + MVC + MySQL nhiều connection, barrier và timeout rõ. |
| Tra cứu / US07 / T09,T10 | Từng/AND filter; tiếng Việt có/không dấu theo collation; `%`/`_`; no result; total không trùng; trang cuối; page/size/sort sai; stable tie; hủy request cũ | Repository/MVC + UI smoke. |
| Nhân khẩu / US08 / T12–14 | CCCD optional/duplicate/update/leading zero, DOB tương lai, enum sai, hộ sai; chặn xóa head/chuyển hộ trực tiếp; list không chứa giấy tờ; PII endpoint sai quyền 403; lỗi/log không echo PII | Unit/MVC/MySQL + UI. |
| Biến động / US09 / T15–18 | ADD/MOVE_IN/MOVE_OUT/TRANSFER; nguồn/đích sai; head rời đi; giữ ID; đổi head/tách thiếu/sai thành viên; log đúng actor; history lỗi rollback; same key cùng/khác payload, đồng thời cả khác hộ; concurrent move/split/head, không nửa cập nhật | Service + MySQL transaction/race + contract + UI; auth thật qua I01. |
| Cư trú / US10 / T19–22 | Start=end; đảo ngày; end NULL; mốc hôm qua/hôm nay/ngày mai theo Clock; overlap cùng/khác loại; boundary end=start; hai request chồng lấn; end/cancel sai trạng thái/version; resident sai/INACTIVE; không cascade | Unit Clock + MVC + MySQL concurrency + UI smoke. |
| Fail closed / mọi US | Default context không mapping; enabled thiếu adapter fail startup; không fake principal/role; actor request bị từ chối; GET/POST/PUT/DELETE và lifecycle/PII đều kiểm quyền | Application-context + MVC; chưa có security thật chỉ chứng minh cấu hình cô lập, không kết luận auth integration PASS. |
| Tích hợp S01 / mọi US / I01,T23 | Login/logout thật, đúng quyền thành công, sai quyền 403, anonymous 401, pending/locked bị từ chối, token/session revoked theo contract; CSRF/CORS; actor FK đúng; request lỗi không đổi DB | Security + MySQL + HTTP + browser thật. |
| Sprint 3 / US06 → S03-T14 | Projection chỉ hộ đủ điều kiện, không PII; BigDecimal 75.50 giữ nguyên; đổi area/hộ giữa preview-confirm bị phát hiện; dữ liệu snapshot cũ không đổi | Contract test producer/consumer sau D10; không viết fee service tại P00. |
| Frontend / T03,T08,T10,T14,T18,T22 | Loading/empty/error/validation/401/403/409, tiếng Việt, 320px, keyboard/focus, double submit/retry; npm ci/lint/build; smoke API thật | Repo hiện chưa có test runner frontend/E2E; D09 chọn cùng người 1, không tự thêm dependency P00. |

## 11. Quyết định cần duyệt và đầu mối

Tại P00 mọi dòng **OPEN**. Xác nhận người dùng ở đầu tài liệu và DECISIONS sau đó đã giải quyết phần US05 của D01/D02/D07/D08/D09; phần ngoài US05 trong bảng vẫn OPEN, chưa có xác nhận nhóm/commit/PR. Người review gán tên thật/Issue và ghi lựa chọn/Ngày/commit/PR cho các phần còn mở trước triển khai.

| ID | Câu hỏi / đề xuất cần duyệt | Chủ trì đề xuất / người cùng duyệt | Trước task |
|---|---|---|---|
| D01 | Mã chuẩn hóa/regex/case, floor có tầng hầm/0 không, area DECIMAL(10,2), collation tìm tiếng Việt | Người 2 + đại diện Ban quản trị; người 3 duyệt precision | T01/T04 |
| D02 | Prefix, ID/decimal JSON chuỗi, lỗi/page/sort/filter/DTO và tên field thống nhất account | Người 1 + người 2 | T02, rồi mọi API |
| D03 | Một hộ ACTIVE/căn, nháp/kích hoạt/đóng hộ, head, mã bất biến và vô hiệu hóa; thay apartment sau ACTIVE | Người 2 + Ban quản trị + người 3 | T05/T06/T07 |
| D04 | CCCD optional đúng 12 số hay thêm giấy tờ khác; DOB bắt buộc? enum giới tính/quan hệ, tuổi head và PII | Người 2 + Ban quản trị + người 1 | T11/T12/T13 |
| D05 | Ngày hiệu lực hôm nay hay quá khứ/tương lai; move-in/out/transfer, tách một phần/toàn bộ, quan hệ sau đổi head và lịch sử sửa sai | Người 2 + Ban quản trị; người 3 duyệt ngày chốt phí | T15/T16/T17 |
| D06 | Tạm trú người ngoài hộ? overlap hai loại/biên đóng; end NULL, hủy/kết thúc, timezone nghiệp vụ và chuyển hộ khi record còn hiệu lực | Người 2 + Ban quản trị | T19/T20/T21 |
| D07 | PK users thật, actor interface, role/capability/PII, pending/locked, fail closed; session/JWT/CSRF/CORS/revoke | Người 1 + người 2 | T02 (fail closed), T15 (FK), I01 (toàn bộ security) |
| D08 | Version registry A–H/PR đang mở; users merge trước; constraints/locking/idempotency và history payload | Người 1 điều phối + người 2 + người 3 | T01 (version), T15–17 (history) |
| D09 | Router/layout/auth/client chung; test runner UI/smoke; có cần dependency mới không | Người 1 + người 2 | T03 và UI tiếp theo |
| D10 | Projection hộ/area, ngày chốt, temporal data, nhiều hộ cùng căn, phiên bản khi phát hành | Người 2 + người 3 | T07 và S03-T14 trước tích hợp |

Không gửi tin/Issue thay nhóm trong lượt này. Chưa có thẩm quyền xác nhận các quyết định trên; bản này là kết quả cụ thể để người dùng review, không coi im lặng là phê duyệt.

## Cập nhật triển khai 11 task còn lại — 2026-12-09

Yêu cầu mới của người dùng cho phép thực hiện liên tục T09/T10/T14 → T19–T22 → T15–T18. Dùng phương án D05/D06 ở trên trong phạm vi này, auth/actor thật và migration V8/V9; các ghi chú P00 là lịch sử. Contract triển khai (expectedVersions map household:ID/resident:ID, ngày/cư trú) tại [API cư dân](../../api/Sprint_02_Resident_API.md); bằng chứng tại [báo cáo mới](Sprint_02_Remaining_Report.md). D10/Sprint 3 và review/merge của nhóm chưa thực hiện, không coi yêu cầu triển khai là nghiệm thu toàn Sprint.