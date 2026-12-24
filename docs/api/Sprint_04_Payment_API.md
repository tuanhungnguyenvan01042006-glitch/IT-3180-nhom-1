# API thanh toán Sprint 04

## Tách phí gửi xe — 2026-12-24

Các endpoint công nợ, tùy chọn bộ lọc và lịch sử nhận `feeCategory=PARKING` cho PARKING_V2. `UTILITY` nay chỉ điện/nước/Internet; `STANDARD` loại cả bốn loại. Bỏ category giữ tra cứu chung. Nghiệp vụ thanh toán/hủy giao dịch giữ nguyên; khoản xe cũ vẫn cùng ID. [Vòng đời khoản thu xe](Parking_Billing_API.md).

## Cập nhật bộ lọc công nợ — 2026-12-24

- `GET /api/payments/receivables` nhận thêm `status=OUTSTANDING`: tổng thanh toán hiệu lực nhỏ hơn nghĩa vụ, gồm hộ chưa đóng và đóng một phần. Hoạt động cùng scope, bộ lọc và phân trang hiện hữu; không thay đổi trạng thái của từng dòng.
- Các phần tử `collectionPeriods` trong `/api/payments/receivables/options` bổ sung `feeName`, `feeTypeName` bên cạnh `id`, `periodMonth`. UI hiển thị tên khoản thu · loại phí · tháng, tránh lựa chọn cùng nhãn tháng nhưng khác đợt.
- Khi chọn một đợt trên UI và trạng thái đang trống, mặc định sang OUTSTANDING. Dòng tổng hợp cộng incompleteCount của ACTIVE/OVERDUE và chỉ hiện số khi cả hai truy vấn thành công; đây là số hộ còn nợ sau khi áp dụng bộ lọc.

> Sau tích hợp vào `sprint03` ngày 2026-12-11: migration thanh toán là V17, điều chỉnh V18, nguồn đóng góp V19; V16 giữ phân loại đóng góp của Sprint 03. Số phiên bản cũ trong tài liệu/báo cáo trước tích hợp là lịch sử nhánh.

## Cập nhật danh sách theo hạn đóng — 2026-12-11

- Cập nhật 2026-12-12: response `/api/payments/receivables` thêm `incompleteCount` (số nguyên), đếm nghĩa vụ có tổng tiền hiệu lực < số phải đóng, gồm UNPAID và PARTIALLY_PAID. Áp dụng cùng scope/tất cả bộ lọc, tổng hợp trước phân trang trong cùng truy vấn với totalElements; PAID hoặc kết quả rỗng trả 0. UI gửi size=5 cho cả hai bảng; mặc định size của API vẫn là 20 để giữ tương thích.

- `GET /api/payments/receivables` nhận thêm `scope=ACTIVE|OVERDUE|ALL`, mặc định ACTIVE. ACTIVE: đã phát hành và `due_date >= hôm nay`. OVERDUE: đã phát hành, `due_date < hôm nay` và còn thiếu tiền. ALL: mọi nghĩa vụ bắt buộc đã phát hành, phục vụ tra cứu tương thích; không giới hạn kỳ tháng. Ngày hiện tại theo Asia/Ho_Chi_Minh; ngày thiếu hạn không thuộc ACTIVE/OVERDUE.
- Sắp xếp trước phân trang: UNPAID → PARTIALLY_PAID → PAID, rồi hạn đóng, mã hộ, ID nghĩa vụ. COUNT dùng cùng điều kiện lọc. Khoản đã trả đủ không nằm trong OVERDUE.
- `GET /api/payments/history` và `/history/options` nhận thêm `source=MANDATORY` để loại nguồn đóng góp tự nguyện ngay tại truy vấn; bỏ tham số giữ khả năng tra cứu chung như trước. Trang Thu phí bắt buộc và công nợ luôn gửi nguồn này.

## Danh sách phải thu — Phase 02

`GET /api/payments/receivables` trả danh sách nghĩa vụ bắt buộc từ `household_fees`, ghép với `fees`, `fee_types`, `collection_periods`, hộ/căn hộ và tổng giao dịch trong `payments`. Khoản tự nguyện luôn bị loại khỏi danh sách và công nợ.

- Quyền: session đang hoạt động với vai trò `ADMIN` hoặc `MANAGER`.
- Query tùy chọn: `page` (mặc định `0`), `size` (mặc định `20`, từ 1 đến 100), `search` (mã hộ, chủ hộ, căn hộ, khoản thu hoặc loại phí; tối đa 120 ký tự), `householdId`, `collectionPeriodId`, `status`.
- `status`: `UNPAID`, `PARTIALLY_PAID` hoặc `PAID`. Bỏ trống để lấy mọi trạng thái.
- Response có `items`, `page`, `size`, `totalElements`, `totalPages`. Mỗi dòng gồm ID nghĩa vụ/hộ/khoản thu/đợt thu, mã hộ, chủ hộ, căn hộ, tháng thu, hạn đóng, số tiền phải đóng, đã đóng, còn thiếu và trạng thái. ID và số tiền là chuỗi; ngày theo ISO `yyyy-MM-dd`.
- `GET /api/payments/receivables/options` trả các hộ và đợt thu hiện có nghĩa vụ bắt buộc để tạo lựa chọn bộ lọc. Không bao gồm đợt đóng góp tự nguyện.
- Tham số không hợp lệ trả `400`. Kết quả không có dữ liệu trả trang rỗng, không dùng dữ liệu giả.

Ví dụ:

```http
GET /api/payments/receivables?page=0&size=20&collectionPeriodId=12&status=PARTIALLY_PAID
```

```json
{
  "items": [{
    "householdFeeId": "123",
    "householdId": "8",
    "householdCode": "H0008",
    "headName": "Nguyễn Văn A",
    "apartmentNumber": "A-08",
    "feeId": "30",
    "feeName": "Phí quản lý tháng 12",
    "feeTypeName": "Phí quản lý",
    "collectionPeriodId": "12",
    "periodMonth": "2026-12-01",
    "dueDate": "2026-12-31",
    "amountDue": "500000.00",
    "paidAmount": "200000.00",
    "remainingAmount": "300000.00",
    "status": "PARTIALLY_PAID"
  }],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

## Ghi nhận thanh toán

`POST /api/payments` ghi nhận một lần nộp tiền cho nghĩa vụ đã phát hành trong `household_fees`.

- Quyền: session đang hoạt động với vai trò `ADMIN` hoặc `MANAGER`; request POST phải gửi CSRF token theo cơ chế API tài khoản.
- Header `Idempotency-Key`: UUID bắt buộc. Key được định danh theo actor; gửi lại cùng key và cùng nội dung trả về giao dịch đã ghi, còn dùng lại key với nội dung khác trả `409`.
- Body:

```json
{
  "householdFeeId": "123",
  "amount": "500000.00"
}
```

`householdFeeId` là ID của nghĩa vụ trong `household_fees`; `amount` là số thập phân chính xác, lớn hơn 0 và tối đa hai chữ số thập phân. Không gửi actor, hộ, loại phí, đơn giá hoặc số tiền phải thu từ client.

Thành công trả `201` gồm ID giao dịch, số tiền vừa nộp, thời điểm UTC, tổng phải thu, tổng đã nộp, còn thiếu và trạng thái. Các số tiền và ID trong response là chuỗi. Trạng thái là `UNPAID`, `PARTIALLY_PAID` hoặc `PAID`; đối với khoản bắt buộc, giao dịch vượt số tiền còn thiếu bị từ chối với `409`.

Các lỗi dữ liệu đầu vào trả `400`, nghĩa vụ không tồn tại trả `404`, tranh chấp hoặc thanh toán vượt mức trả `409`; lỗi không trả chi tiết SQL. Migration V16 tạo `payments`, ràng buộc số tiền dương, khóa ngoại không cascade, index theo nghĩa vụ và unique `(recorded_by, idempotency_key)`. Actor lấy từ session đã xác thực ở server.

## Phạm vi và giới hạn

Payment Service khóa hàng nghĩa vụ bằng `SELECT ... FOR UPDATE`, rồi tính tổng thanh toán trong transaction `READ_COMMITTED`; các yêu cầu cùng nghĩa vụ được tuần tự hóa trước khi kiểm tra phần còn thiếu. Service dựa trên số tiền snapshot tại `household_fees`, không tính lại diện tích hay đơn giá và không phụ thuộc mã loại phí.

**Đóng góp tự nguyện chưa thể ghi nhận ở Phase 01:** Sprint 03 hiện không tạo hàng `household_fees` cho khoản tự nguyện và từ chối xem trước/phát hành khoản tự nguyện. Không có nguồn nghĩa vụ/đóng góp mà Payment Service được phép tham chiếu; vì vậy API chỉ ghi nhận khoản bắt buộc đã phát hành. Không thay đổi nghiệp vụ Sprint 03. Cần thống nhất và triển khai riêng điểm mở rộng đóng góp trước khi mở hỗ trợ này.

Phase 01 không bao gồm danh sách phải thu, lịch sử thanh toán, điều chỉnh/hủy giao dịch, biên nhận hoặc giao diện.

**Phase 01:** IMPLEMENTED — NOT TESTED cho phần đã triển khai; không chạy test theo yêu cầu.
**Phase 02:** API danh sách phải thu và giao diện quản lý/ghi nhận thanh toán — IMPLEMENTED — NOT TESTED; không viết hoặc chạy test theo yêu cầu.

## Lịch sử thanh toán — Phase 03

`GET /api/payments/history` trả danh sách giao dịch thanh toán có phân trang.

- Quyền: session đang hoạt động với vai trò `ADMIN` hoặc `MANAGER`.
- Query tùy chọn: `page` mặc định `0`, `size` mặc định `20` từ 1 đến 100, `fromDate`, `toDate`, `householdId`, `feeId` và `sort`.
- Ngày theo ISO `yyyy-MM-dd`; khoảng thời gian bao gồm `fromDate` và hết ngày `toDate`.
- `sort` mặc định `recordedAt,desc`; cho phép `recordedAt,asc|desc`, `amount,asc|desc` và `id,asc|desc`.
- `householdId`/`feeId` phải là định danh dương, tham số lặp hoặc không hợp lệ bị trả `400`.
- Response có `items`, `page`, `size`, `totalElements`, `totalPages`. Mỗi giao dịch gồm mã giao dịch, mã nghĩa vụ/hộ/khoản thu, mã hộ, chủ hộ, căn hộ, tên khoản thu/loại phí, đợt thu, số tiền, thời gian ghi nhận, mã và tên người ghi nhận.
- `GET /api/payments/history/options` trả danh sách hộ và khoản thu đã có ít nhất một giao dịch để tạo bộ lọc.
- `GET /api/payments/history/{id}` trả chi tiết một giao dịch.
- Giao dịch không tồn tại trả `404`; không trả dữ liệu cá nhân hoặc tài chính ngoài quyền `ADMIN`/`MANAGER`.

Ví dụ:

```http
GET /api/payments/history?page=0&size=20&fromDate=2026-12-01&toDate=2026-12-31&householdId=8&sort=recordedAt,desc
GET /api/payments/history/123
```

**Phase 03:** API lịch sử, chi tiết, bộ lọc theo ngày/hộ/khoản thu, phân trang và sắp xếp cùng giao diện lịch sử — IMPLEMENTED — NOT TESTED. Điều chỉnh/hủy và biên nhận được triển khai ở các phase sau.

## Điều chỉnh và hủy giao dịch — Phase 04

`PATCH /api/payments/history/{id}` điều chỉnh số tiền hiệu lực của một giao dịch thanh toán. `POST /api/payments/history/{id}/cancel` hủy giao dịch bằng cách chuyển trạng thái thành `CANCELLED` và loại dòng khỏi tổng thanh toán.

- Quyền: session đang hoạt động với vai trò `ADMIN` hoặc `MANAGER`; request thay đổi dữ liệu gửi CSRF token theo cơ chế API tài khoản.
- Bắt buộc `reason`, tối đa 500 ký tự, gồm lý do điều chỉnh hoặc hủy.
- Điều chỉnh gửi `amount` là số thập phân dương, tối đa hai chữ số thập phân.
- Giao dịch đã hủy không thể điều chỉnh lại hoặc hủy trùng.
- Điều chỉnh làm tổng thanh toán của nghĩa vụ không được vượt số tiền phải thu gốc trong `household_fees`.
- Không tính lại diện tích, đơn giá hoặc số tiền phải thu gốc; không phát sinh công nợ cho khoản tự nguyện.
- Giao dịch gốc không bị xóa; `original_amount` giữ số tiền ghi nhận ban đầu, `amount` là số tiền hiệu lực, `status` là `ACTIVE`, `ADJUSTED` hoặc `CANCELLED`.
- Migration V17 thêm trạng thái và audit table `payment_adjustments`, lưu action, lý do, người thực hiện, thời điểm và dữ liệu trước/sau dạng JSON.

Ví dụ điều chỉnh:

```http
PATCH /api/payments/history/123
Content-Type: application/json
```

```json
{
  "amount": "450000.00",
  "reason": "Điều chỉnh sai số tiền ghi nhận"
}
```

Ví dụ hủy:

```http
POST /api/payments/history/123/cancel
Content-Type: application/json
```

```json
{
  "reason": "Giao dịch ghi nhận nhầm"
}
```

Thành công trả trạng thái giao dịch, số tiền gốc/hiệu lực và công nợ sau điều chỉnh: tổng phải thu, đã nộp, còn thiếu và trạng thái. Dữ liệu thiếu lý do hoặc số tiền không hợp lệ trả `400`; giao dịch không tồn tại trả `404`; hủy trùng, điều chỉnh không hợp lệ hoặc tranh chấp khóa trả `409`.

**Phase 04:** API điều chỉnh/hủy, cập nhật công nợ transaction và audit log, cùng giao diện xác nhận nhập lý do trong chi tiết giao dịch — IMPLEMENTED — NOT TESTED. Không viết/chạy test theo yêu cầu, chưa xác minh MySQL hoặc trình duyệt.

## Biên nhận thanh toán — Phase 05

Biên nhận được xem trước từ giao dịch thực tế trong `GET /api/payments/history/{id}`; không có API hoặc migration riêng. Màn hình hiển thị mã giao dịch, hộ/chủ hộ/căn hộ, khoản thu và kỳ thu, số tiền hiệu lực, thời gian ghi nhận, người ghi nhận và trạng thái giao dịch. Thời gian UTC được trình bày theo múi giờ `Asia/Ho_Chi_Minh`.

- `ACTIVE`: hiển thị số tiền hiện hành.
- `ADJUSTED`: hiển thị số tiền hiệu lực cùng số tiền ghi nhận ban đầu và trạng thái đã điều chỉnh.
- `CANCELLED`: bản xem trước ghi rõ giao dịch đã hủy, số tiền hiệu lực bằng 0 và số tiền ban đầu để tra cứu lịch sử; không thể in, nội dung không xác nhận giao dịch hợp lệ.
- Mẫu biên nhận thanh toán được phân biệt với “Thông báo thu phí” Sprint 03: biên nhận là chứng từ cho giao dịch đã ghi nhận, còn thông báo là khoản phải nộp/đợt thu.

Nút in dùng hộp thoại in của trình duyệt và CSS `@media print` để chỉ in biên nhận, không thay đổi thiết lập giấy dùng chung của các màn hình khác. Dữ liệu lấy từ API lịch sử có phân quyền `ADMIN`/`MANAGER`; không dùng dữ liệu mẫu.

**Phase 05:** S04-T18/T19 — IMPLEMENTED — NOT TESTED. Không thêm API hay migration; không viết/chạy kiểm thử.
