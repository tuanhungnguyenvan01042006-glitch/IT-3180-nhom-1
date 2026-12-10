# Sprint 05 — Phase 03 — Thống kê dân cư

**Trạng thái:** IMPLEMENTED — NOT TESTED  
**Phạm vi:** S05-T12, S05-T13, S05-T14. Không viết/chạy test; không commit, push hoặc merge.

## Task đã triển khai

- **S05-T12 — Thống kê giới tính và độ tuổi:** tổng hợp cư dân hiện tại theo giới tính và nhóm tuổi. Tuổi tròn tính tại ngày thống kê theo giờ `Asia/Ho_Chi_Minh`.
- **S05-T13 — Tạm trú, tạm vắng và biến động:** đếm cư dân hiện tạm trú/tạm vắng theo trạng thái/ngày cư trú Sprint 02; đếm các loại biến động hiện có theo `effective_on`, lọc ngày inclusive.
- **S05-T14 — Giao diện:** thêm trang Thống kê dân cư, KPI hộ/cư dân/tạm trú/tạm vắng, biểu đồ phân bố giới tính/độ tuổi, biểu đồ biến động, lọc ngày và loading/empty/error states.

## API và cách tính

- Thêm `GET /api/statistics/residents?fromDate=&toDate=`; lọc thời gian chỉ áp dụng cho biến động lịch sử. Tổng số hiện tại, phân bố và cư trú luôn tính tại `asOfDate`.
- Hộ/cư dân lấy từ trạng thái ACTIVE hiện hành. Thống kê nhân khẩu đếm ID distinct; biến động đếm từng dòng lịch sử loại cư dân, không JOIN sang hồ sơ có thể nhân hàng.
- Trạng thái cư trú được tính inclusive theo ngày bắt đầu/kết thúc, loại hồ sơ đã hủy. Thống kê không thay đổi hay bổ sung quy tắc cư trú Sprint 02.
- Nhóm tuổi mặc định `0-17`, `18-59`, `60+`; cấu hình bằng `bluemoon.statistics.resident.age-bands` với khoảng liên tục từ 0 và nhóm cuối mở. Quyết định được ghi tại [DECISIONS.md](../../DECISIONS.md).
- Endpoint được đăng ký khi API cư dân Sprint 02 bật; quyền dùng cấu hình `/api/statistics/**` hiện hữu (ADMIN/MANAGER). API không trả thông tin định danh cá nhân.

## Files

**Tạo mới**

- `backend/src/main/java/vn/bluemoon/reporting/ResidentStatisticsController.java`
- `backend/src/main/java/vn/bluemoon/reporting/ResidentStatisticsRepository.java`
- `backend/src/main/java/vn/bluemoon/reporting/ResidentStatisticsService.java`
- `backend/src/main/java/vn/bluemoon/reporting/ResidentStatisticsReport.java`
- `frontend/src/statistics/residentStatisticsApi.ts`
- `frontend/src/statistics/ResidentStatisticsPage.tsx`
- `frontend/src/statistics/residentStatistics.css`
- `docs/api/Sprint_05_Resident_Statistics_API.md`
- `docs/planning/sprints/Sprint_05_Phase_03_Report.md`

**Chỉnh sửa**

- `frontend/src/App.tsx` — thêm route điều hướng nội bộ theo phân quyền hiện có.
- `backend/src/main/resources/application.properties` — khai báo nhóm tuổi mặc định có thể cấu hình.
- `docs/planning/sprints/Sprint_05_Backlog.md` — ghi trạng thái S05-T12–T14.
- `docs/STATE.md`, `CHANGELOG.md`, `docs/DECISIONS.md` — cập nhật tiến độ, thay đổi và quyết định nhóm tuổi.

Không sửa Entity, Service, API quản lý cư dân, migration hoặc nghiệp vụ Sprint 02. Không thêm dependency/bảng quản lý nhân khẩu.

## Kiểm tra và giới hạn

- Theo yêu cầu, không viết test và không chạy test. Trạng thái giữ **IMPLEMENTED — NOT TESTED**.
- Chưa xác minh API với MySQL/phiên thật hoặc giao diện trên trình duyệt. Không tìm thấy GitHub Issue phù hợp khi tìm theo task S05-T12/T13/T14; không cập nhật Project riêng tư.
- Chỉ tổng hợp nguồn dữ liệu Sprint 02 hiện hữu; không suy luận lịch sử trạng thái cư trú ngoài thông tin hồ sơ và effective date hiện có.
