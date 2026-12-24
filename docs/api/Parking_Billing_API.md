# Khoản thu gửi xe — 2026-12-24

Phí gửi xe nằm tại Quản lý nhà xe → Phí gửi xe. ADMIN/MANAGER được dùng các endpoint dưới `/api/parking`; các thao tác ghi giữ session/CSRF hiện hữu. Đăng ký, duyệt và hủy xe giữ nguyên nghiệp vụ.

| Endpoint | Nội dung |
| --- | --- |
| GET `/rates` | Đơn giá hiện tại của MOTORBIKE/CAR, tiền dạng chuỗi thập phân |
| GET `/batches` | Danh sách bản nháp và khoản đã phát hành; UI lọc năm/tháng |
| GET `/batches/{month}` | `{batch,lines,draftVersion}`; month dạng YYYY-MM |
| POST `/batches` | Tạo bản nháp, 201 |
| PUT `/batches/{month}` | Sửa toàn bộ bản nháp, kể cả tháng thu, 204 |
| DELETE `/batches/{month}` | Xóa bản nháp, 204 |
| POST `/batches/{month}/issue` | `{draftVersion}` lấy từ detail; phát hành trực tiếp, 204 |

Body tạo/sửa: `{month,name,dueDate,description}`. Từ 2026-12-25 không nhập/gửi ngày chốt; hạn đóng không trước tháng thu, lỗi trả 400. Một khoản/tháng, trùng kỳ trả 409 và rollback. Bản nháp chưa tạo fees/household_fees; sửa/xóa được cả khi chưa có xe. Khoản đã phát hành chặn sửa/xóa và phát hành lại (409).

Tiền tự tính từ xe đăng ký có hiệu lực trong tháng thu và đơn giá xe máy/ô tô. Đăng ký/hủy xe có hiệu lực theo tháng; backend dùng đầu tháng thu làm mốc nội bộ, không phụ thuộc hạn đóng. Xe bắt đầu tháng sau hoặc đã hủy từ đầu tháng thu không được tính. Tổng nháp là tạm tính theo dữ liệu hiện tại. Khi xác nhận, backend khóa cùng thứ tự với đăng ký/duyệt/hủy xe, kiểm tra phiên bản và tạo nghĩa vụ/snapshot trong một transaction; đổi dữ liệu xe/đơn giá/nháp trả 409. Không có xe để thu trả 400, giữ bản nháp. UI chỉ mở xác nhận ngắn, không có bước phân bổ/xem trước bắt buộc. API preview/publish cũ giữ tương thích nhưng không được UI mới gọi.

V32 thêm name/due_date/description vào parking_batches, bổ sung thông tin từ fees cho khoản cũ; fee_id null nhận diện nháp. Không tạo lại nghĩa vụ hoặc thanh toán. Chi tiết khoản đã phát hành lấy snapshot và số phải thu hiện hữu, giữ các điều chỉnh đăng ký/hủy xe và lịch sử thanh toán.

Bỏ ngày chốt không cần migration mới: cột cutoff_date giữ tương thích backend cũ, nháp mới tự lưu đầu tháng thu; nháp cũ cũng tính theo tháng khi mở/phát hành, không yêu cầu nhập lại ngày chốt. Chỉ cập nhật mốc nội bộ của nháp khi lưu/phát hành; khoản đã phát hành không thay đổi.

Công nợ, tùy chọn bộ lọc và lịch sử dùng `feeCategory=PARKING` cho PARKING_V2. UTILITY chỉ gồm điện/nước/Internet; STANDARD loại cả bốn loại. Bỏ category vẫn tra cứu chung như cũ. Thống kê UI và tổng quan tách riêng phí xe, không tính lặp vào tiện ích. Khoản cũ giữ nguyên ID; chỉ đổi nơi hiển thị và phân loại.
