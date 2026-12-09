# Kiến trúc v1.0

Ứng dụng là modular monolith: React giao tiếp với API Spring Boot; backend dùng MySQL và Flyway. Mỗi module sở hữu nghiệp vụ của mình, tách controller, service, repository và DTO khi có chức năng tương ứng.

- **Tài khoản:** xác thực, vai trò và trạng thái tài khoản; bảo vệ API tại backend.
- **Hộ và nhân khẩu:** căn hộ, hộ, cư dân và lịch sử cư trú; cung cấp dữ liệu cần thiết cho khoản thu.
- **Khoản thu:** loại phí, kỳ thu, nghĩa vụ từng hộ và quy tắc tính; lưu ảnh chụp đơn giá và diện tích khi phát hành.
- **Thanh toán:** ghi nhận, điều chỉnh và tra cứu giao dịch dựa trên khoản thu từng hộ; không phụ thuộc cách tính từng loại phí.
- **Thống kê:** đọc dữ liệu từ các module qua giao diện rõ ràng để tổng hợp theo quyền, không cố định danh sách loại phí.

Phụ thuộc nghiệp vụ đi từ khoản thu tới dữ liệu hộ và từ thanh toán tới khoản thu; thống kê đọc các module. Các module không truy cập trực tiếp repository nội bộ của nhau. Chưa xây dựng hợp đồng API cụ thể cho các chức năng chưa triển khai.

Thiết kế v2.0 có thể bổ sung nguồn tính phí mà không thay dịch vụ thanh toán chung. Không tạo sẵn bảng hoặc chức năng v2.0.

## Căn hộ US05 — tích hợp có điều kiện

Module resident đã có controller/service/repository/entity/DTO cho căn hộ. ID/area giữ chính xác dưới dạng chuỗi JSON; diện tích dùng BigDecimal. Xem [báo cáo và contract US05](sprints/Sprint_02_US05_Report.md).

Khi S01 chưa đồng bộ, entity/repository căn hộ chỉ đăng ký khi bật `bluemoon.apartments.data-enabled`; profile `apartments` bổ sung location migration V4 và yêu cầu có V2/V3 thật trước khi chạm DB. Cấu hình mặc định giữ entity/repository của các module hiện có và không quét resident một cách vô điều kiện. API căn hộ còn cần `bluemoon.apartments.api-enabled=true` cùng adapter `ApartmentAccess` thật; thiếu adapter thì startup thất bại, không có adapter default-allow. Không dùng test profile/header/actor giả trong main source.

Các module tạo tham chiếu căn hộ sau này phải cung cấp `ApartmentUsageGuard` và phối hợp khóa apartment khi liên kết với khóa của thao tác vô hiệu hóa. Xóa căn hộ hiện là chuyển INACTIVE, không SQL DELETE. Auth/session/CSRF tiếp tục do module account sở hữu; test fixture chỉ chứng minh luồng cô lập. Không mở API trước khi gate Sprint 1 đạt.
