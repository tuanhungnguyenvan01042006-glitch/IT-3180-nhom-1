# Hướng dẫn cài đặt và chạy thử BlueMoon từ mã nguồn

Tài liệu này dành cho Windows và môi trường **local dùng thử**, không dành cho vận hành thực tế. Không sử dụng tài khoản demo hoặc dữ liệu thật trên môi trường công khai.

## 1. Chuẩn bị

Cài Java JDK 25, Node.js 24 (kèm npm), Docker Desktop và Git nếu cần tải mã nguồn. Mở Docker Desktop và chờ Docker Engine sẵn sàng. Cần cổng 3306, 8080 và 5173 chưa được ứng dụng khác sử dụng. Maven Wrapper đã có trong mã nguồn.

Mở PowerShell tại thư mục gốc chứa `compose.yaml`. Kiểm tra `java -version`, `node -v`, `npm -v` và `docker version`.

## 2. Cấu hình database dùng thử

```powershell
Copy-Item .env.example .env
```

Mở `.env`, thay `MYSQL_PASSWORD` và `MYSQL_ROOT_PASSWORD` bằng mật khẩu riêng; đặt `MYSQL_USER` theo lựa chọn của bạn. Không chia sẻ hoặc commit `.env`. Nếu đã có `.env`, kiểm tra nội dung thay vì ghi đè. Mật khẩu MySQL phải đáp ứng yêu cầu của image MySQL.

```powershell
docker compose -p bluemoon-demo -f compose.yaml -f compose.demo.yaml up -d
```

Lệnh dùng database `bluemoon_demo` và volume riêng; chờ MySQL sẵn sàng trước khi khởi động backend. Kiểm tra bằng `docker compose -p bluemoon-demo -f compose.yaml -f compose.demo.yaml ps`. Nếu cổng 3306 đang được dùng, dừng dịch vụ chiếm cổng hoặc cấu hình cổng khác trong cả Compose và script trước khi chạy.

## 3. Khởi động backend

Trong PowerShell tại thư mục gốc:

```powershell
.\scripts\Start-BackendLocal.ps1 -Demo
```

Giữ cửa sổ này mở. Script đọc tài khoản MySQL từ `.env`, chạy backend cổng 8080 với profile `apartments,local-demo`. Flyway tạo schema và các migration V1–V20 trên database mới. Hai tài khoản demo hiện có chỉ dùng với database thử nghiệm có thể bỏ sau khi dùng, trên MySQL loopback có tên `bluemoon_demo`. Bootstrap tạo cả hai trong một transaction khi bảng người dùng trống và giữ dữ liệu giữa các lần khởi động của cùng lần dùng thử. Profile `production` vô hiệu hóa bootstrap kể cả khi `local-demo` được bật cùng lúc.

## 4. Khởi động frontend

Mở cửa sổ PowerShell thứ hai tại thư mục mã nguồn:

```powershell
cd frontend
npm ci
npm run dev
```

Mở http://localhost:5173. Giữ cả hai cửa sổ chạy trong khi sử dụng. Vite chuyển yêu cầu `/api` sang backend cổng 8080.

## 5. Tài khoản dùng thử

Đăng nhập bằng **số điện thoại**, không phải tên đăng nhập:

- Admin: `0900000001` — mật khẩu `BlueMoon@123`.
- Quản lý: `0900000002` — mật khẩu `BlueMoon@123`.

Nếu bạn đã đổi mật khẩu, lần khởi động sau không đặt lại. Các tài khoản này chỉ dành cho database thử nghiệm local và không được sử dụng khi triển khai thực tế.

## 6. Kiểm tra và dừng

Đăng nhập thử cả hai tài khoản, kiểm tra trang tổng quan và các mục quản lý theo quyền. Nếu không truy cập được, kiểm tra Docker đang chạy, log hai cửa sổ, cổng sử dụng và thông tin `.env`. Nếu đăng nhập thất bại, kiểm tra database ban đầu có người dùng sẵn hoặc mật khẩu đã được thay đổi; script không ghi đè tài khoản.

Dừng frontend và backend bằng Ctrl+C trong từng cửa sổ. Dừng database bằng:

```powershell
docker compose -p bluemoon-demo -f compose.yaml -f compose.demo.yaml stop
```

Dữ liệu trong volume vẫn được giữ. Nếu cần làm lại từ đầu, hãy sao lưu trước và chỉ xóa volume demo khi chắc chắn không cần dữ liệu. Không dùng dữ liệu demo để nâng cấp hoặc thay thế database thật.
