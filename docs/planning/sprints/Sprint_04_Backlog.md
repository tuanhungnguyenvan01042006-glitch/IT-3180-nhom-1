# Sprint 04 — Thu phí và quản lý công nợ

**Mục tiêu:** Ghi nhận nộp tiền, đối chiếu giao dịch và theo dõi công nợ.

**Thời lượng dự kiến:** 1 tuần, điều chỉnh theo nhân lực. Ngày bắt đầu, kết thúc và người phụ trách chưa được xác định.

**Nguồn:** [Kế hoạch phát hành v1.0](../Release_Plan_v1.0.md). [GitHub Project](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) và Issues là nơi phân công và theo dõi tiến độ; các ô chưa đánh dấu không khẳng định trạng thái thực tế. Đối chiếu với bằng chứng và Issue trước khi cập nhật.

## EP06 – Thu phí và công nợ

### US17 – Xem danh sách phải thu

Là Quản trị viên, tôi muốn xem danh sách phải thu để biết số tiền phải đóng, đã đóng và còn thiếu.

- [ ] **S04-T01** — API truy vấn danh sách phải thu.
- [ ] **S04-T02** — Hiển thị số tiền phải đóng, đã đóng, còn thiếu.
- [ ] **S04-T03** — Giao diện quản lý đợt thu.

### US18 – Ghi nhận nộp tiền

Là Quản trị viên, tôi muốn ghi nhận tiền hộ gia đình nộp để lưu giao dịch chính xác và tránh ghi nhận trùng.

- [ ] **S04-T04** — Thiết kế bảng payments.
- [ ] **S04-T05** — Xây dựng Payment Service dùng chung cho mọi khoản thu, dựa trên household_fees thay vì xử lý riêng từng loại phí.
- [ ] **S04-T06** — API ghi nhận nộp tiền.
- [ ] **S04-T07** — Giao diện thu phí.
- [ ] **S04-T08** — Xử lý transaction, chống ghi nhận trùng và tranh chấp đồng thời.

### US19 – Theo dõi công nợ

Là Quản trị viên, tôi muốn theo dõi công nợ để xác định hộ chưa hoàn thành nghĩa vụ đóng phí.

- [ ] **S04-T09** — Tính số tiền còn thiếu.
- [ ] **S04-T10** — Xác định trạng thái thanh toán.
- [ ] **S04-T11** — Xây dựng bộ lọc công nợ.

### US20 – Lịch sử nộp tiền

Là Quản trị viên, tôi muốn tra cứu lịch sử nộp tiền để đối chiếu các giao dịch đã thực hiện.

- [ ] **S04-T12** — API lịch sử thanh toán.
- [ ] **S04-T13** — Giao diện chi tiết giao dịch.
- [ ] **S04-T14** — Tra cứu theo ngày, hộ gia đình và khoản thu.

### US21 – Điều chỉnh giao dịch

Là Quản trị viên, tôi muốn điều chỉnh hoặc hủy giao dịch ghi nhận nhầm để sửa sai mà vẫn bảo toàn lịch sử.

- [ ] **S04-T15** — API điều chỉnh hoặc hủy giao dịch; không xóa cứng giao dịch tài chính.
- [ ] **S04-T16** — Cập nhật lại công nợ.
- [ ] **S04-T17** — Lưu audit log, người thực hiện và lý do điều chỉnh.

### US22 – Biên nhận

Là Quản trị viên, tôi muốn tạo và in biên nhận để xác nhận khoản tiền hộ đã nộp.

- [ ] **S04-T18** — Thiết kế mẫu biên nhận.
- [ ] **S04-T19** — Hiển thị và in biên nhận.

### Kiểm thử chung của Sprint

- [ ] **S04-T20** — Kiểm thử: Số tiền âm/0, vượt mức, đóng nhiều lần, request trùng, ghi nhận đồng thời, hủy giao dịch, đối chiếu công nợ.

## Tiêu chí hoàn thành sprint

- Ghi nhận, theo dõi, tra cứu và điều chỉnh thanh toán; tính công nợ và in biên nhận theo các user story, bảo toàn lịch sử giao dịch.
- Các tình huống tại **S04-T20** được kiểm tra, bao gồm thanh toán trùng, đồng thời và đối chiếu công nợ.
- Các task được đối chiếu với Issue/Project và bằng chứng thực tế; ghi rõ kết quả kiểm thử, việc còn lại và kết quả review khi bàn giao.
