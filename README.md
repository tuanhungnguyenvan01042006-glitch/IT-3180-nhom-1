# BlueMoon

BlueMoon là dự án phần mềm hỗ trợ Ban quản trị chung cư quản lý dân cư và thu phí. Phiên bản v1.0 bao gồm tài khoản, căn hộ và hộ gia đình, nhân khẩu và cư trú, khoản thu, thanh toán, tra cứu và thống kê. Phí gửi xe, điện, nước và Internet dự kiến thuộc v2.0.

Dự án sử dụng Spring Boot và Maven cho backend, React, TypeScript và Vite cho frontend, MySQL và Flyway cho dữ liệu. Chức năng tài khoản đang được phát triển và review; chưa dùng cho vận hành thực tế.

## Môi trường phát triển

- Java 25, Node.js 24 và npm; backend có Maven Wrapper. Để dùng MySQL qua Compose cần Docker Engine đang chạy.
- Sao chép `.env.example` thành `.env`, đặt mật khẩu riêng và không commit file này. Chạy `docker compose up -d` tại thư mục gốc để khởi động MySQL; dữ liệu được giữ trong volume `mysql_data`.
- Spring không tự đọc `.env`: đặt `DB_URL`, `DB_USERNAME` và `DB_PASSWORD` trong môi trường chạy, khớp với cấu hình MySQL. Từ thư mục `backend`, chạy `.\mvnw.cmd spring-boot:run` trên Windows hoặc `bash ./mvnw spring-boot:run` trên hệ Unix.
- Trong `frontend`, chạy `npm ci` rồi `npm run dev`; kiểm tra bằng `npm run lint` và `npm run build`.
- Khi phát triển, mở địa chỉ Vite hiển thị trong terminal để dùng màn hình đăng ký; Vite chuyển các yêu cầu `/api` đến backend tại `http://localhost:8080`. Với bản build triển khai, máy chủ web cần chuyển tiếp `/api` đến backend cùng origin; cấu hình proxy Vite chỉ áp dụng khi chạy dev.
- Swagger UI dự kiến tại `http://localhost:8080/swagger-ui/index.html` sau khi backend khởi động. Hiện có API đăng ký tài khoản; các API nghiệp vụ khác tiếp tục được phát triển.

Backend đã được kiểm thử khởi động và OpenAPI với H2 và MySQL trên GitHub Actions. MySQL cục bộ qua Docker Compose và khởi động backend với migration V1–V3 đã được xác minh. Xem [trạng thái](docs/STATE.md).

## API đăng ký tài khoản

Gửi `POST /api/accounts/register` với JSON gồm `username`, `fullName`, `phoneNumber`, `password`. Số điện thoại bắt buộc, gồm 10–15 chữ số và không trùng tài khoản khác. Tên đăng nhập dài 3–50 ký tự ASCII chữ, số, dấu chấm hoặc gạch dưới và được lưu chữ thường; họ tên không rỗng, tối đa 100 ký tự; mật khẩu từ 8 ký tự, tối đa 72 byte UTF-8. Thành công trả `201` với `id` và `status: PENDING`; dữ liệu không hợp lệ trả `400`, tên đăng nhập hoặc số điện thoại đã tồn tại trả `409`. Tài khoản mới không có vai trò và cần Admin kích hoạt, cấp quyền.

## Xác thực và quản lý tài khoản

Các API dùng phiên cookie cùng origin. Lấy `GET /api/auth/csrf`, gửi giá trị `token` qua header được chỉ định (`X-CSRF-TOKEN`) cùng cookie phiên cho mỗi yêu cầu thay đổi dữ liệu, kể cả đăng ký và đăng nhập. `POST /api/auth/login` nhận `phoneNumber`, `password`; `POST /api/auth/logout` kết thúc phiên. `GET`/`PUT /api/account/me` xem hoặc cập nhật `fullName`; `POST /api/account/password` nhận `currentPassword`, `newPassword` và yêu cầu đăng nhập lại sau khi đổi. Chỉ `ADMIN` có quyền `GET /api/admin/users` và `PUT /api/admin/users/{id}` với `status` và danh sách `roles`. Trạng thái là `PENDING`, `ACTIVE`, `LOCKED`; tài khoản `ACTIVE` phải có ít nhất một vai trò. Admin không tự sửa trạng thái hay vai trò của chính mình.

Các tài khoản tạo trước migration V4 giữ nguyên dữ liệu nhưng chưa có số điện thoại, vì vậy chưa thể đăng nhập sau khi cập nhật. Người quản trị cơ sở dữ liệu cần xác minh danh tính và bổ sung số điện thoại hợp lệ, duy nhất cho từng tài khoản; không tự gán số điện thoại chưa được xác minh.

Thông tin hồ sơ của tài khoản đang đăng nhập trả thêm `phone_number` để hiển thị số điện thoại; trường này hiện chỉ đọc trên giao diện hồ sơ.

Các vai trò hiện có là `ADMIN`, `ACCOUNTANT`, `MANAGER`. Các quyền nghiệp vụ cho kế toán và ban quản trị sẽ được xác định khi triển khai module tương ứng; hiện chỉ có phân quyền quản trị tài khoản và chức năng cá nhân. Thay đổi trạng thái hoặc vai trò, và đổi mật khẩu, làm vô hiệu phiên hiện có của tài khoản. Khi triển khai HTTPS, đặt `SESSION_COOKIE_SECURE=true` và cấu hình proxy cùng origin; không dùng mặc định cookie HTTP cho môi trường vận hành.

### Thiết lập Admin đầu tiên

Không có mật khẩu mặc định hoặc tài khoản Admin tự tạo. Trên cơ sở dữ liệu phát triển riêng, đăng ký tài khoản trước; người quản trị database có thẩm quyền xác nhận đúng tài khoản, rồi trong một transaction gán vai trò `ADMIN` và chuyển trạng thái thành `ACTIVE` trực tiếp trong `users` và `user_roles`. Không đưa mật khẩu hoặc dữ liệu cư dân vào mã nguồn. Sau đó đăng nhập và quản lý các tài khoản khác qua giao diện; quy trình bootstrap cho môi trường vận hành cần được nhóm phê duyệt trước khi sử dụng thực tế.

Ví dụ trên MySQL phát triển, thay `ten_dang_nhap_da_xac_minh` bằng tài khoản đã đăng ký và kiểm tra kết quả truy vấn trước khi chạy phần còn lại:

```sql
SELECT id, username, status FROM users WHERE username = 'ten_dang_nhap_da_xac_minh';
START TRANSACTION;
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id FROM users u JOIN roles r ON r.name = 'ADMIN'
WHERE u.username = 'ten_dang_nhap_da_xac_minh' AND u.status = 'PENDING';
UPDATE users SET status = 'ACTIVE', auth_version = auth_version + 1
WHERE username = 'ten_dang_nhap_da_xac_minh' AND status = 'PENDING';
COMMIT;
```

## Tài liệu

- [Kế hoạch phát hành v1.0](docs/planning/Release_Plan_v1.0.md): sprint, user story và task.
- Backlog: [Sprint 01](docs/planning/sprints/Sprint_01_Backlog.md), [Sprint 02](docs/planning/sprints/Sprint_02_Backlog.md), [Sprint 03](docs/planning/sprints/Sprint_03_Backlog.md), [Sprint 04](docs/planning/sprints/Sprint_04_Backlog.md), [Sprint 05](docs/planning/sprints/Sprint_05_Backlog.md), [Sprint 06](docs/planning/sprints/Sprint_06_Backlog.md).
- [Kế hoạch công việc cho bốn người](docs/planning/Ke_Hoach_Cong_Viec_4_Nguoi.md): phân công đề xuất và cách phối hợp các module.
- [Trạng thái dự án](docs/STATE.md): tóm tắt hiện trạng, trở ngại và bước tiếp theo.
- [GitHub Project BlueMoon](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2): theo dõi và phân công công việc; quyền truy cập được cấp riêng.
- [Hướng dẫn đóng góp](CONTRIBUTING.md): quy trình phối hợp và bàn giao.
- [Quy tắc làm việc nhóm](docs/QUY_TAC_LAM_VIEC_NHOM.md): quy trình chung cho thành viên và agent.
- [Hướng dẫn agent](AGENTS.md): quy tắc kỹ thuật và nghiệp vụ cho agent.
- [Nhật ký thay đổi](CHANGELOG.md): các thay đổi đáng chú ý.
- [Quyết định dự án](docs/DECISIONS.md): các quyết định quan trọng và hệ quả.
- [Yêu cầu và phạm vi](docs/planning/requirements_v1.0.md), [use case](docs/planning/use_cases.md), [kiến trúc](docs/planning/architecture.md) và [ERD khái niệm](docs/planning/erd_v1.0.md).
