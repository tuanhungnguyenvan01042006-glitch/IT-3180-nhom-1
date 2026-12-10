# BlueMoon v1.0 — UI/UX Design Guidelines

## 1. Bối cảnh và mục tiêu

BlueMoon là ứng dụng web quản lý chung cư dành cho Quản trị viên và Admin. Người dùng thường xuyên tra cứu dữ liệu cư dân, quản lý khoản thu, ghi nhận thanh toán và xem báo cáo. Giao diện cần giúp họ làm việc nhanh, chính xác và dễ dàng, kể cả khi không thành thạo công nghệ.

Phạm vi thiết kế: v1.0, gồm tài khoản, tổng quan, quản lý căn hộ và cư dân, khoản thu, thanh toán, công nợ và báo cáo. Chưa triển khai phí gửi xe, điện, nước và Internet. Sử dụng React; thiết kế cần thuận tiện cho việc mở rộng sau này.

## 2. Phong cách thị giác (UI)

- **Phong cách chủ đạo:** Modern Enterprise Dashboard — hiện đại, chuyên nghiệp, tối giản, sáng sủa và đáng tin cậy. Không thiết kế theo kiểu website quảng cáo bất động sản.
- **Nhận diện:** lấy cảm hứng từ tên BlueMoon, sử dụng xanh dương làm màu chủ đạo, kết hợp nền trắng và xám nhạt.
- **Bảng màu gợi ý:** xanh navy `#17365D`, xanh dương `#2563EB`, nền `#F5F7FA`, bề mặt `#FFFFFF`, chữ `#172033`, viền `#E2E8F0`. Dùng xanh lá, cam và đỏ cho các trạng thái có ý nghĩa; luôn kèm nhãn rõ ràng.
- **Typography:** Inter hoặc Be Vietnam Pro, hỗ trợ tiếng Việt. Tiêu đề có phân cấp rõ, chữ dễ đọc, số liệu tài chính dễ so sánh.
- **Hình khối:** bo góc nhẹ, đường viền tinh tế, khoảng trắng hợp lý, hạn chế đổ bóng mạnh, gradient và hiệu ứng trang trí không cần thiết. Icon đồng nhất, đơn giản.
- **Tính nhất quán:** duy trì một Design System chung về màu sắc, font chữ, khoảng cách, biểu mẫu, bảng dữ liệu và trạng thái trên toàn bộ website.

## 3. Bố cục và điều hướng

- Ưu tiên bố cục quản trị với sidebar bên trái, thanh điều hướng trên cùng và vùng nội dung chính rộng rãi. Điều hướng được nhóm theo nghiệp vụ và quyền hạn.
- Các màn hình quản lý ưu tiên khả năng đọc, tìm kiếm và thao tác trên dữ liệu; các màn hình tổng quan, báo cáo ưu tiên phân cấp thông tin và trực quan hóa số liệu.
- Giao diện đăng nhập, đăng ký đơn giản, đồng bộ nhận diện với hệ thống. Thông báo thu phí và biên nhận có bố cục sạch, thuận tiện khi in.
- Thiết kế desktop-first (tham chiếu 1440 px), đồng thời thích ứng với laptop, tablet và điện thoại. Không để nội dung hoặc hành động quan trọng bị che khuất trên màn hình nhỏ.

## 4. Nguyên tắc trải nghiệm người dùng (UX)

- Điều hướng dễ hiểu, vị trí thao tác nhất quán; làm nổi bật hành động chính, hạn chế các bước không cần thiết.
- Thông tin trình bày có thứ tự ưu tiên, không nhồi nhét quá nhiều dữ liệu. Các thao tác tài chính cần thể hiện rõ đối tượng, số tiền và kết quả.
- Cung cấp phản hồi rõ ràng khi tải dữ liệu, lưu thành công, xảy ra lỗi hoặc không có dữ liệu. Giải thích lỗi bằng tiếng Việt và hướng dẫn cách xử lý.
- Xác nhận trước thao tác có hậu quả lớn như hủy giao dịch, xóa dữ liệu hoặc thay đổi quyền. Không hiển thị công nợ cho khoản đóng góp tự nguyện.
- Giao diện theo vai trò, không hiển thị dữ liệu cá nhân hoặc tài chính trái quyền. Đảm bảo độ tương phản, khả năng sử dụng bàn phím và trạng thái focus rõ ràng.
- Sử dụng tiếng Việt nhất quán; tiền theo VND, ngày theo `dd/MM/yyyy`, diện tích theo m². Dữ liệu minh họa phải là dữ liệu giả lập.

## 5. Yêu cầu dành cho UI/UX Design Agent

Dựa trên Sprint Backlog v1.0 để xác định các màn hình và luồng nghiệp vụ cần thiết. Chủ động lựa chọn bố cục, thành phần giao diện và cách trình bày phù hợp cho từng màn hình, miễn là tuân thủ định hướng chung trên. Ưu tiên tính thẩm mỹ, tính nhất quán và khả năng sử dụng thay vì sao chép một mẫu dashboard có sẵn.

Các lựa chọn màu sắc, font và bố cục là định hướng đề xuất, có thể tinh chỉnh nếu cải thiện trải nghiệm. Không tự bổ sung chức năng ngoài Backlog hoặc thay đổi quy tắc nghiệp vụ. Tài liệu này không quy định chi tiết component, route, trường dữ liệu hay thiết kế kỹ thuật của từng page.

## 6. Chuẩn nhất quán cho các lần chỉnh sửa UI

- Dùng một font chính toàn ứng dụng: ưu tiên Inter theo cấu hình hiện tại, có fallback hỗ trợ tiếng Việt. Bảo đảm font thực sự tải được; input, button, select và textarea kế thừa font. Không đổi font riêng theo trang.
- Thang chữ mục tiêu: nội dung 16 px, nhãn và bảng 14 px, chú thích 12 px, tiêu đề mục 20 px, tiêu đề trang 24 px; line-height nội dung 1.5. Dùng rem và token dùng chung để hỗ trợ phóng to; tránh các cỡ tùy ý ở từng component. Tiêu đề trang đăng nhập có thể lớn hơn theo bố cục riêng.
- Spacing dùng thang 4, 8, 12, 16, 24, 32 px: gap trường 16 px, padding card/modal 24 px trên desktop và 16 px trên mobile, padding ô bảng 12–16 px. Chuẩn hóa thành token chung khi triển khai, không thêm nhiều giá trị gần nhau.
- Tái sử dụng Button, Input, Select, Table, Modal, Toast và Confirm Dialog dùng chung theo cấu trúc thực tế; chưa yêu cầu thêm thư viện UI mới. Mục này là chuẩn cho công việc tiếp theo, không khẳng định các component đã tồn tại hoặc toàn bộ UI cũ đã đạt chuẩn.
- Mở biểu mẫu tạo/sửa, tìm kiếm nâng cao hoặc danh sách phụ trong modal ở giữa viewport có backdrop, thay cho panel xuất hiện dưới nút. Bộ lọc nhanh và lỗi từng trường vẫn có thể hiển thị tại chỗ. Modal có chiều rộng phù hợp nội dung, giới hạn theo viewport, nội dung dài cuộn được và hỗ trợ focus/bàn phím.
- Thay thông báo native của browser bằng thành phần ứng dụng: toast cho thành công, lỗi cạnh trường cho validation, dialog cho xác nhận/hủy/xóa và lỗi cần quyết định. Không biến mọi thông báo thành modal gây gián đoạn.
- Chuẩn hóa trong phạm vi màn hình được yêu cầu; việc chuẩn hóa toàn bộ giao diện là một công việc riêng. Kiểm tra trực quan và tương tác sau sửa, báo rõ phần chưa xác minh.
