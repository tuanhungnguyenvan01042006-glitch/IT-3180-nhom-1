# Dockerize Backend — báo cáo Phase 03

Ngày: 16/12/2026. Nhánh: `feature/dockerize-backend`. Người dùng đã cho phép tiếp tục Phase 03. Chưa commit/push.

**Kết quả: đã chuẩn bị cấu hình runtime; NO-GO cho khởi chạy backend do lịch sử Flyway không tương thích.** Docker/MySQL đã được kiểm tra thực tế. Chưa build image, chạy backend, sửa schema hoặc thay đổi dữ liệu ứng dụng.

## 1. Docker và MySQL hiện hữu đã xác minh

Docker Desktop ban đầu đang tắt. Đã khởi động bằng `docker desktop start --timeout 45`, sau đó khởi động lại đúng MySQL container hiện có bằng `docker start it-3180-nhom-1-mysql-1`. Không tạo/recreate container, network hoặc volume.

| Thành phần | Kết quả thực tế |
| --- | --- |
| Docker Engine | `29.10.1`, Linux containers, context `desktop-linux` |
| Container | `it-3180-nhom-1-mysql-1` |
| Container ID | `c98d4f003b62f76a1f87662b70de1c05dda4963451b0ff455ffb17445f1da3be` |
| Image đang dùng | `mysql:8.4`, image ID `sha256:32e5836cf9530d670b55a27114f647c7d6bca27efacb87b47f83b41e7362c378` |
| MySQL server | `SELECT VERSION()` trả `8.4.13` |
| Database | `SELECT DATABASE()` trả `bluemoon` |
| Trạng thái cuối kiểm tra | Container `running`, health `healthy` |
| Network | `it-3180-nhom-1_default`, user-defined bridge |
| DNS aliases | `mysql`, `it-3180-nhom-1-mysql-1` |
| Volume | `it-3180-nhom-1_mysql_data` → `/var/lib/mysql` |
| Port publish của MySQL | `127.0.0.1:3306` → container `3306` |
| Port 8080 trên host | Chưa có listener tại thời điểm kiểm tra; cần kiểm tra lại trước run |

Đã dùng MySQL client sẵn có trong container và tài khoản ứng dụng từ environment nội bộ để truy vấn chỉ đọc. Không xuất password/root password. Host của account xác thực là `%`, phù hợp tiếp nhận kết nối từ container cùng network; tài khoản hiện có quyền trên schema, gồm SELECT và các quyền ghi/DDL. Không sửa grant. Kết nối thực tế từ backend container vẫn chưa kiểm tra vì image chưa build và backend chưa chạy.

Trong quá trình khởi động có lỗi môi trường PowerShell `800705af`, WSL `ERROR_OPERATION_ABORTED`; container từng kết thúc với exit code 255, `OOMKilled=false`. Truy vấn sau khi thử lại bằng PowerShell bỏ profile đã thành công. Snapshot host có khoảng 0,7 GiB RAM trống trên khoảng 7,7 GiB RAM khả dụng, khoảng 1,3 GiB virtual memory trống; đây là rủi ro tài nguyên cần kiểm tra lại trước build. Không chỉnh giới hạn WSL, pagefile hoặc tài nguyên Docker.

## 2. Database Connection Strategy

Backend sẽ tham gia network đã có `it-3180-nhom-1_default` và dùng:

```text
jdbc:mysql://mysql:3306/bluemoon
```

Alias `mysql` được xác nhận trong inspect của container. Không hardcode IP động và không đi vòng qua cổng publish host. Volume và MySQL container giữ nguyên.

Các URL localhost/127.0.0.1 trong `.env.example` ở root và script local thuộc luồng chạy backend trực tiếp trên host. Không đổi những URL này. Từ backend container, dùng URL alias nêu trên bằng Spring Boot property override.

## 3. Runtime Configuration Strategy / Required Environment Variables

Không cần sửa Java hoặc properties. Spring Boot đọc `SPRING_DATASOURCE_*` trực tiếp để override datasource properties đang tham chiếu `DB_*`.

| Biến | Cấu hình Phase 03 |
| --- | --- |
| `SPRING_DATASOURCE_URL` | `jdbc:mysql://mysql:3306/bluemoon` |
| `SPRING_DATASOURCE_USERNAME` | Application user hiện hữu đã xác thực; không dùng root |
| `SPRING_DATASOURCE_PASSWORD` | Password của application user hiện hữu; chỉ lưu trong file local bị ignore |
| `SPRING_PROFILES_ACTIVE` | `apartments` |
| `SESSION_COOKIE_SECURE` | `false` cho local HTTP; đổi theo môi trường HTTPS sau này |
| `SERVER_PORT` | Không cần đặt, giữ mặc định `8080` |

Đã tạo `.env.backend` ở repository root, bị `.gitignore` loại qua pattern `.env.*`. File dùng app credential của MySQL container đã xác thực và không chứa root password. Đầu file ghi rõ blocker Flyway và yêu cầu chưa khởi chạy backend. Không xuất giá trị bí mật hoặc đưa file này vào Git; file nằm ngoài build context `./backend`.

Thêm `backend/.env.example` chỉ có placeholder để review cấu hình. File mẫu này được phép track bởi quy tắc `!.env.example` và bị `.dockerignore` loại khỏi context. Khi cần tạo file runtime trên máy khác, dùng file mẫu để thiết lập `.env.backend` với credential của đúng DB đã xác minh. Không ghi đè file runtime đang có.

Không truyền nguyên `.env` của Compose vào backend; Compose dùng các biến `MYSQL_*`, còn backend dùng bộ `SPRING_DATASOURCE_*` đã nêu. Spring không tự đọc file env; Docker chỉ truyền các giá trị khi có `--env-file`.

Giữ `apartments` để bật cả `bluemoon.apartments.data-enabled` và `bluemoon.apartments.api-enabled`, hai Flyway locations và JDBC time zone UTC. Không bật `local-demo`. Giữ `spring.flyway.enabled=true` và Hibernate `ddl-auto=validate` theo source hiện có; không bypass validation để chạy với schema không tương thích.

## 4. Flyway: kết quả chỉ đọc và blocker

Truy vấn đã thực hiện với exit code 0:

```sql
SELECT VERSION(), DATABASE();
SELECT version, description, type, script, checksum, success
FROM flyway_schema_history
ORDER BY installed_rank;
SELECT COUNT(*) AS history_rows,
       MAX(CAST(version AS UNSIGNED)) AS highest_version,
       SUM(success = 0) AS failed_rows
FROM flyway_schema_history;
```

Kết quả tổng hợp: **18 bản ghi, version cao nhất 18, failed_rows = 0**. Các bản ghi V1–V15 hiện có; V11 là JDBC Java migration. Chưa kiểm tra checksum đầy đủ với Flyway validate API; các script name dưới đây đã đủ chứng minh lịch sử khác chuỗi source đang chuẩn bị đóng gói.

| Version | History trong MySQL hiện hữu | Migration trong source hiện tại |
| --- | --- | --- |
| V16 | `V16__payments.sql` | `V16__voluntary_campaign_category.sql` |
| V17 | `V17__payment_adjustments.sql` | `V17__payments.sql` |
| V18 | `V18__voluntary_payment_sources.sql` | `V18__payment_adjustments.sql` |
| V19 | Chưa có bản ghi | `V19__voluntary_payment_sources.sql` |

Đây là chuỗi lịch sử cũ đã được cảnh báo trong mục tích hợp schema của README. V16–V18 có script khác và V19 chưa có. Startup với artifact hiện tại dự kiến bị Flyway validation từ chối; việc ép chạy có thể gây thay đổi dữ liệu ngoài ý định.

**Đã dừng trước startup.** Không chạy Spring application, Flyway migrate/repair/clean/outOfOrder, không sửa bảng history, không đổi số phiên bản hoặc nội dung migration. Chưa dùng Flyway info/validate API để đối chiếu đầy đủ artifact; không công bố validation thành công. Cần kế hoạch xử lý tương thích database riêng được duyệt và bảo toàn dữ liệu trước khi mở bước run.

## 5. Lệnh docker run dự kiến — đang bị chặn

Lệnh đã điền tên network, env file và port thực tế, chạy từ repository root sau khi image đã được build và mọi điều kiện database được đáp ứng:

```powershell
docker run --detach --name bluemoon-backend --network it-3180-nhom-1_default --publish 127.0.0.1:8080:8080 --env-file .env.backend bluemoon-backend:local
```

**Chưa thực hiện lệnh này. Không dùng với database hiện tại khi blocker Flyway còn tồn tại.** Cần kiểm tra lại tên container backend chưa bị dùng, MySQL healthy, network, cổng host và Flyway ngay trước run. Chưa đặt restart policy tự động để tránh tự khởi chạy backend khi trạng thái migration chưa được xác nhận.

Image có thể được build trong Phase 04 sau phê duyệt riêng, vì lệnh package trong Dockerfile bỏ chạy test và không khởi động ứng dụng. Build thành công sẽ không giải quyết blocker Flyway.

## 6. Tương thích với chạy local

- `scripts/Start-BackendLocal.ps1`, root `.env`/`.env.example` và application properties không đổi; luồng chạy local vẫn dùng `DB_*` như trước.
- Cấu hình Docker nằm ở file env riêng, không đặt biến process toàn cục và không ghi đè cấu hình host. Local backend và Docker backend cùng publish 8080 sẽ cần được chạy vào các thời điểm khác nhau.
- Vite proxy `/api` về host port 8080 được giữ nguyên, không sửa frontend hoặc CORS. Session, CSRF, RBAC và cookie settings tiếp tục dùng source hiện hữu. Restart backend vẫn làm mất phiên in-memory.
- `.env.backend` đặt cookie Secure false cho HTTP local. Môi trường HTTPS cần cấu hình phù hợp trước khi dùng.
- Chưa thực hiện request đăng nhập, CSRF hoặc API nghiệp vụ trên DB hiện hữu; chưa tạo tài khoản hoặc dữ liệu test.

## 7. Danh sách thay đổi và trạng thái kiểm tra

Thay đổi của Phase 03:

- Thêm `backend/.env.example` với placeholder.
- Thêm báo cáo `docs/Dockerize_Backend_Phase_03_Report.md`.
- Cập nhật `docs/Dockerize_Backend.md`, README, `docs/STATE.md`, CHANGELOG theo kết quả thực tế.
- Tạo file local `.env.backend` bị Git ignore; không track credential.

Dockerfile và `.dockerignore` của Phase 02 không sửa trong Phase 03. Source nghiệp vụ, POM, wrapper, application properties, frontend, Compose và migration giữ nguyên. Container/network/volume cũ được tái sử dụng, không xóa dữ liệu hoặc volume.

Đã xác minh Docker/MySQL health, account connectivity và Flyway history bằng thao tác đọc. `git diff --check` không phát hiện lỗi; kiểm tra file mới không có trailing whitespace và có newline cuối. Đã xác nhận `.env.backend` bị Git ignore, `backend/.env.example` được Git nhìn thấy; file runtime có đủ năm khóa bắt buộc, URL/profile đúng thiết kế và không dùng root hoặc chứa `MYSQL_ROOT_PASSWORD`. Không xuất giá trị bí mật. Kiểm tra diff các đường dẫn source/POM/wrapper/frontend/Compose/script không có thay đổi.

Chưa build image, chưa chạy backend container, chưa kiểm thử Docker runtime hoặc local regression; không có kết quả PASS cho các phần đó.

## 8. Điểm dừng phê duyệt

**Phase 03: cấu hình đã chuẩn bị, xác minh database phát hiện blocker; NO-GO cho run.** Dừng và chờ người dùng xem xét báo cáo. Phase 04 có thể tiếp tục riêng để build/kiểm tra image sau khi được phê duyệt. Mọi thay đổi schema/history, chuyển đổi database hoặc thao tác dữ liệu cần phạm vi và sự phê duyệt riêng; không tự triển khai trong nhiệm vụ Dockerization.
