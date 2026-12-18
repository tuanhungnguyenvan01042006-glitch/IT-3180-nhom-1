# Chạy BlueMoon bằng Docker

Hướng dẫn này dành cho môi trường local trên Windows với Docker Desktop. Không dùng cấu hình này để vận hành production.

## Khởi động

Mở Docker Desktop, chờ Docker Engine sẵn sàng, rồi mở PowerShell tại thư mục gốc dự án:

```powershell
Set-Location -LiteralPath 'E:\2026.1\Nhập môn CNPM\BTL\IT-3180-nhom-1'
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

Đặt `MYSQL_PASSWORD` và `MYSQL_ROOT_PASSWORD` thành mật khẩu riêng rồi lưu `.env`. Không ghi đè `.env` nếu file đã có cấu hình của bạn.

Build và khởi chạy MySQL, backend và frontend:

```powershell
docker compose --profile app up --build -d
docker compose --profile app ps
```

Mở http://localhost:5173. Nginx chuyển tiếp API `/api` tới backend trong mạng Docker; backend cũng được mở tại http://localhost:8080. MySQL chỉ bind vào loopback cổng 3306. Nếu cổng đã được sử dụng, đổi `MYSQL_PORT`, `BACKEND_PORT` hoặc `FRONTEND_PORT` trong `.env`.

Lần khởi động đầu, Flyway tạo schema mới và tài khoản đăng ký cần được Admin kích hoạt. Tạo Admin đầu tiên theo mục “Thiết lập Admin đầu tiên” trong README. Không dùng tài khoản hoặc thông tin đăng nhập mẫu trên dữ liệu thật.

## Dừng và xem log

```powershell
docker compose --profile app logs -f backend
docker compose --profile app stop
docker compose --profile app start
```

`stop` giữ nguyên dữ liệu. `docker compose --profile app down` cũng giữ volume database; tránh thêm `-v` nếu còn cần dữ liệu.
