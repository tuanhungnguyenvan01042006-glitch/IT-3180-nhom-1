# Kết quả kiểm thử local V1 và V2

## Frontend

- Chạy trong bản sao tạm với dependency cài mới. 29/29 test đạt.
- TypeScript và Vite build đạt sau khi bỏ kiểu dữ liệu không sử dụng trong UtilityPage.
- Lint trên thư mục src đạt. Test XSS có cảnh báo cổng 24678 đang được sử dụng.

## Backend

- Script tạo MySQL 8.4 riêng trên tmpfs, dùng cổng ngẫu nhiên và dừng container sau khi chạy.
- Maven verify thất bại. Tổng 119 test, 9 failure, 2 error, 3 skipped, 105 đạt.
- AccountMigrationTests và OfficialHouseholdApiTests vẫn dùng H2 ở một số trường hợp. H2 không hỗ trợ cú pháp DROP CHECK trong V18.
- HouseholdApiTests có 7 assertion thất bại do payload tạo hộ theo hợp đồng cũ.
- FeeIntegrationTests có một assertion số lượng dữ liệu khác kỳ vọng.
- ApartmentSchemaTests có một assertion số migration khác kỳ vọng. Cần tách schema test trước khi chạy lại.
- Các test trình duyệt bị bỏ qua vì chưa cung cấp cấu hình trình duyệt và bản build UI.

## Phạm vi

Các test hiện có chưa chứng minh đầy đủ luồng V2 từ đăng ký xe hoặc nhập hóa đơn đến thanh toán và báo cáo. Cần bổ sung kiểm thử tích hợp riêng cho các luồng này và chạy lại sau khi xử lý lỗi. Database gốc không được sử dụng trong lượt kiểm thử.
