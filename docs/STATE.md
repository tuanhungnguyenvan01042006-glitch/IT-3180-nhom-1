# Trạng thái dự án

Cập nhật lần cuối: 2026-12-09.

Đây là bản tóm tắt phục vụ bàn giao, không thay thế GitHub Issues/Projects để phân công và theo dõi tiến độ. Kiểm tra trạng thái thực tế và Issue/Project trước khi bắt đầu công việc.

## Hiện có

- Kế hoạch phát hành v1.0 và hướng dẫn agent tại thư mục gốc.
- Bộ tài liệu giới thiệu, phối hợp, thay đổi và quyết định dự án.
- [Backlog Sprint 01](planning/sprints/Sprint_01_Backlog.md), gồm các task nền tảng và quản lý tài khoản theo kế hoạch phát hành.
- Đã tạo Git repository cục bộ và liên kết remote `origin` đến [repository GitHub của nhóm](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1). Repository từ xa là public và chưa có commit tại thời điểm kiểm tra. Đã tạo khung backend Spring Boot, frontend React, cấu hình MySQL/Flyway và workflow CI ban đầu.
- Đã có tài liệu yêu cầu, use case, kiến trúc và ERD khái niệm trong `docs/planning`.

## Đang thực hiện

- EP01 đang thực hiện: frontend đã qua lint và build; backend đã qua `verify` với hai kiểm thử khởi động và OpenAPI trên H2, bao gồm migration baseline. Cấu hình Compose đã qua kiểm tra cú pháp. ERD mới ở mức khái niệm.

## Trở ngại và liên kết

- Chưa xác nhận quyền ghi vào repository GitHub hoặc tạo GitHub Project; chưa có liên kết Project.
- Docker Engine chưa chạy và không tìm thấy dịch vụ MySQL cục bộ; chưa xác minh được kết nối MySQL, migration trên MySQL và CI trên GitHub. H2 không thay thế kiểm thử MySQL.

## Bước tiếp theo

- Hoàn thiện ERD chi tiết; kiểm tra backend và migration với MySQL; xác minh quyền GitHub, đồng bộ repository và thiết lập Project; chạy CI trên GitHub.
- Xem [backlog Sprint 01](planning/sprints/Sprint_01_Backlog.md) để theo dõi các việc EP01 còn lại và triển khai EP02.
