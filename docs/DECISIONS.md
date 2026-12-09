# Quyết định dự án

Ghi các quyết định kiến trúc hoặc nghiệp vụ có ảnh hưởng lâu dài. Với mỗi quyết định mới, nêu ngày, trạng thái, bối cảnh, lựa chọn và hệ quả; dẫn Issue/PR hoặc tài liệu liên quan nếu có. Khi thay thế một quyết định, giữ lại lịch sử và liên kết đến quyết định mới.

## Định danh và bảo vệ mật khẩu đăng ký

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Đề xuất trong nhánh US01, chờ review.
- **Bối cảnh:** Tên đăng nhập phải duy nhất và tài khoản đăng ký chưa được cấp quyền.
- **Quyết định:** Chuẩn hóa tên đăng nhập ASCII thành chữ thường trước khi lưu, dùng ràng buộc duy nhất trong database; lưu mật khẩu bằng BCrypt, giới hạn đầu vào 72 byte UTF-8; tài khoản mới ở trạng thái `PENDING` và không có vai trò.
- **Hệ quả:** Đăng nhập và quản trị tài khoản ở các task sau cần dùng cùng quy tắc chuẩn hóa, kiểm tra trạng thái và vai trò. Xem [#11](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/11), [#12](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/12) và [#14](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/14).

## Phiên đăng nhập và vai trò tài khoản

- **Ngày ghi nhận:** 2026-12-09
- **Trạng thái:** Đề xuất trong nhánh US02–US04, chờ review.
- **Bối cảnh:** Cần kiểm soát tài khoản chờ duyệt, khóa và phân quyền ở backend.
- **Quyết định:** Dùng phiên phía server, cookie HttpOnly/SameSite và CSRF token; kiểm tra trạng thái, phiên bản xác thực và vai trò trong database mỗi yêu cầu. Ba vai trò khởi đầu là ADMIN, ACCOUNTANT, MANAGER; chỉ ADMIN quản lý tài khoản. Không tạo tài khoản hoặc mật khẩu mặc định.
- **Hệ quả:** Thay mật khẩu hoặc vai trò/trạng thái thu hồi phiên cũ. Từng module cần thống nhất quyền nghiệp vụ trước khi mở API; vận hành cần HTTPS, cookie Secure và quy trình tạo Admin đầu tiên được phê duyệt.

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
