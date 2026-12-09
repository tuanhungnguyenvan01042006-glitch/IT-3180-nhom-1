# BlueMoon

BlueMoon là dự án phần mềm hỗ trợ Ban quản trị chung cư quản lý dân cư và thu phí. Phiên bản v1.0 bao gồm tài khoản, căn hộ và hộ gia đình, nhân khẩu và cư trú, khoản thu, thanh toán, tra cứu và thống kê. Phí gửi xe, điện, nước và Internet dự kiến thuộc v2.0.

Dự án sử dụng Spring Boot và Maven cho backend, React, TypeScript và Vite cho frontend, MySQL và Flyway cho dữ liệu. Hiện có nền tảng khởi tạo; các chức năng nghiệp vụ và xác thực thuộc các sprint tiếp theo, chưa dùng cho vận hành thực tế.

## Môi trường phát triển

- Java 25, Node.js 24 và npm; backend có Maven Wrapper. Để dùng MySQL qua Compose cần Docker Engine đang chạy.
- Sao chép `.env.example` thành `.env`, đặt mật khẩu riêng và không commit file này. Chạy `docker compose up -d` tại thư mục gốc để khởi động MySQL; dữ liệu được giữ trong volume `mysql_data`.
- Spring không tự đọc `.env`: đặt `DB_URL`, `DB_USERNAME` và `DB_PASSWORD` trong môi trường chạy, khớp với cấu hình MySQL. Từ thư mục `backend`, chạy `.\mvnw.cmd spring-boot:run` trên Windows hoặc `bash ./mvnw spring-boot:run` trên hệ Unix.
- Trong `frontend`, chạy `npm ci` rồi `npm run dev`; kiểm tra bằng `npm run lint` và `npm run build`.
- Khi phát triển, mở địa chỉ Vite hiển thị trong terminal để dùng màn hình đăng ký; Vite chuyển các yêu cầu `/api` đến backend tại `http://localhost:8080`. Với bản build triển khai, máy chủ web cần chuyển tiếp `/api` đến backend cùng origin; cấu hình proxy Vite chỉ áp dụng khi chạy dev.
- Swagger UI dự kiến tại `http://localhost:8080/swagger-ui/index.html` sau khi backend khởi động. Hiện có API đăng ký tài khoản; các API nghiệp vụ khác tiếp tục được phát triển.

Backend đã được kiểm thử khởi động và OpenAPI với H2 và MySQL trên GitHub Actions. Chưa xác minh khởi động backend với MySQL trên máy cục bộ. Xem [trạng thái](docs/STATE.md).

## API đăng ký tài khoản

Gửi `POST /api/accounts/register` với JSON gồm `username`, `fullName`, `password`. Tên đăng nhập dài 3–50 ký tự ASCII chữ, số, dấu chấm hoặc gạch dưới và được lưu chữ thường; họ tên không rỗng, tối đa 100 ký tự; mật khẩu từ 8 ký tự, tối đa 72 byte UTF-8. Thành công trả `201` với `id` và `status: PENDING`; dữ liệu không hợp lệ trả `400`, tên đăng nhập đã tồn tại trả `409`. Tài khoản mới không có vai trò và cần Admin kích hoạt, cấp quyền khi chức năng đó được triển khai. Chưa có API đăng nhập hay quản trị tài khoản trong US01.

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
