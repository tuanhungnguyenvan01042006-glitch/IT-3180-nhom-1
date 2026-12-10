# Sprint 05 — Phase 04 — Management Dashboard

**Trạng thái:** IMPLEMENTED — NOT TESTED  
**Phạm vi:** S05-T01, S05-T02, S05-T03. Không viết/chạy test; không commit, push hoặc merge.

## Task đã triển khai

- **S05-T01 — API Dashboard:** thêm `GET /api/statistics/dashboard`, ghép các service thống kê khoản thu, thời gian và dân cư hiện hữu. API dùng cùng quyền `ADMIN`/`MANAGER` của `/api/statistics/**`; chỉ được đăng ký khi API cư dân bật.
- **S05-T02 — KPI:** Dashboard hiển thị tổng hộ hoạt động, cư dân hiện tại, phải thu bắt buộc, đã thu hợp lệ và còn thiếu.
- **S05-T03 — Biểu đồ:** hiển thị trạng thái thanh toán theo nghĩa vụ, xu hướng phải thu/đã thu theo kỳ, phân bố giới tính và độ tuổi; bổ sung chỉ số tạm trú, tạm vắng và biến động trong khoảng đã chọn.
- Tích hợp Dashboard vào điều hướng hiện tại, mở làm trang đầu sau khi khôi phục phiên/đăng nhập; giữ nguyên các trang quản lý và thống kê chi tiết. Bộ lọc ngày/nhóm áp dụng cho xu hướng và biến động dân cư.

## Nguồn dữ liệu

| Chỉ số | Nguồn |
|---|---|
| Tổng hộ, cư dân | `ResidentStatisticsService` — hộ ACTIVE và cư dân ACTIVE thuộc hộ ACTIVE |
| Phải thu, đã thu, còn thiếu | `FeeStatisticsService.report(null, null, true)` — đúng cùng phạm vi với thống kê khoản thu bắt buộc |
| Trạng thái thanh toán | Tổng nghĩa vụ đã đóng đủ/một phần/chưa đóng do `FeeStatisticsService` trả về; số đếm là lượt nghĩa vụ, không phải hộ duy nhất |
| Xu hướng thu phí | `TimeStatisticsService` — nghĩa vụ theo kỳ phát sinh và giao dịch theo ngày ghi nhận, lọc ngày inclusive |
| Giới tính, độ tuổi, tạm trú/tạm vắng, biến động | `ResidentStatisticsService` — ảnh chụp cư dân hiện tại; ngày lọc chỉ áp dụng lịch sử biến động |

Khoản tự nguyện không được cộng vào công nợ hoặc KPI tài chính. Giao dịch bị hủy không được tính; giao dịch điều chỉnh dùng số tiền hiệu lực hiện tại. Các quy tắc và giới hạn chi tiết tại [API Dashboard](../../api/Sprint_05_Dashboard_API.md).

## Files

**Tạo mới**

- `backend/src/main/java/vn/bluemoon/reporting/DashboardStatisticsController.java`
- `backend/src/main/java/vn/bluemoon/reporting/DashboardStatisticsService.java`
- `backend/src/main/java/vn/bluemoon/reporting/DashboardStatisticsReport.java`
- `frontend/src/statistics/dashboardStatisticsApi.ts`
- `frontend/src/statistics/DashboardPage.tsx`
- `frontend/src/statistics/dashboard.css`
- `docs/api/Sprint_05_Dashboard_API.md`
- `docs/planning/sprints/Sprint_05_Phase_04_Report.md`

**Chỉnh sửa**

- `frontend/src/App.tsx` — thêm Dashboard vào điều hướng, trang mặc định và nội dung hiện có.
- `docs/planning/sprints/Sprint_05_Backlog.md` — cập nhật S05-T01–T03.
- `docs/STATE.md` và `CHANGELOG.md` — cập nhật trạng thái Phase 04.

Không thêm dependency/migration; không sửa nghiệp vụ Sprint 01–04.

## Kiểm tra và tồn đọng

- `npm.cmd run lint` — PASS; `npm.cmd run build` — PASS; `.\mvnw.cmd --batch-mode -DskipTests compile` trong `backend` — PASS. Maven có cảnh báo HTTP 401 khi tải metadata từ repository Flyway community; biên dịch hoàn tất thành công.
- Không viết/chạy test theo yêu cầu; trạng thái giữ **IMPLEMENTED — NOT TESTED**. Chưa xác minh API với phiên/DB thực tế hoặc UI trên trình duyệt.
- Đóng góp tự nguyện vẫn chưa thể thống kê theo hộ/giao dịch do thiếu nguồn dữ liệu Sprint 03/04; Dashboard không suy diễn và không tính khoản này vào công nợ.
- Tìm Issues theo S05-T01/Dashboard không thấy Issue phù hợp; GitHub Project riêng tư chưa xác minh/cập nhật.
