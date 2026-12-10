# API Dashboard — Sprint 05 Phase 04

**Trạng thái:** IMPLEMENTED — NOT TESTED  
**Phạm vi:** S05-T01, S05-T02, S05-T03.

## Endpoint

`GET /api/statistics/dashboard?from=2026-01-01&to=2026-12-31&groupBy=MONTH`

- Yêu cầu session đang hoạt động và vai trò `ADMIN` hoặc `MANAGER`, theo bảo vệ `/api/statistics/**`.
- Endpoint chỉ được đăng ký khi `bluemoon.apartments.api-enabled=true`; cần dữ liệu cư dân và các service thống kê tương ứng.
- `from` và `to` bắt buộc, theo `YYYY-MM-DD`, tính inclusive; ngày bắt đầu không được sau ngày kết thúc.
- `groupBy` tùy chọn, nhận `DAY`, `MONTH` hoặc `YEAR`; mặc định `MONTH`.
- Tham số không biết, lặp, thiếu hoặc không hợp lệ trả HTTP 400. Lỗi xác thực/quyền theo cơ chế session hiện hành trả 401/403.

## Response

Response gồm:

- `financial`: `amountDue`, `amountCollected`, `amountOutstanding` dạng chuỗi thập phân chính xác.
- `paymentStatus`: số `obligations`, `paid`, `partiallyPaid`, `unpaid`; số đếm là lượt nghĩa vụ hộ-khoản thu, không phải số hộ duy nhất.
- `collectionTrend`: các bucket có dữ liệu, gồm `bucket`, `amountDue`, `obligations`, `amountCollected`, `payments`.
- `residents`: báo cáo tổng hợp dân cư gồm số hộ/cư dân, phân bố giới tính/độ tuổi, tình hình tạm trú/tạm vắng và biến động.

API chỉ trả chỉ số tổng hợp, không trả dữ liệu định danh cư dân.

## Nguồn và phạm vi tính

- Tài chính và trạng thái thanh toán được lấy trực tiếp từ `FeeStatisticsService` với cùng phạm vi tất cả khoản bắt buộc đã phát hành như `GET /api/statistics/fees?mandatory=true`. Cách tính phải thu, đã thu, còn thiếu và trạng thái nghĩa vụ do service thống kê hiện hữu quyết định; không lặp logic tài chính trên Dashboard.
- Khoản thu tự nguyện không được tính vào nghĩa vụ, tiền đã thu hoặc công nợ.
- Xu hướng dùng `TimeStatisticsService` với cùng `from`, `to`, `groupBy`: nghĩa vụ theo `collection_periods.period_month`; tiền thực thu theo ngày `payments.recorded_at`. Giao dịch hủy bị loại, giao dịch điều chỉnh dùng `payments.amount` hiệu lực. Hai chuỗi được tổng hợp độc lập, không biểu thị công nợ lịch sử.
- Dân cư dùng `ResidentStatisticsService`: quy mô, giới tính, độ tuổi và tình trạng cư trú là ảnh chụp hiện tại; khoảng ngày chỉ lọc `resident_changes.effective_on`.
- KPI tài chính là tổng hiện tại của toàn bộ khoản bắt buộc đã phát hành, không bị lọc bởi khoảng ngày của biểu đồ. Như vậy KPI cùng phạm vi với trang thống kê khoản thu; bộ lọc Dashboard áp dụng cho xu hướng và biến động dân cư.

Không thêm migration hoặc dependency.
