---
name: bluemoon-ui-consistency
description: Thiết kế, sửa hoặc review giao diện React BlueMoon; chuẩn hóa typography, spacing, biểu mẫu, modal và thông báo theo hệ thống thiết kế của dự án.
---

# BlueMoon UI consistency

Đọc `AGENTS.md`, `docs/BlueMoon_UI_UX_Design_Guidelines.md` và backlog liên quan từ repository root trước khi sửa UI. Các đường dẫn tài liệu trong skill này tính từ repository root.

## Áp dụng

- Xác định hành động và quy tắc nghiệp vụ trước khi chọn giao diện. Hỏi khi điều chưa rõ làm thay đổi nghiệp vụ; không tự thêm trường, chức năng hoặc quy tắc tài chính.
- Kiểm tra component và CSS hiện hữu trong `frontend/src`; tái sử dụng hoặc chuẩn hóa component dùng chung thay vì tạo biến thể cục bộ cho mỗi trang.
- Dùng skill `ui-ux-pro-max` để tham khảo khi có sẵn. Tài liệu BlueMoon và yêu cầu hiện tại quyết định kết quả; không sinh lại bảng màu hay đổi phong cách cho từng màn hình. Nếu skill tham khảo không có, tiếp tục theo tài liệu BlueMoon.
- Áp dụng typography, spacing và hành vi tương tác ở mục 6 của hướng dẫn thiết kế. Giữ phạm vi sửa đúng yêu cầu; ghi riêng những màn hình cũ chưa được chuẩn hóa.

## Modal và phản hồi

- Thao tác mở biểu mẫu tạo/sửa, tìm kiếm nâng cao hoặc danh sách phụ dùng modal giữa viewport có backdrop; không chèn panel ngay dưới button. Giữ bộ lọc nhanh hoặc lỗi từng trường tại vị trí liên quan.
- Không dùng `window.alert`, `window.confirm`, `window.prompt` cho tương tác sản phẩm. Dùng toast cho thành công, lỗi tại trường cho validation, dialog cho xác nhận có hậu quả lớn.
- Modal phải có tên truy cập, focus ban đầu hợp lý, giữ Tab trong hộp thoại, trả focus về nút mở và chặn tương tác nền. Có nút đóng; Escape đóng khi an toàn. Không mất dữ liệu đang nhập do click nền vô ý. Nội dung dài cuộn bên trong, nút thao tác vẫn truy cập được trên màn hình nhỏ.
- Thông báo bất đồng bộ dùng vùng thông báo truy cập được; không tự đóng lỗi quan trọng trước khi người dùng đọc hoặc xử lý.

## Kiểm chứng

- Kiểm tra giao diện được render ở desktop và viewport nhỏ nếu có công cụ trình duyệt; thử mở/đóng modal, bàn phím, lỗi/rỗng/đang tải và submit lặp khi liên quan.
- Kiểm tra font thực tế tải được, chữ tiếng Việt, phân cấp cỡ chữ và khoảng cách giữa các component; không chỉ dựa vào build thành công.
- Chạy lint/build và các kiểm thử liên quan theo lệnh thực tế của dự án. Báo rõ nếu chưa kiểm tra trực quan hoặc tương tác được; không tuyên bố UI đã đạt chỉ từ việc đọc mã.
