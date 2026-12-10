# Sprint 03 — Quản lý khoản thu

**Mục tiêu:** Tạo được khoản thu bắt buộc, tự nguyện và xác định số tiền theo hộ.

**Thời lượng dự kiến:** 1 tuần, điều chỉnh theo nhân lực. Ngày bắt đầu, kết thúc và người phụ trách chưa được xác định.

**Nguồn:** [Kế hoạch phát hành v1.0](../Release_Plan_v1.0.md). [GitHub Project](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) và Issues là nơi phân công và theo dõi tiến độ; các ô chưa đánh dấu không khẳng định trạng thái thực tế. Đối chiếu với bằng chứng và Issue trước khi cập nhật.

## EP05 – Quản lý khoản thu

### US11 – Quản lý loại phí

Là Quản trị viên, tôi muốn cấu hình loại phí và đơn giá để áp dụng đúng quy định thu phí.

- [ ] **S03-T01** — Thiết kế bảng fee_types, tách tính bắt buộc/tự nguyện khỏi phương thức xác định số tiền; không cố định danh sách loại phí trong schema.
- [ ] **S03-T02** — Phân loại khoản bắt buộc và tự nguyện; không tính công nợ cho khoản tự nguyện.
- [ ] **S03-T03** — API quản lý loại phí.
- [ ] **S03-T04** — Giao diện cấu hình đơn giá dịch vụ (2.500–16.500 đ/m²/tháng theo đề bài), quản lý (mặc định dự kiến 7.000 đ/m²/tháng).

### US12 – Tạo khoản thu bắt buộc

Là Quản trị viên, tôi muốn tạo khoản thu bắt buộc theo tháng để xác lập nghĩa vụ đóng phí.

- [ ] **S03-T05** — Thiết kế bảng fees và collection_periods.
- [ ] **S03-T06** — Xây dựng API tạo khoản thu.
- [ ] **S03-T07** — Thiết lập tháng thu, hạn đóng, đơn giá.
- [ ] **S03-T08** — Xây dựng giao diện tạo khoản thu.

### US13 – Tạo khoản đóng góp

Là Quản trị viên, tôi muốn tạo đợt đóng góp tự nguyện để tổ chức các đợt vận động mà không phát sinh công nợ bắt buộc.

- [ ] **S03-T09** — Xử lý khoản thu tự nguyện.
- [ ] **S03-T10** — Thiết lập thông tin đợt vận động.
- [ ] **S03-T11** — Xây dựng giao diện tạo khoản đóng góp.

### US14 – Tính phí từng hộ

Là Quản trị viên, tôi muốn tự động tính và xem trước phí của từng hộ để xác nhận số tiền phải thu chính xác.

- [ ] **S03-T12** — Thiết kế bảng household_fees lưu số tiền phải thu của từng hộ theo khoản thu; tách khỏi nguồn dữ liệu tính phí và lịch sử thanh toán.
- [ ] **S03-T13** — Xây dựng Fee Calculation Service: tách quy tắc tính tiền khỏi luồng tạo khoản thu, triển khai diện tích × đơn giá và đóng góp tự nguyện; dùng BigDecimal/DECIMAL, lưu đơn giá và diện tích tại thời điểm phát hành.
- [ ] **S03-T14** — Truy vấn hộ gia đình và diện tích.
- [ ] **S03-T15** — Xem trước danh sách số tiền.
- [ ] **S03-T16** — Xác nhận và lưu khoản thu bằng transaction; chống tạo trùng kỳ thu.

### US15 – Quản lý khoản thu

Là Quản trị viên, tôi muốn xem, tìm kiếm và điều chỉnh khoản thu để quản lý các khoản thu mà vẫn bảo toàn lịch sử giao dịch.

- [ ] **S03-T17** — API quản lý khoản thu.
- [ ] **S03-T18** — Giao diện danh sách khoản thu.
- [ ] **S03-T19** — Tìm kiếm, lọc theo tháng và loại phí.
- [ ] **S03-T20** — Kiểm soát sửa, xóa khoản thu đã phát sinh giao dịch.

### US16 – Thông báo thu phí

Là Quản trị viên, tôi muốn lập và in thông báo thu phí để thông tin số tiền cần đóng tới từng hộ.

- [ ] **S03-T21** — Tổng hợp khoản phải nộp.
- [ ] **S03-T22** — Xây dựng giao diện thông báo.
- [ ] **S03-T23** — In hoặc xuất danh sách thông báo.

### Kiểm thử chung của Sprint

- [ ] **S03-T24** — Kiểm thử: Đơn giá âm, thiếu dữ liệu, trùng mã/kỳ thu, tính sai số tiền, khoản tự nguyện và rollback khi lỗi.

## Tiêu chí hoàn thành sprint

- Cấu hình loại phí, tạo đợt thu bắt buộc và tự nguyện, xem trước và phát hành khoản thu theo hộ đáp ứng các user story.
- Các tình huống tại **S03-T24** được kiểm tra, bao gồm khoản tự nguyện không tạo công nợ bắt buộc và rollback khi lỗi.
- Các task được đối chiếu với Issue/Project và bằng chứng thực tế; ghi rõ kết quả kiểm thử, việc còn lại và kết quả review khi bàn giao.
