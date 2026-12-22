# BlueMoon V2 tự chạy cùng Docker

Mở Docker Desktop, chờ các container khởi động rồi truy cập http://127.0.0.1:15175/. Frontend, backend và MySQL có chính sách `restart: always`, tự chạy khi Docker Engine khởi động. Không cần chạy script PowerShell mỗi lần mở web.

Frontend và backend nằm trong nhóm Compose `bluemoon-v2`. Database dùng container `bluemoon-resident-persistent`, schema `bluemoon_demo` và volume `bluemoon-resident-data`. Mạng `bluemoon-resident-network` nối ba dịch vụ. Backend đợi MySQL sẵn sàng khi khởi động.

Để cập nhật bản chạy sau khi sửa source, tại thư mục gốc dự án chạy một lần

```powershell
docker compose -f compose.resident.yaml up -d --build
```

Kiểm tra trạng thái và log khi cần

```powershell
docker compose -f compose.resident.yaml ps
docker compose -f compose.resident.yaml logs --tail 80
```

`local-data/resident-backend.env` chứa thông tin kết nối được lấy từ MySQL hiện có. Thư mục `local-data` được Git bỏ qua, bao gồm các bản sao SQL. Giữ bản sao ở nơi an toàn và không xóa volume `bluemoon-resident-data` khi muốn giữ dữ liệu.

Các script `Start-ResidentPreview.ps1` và `Stop-ResidentPreview.ps1` phục vụ cách chạy Java/Node trực tiếp trước đây. Bản Docker hiện tại dùng cổng web 15175.
