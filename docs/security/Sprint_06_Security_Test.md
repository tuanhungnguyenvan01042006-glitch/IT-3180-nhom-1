# Kiểm thử bảo mật Sprint 6 — kết quả bước đầu

- **Ngày:** 2026-12-09; nhánh dựa trên mã US01–US04 chưa merge.
- **Phạm vi thực tế:** chức năng tài khoản hiện có, dữ liệu giả, MySQL 8.4 cô lập và kiểm tra render React phía server. Không sử dụng database local có tài khoản của người dùng. Theo dõi [#28](https://github.com/tuanhungnguyenvan01042006-glitch/IT-3180-nhom-1/issues/28).
- **Giới hạn:** không phải kiểm thử xâm nhập đầy đủ; các module cư dân, xuất dữ liệu, khoản thu và thanh toán chưa có trên nhánh này. Chưa kiểm thử trong trình duyệt vì công cụ truy cập trình duyệt không khả dụng.
- **Bằng chứng chạy:** 4 kiểm thử backend (`AccountSecurityTests`, `RegistrationTests`) thành công với MySQL 8.4 tạm; kiểm thử frontend `npm test` thành công 1 ca, `npm run lint` và `npm run build` thành công. Container MySQL kiểm thử được tạo riêng và đã xóa sau khi chạy.

## Kết quả

### S06-T09 — Authentication

Kiểm thử tích hợp xác nhận: mật khẩu đúng/sai; tài khoản chờ, bị khóa hoặc chưa có vai trò; đổi ID phiên khi đăng nhập; đăng xuất; kiểm tra mật khẩu hiện tại và thu hồi các phiên sau đổi mật khẩu hoặc khóa tài khoản. Mật khẩu đăng ký được kiểm tra là BCrypt và không xuất hiện trong phản hồi. Không kiểm tra khả năng chịu tấn công đăng nhập hàng loạt hoặc quy trình khôi phục tài khoản.

### S06-T10 — Authorization

Kiểm tra truy cập chưa đăng nhập, người dùng `MANAGER` vào API Admin, tự nâng vai trò, Admin truy cập và tự khóa tài khoản. Phản hồi hồ sơ/danh sách tài khoản được kiểm tra không chứa trường mật khẩu. Chưa kiểm tra các quyền nghiệp vụ cư dân, tài chính và xuất báo cáo vì API chưa có.

### S06-T11 — SQL injection, XSS, CSRF

Payload SQL injection trong tên đăng nhập không đăng nhập được trong kịch bản đã thử; các truy vấn tài khoản được xem xét sử dụng tham số JDBC. Yêu cầu đăng nhập hoặc sửa hồ sơ thiếu CSRF bị từ chối, người dùng có CSRF và quyền phù hợp có thể thao tác.

Kiểm thử render React phía server xác nhận chuỗi HTML giả trong tên người dùng được escape khi hiển thị ở danh sách quản trị. Việc rà soát mã frontend hiện tại không tìm thấy `dangerouslySetInnerHTML` hoặc `innerHTML`. Đây chỉ là một điểm hiển thị, chưa thay thế kiểm thử XSS đầy đủ trong trình duyệt, với các API và màn hình tương lai.

### S06-T12 — Dữ liệu và secrets

Tệp `.env` được Git bỏ qua; `.env.example` chỉ là mẫu. Không tìm thấy luồng trả password hash trong các phản hồi tài khoản đã kiểm tra. Spring đọc thông tin database từ môi trường. Việc này chưa xác minh toàn bộ lịch sử Git, log, backup hoặc cấu hình vận hành; biến môi trường có thể bị người có quyền quản trị tiến trình/container đọc. Cần kiểm tra riêng các quyền, lưu trữ, xuất và xóa dữ liệu cư dân khi chức năng đó được tích hợp.

## Vấn đề cần xử lý trước vận hành

1. Chưa có giới hạn tốc độ hoặc cơ chế chống dò mật khẩu; đăng nhập với tên không tồn tại và mật khẩu sai có đường xử lý khác nhau, có thể lộ thông tin qua thời gian phản hồi. Cần thiết kế và kiểm thử giảm rủi ro trên môi trường vận hành.
2. Chưa có audit cho kích hoạt, khóa và thay đổi vai trò; cần ghi nhận người thực hiện và sự kiện phù hợp, đồng thời tránh ghi mật khẩu hoặc dữ liệu không cần thiết.
3. Mặc định cookie `Secure` đang tắt cho phát triển, OpenAPI/Swagger đang mở; khi triển khai thật phải thiết lập HTTPS, `SESSION_COOKIE_SECURE=true`, giới hạn tài liệu API và xác minh cấu hình thực tế.
4. Tệp thông tin Admin local trước đó được tạo ngoài repository dưới dạng văn bản. Sau khi đổi mật khẩu qua giao diện, người dùng cần xóa tệp đó. Không ghi thông tin xác thực vào Git hay kết quả kiểm thử.
5. Chưa kiểm tra quyền và bảo vệ dữ liệu cư dân trên module thực, XSS end-to-end, HTTPS/proxy, kiểm thử xâm nhập hoặc rà soát bảo mật sau tích hợp.

## Cách chạy lại

- Backend: thiết lập `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD` trỏ tới **database kiểm thử trống và cô lập**, rồi chạy `mvnw --batch-mode -Dtest=AccountSecurityTests,RegistrationTests test` trong `backend`. Không trỏ vào database người dùng vì kiểm thử tạo tài khoản.
- Frontend: `npm ci`, `npm test`, `npm run lint`, `npm run build` trong `frontend`. Kiểm thử XSS dùng `node:test` và render React phía server, không thêm dependency.

Các task S06-T09–T12 chưa được đánh dấu hoàn thành cho toàn hệ thống; cần rà soát và chạy lại sau khi tích hợp các module còn thiếu.
