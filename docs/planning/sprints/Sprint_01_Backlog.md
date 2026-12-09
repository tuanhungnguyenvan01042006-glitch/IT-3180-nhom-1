# Sprint 01 — Khởi tạo dự án và quản lý tài khoản

**Mục tiêu:** Có nền tảng chạy được và người dùng được xác thực, phân quyền.

**Thời lượng dự kiến:** 1 tuần, điều chỉnh theo nhân lực. Ngày bắt đầu, kết thúc và người phụ trách chưa được xác định.

**Nguồn:** [Kế hoạch phát hành v1.0](../Release_Plan_v1.0.md). Backlog này cụ thể hóa phạm vi Sprint 1; [GitHub Project](https://github.com/users/tuanhungnguyenvan01042006-glitch/projects/2) và [Issues](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues?q=is%3Aissue+S01-T) là nơi phân công và theo dõi tiến độ. Các ô chưa đánh dấu không khẳng định trạng thái thực tế; đối chiếu với bằng chứng và Issue trước khi cập nhật.

## EP01 — Nền tảng dự án

### Công việc kỹ thuật — Khởi tạo dự án

- [x] **S01-T01** — Phân tích yêu cầu, xác định phạm vi dự án.
- [x] **S01-T02** — Xây dựng Product Backlog và GitHub Projects; đã tạo Project và issue cho 26 task Sprint 01.
- [x] **S01-T03** — Xây dựng Use Case Diagram tổng quan.
- [x] **S01-T04** — Thiết kế Modular Monolith: tách module tài khoản, hộ gia đình/nhân khẩu, khoản thu, thanh toán và thống kê; xác định ranh giới và phụ thuộc giữa các module.
- [x] **S01-T05** — Thiết kế ERD v1.0, định danh ổn định và khóa ngoại; không tạo trước các bảng nghiệp vụ v2.0. Đã có thiết kế logic; các quyết định chi tiết còn mở được chốt khi triển khai từng user story.
- [x] **S01-T06** — Khởi tạo GitHub Repository. Đã liên kết repository do chủ dự án cung cấp và đẩy commit đầu tiên lên `main`.
- [x] **S01-T07** — Khởi tạo Spring Boot, Maven, dependencies và cấu trúc module; tách Controller, Service, Repository, DTO khi triển khai chức năng.
- [x] **S01-T08** — Khởi tạo React, TypeScript, Vite và layout quản trị.
- [x] **S01-T09** — Cấu hình MySQL, Flyway và biến môi trường; migration baseline đã được kiểm thử với MySQL trong CI.
- [x] **S01-T10** — Thiết lập Swagger và CI cơ bản; OpenAPI và workflow đã qua kiểm thử.

## EP02 — Tài khoản và phân quyền

### US01 — Đăng ký tài khoản

Là thành viên Ban quản trị, tôi muốn đăng ký tài khoản để được cấp quyền sử dụng hệ thống sau khi Admin phê duyệt.

- [ ] **S01-T11** — Thiết kế bảng users, roles, user_roles.
- [ ] **S01-T12** — Xây dựng API đăng ký; tài khoản chờ Admin kích hoạt, không tự cấp quyền.
- [ ] **S01-T13** — Xây dựng giao diện đăng ký.
- [ ] **S01-T14** — Kiểm tra trùng tài khoản và dữ liệu đầu vào.

### US02 — Đăng nhập

Là người dùng, tôi muốn đăng nhập và đăng xuất để truy cập hệ thống an toàn.

- [ ] **S01-T15** — Cấu hình Spring Security và cơ chế xác thực.
- [ ] **S01-T16** — Băm mật khẩu bằng thuật toán an toàn.
- [ ] **S01-T17** — Xây dựng API đăng nhập, đăng xuất.
- [ ] **S01-T18** — Xây dựng giao diện đăng nhập.

### US03 — Phân quyền

Là Admin, tôi muốn quản lý tài khoản và phân quyền để kiểm soát quyền truy cập theo vai trò.

- [ ] **S01-T19** — Xây dựng Role-Based Access Control.
- [ ] **S01-T20** — API quản lý tài khoản, kích hoạt và khóa tài khoản.
- [ ] **S01-T21** — Giao diện quản lý người dùng.
- [ ] **S01-T22** — Bảo vệ API và frontend routes.

### US04 — Quản lý cá nhân

Là người dùng, tôi muốn cập nhật thông tin cá nhân và đổi mật khẩu để quản lý tài khoản của mình.

- [ ] **S01-T23** — API cập nhật profile.
- [ ] **S01-T24** — API đổi mật khẩu, xác minh mật khẩu hiện tại.
- [ ] **S01-T25** — Giao diện profile và đổi mật khẩu.

## Kiểm thử chung

- [ ] **S01-T26** — Kiểm thử: đăng nhập đúng/sai, tài khoản trùng, mật khẩu không hợp lệ, tài khoản bị khóa, truy cập API trái quyền; kiểm tra migration và kết nối MySQL.

## Tiêu chí hoàn thành sprint

- Nền tảng backend, frontend và cơ sở dữ liệu được thiết lập và chạy được; migration, Swagger và CI cơ bản được kiểm tra.
- Đăng ký tạo tài khoản chờ Admin kích hoạt; đăng nhập, đăng xuất, phân quyền, quản lý tài khoản, profile và đổi mật khẩu hoạt động theo các user story.
- Các kịch bản kiểm thử của **S01-T26** được thực hiện; kết quả, lỗi còn lại và việc chưa xác minh được ghi nhận khi bàn giao.
- Các task được đối chiếu với Issue/Project và bằng chứng thực tế; cập nhật trạng thái, tài liệu liên quan và kết quả review trước khi kết thúc sprint.
