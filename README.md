# BlueMoon

BlueMoon là dự án phần mềm hỗ trợ Ban quản trị chung cư quản lý dân cư và thu phí. Phiên bản v1.0 bao gồm tài khoản, căn hộ và hộ gia đình, nhân khẩu và cư trú, khoản thu, thanh toán, tra cứu và thống kê. Phí gửi xe, điện, nước và Internet dự kiến thuộc v2.0.

Dự án sử dụng Spring Boot và Maven cho backend, React, TypeScript và Vite cho frontend, MySQL và Flyway cho dữ liệu. Chức năng tài khoản đang được phát triển và review; chưa dùng cho vận hành thực tế.

Hướng dẫn chạy thử từ mã nguồn và tài khoản demo: [Cài đặt local](docs/Huong_Dan_Cai_Dat_Local.md).

Để mở lại preview với dữ liệu đã lưu, xem [Preview lưu bền vững](docs/Local_Resident_Preview.md).

## Môi trường phát triển

Sprint 05 đã được hoàn thiện và kiểm tra local, gồm Dashboard, thống kê khoản thu/hộ/thời gian/dân cư và xuất Excel. Đóng góp tự nguyện dùng nguồn riêng và không tạo công nợ. Profile `apartments` hiện nạp chuỗi migration tích hợp đến V20. Sao lưu database trước khi nâng cấp. Xem [báo cáo xác minh Sprint 05](docs/planning/sprints/Sprint_05_Acceptance_Report.md) và [hồi quy mới nhất](docs/REGRESSION_TEST_REPORT.md).

- Java 25, Node.js 24 và npm; backend có Maven Wrapper. Để dùng MySQL qua Compose cần Docker Engine đang chạy.
- Sao chép `.env.example` thành `.env`, đặt mật khẩu riêng và không commit file này. Chạy `docker compose up -d` tại thư mục gốc để khởi động MySQL; dữ liệu được giữ trong volume `mysql_data`.
- Trên Windows, tại root chạy `.\scripts\Start-BackendLocal.ps1`: script đọc `MYSQL_USER`/`MYSQL_PASSWORD` dạng giá trị literal trong `.env` (có thể bao quanh bằng nháy), dùng database `bluemoon` tại `127.0.0.1:3306` và bật profile `apartments`. Các biến môi trường `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` đã đặt được ưu tiên. Script không in mật khẩu.
- Nếu chạy trực tiếp, Spring không tự đọc `.env`: đặt `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` khớp MySQL; từ `backend` chạy `.\mvnw.cmd '-Dspring-boot.run.profiles=apartments' spring-boot:run` hoặc `bash ./mvnw -Dspring-boot.run.profiles=apartments spring-boot:run` trên Unix. Backend dùng port 8080.
- Trong `frontend`, chạy `npm ci` rồi `npm run dev`; kiểm tra bằng `npm run lint` và `npm run build`.
- Mở `http://localhost:5173`, đăng ký và đăng nhập sau khi Admin kích hoạt/cấp quyền. `ADMIN`/`MANAGER` có các màn hình Căn hộ, Hộ gia đình và nhân khẩu. Vite chuyển `/api` đến `http://localhost:8080`; cookie phiên và CSRF đi qua cùng origin. Với bản build triển khai, máy chủ web cần chuyển tiếp `/api` cùng origin.
- Swagger UI tại `http://localhost:8080/swagger-ui/index.html`. Profile `apartments` bật cả `bluemoon.apartments.data-enabled` và `bluemoon.apartments.api-enabled` và đăng ký API căn hộ, hộ, nhân khẩu, cư trú và biến động. Khi module cư dân đóng, request chưa xác thực vẫn trả 401. Bật API cần cờ dữ liệu và cả hai Flyway locations của profile.

Các thao tác ngừng sử dụng giữ dữ liệu lịch sử. Giao diện hỗ trợ tra cứu hộ theo mã/chủ hộ/căn hộ, quản lý nhân khẩu theo hộ, đăng ký/kết thúc/hủy tạm trú và tạm vắng, thêm/chuyển đến/chuyển đi/chuyển hộ, đổi chủ hộ/tách hộ và xem lịch sử. Chỉ hộ nháp được thêm/ngừng nhân khẩu qua CRUD; hộ ACTIVE dùng màn hình Biến động nhân khẩu. Xem [báo cáo 11 task còn lại và hướng dẫn manual](docs/planning/sprints/Sprint_02_Remaining_Report.md), [API cư dân](docs/api/Sprint_02_Resident_API.md) và [trạng thái](docs/STATE.md).

V11 thêm số căn hộ; số được chuẩn hóa chữ hoa, duy nhất, dùng để tra cứu, còn mã nội bộ được tạo tự động. Tầng hợp lệ 6–30, diện tích 40–350 m². Trước khi áp dụng V11, cần xử lý các căn hộ hiện hữu ngoài khoảng này; migration kiểm tra và dừng trước khi thay đổi schema, không tự xóa dữ liệu. Các căn hộ cũ hợp lệ được giữ nguyên và chưa có số căn hộ; cần cập nhật số đã xác minh.

Migration V8/V9 được kiểm tra trên database test riêng; khi khởi động lại backend với profile `apartments`, Flyway tự nâng schema trước đó. Không dùng `clean`, `repair`, `outOfOrder` hoặc sửa migration cũ. Các phiên đang chạy trước thay đổi cần khởi động lại để dùng mã mới; không có triển khai production trong lượt này.

### Schema sau khi tích hợp Sprint 03–05

Chuỗi migration thống nhất giữ V16 `voluntary_campaign_category` của Sprint 03, tiếp theo V17 `payments`, V18 `payment_adjustments`, V19 `voluntary_payment_sources` và V20 `account_login_attempts`. Database Sprint 03 đã có V16 có thể nâng cấp tiếp. Database từng chạy V16 `payments` hoặc V17/V18 của nhánh Sprint 04/05 cũ có lịch sử khác: dùng database phát triển mới; không dùng `repair`, `clean` hoặc sửa lịch sử để ép tương thích. Số phiên bản trong báo cáo Sprint 04/05 trước tích hợp phản ánh nhánh cũ.

Các migration thanh toán dùng cú pháp MySQL mà H2 không hỗ trợ đầy đủ (`DROP CHECK`, `ALTER TABLE` nhiều thao tác). Kiểm thử tích hợp schema/thanh toán/báo cáo dùng runner MySQL cô lập bên dưới; runner cấp database riêng cho cả kiểm thử khoản thu và trình duyệt.

### Kiểm thử tích hợp local

Frontend: `npm.cmd test`, `npm.cmd run lint`, `npm.cmd run build` trong `frontend`. Backend H2: `.\mvnw.cmd --batch-mode verify` trong `backend` (browser test chỉ chạy khi có biến bên dưới).

Tại root, sau khi build frontend, chạy regression với MySQL 8.4 riêng và Edge headless:

```powershell
$env:APARTMENTS_UI_DIST = (Resolve-Path .\frontend\dist).Path
.\scripts\Test-ApartmentsMySql.ps1
```

Runner tạo container test dùng tmpfs, cổng ngẫu nhiên và credential tạm; dừng container riêng khi kết thúc. Không dùng database/volume Compose local, không chạy `clean`, `repair` hay `outOfOrder`. Có thể chọn test bằng `-Tests 'ResidentSecurityIntegrationTests,ApartmentApiTests'`. `BROWSER_PATH` cho phép chọn Chromium/Edge khác; mặc định dùng Microsoft Edge trên Windows. Test browser tạo tài khoản tổng hợp trong DB test và đăng nhập bằng form thật; proxy test không thêm quyền hoặc header giả.

Nếu PowerShell 5 chạy Maven Wrapper gặp lỗi `.Target[0]` null, có thể truyền đường dẫn Maven **3.10.2** đã được wrapper tải vào `-MavenExecutable`; xem lệnh cụ thể trong báo cáo Sprint 02. Không đổi phiên bản dependency hoặc sửa wrapper để vượt lỗi môi trường.

### Môi trường HTTPS

Bật `SPRING_PROFILES_ACTIVE=apartments,production` cho backend triển khai và phục vụ frontend cùng origin với `/api` qua HTTPS. Profile `production` bật cờ `Secure` trên cookie phiên, tắt Swagger/OpenAPI và vô hiệu hóa bootstrap tài khoản demo. Cấp cấu hình DB qua môi trường triển khai và xác minh các biến override của Spring khi kiểm tra trên staging. Local HTTP tiếp tục dùng profile `apartments`.

## API đăng ký tài khoản

Gửi `POST /api/accounts/register` với JSON gồm `username`, `fullName`, `phoneNumber`, `password`. Số điện thoại bắt buộc, gồm 10–15 chữ số và không trùng tài khoản khác. Tên đăng nhập dài 3–50 ký tự ASCII chữ, số, dấu chấm hoặc gạch dưới và được lưu chữ thường; họ tên không rỗng, tối đa 100 ký tự; mật khẩu từ 8 ký tự, tối đa 72 byte UTF-8. Thành công trả `201` với `id` và `status: PENDING`; dữ liệu không hợp lệ trả `400`, tên đăng nhập hoặc số điện thoại đã tồn tại trả `409`. Tài khoản mới không có vai trò và cần Admin kích hoạt, cấp quyền.

## Xác thực và quản lý tài khoản

Các API dùng phiên cookie cùng origin. Lấy `GET /api/auth/csrf`, gửi giá trị `token` qua header được chỉ định (`X-CSRF-TOKEN`) cùng cookie phiên cho mỗi yêu cầu thay đổi dữ liệu, kể cả đăng ký và đăng nhập. `POST /api/auth/login` nhận `phoneNumber`, `password`; `POST /api/auth/logout` kết thúc phiên. `GET`/`PUT /api/account/me` xem hoặc cập nhật `fullName`; `POST /api/account/password` nhận `currentPassword`, `newPassword` và yêu cầu đăng nhập lại sau khi đổi. Chỉ `ADMIN` có quyền `GET /api/admin/users` và `PUT /api/admin/users/{id}` với `status` và danh sách `roles`. Trạng thái là `PENDING`, `ACTIVE`, `LOCKED`; tài khoản `ACTIVE` phải có ít nhất một vai trò. Admin không tự sửa trạng thái hay vai trò của chính mình.

Các tài khoản tạo trước migration V10 giữ nguyên dữ liệu nhưng chưa có số điện thoại, vì vậy chưa thể đăng nhập sau khi cập nhật. Người quản trị cơ sở dữ liệu cần xác minh danh tính và bổ sung số điện thoại hợp lệ, duy nhất cho từng tài khoản; không tự gán số điện thoại chưa được xác minh.

**Lưu ý tích hợp:** nhánh Sprint 1 trước tích hợp đã dùng V4 cho số điện thoại, còn nhánh Sprint 2 dùng V4 cho căn hộ. Chuỗi tích hợp giữ V4–V9 của Sprint 2 và thêm số điện thoại ở V10. Database đã áp dụng V4 số điện thoại từ nhánh cũ không tương thích với lịch sử này: không chạy trực tiếp, không dùng `repair`, `clean` hoặc sửa lịch sử Flyway. Cần sao lưu và xây dựng, kiểm thử kế hoạch chuyển dữ liệu riêng trước khi sử dụng; liên hệ nhóm phụ trách database. Việc nâng cấp database đã có V4–V9 của Sprint 2 và việc tạo database sạch phải được kiểm thử trước khi triển khai.

Thông tin hồ sơ của tài khoản đang đăng nhập trả thêm `phone_number` để hiển thị số điện thoại; trường này hiện chỉ đọc trên giao diện hồ sơ.

Hai vai trò là `ADMIN` (Admin) và `MANAGER` (Quản trị viên). Quản trị tài khoản chỉ dành cho `ADMIN`; quản lý căn hộ/hộ/nhân khẩu dành cho cả hai. Các tính năng thu phí dự kiến dành cho Quản trị viên. Thay đổi trạng thái hoặc vai trò, và đổi mật khẩu, làm vô hiệu phiên hiện có.

### Thiết lập Admin đầu tiên

Ở chế độ thông thường không có mật khẩu mặc định hoặc tài khoản Admin tự tạo; chế độ local-demo tùy chọn được mô tả trong hướng dẫn cài đặt local. Trên cơ sở dữ liệu phát triển riêng, đăng ký tài khoản trước; người quản trị database có thẩm quyền xác nhận đúng tài khoản, rồi trong một transaction gán vai trò `ADMIN` và chuyển trạng thái thành `ACTIVE` trực tiếp trong `users` và `user_roles`. Không đưa mật khẩu hoặc dữ liệu cư dân vào mã nguồn. Sau đó đăng nhập và quản lý các tài khoản khác qua giao diện; quy trình bootstrap cho môi trường vận hành cần được nhóm phê duyệt trước khi sử dụng thực tế.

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
