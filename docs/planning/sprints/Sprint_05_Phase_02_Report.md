# Sprint 05 — Phase 02 — Thống kê theo hộ và thời gian

**Trạng thái:** IMPLEMENTED — NOT TESTED  
**Phạm vi:** S05-T07, S05-T08, S05-T09, S05-T10, S05-T11. Không viết/chạy test; không commit, push hoặc merge.

## Tiến độ task

- **S05-T07 — API thống kê từng hộ:** triển khai `GET /api/statistics/households` và `/options`; tra cứu hộ bắt buộc, lọc tùy chọn theo khoản thu. Tổng hợp nghĩa vụ bắt buộc đã phát hành từ `household_fees`.
- **S05-T08 — Lịch sử đóng góp:** trả danh sách giao dịch theo từng nghĩa vụ của hộ, giữ trạng thái `ACTIVE`/`ADJUSTED`/`CANCELLED`; tổng đã đóng dùng giá trị hiện tại và loại giao dịch hủy. **Giới hạn dữ liệu:** chưa thể tổng hợp khoản đóng góp tự nguyện theo hộ hoặc khoản thu vì Sprint 03 không tạo nghĩa vụ cho khoản này và `payments` chỉ tham chiếu `household_fees`. API/UI nêu rõ chưa theo dõi; không suy diễn số tiền, số hộ hoặc công nợ.
- **S05-T09 — Giao diện chi tiết:** có bộ lọc hộ/khoản thu, số phải đóng/đã đóng/còn thiếu, trạng thái từng nghĩa vụ và lịch sử giao dịch của hộ.
- **S05-T10 — API theo thời gian:** triển khai `GET /api/statistics/time`, lọc ngày bắt đầu/kết thúc và nhóm `DAY`/`MONTH`/`YEAR`; kiểm tra ngày, thứ tự khoảng và tham số.
- **S05-T11 — Bộ lọc và biểu đồ:** hỗ trợ chọn ngày, tháng, năm hoặc khoảng tùy chọn; biểu đồ cột so sánh nghĩa vụ theo kỳ thu và thanh toán theo ngày ghi nhận, kèm bảng số liệu.

## API và quy tắc thống kê

- Các endpoint được bảo vệ chung dưới `/api/statistics/**`, chỉ `ADMIN`/`MANAGER`.
- Số tiền dùng `DECIMAL` trong MySQL và `BigDecimal` phía backend. Giao dịch hủy không được cộng; giao dịch điều chỉnh dùng `payments.amount` hiệu lực hiện tại, không cộng `original_amount`.
- Nghĩa vụ thời gian được nhóm theo `collection_periods.period_month`; tiền thực nhận được nhóm riêng theo `DATE(payments.recorded_at)`. Chỉ khoản bắt buộc đã phát hành được tính. Dùng truy vấn tổng hợp độc lập nên không nhân bản giao dịch khi nối dữ liệu; không tính số dư lịch sử vì dữ liệu hiện tại không đủ xác định chính xác.
- API contract, request, response, lỗi và giới hạn nguồn dữ liệu tại [API thống kê theo hộ và thời gian](../../api/Sprint_05_Household_Time_Statistics_API.md). Phase 01 vẫn được giữ tại [API thống kê khoản thu](../../api/Sprint_05_Fee_Statistics_API.md).

## Files

**Tạo mới**

- `backend/src/main/java/vn/bluemoon/reporting/HouseholdStatisticsController.java`
- `backend/src/main/java/vn/bluemoon/reporting/HouseholdStatisticsRepository.java`
- `backend/src/main/java/vn/bluemoon/reporting/HouseholdStatisticsService.java`
- `backend/src/main/java/vn/bluemoon/reporting/HouseholdStatisticsItem.java`
- `backend/src/main/java/vn/bluemoon/reporting/HouseholdStatisticsOptions.java`
- `backend/src/main/java/vn/bluemoon/reporting/HouseholdStatisticsReport.java`
- `backend/src/main/java/vn/bluemoon/reporting/TimeStatisticsController.java`
- `backend/src/main/java/vn/bluemoon/reporting/TimeStatisticsRepository.java`
- `backend/src/main/java/vn/bluemoon/reporting/TimeStatisticsService.java`
- `backend/src/main/java/vn/bluemoon/reporting/TimeStatisticsGroupBy.java`
- `backend/src/main/java/vn/bluemoon/reporting/TimeStatisticsPoint.java`
- `backend/src/main/java/vn/bluemoon/reporting/TimeStatisticsReport.java`
- `frontend/src/statistics/householdStatisticsApi.ts`
- `frontend/src/statistics/HouseholdStatisticsPage.tsx`
- `frontend/src/statistics/householdStatistics.css`
- `frontend/src/statistics/timeStatisticsApi.ts`
- `frontend/src/statistics/TimeStatisticsPage.tsx`
- `frontend/src/statistics/timeStatistics.css`
- `docs/api/Sprint_05_Household_Time_Statistics_API.md`
- `docs/planning/sprints/Sprint_05_Phase_02_Report.md`

**Chỉnh sửa**

- `frontend/src/App.tsx` — thêm hai màn hình thống kê vào điều hướng và phân quyền sẵn có.
- `docs/planning/sprints/Sprint_05_Backlog.md` — ghi trạng thái S05-T07–T11.
- `docs/STATE.md` — cập nhật Phase 02 và bước tiếp theo.
- `CHANGELOG.md` — ghi nhận Phase 02.

Không thêm migration/dependency, không thay đổi nghiệp vụ hộ gia đình, khoản thu, thanh toán hoặc công nợ. Không tái xây dựng quản lý hộ, tra cứu nhân khẩu hay lịch sử thanh toán Sprint 04.

## Kiểm thử và còn lại

- Không viết/chạy test theo yêu cầu. Chưa xác minh API với MySQL/phiên thật hoặc giao diện trên trình duyệt; trạng thái giữ **IMPLEMENTED — NOT TESTED**.
- Tra cứu Issues theo S05-T07 và S05-T10 không tìm thấy kết quả phù hợp. GitHub Project riêng tư chưa xác minh/cập nhật.
- Để hoàn tất dữ liệu lịch sử đóng góp tự nguyện cần một nguồn giao dịch được thống nhất riêng; không nằm trong thay đổi này.
