# Sprint 05 — Tra cứu, thống kê và báo cáo

**Mục tiêu:** Tra cứu và tổng hợp tình hình thu phí, dân cư theo nhu cầu quản trị.

**Thời lượng dự kiến:** 1 tuần, điều chỉnh theo nhân lực. Ngày bắt đầu, kết thúc và người phụ trách chưa được xác định.

**Nguồn:** [Kế hoạch phát hành v1.0](../Release_Plan_v1.0.md). [GitHub Project](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) và Issues là nơi phân công và theo dõi tiến độ; các ô chưa đánh dấu không khẳng định trạng thái thực tế. Đối chiếu với bằng chứng và Issue trước khi cập nhật.

**Cập nhật 2026-12-11:** cả 18 task đã triển khai và xác minh local; các báo cáo Phase 01–05 bên dưới là lịch sử trước nghiệm thu. Xem [bằng chứng và giới hạn](Sprint_05_Acceptance_Report.md). Chưa commit/review/merge hoặc chuyển GitHub Project sang Done.

### Lịch sử trước nghiệm thu

Phase 01 triển khai S05-T04/T05/T06: **IMPLEMENTED — NOT TESTED**. Chưa viết/chạy test; blocker thống kê đóng góp tự nguyện và chi tiết file/API tại [báo cáo Phase 01](Sprint_05_Phase_01_Report.md).

Phase 02 triển khai S05-T07–T11: **IMPLEMENTED — NOT TESTED**. T08 tổng hợp lịch sử thanh toán hiện có; đóng góp tự nguyện vẫn chưa theo dõi được do thiếu nguồn dữ liệu, xem [báo cáo Phase 02](Sprint_05_Phase_02_Report.md) và [API thống kê theo hộ/thời gian](../../api/Sprint_05_Household_Time_Statistics_API.md).

Phase 03 triển khai S05-T12–T14: **IMPLEMENTED — NOT TESTED**. Xem [báo cáo Phase 03](Sprint_05_Phase_03_Report.md) và [API thống kê dân cư](../../api/Sprint_05_Resident_Statistics_API.md).

Phase 04 triển khai S05-T01–T03: **IMPLEMENTED — NOT TESTED**. Xem [báo cáo Phase 04](Sprint_05_Phase_04_Report.md) và [API Dashboard](../../api/Sprint_05_Dashboard_API.md).

Phase 05 triển khai S05-T15–T17: **IMPLEMENTED — NOT TESTED**. Xem [báo cáo Phase 05](Sprint_05_Phase_05_Report.md) và [API xuất Excel](../../api/Sprint_05_Excel_Export_API.md). S05-T18 được giữ PENDING để nghiệm thu và kiểm thử riêng.

## EP07 – Tra cứu, thống kê và báo cáo

### US23 – Dashboard

Là Ban quản trị, tôi muốn xem bảng tổng quan để nắm nhanh tình hình chung cư và thu phí.

- [x] **S05-T01** — API tổng hợp dữ liệu Dashboard — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T02** — Hiển thị số hộ, cư dân, số tiền đã thu và còn thiếu — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T03** — Xây dựng biểu đồ tổng quan — IMPLEMENTED — VERIFIED LOCAL.

### US24 – Thống kê theo khoản thu

Là Quản trị viên, tôi muốn thống kê theo khoản thu để biết tổng tiền và số hộ đã đóng hoặc chưa đóng.

- [x] **S05-T04** — API tổng hợp theo khoản thu và loại phí từ dữ liệu khoản phải thu, giao dịch; không hard-code danh sách loại phí v1.0 — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T05** — Tính tổng số tiền đã thu, số hộ đã nộp/chưa nộp — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T06** — Giao diện thống kê — IMPLEMENTED — VERIFIED LOCAL.

### US25 – Thống kê theo hộ

Là Quản trị viên, tôi muốn thống kê theo hộ gia đình để đối chiếu tình hình đóng phí và đóng góp của từng hộ.

- [x] **S05-T07** — API thống kê từng hộ — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T08** — Tổng hợp lịch sử đóng góp — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T09** — Giao diện chi tiết — IMPLEMENTED — VERIFIED LOCAL.

### US26 – Thống kê theo thời gian

Là Ban quản trị, tôi muốn thống kê theo khoảng thời gian để so sánh tình hình thu phí giữa các kỳ.

- [x] **S05-T10** — API thống kê theo khoảng thời gian — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T11** — Xây dựng bộ lọc và biểu đồ — IMPLEMENTED — VERIFIED LOCAL.

### US27 – Thống kê dân cư

Là Ban quản trị, tôi muốn thống kê dân cư và biến động để nắm tình hình cư trú.

- [x] **S05-T12** — Thống kê giới tính và độ tuổi — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T13** — Thống kê tạm trú, tạm vắng, biến động nhân khẩu — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T14** — Giao diện thống kê dân cư — IMPLEMENTED — VERIFIED LOCAL.

### US28 – Xuất báo cáo

Là Ban quản trị, tôi muốn xuất báo cáo theo quyền hạn để phục vụ tổng hợp và cung cấp thông tin khi cần.

- [x] **S05-T15** — Xây dựng chức năng xuất Excel — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T16** — Xuất danh sách công nợ và đóng góp — IMPLEMENTED — VERIFIED LOCAL.
- [x] **S05-T17** — Xuất báo cáo nhân khẩu theo quyền hạn — IMPLEMENTED — VERIFIED LOCAL.

### Kiểm thử chung của Sprint

- [x] **S05-T18** — Kiểm thử: Đối chiếu số liệu với MySQL, khoảng thời gian, dữ liệu rỗng, không tính trùng giao dịch, kiểm tra file xuất. — IMPLEMENTED — VERIFIED LOCAL.

## Tiêu chí hoàn thành sprint

- Dashboard, thống kê khoản thu, hộ và dân cư, cùng báo cáo xuất theo quyền đáp ứng các user story.
- Các tình huống tại **S05-T18** được kiểm tra và số liệu được đối chiếu với dữ liệu nguồn.
- Các task được đối chiếu với Issue/Project và bằng chứng thực tế; ghi rõ kết quả kiểm thử, việc còn lại và kết quả review khi bàn giao.
