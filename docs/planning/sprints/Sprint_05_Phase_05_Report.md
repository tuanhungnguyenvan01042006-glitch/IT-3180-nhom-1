# Sprint 05 — Phase 05 — Excel Reports

**Trạng thái:** IMPLEMENTED — NOT TESTED
**Phạm vi:** S05-T15, S05-T16, S05-T17. S05-T18 PENDING.
**Không viết/chạy test, không commit, push hoặc merge.**

## Tính năng đã triển khai

- Apache POI tạo file `.xlsx` chung cho báo cáo thống kê.
- `GET /api/statistics/reports/debts.xlsx`: công nợ theo hộ/khoản thu/kỳ, tiền phải đóng/đã đóng/còn thiếu và trạng thái.
- `GET /api/statistics/reports/contributions.xlsx`: báo cáo đóng góp có cấu trúc rõ ràng; sheet rỗng kèm ghi chú vì Sprint 03/04 chưa lưu dữ liệu đóng góp theo hộ.
- `GET /api/statistics/reports/residents.xlsx`: sheet nhân khẩu và biến động theo bộ lọc; không xuất CCCD/giấy tờ cá nhân.
- Nút xuất trên trang Thống kê khoản thu, Thống kê theo hộ và Thống kê dân cư.
- Tách sheet, header, freeze pane, định dạng ngày/tiền và ký tự văn bản ngăn công thức ngoài ý muốn.

## Trạng thái 18 task Sprint 05

| Task | Trạng thái |
|---|---|
| S05-T01–T03 | IMPLEMENTED — NOT TESTED |
| S05-T04–T06 | IMPLEMENTED — NOT TESTED |
| S05-T07–T11 | IMPLEMENTED — NOT TESTED; T08 đóng góp tự nguyện PARTIAL do thiếu nguồn dữ liệu |
| S05-T12–T14 | IMPLEMENTED — NOT TESTED |
| S05-T15–T17 | IMPLEMENTED — NOT TESTED |
| S05-T18 | PENDING |

## Tích hợp và phân quyền

- Export nằm dưới `/api/statistics/**`, được bảo vệ bằng `ADMIN`/`MANAGER` trong cấu hình Spring Security hiện có.
- Bộ lọc công nợ dùng cùng tên bộ lọc và nguồn dữ liệu với trang Thu phí/Công nợ và thống kê khoản thu.
- Báo cáo nhân khẩu không trả CCCD; bỏ qua thông tin audit/JSON cá nhân.
- Không thay đổi luồng thanh toán, khoản thu, schema hoặc dữ liệu Sprint 01–04.

## Kết quả kiểm tra tĩnh

- Backend compile: PASS.
- Frontend lint: PASS.
- Frontend build: PASS.
- Không chạy unit test, integration test, E2E test hoặc regression test theo giới hạn yêu cầu.
- Chưa xác minh file `.xlsx` bằng Excel thực tế, HTTP download qua backend, MySQL hoặc giao diện trình duyệt.

## Files tạo mới

- `backend/src/main/java/vn/bluemoon/reporting/ExcelReportController.java`
- `backend/src/main/java/vn/bluemoon/reporting/ExcelReportService.java`
- `frontend/src/statistics/exportReportApi.ts`
- `docs/api/Sprint_05_Excel_Export_API.md`
- `docs/planning/sprints/Sprint_05_Phase_05_Report.md`

## Files chỉnh sửa

- `backend/pom.xml`
- `frontend/src/statistics/FeeStatisticsPage.tsx`
- `frontend/src/statistics/HouseholdStatisticsPage.tsx`
- `frontend/src/statistics/ResidentStatisticsPage.tsx`
- `frontend/src/App.css`
- `docs/planning/sprints/Sprint_05_Backlog.md`
- `docs/STATE.md`
- `CHANGELOG.md`
- `docs/DECISIONS.md`

## Tồn đọng và nghiệm thu

- Đóng góp tự nguyện chưa được ghi nhận theo hộ trong Sprint 03/04 nên không thể xuất danh sách đóng góp có số tiền/thời gian thật.
- Cần nghiệm thu file Excel, quyền truy cập, bộ lọc, dữ liệu rỗng, Unicode, định dạng và ngăn công thức.
- S05-T18 PENDING.
