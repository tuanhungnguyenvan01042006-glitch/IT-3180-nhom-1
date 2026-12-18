# Cổng cư dân

Mỗi hộ đang hoạt động có tối đa một tài khoản đại diện. Tài khoản cư dân chỉ xem các khoản bắt buộc đã phát hành của hộ được liên kết, số đã đóng, còn lại, hạn đóng và lịch sử thanh toán.

## Cấp quyền

1. Cư dân đăng ký bằng số điện thoại và mật khẩu trên trang đăng ký.
2. Admin mở **Quản lý tài khoản**, chọn trạng thái **Hoạt động**, vai trò **Cư dân** và **Hộ đại diện**.
3. Admin xác minh người đại diện trước khi lưu. Hộ phải đang hoạt động và chưa có tài khoản đại diện khác.
4. Cư dân đăng nhập bằng số điện thoại để mở **Hóa đơn của hộ**.

Vai trò Cư dân tách biệt với Admin và Quản trị viên. Admin có thể khóa tài khoản hoặc thay đổi liên kết qua màn hình quản lý tài khoản. Việc đổi quyền làm hết hiệu lực phiên đăng nhập hiện tại.

Migration V22 thêm bảng liên kết và vai trò. Không tự liên kết tài khoản cũ theo số điện thoại. Kiểm tra và sao lưu database trước khi triển khai migration vào môi trường thật.
