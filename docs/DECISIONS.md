# Quyết định dự án

Ghi các quyết định kiến trúc hoặc nghiệp vụ có ảnh hưởng lâu dài. Với mỗi quyết định mới, nêu ngày, trạng thái, bối cảnh, lựa chọn và hệ quả; dẫn Issue/PR hoặc tài liệu liên quan nếu có. Khi thay thế một quyết định, giữ lại lịch sử và liên kết đến quyết định mới.

## Phạm vi v1.0 và hướng mở rộng

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Đã xác lập trong kế hoạch phát hành.
- **Bối cảnh:** BlueMoon cần quản lý dân cư, khoản thu và thanh toán, đồng thời có nhu cầu mở rộng loại phí trong tương lai.
- **Quyết định:** Xây dựng v1.0 theo modular monolith với Spring Boot, React và MySQL; tách quy tắc tính phí khỏi thanh toán chung. Phí gửi xe, điện, nước và Internet thuộc v2.0.
- **Hệ quả:** V1.0 cần các điểm mở rộng phù hợp nhưng không triển khai trước tính năng hoặc bảng nghiệp vụ v2.0. Chi tiết xem [kế hoạch phát hành](planning/Release_Plan_v1.0.md).

## Theo dõi công việc nhóm

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Đã thống nhất; chờ thiết lập công cụ.
- **Bối cảnh:** Nhiều thành viên và agent cần tránh nhận trùng hoặc bỏ sót công việc.
- **Quyết định:** Dùng GitHub Issues/Projects để phân công và theo dõi tiến độ; `STATE.md` chỉ tóm tắt hiện trạng và dẫn liên kết liên quan.
- **Hệ quả:** Nhóm cần thiết lập và duy trì Issue/Project; trạng thái trong tài liệu không thay thế việc kiểm tra công việc thực tế.

## Công nghệ nền tảng ban đầu

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Áp dụng cho khung dự án ban đầu.
- **Bối cảnh:** Cần thống nhất công cụ khởi tạo và môi trường kiểm tra giữa các thành viên.
- **Quyết định:** Dùng Java 25, Spring Boot 4.0.10 và Maven Wrapper cho backend; Node.js 24, React, TypeScript và Vite cho frontend; MySQL 8.4 và Flyway cho dữ liệu.
- **Hệ quả:** Thành viên và CI cần các phiên bản môi trường tương ứng; cập nhật phiên bản và kiểm thử tương thích khi nhóm thay đổi nền tảng.

## US05 — Quy tắc căn hộ và tích hợp có điều kiện

- **Ngày ghi nhận:** 2026-12-09.
- **Trạng thái:** Người dùng đã chấp thuận phần US05 và kế hoạch cô lập trong phiên triển khai; chưa xác nhận thay nhóm các contract S01/S03 ngoài phạm vi này. Chưa có commit/PR mới theo yêu cầu người dùng.
- **Quyết định:** Mã căn hộ trim/uppercase ASCII, 1–32 ký tự chữ/số/gạch ngang, bất biến; tầng 1–100; area DECIMAL(10,2) dương; xóa bằng vô hiệu hóa và giữ mã/ID. API `/api/apartments`, ID/area JSON chuỗi, kiểm version khi ghi. Chi tiết tại [báo cáo US05](planning/sprints/Sprint_02_US05_Report.md).
- **Hệ quả:** V4 được đặt ngoài location Flyway mặc định; profile apartments chỉ dùng sau khi V2/V3 thật được đồng bộ. Entity/repository căn hộ được đăng ký có điều kiện, default API không có mapping; bật API cần adapter ApartmentAccess thật của S01. Giả lập quyền/CSRF/schema S01 chỉ trong test source và DB test riêng. Trước merge cần đối chiếu lại registry Flyway/PR đang mở; không dùng outOfOrder hoặc sửa migration cũ.
- **Giới hạn:** Kiểm thử cô lập PASS không thay I01/auth integration thật; hộ/nhân khẩu, số hộ/căn, quyền PII và contract tính phí chưa được quyết định tại đây.
