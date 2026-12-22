# Dockerize Backend BlueMoon

## Kết quả bàn giao Phase 04 — 16/12/2026

Image `bluemoon-backend:local` đã build thành công bằng Docker Buildx trong 201,4 giây, dung lượng 567,04 MiB. Đã xác minh JRE/non-root/artifact, font và tạo XLSX trong container; kết nối MySQL từ image bằng JDBC read-only đạt. Flyway validate thực tế **không đạt**: V16–V18 checksum mismatch và V19 pending. Backend phục vụ HTTP vẫn bị chặn; không đổi dữ liệu/schema để chạy. Xem [báo cáo bàn giao và bằng chứng](Dockerize_Backend_Final_Report.md) để biết exact build command, image ID, lỗi môi trường đã xử lý, kết quả kiểm tra và điều kiện run.

## Trạng thái Phase 03 — 16/12/2026

Đã xác minh Docker/MySQL/network/volume hiện hữu, thêm mẫu env `backend/.env.example` và chuẩn bị file runtime `.env.backend` bị Git ignore. MySQL `bluemoon` đang dùng lịch sử V16–V18 khác source, chưa có V19: **NO-GO cho khởi chạy backend**. Xem [báo cáo Phase 03](Dockerize_Backend_Phase_03_Report.md) để biết bằng chứng, cấu hình runtime, lệnh run dự kiến và điểm dừng phê duyệt. Chưa build image hoặc chạy backend container.

## Trạng thái Phase 02 — 16/12/2026

Phase 01 đã được người dùng phê duyệt. Đã thêm `backend/Dockerfile` và `backend/.dockerignore` trên nhánh `feature/dockerize-backend`. Chưa build image, chưa chạy backend container và chưa kiểm thử runtime. Trong audit Phase 01, Docker daemon chưa sẵn sàng; trạng thái hiện tại cần kiểm tra lại trong phase tiếp theo.

Phạm vi chỉ gồm backend. Java 25, Spring Boot 4.0.10, Maven Wrapper 3.10.2, source nghiệp vụ, frontend, MySQL và migration được giữ nguyên. Không commit hoặc push trong Phase 02.

## Base images

Build dùng `eclipse-temurin:25.0.5.1_2-jdk-noble`; runtime dùng `eclipse-temurin:25.0.5.1_2-jre-noble`. Cả hai cùng Java 25, nền Ubuntu 24.04 và patch Java khớp môi trường đã audit. Dùng Maven Wrapper trong JDK stage để giữ chính xác Maven 3.10.2 của repository, không phụ thuộc Maven hoặc Java cài trên host.

Nguồn tham chiếu: [Dockerfile JDK của Adoptium](https://raw.githubusercontent.com/adoptium/containers/main/25/jdk/ubuntu/noble/Dockerfile), [Dockerfile JRE của Adoptium](https://raw.githubusercontent.com/adoptium/containers/main/25/jre/ubuntu/noble/Dockerfile). Chưa pull image hoặc xác minh digest. Tag và các gói Ubuntu chưa được khóa bằng digest/phiên bản package nên chưa bảo đảm build tái lập từng byte.

## Giải thích Dockerfile

| Chỉ dẫn | Mục đích |
| --- | --- |
| `FROM ...-jdk-noble AS build` | Cung cấp compiler/JDK 25 trong stage build. |
| `WORKDIR /build` | Đặt thư mục làm việc cho Maven. |
| `COPY pom.xml mvnw ./` | Copy POM và wrapper trước source để tái sử dụng cache khi chỉ sửa Java. |
| `COPY .mvn/ .mvn/` | Copy cấu hình Maven, gồm URL distribution của wrapper. |
| `RUN chmod ... && ./mvnw ... dependency:go-offline` | Bảo đảm wrapper chạy được trên Linux; tải Maven và dependency/plugin vào layer trước source. Lần package vẫn có thể cần mạng nếu plugin cần thêm artifact. |
| `COPY src/ src/` | Copy source, resource và test input đã qua `.dockerignore`. |
| `RUN ./mvnw ... -DskipTests package` | Compile/package executable JAR; Maven vẫn compile test nhưng không chạy test. Không khởi động Spring application hoặc kết nối DB để chạy integration test. |
| Các lệnh `jar`, `tr`, `grep` | Kiểm tra đúng artifact `bluemoon-0.0.1-SNAPSHOT.jar`, application class, Spring Boot launcher, `Main-Class`, `Start-Class`; từ chối artifact chứa class bootstrap demo. Các kiểm tra này chỉ có kết quả khi Docker build thực sự chạy. |
| `FROM ...-jre-noble AS runtime` | Bắt đầu final image mới, không kế thừa Maven/cache/source từ build stage. |
| `RUN apt-get ...` | Cài fontconfig và DejaVu fonts cho Apache POI `autoSizeColumn`; xóa danh sách package cache ngay trong layer đó. |
| `groupadd`, `useradd`, `install -d` | Tạo user/group `bluemoon` với UID/GID 10001 và thư mục `/app`. Không tạo user có shell đăng nhập. |
| `WORKDIR /app` | Đặt thư mục chạy ứng dụng. |
| `COPY --from=build --chown=...` | Chỉ chuyển chính xác executable JAR sang final image, đặt quyền sở hữu cho user runtime; không dùng wildcard có thể lấy `.original` hoặc test artifact. |
| `USER 10001:10001` | Chạy JVM với user không root. JVM/Tomcat dùng thư mục tạm mặc định `/tmp`; quyền ghi cần xác minh khi run. |
| `EXPOSE 8080` | Khai báo port dự kiến; không tự publish cổng host. |
| JSON `ENTRYPOINT` | Chạy trực tiếp JVM làm process chính, nhận signal dừng; bật headless cho POI. Có thể truyền JVM options bổ sung qua `JAVA_TOOL_OPTIONS` khi runtime. |

Không đặt datasource URL, profile hoặc credential trong Dockerfile. Container sẽ cần cấu hình runtime ở Phase 03. Không thêm endpoint health hoặc sửa cấu hình xác thực để phục vụ Dockerization.

## Build context và `.dockerignore`

Context phải là thư mục `backend`. File ignore bắt đầu loại mọi tệp, rồi cho phép `pom.xml`, `mvnw`, `.mvn/**` và `src/**`; sau đó loại output, IDE, log/temp và một số tên file secret phổ biến kể cả bên trong source. Theo [quy tắc Docker](https://docs.docker.com/build/concepts/context/#dockerignore-files), thứ tự pattern quyết định tệp cuối cùng được giữ hay loại.

Vì vậy `target/`, Git metadata, các log backend hiện có, frontend, tài liệu và local env không được đưa vào các bước COPY. Docker vẫn đọc Dockerfile và `.dockerignore` để điều khiển build. Giữ nguyên main resource, hai thư mục Flyway, Java migration V11 và test source cần compile. `.mvn/settings.xml` hoặc file secret tùy chỉnh không được dùng làm cách cấp credential cho build; dự án hiện không cần Maven repository credential.

Riêng `src/main/java/vn/bluemoon/account/LocalDemoAccounts.java` được loại khỏi context theo thiết kế Phase 01 đã duyệt: class chứa credential demo cố định và guard chỉ cho phép database loopback. Image không bootstrap tài khoản demo và không hỗ trợ profile `local-demo`; dùng profile `apartments` ở runtime. Source trong repository và cách chạy local bằng script vẫn nguyên vẹn. Lệnh kiểm tra JAR trong Dockerfile ngăn class này vô tình đi vào artifact.

Các pattern không phải công cụ phát hiện mọi secret có thể được chép vào một tệp source được phép; vẫn phải review source/resource và kiểm tra artifact/image ở Phase 04.

## Lệnh build

Lệnh chuẩn từ repository root trên host có đủ tài nguyên:

```powershell
docker build -t bluemoon-backend:local ./backend
```

Lượt thực tế dùng builder riêng giới hạn tài nguyên sau khi lệnh chuẩn gặp lỗi daemon; xem báo cáo bàn giao để tái hiện cấu hình và command thành công. Tests bị bỏ chạy khi package; build thành công không đồng nghĩa tests nghiệp vụ hoặc backend HTTP đạt.

## Các phần chờ Phase 03 và các phase sau

- Xác minh Docker daemon, đúng MySQL container/database, network alias, volume và grant hiện hữu bằng thao tác chỉ đọc. Không tạo MySQL mới hoặc thay đổi volume để thử kết nối.
- Cấp `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SPRING_PROFILES_ACTIVE=apartments` qua runtime environment; không dùng URL localhost để trỏ tới MySQL từ container.
- Xác minh Flyway info/validate và lịch sử V1–V19 trước startup. Khi có pending/mismatch/failed hoặc nguy cơ thay đổi dữ liệu, dừng chờ phê duyệt. Hibernate hiện vẫn dùng `ddl-auto=validate`.
- Sau phê duyệt build, kiểm tra exit code, manifest/JAR, image ID/size, runtime Java, UID/GID, entrypoint, artifact không chứa credential/source/build tools. Khi POM đổi artifact version/name phải cập nhật các đường dẫn chính xác trong Dockerfile.
- Sau phê duyệt run, kiểm tra startup, DB, session/CSRF, API đọc đã xác thực và xuất Excel/font. Không ghi dữ liệu test vào database hiện hữu khi chưa được phép.

## Báo cáo và rủi ro còn lại của Phase 02

Đã tạo Dockerfile, `.dockerignore`, tài liệu này; cập nhật README, trạng thái và changelog cùng nhánh. Chưa sửa Java, POM, Maven Wrapper, properties, Flyway, frontend hoặc Compose.

Đã rà soát tĩnh, chạy `git diff --check` không phát hiện lỗi; kiểm tra ba chỉ dẫn `RUN` bằng Git Bash `bash -n` không có lỗi cú pháp (không thực thi lệnh bên trong), parse thành công JSON `ENTRYPOINT` và kiểm tra các file mới không có trailing whitespace, dùng LF và kết thúc bằng newline. Đây chưa phải kiểm tra bằng Docker parser/daemon.

Chưa chạy Docker build, Maven compilation/test, kiểm tra JAR bên trong image, kết nối MySQL hoặc xuất Excel trong container. Việc tải base image/Maven/dependency, font, Linux permissions và runtime vẫn cần bằng chứng ở các phase sau. Không báo PASS cho các phần chưa chạy.

Phase 02 đã được người dùng cho phép tiếp tục. Kết quả Phase 03 và điểm dừng tiếp theo được ghi trong báo cáo liên kết ở đầu tài liệu.
