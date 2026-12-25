# Khởi tạo tài khoản khi triển khai lần đầu

## Chạy đơn giản bằng Docker Compose

1. Cài và mở Docker Desktop. Nhận riêng file `bootstrap-accounts.env` từ người bàn giao và đặt tại `local-data/bootstrap-accounts.env` trong thư mục dự án. File này chứa cả mật khẩu MySQL và bốn tài khoản, không có trong Git. Không sửa hoặc gửi công khai file.
2. Mở terminal tại thư mục gốc và chạy:

```powershell
docker compose -f compose.deploy.yaml up -d --build
```

3. Đợi các dịch vụ sẵn sàng, mở `http://127.0.0.1:15175/` và đăng nhập bằng thông tin đã được bàn giao. MySQL giữ dữ liệu trong volume `bluemoon_deploy_data`; chạy lại lệnh không đặt lại mật khẩu hay tài khoản. Để xem trạng thái: `docker compose -f compose.deploy.yaml ps`.

Cấu hình này chỉ mở trên máy chạy Docker qua HTTP; muốn truy cập từ máy khác cần cấu hình HTTPS và reverse proxy phù hợp. Sao lưu volume và file cấu hình theo quy trình vận hành. Sau khi khởi tạo, có thể tắt `BLUEMOON_BOOTSTRAP_ENABLED` trong file và khởi động lại backend; giữ lại cấu hình mật khẩu database. Đổi mật khẩu tài khoản sau bàn giao.

## Cấu hình thủ công

Trên database mới, bật profile `apartments` (và `production` khi triển khai HTTPS) và cung cấp các biến môi trường sau **cho tiến trình backend** trước khi khởi động. Với Docker Compose, khai báo chúng trong `environment` hoặc một `env_file` riêng không đưa vào Git. Spring không tự đọc file `.env` khi chạy Java trực tiếp.

```text
BLUEMOON_BOOTSTRAP_ENABLED=true
BLUEMOON_BOOTSTRAP_ADMIN_PHONE=<số điện thoại Admin>
BLUEMOON_BOOTSTRAP_ADMIN_PASSWORD=<mật khẩu Admin>
BLUEMOON_BOOTSTRAP_MANAGER_PHONE=<số điện thoại Manager>
BLUEMOON_BOOTSTRAP_MANAGER_PASSWORD=<mật khẩu Manager>
BLUEMOON_BOOTSTRAP_PARKING_MANAGER_PHONE=<số điện thoại quản lý nhà xe>
BLUEMOON_BOOTSTRAP_PARKING_MANAGER_PASSWORD=<mật khẩu quản lý nhà xe>
BLUEMOON_BOOTSTRAP_RESIDENT_PHONE=<số điện thoại cư dân mẫu>
BLUEMOON_BOOTSTRAP_RESIDENT_PASSWORD=<mật khẩu cư dân mẫu>
```

Thay các giá trị trong ngoặc nhọn bằng giá trị thực, không giữ dấu `< >`. Mỗi số điện thoại phải khác nhau, gồm 10–15 chữ số; mỗi mật khẩu phải khác nhau, dài ít nhất 8 ký tự và không quá 72 byte UTF-8. Đăng nhập bằng **số điện thoại và mật khẩu**, không dùng tên username. Chuyển thông tin cho từng người qua kênh an toàn và yêu cầu họ đổi mật khẩu sau khi nhận.

Sau khi Flyway hoàn thành, backend tạo bốn tài khoản ACTIVE, mỗi tài khoản có một vai trò tương ứng. Đồng thời hệ thống tạo căn hộ `DEMO-01`, hộ `BOOTSTRAP-DEMO` và nhân khẩu `Cư dân mẫu`, gắn Resident với hộ này. Đây là dữ liệu mẫu và có thể xuất hiện trong thống kê hoặc các đợt tính phí; xử lý dữ liệu mẫu trước khi dùng cho nghiệp vụ thực tế. Không nhập dữ liệu cá nhân thật vào tài khoản mẫu.

Tất cả được tạo trong một transaction. Khi bảng `users` đã có dữ liệu, khởi tạo bỏ qua toàn bộ và không thay đổi tài khoản hay mật khẩu. Nếu bảng người dùng trống nhưng đã có căn hộ hoặc hộ, backend dừng và không tạo dữ liệu; không dùng chế độ này để bổ sung tài khoản vào hệ thống đang sử dụng. Không bật đồng thời `local-demo`. Cần các migration của profile `apartments` đến ít nhất V33.

Sau lần khởi tạo thành công, tắt `BLUEMOON_BOOTSTRAP_ENABLED` và xóa các biến mật khẩu khỏi cấu hình chạy. Việc bật lại không đặt lại mật khẩu. Nếu cần thay mật khẩu sau đó, sử dụng chức năng đổi mật khẩu; Admin quản lý các tài khoản khác qua giao diện. Sao lưu database trước khi thay đổi dữ liệu vận hành.
