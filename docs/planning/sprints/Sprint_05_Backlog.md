# Sprint 05 — Tra cứu, thống kê và báo cáo

**Mục tiêu:** Tra cứu và tổng hợp tình hình thu phí, dân cư theo nhu cầu quản trị.

**Thời lượng dự kiến:** 1 tuần, điều chỉnh theo nhân lực. Ngày bắt đầu, kết thúc và người phụ trách chưa được xác định.

**Nguồn:** [Kế hoạch phát hành v1.0](../Release_Plan_v1.0.md). [GitHub Project](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) và Issues là nơi phân công và theo dõi tiến độ; các ô chưa đánh dấu không khẳng định trạng thái thực tế. Đối chiếu với bằng chứng và Issue trước khi cập nhật.

## EP07 – Tra cứu, thống kê và báo cáo

### US23 – Dashboard

Là Ban quản trị, tôi muốn xem bảng tổng quan để nắm nhanh tình hình chung cư và thu phí.

- [ ] **S05-T01** — API tổng hợp dữ liệu Dashboard.
- [ ] **S05-T02** — Hiển thị số hộ, cư dân, số tiền đã thu và còn thiếu.
- [ ] **S05-T03** — Xây dựng biểu đồ tổng quan.

### US24 – Thống kê theo khoản thu

Là Quản trị viên, tôi muốn thống kê theo khoản thu để biết tổng tiền và số hộ đã đóng hoặc chưa đóng.

- [ ] **S05-T04** — API tổng hợp theo khoản thu và loại phí từ dữ liệu khoản phải thu, giao dịch; không hard-code danh sách loại phí v1.0.
- [ ] **S05-T05** — Tính tổng số tiền đã thu, số hộ đã nộp/chưa nộp.
- [ ] **S05-T06** — Giao diện thống kê.

### US25 – Thống kê theo hộ

Là Quản trị viên, tôi muốn thống kê theo hộ gia đình để đối chiếu tình hình đóng phí và đóng góp của từng hộ.

- [ ] **S05-T07** — API thống kê từng hộ.
- [ ] **S05-T08** — Tổng hợp lịch sử đóng góp.
- [ ] **S05-T09** — Giao diện chi tiết.

### US26 – Thống kê theo thời gian

Là Ban quản trị, tôi muốn thống kê theo khoảng thời gian để so sánh tình hình thu phí giữa các kỳ.

- [ ] **S05-T10** — API thống kê theo khoảng thời gian.
- [ ] **S05-T11** — Xây dựng bộ lọc và biểu đồ.

### US27 – Thống kê dân cư

Là Ban quản trị, tôi muốn thống kê dân cư và biến động để nắm tình hình cư trú.

- [ ] **S05-T12** — Thống kê giới tính và độ tuổi.
- [ ] **S05-T13** — Thống kê tạm trú, tạm vắng, biến động nhân khẩu.
- [ ] **S05-T14** — Giao diện thống kê dân cư.

### US28 – Xuất báo cáo

Là Ban quản trị, tôi muốn xuất báo cáo theo quyền hạn để phục vụ tổng hợp và cung cấp thông tin khi cần.

- [ ] **S05-T15** — Xây dựng chức năng xuất Excel.
- [ ] **S05-T16** — Xuất danh sách công nợ và đóng góp.
- [ ] **S05-T17** — Xuất báo cáo nhân khẩu theo quyền hạn.

### Kiểm thử chung của Sprint

- [ ] **S05-T18** — Kiểm thử: Đối chiếu số liệu với MySQL, khoảng thời gian, dữ liệu rỗng, không tính trùng giao dịch, kiểm tra file xuất.

## Tiêu chí hoàn thành sprint

- Dashboard, thống kê khoản thu, hộ và dân cư, cùng báo cáo xuất theo quyền đáp ứng các user story.
- Các tình huống tại **S05-T18** được kiểm tra và số liệu được đối chiếu với dữ liệu nguồn.
- Các task được đối chiếu với Issue/Project và bằng chứng thực tế; ghi rõ kết quả kiểm thử, việc còn lại và kết quả review khi bàn giao.
