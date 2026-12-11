# API thống kê khoản thu — Sprint 05 Phase 01

## Thống kê theo khoản thu

`GET /api/statistics/fees` trả tổng hợp từng khoản thu đã phát hành, số tiền phải thu/đã thu/còn thiếu và tình trạng hộ theo khoản bắt buộc.

- Quyền: session đang hoạt động với vai trò `ADMIN` hoặc `MANAGER`.
- Query tùy chọn:
  - `feeTypeId`: ID loại phí dương.
  - `collectionPeriodId`: ID kỳ thu dương.
  - `mandatory`: `true` hoặc `false`.
- Tham số lặp, không nhận biết hoặc giá trị không hợp lệ trả `400`.
- Chỉ khoản thu `published = TRUE` được đưa vào báo cáo; khoản nháp không được tính.
- Response có `items` và `totals`. ID và số tiền là chuỗi thập phân chính xác; ngày là ISO `yyyy-MM-dd`.
- `items` có một dòng cho mỗi khoản thu, bao gồm loại phí, tính chất, kỳ thu, số tiền và số hộ theo trạng thái.
- `householdsPaid`, `householdsPartiallyPaid`, `householdsUnpaid` là số hộ tương ứng với **nghĩa vụ của khoản thu đó**. Các trường tổng hợp cùng tên trong `totals` là tổng lượt hộ-nghĩa-vụ trên các khoản đã lọc, không phải số hộ duy nhất giữa nhiều khoản.

Ví dụ:

```http
GET /api/statistics/fees?mandatory=true&collectionPeriodId=12
```

```json
{
  "items": [{
    "feeTypeId": "2",
    "feeTypeName": "Phí quản lý",
    "mandatory": true,
    "feeId": "30",
    "feeName": "Phí quản lý tháng 12",
    "collectionPeriodId": "12",
    "periodMonth": "2026-12-01",
    "startsOn": null,
    "endsOn": null,
    "amountDue": "500000.00",
    "amountCollected": "200000.00",
    "amountOutstanding": "300000.00",
    "householdObligations": 1,
    "householdsPaid": 0,
    "householdsPartiallyPaid": 1,
    "householdsUnpaid": 0,
    "collectionTrackingStatus": "TRACKED"
  }],
  "totals": {
    "amountDue": "500000.00",
    "amountCollected": "200000.00",
    "amountOutstanding": "300000.00",
    "householdObligations": 1,
    "householdsPaid": 0,
    "householdsPartiallyPaid": 1,
    "householdsUnpaid": 0,
    "voluntaryFeesNotTracked": 0
  }
}
```

## Tùy chọn bộ lọc

`GET /api/statistics/fees/options` trả các loại phí và kỳ thu đang được dùng bởi khoản thu đã phát hành. Danh sách lấy động từ database, không cố định mã/tên loại phí. Kỳ tháng dùng `periodMonth`; đợt tự nguyện dùng `startsOn`/`endsOn`.

## Quy tắc tổng hợp và giới hạn

- Dữ liệu phải thu lấy từ `household_fees.amount`; giao dịch hợp lệ được nhóm theo `household_fee_id` trong database, cộng `payments.amount` với `status <> 'CANCELLED'`. `amount` là giá trị hiệu lực sau điều chỉnh Sprint 04; không cộng `original_amount`.
- Số còn thiếu mỗi nghĩa vụ là `GREATEST(amount - paid_amount, 0)`. Đóng đủ khi đã thu ít nhất bằng nghĩa vụ; đóng một phần khi lớn hơn 0 nhưng chưa đủ; chưa đóng khi bằng 0. Phép tính tiền dùng `DECIMAL` trong MySQL và `BigDecimal` phía backend.
- `household_fees` chỉ nối cho loại bắt buộc. Loại tự nguyện có `amountDue`/`amountOutstanding` bằng `0.00`, tiền đã thu lấy từ nguồn tự nguyện V18, `householdsPaid` đếm hộ distinct đã góp và `collectionTrackingStatus=TRACKED`. Không có nghĩa vụ hoặc trạng thái chưa đóng/đóng thiếu cho hộ chưa góp.
- Nguồn đóng góp và quy tắc ghi nhận/điều chỉnh/hủy: [tích hợp đóng góp Sprint 05](Sprint_05_Contribution_Integration_API.md).
- `totals.amountCollected` cộng mọi khoản trong bộ lọc; các tổng nghĩa vụ/công nợ chỉ cộng khoản bắt buộc. Trường tương thích `voluntaryFeesNotTracked` hiện bằng 0.
