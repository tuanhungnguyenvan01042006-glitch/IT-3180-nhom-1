# Cổng cư dân

Mỗi hộ đang hoạt động có tối đa một tài khoản đại diện. Tài khoản cư dân chỉ xem các khoản bắt buộc đã phát hành của hộ được liên kết, số đã đóng, còn lại, hạn đóng và lịch sử thanh toán.

## Cấp quyền

1. Cư dân đăng ký bằng số điện thoại và mật khẩu trên trang đăng ký.
2. Admin mở **Quản lý tài khoản**, chọn trạng thái **Hoạt động**, vai trò **Cư dân** và **Hộ đại diện**.
3. Admin xác minh người đại diện trước khi lưu. Hộ phải đang hoạt động và chưa có tài khoản đại diện khác.
4. Cư dân đăng nhập bằng số điện thoại để mở **Hóa đơn của hộ**.

Vai trò Cư dân tách biệt với Admin và Quản trị viên. Admin có thể khóa tài khoản hoặc thay đổi liên kết qua màn hình quản lý tài khoản. Việc đổi quyền làm hết hiệu lực phiên đăng nhập hiện tại.

## Gửi và duyệt minh chứng

1. Cư dân mở chi tiết hóa đơn, nhập số tiền đã chuyển, chọn ảnh minh chứng PNG hoặc JPEG tối đa 2 MB và bấm **Xác nhận đã chuyển tiền**.
2. Quản trị viên mở **Quản lý khoản thu → Xác nhận thanh toán**, xem ảnh và đối chiếu tiền thực nhận. Duyệt sẽ ghi vào sổ thanh toán. Từ chối cần nhập lý do để cư dân gửi lại.
3. Trang xác nhận thống kê theo kỳ và loại phí. Ngày gửi minh chứng đã duyệt được dùng để phân loại đúng hạn hoặc quá hạn. Giao dịch nhập trực tiếp dùng ngày ghi nhận.
4. Để sửa phí điện, nước, Internet của một hộ, mở thông báo đã phát hành, chọn **Chi tiết → Sửa phí của hộ**, nhập số tiền và lý do. Hệ thống lưu lịch sử và từ chối số tiền thấp hơn số đã đóng.

## Đóng góp tự nguyện

Trong **Khoản thu của hộ → Đóng góp tự nguyện**, cư dân xem các đợt đang nhận và lịch sử đóng góp của hộ. Cư dân nhập số tiền tự chọn và gửi ảnh minh chứng để quản lý duyệt tại **Xác nhận thanh toán**. Đóng góp không phát sinh công nợ. Ngày gửi minh chứng được dùng để xác định đợt còn mở khi duyệt.

Migration V22 thêm bảng liên kết và vai trò. Không tự liên kết tài khoản cũ theo số điện thoại. Kiểm tra và sao lưu database trước khi triển khai migration vào môi trường thật.

## Phương tiện và phí gửi xe

Trong **Không gian làm việc → Đăng ký phương tiện**, cư dân đăng ký biển số và loại xe cho hộ liên kết, hoặc xác nhận ngừng đăng ký. Nhà xe có 1.000 chỗ xe máy và 50 chỗ ô tô. Mỗi hộ tối đa 4 xe máy và 2 ô tô. Hệ thống kiểm tra chỗ trống và giới hạn khi đăng ký.

Trang **Quản lý nhà xe** hiển thị sức chứa, chỗ trống và danh sách xe. Chức năng phát hành phí theo tháng nằm ở **Quản lý khoản thu → Phí gửi xe**. Đơn giá là 70.000 đ/xe máy và 1.200.000 đ/ô tô mỗi tháng.

Xe đăng ký trước hoặc trong ngày hạn đóng sẽ bổ sung vào kỳ hiện tại đã phát hành. Sau hạn đóng, xe được tính từ tháng sau. Khi ngừng đăng ký, phí tháng hiện tại giữ nguyên và các kỳ sau bỏ xe đó. Nếu kỳ tương lai đã được thanh toán vượt số tiền sau điều chỉnh, cư dân cần liên hệ quản lý. Tiền đã ghi nhận được giữ nguyên, trạng thái hóa đơn tính lại theo số tiền còn thiếu.

Migration V25 bổ sung lịch sử điều chỉnh phí do đăng ký hoặc ngừng xe. Các kỳ đã qua được giữ nguyên.
