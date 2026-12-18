# SPRINT 1 — QUẢN LÝ PHƯƠNG TIỆN & PHÍ GỬI XE

Nguồn: `BlueMoon_V2_Sprint_Backlog-1.xlsx`, sheet `Sprint 1`. Nội dung và trạng thái dưới đây được giữ theo nguồn; Todo không phải xác nhận đã triển khai.

Mục tiêu Sprint: Hoàn thiện vòng đời đăng ký phương tiện theo hộ và tạo khoản phí gửi xe hàng tháng, sẵn sàng chuyển sang luồng thu phí V1.

## Use cases

| Mã Use Case | Tên Use Case | Actor | Tiền điều kiện | Luồng chính | Hậu điều kiện |
| --- | --- | --- | --- | --- | --- |
| UC-V2-01 | Quản lý phương tiện | Ban quản trị / Quản trị viên | Hộ gia đình đã tồn tại; người dùng có quyền quản lý. | Chọn hộ → thêm/sửa thông tin xe (loại xe, biển số, trạng thái/ngày hiệu lực) → kiểm tra hợp lệ → lưu và xem danh sách. | Phương tiện được lưu và gắn đúng hộ; có thể tra cứu/cập nhật theo quyền. |
| UC-V2-02 | Tạo khoản phí gửi xe theo tháng | Quản trị viên / Kế toán | Có hộ và phương tiện đang hiệu lực; đã cấu hình đơn giá. | Chọn kỳ → tổng hợp xe máy/ô tô theo hộ → xem trước số tiền → xác nhận phát hành → tạo khoản phải thu từng hộ. | Khoản phí đúng số xe và đơn giá, không trùng kỳ; lưu căn cứ tính tại thời điểm phát hành. |

## User stories

| Mã US | Tên User Story | Mô tả User Story | Use Case liên quan |
| --- | --- | --- | --- |
| US29 | Đăng ký và quản lý phương tiện | Là Ban quản trị, tôi muốn quản lý phương tiện gắn với từng hộ để xác định số xe cần thu phí hàng tháng. | UC-V2-01 |
| US30 | Tạo phí gửi xe hàng tháng | Là Kế toán, tôi muốn hệ thống tính phí gửi xe theo số xe đăng ký của từng hộ để lập khoản thu chính xác. | UC-V2-02 |

## Task backlog

| Task ID | User Story | Use Case | Mô tả Task | Nhóm công việc | Ưu tiên | Trạng thái |
| --- | --- | --- | --- | --- | --- | --- |
| S1-T01 | US29 | UC-V2-01 | Chốt quy tắc phương tiện: loại xe, trường dữ liệu, trạng thái và ngày hiệu lực. | Phân tích | Cao | Todo |
| S1-T02 | US29 | UC-V2-01 | Thiết kế migration Flyway cho bảng phương tiện và quan hệ với hộ gia đình. | Backend/DB | Cao | Todo |
| S1-T03 | US29 | UC-V2-01 | Xây dựng Entity, Repository, DTO cho phương tiện theo cấu trúc module hiện tại. | Backend | Cao | Todo |
| S1-T04 | US29 | UC-V2-01 | Xây dựng API thêm phương tiện và kiểm tra hộ gia đình tồn tại. | Backend | Cao | Todo |
| S1-T05 | US29 | UC-V2-01 | Xây dựng API sửa thông tin và thay đổi trạng thái/ngày hiệu lực phương tiện. | Backend | Cao | Todo |
| S1-T06 | US29 | UC-V2-01 | Xây dựng API danh sách, chi tiết, tìm kiếm theo hộ/biển số/loại xe. | Backend | Trung bình | Todo |
| S1-T07 | US29 | UC-V2-01 | Validate loại xe, biển số, dữ liệu bắt buộc và xử lý trùng biển số theo quy tắc đã chốt. | Backend | Cao | Todo |
| S1-T08 | US29 | UC-V2-01 | Xây dựng giao diện danh sách phương tiện theo hộ và bộ lọc. | Frontend | Cao | Todo |
| S1-T09 | US29 | UC-V2-01 | Xây dựng form thêm/sửa phương tiện và xác nhận ngừng đăng ký. | Frontend | Cao | Todo |
| S1-T10 | US30 | UC-V2-02 | Chốt cấu hình đơn giá: xe máy 70.000đ, ô tô tạm tính 1.200.000đ/xe/tháng. | Phân tích/Backend | Cao | Todo |
| S1-T11 | US30 | UC-V2-02 | Mở rộng cấu hình loại phí V1 hoặc bổ sung cấu hình đơn giá có hiệu lực; không hard-code trên UI. | Backend/DB | Cao | Todo |
| S1-T12 | US30 | UC-V2-02 | Xây dựng Parking Fee Calculation Service tổng hợp xe hợp lệ theo hộ và loại xe. | Backend | Cao | Todo |
| S1-T13 | US30 | UC-V2-02 | Tích hợp kết quả tính phí với mô hình khoản thu và household_fees V1. | Backend | Cao | Todo |
| S1-T14 | US30 | UC-V2-02 | Xây dựng API xem trước và xác nhận tạo khoản phí gửi xe theo tháng. | Backend | Cao | Todo |
| S1-T15 | US30 | UC-V2-02 | Chống tạo trùng loại phí/kỳ; lưu đơn giá và số lượng xe làm căn cứ phát hành. | Backend/DB | Cao | Todo |
| S1-T16 | US30 | UC-V2-02 | Xây dựng giao diện chọn kỳ, xem trước số xe/số tiền và xác nhận phát hành. | Frontend | Cao | Todo |
| S1-T17 | US29–30 | UC-V2-01/02 | Test API/service: hộ không tồn tại, biển số trùng, xe ngừng hiệu lực, nhiều xe và tính đơn giá. | Kiểm thử | Cao | Todo |
| S1-T18 | US29–30 | UC-V2-01/02 | Kiểm thử migration, phân quyền, giao diện và hồi quy màn hình hộ/khoản thu V1. | Kiểm thử | Cao | Todo |

## Ghi chú liên quan từ V2 Sprint Plan

- **N01 — Đơn giá gửi ô tô:** Tạm lập kế hoạch theo 1.200.000 đồng/xe/tháng. PDF ghi “1.200.000 nghìn đồng”, cần nhóm xác nhận lại đơn vị trước khi cấu hình chính thức.
- **N03 — Kỳ thu và xe phát sinh giữa tháng:** Đề bài nêu thu theo tháng nhưng chưa quy định tính tròn tháng hay prorate. Tạm tính đủ tháng theo số xe còn hiệu lực tại thời điểm chốt kỳ; cần nhóm xác nhận.
- **N04 — Tích hợp V1:** Tái sử dụng loại phí, khoản thu, khoản phải thu từng hộ, Payment Service, công nợ và thống kê V1; chỉ mở rộng khi rà soát code cho thấy thiếu.
- **N05 — Bảo toàn dữ liệu:** Không xóa cứng giao dịch đã thanh toán; dùng cơ chế điều chỉnh/lưu lịch sử sẵn có của V1.

## Ràng buộc triển khai của người dùng

- Chỉ triển khai và chạy local; chưa commit/push hoặc cập nhật GitHub.
- Không sửa schema hoặc dữ liệu database gốc. Migration V2 chỉ áp dụng trên database phát triển/kiểm thử riêng.
- Hỏi trước khi thực hiện khác tài liệu; chưa tự quyết định những nghiệp vụ còn mở.

## Điểm cần xác nhận trước khi triển khai

- Excel gọi actor là Kế toán; V1 chỉ có ADMIN/MANAGER. Đề xuất dùng hai vai trò hiện có, không thêm vai trò.
- Chốt trường dữ liệu xe, ngày hiệu lực và quy tắc trùng biển số (S1-T01/S1-T07).
- N03 chưa xác nhận: đề xuất thu đủ tháng theo xe hiệu lực tại ngày chốt kỳ do người dùng chọn; không tính theo ngày.
- Mức xe máy 70.000 và ô tô 1.200.000 đồng/xe/tháng đã được người dùng nêu trong yêu cầu ban đầu.

Trạng thái triển khai: đã chuyển tài liệu; đang chờ chốt các điểm nghiệp vụ trên, chưa viết chức năng V2.
