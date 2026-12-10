# Sprint 04 — Thu phí và quản lý công nợ

**Mục tiêu:** Ghi nhận nộp tiền, đối chiếu giao dịch và theo dõi công nợ.

**Thời lượng dự kiến:** 1 tuần, điều chỉnh theo nhân lực. Ngày bắt đầu, kết thúc và người phụ trách chưa được xác định.

**Nguồn:** [Kế hoạch phát hành v1.0](../Release_Plan_v1.0.md). [GitHub Project](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) và Issues là nơi phân công và theo dõi tiến độ; các ô chưa đánh dấu không khẳng định trạng thái thực tế. Đối chiếu với bằng chứng và Issue trước khi cập nhật.

Phase 05 hoàn tất giai đoạn lập trình Sprint 04; toàn bộ trạng thái bên dưới là trạng thái code, chưa nghiệm thu. S04-T20 được giữ PENDING để triển khai kiểm thử riêng. Xem [báo cáo bàn giao Phase 05](Sprint_04_Phase_05_Report.md) và [API Payment Sprint 04](../../api/Sprint_04_Payment_API.md).

## EP06 – Thu phí và công nợ

### US17 – Xem danh sách phải thu

Là Quản trị viên, tôi muốn xem danh sách phải thu để biết số tiền phải đóng, đã đóng và còn thiếu.

- [x] **S04-T01** — API truy vấn danh sách phải thu — IMPLEMENTED — NOT TESTED.
- [x] **S04-T02** — Hiển thị số tiền phải đóng, đã đóng, còn thiếu — IMPLEMENTED — NOT TESTED.
- [x] **S04-T03** — Giao diện quản lý đợt thu dưới góc độ thanh toán — IMPLEMENTED — NOT TESTED.

### US18 – Ghi nhận nộp tiền

Là Quản trị viên, tôi muốn ghi nhận tiền hộ gia đình nộp để lưu giao dịch chính xác và tránh ghi nhận trùng.

- [x] **S04-T04** — Thiết kế bảng payments — IMPLEMENTED — NOT TESTED.
- [ ] **S04-T05** — Xây dựng Payment Service dùng chung trên household_fees, không xử lý theo mã loại phí — PARTIAL; IMPLEMENTED — NOT TESTED cho khoản bắt buộc. Chưa hỗ trợ đóng góp tự nguyện vì Sprint 03 không tạo nghĩa vụ household_fees cho loại này; không sửa nghiệp vụ cũ.
- [x] **S04-T06** — API ghi nhận nộp tiền — IMPLEMENTED — NOT TESTED.
- [x] **S04-T07** — Giao diện thu phí — IMPLEMENTED — NOT TESTED.
- [x] **S04-T08** — Xử lý transaction, chống ghi nhận trùng và tranh chấp đồng thời — IMPLEMENTED — NOT TESTED.

### US19 – Theo dõi công nợ

Là Quản trị viên, tôi muốn theo dõi công nợ để xác định hộ chưa hoàn thành nghĩa vụ đóng phí.

- [x] **S04-T09** — Tính số tiền còn thiếu — IMPLEMENTED — NOT TESTED.
- [x] **S04-T10** — Xác định trạng thái thanh toán — IMPLEMENTED — NOT TESTED.
- [x] **S04-T11** — Xây dựng bộ lọc công nợ — IMPLEMENTED — NOT TESTED.

### US20 – Lịch sử nộp tiền

Là Quản trị viên, tôi muốn tra cứu lịch sử nộp tiền để đối chiếu các giao dịch đã thực hiện.

- [x] **S04-T12** — API lịch sử thanh toán — IMPLEMENTED — NOT TESTED.
- [x] **S04-T13** — Giao diện chi tiết giao dịch — IMPLEMENTED — NOT TESTED.
- [x] **S04-T14** — Tra cứu theo ngày, hộ gia đình và khoản thu — IMPLEMENTED — NOT TESTED.

### US21 – Điều chỉnh giao dịch

Là Quản trị viên, tôi muốn điều chỉnh hoặc hủy giao dịch ghi nhận nhầm để sửa sai mà vẫn bảo toàn lịch sử.

- [x] **S04-T15** — API điều chỉnh hoặc hủy giao dịch; không xóa cứng giao dịch tài chính — IMPLEMENTED — NOT TESTED.
- [x] **S04-T16** — Cập nhật lại công nợ — IMPLEMENTED — NOT TESTED.
- [x] **S04-T17** — Lưu audit log, người thực hiện và lý do điều chỉnh — IMPLEMENTED — NOT TESTED.

### US22 – Biên nhận

Là Quản trị viên, tôi muốn tạo và in biên nhận để xác nhận khoản tiền hộ đã nộp.

- [x] **S04-T18** — Thiết kế mẫu biên nhận — IMPLEMENTED — NOT TESTED.
- [x] **S04-T19** — Hiển thị và in biên nhận — IMPLEMENTED — NOT TESTED.

### Kiểm thử chung của Sprint

- [ ] **S04-T20** — PENDING — kiểm thử riêng sau khi người phụ trách nghiệm thu code Sprint 04: số tiền âm/0, vượt mức, đóng nhiều lần, request trùng, ghi nhận đồng thời, hủy giao dịch, đối chiếu công nợ.

## Tiêu chí hoàn thành sprint

- Ghi nhận, theo dõi, tra cứu và điều chỉnh thanh toán; tính công nợ và in biên nhận theo các user story, bảo toàn lịch sử giao dịch.
- Các tình huống tại **S04-T20** được kiểm tra trước khi nghiệm thu Sprint; task hiện vẫn PENDING.
- Các task được đối chiếu với Issue/Project và bằng chứng thực tế; ghi rõ kết quả kiểm thử, việc còn lại và kết quả review khi bàn giao.
