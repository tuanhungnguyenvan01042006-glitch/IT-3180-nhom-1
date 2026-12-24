# Báo cáo kiểm thử bảo vệ dữ liệu nhạy cảm

**Ngày 17/12/2026 · Nhánh `feature/codex-current`**

Đối chiếu DTO, truy vấn, cấu hình log và mã frontend trong phạm vi tài khoản, dân cư và xuất Excel. Kiểm thử HTTP, DB và workbook dùng fixture tổng hợp trên MySQL 8.4.13 cô lập. Báo cáo chỉ ghi kết quả kiểm tra, không chứa dữ liệu fixture hay thông tin xác thực.

| ID | Phép kiểm tra | Bằng chứng |
| --- | --- | --- |
| SD-01 | Lưu mật khẩu | `RegistrationTests` kiểm tra mật khẩu khớp BCrypt trong DB và không xuất hiện trong JSON đăng ký. `AccountSecurityTests` kiểm tra lần đổi mật khẩu bị từ chối không thay đổi hash hoặc phiên. |
| SD-02 | Tối thiểu hóa phản hồi tài khoản và cache | Ca `privateAccountResponsesAreNotCacheableAndDoNotReturnCredentials` kiểm tra login, hồ sơ, danh sách Admin và CSRF có `no-store`, không trả mật khẩu/hash. Số điện thoại xuất hiện ở hồ sơ của chủ tài khoản và được lược khỏi danh sách Admin. |
| SD-03 | CCCD trong API và lỗi | `ResidentApiTests` kiểm tra tạo/đọc/sửa/ngừng sử dụng không trả trường CCCD, kiểm tra 409 khi trùng. Bộ xử lý lỗi trả thông báo nghiệp vụ. Cấu hình tắt category lỗi JDBC của Hibernate vì chi tiết constraint có thể chứa CCCD. |
| SD-04 | Excel và phạm vi quyền | `ReportingIntegrationTests` kiểm tra quyền xuất, `Content-Disposition: attachment`, `no-store`, dữ liệu theo bộ lọc và miền giá trị. Ca browser tải Excel nhân khẩu và dùng POI kiểm tra nội dung, gồm việc lược bỏ CCCD. |
| SD-05 | Cấu hình bí mật và lưu trữ client | DB lấy cấu hình từ môi trường, `.env` bị Git bỏ qua và chỉ `.env.example` được theo dõi trong nhóm file dotenv. Tìm mẫu khóa riêng và token định dạng phổ biến theo tên file không có kết quả trong backend, frontend, scripts và CI đang được theo dõi. Không thấy chỗ dùng Web Storage cho phiên hoặc mật khẩu trong `frontend/src`. |

## Phát hiện

- **Medium · Đã xác nhận qua đọc mã · SD-06.** API đăng ký phân biệt tài khoản tạo mới với số điện thoại đã đăng ký qua mã 201/409, và thông báo 409 còn phân biệt trường trùng. Đây là tín hiệu về tình trạng đăng ký tài khoản, không phải bypass phân quyền hoặc rò rỉ bản ghi cư dân. Đóng triệt để tín hiệu đòi hỏi đổi hợp đồng đăng ký công khai và luồng phản hồi. Lượt này giữ quy tắc duy nhất và hợp đồng API hiện hành, nên SD-06 vẫn mở.
- **Medium · Rủi ro cấu hình · SD-07.** Schema lưu CCCD dưới dạng cột dữ liệu thông thường để kiểm tra trùng. Bảo vệ đĩa, backup, đường truyền tới MySQL và quyền truy cập DB phụ thuộc môi trường triển khai. Các thuộc tính này chưa được xác minh.
- **Chưa kiểm chứng · SD-08.** Chưa bao phủ lịch sử Git bằng công cụ dò secret đầy đủ, mọi đường ghi log khi có lỗi, log reverse proxy, vòng đời file Excel sau tải và dữ liệu backup. Các kiểm tra mã nguồn, fixture và mẫu nhận dạng chỉ áp dụng cho phạm vi nêu trên.

Tham chiếu [OWASP Password Storage](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html), [OWASP Logging](https://cheatsheetseries.owasp.org/cheatsheets/Logging_Cheat_Sheet.html) và [kết quả thực thi hồi quy](REGRESSION_TEST_REPORT.md).
