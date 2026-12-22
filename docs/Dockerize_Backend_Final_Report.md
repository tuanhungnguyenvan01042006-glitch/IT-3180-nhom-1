# Dockerize Backend — báo cáo Phase 04 và bàn giao

Ngày: 16/12/2026. Nhánh: `feature/dockerize-backend`. Người dùng yêu cầu tiếp tục Phase 04 và hoàn tất các task có thể thực hiện trước khi báo cáo; không còn dừng xin duyệt giữa các bước kiểm tra image trong lượt này.

**Kết quả: Docker image build thành công, kiểm tra image và kết nối MySQL chỉ đọc đạt. Backend phục vụ API vẫn bị chặn bởi lịch sử Flyway của database hiện hữu.** Không sửa schema/history, dữ liệu ứng dụng, nghiệp vụ, frontend hoặc dependency để vượt blocker.

## 1. Trạng thái các task

| Task | Kết quả có bằng chứng |
| --- | --- |
| Audit backend/Git/Docker | Hoàn tất Phase 01–03 |
| Dockerfile nhiều stage | Hoàn tất; đã build thực tế bằng Maven Wrapper trong JDK container |
| `.dockerignore` | Hoàn tất; loại output/local env và bootstrap demo khỏi build |
| Cấu hình runtime | File local `.env.backend` bị Git ignore, mẫu `backend/.env.example` và tài liệu đã có |
| Kết nối MySQL hiện hữu | Đạt từ chính image backend qua alias `mysql` trên network hiện hữu; dùng JDBC read-only |
| Build Docker image | **PASS**, exit code 0 |
| Container image/JRE/non-root/font/XLSX | **PASS** qua các container chẩn đoán tạm |
| ENTRYPOINT mặc định trong network cô lập | Đã vào Spring Boot/Tomcat, rồi dừng exit 1 do URL DB cố ý không tồn tại; đạt điều kiện của negative smoke probe |
| Flyway validation với database hiện hữu | **FAIL / blocker**, V16–V18 checksum mismatch, V19 pending |
| Khởi chạy Spring backend phục vụ API | **BLOCKED**, chưa thực hiện với MySQL hiện hữu vì startup sẽ gọi Flyway migrate trên lịch sử không tương thích |
| HTTP health/OpenAPI/auth/CSRF/API nghiệp vụ | **BLOCKED**, chưa chạy backend server |
| Tài liệu/bàn giao | Hoàn tất cho phạm vi đã thực hiện, ghi rõ giới hạn |

Không công bố toàn bộ Dockerization/end-to-end đã đạt. Database tương thích là điều kiện còn thiếu để hoàn thành run và kiểm thử HTTP.

## 2. Exact build commands và kết quả

Lần đầu, từ repository root:

```powershell
docker build --progress=plain -t bluemoon-backend:local ./backend
```

Lần này thất bại sau **25,0 giây**, exit code 1: Docker daemon mất kết nối với lỗi `rpc error: code = Unavailable ... EOF` khi tải/giải nén base images; chưa đến Maven.

Đã tạo builder riêng, giữ default builder nguyên lựa chọn, giới hạn RAM/swap và tuần tự hóa execution. Cấu hình local `E:\bluemoon\assessment-build\backend-buildkitd.toml`:

```toml
[worker.oci]
  max-parallelism = 1
```

Lệnh tạo builder đã thực hiện:

```powershell
docker buildx create --name bluemoon-backend-limited --driver docker-container --driver-opt memory=768m --driver-opt memory-swap=1536m --buildkitd-config E:\bluemoon\assessment-build\backend-buildkitd.toml desktop-linux
docker buildx inspect bluemoon-backend-limited --bootstrap
```

Lệnh build thành công:

```powershell
docker buildx build --builder bluemoon-backend-limited --load --progress=plain -t bluemoon-backend:local ./backend
```

**Exit code 0, thời gian 201,4 giây**, gồm tải image/dependency, package và nạp image. Maven `dependency:go-offline` thành công. Maven package thành công trong khoảng 21,6 giây theo log Maven; compile 112 main source files và 32 test source files với release 25. Surefire ghi rõ `Tests are skipped`; không coi compile test là chạy test.

Không đổi Java 25, Spring Boot 4.0.10, Maven Wrapper 3.10.2 hoặc dependency. Có cảnh báo HTTP 401 khi tải metadata prefix của repository `flyway-community-db-support`; dependency cần thiết vẫn resolve được và package thành công, không thêm credential hoặc đổi repository/dependency để xử lý cảnh báo.

## 3. Image và executable JAR đã xác minh

| Thuộc tính | Giá trị |
| --- | --- |
| Name/tag | `bluemoon-backend:local` |
| Image ID | `sha256:ecb0705ddd289e1eef891898ecbeecb0bc871abca09ac377d0ccfe48e60f4dd4` |
| Size theo Docker inspect | `594581710` byte, **567,04 MiB** |
| Platform | `linux/amd64` |
| Working directory | `/app` |
| Runtime user | `10001:10001`, xác minh bằng `id` trong container |
| Port khai báo | `8080/tcp` |
| Entrypoint | `["java", "-Djava.awt.headless=true", "-jar", "/app/app.jar"]` |
| Runtime Java | Temurin `25.0.5.1+2`, xác minh trong container |
| JAR | `/app/app.jar`, đúng executable artifact từ `target/bluemoon-0.0.1-SNAPSHOT.jar` |
| JAR size | `86773093` byte |
| JAR SHA-256 | `FC42611D40D379ABE4ABCDB8E9EDDFC1D01E2BF6A50FB11222BD7590F23A1264` |
| Manifest | `Main-Class: org.springframework.boot.loader.launch.JarLauncher`, `Start-Class: vn.bluemoon.BluemoonApplication`, Spring Boot 4.0.10, Build-Jdk-Spec 25 |
| Flyway được đóng gói | `flyway-core-11.14.1.jar`, `flyway-mysql-11.14.1.jar` |
| Migration trong JAR | Đủ 18 SQL migration và Java migration V11 |

Digest base image được resolve khi build:

- JDK: `eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:0538ad255ad3893e3598b0b46f0314ae258481d483428c28f0ec3743602ac210`.
- JRE: `eclipse-temurin:25.0.5.1_2-jre-noble@sha256:4d4dcd22a86e89648ddee73ca484ae307df38d26c33a7475fe0b0458d2da2c0e`.

Dockerfile vẫn dùng version tags đã duyệt; các digest trên là bằng chứng của lượt build, chưa chuyển Dockerfile sang digest pinning. Package Ubuntu chưa khóa từng version; không bảo đảm build tái lập từng byte.

## 4. Lỗi runtime image store và cách khắc phục

Sau build, các probe `sh`, `java`, `id` trả `input/output error` hoặc `exec format error`, trước khi chạy ứng dụng. Khởi động lại Docker Desktop chưa giải quyết được. Kiểm tra bằng cách copy file từ container dừng cho thấy dynamic loader `/lib/x86_64-linux-gnu/ld-linux-x86-64.so.2` đọc ra **0 byte**. Trong cùng layer của bản tar export trực tiếp từ builder, file tương ứng có **236616 byte**. Binary `dash` và `java` vẫn có ELF header hợp lệ. Đây là bằng chứng bản filesystem đã nạp ở local khác nội dung export sạch.

Đã export từ cache builder thành `E:\bluemoon\assessment-build\backend-image-export.tar` bằng:

```powershell
docker buildx build --builder bluemoon-backend-limited --progress=plain --output type=docker,dest=E:\bluemoon\assessment-build\backend-image-export.tar -t bluemoon-backend:local ./backend
```

Sau khi xác minh loader trong tar, chỉ gỡ tag/image do tác vụ vừa tạo, loại **đúng chín cache ID của lần build đầu thất bại** bằng `docker buildx prune --builder desktop-linux --force --filter 'id~=^(<nine-exact-task-cache-ids>)$'`, rồi nạp lại tar. Các cache đã được đối chiếu thời điểm tạo và description với build lỗi của tác vụ; giải phóng 302,1 MB build cache. Không dùng `docker system prune`, `docker volume prune` hoặc `down -v`; không xóa volume, image MySQL hoặc cache builder riêng chứa build thành công. Không chỉnh Dockerfile để che lỗi local image store.

Lệnh nạp lại đã thực hiện:

```powershell
docker image load --input E:\bluemoon\assessment-build\backend-image-export.tar
```

Image ID sau nạp lại giữ nguyên. `java -version` và các probe runtime sau đó chạy thành công. Builder riêng đã dừng để trả tài nguyên; cache volume builder được giữ nguyên. MySQL container cũ được khôi phục và cuối lượt ở trạng thái `healthy`.

## 5. Kiểm tra image và secret

Đã chạy container chẩn đoán với `--network none`, không khởi động Spring:

- `id`: UID/GID 10001, đúng non-root theo image config.
- JVM chạy Java 25.0.5.1; có quyền đọc `/app/app.jar` và ghi `/tmp`.
- Không có `mvn`, `javac`, `/build`, `/app/src`, `/root/.m2`, file env local trong `/app`; chỉ thấy `app.jar` tại `/app`.
- Image environment chỉ có các biến base Java/locale/PATH; không bake datasource username/password hoặc root password.
- JAR không có `LocalDemoAccounts`, `.java`, file `.env` hoặc test/support class đã kiểm tra. Đã scan 221 application class/resource entry với ba giá trị password local/demo khác nhau, không có match. Đây là kiểm tra các credential đã biết và cấu trúc artifact, không phải chứng nhận quét mọi secret/vulnerability có thể có.
- DejaVu Sans có sẵn. Helper chẩn đoán tải đúng Apache POI từ JAR, tạo workbook tổng hợp tiếng Việt, gọi `autoSizeColumn`, ghi XLSX **3362 byte** thành công trong headless mode. Không dùng dữ liệu cư dân hoặc giao dịch thật.

Helper ở `E:\bluemoon\assessment-build\backend-container-audit\ContainerAudit.java` được biên dịch riêng bằng JDK host đã có để chẩn đoán, mount read-only khi kiểm tra; không nằm trong source/image ứng dụng. Build và chạy backend thông thường vẫn chỉ cần Docker trên host.

Đã kiểm tra thêm ENTRYPOINT mặc định trong container `--network none`, không publish cổng, dùng profile `apartments` và URL cố ý không tồn tại `jdbc:mysql://127.0.0.1:9/isolated_probe?connectTimeout=1000&socketTimeout=1000`. Không truyền `.env.backend` hoặc credential thật cho probe này. Log xác nhận Spring Boot 4.0.10 khởi chạy application class bằng user `bluemoon`, scan repository, khởi tạo Tomcat port 8080, sau đó thoát **exit 1** với `Communications link failure`/`Connection refused` tại bước Flyway lấy connection. Probe này xác nhận launcher/ENTRYPOINT và datasource environment override hoạt động đến luồng kết nối DB; không chứng minh HTTP readiness hoặc nghiệp vụ. Không có MySQL trong container cô lập, nên không có migration/schema/data nào được áp dụng.

## 6. Kết nối database và Flyway validate thực tế từ image

Đã chạy container chẩn đoán từ `bluemoon-backend:local` với network `it-3180-nhom-1_default`, env file local `.env.backend`, dùng thư viện JDBC/Flyway và migration từ chính JAR đã build. Helper dùng DataSource đặt mọi connection thành read-only và chỉ gọi SELECT, Flyway info, `validateWithResult`; không gọi migrate hoặc Spring startup.

Kết quả:

```text
JDBC_READ_ONLY=true
MYSQL_VERSION=8.4.13
DATABASE=bluemoon
FLYWAY_PENDING_COUNT=1
FLYWAY_VALIDATION_SUCCESSFUL=false
HISTORY_BEFORE=18:18:0:41421705854
HISTORY_AFTER=18:18:0:41421705854
HISTORY_UNCHANGED=YES
DATABASE_AUDIT_EXIT=2
```

Exit code 2 là kết quả chẩn đoán blocker, không phải backend được nghiệm thu. Summary history gồm số dòng, version cao nhất, số failed và tổng CRC32 của các trường metadata; không thay thế backup hoặc kiểm chứng toàn bộ dữ liệu nghiệp vụ.

| Version | Checksum đã áp dụng | Checksum từ JAR hiện tại | Kết quả |
| --- | --- | --- | --- |
| V16 | `755493231` | `-538719029` | Mismatch |
| V17 | `1736606561` | `755493231` | Mismatch |
| V18 | `68108203` | `1736606561` | Mismatch |
| V19 | Chưa áp dụng | Có trong JAR | Pending |

Chi tiết script name đã ghi trong [báo cáo Phase 03](Dockerize_Backend_Phase_03_Report.md). Thư viện còn cảnh báo MySQL 8.4 mới hơn version đã xác minh của thư viện trong lượt chạy này; không tự nâng dependency ngoài phạm vi.

Các gợi ý `repair`/`migrate` tự động trong thông báo thư viện không được thực hiện. Hai chuỗi migration có nghĩa khác nhau; cần kế hoạch database riêng được phê duyệt, bảo toàn dữ liệu. Chưa tắt Flyway/validation để ép startup.

## 7. Hướng dẫn sử dụng và điều kiện run còn thiếu

Image local đã có sẵn. Có thể kiểm tra JRE bằng Docker mà không cài Java/Maven trên host:

```powershell
docker run --rm --network none --entrypoint java bluemoon-backend:local -version
```

Nếu chuyển image bằng bản tar local đã export, dùng `docker image load --input <path-to-backend-image-export.tar>` trên máy có Docker tương thích.

Lệnh chạy Spring backend dự kiến, **chưa chạy và vẫn bị chặn cho database hiện tại**:

```powershell
docker run --detach --name bluemoon-backend --network it-3180-nhom-1_default --publish 127.0.0.1:8080:8080 --env-file .env.backend bluemoon-backend:local
```

Trước lệnh này phải có database tương thích, info/validate không mismatch/pending/failed, MySQL healthy, port và tên container chưa bị dùng. Sau khi được phép run: xác minh startup log, `/v3/api-docs`, `/api/auth/csrf`, API đọc với tài khoản hiện hữu được cho phép và session/CSRF/RBAC. Không tự ghi dữ liệu test vào DB hiện hữu. Đối với HTTPS, cấu hình cookie Secure và reverse proxy cùng origin.

Sau khi backend đã chạy trong giai đoạn phù hợp, xem log bằng `docker logs bluemoon-backend`, dừng bằng `docker stop bluemoon-backend`. Khi cần xóa/thay backend container phải kiểm tra đúng container task; không thay container hoặc volume MySQL. Session trong RAM mất khi restart backend và cần đăng nhập lại.

## 8. Bằng chứng local và trạng thái Git cuối lượt

Các tệp bằng chứng nằm ngoài repository, không chứa file env secret trong nội dung báo cáo:

- `E:\bluemoon\assessment-build\backend-docker-phase04-build.log` — lần build đầu thất bại.
- `E:\bluemoon\assessment-build\backend-docker-phase04-limited-build.log` — build thành công, Maven compile/package.
- `E:\bluemoon\assessment-build\backend-docker-export.log` — export từ cache thành công.
- `E:\bluemoon\assessment-build\backend-image-recovery.txt` — kích thước loader và đúng chín cache ID đã dùng để phục hồi.
- `E:\bluemoon\assessment-build\backend-image-evidence.json` và `backend-image-history.log` — metadata image.
- `E:\bluemoon\assessment-build\backend-container-image-audit.log` — Java/font/POI/XLSX.
- `E:\bluemoon\assessment-build\backend-container-database-audit.log` — kết nối read-only và Flyway validation.
- `E:\bluemoon\assessment-build\backend-isolated-entrypoint-probe.log` — ENTRYPOINT thật chạy trong network cô lập rồi dừng vì DB không tồn tại như dự kiến.
- `E:\bluemoon\assessment-build\backend-image-export.tar` — image để nạp lại/chuyển máy, không phải source hoặc database backup.

Các file thêm trong toàn nhiệm vụ: `backend/Dockerfile`, `backend/.dockerignore`, `backend/.env.example`, ba tài liệu Docker trong `docs`. Các file cập nhật: README, CHANGELOG và `docs/STATE.md`. `.env.backend` local vẫn bị Git ignore. Không đổi Java/POM/wrapper/properties/frontend/Compose/migration, không commit/push.

Trạng thái Docker cuối kiểm tra: image backend có sẵn, MySQL container ID và volume giữ nguyên và `healthy`; builder task dừng, cache volume giữ lại; không còn container chẩn đoán tạm. Không có backend Spring server đang chạy. Các test nghiệp vụ Maven và kiểm thử HTTP chưa chạy; phần còn lại bị chặn bởi database, không ghi PASS cho các phần này.
