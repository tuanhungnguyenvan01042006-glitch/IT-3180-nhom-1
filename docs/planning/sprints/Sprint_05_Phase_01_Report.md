# Sprint 05 — Phase 01 — Thống kê khoản thu

**Trạng thái:** IMPLEMENTED — NOT TESTED  
**Phạm vi:** S05-T04, S05-T05, S05-T06. Không viết hoặc chạy test; không commit, push hoặc merge.

## Task đã triển khai

- **S05-T04:** API tổng hợp dữ liệu theo khoản thu và loại phí, lấy dữ liệu loại phí/khoản thu/kỳ thu/nghĩa vụ/thanh toán hiện có. Bộ lọc loại phí và kỳ thu lấy động từ database.
- **S05-T05:** Tổng hợp số tiền phải thu, đã thu, còn thiếu và số hộ đã đóng đủ/đóng một phần/chưa đóng theo từng nghĩa vụ của khoản thu. Tổng số lượt hộ trong các chỉ số tổng hợp được tính qua các khoản thu, không đại diện hộ duy nhất giữa nhiều khoản.
- **S05-T06:** Giao diện tiếng Việt có thẻ chỉ số, bảng chi tiết và bộ lọc loại phí/kỳ thu/tính chất; dùng API thật, có trạng thái tải, lỗi và rỗng.

## API mới

- `GET /api/statistics/fees`: trả các khoản thu đã phát hành cùng số liệu và tổng hợp; query tùy chọn `feeTypeId`, `collectionPeriodId`, `mandatory`.
- `GET /api/statistics/fees/options`: trả tùy chọn loại phí và kỳ thu thực tế, chỉ từ các khoản đã phát hành.
- Cả hai API yêu cầu session hiện hành và vai trò `ADMIN` hoặc `MANAGER`.
- Contract chi tiết và ví dụ response tại [API thống kê khoản thu](../../api/Sprint_05_Fee_Statistics_API.md).

## Quy tắc tổng hợp

- Nghĩa vụ lấy từ `household_fees`; nhóm và tính tiền tại MySQL bằng `DECIMAL`. Backend dùng `BigDecimal` khi tính tổng response.
- Tiền đã thu dùng `SUM(payments.amount)` sau khi loại `status = 'CANCELLED'`; `amount` là số tiền hiệu lực hiện tại sau điều chỉnh, không cộng `original_amount`.
- Khoản draft bị loại. Đã đóng đủ khi tổng đã thu ≥ phải thu; đóng một phần khi tổng đã thu > 0 nhưng < phải thu; chưa đóng khi tổng đã thu = 0. Tiền còn thiếu không nhỏ hơn 0.
- Chỉ nối nghĩa vụ với khoản bắt buộc. Đóng góp tự nguyện không làm phát sinh công nợ.

## Files

**Tạo mới**

- `backend/src/main/java/vn/bluemoon/reporting/FeeStatisticsController.java`
- `backend/src/main/java/vn/bluemoon/reporting/FeeStatisticsRepository.java`
- `backend/src/main/java/vn/bluemoon/reporting/FeeStatisticsService.java`
- `backend/src/main/java/vn/bluemoon/reporting/FeeStatisticsItem.java`
- `backend/src/main/java/vn/bluemoon/reporting/FeeStatisticsReport.java`
- `backend/src/main/java/vn/bluemoon/reporting/FeeStatisticsTotals.java`
- `backend/src/main/java/vn/bluemoon/reporting/FeeStatisticsOptions.java`
- `frontend/src/statistics/feeStatisticsApi.ts`
- `frontend/src/statistics/FeeStatisticsPage.tsx`
- `frontend/src/statistics/feeStatistics.css`
- `docs/api/Sprint_05_Fee_Statistics_API.md`
- `docs/planning/sprints/Sprint_05_Phase_01_Report.md`

**Chỉnh sửa**

- `backend/src/main/java/vn/bluemoon/account/AccountSecurity.java` — bảo vệ API thống kê theo vai trò.
- `frontend/src/App.tsx` — thêm trang và mục điều hướng thống kê.
- `docs/planning/sprints/Sprint_05_Backlog.md` — ghi trạng thái S05-T04/T05/T06.
- `docs/STATE.md` — cập nhật trạng thái và blocker hiện hành.
- `CHANGELOG.md` — ghi thay đổi Sprint 05.

Không thêm dependency hoặc migration, không sửa nghiệp vụ Sprint 03/04.

## Dependency và tồn đọng

- **Blocker thống kê tự nguyện:** Sprint 03 không tạo `household_fees` cho khoản tự nguyện; `payments` Sprint 04 chỉ tham chiếu `household_fees`. Vì vậy hiện không thể xác định số tiền/số hộ đã đóng góp thực tế. API liệt kê khoản tự nguyện với trạng thái `NOT_TRACKED`, để `amountCollected` và số hộ là `null`, tiền phải thu/còn thiếu bằng `0.00`; tổng KPI chỉ cộng khoản bắt buộc. Cần thống nhất nguồn ghi nhận đóng góp trong công việc riêng, không sửa nghiệp vụ trước đây trong Phase này.
- Không tìm thấy GitHub Issue phù hợp khi tra cứu theo S05-T04/T05/T06; Project riêng tư chưa xác minh/cập nhật.
- Không chạy kiểm thử theo yêu cầu. Chưa xác minh tích hợp database, luồng HTTP có phiên thật hoặc giao diện trên trình duyệt; trạng thái giữ **IMPLEMENTED — NOT TESTED**.
