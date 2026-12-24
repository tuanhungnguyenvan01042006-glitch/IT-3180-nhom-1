# Báo cáo kiểm thử dependency và cấu hình bảo mật

**Ngày 17/12/2026 · Nhánh `feature/codex-current`**

Đối chiếu phiên bản trong JAR Spring Boot và lockfile npm với advisory nhà phát hành. Soát cấu hình lưu phiên, Swagger, demo và phạm vi thực thi dependency. Kiểm tra Spring Boot HTTP trên MySQL test cô lập với profile `production` để xác minh cấu hình ở mức ứng dụng.

| ID | Đối tượng | Kết quả và xử lý |
| --- | --- | --- |
| DC-01 | Embedded Tomcat 11.0.27 | **Low · Dependency thuộc dải ảnh hưởng.** Apache liệt kê CVE-2026-136767 cho 11.0.20–11.0.29; khả năng ảnh hưởng qua proxy BlueMoon chưa kiểm chứng. Nâng đồng bộ các module Tomcat lên 11.0.30, cùng dòng 11.0.x. Các advisory riêng của HTTP/2, AJP và clustering cần điều kiện triển khai tương ứng. [Advisory Apache Tomcat](https://tomcat.apache.org/security-11.html) |
| DC-02 | Apache POI 5.3.0 | **Low theo phạm vi BlueMoon · Dependency thuộc dải ảnh hưởng.** CVE-2025-31672 liên quan đọc file OOXML do bên ngoài cung cấp. Runtime BlueMoon chỉ tạo workbook mới, còn POI đọc workbook do hệ thống tạo trong test. Giữ 5.3.0 trong lượt này vì chưa tìm thấy luồng nhập OOXML runtime. [Advisory Apache POI](https://poi.apache.org/index.html) |
| DC-03 | Spring Boot 4.0.10, Spring Security 7.0.9 | Spring Security 7.0.9 có bản sửa CVE-2026-59330. Spring Boot dùng security filter chain riêng; ứng dụng không có Actuator, ngoài điều kiện CVE-2026-59411 về cấu hình mặc định trên Cloud Foundry. [Spring Security](https://spring.io/security/cve-2026-59330/) · [Spring Boot](https://spring.io/security/cve-2026-59411/) |
| DC-04 | Vite 8.4.2, Rolldown 1.4.0, React/React DOM 19.3.1, Oxlint 1.97.0 | Các dải Vite trong GHSA-p4f5-76q4-ffq7 và GHSA-qppr-rxr4-jjq2 không bao gồm 8.4.2. BlueMoon dùng React client-side với Vite, không có gói hoặc luồng RSC trong bản build hiện tại. Đây là kiểm tra theo advisory được chọn. [Vite RCE](https://github.com/vitejs/vite/security/advisories/GHSA-p4f5-76q4-ffq7) · [Vite beta](https://github.com/vitejs/vite/security/advisories/GHSA-qppr-rxr4-jjq2) · [React RSC](https://react.dev/blog/2025/12/03/critical-security-vulnerability-in-react-server-components) |
| DC-05 | Secure cookie | **High · Rủi ro cấu hình trước sửa.** Cấu hình chung có mặc định phục vụ HTTP local. Profile `production` đặt `Secure=true`, giữ `HttpOnly` và `SameSite=Lax`. Session tracking dùng cookie. `SessionSecurityTests` đọc header do server thật trả về khi bật profile. [OWASP Session Management](https://cheatsheetseries.owasp.org/cheatsheets/Session_Management_Cheat_Sheet.html) |
| DC-06 | Swagger và local demo | **Medium · Rủi ro cấu hình trước sửa.** OpenAPI và Swagger được phép truy cập công khai nếu bật. Profile `production` tắt hai tính năng này, đồng thời loại bootstrap demo kể cả khi `local-demo` được kích hoạt cùng lúc. Ca HTTP xác minh ba URL tài liệu trả 404, và Spring context không có bean tạo tài khoản demo. |
| DC-07 | Quét advisory đầy đủ | **Chưa kiểm chứng.** npm registry không truy cập được trong sandbox. Auto-review từ chối quyền gửi danh mục dependency tới registry. Kiểm tra thủ công dùng advisory công khai, không xuất danh mục dự án. Backend đã đối chiếu thư viện đóng gói, gồm Flyway 11.14.1, MySQL Connector/J 26.10.0, Commons Compress 1.26.2 và XMLBeans 5.2.1, nhưng chưa có kết quả SCA tự động cho toàn bộ cây Maven/npm và image. |

## Phạm vi cấu hình vận hành

Bật `SPRING_PROFILES_ACTIVE=apartments,production` trong môi trường HTTPS và giữ web/API cùng origin. Thuộc tính ngoài JAR có độ ưu tiên cao hơn nên cần kiểm tra biến override. Cookie được xác minh trên HTTP loopback bằng client kiểm thử đọc header. TLS/HSTS, reverse proxy, chính sách CORS/header tại ingress, mã hóa DB/backup và cấu hình vùng chạy thực tế thuộc phần chưa kiểm chứng. [Spring Boot Externalized Configuration](https://docs.spring.io/spring-boot/4.0/reference/features/external-config.html)

Kết quả build và kiểm thử tương thích nằm trong [báo cáo hồi quy](REGRESSION_TEST_REPORT.md).
