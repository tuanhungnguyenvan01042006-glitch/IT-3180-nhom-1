# API thống kê theo hộ và thời gian — Sprint 05 Phase 02

## Quyền truy cập

Các endpoint yêu cầu session đang hoạt động và vai trò `ADMIN` hoặc `MANAGER`, theo bảo vệ `/api/statistics/**`.

## Thống kê theo hộ

### Tùy chọn bộ lọc

`GET /api/statistics/households/options` trả danh sách hộ gia đình (mã hộ và số căn hộ) cùng các khoản thu đã phát hành để chọn lọc. Danh sách khoản thu có cả khoản bắt buộc và tự nguyện.

### Chi tiết hộ và lịch sử giao dịch

`GET /api/statistics/households?householdId=12&feeId=30`

- `householdId` bắt buộc; `feeId` tùy chọn. ID phải là số nguyên dương. Tham số lạ/lặp, ID lỗi hoặc thiếu hộ trả `400`; hộ không tồn tại trả `404`.
- Chỉ trả nghĩa vụ `household_fees` của khoản bắt buộc đã phát hành. Mỗi dòng gồm số phải đóng, đã đóng, còn thiếu, tình trạng và các giao dịch liên quan.
- `payments` trong mỗi dòng là lịch sử các giao dịch đã ghi nhận, gồm trạng thái `ACTIVE`, `ADJUSTED` hoặc `CANCELLED`. `amount` là giá trị hiệu lực hiện tại; giao dịch `CANCELLED` vẫn được hiện trong lịch sử nhưng không cộng vào `amountCollected`.
- Tình trạng nghĩa vụ: `PAID`, `PARTIALLY_PAID` hoặc `UNPAID`. Tiền còn thiếu không nhỏ hơn 0. ID và tiền trả về dạng chuỗi để giữ chính xác số thập phân.
- V18 bổ sung `contributions` và `contributionTotal` theo hộ/bộ lọc khoản thu, giữ riêng với tổng nghĩa vụ. Lịch sử giữ cả giao dịch hủy, tổng chỉ cộng giao dịch hiệu lực. `voluntaryFeesNotTracked` giữ tương thích với giá trị 0. Xem [contract đóng góp](Sprint_05_Contribution_Integration_API.md).
- Không có nghĩa vụ phù hợp trả `items: []` và các tổng bằng `0.00`; lịch sử tài chính không bị thay đổi.

Ví dụ response:

```json
{
  "household": {
    "id": "12",
    "code": "H0012",
    "apartmentNumber": "1203"
  },
  "items": [{
    "householdFeeId": "61",
    "feeId": "30",
    "feeName": "Phí quản lý tháng 12",
    "feeTypeName": "Phí quản lý",
    "periodLabel": "12/2026",
    "amountDue": "500000.00",
    "amountCollected": "200000.00",
    "amountOutstanding": "300000.00",
    "paymentStatus": "PARTIALLY_PAID",
    "payments": [{
      "id": "84",
      "amount": "200000.00",
      "recordedAt": "2026-12-10T09:30:00Z",
      "status": "ACTIVE"
    }]
  }],
  "totals": {
    "amountDue": "500000.00",
    "amountCollected": "200000.00",
    "amountOutstanding": "300000.00",
    "obligations": 1,
    "paid": 0,
    "partiallyPaid": 1,
    "unpaid": 0
  },
  "voluntaryFeesNotTracked": 0,
  "contributions": [],
  "contributionTotal": "0.00"
}
```

## Thống kê theo thời gian

`GET /api/statistics/time?from=2026-01-01&to=2026-12-31&groupBy=MONTH`

- `from` và `to` bắt buộc theo ISO `yyyy-MM-dd`, hai đầu khoảng đều được tính. `from > to`, ngày lỗi, tham số không biết/lặp hoặc `groupBy` không hợp lệ trả `400`.
- `groupBy` nhận `DAY`, `MONTH` hoặc `YEAR`; mặc định là `MONTH`. Bộ lọc giao diện cho phép chọn ngày, tháng, năm hoặc khoảng tùy chọn và cách nhóm.
- `amountDue`/`obligations` lấy nghĩa vụ của khoản bắt buộc đã phát hành, xếp theo `collection_periods.period_month` — tháng nghĩa vụ phát sinh.
- `amountCollected`/`payments` lấy giao dịch của khoản bắt buộc đã phát hành, xếp theo ngày Việt Nam (UTC+7) từ `payments.recorded_at` lưu UTC, gồm hai đầu khoảng ngày. Giao dịch hủy bị loại; giao dịch điều chỉnh dùng `payments.amount` hiệu lực hiện tại. Mỗi row giao dịch được cộng một lần.
- Hai chuỗi thời gian được tổng hợp độc lập trên cùng các mốc; do đó khoản thu và thanh toán trong cùng bucket không nhất thiết thuộc cùng nghĩa vụ. API không tính công nợ lịch sử hoặc số dư còn thiếu tại ngày quá khứ.
- Chỉ bucket có dữ liệu được trả về. Khi không có dữ liệu, `points` rỗng và tổng tiền/số lượng bằng 0.

Ví dụ:

```json
{
  "from": "2026-01-01",
  "to": "2026-12-31",
  "groupBy": "MONTH",
  "points": [{
    "bucket": "2026-12-01",
    "amountDue": "500000.00",
    "obligations": 1,
    "amountCollected": "200000.00",
    "payments": 1
  }],
  "totals": {
    "amountDue": "500000.00",
    "obligations": 1,
    "amountCollected": "200000.00",
    "payments": 1
  }
}
```

## Cập nhật 2026-12-12: bộ lọc thống kê thời gian

`GET /api/statistics/time` nhận thêm `mandatory=true|false`, `feeTypeId`, `collectionPeriodId`, `householdId` (các ID số nguyên dương). Khi bỏ `mandatory` mặc định vẫn là `true` để tương thích. Bắt buộc: nghĩa vụ theo tháng kỳ thu, giao dịch theo ngày ghi nhận Việt Nam. Tự nguyện: chỉ có giao dịch, không có nghĩa vụ/công nợ. Các bộ lọc áp dụng trước tổng hợp; giao dịch hủy bị loại. Phí, kỳ và hộ không khớp cho kết quả rỗng. Không thay báo cáo dashboard cũ.
