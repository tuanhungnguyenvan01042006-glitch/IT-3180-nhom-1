# Sprint 04 — Phase 05: Báo cáo bàn giao giai đoạn lập trình

**Ngày:** 2026-12-10  
**Phạm vi:** S04-T18, S04-T19 và rà soát tích hợp tĩnh Sprint 04. Không thực hiện S04-T20.

## 1. Trạng thái 20 task

| Task | Trạng thái | Phạm vi đã có trong source |
|---|---|---|
| S04-T01 | IMPLEMENTED — NOT TESTED | API danh sách nghĩa vụ phải thu, phân trang và bộ lọc. |
| S04-T02 | IMPLEMENTED — NOT TESTED | Hiển thị phải đóng, đã đóng, còn thiếu và trạng thái. |
| S04-T03 | IMPLEMENTED — NOT TESTED | Màn hình thu phí/công nợ theo hộ, khoản thu và kỳ. |
| S04-T04 | IMPLEMENTED — NOT TESTED | Migration V16 tạo bảng `payments`, ràng buộc và chỉ mục. |
| S04-T05 | PARTIAL — IMPLEMENTED — NOT TESTED | Payment Service dùng chung `household_fees` cho nghĩa vụ bắt buộc. Chưa hỗ trợ khoản tự nguyện vì Sprint 03 chưa tạo nguồn nghĩa vụ phù hợp; không thay đổi nghiệp vụ Sprint 03. |
| S04-T06 | IMPLEMENTED — NOT TESTED | `POST /api/payments`, idempotency key và phản hồi số dư. |
| S04-T07 | IMPLEMENTED — NOT TESTED | Giao diện ghi nhận thanh toán một phần/toàn phần. |
| S04-T08 | IMPLEMENTED — NOT TESTED | Transaction, khóa nghĩa vụ và chặn request trùng/thanh toán vượt số dư. |
| S04-T09 | IMPLEMENTED — NOT TESTED | Tính số còn thiếu từ khoản phải thu và giao dịch còn hiệu lực. |
| S04-T10 | IMPLEMENTED — NOT TESTED | Trạng thái `UNPAID`, `PARTIALLY_PAID`, `PAID`. |
| S04-T11 | IMPLEMENTED — NOT TESTED | Tìm kiếm, lọc và phân trang công nợ. |
| S04-T12 | IMPLEMENTED — NOT TESTED | API lịch sử, tùy chọn lọc và chi tiết giao dịch. |
| S04-T13 | IMPLEMENTED — NOT TESTED | Giao diện lịch sử và chi tiết giao dịch. |
| S04-T14 | IMPLEMENTED — NOT TESTED | Lọc lịch sử theo thời gian, hộ, khoản thu; sắp xếp/phân trang. |
| S04-T15 | IMPLEMENTED — NOT TESTED | Điều chỉnh/hủy giao dịch mà không xóa cứng. |
| S04-T16 | IMPLEMENTED — NOT TESTED | Cập nhật số dư/công nợ trong transaction; loại giao dịch hủy khỏi tổng. |
| S04-T17 | IMPLEMENTED — NOT TESTED | Audit điều chỉnh/hủy gồm actor, lý do, thời gian và before/after. |
| S04-T18 | IMPLEMENTED — NOT TESTED | Mẫu biên nhận BlueMoon, tách biệt với thông báo thu phí Sprint 03. |
| S04-T19 | IMPLEMENTED — NOT TESTED | Xem trước và in bằng trình duyệt, CSS tối ưu nội dung in; giao dịch hủy không thể in như biên nhận hợp lệ. |
| S04-T20 | **PENDING** | Kiểm thử do người phụ trách triển khai riêng sau nghiệm thu code Sprint 04; chưa viết/chạy trong Phase 05. |

Tổng hợp: **18 task IMPLEMENTED — NOT TESTED**, **1 task PARTIAL — IMPLEMENTED — NOT TESTED (S04-T05)** và **S04-T20 PENDING**. Không task nào được đánh dấu đã nghiệm thu hoặc vượt qua kiểm thử.

## 2. Chức năng bàn giao

- Danh sách khoản phải thu bắt buộc, lọc công nợ và ghi nhận thanh toán từng phần/toàn phần.
- Lịch sử giao dịch, chi tiết, lọc theo ngày/hộ/khoản thu, phân trang và sắp xếp.
- Điều chỉnh/hủy giao dịch, lưu audit trail và cập nhật công nợ; không xóa giao dịch tài chính.
- Xem trước/in biên nhận sử dụng đúng giao dịch trong lịch sử. Nội dung gồm mã giao dịch, hộ/chủ hộ/căn hộ, khoản thu/kỳ, số tiền hiệu lực, thời gian và người ghi nhận.
- Giao dịch `ACTIVE` thể hiện số tiền hiện hành; `ADJUSTED` thể hiện số tiền hiệu lực và số tiền ghi nhận ban đầu. `CANCELLED` ghi rõ đã hủy, số tiền hiệu lực bằng 0, không xác nhận đã thanh toán và bị chặn in.
- Biên nhận thanh toán khác với thông báo thu phí Sprint 03: một bên xác nhận trạng thái giao dịch đã ghi nhận, bên kia thông báo nghĩa vụ/khoản phải nộp.

## 3. Database và API

### Migration

- **V16 — `payments`:** bảng giao dịch, số tiền `DECIMAL(19,2)`, khóa ngoại RESTRICT, idempotency key theo người ghi nhận và chỉ mục theo nghĩa vụ/thời gian.
- **V17 — `payment_adjustments`:** trạng thái và số tiền gốc trên `payments`; bảng audit điều chỉnh/hủy với lý do, actor, thời gian, số tiền/trạng thái và JSON before/after.
- Phase 05 không thêm migration. Chưa áp dụng hoặc xác minh V16/V17 trên MySQL trong lượt bàn giao này.

### API được rà soát

- `GET /api/payments/receivables`, `GET /api/payments/receivables/options`
- `POST /api/payments`
- `GET /api/payments/history`, `GET /api/payments/history/options`, `GET /api/payments/history/{id}`
- `PATCH /api/payments/history/{id}`, `POST /api/payments/history/{id}/cancel`
- Không thêm API riêng cho biên nhận; sử dụng dữ liệu chi tiết giao dịch từ `GET /api/payments/history/{id}`.
- Backend giới hạn `/api/payments/**` cho session `ADMIN`/`MANAGER`; các thao tác thay đổi đi qua CSRF hiện có.

## 4. Rà soát tích hợp tĩnh

- **Database:** V16/V17 theo sau V15; bảng thanh toán tham chiếu `household_fees`/`users`, không xóa cascade. V17 cho phép amount bằng 0 chỉ khi status `CANCELLED`; service loại trạng thái này khỏi tổng thanh toán/công nợ.
- **Backend:** payment package hiện dùng `JdbcTemplate` trong Controller/Service và các DTO `record`, không có JPA Entity/Repository riêng. Controller xác thực query params; service lấy actor từ session, dùng `BigDecimal`, transaction và khóa hàng. Các exception payment được chuyển thành lỗi HTTP.
- **Frontend/API:** client dùng chung request/CSRF; PaymentPage nối các API thu phí, lịch sử và điều chỉnh. Receipt dùng dữ liệu chi tiết lịch sử, không gửi số tiền/hộ/người ghi nhận do client tự tạo.
- Trước khi mở xem trước và ngay trước khi in, frontend tải lại chi tiết giao dịch để dùng số tiền/trạng thái hiện tại; nếu trạng thái mới là `CANCELLED`, nút in bị chặn. CSS in chỉ áp dụng bố cục biên nhận, không đặt khổ giấy chung cho thông báo Sprint 03.
- **Điều hướng/phân quyền:** màn hình payment được gắn ở điều hướng ADMIN/MANAGER theo mô hình page-state đang dùng; backend có rule độc lập bảo vệ `/api/payments/**`.
- **Luồng nghiệp vụ:** nghĩa vụ bắt buộc là nguồn khoản phải thu; thanh toán và điều chỉnh/hủy cập nhật tổng hiệu lực. Khoản tự nguyện không thành công nợ. Biên nhận dùng trạng thái giao dịch hiện tại và không cho in giao dịch đã hủy.
- **Migration/API/Frontend integration:** không thấy yêu cầu migration hoặc endpoint riêng cho biên nhận; receipt phụ thuộc API history và migration V16/V17 cùng các khoản phải thu Sprint 03.
- **Dependency giữa phase:** V16/payment core (Phase 01) → danh sách phải thu và ghi nhận (Phase 02) → lịch sử/chi tiết (Phase 03) → trạng thái điều chỉnh/hủy và audit V17 (Phase 04) → receipt dùng lại chi tiết hiện hành (Phase 05). Không thực hiện S04-T20.

## 5. Tồn đọng và phụ thuộc

1. **S04-T05 chưa đầy đủ:** đóng góp tự nguyện vẫn chưa được hỗ trợ vì Sprint 03 không tạo nghĩa vụ `household_fees` cho khoản này. Cần thống nhất dependency và nguồn dữ liệu riêng; Phase 05 không đổi nghiệp vụ Sprint 03.
2. **Migration:** cần nghiệm thu nâng cấp database từ schema V15 và kiểm tra ràng buộc/tính toàn vẹn trên MySQL phù hợp trước khi sử dụng.
3. **UI/print:** cần kiểm tra trực quan trên trình duyệt, máy in/PDF, thiết lập giấy, ngắt trang và dữ liệu dài/tiếng Việt. Đặc biệt xác nhận trạng thái CANCELLED không thể in và ADJUSTED in đúng số tiền hiệu lực.
4. **Tích hợp:** cần người phụ trách review chuỗi khoản thu → công nợ → thanh toán → lịch sử → điều chỉnh/hủy → biên nhận, RBAC/CSRF, idempotency, cạnh tranh giao dịch và đối chiếu số liệu.
5. Tìm kiếm GitHub Issue cho Sprint 04/S04 không thấy kết quả phù hợp; không tạo/cập nhật Issue. Không xác minh được GitHub Project riêng tư.

## 6. Nghiệm thu và kiểm thử tiếp theo

- Người phụ trách nghiệm thu code Sprint 04 trước khi bắt đầu S04-T20.
- Giữ **S04-T20 PENDING**; các trường hợp kiểm thử dự kiến: số tiền âm/0, vượt nghĩa vụ, thanh toán nhiều lần, request trùng, ghi nhận đồng thời, hủy/điều chỉnh và đối chiếu công nợ.
- Bổ sung kiểm tra biên nhận cho ACTIVE/ADJUSTED/CANCELLED, dữ liệu in, thời gian Việt Nam, trang in và quyền truy cập.
- Kiểm tra Flyway trên MySQL từ V15 và kiểm tra tương thích database sạch/nâng cấp.
- **Trong lượt này:** không viết/chạy unit, integration, E2E hoặc regression test. Frontend lint/build PASS. Lệnh backend compile PASS nhưng Maven báo không có source cần biên dịch lại. Chưa xác minh runtime, MySQL hay trình duyệt. Không commit, push hoặc merge.

## 7. Danh sách file thuộc thay đổi Sprint 04 trong worktree

### Backend

- `backend/src/main/java/vn/bluemoon/account/AccountSecurity.java`
- Các DTO/service/controller/error trong `backend/src/main/java/vn/bluemoon/payment/`: `PaymentAdjustmentRequest.java`, `PaymentAdjustmentView.java`, `PaymentCancellationRequest.java`, `PaymentController.java`, `PaymentErrors.java`, `PaymentHistoryOptions.java`, `PaymentHistoryPage.java`, `PaymentHistoryService.java`, `PaymentHistoryView.java`, `PaymentRequest.java`, `PaymentService.java`, `PaymentView.java`, `ReceivableFilterOptions.java`, `ReceivablePage.java`, `ReceivableService.java`, `ReceivableView.java`
- `backend/src/main/resources/db/migration/V16__payments.sql`
- `backend/src/main/resources/db/migration/V17__payment_adjustments.sql`

### Frontend

- `frontend/src/App.tsx`
- `frontend/src/payments/paymentApi.ts`
- `frontend/src/payments/PaymentPage.tsx`
- `frontend/src/payments/payments.css`

### Tài liệu

- `CHANGELOG.md`
- `docs/DECISIONS.md`
- `docs/STATE.md`
- `docs/api/Sprint_04_Payment_API.md`
- `docs/planning/erd_v1.0.md` (thay đổi đã có trong worktree từ các phase trước; cần review cùng ERD)
- `docs/planning/sprints/Sprint_04_Backlog.md`
- `docs/planning/sprints/Sprint_04_Phase_05_Report.md`
