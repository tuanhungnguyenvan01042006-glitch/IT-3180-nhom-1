# API cư dân bổ sung — Sprint 02

Ngày 2026-12-09. Session cookie/CSRF dùng chung Sprint 01. ADMIN/MANAGER đọc/ghi, ACCOUNTANT bị từ chối. API cư dân chỉ được đăng ký khi bật profile `apartments`; actor lấy từ tài khoản ACTIVE đã xác thực, không nhận từ client.

ID JSON là chuỗi BIGINT, version là số nguyên an toàn, ngày `YYYY-MM-DD`, timestamp UTC ISO-8601. Mọi POST/PUT/DELETE cần token từ `GET /api/auth/csrf` qua header được response chỉ định. Unknown/repeated field/query bị từ chối.

## Căn hộ

`POST /api/apartments` nhận `apartmentNumber`, `floor`, `area`; số căn hộ duy nhất, chuẩn hóa chữ hoa, 1–32 ký tự ASCII chữ/số/gạch ngang, tầng nguyên 6–30, diện tích chuỗi thập phân 40–350 m² và tối đa hai chữ số lẻ. Mã nội bộ `code` do server sinh. `PUT /api/apartments/{id}` nhận các trường trên và `version`. ID dùng trong đường dẫn và liên kết hộ gia đình không thay đổi.

`GET /api/apartments` hỗ trợ các filter `apartmentNumber` (tìm chứa), `floor`, `minArea`, `maxArea`, `status` (`ACTIVE`/`INACTIVE`), cùng `page`, `size`, `sort`. Các filter kết hợp AND; giá trị diện tích là chuỗi thập phân. `apartmentNumber` hiển thị có thể null cho dữ liệu cũ hợp lệ chưa được bổ sung số.

## Tra cứu và nhân khẩu

`POST /api/households` nhận `apartmentId`, `note` (tùy chọn) và `head` gồm `fullName`, `dateOfBirth`, `gender`, `identityNumber`. CCCD chủ hộ bắt buộc đúng 12 chữ số, duy nhất; backend tự tạo `code` theo thứ tự `H0001`, `H0002`, ..., lưu hộ cùng chủ hộ và trả hộ ACTIVE. Không gửi `code` trong request. Dữ liệu cũ không bị cập nhật.

`GET /api/households?code=&headName=&apartmentCode=&status=&page=&size=&sort=`

- Mã tìm prefix, tên tìm chứa; trim, bỏ lọc khi trống, tối đa 120 ký tự. Các filter kết hợp AND. `%`, `_`, `!` là literal. MySQL test dùng collation `utf8mb4_0900_ai_ci`, đã kiểm tra tiếng Việt có/không dấu; database triển khai cần collation tương ứng.
- status DRAFT/ACTIVE/INACTIVE. Sort id/code/status/apartmentId/headName/apartmentCode và asc/desc; ID phá hòa ổn định. Join apartment/head một lần, không join danh sách thành viên gây nhân hàng/count sai.
- Tên trường `apartmentCode` trong tra cứu hộ được giữ vì tương thích API, nhưng giá trị và bộ lọc nay là **số căn hộ**, không phải mã nội bộ. Summary thêm apartmentCode/headName; GET detail giữ DTO hiện có, hai field summary có thể null. Không trả giấy tờ.
- page từ 0; size 1–100, mặc định 20. Envelope `{items,page,size,totalElements,totalPages}`. Trang ngoài kết quả vẫn trả tổng đúng.

`PUT /api/residents/{id}` giữ contract thông tin cá nhân hiện có: fullName/dateOfBirth/gender/version bắt buộc. **Bỏ identityNumber giữ CCCD cũ**, null/rỗng xóa, chuỗi đúng 12 số thay thế. UI không đọc giấy tờ cũ. Chỉ sửa quan hệ trong hộ DRAFT; HEAD, chuyển hộ và thêm người vào hộ ACTIVE dùng command biến động.

## Cư trú

| Endpoint | Body / filter |
|---|---|
| GET `/api/residence-records` | residentId, householdId, type, status, fromDate, toDate, page, size, sort |
| GET `/api/residence-records/{id}` | — |
| POST `/api/residence-records` | `{residentId,type,startDate,endDate?,note?}` → 201 + Location |
| POST `/api/residence-records/{id}/end` | `{endDate,version}` → 200 |
| POST `/api/residence-records/{id}/cancel` | `{reason,version}` → 200 |

Type TEMPORARY_STAY/TEMPORARY_ABSENCE. Nhân khẩu và hộ phải ACTIVE khi đăng ký. householdId snapshot server-side; không tự tạo người ngoài hộ. Note/lý do tối đa 500 ký tự, lý do hủy bắt buộc.

Khoảng ngày đóng hai đầu; start=end hợp lệ, end=null vô hạn. Cấm overlap mọi loại chưa hủy trên cùng người. Khóa hộ → resident → record; transaction ghi READ_COMMITTED bảo đảm query overlap đọc thấy giao dịch đã commit sau khi chờ khóa MySQL.

Trạng thái tính từ Clock `Asia/Ho_Chi_Minh`: CANCELLED khi đã hủy, SCHEDULED trước start, ACTIVE từ start tới hết end hoặc vô hạn, ENDED sau end. Chỉ ACTIVE được rút ngắn kết thúc: không trước start, không sau hôm nay, không kéo dài end cũ. Kết thúc hôm nay vẫn hiệu lực hết ngày. Hủy chỉ ACTIVE/SCHEDULED; ENDED/CANCELLED không sửa/xóa qua API.

Filter ngày lấy hồ sơ giao với khoảng ngày lọc, inclusive. Sort id/startDate/endDate, phân trang chung. Status/filter/count dùng cùng ngày nghiệp vụ mỗi request.

## Biến động

Mỗi POST cần `Idempotency-Key` UUID và field chung:

```json
{"effectiveOn":"2026-12-09","reason":"Lý do nghiệp vụ","expectedVersions":{"household:12":3,"resident:45":1}}
```

Ngày chỉ là hôm nay theo giờ Việt Nam, chưa cho phép ghi lùi/tương lai. reason 1–500 ký tự. Actor, trạng thái và thời điểm ghi nhận được xác định tại server.

| Endpoint | Field riêng | expectedVersions bắt buộc |
|---|---|---|
| POST `/api/resident-changes/add` | toHouseholdId, fullName, dateOfBirth, gender, identityNumber?, relationship | Hộ đích |
| POST `/api/resident-changes/move-out` | residentId, fromHouseholdId | Hộ nguồn + resident |
| POST `/api/resident-changes/move-in` | residentId, toHouseholdId, relationship | Hộ cuối + hộ đích (không lặp) + resident |
| POST `/api/resident-changes/transfer` | residentId, fromHouseholdId, toHouseholdId, relationship | Hai hộ + resident |
| POST `/api/households/{id}/change-head` | newHeadResidentId, relationships | Hộ + toàn bộ resident ACTIVE |
| POST `/api/households/{id}/split` | residentIds, newHouseholdCode, apartmentId, sourceHeadId, targetHeadId, sourceRelationships, targetRelationships | Hộ nguồn + toàn bộ resident ACTIVE |

Map relationships chứa ID thành viên → quan hệ khác HEAD, đủ mọi thành viên ACTIVE trừ chủ hộ mới. Split dùng hai map tương tự cho hai hộ, loại trừ chủ hộ tương ứng. Chủ hộ được chọn riêng và phải thuộc đúng tập thành viên sau thao tác. Cấm tách toàn bộ/tập trống, ID lặp/người ngoài; tối đa 1000 người/lệnh tách.

ADD vào hộ ACTIVE. MOVE_OUT chuyển INACTIVE và giữ hộ cuối; MOVE_IN kích hoạt lại đúng ID INACTIVE; TRANSFER giữ ID và chuyển giữa hai hộ ACTIVE khác nhau. Chủ hộ cần được thay trước khi chuyển; split có thể chuyển chủ hộ cũ nếu hộ nguồn có chủ hộ mới hợp lệ. Hồ sơ cư trú ACTIVE/SCHEDULED cần kết thúc/hủy trước khi chuyển người đó.

Split tạo hộ ACTIVE tại căn hộ chưa có hộ ACTIVE, mã mới duy nhất. FK chủ hộ nguồn được cập nhật/flush trước khi đổi membership, giữ composite FK trên MySQL. Thay đổi người/hộ/quan hệ và history commit/rollback cùng transaction. Membership thay đổi làm tăng version hộ; không tác động dữ liệu thu phí.

Thành công 200: `{operationId,affectedResidentIds,sourceHouseholdId,targetHouseholdId}`.

Retry sau lỗi mạng giữ nguyên UUID và payload. Cùng actor/payload/key trả operation cũ dù version đã đổi; key cũ với nội dung/actor khác trả 409. Hash DTO chuẩn hóa và actor, không lưu payload PII. Unique command_key chặn cạnh tranh cả hai hộ không liên quan; giao dịch thua race rollback rồi đọc kết quả bằng transaction mới. UI giữ request đã chuẩn bị khi mất response.

## Lịch sử và lỗi

`GET /api/resident-changes?residentId=&householdId=&type=&fromDate=&toDate=&page=&size=&sort=`

Type ADD/MOVE_IN/MOVE_OUT/TRANSFER/HEAD_CHANGE/SPLIT. Filter AND, householdId khớp nguồn hoặc đích, khoảng ngày inclusive theo effectiveOn. Sort id/effectiveOn/recordedAt, mặc định recordedAt,desc và ID phá hòa ổn định.

DTO gồm operationId/residentId/type/effectiveOn/fromHouseholdId/toHouseholdId/recordedBy/actorDisplayName/recordedAt/reason/before/after. Snapshot chỉ ID/mã hộ/căn hộ, chủ hộ, trạng thái, quan hệ. Không CCCD/DOB/hash/command_key. Entity immutable, API không có sửa/xóa history; tên actor đọc batch qua account port.

Lỗi dùng `{code,message,fieldErrors,traceId}`: 400 validation, 401 session, 403 quyền/CSRF, 404 không tồn tại, 409 invariant/version/duplicate/overlap/idempotency. Không trả SQL hoặc giấy tờ. Logger SQL constraint chứa giá trị CCCD được tắt; API giữ lỗi domain đã làm sạch.
