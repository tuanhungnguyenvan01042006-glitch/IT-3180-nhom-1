# Trạng thái dự án

Cập nhật lần cuối: 2026-12-09.

Đây là bản tóm tắt phục vụ bàn giao, không thay thế GitHub Issues/Projects để phân công và theo dõi tiến độ. Kiểm tra trạng thái thực tế và Issue/Project trước khi bắt đầu công việc.

## Hiện có

- Kế hoạch phát hành v1.0 và hướng dẫn agent tại thư mục gốc.
- Bộ tài liệu giới thiệu, phối hợp, thay đổi và quyết định dự án.
- Backlog riêng cho cả sáu sprint trong `docs/planning/sprints`, dựa trên kế hoạch phát hành; các ô chưa đánh dấu không khẳng định trạng thái thực tế.
- Đã liên kết remote `origin` và đẩy commit đầu tiên lên nhánh `main` của [repository GitHub của nhóm](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1). Repository là public. Đã tạo khung backend Spring Boot, frontend React, cấu hình MySQL/Flyway và workflow CI ban đầu.
- Đã có tài liệu yêu cầu, use case, kiến trúc và thiết kế ERD logic trong `docs/planning`; các chi tiết còn mở sẽ được chốt theo từng user story.
- Có [kế hoạch phân công đề xuất cho bốn người](planning/Ke_Hoach_Cong_Viec_4_Nguoi.md); chưa ánh xạ nhãn Người 1–4 sang thành viên hoặc cập nhật phân công trên GitHub.
- Có [quy tắc làm việc chung](QUY_TAC_LAM_VIEC_NHOM.md) cho thành viên và agent; nhóm cần áp dụng khi nhận và bàn giao task.

## Đang thực hiện

- Đang thực hiện [#29](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/29): thêm số điện thoại khi đăng ký và đăng nhập bằng số điện thoại; cần bổ sung số đã xác minh cho các tài khoản cũ trước khi đăng nhập.
- Giao diện tài khoản đang được làm mới trên nhánh `feature/ui-enterprise-dashboard` theo hướng dẫn UI/UX: đã cập nhật đăng nhập, đăng ký, hồ sơ và quản lý tài khoản; frontend đã qua kiểm thử, lint và build. Chưa kiểm tra trực quan trên trình duyệt do công cụ truy cập trình duyệt không khả dụng.
- Kiểm thử bảo mật bước đầu cho US01–US04 được ghi tại [báo cáo Sprint 6](security/Sprint_06_Security_Test.md) và theo dõi ở [#28](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/28); các module cư dân và tài chính chưa được kiểm thử trong phạm vi này.
- US02–US04 đang phát triển trên nhánh `feature/s01-us02-us04-account-management`, dựa trên US01 chưa merge. Các issue #15–#25 đang thực hiện; migration bảo mật sử dụng V3 và cần phối hợp khi tích hợp. Cần review bảo mật, kiểm thử trình duyệt và MySQL trước khi nghiệm thu.
- US01 đang phát triển trên nhánh `feature/s01-us01-registration` cho các issue [#11](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/11), [#12](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/12), [#13](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/13) và [#14](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/14). Đã có giao diện và API đăng ký; cần review và kiểm thử giao diện trên trình duyệt. Migration tài khoản dùng V2, cần phối hợp khi tích hợp các nhánh khác.
- EP01 đã hoàn tất các task theo backlog. Frontend đã qua lint và build; backend đã qua `verify` với hai kiểm thử khởi động và OpenAPI trên H2. [GitHub Actions](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/actions/runs/48130196303) đã chạy thành công frontend và backend với MySQL, gồm migration baseline. Cấu hình Compose đã qua kiểm tra cú pháp.
- [GitHub Project BlueMoon](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) đã liên kết repository và có 26 issue Sprint 01: 10 Done, 16 Todo tại thời điểm cập nhật. Backlog Sprint 02–06 đã có trong tài liệu; chưa tạo issue tương ứng trong lượt cập nhật này.

## Trở ngại và liên kết

- GitHub Project đang ở chế độ riêng tư; chủ Project cần cấp quyền truy cập cho các thành viên phù hợp. Chưa gán người phụ trách cho các issue.
- Docker Desktop và MySQL Compose đã khởi động cục bộ; backend đã kết nối MySQL 8.4 và áp dụng migration V1–V3 trên schema sạch, API CSRF trả HTTP 200 qua proxy Vite. Chưa kiểm tra migration nâng cấp V2 có dữ liệu trên MySQL hoặc giao diện bằng trình duyệt.

## Bước tiếp theo

- Review US01–US04, kiểm thử luồng giao diện trên trình duyệt và migration V2/V3 với MySQL từ schema sạch và phiên bản trước; thống nhất quyền cho các module nghiệp vụ và quy trình bootstrap Admin trước khi vận hành.
- Cấp quyền Project, thống nhất thành viên theo kế hoạch phân công và gán issue cho nhóm; xác minh khởi động cục bộ với MySQL khi môi trường sẵn sàng.
- Xem [backlog Sprint 01](planning/sprints/Sprint_01_Backlog.md) để triển khai EP02 và kiểm thử chung.
