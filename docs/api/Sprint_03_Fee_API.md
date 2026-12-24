# API cấu hình khoản thu — US11–US13

## Cập nhật bản nháp phí nội bộ — 2026-12-24

- `POST /api/fees` với phí bắt buộc chỉ tạo nháp (`published=false`), không tự preview/phát hành. `dueDate` phải từ ngày đầu tháng `month` trở đi; sai trả 400 và không lưu bản nháp/kỳ thu.
- `PUT /api/fees/{id}` bổ sung `feeTypeId`, `month` (`YYYY-MM`) cho nháp phí nội bộ. Có thể gửi cùng `name`, `description`, `dueDate`, `unitPrice` để sửa toàn bộ thông tin. Bỏ feeTypeId/month giữ giá trị hiện có cho client cũ.
- Loại phí đích phải là bắt buộc, AREA, active; hạn kiểm tra theo tháng mới và giá kiểm tra theo loại mới. Trùng loại phí/tháng trả 409; mọi thông tin/kỳ giữ nguyên khi request thất bại. Gửi lại cùng giá trị hợp lệ được phép.
- Khoản đã phát hành: PUT/DELETE trả 409, kể cả chưa có thanh toán. Nháp được xóa và giải phóng loại phí/tháng để tạo lại.
- UI danh sách dùng năm/tháng của period_month để lọc, không dùng hạn đóng; tạo/sửa thành công tự chọn đúng kỳ vừa lưu.

Các API yêu cầu phiên ACTIVE có vai trò ADMIN hoặc MANAGER; request thay đổi phải có CSRF theo API tài khoản. ID loại phí hiện là số nguyên; tiền dùng số thập phân chính xác, client có thể gửi chuỗi thập phân.

- `GET /api/fees/types`: danh sách loại phí.
- `POST /api/fees/types`: `name`, `unitPrice`, tùy chọn `active`; backend sinh `code` duy nhất, loại mới luôn bắt buộc và tính theo diện tích. Không gửi `code` hay loại tự nguyện.
- `PUT /api/fees/types/{id}`: cùng dữ liệu; mã, tính bắt buộc và phương thức không thay đổi. Có thể cập nhật tên, đơn giá và trạng thái.
- `GET /api/fees`: danh sách khoản thu và kỳ tương ứng.
- `GET /api/fees/{id}/preview`: xem thử phí bắt buộc theo các hộ và căn hộ đang ACTIVE; tiền, diện tích và ID trả chuỗi chính xác. Đây là dữ liệu tạm thời tại thời điểm xem, không phát hành hoặc lưu nghĩa vụ. Với khoản tự nguyện, trả danh sách rỗng `[]`.
- `POST /api/fees`: bắt buộc gồm `feeTypeId`, `name`, `month` (YYYY-MM), `dueDate` (YYYY-MM-DD), `unitPrice`. Từ 2026-12-12, tự nguyện gồm `voluntary: true`, `name`, `endsOn` (YYYY-MM-DD) sau hôm nay theo Asia/Ho_Chi_Minh; không gửi `feeTypeId` hoặc `startsOn`. Backend tự lưu starts_on=hôm nay, published=true trong cùng transaction; không tạo công nợ. Cả hai có thể kèm `description`. Phí bắt buộc vẫn cần xem trước và phát hành riêng; loại/đợt tự nguyện cũ được giữ để đọc lịch sử.

- `POST /api/fees/{id}/publish`: khoản bắt buộc gửi nguyên danh sách từ preview để xác nhận; từ chối nếu dữ liệu thay đổi, rỗng hoặc đã phát hành. Transaction lưu snapshot theo từng hộ. Khoản tự nguyện gửi `[]`, chỉ đánh dấu phát hành để mở ghi nhận đóng góp, không tạo `household_fees` hoặc công nợ; phát hành lại trả 409.
- `GET /api/fees/{id}/notices`: thông báo từ snapshot đã phát hành.
- `PUT /api/fees/{id}`: sửa tên, mô tả và với khoản bắt buộc có thể sửa `dueDate`, `unitPrice`; `DELETE /api/fees/{id}` xóa khoản chưa phát hành. Khoản đã phát hành không được sửa/xóa.

Loại SERVICE mặc định 2.500 đ/m², MANAGEMENT 7.000 đ/m²; đơn giá được cấu hình. Một loại phí bắt buộc chỉ có một khoản thu mỗi tháng. Đợt tự nguyện không có đơn giá hay công nợ bắt buộc. V16 thêm một loại nội bộ cố định để liên kết các đợt tự nguyện mới với schema hiện tại; không yêu cầu người dùng tạo loại này. V14 dùng bảng riêng cho ràng buộc duy nhất kỳ bắt buộc; V15 lưu snapshot diện tích, đơn giá và số tiền theo hộ. Số tiền làm tròn hai chữ số thập phân bằng HALF_UP.
