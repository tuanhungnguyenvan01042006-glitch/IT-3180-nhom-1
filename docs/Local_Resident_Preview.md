# Mở BlueMoon preview với dữ liệu lưu lâu dài

Preview dùng MySQL Docker `bluemoon-resident-persistent` tại cổng 61291. Dữ liệu nằm trong volume `bluemoon-resident-data`. Các bảng từ bản preview trước đã được sao lưu và khôi phục vào volume này.

Sau khi mở Docker Desktop, tại thư mục gốc dự án chạy

```powershell
.\scripts\Start-ResidentPreview.ps1
```

Mở http://127.0.0.1:15175/. Nếu trang đang chạy, script báo cổng đang được sử dụng. Script dùng bản build đã lưu trong `local-data/runtime`.

Để dừng giao diện và backend, chạy `.\scripts\Stop-ResidentPreview.ps1`. MySQL và volume được giữ nguyên.

Để build lại từ mã nguồn sau khi sửa code, dừng preview rồi chạy

```powershell
.\scripts\Start-ResidentPreview.ps1 -Rebuild
```

Chế độ build cần Java, Maven Wrapper, Node.js và npm. Nếu Maven hoặc npm nằm ở đường dẫn khác, truyền `-MavenExecutable` hoặc `-NpmExecutable`.

Bản sao tại `local-data/bluemoon-preview-backup.sql` chứa dữ liệu tài khoản và nghiệp vụ. Thư mục `local-data` được Git bỏ qua. Giữ bản sao ở nơi an toàn và sao lưu lại khi cần. Không xóa volume `bluemoon-resident-data` nếu muốn giữ dữ liệu. Preview này sử dụng database riêng tại `bluemoon_demo`.
