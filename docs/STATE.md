# Trạng thái dự án

Cập nhật lần cuối: 2026-12-09.

Đây là bản tóm tắt phục vụ bàn giao, không thay thế GitHub Issues/Projects để phân công và theo dõi tiến độ. Kiểm tra trạng thái thực tế và Issue/Project trước khi bắt đầu công việc.

## Hiện có

- Kế hoạch phát hành v1.0 và hướng dẫn agent tại thư mục gốc.
- Bộ tài liệu giới thiệu, phối hợp, thay đổi và quyết định dự án.
- [Backlog Sprint 01](planning/sprints/Sprint_01_Backlog.md), gồm các task nền tảng và quản lý tài khoản theo kế hoạch phát hành.
- Đã liên kết remote `origin` và đẩy commit đầu tiên lên nhánh `main` của [repository GitHub của nhóm](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1). Repository là public. Đã tạo khung backend Spring Boot, frontend React, cấu hình MySQL/Flyway và workflow CI ban đầu.
- Đã có tài liệu yêu cầu, use case, kiến trúc và thiết kế ERD logic trong `docs/planning`; các chi tiết còn mở sẽ được chốt theo từng user story.

## Đang thực hiện

- EP01 đang thực hiện: frontend đã qua lint và build; backend đã qua `verify` với hai kiểm thử khởi động và OpenAPI trên H2. [GitHub Actions](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/actions/runs/48130196303) đã chạy thành công frontend và backend với MySQL, gồm migration baseline. Cấu hình Compose đã qua kiểm tra cú pháp.

## Trở ngại và liên kết

- Đã xác minh quyền ghi repository. Quyền đăng nhập hiện có thiếu scope quản lý GitHub Projects; chưa tạo Project.
- Docker Engine chưa chạy và không tìm thấy dịch vụ MySQL cục bộ; chưa kiểm tra khởi động ứng dụng với MySQL trên máy này. MySQL và migration baseline đã được kiểm thử trong GitHub Actions.

## Bước tiếp theo

- Thiết lập GitHub Project sau khi tài khoản được cấp scope `project`; xác minh khởi động cục bộ với MySQL khi môi trường sẵn sàng.
- Xem [backlog Sprint 01](planning/sprints/Sprint_01_Backlog.md) để theo dõi các việc EP01 còn lại và triển khai EP02.
